package unbbayes.assistant;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Writes a {@link ConversationLog} out so the user can share it with the team (#1724): a Markdown
 * file for people to read and a JSON file for tools and tests, side by side, plus the network
 * before and after as .net files that reopen in UnBBayes.
 * <p>
 * <b>Privacy.</b> Saving is the user's own action; nothing is sent anywhere. The user chooses the
 * {@link Parts} to include. The API key, any environment variable that looks like a key or token,
 * and the user's home folder never appear in a file: {@link #redact} replaces them in every text
 * written, after the content is built, so no part can slip one through.
 */
public final class ConversationExport {

	/** What the export holds besides the conversation itself; the user picks these before saving. */
	public static final class Parts {
		/** The network before and after, as .net text and files. */
		public boolean networks = true;
		/** The doc pages each answer drew on. */
		public boolean sources = true;
		/** The assistant's instructions to the model (long, and the same for every user). */
		public boolean systemPrompt = false;
	}

	/** Who answered and with what: the settings that change behaviour, never the key. */
	public static final class Info {
		String provider;
		String model;
		String baseUrl;
		String reasoningEffort;
		boolean askFirst;
		boolean stepByStep;
		String unbbayesVersion;
		String locale;

		/**
		 * @param settings   the assistant's settings; only the provider, model, server and the
		 *                   behaviour settings are read, never the key
		 * @param stepByStep whether "Step by step" was on
		 * @param version    the UnBBayes version (the assistant ships in the core jar, so it is
		 *                   the assistant's version too)
		 * @param locale     the user's language
		 */
		public static Info of(AssistantSettings settings, boolean stepByStep, String version, Locale locale) {
			Info ret = new Info();
			ret.provider = settings.getProvider() == null ? null : settings.getProvider().name();
			ret.model = settings.getModel();
			ret.baseUrl = withoutQuery(settings.getBaseUrl());
			ret.reasoningEffort = settings.getReasoningEffort();
			ret.askFirst = settings.isAskFirst();
			ret.stepByStep = stepByStep;
			ret.unbbayesVersion = version;
			ret.locale = locale == null ? null : locale.toLanguageTag();
			return ret;
		}

		/** A server address without its query, where a key could hide ({@code ?key=...}). */
		private static String withoutQuery(String url) {
			if (url == null) {
				return null;
			}
			int q = url.indexOf('?');
			return q < 0 ? url : url.substring(0, q);
		}
	}

	/** The files one save wrote. */
	public static final class Saved {
		public final File markdown;
		public final File json;
		/** The .net files, before then after; either is null when there was no network then. */
		public final File before;
		public final File after;

		Saved(File markdown, File json, File before, File after) {
			this.markdown = markdown;
			this.json = json;
			this.before = before;
			this.after = after;
		}

		/** Every file written, in order. */
		public List<File> files() {
			List<File> ret = new ArrayList<File>();
			for (File f : new File[] { markdown, json, before, after }) {
				if (f != null) {
					ret.add(f);
				}
			}
			return ret;
		}
	}

	/** Environment variable names whose values are secrets, so they are redacted if they appear. */
	static final Pattern SECRET_NAME = Pattern.compile("(?i).*(KEY|TOKEN|SECRET|PASSWORD|PASSWD|CREDENTIAL).*");
	/** Text that marks a redacted secret. */
	static final String REDACTED = "[removed]";

	private final ConversationLog log;
	private final Info info;
	private final Parts parts;
	private final String systemPrompt;
	private final String networkAfter;
	private final String apiKey;
	private final String home;
	private final Map<String, String> environment;

	/**
	 * @param log          the conversation
	 * @param info         who answered
	 * @param parts        what to include
	 * @param systemPrompt the assistant's instructions to the model; used only with
	 *                     {@link Parts#systemPrompt}
	 * @param networkAfter the network now, as .net text, or null
	 * @param settings     read only for the API key, so it can be redacted
	 */
	public ConversationExport(ConversationLog log, Info info, Parts parts, String systemPrompt, String networkAfter,
			AssistantSettings settings) {
		this(log, info, parts, systemPrompt, networkAfter, settings == null ? null : settings.getApiKey(),
				System.getProperty("user.home"), System.getenv());
	}

	ConversationExport(ConversationLog log, Info info, Parts parts, String systemPrompt, String networkAfter,
			String apiKey, String home, Map<String, String> environment) {
		this.log = log;
		this.info = info;
		this.parts = parts == null ? new Parts() : parts;
		this.systemPrompt = systemPrompt;
		this.networkAfter = networkAfter;
		this.apiKey = apiKey;
		this.home = home;
		this.environment = environment;
	}

	/** The conversation as JSON, redacted. */
	public JSONObject toJSON() {
		return new JSONObject(redact(rawJSON().toString(2)));
	}

	private JSONObject rawJSON() {
		JSONObject ret = new JSONObject().put("format", "unbbayes-assistant-conversation").put("formatVersion", 1);
		ret.put("assistant", new JSONObject().put("unbbayesVersion", nullable(info.unbbayesVersion))
				.put("provider", nullable(info.provider)).put("model", nullable(info.model))
				.put("server", nullable(info.baseUrl))
				.put("settings", new JSONObject().put("askFirst", info.askFirst).put("stepByStep", info.stepByStep)
						.put("thinking", nullable(info.reasoningEffort)))
				.put("locale", nullable(info.locale)));
		ret.put("java", System.getProperty("java.version")).put("os", System.getProperty("os.name"));
		if (parts.systemPrompt && systemPrompt != null) {
			ret.put("systemPrompt", systemPrompt);
		}
		JSONArray entries = new JSONArray();
		for (ConversationLog.Entry e : log.getEntries()) {
			JSONObject entry = new JSONObject().put("kind", e.getKind().name().toLowerCase(Locale.ROOT))
					.put("time", iso(e.getTime())).put("text", e.getText());
			if (e.getKind() == ConversationLog.Kind.ANSWER) {
				entry.put("toolCalls", new JSONArray(e.getToolCalls()));
				if (parts.sources) {
					entry.put("sources", new JSONArray(e.getSources()));
				}
				entry.put("unsupportedNumbers", new JSONArray(e.getUnsupportedNumbers()));
				entry.put("notes", new JSONArray(e.getNotes()));
				if (!e.getEvents().isEmpty()) {
					// #1728: what UnBBayes rewrote, with the model's original words, for debugging
					entry.put("events", new JSONArray(e.getEvents()));
				}
			}
			entries.put(entry);
		}
		ret.put("entries", entries);
		if (parts.networks) {
			ret.put("networkBefore", nullable(log.getNetworkBefore()));
			ret.put("networkAfter", nullable(networkAfter));
		}
		return ret;
	}

	/** The conversation as Markdown, redacted. */
	public String toMarkdown() {
		StringBuilder md = new StringBuilder("# UnBBayes Assistant conversation\n\n");
		md.append("- **UnBBayes:** ").append(dash(info.unbbayesVersion)).append('\n');
		md.append("- **Model:** ").append(dash(info.model)).append(" (").append(dash(info.provider)).append(")\n");
		md.append("- **Settings:** ").append(info.askFirst ? "ask before changing" : "change at once")
				.append(info.stepByStep ? ", step by step" : "")
				.append(info.reasoningEffort == null ? "" : ", thinking " + info.reasoningEffort).append('\n');
		md.append("- **Language:** ").append(dash(info.locale)).append("\n\n");
		for (ConversationLog.Entry e : log.getEntries()) {
			switch (e.getKind()) {
			case USER:
				md.append("## You · ").append(iso(e.getTime())).append("\n\n").append(quote(e.getText())).append("\n\n");
				break;
			case ERROR:
				md.append("## Error · ").append(iso(e.getTime())).append("\n\n").append(e.getText()).append("\n\n");
				break;
			default:
				md.append("## Assistant · ").append(iso(e.getTime())).append("\n\n");
				if (!e.getToolCalls().isEmpty()) {
					md.append("**Tool calls**\n\n");
					int n = 1;
					for (JSONObject call : e.getToolCalls()) {
						boolean ok = call.optBoolean("ok");
						md.append(n++).append(". `").append(call.optString("tool")).append("` ")
								.append(ok ? "ok" : "**failed**").append("\n\n");
						md.append("   ```json\n   ").append(call.optJSONObject("arguments")).append("\n   ```\n\n");
						md.append("   ").append(ok ? "Result: " : "Error: ")
								.append(oneLine(call.optString(ok ? "result" : "error"))).append("\n\n");
					}
				}
				md.append(e.getText()).append("\n\n");
				if (parts.sources && !e.getSources().isEmpty()) {
					md.append("**Sources:** ").append(String.join(", ", e.getSources())).append("\n\n");
				}
				if (!e.getUnsupportedNumbers().isEmpty()) {
					md.append("**Not from UnBBayes:** ").append(String.join(", ", e.getUnsupportedNumbers()))
							.append("\n\n");
				}
				for (String note : e.getNotes()) {
					md.append("> ").append(oneLine(note)).append("\n\n");
				}
				for (JSONObject event : e.getEvents()) {
					// #1728: say that the text above is UnBBayes's rewrite, and of what
					md.append("**Rewritten by UnBBayes** (it named ")
							.append(event.optJSONArray("found") == null ? "" : String.join(", ",
									event.getJSONArray("found").toList().stream().map(String::valueOf)
											.toArray(String[]::new)))
							.append("): ").append(oneLine(event.optString("original"))).append("\n\n");
				}
			}
		}
		if (parts.networks) {
			md.append("## Network before\n\n").append(netBlock(log.getNetworkBefore()));
			md.append("## Network after\n\n").append(netBlock(networkAfter));
		}
		if (parts.systemPrompt && systemPrompt != null) {
			md.append("## The assistant's instructions\n\n```text\n").append(systemPrompt).append("\n```\n");
		}
		return redact(md.toString());
	}

	/**
	 * Writes the files into {@code folder}: {@code <base>.md}, {@code <base>.json} and, with
	 * {@link Parts#networks}, {@code <base>-before.net} and {@code <base>-after.net}.
	 *
	 * @param base the file name without extension, usually {@link #baseName}
	 */
	public Saved save(File folder, String base) throws IOException {
		if (!folder.isDirectory() && !folder.mkdirs()) {
			throw new IOException("could not create " + folder);
		}
		File md = new File(folder, base + ".md");
		File json = new File(folder, base + ".json");
		write(md, toMarkdown());
		write(json, toJSON().toString(2));
		File before = null;
		File after = null;
		if (parts.networks) {
			if (log.getNetworkBefore() != null) {
				before = new File(folder, base + "-before.net");
				write(before, redact(log.getNetworkBefore()));
			}
			if (networkAfter != null) {
				after = new File(folder, base + "-after.net");
				write(after, redact(networkAfter));
			}
		}
		return new Saved(md, json, before, after);
	}

	/** A file name for a save at {@code time}: {@code unbbayes-assistant-2026-12-14-093015}. */
	public static String baseName(long time) {
		SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ROOT);
		return "unbbayes-assistant-" + format.format(new Date(time));
	}

	/**
	 * Removes what must never be shared: the API key, the values of environment variables named
	 * like a key or token, and the home folder (written as {@code ~}).
	 */
	String redact(String text) {
		if (text == null) {
			return null;
		}
		String ret = text;
		if (apiKey != null && apiKey.trim().length() >= 4) {
			ret = ret.replace(apiKey.trim(), REDACTED);
		}
		if (environment != null) {
			for (Map.Entry<String, String> e : environment.entrySet()) {
				String value = e.getValue();
				if (value != null && value.length() >= 8 && SECRET_NAME.matcher(e.getKey()).matches()) {
					ret = ret.replace(value, REDACTED);
				}
			}
		}
		if (home != null && home.length() > 1) {
			// a home path also appears with forward slashes (in URLs) or escaped in JSON text
			for (String form : new String[] { home, home.replace('\\', '/'), home.replace("\\", "\\\\"),
					home.replace("/", "\\/") }) {
				ret = ret.replace(form, "~");
			}
		}
		return ret;
	}

	/** The network as .net text (NetIO's format), or null if there is none. */
	public static String netText(ProbabilisticNetwork net) {
		if (net == null) {
			return null;
		}
		try {
			File tmp = File.createTempFile("unbbayes-export", ".net");
			try {
				new NetIO().save(tmp, net);
				return new String(Files.readAllBytes(tmp.toPath()), StandardCharsets.UTF_8);
			} finally {
				tmp.delete();
			}
		} catch (Exception e) {
			return null;
		}
	}

	private static void write(File file, String text) throws IOException {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private static String iso(long time) {
		SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
		format.setTimeZone(TimeZone.getTimeZone("UTC"));
		return format.format(new Date(time));
	}

	private static Object nullable(Object value) {
		return value == null ? JSONObject.NULL : value;
	}

	private static String dash(String value) {
		return value == null || value.isEmpty() ? "-" : value;
	}

	private static String oneLine(String text) {
		return text == null ? "" : text.replace('\n', ' ');
	}

	/**
	 * The user's message as a Markdown quote, with a leading '#' escaped, so a heading typed in
	 * the message stays text and doesn't break the file's sections.
	 */
	private static String quote(String text) {
		String escaped = Pattern.compile("(?m)^(\\s*)#").matcher(text).replaceAll("$1\\\\#");
		Matcher m = Pattern.compile("(?m)^").matcher(escaped);
		return m.replaceAll("> ");
	}

	private static String netBlock(String net) {
		return net == null ? "(none)\n\n" : "```text\n" + net.trim() + "\n```\n\n";
	}
}
