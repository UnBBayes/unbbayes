package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.java.plugin.registry.Version;

import unbbayes.util.Debug;
import unbbayes.util.extension.install.PluginEntry.Offer;
import unbbayes.util.extension.install.PluginEntry.Problem;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginInstallException.Kind;

/**
 * Everything that the plug-in manager's window shows and does, without the window (#4069): the installed plug-ins and those that can be
 * added, what a click would change, the downloads, and what waits for the restart.
 * <p>
 * <b>Threads:</b> call everything on the interface thread. The list is read, versions are compared and files are downloaded on two
 * threads of its own, and the listener hears about each change on the interface thread.
 * <p>
 * The entries stay the same as long as the window is open, and so does whether each one is installed: nothing changes its place.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginShelf {

	/** What is known about the published list. */
	public enum Connection {
		CHECKING, READY, OFFLINE, UNREADABLE, TOO_NEW
	}

	/** Why nothing can be changed now. */
	public enum Blocked {
		/** Another open UnBBayes has shown this window first. */
		ANOTHER_OPEN,
		/** The folder can't be written. */
		NOT_WRITABLE,
		/** What waits for the restart can't be read. */
		UNREADABLE
	}

	/** One removal, before anything is changed. */
	public static final class Removal {

		private final List<PluginEntry> removed;
		private final List<PluginEntry> stopping;

		private Removal(List<PluginEntry> removed, List<PluginEntry> stopping) {
			this.removed = removed;
			this.stopping = stopping;
		}

		/** @return the plug-in, and then those that need it and go too */
		public List<PluginEntry> getRemoved() {
			return Collections.unmodifiableList(removed);
		}

		/** @return those that stay because they came with UnBBayes, but stop working */
		public List<PluginEntry> getStopping() {
			return Collections.unmodifiableList(stopping);
		}
	}

	/** One download that was asked for. */
	private static final class Job {

		private final PluginRelease release;
		/** whether it isn't wanted any more; the thread of the download looks at it */
		private volatile boolean dropped;
		private volatile long done;
		/** whether somebody is on the way to show how much is there */
		private final AtomicBoolean told = new AtomicBoolean();

		private Job(PluginRelease release) {
			this.release = release;
		}
	}

	/** After this, the rows say that versions are compared. In milliseconds. */
	private static final int SLOW = 500;

	/** One lock for each folder, as long as the program runs: the first UnBBayes that shows the window may change plug-ins. */
	private static final Map<File, PluginFolderLock> LOCKS = new HashMap<File, PluginFolderLock>();

	private final File folder;
	private final Version core;
	private final PluginDownload download;
	private final PluginInstaller installer;
	private final Executor ui;
	private final ScheduledExecutorService thinking = Executors.newSingleThreadScheduledExecutor(work -> daemon(work, "plug-in versions"));
	private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(work -> daemon(work, "plug-in clock"));
	private final ScheduledExecutorService downloads = Executors.newSingleThreadScheduledExecutor(work -> daemon(work, "plug-in download"));

	private final PluginSet set;
	/** null if it can't be read */
	private final WaitingChanges waiting;
	private Blocked blocked;
	private final Map<String, PluginEntry> entries = new TreeMap<String, PluginEntry>();
	private Runnable listener = () -> { };

	private Connection connection = Connection.CHECKING;
	private PluginList list;
	/** the plug-ins that Update all takes, with those that they bring */
	private List<PluginEntry> updatable = Collections.emptyList();
	/** counts the changes: an answer for an older one isn't used */
	private int change;
	private boolean slow;
	/** whether the window is closed; a download can still end after that */
	private volatile boolean closed;

	/** those whose download was asked for and isn't there yet, in order */
	private final Map<String, Job> queue = new LinkedHashMap<String, Job>();
	/** the one of the queue that is downloaded now; null if none is */
	private Job downloading;
	/** the names of what the user asked for since nothing was downloading */
	private final Set<String> batch = new LinkedHashSet<String>();

	/**
	 * Reads what is installed. {@link #check()} then reads the published list.
	 * @param folder the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param others the plug-ins in the other folders that UnBBayes loads
	 * @param core the version of the UnBBayes that is running
	 * @param ui runs something on the interface thread, later
	 */
	public static PluginShelf open(File folder, Collection<PluginCopy> others, Version core, Executor ui) throws IOException {
		Blocked blocked = null;
		try {
			blocked = lock(folder).mayChange() ? null : Blocked.ANOTHER_OPEN;
		} catch (IOException e) {
			Debug.println(PluginShelf.class, "Can't change plug-ins in " + folder, e);
			blocked = Blocked.NOT_WRITABLE;
		}
		return new PluginShelf(folder, others, core, new PluginDownload(), PluginPage.readAll(), blocked, ui);
	}

	private static synchronized PluginFolderLock lock(File folder) throws IOException {
		PluginFolderLock lock = LOCKS.get(folder.getAbsoluteFile());
		if (lock == null) {
			lock = PluginFolderLock.open(folder, 0);
			lock.started();
			LOCKS.put(folder.getAbsoluteFile(), lock);
		}
		return lock;
	}

	/** For tests: with a server on this computer and other texts. */
	PluginShelf(File folder, Collection<PluginCopy> others, Version core, PluginDownload download, Map<String, PluginPage> pages, Blocked blocked,
			Executor ui) throws IOException {
		this.folder = folder;
		this.core = core;
		this.download = download;
		this.installer = new PluginInstaller(folder, download, new PluginUnpacker(), new Disk());
		this.ui = ui;
		this.blocked = blocked;
		WaitingChanges changes = null;
		try {
			changes = new WaitingChanges(folder, others, core);
		} catch (IOException e) {
			Debug.println(getClass(), "Can't read what waits for the restart", e);
			this.blocked = blocked == null ? Blocked.UNREADABLE : blocked;
		}
		this.waiting = changes;
		if (changes != null) {
			this.set = changes.getSet();
		} else {
			List<PluginCopy> copies = new ArrayList<PluginCopy>(others);
			copies.addAll(PluginCopy.readUserFolder(folder));
			this.set = new PluginSet(copies, core);
		}
		pages.forEach((name, page) -> entry(name).page = page);
		addCopies();
		refresh();
	}

	private static Thread daemon(Runnable work, String name) {
		Thread thread = new Thread(work, name);
		thread.setDaemon(true);
		return thread;
	}

	static Version version(String text) {
		return Version.parse(text);
	}

	/** @return 5.1 for 5.1.0, as people write it */
	static String text(Version version) {
		return version.getBuild() == 0 ? version.getMajor() + "." + version.getMinor() : version.toString();
	}

	private PluginEntry entry(String name) {
		return entries.computeIfAbsent(name, PluginEntry::new);
	}

	/** Finds the entry of each copy. Called again when the list is there, because only the list knows the ids inside each ZIP. */
	private void addCopies() {
		Set<String> parts = new LinkedHashSet<String>();
		for (PluginCopy copy : set.getCopies()) {
			if (isPartOfUnBBayes(copy)) {
				parts.addAll(copy.getContains().keySet()); // UnBBayes' own, such as unbbayes.io.NetIO
			}
		}
		entries.values().forEach(each -> each.copies.clear());
		Map<String, PluginCopy> used = set.getUsed();
		for (PluginCopy copy : set.getCopies()) {
			String name = getNameOf(copy);
			if (name == null && Collections.disjoint(parts, copy.getContains().keySet())) { // added by hand
				name = copy.getName();
			}
			if (name != null) {
				entry(name).copies.add(copy);
			}
		}
		for (PluginEntry each : entries.values()) {
			// a ZIP can have several plug-ins: the one that it is named after says whether it is in use
			// (an older ZIP beside it can still be in use for another plug-in in it, and doesn't count)
			PluginCopy main = each.copies.contains(used.get(each.getId())) ? used.get(each.getId()) : null;
			boolean hasMain = each.copies.stream().anyMatch(copy -> copy.getContains().containsKey(each.getId()));
			each.used = main != null || hasMain ? main : each.copies.stream().filter(used::containsValue).findFirst().orElse(null);
			explain(each, used);
		}
	}

	/** @return whether it is one of the plug-ins inside UnBBayes, which aren't listed. The user's own folders have none */
	private boolean isPartOfUnBBayes(PluginCopy copy) {
		return !copy.isChangeable() && copy.getName().startsWith("unbbayes.") && copy.getUnBBayes().allows(core) && getNameOf(copy) == null;
	}

	/** @return the name of the published ZIP that it comes from; null if that isn't known */
	private String getNameOf(PluginCopy copy) {
		if (copy.isInstalled() || entries.containsKey(copy.getName()) && entries.get(copy.getName()).page != null) {
			return copy.getName();
		}
		for (String id : copy.getContains().keySet()) {
			List<String> names = list == null ? Collections.<String>emptyList() : list.getNamesWith(id);
			if (names.contains(id)) {
				return id;
			}
			if (names.size() == 1) { // several ZIPs can bring the same part of UnBBayes
				return names.get(0);
			}
		}
		return null;
	}

	/** Says why an installed one isn't in use. */
	private void explain(PluginEntry entry, Map<String, PluginCopy> used) {
		entry.problem = null;
		PluginCopy copy = entry.getCopy();
		if (copy == null || entry.used != null) {
			return;
		}
		Version from = copy.getUnBBayes().getFrom();
		if (!copy.getUnBBayes().allows(core)) {
			boolean older = from.getMajor() < core.getMajor();
			entry.problem = older ? Problem.MADE_FOR_OLDER : Problem.NEEDS_NEWER_UNBBAYES;
			entry.problemVersion = older ? String.valueOf(from.getMajor()) : text(from);
			return;
		}
		entry.problem = Problem.NEEDS_MISSING; // two copies of the same version: one of them is in use, so this isn't reached
		copy.getNeeds().forEach((id, need) -> {
			PluginCopy there = used.get(id);
			if (!need.allows(there == null ? null : there.getContains().get(id))) {
				entry.problemName = id;
				entry.problem = set.getCopies().stream().anyMatch(each -> each.getContains().containsKey(id)) ? Problem.NEEDS_UNUSABLE : Problem.NEEDS_MISSING;
			}
		});
	}

	/** @param listener hears, on the interface thread, that something is different */
	public void setListener(Runnable listener) {
		this.listener = listener;
	}

	public Connection getConnection() {
		return connection;
	}

	/** @return why nothing can be changed; null if it can */
	public Blocked getBlocked() {
		return blocked;
	}

	/** @return where the user's plug-ins are */
	public File getFolder() {
		return folder;
	}

	/** @return the version of the UnBBayes that is running */
	public String getUnBBayes() {
		return text(core);
	}

	/** @return all that can be shown, by name of the ZIP. One without texts and without a version for this UnBBayes that isn't installed is left out */
	public List<PluginEntry> getEntries() {
		return entries.values().stream().filter(each -> each.isInstalled() || each.page != null && (list == null || each.newest != null || each.forNewer != null))
				.collect(Collectors.toList());
	}

	/** @return the entry that has the plug-in with this id, such as the one that another one needs; null if it isn't known */
	public PluginEntry find(String id) {
		PluginEntry same = entries.get(id);
		if (same != null) {
			return same;
		}
		for (PluginEntry each : entries.values()) {
			if (each.copies.stream().anyMatch(copy -> copy.getContains().containsKey(id))
					|| each.newest != null && each.newest.getContains().containsKey(id)) {
				return each;
			}
		}
		return null;
	}

	/** @return what <i>Update all</i> updates; empty if there is nothing */
	public List<PluginEntry> getUpdatable() {
		return updatable;
	}

	/** @return whether versions are being compared for longer than half a second */
	public boolean isSlow() {
		return slow;
	}

	/** @return what the user asked for and what comes with it, from the first click until the last download is there; empty if nothing is downloaded */
	public List<PluginEntry> getBatch() {
		return queue.isEmpty() ? Collections.<PluginEntry>emptyList() : batch.stream().map(this::entry).collect(Collectors.toList());
	}

	/** @return those that failed, also because they need one that failed */
	public List<PluginEntry> getFailed() {
		return in(State.FAILED);
	}

	/** @return those in this state */
	public List<PluginEntry> in(State state) {
		return entries.values().stream().filter(each -> each.state == state).collect(Collectors.toList());
	}

	/** Reads the published list. Nothing about the user or the installed plug-ins is sent. */
	public void check() {
		connection = Connection.CHECKING;
		listener.run();
		thinking.execute(() -> {
			PluginList read = null;
			Connection result = Connection.READY;
			try {
				read = download.readList();
			} catch (PluginInstallException e) {
				Debug.println(getClass(), "Can't read the list of plug-ins", e);
				result = e.getKind() == Kind.OFFLINE ? Connection.OFFLINE : e.getKind() == Kind.LIST_TOO_NEW ? Connection.TOO_NEW : Connection.UNREADABLE;
			}
			PluginList now = read;
			Connection state = result;
			ui.execute(() -> {
				connection = state;
				if (now != null) {
					use(now);
				}
				refresh();
			});
		});
	}

	private void use(PluginList now) {
		list = now;
		for (String name : list.getNames()) {
			PluginEntry entry = entry(name);
			PluginPage page = list.getPage(name);
			entry.page = page == null ? entry.page : page;
			entry.newest = list.getNewest(name, core);
			List<PluginRelease> all = list.getReleases(name);
			entry.forNewer = all.isEmpty() || all.get(0) == entry.newest ? null : all.get(0);
		}
		addCopies();
	}

	/** @return whether the newest version for this UnBBayes is newer than the copy that is in use. Another copy beside it doesn't count */
	private static boolean isNewer(PluginEntry entry) {
		PluginCopy copy = entry.getCopy();
		if (entry.newest == null || copy == null) {
			return false;
		}
		if (copy.isInstalled()) {
			return version(entry.newest.getVersion()).compareTo(version(copy.getVersion())) > 0;
		}
		for (Map.Entry<String, Version> each : copy.getContains().entrySet()) { // a folder has the version of its plug-in, not of the ZIP
			Version there = entry.newest.getContains().get(each.getKey());
			if (there != null && there.compareTo(each.getValue()) > 0) {
				return true;
			}
		}
		return false;
	}

	/** @return the copy that <i>Remove</i> takes: the one that the list shows, or else another one in the user's folder; null if there is none */
	private static PluginCopy getRemovable(PluginEntry entry) {
		PluginCopy shown = entry.getCopy();
		return shown != null && shown.isChangeable() ? shown : entry.copies.stream().filter(PluginCopy::isChangeable).findFirst().orElse(null);
	}

	/** Says for each entry what happens to it now, and starts to look for what a click would do. */
	private void refresh() {
		change++;
		List<PluginEntry> offered = new ArrayList<PluginEntry>();
		for (PluginEntry each : entries.values()) {
			each.takenBackWith.clear();
			each.removable = null;
			each.coming = null;
			Offer before = each.offer;
			each.offer = null;
			WaitingChange waits = waiting == null ? null : waiting.get(each.getId());
			String key = each.getId();
			if (waits == null && waiting != null) {
				for (PluginCopy copy : each.copies) {
					if (waiting.get(copy.getKey()) != null) {
						waits = waiting.get(copy.getKey());
						key = copy.getKey();
					}
				}
			}
			if (waits != null) {
				each.coming = waits.getRelease();
				each.failure = null;
				each.failedWith = null;
				each.state = waits.getRelease() == null ? State.REMOVED
						: downloading != null && queue.get(each.getId()) == downloading ? State.DOWNLOADING
						: queue.containsKey(each.getId()) ? State.WAITS
						: each.isInstalled() ? State.UPDATED : State.INSTALLED;
				String own = key;
				waiting.getTakenBackWith(key).stream().filter(one -> !one.getKey().equals(own)).map(this::getEntryOf).forEach(each.takenBackWith::add);
				continue;
			}
			each.removable = getRemovable(each);
			boolean wanted = each.isInstalled() ? isNewer(each) : each.newest != null;
			if (wanted && list != null) {
				offered.add(each);
				each.offer = before;
			}
			// when the changes that waited can't be read, nobody can look what an update would change, but there is one
			State offers = waiting != null || list == null ? State.CHECKING : each.isInstalled() ? State.CAN_UPDATE : State.CAN_INSTALL;
			each.state = each.failure != null ? State.FAILED : wanted ? offers
					: each.forNewer != null ? State.NEEDS_NEWER_UNBBAYES : State.NOTHING;
		}
		look(offered);
		listener.run();
	}

	private PluginEntry getEntryOf(WaitingChange waits) {
		for (PluginEntry each : entries.values()) {
			if (each.getId().equals(waits.getKey()) || each.copies.stream().anyMatch(copy -> copy.getKey().equals(waits.getKey()))) {
				return each;
			}
		}
		return entry(waits.getName());
	}

	/** Looks, on its own thread, which other plug-ins each update and each installation changes. */
	private void look(List<PluginEntry> offered) {
		if (offered.isEmpty() || waiting == null || closed) {
			updatable = Collections.emptyList();
			slow = false;
			return;
		}
		int now = change;
		PluginList published = list;
		List<InstalledPlugin> installed = waiting.getInstalled();
		Map<PluginEntry, PluginRelease> releases = new LinkedHashMap<PluginEntry, PluginRelease>();
		offered.forEach(each -> releases.put(each, each.getRelease()));
		List<PluginEntry> updates = offered.stream().filter(PluginEntry::isInstalled).collect(Collectors.toList());
		clock.schedule(() -> ui.execute(() -> {
			if (now == change && offered.stream().anyMatch(each -> each.state == State.CHECKING)) {
				slow = true;
				listener.run();
			}
		}), SLOW, TimeUnit.MILLISECONDS);
		thinking.execute(() -> {
			Map<PluginEntry, UpdatePlan> plans = new LinkedHashMap<PluginEntry, UpdatePlan>();
			releases.forEach((entry, release) -> plans.put(entry, UpdatePlan.of(Collections.singleton(release), installed, published, core)));
			List<PluginRelease> all = new ArrayList<PluginRelease>();
			UpdatePlan together = null;
			for (PluginEntry each : updates) { // one that stops another is left out, and also one that does so only together with others
				if (isQuiet(plans.get(each))) {
					all.add(releases.get(each));
					UpdatePlan more = UpdatePlan.of(all, installed, published, core);
					if (isQuiet(more)) {
						together = more;
					} else {
						all.remove(all.size() - 1);
					}
				}
			}
			UpdatePlan plan = together;
			ui.execute(() -> {
				if (now == change) { // otherwise another answer is on its way
					offer(plans, plan);
				}
			});
		});
	}

	private static boolean isQuiet(UpdatePlan plan) {
		return plan.isPossible() && plan.getStopping().isEmpty();
	}

	private void offer(Map<PluginEntry, UpdatePlan> plans, UpdatePlan together) {
		slow = false;
		plans.forEach((entry, plan) -> {
			if (plan.isPossible()) {
				Offer offer = new Offer(plan.getWanted().get(0), plan.isCertain());
				plan.getAlsoUpdated().forEach(each -> offer.alsoUpdated.add(entry(each.getName())));
				plan.getAlsoInstalled().forEach(each -> offer.alsoInstalled.add(entry(each.getName())));
				plan.getStopping().stream().map(each -> find(each.getId())).filter(each -> each != null && !offer.stopping.contains(each)).forEach(offer.stopping::add);
				entry.offer = offer;
			} else {
				entry.offer = null;
				entry.everyWayTried = plan.isCertain();
			}
			if (entry.state == State.CHECKING) {
				entry.state = !plan.isPossible() ? State.NO_WAY : entry.isInstalled() ? State.CAN_UPDATE : State.CAN_INSTALL;
			}
		});
		Set<PluginEntry> all = new LinkedHashSet<PluginEntry>();
		if (together != null) {
			together.getWanted().forEach(each -> all.add(entry(each.getName())));
			together.getAlsoUpdated().forEach(each -> all.add(entry(each.getName())));
		}
		updatable = Collections.unmodifiableList(new ArrayList<PluginEntry>(all));
		listener.run();
	}

	/**
	 * Updates or installs plug-ins, with everything that they bring. Ask before if an {@link Offer} stops another plug-in.
	 * @param wanted entries with an {@link PluginEntry#getOffer()}
	 */
	public void get(Collection<PluginEntry> wanted) {
		if (blocked != null || waiting == null || list == null || wanted.isEmpty()) {
			return;
		}
		UpdatePlan plan = UpdatePlan.of(wanted.stream().map(PluginEntry::getRelease).filter(each -> each != null).collect(Collectors.toList()),
				waiting.getInstalled(), list, core);
		if (!plan.isPossible()) {
			refresh(); // something changed since it was offered
			return;
		}
		if (queue.isEmpty()) {
			batch.clear();
		}
		List<WaitingChange> stopped = waiting.add(plan); // the user has said yes to that
		List<PluginRelease> all = new ArrayList<PluginRelease>(plan.getWanted());
		all.addAll(plan.getAlsoUpdated());
		all.addAll(plan.getAlsoInstalled());
		boolean idle = queue.isEmpty();
		for (PluginRelease each : all) {
			PluginEntry entry = entry(each.getName());
			entry.failure = null;
			entry.failedWith = null;
			drop(queue.put(each.getName(), new Job(each)));
			batch.add(each.getName());
		}
		stopped.forEach(this::forget);
		if (idle) {
			downloadNext();
		}
		refresh();
	}

	private static void drop(Job job) {
		if (job != null) {
			job.dropped = true;
		}
	}

	private void downloadNext() {
		if (queue.isEmpty()) {
			downloading = null;
			return;
		}
		Job job = queue.values().iterator().next();
		downloading = job;
		PluginEntry entry = entry(job.release.getName());
		entry.done = 0;
		downloads.execute(() -> {
			PluginInstallException problem = null;
			try {
				if (!job.dropped) {
					installer.prepare(job.release, (done, total) -> {
						tell(job, entry, done);
						return !job.dropped;
					});
				}
			} catch (PluginInstallException e) {
				Debug.println(getClass(), "Can't get " + job.release, e);
				problem = e;
			}
			PluginInstallException failed = problem;
			ui.execute(() -> arrived(job, failed));
		});
	}

	/** Shows how much is there, ten times a second at most. When the download stops for a while, the last number is the right one. */
	private void tell(Job job, PluginEntry entry, long done) {
		job.done = done;
		if (!closed && job.told.compareAndSet(false, true)) {
			try {
				clock.schedule(() -> ui.execute(() -> {
					job.told.set(false);
					if (downloading == job) {
						entry.done = job.done;
						listener.run();
					}
				}), 100, TimeUnit.MILLISECONDS);
			} catch (RejectedExecutionException e) {
				Debug.println(getClass(), "The window is closed", e); // just now
			}
		}
	}

	private void arrived(Job job, PluginInstallException problem) {
		if (closed) { // the next window may have saved more by now, which this one doesn't know
			return;
		}
		if (queue.get(job.release.getName()) == job) { // otherwise it was taken back, or asked for again
			queue.remove(job.release.getName());
			if (problem != null) {
				fail(job.release.getName(), problem.getKind());
			}
		}
		save();
		if (downloading == job) {
			downloadNext();
		}
		refresh();
	}

	/** One that failed isn't changed, and neither are those that need it. The others go on. */
	private void fail(String name, Kind why) {
		PluginEntry first = entry(name);
		List<WaitingChange> with = waiting.getTakenBackWith(name);
		takeBack(name);
		for (WaitingChange each : with) {
			if (each.getRelease() != null) {
				PluginEntry entry = getEntryOf(each);
				entry.failure = why;
				entry.failed = each.getRelease();
				entry.failedWith = entry == first ? null : first;
			}
		}
	}

	private void takeBack(String key) {
		if (waiting.get(key) == null) {
			return;
		}
		waiting.getTakenBackWith(key).forEach(this::forget);
		waiting.takeBack(key);
	}

	/** Stops the download of a change that isn't made any more. */
	private void forget(WaitingChange change) {
		if (change.getRelease() != null) {
			drop(queue.remove(change.getRelease().getName()));
		}
		batch.remove(change.getKey());
	}

	private void save() {
		try {
			waiting.save();
		} catch (IOException e) {
			Debug.println(getClass(), "Can't write down what waits for the restart", e);
			blocked = Blocked.NOT_WRITABLE;
		}
	}

	/** Stops the downloads. What is ready stays. */
	public void cancel() {
		if (queue.isEmpty()) {
			return;
		}
		for (String each : new ArrayList<String>(queue.keySet())) {
			takeBack(each);
		}
		save();
		refresh();
	}

	/** Takes back what waits for the restart, with everything in {@link PluginEntry#getTakenBackWith()}. */
	public void undo(PluginEntry entry) {
		if (blocked != null) {
			return;
		}
		String key = waiting.get(entry.getId()) != null ? entry.getId()
				: entry.copies.stream().map(PluginCopy::getKey).filter(each -> waiting.get(each) != null).findFirst().orElse(null);
		if (key != null) {
			takeBack(key);
			save();
			refresh();
		}
	}

	/** @return what goes with it. Ask before if it isn't alone or if one stops */
	public Removal getRemovedWith(PluginEntry entry) {
		WaitingChanges.Removal removal = waiting.getRemovedWith(entry.removable);
		Set<PluginEntry> removed = new LinkedHashSet<PluginEntry>(Collections.singleton(entry));
		removal.getRemoved().stream().map(this::getEntryOf).filter(each -> each != null).forEach(removed::add);
		return new Removal(new ArrayList<PluginEntry>(removed),
				removal.getStopping().stream().map(this::getEntryOf).filter(each -> each != null).distinct().collect(Collectors.toList()));
	}

	private PluginEntry getEntryOf(PluginCopy copy) {
		return entries.values().stream().filter(each -> each.copies.contains(copy)).findFirst().orElse(null);
	}

	/** Removes it at the restart, with everything in {@link #getRemovedWith(PluginEntry)}. */
	public void remove(PluginEntry entry) {
		if (blocked != null || entry.removable == null) {
			return;
		}
		waiting.getRemovedWith(entry.removable).getTakenBack().forEach(each -> takeBack(each.getKey()));
		waiting.remove(entry.removable);
		entry.failure = null;
		save();
		refresh();
	}

	/** For tests: waits after {@link #close()} until the last download has ended. */
	void awaitDownloads() throws InterruptedException {
		downloads.awaitTermination(20, TimeUnit.SECONDS);
	}

	/** Call it when the window closes. A download that runs is canceled. */
	public void close() {
		closed = true;
		cancel();
		listener = () -> { };
		thinking.shutdown();
		clock.shutdownNow();
		downloads.shutdown();
	}
}
