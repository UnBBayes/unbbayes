package unbbayes.assistant;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Properties;

/**
 * The user's assistant settings (issue #488): which provider, its base URL and model, and the
 * API key. Stored per user in {@code ~/.unbbayes/assistant.properties}, never in a project file
 * or the repository; the file is readable by its owner only where the file system allows it
 * (POSIX permissions 600).
 * <p>
 * No key ships with UnBBayes, and nothing is stored until the user saves the setup screen.
 */
public class AssistantSettings {

	/** The file name in the settings folder. */
	public static final String FILE_NAME = "assistant.properties";

	private Provider provider;
	private String baseUrl;
	private String model;
	private String apiKey;
	/**
	 * The {@code reasoning_effort} sent with every request, e.g. "none" to turn off a model's
	 * thinking; null sends nothing, so the model's default applies. On qwen3:8b in Ollama,
	 * thinking made a one-sentence answer 15 times slower (390 hidden tokens instead of 26).
	 */
	private String reasoningEffort;
	/** Propose edits for the user to apply, instead of running them at once (issue #702). */
	private boolean askFirst;
	/** Whether the user has seen Google's rules for Gemini (#2906); see {@link #isGeminiNotesSeen()}. */
	private boolean geminiNotesSeen;

	/** Settings with no provider chosen. */
	public AssistantSettings() {
	}

	/** Settings for a provider with its default URL and model, and the given key (may be null). */
	public static AssistantSettings of(Provider provider, String apiKey) {
		AssistantSettings ret = new AssistantSettings();
		ret.provider = provider;
		ret.baseUrl = provider.getBaseUrl();
		ret.model = provider.getDefaultModel();
		ret.apiKey = apiKey;
		return ret;
	}

	/** The default folder: {@code ~/.unbbayes}, like the editor's {@code config.cfg}. */
	public static File defaultFolder() {
		return new File(System.getProperty("user.home"), ".unbbayes");
	}

	/** The chosen provider, or null if the user has not set one up. */
	public Provider getProvider() {
		return provider;
	}

	public void setProvider(Provider provider) {
		this.provider = provider;
	}

	/** The API base URL (before {@code /chat/completions}). */
	public String getBaseUrl() {
		return baseUrl;
	}

	public void setBaseUrl(String baseUrl) {
		this.baseUrl = baseUrl;
	}

	/** The model name. */
	public String getModel() {
		return model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	/** The API key, or null. */
	public String getApiKey() {
		return apiKey;
	}

	public void setApiKey(String apiKey) {
		this.apiKey = apiKey;
	}

	/** True if a provider, URL and model are set, and a key where the provider needs one. */
	/** The reasoning effort sent to the model, or null for the model's default. */
	/**
	 * True if the assistant proposes edits and waits for Apply ("Ask before changing my
	 * network"); false, the default, if it changes the network at once, with an Undo button.
	 */
	public boolean isAskFirst() {
		return askFirst;
	}

	/** See {@link #isAskFirst()}. */
	public void setAskFirst(boolean askFirst) {
		this.askFirst = askFirst;
	}

	/**
	 * True once the user has seen the two notes on Google's rules for Gemini (#2906): on the setup
	 * screen when saving, or in the conversation for a key saved before the notes existed.
	 */
	public boolean isGeminiNotesSeen() {
		return geminiNotesSeen;
	}

	/** See {@link #isGeminiNotesSeen()}. */
	public void setGeminiNotesSeen(boolean geminiNotesSeen) {
		this.geminiNotesSeen = geminiNotesSeen;
	}

	public String getReasoningEffort() {
		return reasoningEffort;
	}

	/** Sets the reasoning effort ("none", "low", "medium", "high"); null or blank for the model's default. */
	public void setReasoningEffort(String reasoningEffort) {
		this.reasoningEffort = reasoningEffort == null || reasoningEffort.trim().isEmpty() ? null : reasoningEffort.trim();
	}

	public boolean isComplete() {
		return provider != null && notBlank(baseUrl) && notBlank(model) && (!provider.needsKey() || notBlank(apiKey));
	}

	private static boolean notBlank(String s) {
		return s != null && !s.trim().isEmpty();
	}

	/**
	 * Reads the settings from {@code folder}; empty settings if there is no file.
	 *
	 * @throws IOException if the file exists and cannot be read
	 */
	public static AssistantSettings load(File folder) throws IOException {
		AssistantSettings ret = new AssistantSettings();
		File file = new File(folder, FILE_NAME);
		if (!file.isFile()) {
			return ret;
		}
		Properties properties = new Properties();
		InputStream in = new FileInputStream(file);
		try {
			properties.load(in);
		} finally {
			in.close();
		}
		String provider = properties.getProperty("provider");
		try {
			ret.provider = provider == null ? null : Provider.valueOf(provider);
		} catch (IllegalArgumentException e) {
			ret.provider = null; // a provider this version does not know
		}
		ret.baseUrl = properties.getProperty("baseUrl");
		ret.model = properties.getProperty("model");
		ret.apiKey = properties.getProperty("apiKey");
		ret.setReasoningEffort(properties.getProperty("reasoningEffort"));
		ret.askFirst = Boolean.parseBoolean(properties.getProperty("askFirst"));
		ret.geminiNotesSeen = Boolean.parseBoolean(properties.getProperty("geminiNotesSeen"));
		return ret;
	}

	/**
	 * Writes the settings to {@code folder}, creating it, with the file readable by its owner
	 * only (where the file system has POSIX permissions).
	 */
	public void save(File folder) throws IOException {
		if (!folder.isDirectory() && !folder.mkdirs()) {
			throw new IOException("cannot create " + folder);
		}
		File file = new File(folder, FILE_NAME);
		if (!file.exists()) {
			// create it empty and restrict it before the key is written into it
			Files.createFile(file.toPath());
		}
		restrict(file);
		Properties properties = new Properties();
		put(properties, "provider", provider == null ? null : provider.name());
		put(properties, "baseUrl", baseUrl);
		put(properties, "model", model);
		put(properties, "apiKey", apiKey);
		put(properties, "reasoningEffort", reasoningEffort);
		put(properties, "askFirst", askFirst ? "true" : null);
		put(properties, "geminiNotesSeen", geminiNotesSeen ? "true" : null);
		OutputStream out = new FileOutputStream(file);
		try {
			properties.store(out, "UnBBayes Assistant settings. Holds your API key: do not share or commit this file.");
		} finally {
			out.close();
		}
	}

	private static void put(Properties properties, String key, String value) {
		if (value != null) {
			properties.setProperty(key, value);
		}
	}

	/** Owner read and write only, where supported. */
	static void restrict(File file) {
		try {
			Files.setPosixFilePermissions(file.toPath(),
					EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
		} catch (UnsupportedOperationException | IOException e) {
			// Windows: the file is in the user's profile folder, which other users cannot read
		}
	}

	/** For logs and the panel: never shows the key, only whether there is one. */
	@Override
	public String toString() {
		return "AssistantSettings[" + provider + ", " + baseUrl + ", " + model + ", key "
				+ (notBlank(apiKey) ? "set" : "not set") + "]";
	}
}
