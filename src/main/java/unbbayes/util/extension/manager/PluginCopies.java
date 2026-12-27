package unbbayes.util.extension.manager;

import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.java.plugin.PluginManager.PluginLocation;
import org.java.plugin.registry.ManifestProcessingException;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;
import org.java.plugin.registry.Version;

import unbbayes.util.Debug;

/**
 * Chooses which copy of each plug-in is loaded, when the plug-in folders hold more than one (#3421).
 * <p>
 * The newest copy wins, whichever folder it is in. If it can't be used, because something that it needs is missing or has
 * another version, the newest copy that can be used takes its place, and {@link Chosen#getUnusable()} names the ones above it. If
 * no copy can be used, the newest stays, and the usual check of the prerequisites says what is wrong with it.
 * <p>
 * Only manifests are read. No plug-in is registered or started.
 */
final class PluginCopies {

	/** One copy of a plug-in: a folder or a ZIP. */
	static final class Copy {

		private final PluginLocation location;
		private final URL manifest;
		private final String path;
		private final Version version;

		Copy(PluginLocation location, String path, Version version) {
			this.location = location;
			this.manifest = location.getManifestLocation();
			this.path = path;
			this.version = version;
		}

		/** One that is running. It is only there for what needs it. */
		Copy(URL manifest, Version version) {
			this.location = null;
			this.manifest = manifest;
			this.path = manifest.getPath();
			this.version = version;
		}

		boolean isAt(URL manifest) {
			return this.manifest.toString().equals(manifest.toString()); // equals of a URL may ask the network
		}

		PluginLocation getLocation() {
			return location;
		}

		String getPath() {
			return path;
		}

		Version getVersion() {
			return version;
		}
	}

	/** What was chosen for one plug-in. */
	static final class Chosen {

		private final List<Copy> copies;
		private int index;
		private boolean noneFits;
		/** whether the last try found that the chosen copy, which has no other one to give way to, can't be used */
		private boolean unusable;
		private PluginPrerequisite reason;
		/** the first prerequisite that isn't met, for each copy above the chosen one; null if the framework refuses its manifest */
		private final List<PluginPrerequisite> missing = new ArrayList<PluginPrerequisite>();

		private Chosen(List<Copy> copies) {
			this.copies = copies;
		}

		/** @return the copy to load */
		Copy getCopy() {
			return copies.get(index);
		}

		/**
		 * @return the newer copies that can't be used, with the first thing that each one needs and doesn't get, or null if the
		 * framework refuses the manifest itself
		 */
		Map<Copy, PluginPrerequisite> getUnusable() {
			Map<Copy, PluginPrerequisite> unusable = new LinkedHashMap<Copy, PluginPrerequisite>();
			for (int i = 0; i < index; i++) {
				unusable.put(copies.get(i), missing.get(i));
			}
			return unusable;
		}

		/** @return whether the chosen copy was tried and can't be used, and no other one can */
		boolean isUnusable() {
			return unusable;
		}

		/** @return why, if {@link #isUnusable()}: what it needs and doesn't get, or null if the framework refuses the manifest itself */
		PluginPrerequisite getReason() {
			return reason;
		}

		/** @return the copies that aren't needed: older ones, or the same version again */
		List<Copy> getLeftOut() {
			return Collections.unmodifiableList(copies.subList(index + 1, copies.size()));
		}

		private boolean hasOthers() {
			return copies.size() > 1 && !noneFits;
		}

		private void next(PluginPrerequisite needed) {
			if (index + 1 < copies.size()) {
				missing.add(needed);
				index++;
			} else {
				noneFits = true;
				first();
			}
		}

		private void first() {
			index = 0;
			missing.clear();
		}
	}

	private final Map<String, List<Copy>> copies = new LinkedHashMap<String, List<Copy>>();

	/** @return whether there is a copy of this plug-in */
	boolean has(String id) {
		return copies.containsKey(id);
	}

	/** Adds a copy. Of two with the same version, the one that was added first counts. */
	void add(String id, Copy copy) {
		copies.computeIfAbsent(id, key -> new ArrayList<Copy>()).add(copy);
	}

	/** From now on this is the only copy of the plug-in, because it is running. */
	void setOnly(String id, Copy copy) {
		copies.put(id, new ArrayList<Copy>(Collections.singletonList(copy)));
	}

