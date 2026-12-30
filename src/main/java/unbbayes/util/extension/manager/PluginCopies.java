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
import unbbayes.util.extension.loader.OwnPluginRegistry;

/**
 * Chooses which copy of each plug-in is loaded, when the plug-in folders hold more than one (#3421).
 * <p>
 * The newest copy wins, whichever folder it is in. If it can't be used, because something that it needs is missing or has
 * another version, the newest copy that can be used takes its place, and {@link Chosen#getUnusable()} names the ones above it. If
 * no copy can be used, the newest stays, and the usual check of the prerequisites says what is wrong with it.
 * <p>
 * From UnBBayes 5 on, a plug-in made for another major version can't be used (#2395), whatever its import of the core would
 * accept; see {@link #majorMadeFor(PluginDescriptor, String)}. The rule is here, and not in the framework that loads the
 * plug-ins, so that it is the same for each framework.
 * <p>
 * Only manifests are read. No plug-in is registered or started.
 */
final class PluginCopies {

	/** The first major version of the core that refuses plug-ins made for another one. */
	private static final int FIRST_STRICT_MAJOR = 5;

	/** Why a copy can't be used. */
	static final class Reason {

		private final PluginPrerequisite needed;
		private final int madeFor;
		private final boolean newer;
		private final String unsupportedForm;

		/** Our own loader doesn't support something in its manifest (#2395). */
		private Reason(String unsupportedForm) {
			this.needed = null;
			this.madeFor = 0;
			this.newer = false;
			this.unsupportedForm = unsupportedForm;
		}

		/** It needs something that isn't there or can't be used. */
		private Reason(PluginPrerequisite needed) {
			this.needed = needed;
			this.madeFor = 0;
			this.newer = false;
			this.unsupportedForm = null;
		}

		/** It was made for another major version of UnBBayes. */
		private Reason(int madeFor, int running) {
			this.needed = null;
			this.madeFor = madeFor;
			this.newer = madeFor > running;
			this.unsupportedForm = null;
		}

		/** @return what our loader doesn't support in the manifest, or null if it was refused for another reason */
		String getUnsupportedForm() {
			return unsupportedForm;
		}

		/** @return what the copy needs and doesn't get, or null if it was made for another UnBBayes */
		PluginPrerequisite getNeeded() {
			return needed;
		}

		/** @return whether the copy was made for another major version of UnBBayes */
		boolean isOtherMajor() {
			return needed == null && unsupportedForm == null;
		}

		/** @return the major version of UnBBayes that the copy was made for, if {@link #isOtherMajor()} */
		int getMadeFor() {
			return madeFor;
		}

		/** @return whether that version is newer than this UnBBayes, so that updating UnBBayes helps */
		boolean isForNewer() {
			return newer;
		}
	}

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
		private Reason reason;
		private boolean refused;
		/** the first reason for each copy above the chosen one; null if the framework refuses its manifest */
		private final List<Reason> missing = new ArrayList<Reason>();

		private Chosen(List<Copy> copies) {
			this.copies = copies;
		}

		/** @return the copy to load */
		Copy getCopy() {
			return copies.get(index);
		}

		/**
		 * @return the newer copies that can't be used, each with the first reason, or null if the framework refuses the manifest
		 * itself
		 */
		Map<Copy, Reason> getUnusable() {
			Map<Copy, Reason> unusable = new LinkedHashMap<Copy, Reason>();
			for (int i = 0; i < index; i++) {
				unusable.put(copies.get(i), missing.get(i));
			}
			return unusable;
		}

		/** @return whether the chosen copy was tried and can't be used, and no other one can */
		boolean isUnusable() {
			return unusable;
		}

		/** @return why, if {@link #isUnusable()}, or null if the framework refuses the manifest itself */
		Reason getReason() {
			return reason;
		}

		/**
		 * @return whether no copy may be loaded: the plug-in was made for another major version of UnBBayes, or it needs one that
		 * was
		 */
		boolean isRefused() {
			return refused;
		}

		/** @return the copies that aren't needed: older ones, or the same version again */
		List<Copy> getLeftOut() {
			return Collections.unmodifiableList(copies.subList(index + 1, copies.size()));
		}

		private boolean hasOthers() {
			return copies.size() > 1 && !noneFits;
		}

