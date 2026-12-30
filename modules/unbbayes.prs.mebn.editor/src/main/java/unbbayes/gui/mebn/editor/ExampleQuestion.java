package unbbayes.gui.mebn.editor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;

/**
 * The question to try that an example comes with (#4747, <i>A question to try</i> in {@code docs/design/mebn-editor-2.md}),
 * as the {@code question} of its entry in {@code examples.json}. Core doesn't read it: it only says which example a window
 * came from, and the list is in that example's folder or above it.
 */
final class ExampleQuestion {

	private static final String LIST = "examples.json";
	/** How far above an example its list is looked for. */
	private static final int LEVELS = 5;

	/** The question, in the program's language. */
	final String text;
	/** The name of the resident node it asks about. */
	final String node;
	/** The entities, one for each argument of the node. */
	final List<String> arguments;
	/** The evidence it is asked with; null if it needs none. */
	final File evidence;

	private ExampleQuestion(String text, String node, List<String> arguments, File evidence) {
		this.text = text;
		this.node = node;
		this.arguments = arguments;
		this.evidence = evidence;
	}

	/** @return the question of the example installed at this place; null if its list has none or can't be read */
	static ExampleQuestion of(File example, Locale locale) {
		try {
			File wanted = example.getCanonicalFile();
			File folder = wanted.getParentFile();
			for (int level = 0; level < LEVELS && folder != null; level++, folder = folder.getParentFile()) {
				File list = new File(folder, LIST);
				if (list.isFile()) {
					return read(folder, list, wanted, locale);
				}
			}
		} catch (IOException | JSONException e) { // the example still opens, without a question
			Debug.println(ExampleQuestion.class, "Could not read the question of " + example, e);
		}
		return null;
	}

	private static ExampleQuestion read(File folder, File list, File wanted, Locale locale) throws IOException {
		JSONArray entries = new JSONObject(new String(Files.readAllBytes(list.toPath()), StandardCharsets.UTF_8))
				.getJSONArray("examples");
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.getJSONObject(i);
			JSONObject question = entry.optJSONObject("question");
			if (question == null || !wanted.equals(new File(folder, entry.optString("file")).getCanonicalFile())) {
				continue;
			}
			JSONObject texts = question.getJSONObject("text");
			String text = texts.optString("pt".equals(locale.getLanguage()) ? "pt" : "en", texts.getString("en"));
			List<String> arguments = new ArrayList<String>();
			JSONArray names = question.getJSONArray("arguments");
			for (int j = 0; j < names.length(); j++) {
				arguments.add(names.getString(j));
			}
			String path = question.optString("evidence");
			File evidence = path.isEmpty() ? null : new File(folder, path).getCanonicalFile();
			// as for the examples: only files of the plug-in's own folder
			if (evidence != null && !(evidence.isFile() && evidence.getPath().startsWith(folder.getCanonicalPath() + File.separator))) {
				return null;
			}
			return new ExampleQuestion(text, question.getString("node"), arguments, evidence);
		}
		return null;
	}
}
