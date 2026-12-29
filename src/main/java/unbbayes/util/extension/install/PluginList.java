package unbbayes.util.extension.install;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.java.plugin.registry.Version;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.extension.install.PluginInstallException.Kind;

/**
 * The published list of plug-ins. Its form is in <code>plugin-pages/README.md</code>, and the release tools make it
 * (<code>tools/release/plugin_list.py</code>).
 * <p>
 * <b>A list is there as a whole or not at all.</b> When something in it can't be read, there is an exception and no list, so that nobody
 * takes a plug-in that is missing here for one that isn't published, or for one without an update.
 * <p>
 * Fields that this UnBBayes doesn't know are left out: they don't change the format. The texts of the pages are read by the part that
 * shows them.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginList {

	/** The format that this UnBBayes knows. */
	static final int FORMAT = 1;

	/** Names and versions become names of folders. */
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*[A-Za-z0-9]");
	private static final Pattern VERSION = Pattern.compile("[0-9]+(\\.[0-9]+)+([-.][A-Za-z0-9]+)*");
	private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

	private final Map<String, List<PluginRelease>> plugins;
	private final Map<String, PluginPage> pages;

	private PluginList(Map<String, List<PluginRelease>> plugins, Map<String, PluginPage> pages) {
		this.plugins = plugins;
		this.pages = pages;
	}

	/**
	 * @param text the whole file
	 * @throws PluginInstallException {@link Kind#LIST_TOO_NEW} or {@link Kind#LIST_UNREADABLE}
	 */
	public static PluginList read(String text) throws PluginInstallException {
		try {
			JSONObject root = new JSONObject(text);
			int format = root.getInt("format");
			if (format > FORMAT) {
				throw new PluginInstallException(Kind.LIST_TOO_NEW, "The list of plug-ins has the format " + format
						+ ", and this UnBBayes knows " + FORMAT);
			}
			JSONObject plugins = root.getJSONObject("plugins");
			if (format != FORMAT || plugins.isEmpty()) { // the release tools never write one without plug-ins
				throw new JSONException("format " + format + " with " + plugins.length() + " plug-ins");
			}
			Map<String, List<PluginRelease>> all = new TreeMap<String, List<PluginRelease>>();
			Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
			for (String name : plugins.keySet()) {
				PluginPage page = plugins.getJSONObject(name).has("format") ? PluginPage.read(plugins.getJSONObject(name)) : null;
				if (page != null) { // texts that can't be read never keep anybody from an update
					pages.put(name, page);
				}
				List<PluginRelease> releases = new ArrayList<PluginRelease>();
				JSONArray versions = plugins.getJSONObject(name).getJSONArray("versions");
				for (int i = 0; i < versions.length(); i++) {
					releases.add(release(matching(NAME, name), versions.getJSONObject(i)));
				}
				releases.sort((a, b) -> Version.parse(b.getVersion()).compareTo(Version.parse(a.getVersion())));
				all.put(name, Collections.unmodifiableList(releases));
			}
			return new PluginList(all, pages);
		} catch (JSONException e) {
			throw new PluginInstallException(Kind.LIST_UNREADABLE, "The list of plug-ins can't be read: " + e.getMessage(), e);
		}
	}

	private static PluginRelease release(String name, JSONObject from) {
		Map<String, Version> contains = new LinkedHashMap<String, Version>();
		JSONObject inside = from.getJSONObject("contains");
		for (String id : inside.keySet()) {
			contains.put(id, version(inside.getString(id)));
		}
		Map<String, PluginNeed> needs = new LinkedHashMap<String, PluginNeed>();
		JSONObject needed = from.getJSONObject("needs");
		for (String id : needed.keySet()) {
			needs.put(id, need(needed.getJSONObject(id)));
		}
		long size = from.getLong("size");
		if (size <= 0 || contains.isEmpty()) {
			throw new JSONException(name + ": a ZIP with " + size + " bytes and " + contains.size() + " plug-ins");
		}
		return new PluginRelease(name, matching(VERSION, from.getString("version")), from.getString("file"), size,
				matching(SHA256, from.getString("sha256")), need(from.getJSONObject("unbbayes")), contains, needs, from.optJSONObject("whatsNew"));
	}

	private static PluginNeed need(JSONObject from) {
		return from.has("from") ? PluginNeed.from(version(from.getString("from")), from.getBoolean("sameMajor")) : PluginNeed.ANY;
	}

	/** {@link Version#parse} takes any text for a version, as 0.0.0. */
	private static Version version(String text) {
		return Version.parse(matching(VERSION, text));
	}

	private static String matching(Pattern form, String text) {
		if (!form.matcher(text).matches()) {
			throw new JSONException("\"" + text + "\" doesn't look like " + form);
		}
		return text;
	}

	/** Writes some releases in the form that {@link #read} reads. They have to come from a list, and there has to be one at least. */
	static JSONObject write(Collection<PluginRelease> releases) {
		JSONObject plugins = new JSONObject();
		for (PluginRelease each : releases) {
			if (!plugins.has(each.getName())) {
				plugins.put(each.getName(), new JSONObject().put("versions", new JSONArray()));
			}
			JSONObject contains = new JSONObject();
			each.getContains().forEach((id, version) -> contains.put(id, version.toString()));
			JSONObject needs = new JSONObject();
			each.getNeeds().forEach((id, need) -> needs.put(id, write(need)));
			plugins.getJSONObject(each.getName()).getJSONArray("versions").put(new JSONObject().put("version", each.getVersion())
					.put("unbbayes", write(each.getUnBBayes())).put("contains", contains).put("needs", needs).put("file", each.getFile())
					.put("size", each.getSize()).put("sha256", each.getSha256()).putOpt("whatsNew", each.getWhatsNew()));
		}
		return new JSONObject().put("format", FORMAT).put("plugins", plugins);
	}

	private static JSONObject write(PluginNeed need) {
		JSONObject text = new JSONObject();
		return need.getFrom() == null ? text : text.put("from", need.getFrom().toString()).put("sameMajor", need.isSameMajor());
	}

	/** @return the names of all plug-ins in the list, also of those without a version for UnBBayes 5 */
	public Collection<String> getNames() {
		return Collections.unmodifiableSet(plugins.keySet());
	}

	/** @return the newest texts of a plug-in; null if there are none that this UnBBayes can read */
	PluginPage getPage(String name) {
		return pages.get(name);
	}

	/** @return all versions of a plug-in, newest first; empty if there is none for UnBBayes 5 or newer, or no such plug-in */
	public List<PluginRelease> getReleases(String name) {
		return plugins.getOrDefault(name, Collections.<PluginRelease>emptyList());
	}

	/**
	 * @param core the version of the UnBBayes that is running
	 * @return the newest version that this UnBBayes can use; null if there is none. {@link #getReleases} may have a newer one, for a
	 *         newer UnBBayes, which is never offered as an update
	 */
	public PluginRelease getNewest(String name, Version core) {
		return getReleases(name).stream().filter(each -> each.getUnBBayes().allows(core)).findFirst().orElse(null);
	}

	/** @return the names of the ZIPs that hold this plug-in in some version */
	List<String> getNamesWith(String id) {
		List<String> names = new ArrayList<String>();
		plugins.forEach((name, releases) -> {
			if (releases.stream().anyMatch(each -> each.getContains().containsKey(id))) {
				names.add(name);
			}
		});
		return names;
	}
}
