package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;

/**
 * What the message at the start of UnBBayes 5 remembers (#4072), in <code>.told.json</code> in UnBBayes' own folder for plug-ins: what it named
 * last, so that it comes back only when that has changed, and which plug-ins the user removed.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class StartMemory {

	private static final String FILE = ".told.json";

	private final File file;
	private final Set<String> told = new LinkedHashSet<String>();
	private final Set<String> removed = new LinkedHashSet<String>();

	private StartMemory(File folder) {
		this.file = new File(folder, FILE);
	}

	/** @return what is remembered; nothing if the file isn't there or can't be read */
	public static StartMemory read(File folder) {
		StartMemory memory = new StartMemory(folder);
		if (memory.file.isFile()) {
			try {
				JSONObject text = new JSONObject(new String(Files.readAllBytes(memory.file.toPath()), StandardCharsets.UTF_8));
				add(memory.told, text, "told");
				add(memory.removed, text, "removed");
			} catch (IOException | JSONException e) {
				Debug.println(StartMemory.class, "Can't read " + memory.file, e);
			}
		}
		return memory;
	}

	private static void add(Set<String> to, JSONObject text, String key) {
		if (text.has(key)) {
			text.getJSONArray(key).forEach(each -> to.add(String.valueOf(each)));
		}
	}

	/**
	 * @return the plug-ins that the message names: installed, with a problem, and not removed by the user. The newest copy of one is in use, or
	 *         nothing is said; see "The first start of UnBBayes 5" in docs/design/plugin-manager.md
	 */
	public List<PluginEntry> named(PluginShelf shelf) {
		return shelf.getEntries().stream().filter(each -> each.isInstalled() && each.getProblem() != null && !isRemoved(each))
				.sorted(Comparator.comparing(PluginEntry::getId)).collect(Collectors.toList());
	}

	/** @return whether the user removed this plug-in, and what is there of it is the copy that stayed then */
	public boolean isRemoved(PluginEntry entry) {
		return removed.contains(entry.getId() + " " + entry.getVersion());
	}

	/** @return whether the message has something to say that it didn't say before */
	public boolean isNews(List<PluginEntry> named) {
		return !named.isEmpty() && !told.equals(keys(named));
	}

	/** Remembers that the message has named these. */
	public void tell(List<PluginEntry> named) {
		told.clear();
		told.addAll(keys(named));
		write();
	}

	/** @return each plug-in that is named, its version and what is wrong */
	private static Set<String> keys(List<PluginEntry> named) {
		return named.stream().map(each -> each.getId() + " " + each.getVersion() + " " + each.getProblem())
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	/**
	 * @return for each plug-in that the user removed, <code>NAME VERSION</code> of each copy that stayed; another version that is added later, also by
	 *         hand, is named again
	 */
	public Set<String> getRemoved() {
		return removed;
	}

	/** Writes it. If the folder can't be written, the message comes back at the next start, which does no harm. */
	public void write() {
		try {
			Files.createDirectories(file.getParentFile().toPath());
			Files.write(file.toPath(), new JSONObject().put("told", told).put("removed", removed).toString().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			Debug.println(StartMemory.class, "Can't write " + file, e);
		}
	}
}
