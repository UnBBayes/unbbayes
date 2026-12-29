package unbbayes.util.extension.install;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.java.plugin.registry.Version;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;

/**
 * What the plug-in manager says about a published plug-in: its name, its sentence and its theme, from <code>plugin-pages</code> (#4060).
 * UnBBayes has a copy inside, so that they can be read without the internet, and the published list can bring newer ones. The form is
 * described in <code>plugin-pages/README.md</code>. All texts are plain text.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginPage {

	/** Where a plug-in stands in the lists, in this order. */
	public enum Theme {
		LEARN, MODELS, CALCULATE, TOOLS
	}

	/** The form that this UnBBayes knows. */
	private static final int FORMAT = 1;
	private static final int MOST_SCREENSHOTS = 3;

	/** Where the build puts the folders of <code>plugin-pages</code>. */
	static final String FOLDER = "unbbayes/plugin-pages/";

	private final Theme theme;
	private final boolean supported;
	private final JSONObject text;
	/** where it is inside UnBBayes; null if it comes from the list */
	private final String folder;

	private PluginPage(JSONObject text, String folder) {
		if (text.getInt("format") != FORMAT) {
			throw new JSONException("format " + text.get("format"));
		}
		this.text = text;
		this.folder = folder;
		// one that a later UnBBayes brought in counts as the one that promises least
		this.theme = theme(text.getString("theme"));
		this.supported = "supported".equals(text.getString("status"));
		for (String each : new String[] { "name", "sentence" }) {
			text.getJSONObject(each).getString("en");
		}
	}

	private static Theme theme(String name) {
		for (Theme each : Theme.values()) {
			if (each.name().toLowerCase(Locale.ROOT).equals(name)) {
				return each;
			}
		}
		return Theme.TOOLS;
	}

	/** @return null if this UnBBayes can't read it: then the texts that it came with are shown */
	static PluginPage read(JSONObject text) {
		return read(text, null);
	}

	/** @param folder where it is inside UnBBayes, with a slash at its end; null if it comes from the list */
	static PluginPage read(JSONObject text, String folder) {
		try {
			return new PluginPage(text, folder);
		} catch (JSONException e) {
			Debug.println(PluginPage.class, "Can't read the texts of a plug-in: " + e.getMessage());
			return null;
		}
	}

	/** @return the texts inside UnBBayes, by the name of the ZIP; empty if they can't be read */
	static Map<String, PluginPage> readAll() {
		ClassLoader loader = PluginPage.class.getClassLoader();
		URL folder = loader.getResource(FOLDER);
		if (folder == null) {
			return Collections.emptyMap();
		}
		Map<String, PluginPage> all = new TreeMap<String, PluginPage>();
		try {
			for (String name : names(folder)) {
				try (InputStream in = loader.getResourceAsStream(FOLDER + name + "/page.json")) {
					PluginPage page = in == null ? null : read(new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)), FOLDER + name + "/");
					if (page != null) {
						all.put(name, page);
					}
				}
			}
		} catch (IOException | JSONException e) {
			Debug.println(PluginPage.class, "Can't read " + folder, e);
		}
		return all;
	}

	/** @return the names of the folders in it, in the jar or in the classes of a build */
	private static Iterable<String> names(URL folder) throws IOException {
		Set<String> names = new TreeSet<String>();
		if (folder.openConnection() instanceof JarURLConnection) {
			JarURLConnection jar = (JarURLConnection) folder.openConnection();
			jar.getJarFile().stream().map(each -> each.getName()).filter(each -> each.startsWith(FOLDER) && each.endsWith("/page.json"))
					.forEach(each -> names.add(each.substring(FOLDER.length(), each.length() - "/page.json".length())));
		} else {
			try (DirectoryStream<Path> all = Files.newDirectoryStream(Paths.get(URI.create(folder.toString())))) {
				for (Path each : all) {
					if (Files.isRegularFile(each.resolve("page.json"))) {
						names.add(each.getFileName().toString());
					}
				}
			}
		}
		return names;
	}

	public Theme getTheme() {
		return theme;
	}

	/** @return false if it is experimental: it can still change, and some parts may not work */
	public boolean isSupported() {
		return supported;
	}

	public String getName(Locale language) {
		return in(text.getJSONObject("name"), language);
	}

	public String getSentence(Locale language) {
		return in(text.getJSONObject("sentence"), language);
	}

	/** @return what UnBBayes can't install and the user has to know before, such as <i>Calculating also needs a server.</i>; null if nothing */
	public String getAlsoNeeds(Locale language) {
		JSONObject needs = text.optJSONObject("alsoNeeds");
		JSONObject line = needs == null ? null : needs.optJSONObject("beforeInstall");
		return line == null ? null : in(line, language);
	}

	/** @return the plug-in that it became part of; null if it is one of its own */
	String getReplacedBy() {
		return text.optString("replacedBy", null);
	}

	/** @return what <i>Experimental</i> means for this one; null if it is supported */
	public String getExperimental(Locale language) {
		return isSupported() ? null : in(text, "experimental", language);
	}

	/** @return one or two paragraphs about what it is good for; empty if the texts have none */
	public List<String> getGoodFor(Locale language) {
		return paragraphs(text.optJSONObject("goodFor"), language);
	}

	/** @return the name to look for in UnBBayes, such as <i>Learning</i>; null if there is none, and then the place says enough */
	public String getItem(Locale language) {
		return in(text.optJSONObject("where"), "item", language);
	}

	/** @return where that shows, such as <i>in the Tools menu</i>; null if the texts don't say it */
	public String getPlace(Locale language) {
		return in(text.optJSONObject("where"), "place", language);
	}

	/** @return its tutorial, as a path in our repository; null if it has none */
	public String getTutorial(Locale language) {
		return in(text, "tutorial", language);
	}

	/** @return the name of what it also needs, such as <i>A PostgreSQL server</i>; null if nothing */
	public String getAlsoNeeded(Locale language) {
		return in(text.optJSONObject("alsoNeeds"), "what", language);
	}

	/** @return the page that says how to set up what it also needs, as a path in our repository; null if there is none */
	public String getHowTo(Locale language) {
		return in(text.optJSONObject("alsoNeeds"), "howTo", language);
	}

	/** @return the endings of the files that it opens, such as <code>.mln</code>; mostly empty */
	public List<String> getReads() {
		return texts(text.optJSONArray("reads"));
	}

	/**
	 * @param version the installed one, or the one that would be installed; null if nobody knows it, and then every sentence counts
	 * @return what somebody has to know before using that version; mostly empty
	 */
	public List<String> getGoodToKnow(String version, Locale language) {
		List<String> all = new ArrayList<String>();
		JSONArray sentences = text.optJSONArray("goodToKnow");
		for (int i = 0; sentences != null && i < sentences.length(); i++) {
			JSONObject each = sentences.optJSONObject(i);
			String sentence = each == null ? "" : in(each, language);
			String last = each == null ? "" : each.optString("upTo");
			boolean isOver = version != null && !last.isEmpty() && Version.parse(version).compareTo(Version.parse(last)) > 0;
			if (!sentence.isEmpty() && !isOver) {
				all.add(sentence);
			}
		}
		return all;
	}

	/** @return up to three, in their order; without those that this UnBBayes can't show */
	public List<PluginScreenshot> getScreenshots(Locale language) {
		List<PluginScreenshot> all = new ArrayList<PluginScreenshot>();
		JSONArray from = text.optJSONArray("screenshots");
		for (int i = 0; from != null && i < Math.min(from.length(), MOST_SCREENSHOTS); i++) {
			PluginScreenshot each = PluginScreenshot.read(from.opt(i), folder, language);
			if (each != null) {
				all.add(each);
			}
		}
		return all;
	}

	/** @return what is new in a version, from the texts inside UnBBayes; empty if there is nothing */
	List<String> getWhatsNew(String version, Locale language) {
		if (folder == null || version == null || !version.matches("[0-9.]+")) {
			return Collections.emptyList();
		}
		try (InputStream in = PluginPage.class.getClassLoader().getResourceAsStream(folder + "whats-new/" + version + ".json")) {
			return in == null ? Collections.<String>emptyList()
					: paragraphs(new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)), language);
		} catch (IOException | JSONException e) {
			Debug.println(PluginPage.class, "Can't read what is new in " + folder + version, e);
			return Collections.emptyList();
		}
	}

	/** @return the texts of one language, or the English ones; empty if there are none. Also for {@link PluginRelease#getWhatsNew} */
	static List<String> paragraphs(JSONObject languages, Locale language) {
		if (languages == null) {
			return Collections.emptyList();
		}
		List<String> own = texts(languages.optJSONArray(language.getLanguage()));
		return own.isEmpty() ? texts(languages.optJSONArray("en")) : own;
	}

	/** Leaves out what isn't a text: the page can do without it, and a later UnBBayes may know what it is. */
	private static List<String> texts(JSONArray from) {
		List<String> all = new ArrayList<String>();
		for (int i = 0; from != null && i < from.length(); i++) {
			if (from.opt(i) instanceof String && !from.getString(i).trim().isEmpty()) {
				all.add(from.getString(i));
			}
		}
		return all;
	}

	private static String in(JSONObject from, String field, Locale language) {
		JSONObject languages = from == null ? null : from.optJSONObject(field);
		String found = languages == null ? "" : in(languages, language);
		return found.isEmpty() ? null : found;
	}

	private static String in(JSONObject languages, Locale language) {
		return languages.optString(language.getLanguage(), languages.optString("en"));
	}
}
