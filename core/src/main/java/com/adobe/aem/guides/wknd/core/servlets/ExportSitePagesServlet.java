package com.adobe.aem.guides.wknd.core.servlets;

import java.io.IOException;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.servlet.Servlet;
import javax.servlet.ServletException;

import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ValueMap;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osgi.service.component.annotations.Component;

@Component(
    service = Servlet.class,
    property = {
        "sling.servlet.paths=/bin/export/sitecontent"
    }
)
public class ExportSitePagesServlet extends SlingAllMethodsServlet {

    private static final String DEFAULT_PATH = "/content/wknd";

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getParameter("path");
        if (path == null || path.trim().isEmpty()) {
            path = DEFAULT_PATH;
        }

        ResourceResolver resolver = request.getResourceResolver();
        Resource rootResource = resolver.getResource(path);

        response.setContentType("application/json");

        if (rootResource == null) {
            response.setStatus(SlingHttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("{\"error\": \"Resource not found at path: " + path + "\"}");
            return;
        }

        JSONArray pagesArray = new JSONArray();
        traversePages(rootResource, pagesArray, resolver);
        response.getWriter().write(pagesArray.toString(2));
    }

    private void traversePages(Resource resource, JSONArray jsonArray, ResourceResolver resolver) {
        if (resource == null) return;

        Resource jcrContent = resource.getChild("jcr:content");
        if (jcrContent != null) {
            JSONObject pageObj = new JSONObject();
            pageObj.put("path", resource.getPath());
            pageObj.put("title", jcrContent.getValueMap().get("jcr:title", ""));
            pageObj.put("description", jcrContent.getValueMap().get("jcr:description", ""));
            pageObj.put("tags", jcrContent.getValueMap().get("cq:tags", new String[]{}));

            // ✅ Collect images
            JSONArray imagesArray = new JSONArray();
            collectImages(jcrContent, imagesArray);
            pageObj.put("images", imagesArray);

            // ✅ Handle CF under root/container/container/contentfragment
            Resource cfComponent = jcrContent.getChild("root/container/container/contentfragment");
            if (cfComponent != null) {
                ValueMap cfProps = cfComponent.getValueMap();
                String fragmentPath = cfProps.get("fragmentPath", "");

                if (fragmentPath != null && !fragmentPath.isEmpty()) {
                    Resource cfResource = resolver.getResource(fragmentPath + "/jcr:content/data/master");
                    if (cfResource != null) {
                        JSONObject cfData = new JSONObject();
                        ValueMap cfValues = cfResource.getValueMap();
                        for (String key : cfValues.keySet()) {
                            Object value = cfValues.get(key);
                            cfData.put(key, value);
                        }
                        pageObj.put("contentFragmentData", cfData);
                    }
                }
            }

            jsonArray.put(pageObj);
        }

        Iterator<Resource> children = resource.listChildren();
        while (children.hasNext()) {
            traversePages(children.next(), jsonArray, resolver);
        }
    }

    /**
     * Recursively collect image paths from page components.
     */
    private void collectImages(Resource resource, JSONArray imagesArray) {
        if (resource == null) return;

        ValueMap properties = resource.getValueMap();

        // Case 1: Direct DAM image references
        if (properties.containsKey("fileReference")) {
            String fileRef = properties.get("fileReference", String.class);
            if (fileRef != null && !fileRef.isEmpty()) {
                imagesArray.put(fileRef);
            }
        }

        // Case 2: Inline RTE images (look inside text property)
        if (properties.containsKey("text")) {
            String richText = properties.get("text", String.class);
            if (richText != null && richText.contains("<img")) {
                Matcher matcher = Pattern.compile("src=[\"']([^\"']+)[\"']").matcher(richText);
                while (matcher.find()) {
                    imagesArray.put(matcher.group(1));
                }
            }
        }

        // Recurse into child nodes (containers, layouts, etc.)
        for (Resource child : resource.getChildren()) {
            collectImages(child, imagesArray);
        }
    }
}
