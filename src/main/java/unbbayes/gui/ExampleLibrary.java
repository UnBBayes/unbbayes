package unbbayes.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;

/**
 * Reads what File &gt; Open Example shows from an examples folder: the app's own or a plug-in's (#2905).
 * <p>
 * The folder's {@value #LIST_FILE} names the examples, in the order it wants, with a name and one line in English and
 * Portuguese:
 * <pre>{"examples": [{"file": "bn/net/asia.net", "name": {"en": "Chest clinic", "pt": "..."},
 *   "description": {"en": "Is it cancer, tuberculosis or bronchitis?", "pt": "..."}, "nodes": 8}]}</pre>
 * {@code nodes}, how many nodes it has, can be left out; so can {@code size}, a text of the same kind that says how large it
 * is in the words of its plug-in, such as <i>8 MFrags</i>, shown instead of the nodes (#4747); and so can {@code evidence}: a list of evidence that comes with the
 * example, each with a {@code file}, a {@code name} and a {@code description} of the same kind (#4741). Such a file follows the
 * rules of {@code file}: one that is missing or outside the folder is left out.
 * {@code file} is inside the folder, and may itself be a folder for a model made of several files. Files that are not on
 * the list are not shown. A folder without a list, or with one that cannot be read, shows every file UnBBayes can open, by
 * file name. Nothing here throws: one bad list never hides the other examples.
 */
final class ExampleLibrary {

	/** The list, at the top of an examples folder. */
	static final String LIST_FILE = "examples.json";

	/** One example. */
	static final class Example {
		private final File file;
		private final String name;
		private final String description;

		private final int nodes;
		private final ExamplePicture picture;
		private List<OpenedExample.Evidence> evidence = Collections.emptyList();
		private String size = "";

		Example(File file, String name, String description) {
			this(file, name, description, 0);
		}

		Example(File file, String name, String description, int nodes) {
			this(file, name, description, nodes, null);
		}

		Example(File file, String name, String description, int nodes, ExamplePicture picture) {
			this.picture = picture;
			this.file = file;
			this.name = name;
			this.description = description;
			this.nodes = nodes;
		}

		/** @return the sets of evidence that its list names for it; empty if it names none */
		List<OpenedExample.Evidence> getEvidence() {
			return evidence;
		}

		/** @return the small picture of its network, or null if its list has none */
		ExamplePicture getPicture() {
			return picture;
		}

		/** @return how large it is, in its plug-in's words; empty if its list doesn't say */
		String getSize() {
			return size;
		}

		/** @return how many nodes it has, or 0 if its list doesn't say */
		int getNodes() {
			return nodes;
		}

		/** @return where the example is installed; a folder for a model made of several files */
		File getFile() {
			return file;
		}

		/** @return the name to show, in the user's language */
		String getName() {
			return name;
		}

		/** @return one line about it, in the user's language; empty for a folder without a list */
		String getDescription() {
			return description;
		}

		/** @return whether the name, the description or the file name contains the query, ignoring case */
		boolean matches(String query) {
			String q = query.trim().toLowerCase(Locale.ROOT);
			return (name + "\n" + description + "\n" + file.getName()).toLowerCase(Locale.ROOT).contains(q);
		}
	}

	/** The examples of the app or of one plug-in, under its name. */
	static final class Group {
		private final String name;
		private final List<Example> examples;

		Group(String name, List<Example> examples) {
			this.name = name;
			this.examples = examples;
		}

		String getName() {
			return name;
		}

		List<Example> getExamples() {
			return examples;
		}
	}

	private ExampleLibrary() {
	}

	/**
	 * @param folder an examples folder; may not exist
	 * @param extensions the file extensions UnBBayes can open, without the dot, for a folder without a list
	 * @param locale the user's language; anything but Portuguese gives English
	 * @return the examples of the folder, in the order of its list, or by file name without one; empty if there are none
	 */
	static List<Example> read(File folder, Collection<String> extensions, Locale locale) {
		if (folder == null || !folder.isDirectory()) {
			return Collections.emptyList();
		}
		File list = new File(folder, LIST_FILE);
		if (list.isFile()) {
			try {
				return readList(folder, list, locale);
			} catch (IOException e) {
				Debug.println(ExampleLibrary.class, "Could not read " + list + ": showing the files instead", e);
			} catch (JSONException e) {
				Debug.println(ExampleLibrary.class, "Could not read " + list + ": showing the files instead", e);
			}
		}
		return byFileName(folder, extensions);
	}

