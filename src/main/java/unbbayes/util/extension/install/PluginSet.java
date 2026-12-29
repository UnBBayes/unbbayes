package unbbayes.util.extension.install;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.java.plugin.registry.Version;

/**
 * Which plug-ins work together after some changes are made. It goes by the rules of the loader: the newest copy of a plug-in counts, and
 * if it can't be used, the next one.
 */
final class PluginSet {

	/** A copy that is there, or a release that comes. */
	private static final class Unit {

		private final PluginCopy copy;
		private final WaitingChange change;
		private final PluginNeed unbbayes;
		private final Map<String, Version> contains;
		private final Map<String, PluginNeed> needs;

		private Unit(PluginCopy copy) {
			this.copy = copy;
			this.change = null;
			this.unbbayes = copy.getUnBBayes();
			this.contains = copy.getContains();
			this.needs = copy.getNeeds();
		}

		private Unit(WaitingChange change) {
			this.copy = null;
			this.change = change;
			this.unbbayes = change.getRelease().getUnBBayes();
			this.contains = change.getRelease().getContains();
			this.needs = change.getRelease().getNeeds();
		}
	}

	/** What can be used after some changes. */
	private final class State {

		private final Map<String, Unit> used = new LinkedHashMap<String, Unit>();
		/** those that would be used if they got what they need */
		private final Set<Unit> broken = new LinkedHashSet<Unit>();
		private final List<Unit> all = new ArrayList<Unit>();

		private State(Collection<WaitingChange> changes) {
			Set<String> replaced = new HashSet<String>();
			for (WaitingChange each : changes) {
				replaced.add(each.getKey());
				if (each.getRelease() != null) {
					all.add(new Unit(each));
				}
			}
			for (PluginCopy each : copies) {
				if (!each.isChangeable() || !replaced.contains(each.getKey())) {
					all.add(new Unit(each));
				}
			}
			List<Unit> usable = new ArrayList<Unit>(all);
			usable.removeIf(each -> !each.unbbayes.allows(core));
			boolean changed = true;
			while (changed) { // one that can't be used can take others with it, or an older copy takes its place
				used.clear();
				for (Unit unit : usable) {
					unit.contains.forEach((id, version) -> used.merge(id, unit,
							(old, now) -> now.contains.get(id).compareTo(old.contains.get(id)) > 0 ? now : old));
				}
				Set<Unit> without = new LinkedHashSet<Unit>();
				for (Unit unit : new LinkedHashSet<Unit>(used.values())) {
					if (!missing(unit).isEmpty()) {
						without.add(unit);
					}
				}
				broken.addAll(without);
				changed = usable.removeAll(without);
			}
		}

		private List<String> missing(Unit unit) {
			List<String> missing = new ArrayList<String>();
			unit.needs.forEach((id, need) -> {
				if (!need.allows(used.containsKey(id) ? used.get(id).contains.get(id) : null)) {
					missing.add(id);
				}
			});
			return missing;
		}
	}

	private final List<PluginCopy> copies;
	private final Version core;
	/** what doesn't work already. No change is to blame for it */
	private final Set<PluginCopy> brokenBefore = new HashSet<PluginCopy>();

	/** @param copies all that are there, in the order in which the loader takes the first of two with the same version */
	PluginSet(Collection<PluginCopy> copies, Version core) {
		this.copies = new ArrayList<PluginCopy>(copies);
		this.core = core;
		for (Unit each : new State(Collections.<WaitingChange>emptyList()).broken) {
			brokenBefore.add(each.copy);
		}
	}

	/** @return the copy with this key that a change replaces; null if there is none */
	PluginCopy getCopy(String key) {
		return copies.stream().filter(each -> each.isChangeable() && each.getKey().equals(key)).findFirst().orElse(null);
	}

	/** @return the copies that UnBBayes can use now, by the id of each plug-in in them */
	Map<String, PluginCopy> getUsed() {
		return getUsed(Collections.<WaitingChange>emptyList());
	}

	/** @return the copies that UnBBayes can use after these changes. A plug-in that a new release brings isn't in it */
	Map<String, PluginCopy> getUsed(Collection<WaitingChange> changes) {
		Map<String, PluginCopy> used = new LinkedHashMap<String, PluginCopy>();
		new State(changes).used.forEach((id, unit) -> {
			if (unit.copy != null) {
				used.put(id, unit.copy);
			}
		});
		return used;
	}

	/** @return all copies, in the order in which the loader looks at them */
	List<PluginCopy> getCopies() {
		return Collections.unmodifiableList(copies);
	}

