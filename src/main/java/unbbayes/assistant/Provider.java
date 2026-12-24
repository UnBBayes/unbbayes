package unbbayes.assistant;

/**
 * The LLM providers the UnBBayes Assistant can use (issue #488; decision 3 and section 9.1 of
 * the LLM plan). All of them are reached through an OpenAI-compatible chat-completions API, so
 * one client covers them all.
 * <p>
 * The setup order is: {@link #OLLAMA} if it is running on this machine, else a free
 * {@link #GEMINI} key the user pastes, else a paid key ({@link #OPENAI}, {@link #ANTHROPIC},
 * or any {@link #CUSTOM} compatible endpoint).
 * <p>
 * Endpoints and default models were checked against each provider's documentation on
 * 2026-12-05 (issue #658); GitHub Models was retired in July 2026 and removed. Whether
 * Gemini's free tier covers the default model was not stated there. Providers change
 * models often, so the user can change both in the setup screen.
 * <p>
 * The Ollama default, {@code qwen3:8b}, answered 4 of 4 test questions on asia.net
 * correctly in a live run (38-84 s each on an Apple-silicon Mac); {@code llama3.2} (3B) was
 * faster but answered 1-2 of 4, misusing the tools.
 */
public enum Provider {

	/** A model in Ollama, no key. Normally on this computer; the address says where ({@link ServerAddress}). */
	OLLAMA("Ollama (free, no key)", "http://localhost:11434/v1", "qwen3:8b", false, true,
			"https://ollama.com/download"),
	/** Google Gemini through its OpenAI-compatible endpoint, with the user's own key. */
	GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.5-flash-lite",
			true, false, "https://aistudio.google.com/apikey"),
	/** OpenAI, with the user's paid key. */
	OPENAI("OpenAI (paid key)", "https://api.openai.com/v1", "gpt-6-luna", true, false,
			"https://platform.openai.com/api-keys"),
	/** Anthropic Claude, with the user's paid key, through its OpenAI-compatible endpoint. */
	ANTHROPIC("Anthropic Claude (paid key)", "https://api.anthropic.com/v1", "claude-haiku-5-5", true, false,
			"https://console.anthropic.com/settings/keys"),
	/** Any other OpenAI-compatible endpoint (OpenRouter, Groq, a local server, ...). */
	CUSTOM("Other OpenAI-compatible service", "", "", false, false, null);

	private final String label;
	private final String baseUrl;
	private final String defaultModel;
	private final boolean needsKey;
	private final boolean local;
	private final String keyPage;

	Provider(String label, String baseUrl, String defaultModel, boolean needsKey, boolean local, String keyPage) {
		this.label = label;
		this.baseUrl = baseUrl;
		this.defaultModel = defaultModel;
		this.needsKey = needsKey;
		this.local = local;
		this.keyPage = keyPage;
	}

	/** A short English label; the panel shows its own translated one. */
	public String getLabel() {
		return label;
	}

	/** The API base URL, ending before {@code /chat/completions}; empty for {@link #CUSTOM}. */
	public String getBaseUrl() {
		return baseUrl;
	}

	/** The model used unless the user picks another. */
	public String getDefaultModel() {
		return defaultModel;
	}

	/** True if the provider needs an API key. */
	public boolean needsKey() {
		return needsKey;
	}

	/**
	 * True for a model server that the user runs, on this computer or on another one. Whether the network leaves
	 * this computer is a question for {@link ServerAddress} (#3475).
	 */
	public boolean isLocal() {
		return local;
	}

	/** Where the user gets a key (or installs Ollama); null if none. */
	public String getKeyPage() {
		return keyPage;
	}
}
