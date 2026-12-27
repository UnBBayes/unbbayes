package unbbayes.util.extension.install;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * It changes as little as it can: an installed version that fits stays. A plug-in only stops if there is no way without that, and then as few as possible do. With a
 * very long list, not every way can be tried: then {@link #isCertain()} says so.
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

	private boolean possible = true;
	private boolean certain = true;

	private UpdatePlan(Collection<PluginRelease> wanted) {
		this.wanted = new ArrayList<PluginRelease>(wanted);
	}

	/**
	 * @param wanted what the user asks for, at most one version of each plug-in, and none that is older than the installed one
	 * @param installed the plug-ins that are in use, with those that are parts of UnBBayes. One that can't be used already isn't in
	 *            {@link #getStopping()}: the update doesn't stop it
	 * @param core the version of the UnBBayes that is running
	 * @return never null; see {@link #isPossible()} first
	 */
	public static UpdatePlan of(Collection<PluginRelease> wanted, Collection<InstalledPlugin> installed, PluginList list, Version core) {
		return of(wanted, installed, list, core, MOST_STEPS);
	}

	/** For tests: with fewer steps. */
	static UpdatePlan of(Collection<PluginRelease> wanted, Collection<InstalledPlugin> installed, PluginList list, Version core, int mostSteps) {
		Map<String, PluginRelease> chosen = new LinkedHashMap<String, PluginRelease>();
		for (PluginRelease each : wanted) {
			if (!each.getUnBBayes().allows(core)) {
				return notPossible(wanted, true);
			}
			chosen.put(each.getName(), each);
		}
		Search search = new Search(installed, list, core, chosen.size(), mostSteps);
		UpdatePlan plan = search.start(chosen, 0, false);
		if (plan != null) {
			return plan; // nothing stops, so there is nothing better
		}
		boolean certain = !search.gaveUp();
		plan = search.start(chosen, Integer.MAX_VALUE, false);
		certain &= !search.gaveUp();
		if (plan == null && !certain) { // it is soon found what stops if nothing else is updated for it
			plan = search.start(chosen, Integer.MAX_VALUE, true);
		}
		if (plan == null) {
			return notPossible(wanted, certain);
		}
		for (int fewer = 1; certain && fewer < plan.stopping.size(); fewer++) {
			UpdatePlan better = search.start(chosen, fewer, false);
			certain = !search.gaveUp();
			plan = better == null ? plan : better;
		}
		plan.certain = certain;
		return plan;
	}

	private static UpdatePlan notPossible(Collection<PluginRelease> wanted, boolean certain) {
		UpdatePlan plan = new UpdatePlan(wanted);
		plan.possible = false;
		plan.certain = certain;
		return plan;
	}

	/**
	 * @return false if the version asked for needs a newer UnBBayes, or the list has no version of a needed plug-in that fits. Then
	 *         nothing may be changed, and the plan names only what was asked for
	 */
	public boolean isPossible() {
		return possible;
	}

	/**
	 * @return false if the search ended before it had tried every way. Then don't say <i>would stop</i> or <i>isn't possible</i> as a fact:
	 *         there may be a way without that. What the plan would change is right all the same
	 */
	public boolean isCertain() {
		return certain;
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
		/** what each step looks up, see {@link #getHomes} and {@link #getUsable} */
		private final Map<String, List<String>> homes = new HashMap<String, List<String>>();
		private final Map<String, List<PluginRelease>> usable = new HashMap<String, List<PluginRelease>>();
		private final PluginList list;
		private final Version core;
		/** the chosen ones begin with what the user asked for */
		private final int wantedCount;
		private final int mostSteps;
		private int steps;
		private int mostStopping;
		private boolean atOnce;

		private Search(Collection<InstalledPlugin> installed, PluginList list, Version core, int wantedCount, int mostSteps) {
			this.wantedCount = wantedCount;
			this.mostSteps = mostSteps;
			this.list = list;
			this.core = core;
			for (InstalledPlugin each : installed) {
				this.installed.put(each.getId(), each);
				present.put(each.getId(), each.getVersion());
			}
			Function<String, Version> now = id -> this.installed.containsKey(id) ? present.get(id) : null;
			boolean changed = true;
			while (changed) { // one that can't be used can take others with it
				changed = this.installed.values().removeIf(each -> !isMet(each.getNeeds(), now));
			}
		}

		private static boolean isMet(Map<String, PluginNeed> needs, Function<String, Version> there) {
			return needs.entrySet().stream().allMatch(each -> each.getValue().allows(there.apply(each.getKey())));
		}

		/**
		 * @param mostStopping how many installed plug-ins may be given up
		 * @param atOnce whether they are given up without trying what would keep them
		 */
		private UpdatePlan start(Map<String, PluginRelease> chosen, int mostStopping, boolean atOnce) {
			steps = 0;
			this.mostStopping = mostStopping;
			this.atOnce = atOnce;
			return solve(chosen, Collections.<String>emptySet());
		}

		/**
		 * Meets one open need after the other, each with every version that could do it. Each round adds another plug-in to the chosen
		 * or to the stopped ones, so this ends.
		 * @return null if there is no way
		 */
		private UpdatePlan solve(Map<String, PluginRelease> chosen, Set<String> stopped) {
			if (++steps > mostSteps) {
				return null; // see gaveUp()
			}
			Open open = findOpen(chosen, stopped);
			if (open == null) {
				return plan(chosen, stopped);
			}
			boolean givenUp = open.stops != null && atOnce;
			for (PluginRelease way : givenUp ? Collections.<PluginRelease>emptyList() : open.ways) {
				Map<String, PluginRelease> more = new LinkedHashMap<String, PluginRelease>(chosen);
				more.put(way.getName(), way);
				UpdatePlan plan = solve(more, stopped);
				if (plan != null) {
					return plan;
				}
			}
			if (open.stops == null || stopped.size() >= mostStopping) {
				return null;
			}
			Set<String> more = new HashSet<String>(stopped);
			more.add(open.stops);
			return solve(chosen, more);
		}

		private boolean gaveUp() {
			return steps > mostSteps;
		}

		/** @return the open need with the fewest ways to meet it, so that a dead end shows at once; null if all needs are met */
		private Open findOpen(Map<String, PluginRelease> chosen, Set<String> stopped) {
			Map<String, Version> there = there(chosen, stopped);
			List<Open> all = new ArrayList<Open>();
			for (PluginRelease release : chosen.values()) {
				release.getNeeds().forEach((id, need) -> {
					if (!need.allows(there.get(id))) {
						all.add(new Open(null, ways(id, need, chosen, there.get(id))));
					}
				});
			}
			for (InstalledPlugin each : installed.values()) {
				String id = each.getId();
				if (stopped.contains(id)) {
					continue;
				}
				if (there.get(id) == null) { // it left its ZIP, and can come from another one, also in the same version
					all.add(new Open(id, ways(id, PluginNeed.ANY, chosen, null)));
				} else if (there.get(id) == each.getVersion()) { // the same object: not replaced
					Set<PluginRelease> ways = new LinkedHashSet<PluginRelease>();
					each.getNeeds().forEach((needed, need) -> {
						if (!need.allows(there.get(needed))) {
							ways.addAll(ways(needed, need, chosen, there.get(needed)));
						}
					});
					if (!isMet(each.getNeeds(), there::get)) {
						ways.addAll(ways(id, PluginNeed.ANY, chosen, each.getVersion()));
						all.add(new Open(id, new ArrayList<PluginRelease>(ways)));
					}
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
			return homes.computeIfAbsent(id, this::getHomes).stream()
					.anyMatch(name -> chosen.containsKey(name) && !chosen.get(name).getContains().containsKey(id));
		}

		/**
		 * @return the names of the ZIPs that an installed plug-in can have come with. If its version was published, only those that held
		 *         this version
		 */
		private List<String> getHomes(String id) {
			List<String> names = list.getNamesWith(id);
			List<String> homes = names.stream().filter(name -> list.getReleases(name).stream()
					.anyMatch(each -> present.get(id).equals(each.getContains().get(id)))).collect(Collectors.toList());
			return homes.isEmpty() ? names : homes;
		}

		/**
		 * @param there the version that doesn't fit; null if there is none. Only a newer one can help, because the newest is loaded
		 * @return the versions that bring this plug-in as it is needed, newest first
		 */
		private List<PluginRelease> ways(String id, PluginNeed need, Map<String, PluginRelease> chosen, Version there) {
			return usable.computeIfAbsent(id, this::getUsable).stream()
					.filter(each -> !chosen.containsKey(each.getName()) && need.allows(each.getContains().get(id)))
					.filter(each -> there == null || each.getContains().get(id).compareTo(there) > 0).collect(Collectors.toList());
		}

		/**
		 * @return the versions with this plug-in that this UnBBayes can use. None that would make an installed plug-in older: the newer
		 *         copy would still be loaded
		 */
		private List<PluginRelease> getUsable(String id) {
			return list.getNamesWith(id).stream().flatMap(name -> list.getReleases(name).stream())
					.filter(each -> each.getUnBBayes().allows(core) && each.getContains().containsKey(id))
					.filter(each -> each.getContains().entrySet().stream()
							.allMatch(one -> !present.containsKey(one.getKey()) || one.getValue().compareTo(present.get(one.getKey())) >= 0))
					.collect(Collectors.toList());
		}

		private UpdatePlan plan(Map<String, PluginRelease> chosen, Set<String> stopped) {
			List<PluginRelease> all = new ArrayList<PluginRelease>(chosen.values());
			UpdatePlan plan = new UpdatePlan(all.subList(0, wantedCount));
			for (PluginRelease each : all.subList(wantedCount, all.size())) {
				boolean isThere = each.getContains().keySet().stream().anyMatch(present::containsKey);
				(isThere ? plan.alsoUpdated : plan.alsoInstalled).add(each);
			}
			Map<String, Version> there = there(chosen, stopped);
			for (InstalledPlugin each : installed.values()) {
				if (!there.containsKey(each.getId())) { // one that was given up can have come back with something else
					plan.stopping.add(each);
				}
			}
			return plan;
		}
	}
}