	private static List<Example> readList(File folder, File list, Locale locale) throws IOException {
		JSONArray entries = new JSONObject(new String(Files.readAllBytes(list.toPath()), StandardCharsets.UTF_8))
				.getJSONArray("examples");
		String top = folder.getCanonicalPath() + File.separator;
		List<Example> examples = new ArrayList<Example>();
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.optJSONObject(i);
			String path = (entry == null) ? "" : entry.optString("file");
			File file = ofFolder(folder, top, path);
			if (file == null) {
				Debug.println(ExampleLibrary.class, "Ignored entry " + (i + 1) + " of " + list
						+ ": no such file in this folder: " + path);
				continue;
			}
			String name = text(entry, "name", locale);
			Example example = new Example(file, name.isEmpty() ? file.getName() : name, text(entry, "description", locale),
					entry.optInt("nodes"), ExamplePicture.of(entry.optJSONObject("picture")));
			example.size = text(entry, "size", locale);
			example.evidence = evidence(folder, top, list, entry.optJSONArray("evidence"), locale);
			examples.add(example);
		}
		return examples;
	}

	/**
	 * @return the file at the path in the folder, or null if there is none. A list only names files of its own folder: one
	 *         from elsewhere (../, a link) is not of this plug-in
	 */
	private static File ofFolder(File folder, String top, String path) throws IOException {
		File file = new File(folder, path);
		return path.isEmpty() || !file.exists() || !file.getCanonicalPath().startsWith(top) ? null : file;
	}

	private static List<OpenedExample.Evidence> evidence(File folder, String top, File list, JSONArray entries, Locale locale)
			throws IOException {
		List<OpenedExample.Evidence> evidence = new ArrayList<OpenedExample.Evidence>();
		for (int i = 0; entries != null && i < entries.length(); i++) {
			JSONObject entry = entries.optJSONObject(i);
			String path = (entry == null) ? "" : entry.optString("file");
			File file = ofFolder(folder, top, path);
			if (file == null || !file.isFile()) {
				Debug.println(ExampleLibrary.class, "Ignored evidence of " + list + ": no such file in this folder: " + path);
				continue;
			}
			String name = text(entry, "name", locale);
			evidence.add(new OpenedExample.Evidence(file, name.isEmpty() ? file.getName() : name, text(entry, "description", locale)));
		}
		return evidence;
	}

	/** @return the text in the user's language, else in English, else empty */
	private static String text(JSONObject entry, String key, Locale locale) {
		JSONObject texts = entry.optJSONObject(key);
		if (texts == null) {
			return "";
		}
		String english = texts.optString("en");
		return "pt".equals(locale.getLanguage()) ? texts.optString("pt", english) : english;
	}

	private static List<Example> byFileName(File folder, Collection<String> extensions) {
		List<File> files = new ArrayList<File>();
		collect(folder, extensions, files);
		List<Example> examples = new ArrayList<Example>();
		for (File file : files) {
			boolean twice = false;
			for (File other : files) {
				twice |= other != file && other.getName().equals(file.getName());
			}
			// two files of the same name: say which folder each is in
			String name = twice ? folder.toURI().relativize(file.toURI()).getPath() : file.getName();
			examples.add(new Example(file, name, ""));
		}
		Collections.sort(examples, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
		return examples;
	}

	private static void collect(File folder, Collection<String> extensions, List<File> into) {
		File[] children = folder.listFiles();
		if (children == null) {
			return; // not readable
		}
		for (File child : children) {
			String name = child.getName();
			if (name.startsWith(".")) {
				continue;
			}
			if (child.isDirectory()) {
				collect(child, extensions, into);
			} else {
				for (String extension : extensions) {
					if (name.toLowerCase(Locale.ROOT).endsWith("." + extension.toLowerCase(Locale.ROOT))) {
						into.add(child);
						break;
					}
				}
			}
		}
	}
}