		private void next(Reason why) {
			if (index + 1 < copies.size()) {
				missing.add(why);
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
	private final String coreId;

	/** @param coreId the id of the core's own descriptor */
	PluginCopies(String coreId) {
		this.coreId = coreId;
	}

	/**
	 * The major version of UnBBayes that a plug-in was made for: the one its import of the core names. An import without a version,
	 * and a plug-in that doesn't import the core at all, count as made for UnBBayes 4, because all plug-ins of that time could be
	 * written like that.
	 */
	static int majorMadeFor(PluginDescriptor plugin, String coreId) {
		for (PluginPrerequisite needed : plugin.getPrerequisites()) {
			if (needed.getPluginId().equals(coreId)) {
				Version version = needed.getPluginVersion();
				return version == null || version.getMajor() == 0 ? 4 : version.getMajor();
			}
		}
		return 4;
	}

	/**
	 * The version is the one that the core was added with: on a reload, that of the running core, even if the core on the disk is
	 * another one by now, or is gone.
	 * @return the major version of the core if it refuses plug-ins made for another one, otherwise 0
	 */
	private int strictMajor(Map<String, Chosen> chosen) {
		Chosen core = chosen.get(coreId);
		int major = core == null ? 0 : core.getCopy().getVersion().getMajor();
		return major < FIRST_STRICT_MAJOR ? 0 : major;
	}

	/** @return whether there is a copy of this plug-in */
	boolean has(String id) {
		return copies.containsKey(id);
	}

	/** @return the version of the copy that was added first; null if there is none */
	Version versionOf(String id) {
		List<Copy> all = copies.get(id);
		return all == null ? null : all.get(0).getVersion();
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
			trying |= newestFirst.size() > 1
					|| (each.getKey().equals(coreId) && newestFirst.get(0).getVersion().getMajor() >= FIRST_STRICT_MAJOR);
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
	private boolean replaceUnusable(Map<String, Chosen> chosen, PluginRegistry registry) throws ManifestProcessingException {
		List<URL> manifests = new ArrayList<URL>();
		for (Chosen each : chosen.values()) {
			manifests.add(each.getCopy().manifest);
		}
		registry.register(manifests.toArray(new URL[0]));
		boolean refused = false;
		for (Map.Entry<String, Chosen> each : chosen.entrySet()) {
			if (each.getValue().hasOthers() && !isRegistered(registry, each.getKey())) {
				each.getValue().next(unsupported(registry, each.getKey()));
				refused = true;
			}
		}
		if (refused) {
			return true; // what needs one of these is looked at with its next copy
		}
		Map<String, Reason> unmet = findUnmet(registry.getPluginDescriptors(), strictMajor(chosen));
		for (Map.Entry<String, Chosen> each : chosen.entrySet()) {
			each.getValue().unusable = !each.getValue().hasOthers()
					&& (unmet.containsKey(each.getKey()) || !isRegistered(registry, each.getKey()));
			each.getValue().reason = unmet.containsKey(each.getKey()) ? unmet.get(each.getKey()) : unsupported(registry, each.getKey());
		}
		markRefused(chosen, registry, unmet);
		unmet.keySet().removeIf(id -> !chosen.containsKey(id) || !chosen.get(id).hasOthers());
		if (unmet.isEmpty()) {
			return false;
		}
		// one that needs another of these waits: it may fit once the other one has changed
		List<String> now = new ArrayList<String>(unmet.keySet());
		now.removeIf(id -> !unmet.get(id).isOtherMajor() && unmet.containsKey(unmet.get(id).getNeeded().getPluginId()));
		if (now.isEmpty()) {
			now.add(unmet.keySet().iterator().next()); // they need each other
		}
		for (String id : now) {
			chosen.get(id).next(unmet.get(id));
		}
		return true;
	}

	/** @return the reason if our own loader left the plug-in out for the form of its manifest, otherwise null */
	private static Reason unsupported(PluginRegistry registry, String id) {
		String form = registry instanceof OwnPluginRegistry ? ((OwnPluginRegistry) registry).getUnsupported().get(id) : null;
		return form == null || registry.isPluginDescriptorAvailable(id) ? null : new Reason(form);
	}

	/** The framework leaves out a manifest with a mistake, such as the same import twice, without an error. */
	private static boolean isRegistered(PluginRegistry registry, String id) {
		return registry.isPluginDescriptorAvailable(id)
				|| registry.getPluginFragments().stream().anyMatch(fragment -> fragment.getId().equals(id));
	}

	/** Marks the plug-ins made for another major version, and those that need one of them. */
	private static void markRefused(Map<String, Chosen> chosen, PluginRegistry registry, Map<String, Reason> unmet) {
		Map<String, Reason> refused = new LinkedHashMap<String, Reason>();
		unmet.forEach((id, reason) -> {
			if (reason.isOtherMajor()) {
				refused.put(id, reason);
			}
		});
		boolean added = !refused.isEmpty();
		while (added) {
			added = false;
			for (PluginDescriptor plugin : registry.getPluginDescriptors()) {
				for (PluginPrerequisite needed : plugin.getPrerequisites()) {
					if (!needed.isOptional() && refused.containsKey(needed.getPluginId()) && !refused.containsKey(plugin.getId())) {
						refused.put(plugin.getId(), new Reason(needed)); // also when something else is missing
						added = true;
					}
				}
			}
		}
		chosen.forEach((id, each) -> {
			each.refused = refused.containsKey(id);
			if (each.refused) {
				each.reason = refused.get(id);
			}
		});
	}

	/**
	 * @param strictMajor the only major version that a plug-in may be made for, or 0 for any
	 * @return each plug-in that can't be used, with the first reason: it was made for another UnBBayes, or a plug-in that it needs
	 * is missing, doesn't fit or can't be used either
	 */
	private Map<String, Reason> findUnmet(Collection<PluginDescriptor> plugins, int strictMajor) {
		Map<String, Reason> unmet = new LinkedHashMap<String, Reason>();
		if (strictMajor > 0) {
			for (PluginDescriptor plugin : plugins) {
				int madeFor = majorMadeFor(plugin, coreId);
				if (madeFor != strictMajor && !plugin.getId().equals(coreId)) {
					unmet.put(plugin.getId(), new Reason(madeFor, strictMajor));
				}
			}
		}
		Set<String> before;
		do {
			before = new HashSet<String>(unmet.keySet());
			for (PluginDescriptor plugin : plugins) {
				for (PluginPrerequisite needed : plugin.getPrerequisites()) {
					if (!needed.isOptional() && !unmet.containsKey(plugin.getId())
							&& (!needed.matches() || before.contains(needed.getPluginId()))) {
						unmet.put(plugin.getId(), new Reason(needed));
					}
				}
			}
		} while (unmet.size() > before.size());
		return unmet;
	}
}
