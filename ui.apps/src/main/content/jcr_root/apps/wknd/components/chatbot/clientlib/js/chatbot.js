document.addEventListener("DOMContentLoaded", function () {
  const sendBtn = document.getElementById("sendBtn");
  const userInput = document.getElementById("userInput");
  const chatbox = document.getElementById("chatbox");
  const component = document.getElementById("kiksy-pod");
  const chatbotContainer = document.querySelector(".chatbot-wrapper");
  const chatbotBox = document.querySelector(".chatbot-container");
  const chatbotIcon = document.querySelector(".chatbot-icon");

  const talkBtn = document.getElementById("kiksy_talkbtn");
  const stopBtn = document.getElementById("kiksy_stopbtn");
  const repeatBtn = document.getElementById("kiksy_repeatbtn");
  const transcriptBtn = document.getElementById("menus");

  // Initially hide chatbot
  if (chatbotBox) {
    chatbotBox.style.display = "none";
    chatbotContainer.querySelector(".avatar-container").style.width = "100%";
  }

  if (talkBtn) talkBtn.style.display = "flex";
  if (stopBtn) stopBtn.style.display = "none";
  if (repeatBtn) repeatBtn.style.display = "none";

  if (component) {
    component.kiksyLLM = { assistantId: "5371d6c7-3b3c-4870-81b5-95c922a062e2" };
  }

  // Toggle chatbot open/close
  if (chatbotIcon) {
    chatbotIcon.addEventListener("click", function () {
      const shadowRoot = component?.shadowRoot;
      const canvas = shadowRoot ? shadowRoot.querySelector("#kiksy_canvas") : null;

      if (chatbotContainer.classList.contains("show")) {
        chatbotContainer.classList.remove("show");
        if (canvas) canvas.style.bottom = "-20px";
      } else {
        chatbotContainer.classList.add("show");
        if (canvas) canvas.style.bottom = "-45px";
      }
    });
  }

  // Show chatbot when "Transcribe" clicked
  if (transcriptBtn) {
    transcriptBtn.addEventListener("click", () => {
      if (chatbotBox) {
        const isVisible = chatbotBox.style.display === "flex";
        chatbotBox.style.display = isVisible ? "none" : "flex";
        chatbotContainer.querySelector(".avatar-container").style.width = isVisible ? "100%" : "";
      }
    });
  }

  // --- AUDIO / MIC FEATURE ---
  /*let recognition;
  let lastBotMessage = "";
  let currentUtterance = null;

  if ("webkitSpeechRecognition" in window || "SpeechRecognition" in window) {
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    recognition = new SpeechRecognition();
    recognition.continuous = false;
    recognition.lang = "en-US";

    recognition.onresult = function (event) {
      const transcript = event.results[0][0].transcript;
      userInput.value = transcript;
      sendMessage();
    };
    recognition.onerror = (event) => console.error("Speech recognition error:", event.error);
  }

  if (talkBtn) talkBtn.addEventListener("click", () => recognition && recognition.start());
  if (stopBtn) {
    stopBtn.addEventListener("click", () => {
      if (window.speechSynthesis && currentUtterance) {
       // window.speechSynthesis.cancel();
        currentUtterance = null;
        stopBtn.style.display = "none";
        talkBtn.style.display = "flex";
      }
    });
  }
  if (repeatBtn) repeatBtn.addEventListener("click", () => lastBotMessage && speakText(lastBotMessage));

  // --- TEXT-TO-SPEECH ---
  function speakText(text, resultText, lang = "en-US", voiceName = "Google UK English Female") {
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = lang;

    const voices = window.speechSynthesis.getVoices();
    const selectedVoice = voices.find((v) => v.name === voiceName);
    if (selectedVoice) utterance.voice = selectedVoice;

    if (resultText) {
      utterance.onstart = () => {
        talkBtn.style.display = "none";
        stopBtn.style.display = "flex";
        repeatBtn.style.display = "none";
        currentUtterance = utterance;
      };
      utterance.onend = () => {
        stopBtn.style.display = "none";
        talkBtn.style.display = "flex";
        repeatBtn.style.display = "none";
        currentUtterance = null;
      };
    }

    window.speechSynthesis.speak(utterance);
  }
  window.speechSynthesis.onvoiceschanged = () => {};*/

  // --- WELCOME MESSAGE ---
  const welcomeMessage = "Hello! I am your virtual assistant. How can I help you today?";
  let welcomePlayed = false;
  function playWelcome() {
    if (welcomePlayed) return;
    welcomePlayed = true;
    if (component && typeof component.sendText === "function") component.sendText(welcomeMessage);
    //speakText(welcomeMessage);
  }
  document.addEventListener("click", playWelcome, { once: true });
  document.addEventListener("keydown", playWelcome, { once: true });

  // --- Utility to strip HTML for speech ---
  function stripHTML(html) {
    const div = document.createElement("div");
    div.innerHTML = html;
    return div.textContent || div.innerText || "";
  }

  // --- Chat Functions ---
  async function sendMessage() {
    const question = userInput.value.trim();
    if (!question) return;

    addMessage(question, "user");
    userInput.value = "";

    /*if (component && typeof component.sendText === "function") {
      component.sendText(question);
    }*/

    try {
      const response = await fetch("http://localhost:3000/query", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ question })
      });

      const data = await response.json();
      const answers = data.answers || [];

      if (Array.isArray(answers)) {
        handleBotResponse(answers);
      } else {
        addMessage(data.answer || "Sorry, I couldn't fetch a reply.", "bot");
      }
    } catch (error) {
      console.error("Error:", error);
      addMessage("Server error occurred!", "bot");
    }
  }

  function handleBotResponse(messages) {
    let textParts = [];

    messages.forEach((ans) => {
      if (ans.type === "text") {
        addMessage(ans.content, "bot");
        textParts.push(ans.content);
      } else if (ans.type === "html") {
        addHtmlMessage(ans.content, "bot");
        textParts.push(stripHTML(ans.content));
      } else if (ans.type === "image") {
        addImageMessage(ans.src, ans.alt || "Image", ans.link, "bot");
      } else if (ans.type === "link") {
        addLinkMessage(ans.text, ans.href, "bot");
      }
    });

    if (textParts.length > 0) {
      const combinedText = textParts.join(". ");
      lastBotMessage = combinedText;
console.log(combinedText);

 if (window.kiksyObj && window.kiksyObj.kiksy_fn_Talk) {
     console.log("kiksyObj not available yet", combinedText);
          window.kiksyObj.kiksy_fn_Talk(combinedText);
        } else {
          console.log("kiksyObj not available yet");
          // Fallback: show response in alert
          alert(`Gemini Response: ${aiResponse}`);
        }
      //speakText(combinedText, true);
    }
  }

  function addMessage(message, sender) {
    const div = document.createElement("div");
    div.className = `message ${sender}`;
    div.textContent = message;
    chatbox.appendChild(div);
    chatbox.scrollTop = chatbox.scrollHeight;
  }

  function addHtmlMessage(html, sender) {
    const div = document.createElement("div");
    div.className = `message ${sender}`;
    div.innerHTML = html; // clickable links remain
    chatbox.appendChild(div);
    chatbox.scrollTop = chatbox.scrollHeight;
  }

  function addImageMessage(src, alt, link, sender) {
    const div = document.createElement("div");
    div.className = `message ${sender}`;

    const anchor = document.createElement("a");
    anchor.href = link || src;
    anchor.target = "_blank";

    const img = document.createElement("img");
    img.src = src;
    img.alt = alt;
    img.style.maxWidth = "200px";
    img.style.borderRadius = "10px";
    img.style.marginTop = "5px";
    img.style.cursor = "pointer";

    anchor.appendChild(img);
    div.appendChild(anchor);
    chatbox.appendChild(div);
    chatbox.scrollTop = chatbox.scrollHeight;
  }

  function addLinkMessage(text, href, sender) {
    const div = document.createElement("div");
    div.className = `message ${sender}`;

    const a = document.createElement("a");
    a.href = href;
    a.target = "_blank";
    a.textContent = text;
    a.style.color = "#007BFF";
    a.style.textDecoration = "underline";
    a.style.cursor = "pointer";

    div.appendChild(a);
    chatbox.appendChild(div);
    chatbox.scrollTop = chatbox.scrollHeight;
  }

  if (sendBtn) sendBtn.addEventListener("click", sendMessage);
  if (userInput) {
    userInput.addEventListener("keypress", (e) => {
      if (e.key === "Enter") sendMessage();
    });
  }
});
