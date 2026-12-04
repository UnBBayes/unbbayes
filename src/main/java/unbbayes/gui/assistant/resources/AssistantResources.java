package unbbayes.gui.assistant.resources;

import java.util.ListResourceBundle;

/** English strings of the UnBBayes Assistant panel (issue #489). */
public class AssistantResources extends ListResourceBundle {

	public Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
			{ "menuItem", "UnBBayes Assistant..." },
			{ "title", "UnBBayes Assistant" },
			// setup
			{ "setupTitle", "Set up the assistant" },
			{ "setupIntro", "The assistant uses a language model to answer questions about your network and about UnBBayes. Choose where the model runs." },
			{ "provider", "Model service" },
			{ "model", "Model" },
			{ "baseUrl", "Address" },
			{ "apiKey", "API key" },
			{ "getKey", "Get a key" },
			{ "installOllama", "Install Ollama" },
			{ "save", "Save and start" },
			{ "cancel", "Cancel" },
			{ "keyNote", "Saved only on this computer, in {0}, readable by you only." },
			{ "localNote", "Runs on this computer: your network and questions stay here." },
			{ "cloudNote", "Cloud service: your questions and the network''s names and numbers are sent to {0}." },
			{ "ollamaRunning", "Ollama is running with: {0}" },
			{ "ollamaNoModel", "Ollama is running but has no model yet. In a terminal: ollama pull llama3.2" },
			{ "ollamaMissing", "Ollama is not running on this computer." },
			{ "incomplete", "Fill in the model and, for this service, the API key." },
			{ "saveFailed", "Could not save the settings: {0}" },
			{ "provider.OLLAMA", "Ollama (on this computer, free)" },
			{ "provider.GEMINI", "Google Gemini (free key)" },
			{ "provider.GITHUB", "GitHub Models (free, rate-limited)" },
			{ "provider.OPENAI", "OpenAI (paid key)" },
			{ "provider.ANTHROPIC", "Anthropic Claude (paid key)" },
			{ "provider.CUSTOM", "Other OpenAI-compatible service" },
			// chat
			{ "local", "on this computer" },
			{ "cloud", "cloud" },
			{ "settings", "Settings" },
			{ "newChat", "New chat" },
			{ "send", "Send" },
			{ "inputHint", "Ask about your network or UnBBayes. Enter sends; Shift+Enter adds a line." },
			{ "thinking", "Thinking..." },
			{ "you", "You" },
			{ "assistant", "Assistant" },
			{ "welcome", "Ask me about the network open in the editor (\"How likely is Lung cancer if the X-ray is abnormal?\", \"Why are these nodes independent?\") or about UnBBayes (\"How do I learn a network from data?\"). I take every number from UnBBayes, and I only change your network after you click Apply." },
			{ "noNetwork", "Open or select a Bayesian network or influence diagram first." },
			{ "switched", "Now working on {0}." },
			{ "ran", "Ran {0}" },
			{ "failed", "{0} failed" },
			{ "unsupportedNumbers", "Not from UnBBayes: {0}. Check these with a query before relying on them." },
			{ "sources", "Sources" },
			{ "proposalTitle", "Proposed changes (nothing has changed yet)" },
			{ "apply", "Apply" },
			{ "reject", "Reject" },
			{ "applied", "Applied as one step: Edit > Undo takes it back." },
			{ "rejected", "Rejected; nothing changed." },
			{ "compiledMode", "Switch to edit mode to apply changes." },
			{ "error", "The model could not answer: {0}" },
	};
}
