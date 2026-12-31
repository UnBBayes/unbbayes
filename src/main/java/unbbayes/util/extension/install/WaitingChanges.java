package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.java.plugin.registry.Version;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What waits for the restart: the plug-ins to install, to update and to remove. <b>It is always a set that works together:</b> what needs
 * each other is added, taken back and removed together.
 * <p>
 * Nothing here touches a plug-in that is installed. {@link PluginExchange} does that at the next start, from what {@link #save()} wrote.
 * <p>
 * Only one UnBBayes may do this at a time, see {@link PluginFolderLock#mayChange()}. Read the changes after asking there: the other
 * UnBBayes may have saved some before it was closed.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class WaitingChanges {

	static final String CHANGES = "changes.json";
	private static final int FORMAT = 1;

	/** What goes with a plug-in that the user wants to remove. */
	public static final class Removal {

		private final List<PluginCopy> removed;
		private final List<WaitingChange> takenBack;
		private final List<PluginCopy> stopping;

		private Removal(List<PluginCopy> removed, List<WaitingChange> takenBack, List<PluginCopy> stopping) {
			this.removed = Collections.unmodifiableList(removed);
			this.takenBack = Collections.unmodifiableList(takenBack);
			this.stopping = Collections.unmodifiableList(stopping);
		}

		/** @return the plug-in, and then those that need it: <i>Remove Learning and 2 others?</i> */
		public List<PluginCopy> getRemoved() {
			return removed;
		}

		/** @return the waiting changes that aren't made then, because they need it */
		public List<WaitingChange> getTakenBack() {
			return takenBack;
		}

		/** @return the plug-ins that stop and can't be removed here, such as one that came with UnBBayes. <b>Name them before.</b> Mostly empty */
		public List<PluginCopy> getStopping() {
			return stopping;
		}
	}

	private final Path arriving;
	private final Disk disk;
	private final PluginSet set;
	/** in the order in which they were added */
	private final Map<String, WaitingChange> changes = new LinkedHashMap<String, WaitingChange>();

	/**
	 * @param plugins the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param others the plug-ins in the other folders that UnBBayes loads, see {@link PluginCopy#readOtherFolder(File)}
	 * @param core the version of the UnBBayes that is running
	 * @throws IOException if what waits can't be read. That is an error, and not an empty set
	 */
	public WaitingChanges(File plugins, Collection<PluginCopy> others, Version core) throws IOException {
		this(plugins, others, core, new Disk());
	}

	WaitingChanges(File plugins, Collection<PluginCopy> others, Version core, Disk disk) throws IOException {
		this.arriving = plugins.toPath().toAbsolutePath().normalize().resolve(PluginInstaller.ARRIVING);
		this.disk = disk;
		List<PluginCopy> copies = new ArrayList<PluginCopy>(others);
		copies.addAll(PluginCopy.readUserFolder(plugins));
		this.set = new PluginSet(copies, core);
		for (WaitingChange each : read(arriving)) {
			changes.put(each.getKey(), each);
		}
	}

	/** @return what waits, in the order in which it was added */
	public List<WaitingChange> getChanges() {
		return new ArrayList<WaitingChange>(changes.values());
	}

	/** @return the change of this plug-in; null if none waits */
	public WaitingChange get(String key) {
		return changes.get(key);
	}

	/** @return the plug-ins that are there after the restart. The next {@link UpdatePlan} starts from them */
	public List<InstalledPlugin> getInstalled() {
		return set.getInstalled(changes.values());
	}

	PluginSet getSet() {
		return set;
	}

	/**
	 * Adds everything that an update or an installation brings with it. The files can be downloaded before or after:
	 * {@link #save()} leaves out what isn't ready.
	 * <p>
	 * A change that waited and that the plan stops is taken back, because it would never be made: {@link UpdatePlan#getStopping()} names it.
	 * @param plan made with {@link #getInstalled()}
	 * @return the changes that were taken back; mostly empty
	 * @throws IllegalArgumentException if it isn't {@link UpdatePlan#isPossible()}
	 */
	public List<WaitingChange> add(UpdatePlan plan) {
		if (!plan.isPossible()) {
			throw new IllegalArgumentException(plan.getWanted() + " can't be installed");
		}
		List<String> asked = plan.getWanted().stream().map(PluginRelease::getName).collect(Collectors.toList());
		List<String> stops = plan.getStopping().stream().map(InstalledPlugin::getId).collect(Collectors.toList());
		plan.getWanted().forEach(each -> add(each, true, Collections.<String>emptyList(), stops));
		plan.getAlsoUpdated().forEach(each -> add(each, false, asked, stops));
		plan.getAlsoInstalled().forEach(each -> add(each, false, asked, stops));
		List<WaitingChange> back = new ArrayList<WaitingChange>();
		Set<String> broken = set.getTakenBackWith(changes.values(), Collections.<String>emptySet());
		while (!broken.isEmpty()) { // without one of them, an older copy counts again, so each round looks anew
			String key = broken.iterator().next();
			back.addAll(getTakenBackWith(key));
			takeBack(key);
			broken = set.getTakenBackWith(changes.values(), Collections.<String>emptySet());
		}
		return back;
	}

	private void add(PluginRelease release, boolean asked, List<String> broughtBy, List<String> stops) {
		String key = release.getName();
		WaitingChange before = changes.remove(key);
		Set<String> by = new LinkedHashSet<String>(broughtBy);
		Set<String> stopping = new LinkedHashSet<String>(stops);
		boolean wasAsked = false;
		if (before != null && before.getRelease() != null) { // one that waited to be removed has nothing to say any more
			by.addAll(before.getBroughtBy());
			stopping.addAll(before.getStops());
			wasAsked = before.isAsked();
		}
		PluginCopy old = set.getCopy(key);
		// one of UnBBayes itself isn't replaced, but to the user this is an update of it all the same (#4943)
		PluginCopy brought = old == null ? set.getUsed().get(key) : null;
		changes.put(key, new WaitingChange(key, key, old == null ? null : old.getVersion(), brought == null ? null : brought.getVersion(),
				release, asked || wasAsked, by, stopping, null));
	}

	/**
	 * @param copy one that {@link PluginCopy#isChangeable()}, and that no change waits for: that one is taken back instead
	 * @return what goes with it, before anything is changed
	 */
	public Removal getRemovedWith(PluginCopy copy) {
		Map<String, PluginCopy> removed = new LinkedHashMap<String, PluginCopy>();
		removed.put(copy.getKey(), copy);
		Set<String> back = new LinkedHashSet<String>();
		Set<PluginCopy> stopping = new LinkedHashSet<PluginCopy>();
		while (true) { // each round adds one more to one of the three
			List<WaitingChange> after = after(removed.values(), back, stopping);
			boolean more = false;
			for (PluginCopy each : set.getStoppedBy(after)) {
				if (Collections.disjoint(stops(changes.values()), each.getContains().keySet())) { // the user knows about those
					more |= each.isChangeable() ? removed.putIfAbsent(each.getKey(), each) == null : stopping.add(each);
				}
			}
			if (!more) {
				Set<String> keys = removed.keySet();
				// a removal itself is never what is taken back: that would mean that nothing can be removed
				Set<String> without = set.getTakenBackWith(after, Collections.<String>emptySet());
				without.removeAll(keys);
				more = back.addAll(without);
			}
			if (!more) {
				return new Removal(new ArrayList<PluginCopy>(removed.values()),
						back.stream().map(changes::get).collect(Collectors.toList()), new ArrayList<PluginCopy>(stopping));
			}
		}
	}

	private List<WaitingChange> after(Collection<PluginCopy> removed, Set<String> back, Collection<PluginCopy> stopping) {
		Map<String, WaitingChange> after = new LinkedHashMap<String, WaitingChange>(changes);
		after.keySet().removeAll(back);
		Set<String> stops = new LinkedHashSet<String>();
		stopping.forEach(each -> stops.addAll(each.getContains().keySet()));
		String asked = null;
		for (PluginCopy each : removed) {
			after.put(each.getKey(), new WaitingChange(each.getKey(), each.getName(), each.getVersion(), null, null, asked == null,
					asked == null ? Collections.<String>emptyList() : Collections.singletonList(asked), stops, null));
			asked = asked == null ? each.getKey() : asked;
		}
		return new ArrayList<WaitingChange>(after.values());
	}

	private static Set<String> stops(Collection<WaitingChange> changes) {
		return changes.stream().flatMap(each -> each.getStops().stream()).collect(Collectors.toSet());
	}

	/** Removes a plug-in at the restart, with everything in {@link #getRemovedWith(PluginCopy)}. */
	public void remove(PluginCopy copy) {
		if (!copy.isChangeable()) {
			throw new IllegalArgumentException(copy + " isn't in the user's folder");
		}
		replaceAll(getChangesAfter(getRemovedWith(copy)));
	}

	/** @return what would wait after this removal. Nothing is changed yet */
	List<WaitingChange> getChangesAfter(Removal removal) {
		Set<String> back = removal.getTakenBack().stream().map(WaitingChange::getKey).collect(Collectors.toSet());
		return after(removal.getRemoved(), back, removal.getStopping());
	}

	/**
	 * @return what <i>Undo</i> takes back, that change first: those that need it, and those that only came with it and that nobody else
	 *         needs. It is the same when a download fails: then none of these is installed
	 */
	public List<WaitingChange> getTakenBackWith(String key) {
		if (!changes.containsKey(key)) {
			return Collections.emptyList();
		}
		Set<String> back = set.getTakenBackWith(changes.values(), Collections.singleton(key));
		boolean more = true;
		while (more) {
			more = false;
			for (WaitingChange each : changes.values()) {
				if (!back.contains(each.getKey()) && isOnlyFor(each, back)) {
					Set<String> with = new LinkedHashSet<String>(back);
					with.add(each.getKey());
					with = set.getTakenBackWith(changes.values(), with);
					// if one that the user asked for would go too, it is needed, and stays
					if (with.stream().allMatch(one -> back.contains(one) || isOnlyFor(changes.get(one), back))) {
						more |= back.addAll(with);
						break;
					}
				}
			}
		}
		return back.stream().map(changes::get).collect(Collectors.toList());
	}

	private static boolean isOnlyFor(WaitingChange change, Set<String> keys) {
		return !change.isAsked() && keys.containsAll(change.getBroughtBy());
	}

	/** Takes back everything in {@link #getTakenBackWith(String)}. */
	public void takeBack(String key) {
		Set<String> back = getTakenBackWith(key).stream().map(WaitingChange::getKey).collect(Collectors.toSet());
		replaceAll(getChanges().stream().filter(each -> !back.contains(each.getKey())).collect(Collectors.toList()));
	}

	private void replaceAll(Collection<WaitingChange> now) {
		Set<String> keys = now.stream().map(WaitingChange::getKey).collect(Collectors.toSet());
		changes.clear();
		for (WaitingChange each : now) { // nobody else can bring back one that is gone
			changes.put(each.getKey(), each.withBroughtBy(each.getBroughtBy().stream().filter(keys::contains).collect(Collectors.toList())));
		}
	}

	/**
	 * Writes down what the next start has to do. A change whose files aren't ready yet is left out of the file, with those that need it. So
	 * when UnBBayes is closed during a download, what is ready stays and works.
	 * @return the changes whose own files aren't ready. If one isn't being downloaded either, say so: it won't be made
	 * @throws IOException if it wasn't saved. The next start then does what was saved before
	 */
	public List<WaitingChange> save() throws IOException {
		synchronized (PluginInstaller.MOVES) {
			return saveAll();
		}
	}

	private List<WaitingChange> saveAll() throws IOException {
		PluginInstaller.putBackWhatWasReady(arriving, disk);
		Set<String> notReady = changes.values().stream()
				.filter(each -> each.getRelease() != null && !Files.isRegularFile(getReady(arriving, each.getRelease()).resolve(PluginInstaller.NOTE)))
				.map(WaitingChange::getKey).collect(Collectors.toSet());
		Set<String> without = set.getTakenBackWith(changes.values(), notReady);
		write(disk, arriving, changes.values().stream().filter(each -> !without.contains(each.getKey())).collect(Collectors.toList()));
		deleteUnused(arriving, changes.values());
		return notReady.stream().map(changes::get).collect(Collectors.toList());
	}

	static Path getReady(Path arriving, PluginRelease release) {
		return arriving.resolve(PluginInstaller.READY).resolve(release.getName() + "-" + release.getVersion());
	}

	/** Deletes the downloads that no change needs any more. */
	static void deleteUnused(Path arriving, Collection<WaitingChange> changes) throws IOException {
		Path ready = arriving.resolve(PluginInstaller.READY);
		if (!Files.isDirectory(ready) || Files.exists(arriving.resolve(PluginExchange.JOURNAL))) { // its moves are told by what is where
			return;
		}
		Set<Path> needed = new HashSet<Path>();
		changes.stream().filter(each -> each.getRelease() != null).forEach(each -> needed.add(getReady(arriving, each.getRelease())));
		try (DirectoryStream<Path> all = Files.newDirectoryStream(ready)) {
			for (Path each : all) {
				if (!needed.contains(each)) {
					PluginInstaller.deleteQuietly(each);
				}
			}
		}
	}

	/** Writes the file as a whole, or deletes it when nothing waits. */
	static void write(Disk disk, Path arriving, Collection<WaitingChange> changes) throws IOException {
		Path file = arriving.resolve(CHANGES);
		if (changes.isEmpty()) {
			disk.delete(file);
			return;
		}
		JSONArray all = new JSONArray();
		List<PluginRelease> releases = new ArrayList<PluginRelease>();
		for (WaitingChange each : changes) {
			JSONObject one = new JSONObject().put("key", each.getKey()).put("name", each.getName()).put("from", each.getFrom())
					.put("brought", each.getBrought())
					.put("asked", each.isAsked()).put("broughtBy", each.getBroughtBy()).put("stops", each.getStops());
			if (each.getFailure() != null) {
				one.put("failure", each.getFailure().name());
			}
			if (each.getRelease() != null) {
				one.put("to", each.getTo());
				releases.add(each.getRelease());
			}
			all.put(one);
		}
		JSONObject text = new JSONObject().put("format", FORMAT).put("changes", all);
		if (!releases.isEmpty()) {
			text.put("list", PluginList.write(releases)); // the same form as the published list, and the same strict reader
		}
		Files.createDirectories(arriving);
		disk.write(file, text.toString(1));
	}

	/** @return what the file says; empty if there is none */
	static List<WaitingChange> read(Path arriving) throws IOException {
		Path file = arriving.resolve(CHANGES);
		List<WaitingChange> changes = new ArrayList<WaitingChange>();
		if (!Files.exists(file)) {
			return changes;
		}
		try {
			JSONObject text = new JSONObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
			if (text.getInt("format") != FORMAT) {
				throw new JSONException("format " + text.getInt("format"));
			}
			PluginList list = text.has("list") ? PluginList.read(text.getJSONObject("list").toString()) : null;
			for (Object each : text.getJSONArray("changes")) {
				JSONObject one = (JSONObject) each;
				PluginRelease release = null;
				if (one.has("to")) {
					String to = one.getString("to");
					release = list == null ? null : list.getReleases(one.getString("key")).stream().filter(some -> some.getVersion().equals(to))
							.findFirst().orElse(null);
					if (release == null) { // without this, it would be a removal
						throw new JSONException(one.getString("key") + " " + to + " isn't described");
					}
				}
				changes.add(new WaitingChange(one.getString("key"), one.getString("name"), one.has("from") ? one.getString("from") : null,
						one.has("brought") ? one.getString("brought") : null, release,
						one.getBoolean("asked"), strings(one.getJSONArray("broughtBy")), strings(one.getJSONArray("stops")),
						one.has("failure") ? WaitingChange.Failure.valueOf(one.getString("failure")) : null));
			}
			return changes;
		} catch (JSONException | ClassCastException | IllegalArgumentException | PluginInstallException e) {
			throw new IOException(file + " can't be read: " + e.getMessage(), e);
		}
	}

	private static List<String> strings(JSONArray from) {
		List<String> all = new ArrayList<String>();
		for (int i = 0; i < from.length(); i++) {
			all.add(from.getString(i));
		}
		return all;
	}
}
