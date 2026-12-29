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
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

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

	/** Where the build puts the folders of <code>plugin-pages</code>. */
	static final String FOLDER = "unbbayes/plugin-pages/";

	private final Theme theme;
	private final boolean supported;
	private final JSONObject text;

	private PluginPage(JSONObject text) {
		if (text.getInt("format") != FORMAT) {
			throw new JSONException("format " + text.get("format"));
		}
		this.text = text;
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
		try {
			return new PluginPage(text);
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
					PluginPage page = in == null ? null : read(new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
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

	private static String in(JSONObject languages, Locale language) {
		return languages.optString(language.getLanguage(), languages.optString("en"));
	}
}
