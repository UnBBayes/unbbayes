package unbbayes.util.extension.install;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.java.plugin.registry.Version;

/**
 * What else changes when plug-ins are installed or updated, known before anything is downloaded. All of it is offered together:
 * <ul>
 * <li>the other plug-ins that the new versions need, missing ones or newer versions of installed ones;</li>
 * <li>newer versions of installed plug-ins that need the old version of an updated one, and would stop with the new one;</li>
 * <li>{@link #getStopping()}: the installed plug-ins that would stop, and have no version that fits. The user has to read their names
 * before the update, and decides.</li>
 * </ul>
 * It changes as little as it can: an installed version that fits stays. A plug-in only stops if there is no way without that.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class UpdatePlan {

	/** Enough for any real list. It only keeps a strange one from taking forever. */
	private static final int MOST_STEPS = 20000;

	private final List<PluginRelease> wanted;
	private final List<PluginRelease> alsoUpdated = new ArrayList<PluginRelease>();
	private final List<PluginRelease> alsoInstalled = new ArrayList<PluginRelease>();
	private final List<InstalledPlugin> stopping = new ArrayList<InstalledPlugin>();

	private UpdatePlan(List<PluginRelease> wanted) {
		this.wanted = wanted;
	}

	/**
	 * @param wanted what the user asks for, at most one version of each plug-in
	 * @param installed the plug-ins that are in use, with those that are parts of UnBBayes. One that can't be used already isn't in
	 *            {@link #getStopping()}: the update doesn't stop it
	 * @param core the version of the UnBBayes that is running
	 * @return null if it isn't possible: the version asked for needs a newer UnBBayes, or the list has no version of a needed plug-in that fits
	 */
	public static UpdatePlan of(Collection<PluginRelease> wanted, Collection<InstalledPlugin> installed, PluginList list, Version core) {
		Map<String, PluginRelease> chosen = new LinkedHashMap<String, PluginRelease>();
		for (PluginRelease each : wanted) {
			if (!each.getUnBBayes().allows(core)) {
				return null;
			}
			chosen.put(each.getName(), each);
		}
		Search search = new Search(installed, list, core, chosen.size());
		UpdatePlan plan = search.solve(chosen, Collections.<String>emptySet(), false);
		if (plan == null) {
			search.steps = 0;
			plan = search.solve(chosen, Collections.<String>emptySet(), true);
		}
		return plan;
	}

	/** @return what the user asked for */
	public List<PluginRelease> getWanted() {
		return Collections.unmodifiableList(wanted);
	}

	/** @return the installed plug-ins that are updated with it: <i>Also updates Learning.</i> */
	public List<PluginRelease> getAlsoUpdated() {
		return Collections.unmodifiableList(alsoUpdated);
	}

	/** @return the plug-ins that aren't installed yet and come with it: <i>Also installs Learning.</i> */
	public List<PluginRelease> getAlsoInstalled() {
		return Collections.unmodifiableList(alsoInstalled);
	}

	/** @return the installed plug-ins that stop, without a version that fits. <b>Name them before the update.</b> Mostly empty */
	public List<InstalledPlugin> getStopping() {
		return Collections.unmodifiableList(stopping);
	}

	/** One plug-in whose need isn't met, and what could change that. */
	private static final class Open {

		private final String stops;
		private final List<PluginRelease> ways;

		/** @param stops the id of the installed plug-in that would stop; null if a new version needs something */
		private Open(String stops, List<PluginRelease> ways) {
			this.stops = stops;
			this.ways = ways;
		}
	}

	private static final class Search {

		/** those that can be used now */
		private final Map<String, InstalledPlugin> installed = new LinkedHashMap<String, InstalledPlugin>();
		/** all versions that are there, also those that can't be used */
		private final Map<String, Version> present = new HashMap<String, Version>();
		private final PluginList list;
		private final Version core;
		/** the chosen ones begin with what the user asked for */
		private final int wantedCount;
		private int steps;

		private Search(Collection<InstalledPlugin> installed, PluginList list, Version core, int wantedCount) {
			this.wantedCount = wantedCount;
			this.list = list;
			this.core = core;
			for (InstalledPlugin each : installed) {
				this.installed.put(each.getId(), each);
				present.put(each.getId(), each.getVersion());
			}
			Function<String, Version> usable = id -> this.installed.containsKey(id) ? present.get(id) : null;
			boolean changed = true;
			while (changed) { // one that can't be used can take others with it
				changed = this.installed.values().removeIf(each -> !isMet(each.getNeeds(), usable));
			}
		}

		private static boolean isMet(Map<String, PluginNeed> needs, Function<String, Version> there) {
			return needs.entrySet().stream().allMatch(each -> each.getValue().allows(there.apply(each.getKey())));
		}

		/**
		 * Meets one open need after the other, each with every version that could do it. Each round adds another plug-in to the chosen
		 * or to the stopped ones, so this ends.
		 * @return null if there is no way
		 */
		private UpdatePlan solve(Map<String, PluginRelease> chosen, Set<String> stopped, boolean mayStop) {
			if (++steps > MOST_STEPS) {
				return null;
			}
			Open open = findOpen(chosen, stopped);
			if (open == null) {
				return plan(chosen, stopped);
			}
			for (PluginRelease way : open.ways) {
				Map<String, PluginRelease> more = new LinkedHashMap<String, PluginRelease>(chosen);
				more.put(way.getName(), way);
				UpdatePlan plan = solve(more, stopped, mayStop);
				if (plan != null) {
					return plan;
				}
			}
			if (open.stops == null || !mayStop) {
				return null;
			}
			Set<String> more = new HashSet<String>(stopped);
			more.add(open.stops);
			return solve(chosen, more, true);
		}

		/** @return the open need with the fewest ways to meet it, so that a dead end shows at once; null if all needs are met */
		private Open findOpen(Map<String, PluginRelease> chosen, Set<String> stopped) {
			Map<String, Version> there = there(chosen, stopped);
			List<Open> all = new ArrayList<Open>();
			for (PluginRelease release : chosen.values()) {
				release.getNeeds().forEach((id, need) -> {
					if (!need.allows(there.get(id))) {
						all.add(new Open(null, ways(id, need, chosen, false)));
					}
				});
			}
			for (InstalledPlugin each : installed.values()) {
				if (there.get(each.getId()) == each.getVersion() && !isMet(each.getNeeds(), there::get)) { // the same object: not replaced
					all.add(new Open(each.getId(), ways(each.getId(), PluginNeed.ANY, chosen, true)));
				}
			}
			return all.stream().min((a, b) -> Integer.compare(a.ways.size(), b.ways.size())).orElse(null);
		}

		/** @return the version of each plug-in after the update. As at the start of UnBBayes, the newest copy counts */
		private Map<String, Version> there(Map<String, PluginRelease> chosen, Set<String> stopped) {
			Map<String, Version> there = new HashMap<String, Version>();
			for (InstalledPlugin each : installed.values()) {
				if (!stopped.contains(each.getId()) && !isDropped(each.getId(), chosen)) {
					there.put(each.getId(), each.getVersion());
				}
			}
			for (PluginRelease release : chosen.values()) {
				release.getContains().forEach((id, version) -> there.merge(id, version, (old, now) -> now.compareTo(old) > 0 ? now : old));
			}
			return there;
		}

		/** A new version of a ZIP takes the old one's place, and it can hold fewer plug-ins. */
		private boolean isDropped(String id, Map<String, PluginRelease> chosen) {
			List<String> names = list.getNamesWith(id);
			return names.stream().anyMatch(chosen::containsKey)
					&& names.stream().noneMatch(name -> chosen.containsKey(name) && chosen.get(name).getContains().containsKey(id));
		}

		/**
		 * @param newer whether the version that is installed doesn't help
		 * @return the versions that this UnBBayes can use and that bring this plug-in as it is needed, newest first. None that would
		 *         make an installed plug-in older: the newer copy would still be loaded
		 */
		private List<PluginRelease> ways(String id, PluginNeed need, Map<String, PluginRelease> chosen, boolean newer) {
			return list.getNamesWith(id).stream().filter(name -> !chosen.containsKey(name))
					.flatMap(name -> list.getReleases(name).stream())
					.filter(each -> each.getUnBBayes().allows(core) && need.allows(each.getContains().get(id)))
					.filter(each -> !newer || each.getContains().get(id).compareTo(present.get(id)) > 0)
					.filter(each -> each.getContains().entrySet().stream()
							.allMatch(one -> !present.containsKey(one.getKey()) || one.getValue().compareTo(present.get(one.getKey())) >= 0))
					.collect(Collectors.toList());
		}

		private UpdatePlan plan(Map<String, PluginRelease> chosen, Set<String> stopped) {
			List<PluginRelease> all = new ArrayList<PluginRelease>(chosen.values());
			UpdatePlan plan = new UpdatePlan(new ArrayList<PluginRelease>(all.subList(0, wantedCount)));
			for (PluginRelease each : all.subList(wantedCount, all.size())) {
				boolean isThere = each.getContains().keySet().stream().anyMatch(present::containsKey);
				(isThere ? plan.alsoUpdated : plan.alsoInstalled).add(each);
			}
			for (InstalledPlugin each : installed.values()) {
				if (stopped.contains(each.getId()) || isDropped(each.getId(), chosen)) {
					plan.stopping.add(each);
				}
			}
			return plan;
		}
	}
}
