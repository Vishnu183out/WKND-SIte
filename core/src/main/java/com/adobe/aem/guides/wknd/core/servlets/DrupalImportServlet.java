package com.adobe.aem.guides.wknd.core.servlets;

import static org.apache.sling.api.servlets.ServletResolverConstants.SLING_SERVLET_PATHS;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.Servlet;
import javax.servlet.ServletException;

import org.apache.commons.io.IOUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.LoginException;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component(service = Servlet.class,
    property = {
        SLING_SERVLET_PATHS + "=/bin/drupalimport",
        "sling.servlet.methods=POST"
    })
public class DrupalImportServlet extends SlingAllMethodsServlet {

    @Reference
    private ResourceResolverFactory resolverFactory;

    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private static final Logger log = LoggerFactory.getLogger(DrupalImportServlet.class);

    @Override
    protected void doPost(SlingHttpServletRequest request, SlingHttpServletResponse response)
            throws ServletException, IOException {
    	 log.info("Received Drupal import request.");
        String jsonUrl = request.getParameter("jsonurl");
       
        log.debug("Received parameters - jsonurl: {}", request.getParameter("jsonurl"));
        String jsonContent;
        if (jsonUrl != null && !jsonUrl.isEmpty()) {
            jsonContent = fetchFromUrl(jsonUrl);
            log.error("Unable to read JSON from input stream or URL: {}", jsonUrl);
        } else {
            InputStream fileStream = request.getRequestParameter("file").getInputStream();
            jsonContent = IOUtils.toString(fileStream, StandardCharsets.UTF_8);
           
        }

        JsonNode root = objectMapper.readTree(jsonContent);
        JsonNode article = root.get("data");

        String title = article.get("attributes").get("title").asText();
        String body = article.get("attributes").get("body").get("value").asText();
        String alias = article.get("attributes").get("path").get("alias").asText();
        String slug = alias.replaceAll("^/+", "").replaceAll("/", "-");
        log.debug("Successfully parsed Drupal JSON. Title: {}, Slug: {}", title, slug);
        String parentPath = "/content/wknd/language-masters/en/articles";
        String newPagePath = parentPath + "/" + slug;

        try (ResourceResolver adminResolver = getWriteResolver()) {

            Resource parent = adminResolver.getResource(parentPath);
            if (parent == null) {
                response.setStatus(500);
                response.getWriter().write("Parent path does not exist: " + parentPath);
                return;
            }

            // Create cq:Page
            Resource page = adminResolver.create(parent, slug, 
                createMap("jcr:primaryType", "cq:Page"));

            // Create jcr:content
            Resource jcrContent = adminResolver.create(page, "jcr:content", createMap(
                "jcr:primaryType", "cq:PageContent",
                "jcr:title", title,
                "sling:resourceType", "wknd/components/page",
                "cq:template", "/conf/wknd/settings/wcm/templates/article-page"
            ));

            // Create root > container > components
            Resource rootContainer = adminResolver.create(jcrContent, "root", createMap(
                "jcr:primaryType", "nt:unstructured",
                "sling:resourceType", "wcm/foundation/components/responsivegrid"
            ));

            Resource container = adminResolver.create(rootContainer, "container", createMap(
                "jcr:primaryType", "nt:unstructured",
                "sling:resourceType", "wknd/components/container",
                "layout", "responsiveGrid"
            ));

            adminResolver.create(container, "title", createMap(
                "jcr:primaryType", "nt:unstructured",
                "sling:resourceType", "wknd/components/title"
            ));

            adminResolver.create(container, "image", createMap(
                "jcr:primaryType", "nt:unstructured",
                "sling:resourceType", "wknd/components/image",
                "fileReference", "/content/dam/wknd-shared/en/magazine/san-diego-surf-spots/adobestock-164735399.jpeg"
            ));

            adminResolver.create(container, "text", createMap(
                "jcr:primaryType", "nt:unstructured",
                "sling:resourceType", "wknd/components/text",
                "text", body,
                "textIsRich", "true"
            ));

            adminResolver.commit();
            response.setStatus(200);
            response.getWriter().write("✅ Page created: " + newPagePath);
            log.info("Successfully created AEM page at path: {}", newPagePath);

        } catch (Exception e) {
        	 log.error("Error while importing Drupal article", e);
        	    response.setStatus(500);
        	    response.getWriter().write("❌ Failed: " + e.getMessage());
        }
    }

    private String fetchFromUrl(String url) throws IOException {
        return IOUtils.toString(new java.net.URL(url).openStream(), StandardCharsets.UTF_8);
    }

    private ResourceResolver getWriteResolver() throws LoginException {
        Map<String, Object> authMap = new HashMap<>();
        authMap.put(ResourceResolverFactory.SUBSERVICE, "workflow-process-service"); // ✅ Use built-in AEM service user
        return resolverFactory.getServiceResourceResolver(authMap);
    }
    
    private HashMap<String, Object> createMap(Object... keyVals) {
        HashMap<String, Object> map = new HashMap<>();
        for (int i = 0; i < keyVals.length; i += 2) {
            map.put((String) keyVals[i], keyVals[i + 1]);
        }  
        return map;
    }
}