	/**
	 * @param registries makes an empty registry, to try a choice in
	 * @param tryAlways whether to try it also if there is one copy of each plug-in, for {@link Chosen#isUnusable()}
	 * @return the choice for each plug-in, by its id, in the order in which the plug-ins were added
	 */
	Map<String, Chosen> choose(Supplier<PluginRegistry> registries, boolean tryAlways) {
		Map<String, Chosen> chosen = new LinkedHashMap<String, Chosen>();
		boolean trying = tryAlways;
		for (Map.Entry<String, List<Copy>> each : copies.entrySet()) {
			List<Copy> newestFirst = new ArrayList<Copy>(each.getValue());
			newestFirst.sort((a, b) -> b.getVersion().compareTo(a.getVersion())); // keeps the order of equal versions
			chosen.put(each.getKey(), new Chosen(newestFirst));
			trying |= newestFirst.size() > 1;
		}
		try {
			// each round goes on with one copy at least, or finds that none fits, so this ends
			while (trying && replaceUnusable(chosen, registries.get())) {
				continue;
			}
		} catch (ManifestProcessingException | RuntimeException e) {
			// the check is only a help: without it the newest copies are loaded, and loading them reports the error
			Debug.println(PluginCopies.class, "Could not check which copies of the plug-ins can be used", e);
			chosen.values().forEach(Chosen::first);
		}
		return chosen;
	}

	/**
	 * Tries the choice, and goes on to the next copy of the plug-ins that can't be used.
	 * @return whether something has changed
	 */
	private static boolean replaceUnusable(Map<String, Chosen> chosen, PluginRegistry registry) throws ManifestProcessingException {
		List<URL> manifests = new ArrayList<URL>();
		for (Chosen each : chosen.values()) {
			manifests.add(each.getCopy().manifest);
		}
		registry.register(manifests.toArray(new URL[0]));
		boolean refused = false;
		for (Map.Entry<String, Chosen> each : chosen.entrySet()) {
			if (each.getValue().hasOthers() && !isRegistered(registry, each.getKey())) {
				each.getValue().next(null);
				refused = true;
			}
		}
		if (refused) {
			return true; // what needs one of these is looked at with its next copy
		}
		Map<String, PluginPrerequisite> unmet = findUnmet(registry.getPluginDescriptors());
		for (Map.Entry<String, Chosen> each : chosen.entrySet()) {
			each.getValue().unusable = !each.getValue().hasOthers()
					&& (unmet.containsKey(each.getKey()) || !isRegistered(registry, each.getKey()));
			each.getValue().reason = unmet.get(each.getKey());
		}
		unmet.keySet().removeIf(id -> !chosen.containsKey(id) || !chosen.get(id).hasOthers());
		if (unmet.isEmpty()) {
			return false;
		}
		// one that needs another of these waits: it may fit once the other one has changed
		List<String> now = new ArrayList<String>(unmet.keySet());
		now.removeIf(id -> unmet.containsKey(unmet.get(id).getPluginId()));
		if (now.isEmpty()) {
			now.add(unmet.keySet().iterator().next()); // they need each other
		}
		for (String id : now) {
			chosen.get(id).next(unmet.get(id));
		}
		return true;
	}

	/** The framework leaves out a manifest with a mistake, such as the same import twice, without an error. */
	private static boolean isRegistered(PluginRegistry registry, String id) {
		return registry.isPluginDescriptorAvailable(id)
				|| registry.getPluginFragments().stream().anyMatch(fragment -> fragment.getId().equals(id));
	}

	/** @return each plug-in that can't be used, with the first plug-in that it needs and that is missing, doesn't fit or can't be used either */
	private static Map<String, PluginPrerequisite> findUnmet(Collection<PluginDescriptor> plugins) {
		Map<String, PluginPrerequisite> unmet = new LinkedHashMap<String, PluginPrerequisite>();
		Set<String> before;
		do {
			before = new HashSet<String>(unmet.keySet());
			for (PluginDescriptor plugin : plugins) {
				for (PluginPrerequisite needed : plugin.getPrerequisites()) {
					if (!needed.isOptional() && !unmet.containsKey(plugin.getId())
							&& (!needed.matches() || before.contains(needed.getPluginId()))) {
						unmet.put(plugin.getId(), needed);
					}
				}
			}
		} while (unmet.size() > before.size());
		return unmet;
	}
}
