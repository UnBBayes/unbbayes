package unbbayes.assistant;

/**
 * The LLM providers the UnBBayes Assistant can use (issue #488; decision 3 and section 9.1 of
 * the LLM plan). All of them are reached through an OpenAI-compatible chat-completions API, so
 * one client covers them all.
 * <p>
 * The setup order is: {@link #OLLAMA} if it is running on this machine, else a free
 * {@link #GEMINI} key the user pastes, else {@link #GITHUB} Models or a paid key
 * ({@link #OPENAI}, {@link #ANTHROPIC}, or any {@link #CUSTOM} compatible endpoint).
 * <p>
 * The endpoints and default models are <em>unverified</em> against each provider's current
 * documentation (they change often); the user can change both in the setup screen.
 */
public enum Provider {

	/** A local model through Ollama: nothing leaves the machine, no key. */
	OLLAMA("Ollama (on this computer)", "http://localhost:11434/v1", "llama3.2", false, true,
			"https://ollama.com/download"),
	/** Google Gemini through its OpenAI-compatible endpoint; a free key from AI Studio. */
	GEMINI("Google Gemini (free key)", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash",
			true, false, "https://aistudio.google.com/apikey"),
	/** GitHub Models; a GitHub token with the models permission. Free but rate-limited. */
	GITHUB("GitHub Models", "https://models.github.ai/inference", "openai/gpt-4.1-mini", true, false,
			"https://github.com/settings/personal-access-tokens"),
	/** OpenAI, with the user's paid key. */
	OPENAI("OpenAI (paid key)", "https://api.openai.com/v1", "gpt-4.1-mini", true, false,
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

	/** True if the model runs on this computer, so the network never leaves it. */
	public boolean isLocal() {
		return local;
	}

	/** Where the user gets a key (or installs Ollama); null if none. */
	public String getKeyPage() {
		return keyPage;
	}
}