	/** @return the plug-ins that are there after these changes, for {@link UpdatePlan} */
	List<InstalledPlugin> getInstalled(Collection<WaitingChange> changes) {
		State state = new State(changes);
		Map<String, InstalledPlugin> all = new LinkedHashMap<String, InstalledPlugin>();
		state.used.forEach((id, unit) -> all.put(id, new InstalledPlugin(id, unit.contains.get(id), unit.needs)));
		for (Unit unit : state.all) { // one that can't be used is there too, so that its next version is an update and not a new plug-in
			unit.contains.forEach((id, version) -> {
				InstalledPlugin other = all.get(id);
				if (!state.used.containsKey(id) && (other == null || version.compareTo(other.getVersion()) > 0)) {
					Map<String, PluginNeed> needs = new LinkedHashMap<String, PluginNeed>(unit.needs);
					if (!unit.unbbayes.allows(core)) {
						needs.put(PluginCopy.CORE, unit.unbbayes); // no plug-in has this id, so the need is never met
					}
					all.put(id, new InstalledPlugin(id, version, needs));
				}
			});
		}
		return new ArrayList<InstalledPlugin>(all.values());
	}

	/** @return whether everything works that worked before, and everything new too */
	boolean isWorking(Collection<WaitingChange> changes) {
		return getTakenBackWith(changes, Collections.<String>emptySet()).isEmpty();
	}

	/**
	 * What can't stay when some changes aren't made, whether the user takes them back or a file is in use: a new version that needs one
	 * of them, and a change that would leave an old version without what it needs.
	 * @param keys the changes that aren't made
	 * @return them and those that can't be made without them, by key. Without all of these, the rest works
	 */
	Set<String> getTakenBackWith(Collection<WaitingChange> changes, Collection<String> keys) {
		Set<String> back = new LinkedHashSet<String>(keys);
		Set<PluginCopy> notToBlame = new HashSet<PluginCopy>(brokenBefore);
		while (true) { // each round takes back one more, or finds one more that isn't to blame on a change
			List<WaitingChange> left = new ArrayList<WaitingChange>(changes);
			left.removeIf(each -> back.contains(each.getKey()));
			State state = new State(left);
			Set<String> stops = new HashSet<String>();
			left.forEach(each -> stops.addAll(each.getStops()));
			Set<String> more = new LinkedHashSet<String>();
			for (Unit unit : state.all) {
				if (unit.change != null && !unit.unbbayes.allows(core)) {
					more.add(unit.change.getKey());
				}
			}
			PluginCopy blameless = null;
			for (Unit unit : state.broken) {
				if (unit.change != null) {
					more.add(unit.change.getKey());
				} else if (!notToBlame.contains(unit.copy) && Collections.disjoint(stops, unit.contains.keySet())) {
					Set<String> causes = causes(left, state, unit);
					more.addAll(causes);
					blameless = causes.isEmpty() ? unit.copy : blameless;
				}
			}
			if (more.isEmpty() && blameless == null) {
				return back;
			}
			back.addAll(more);
			if (more.isEmpty()) {
				notToBlame.add(blameless);
			}
		}
	}

	/**
	 * @return the changes that take away what a plug-in needs, or bring another version of it. If what it needs is unchanged and stopped
	 *         itself, it is what stopped that one, and so on: the user may have agreed to that one, but not to this
	 */
	private Set<String> causes(List<WaitingChange> changes, State state, Unit stopped) {
		Set<String> causes = new LinkedHashSet<String>();
		Set<String> seen = new HashSet<String>();
		Deque<String> missing = new ArrayDeque<String>(state.missing(stopped));
		while (!missing.isEmpty()) {
			String id = missing.remove();
			if (!seen.add(id)) {
				continue;
			}
			boolean isChanged = false;
			for (WaitingChange each : changes) {
				PluginCopy old = getCopy(each.getKey());
				if (old != null && old.getContains().containsKey(id)
						|| each.getRelease() != null && each.getRelease().getContains().containsKey(id)) {
					causes.add(each.getKey());
					isChanged = true;
				}
			}
			if (!isChanged) {
				state.broken.stream().filter(each -> each.contains.containsKey(id)).forEach(each -> missing.addAll(state.missing(each)));
			}
		}
		return causes;
	}

	/** @return the copies that work now, and don't after these changes */
	List<PluginCopy> getStoppedBy(Collection<WaitingChange> changes) {
		List<PluginCopy> stopped = new ArrayList<PluginCopy>();
		for (Unit each : new State(changes).broken) {
			if (each.copy != null && !brokenBefore.contains(each.copy)) {
				stopped.add(each.copy);
			}
		}
		return stopped;
	}
}
