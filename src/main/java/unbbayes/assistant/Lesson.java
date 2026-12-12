package unbbayes.assistant;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A lesson the assistant runs, built from a verified tutorial (issue #914). A lesson is a list
 * of steps; each says what to do, offers a hint, and has a checkpoint that code decides, not the
 * model ({@link LessonRun#check}). So a lesson goes the same on a small local model, a hosted
 * one, or with the model unreachable: the model only explains and answers questions.
 * <p>
 * Lessons are JSON files in {@value #FOLDER}, listed in order by {@code index.json}:
 * <pre>
 * {"id": "first-network",
 *  "title": {"en": "...", "pt": "..."}, "summary": {"en": "...", "pt": "..."},
 *  "tutorial": {"en": "https://...", "pt": "https://..."},
 *  "start": "empty" | "current" | "asia.net" (a network file in the same folder),
 *  "steps": [{"do": {"en": ..., "pt": ...}, "hint": {...}, "check": {"type": ...}}]}
 * </pre>
 * Texts are Markdown. The check types are listed in {@link LessonRun}.
 */
public final class Lesson {

	/** Where the lesson files are, on the classpath. */
	public static final String FOLDER = "/unbbayes/assistant/lessons/";
	/** Start with a new, empty network. */
	public static final String START_EMPTY = "empty";
	/** Start with the network the user has open (a new one if none is). */
	public static final String START_CURRENT = "current";

	private final JSONObject json;
	private final List<Step> steps;

	/** A lesson from its JSON; see the class comment for the format. */
	public Lesson(JSONObject json) {
		this.json = json;
		List<Step> list = new ArrayList<Step>();
		JSONArray array = json.getJSONArray("steps");
		for (int i = 0; i < array.length(); i++) {
			list.add(new Step(array.getJSONObject(i)));
		}
		steps = Collections.unmodifiableList(list);
	}

	/** Every lesson, in the order of {@code index.json}. */
	public static List<Lesson> all() {
		List<Lesson> ret = new ArrayList<Lesson>();
		JSONArray ids = new JSONObject(read("index.json")).getJSONArray("lessons");
		for (int i = 0; i < ids.length(); i++) {
			ret.add(load(ids.getString(i)));
		}
		return ret;
	}

	/**
	 * The lesson with this id.
	 *
	 * @throws IllegalArgumentException if there is none
	 */
	public static Lesson load(String id) {
		if (!id.matches("[a-z0-9-]+")) {
			throw new IllegalArgumentException("not a lesson id: " + id);
		}
		return new Lesson(new JSONObject(read(id + ".json")));
	}

	/** A file of the lessons folder as text (UTF-8). */
	static String read(String name) {
		try (InputStream in = Lesson.class.getResourceAsStream(FOLDER + name)) {
			if (in == null) {
				throw new IllegalArgumentException("no lesson file " + name);
			}
			return new String(readAll(in), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalArgumentException("cannot read lesson file " + name, e);
		}
	}

	private static byte[] readAll(InputStream in) throws IOException {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		for (int n; (n = in.read(buffer)) > 0;) {
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}

	public String getId() {
		return json.getString("id");
	}

	public String getTitle(Locale locale) {
		return text(json.getJSONObject("title"), locale);
	}

	public String getSummary(Locale locale) {
		return text(json.getJSONObject("summary"), locale);
	}

	/** The tutorial the lesson comes from, in the user's language when there is one. */
	public String getTutorial(Locale locale) {
		return text(json.getJSONObject("tutorial"), locale);
	}

	/** {@link #START_EMPTY}, {@link #START_CURRENT}, or a network file in {@link #FOLDER}. */
	public String getStart() {
		return json.optString("start", START_CURRENT);
	}

	public List<Step> getSteps() {
		return steps;
	}

	/** The text in the locale's language, or the English one. */
	static String text(JSONObject texts, Locale locale) {
		if (texts == null) {
			return "";
		}
		String lang = locale == null ? "en" : locale.getLanguage();
		return texts.has(lang) ? texts.getString(lang) : texts.optString("en", "");
	}

	/** One step of a lesson: what to do, a hint, and the checkpoint. */
	public static final class Step {
		private final JSONObject json;

		Step(JSONObject json) {
			this.json = json;
		}

		/** What the user does in this step (Markdown). */
		public String getDo(Locale locale) {
			return text(json.getJSONObject("do"), locale);
		}

		/** A hint for when they are stuck (Markdown), or "". */
		public String getHint(Locale locale) {
			return text(json.optJSONObject("hint"), locale);
		}

		/** The checkpoint; {@code {"type": "none"}} when the step only asks the user to read. */
		public JSONObject getCheck() {
			JSONObject check = json.optJSONObject("check");
			return check == null ? new JSONObject().put("type", "none") : check;
		}

		/** Whether the step only asks the user to read or try something, with nothing to check. */
		public boolean isReadOnly() {
			return "none".equals(getCheck().optString("type"));
		}
	}
}
