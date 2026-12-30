package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
		/** The disk of the folder can't tell whether another UnBBayes uses it. */
		NO_LOCKS,
		/** The last start couldn't finish its changes, see {@link PluginShelf#getTrouble()}. Only a restart helps. */
		UNFINISHED,
		/** What waits for the restart can't be read. {@link PluginShelf#putAside()} is the way out. */
		UNREADABLE
	}

	/** What the other programs and the disk allow now. It can take a moment, and it isn't called on the interface thread again. */
	interface Around {

		/** @return {@link Blocked#ANOTHER_OPEN}, {@link Blocked#NOT_WRITABLE} or {@link Blocked#NO_LOCKS}; null if plug-ins can be changed */
		Blocked getBlocked();

		/** @return whether another UnBBayes is open, so that a restart changes nothing */
		boolean isAnotherOpen();
	}

	/** One screenshot, as far as it is there. */
	public static final class Picture {

		/** What there is to show. */
		public enum Kind {
			LOADING, READY, NEEDS_INTERNET,
			/** It isn't what the list says, so the page is shown without it. */
			UNUSABLE
		}

		private final Kind kind;
		private final Object image;

		private Picture(Kind kind, Object image) {
			this.kind = kind;
			this.image = image;
		}

		public Kind getKind() {
			return kind;
		}

		/** @return what the reader of {@link PluginShelf#open} made of it; null if it isn't {@link Kind#READY} */
		public Object getImage() {
			return image;
		}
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
	/** How often the window looks whether the other UnBBayes was closed. In milliseconds. */
	private static final int LOOK = 1000;
	/** A ZIP and what is in it need this much more room than the ZIP, about. */
	private static final int UNPACKED = 3;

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

	/** reads files for the page of a plug-in: how large it is, and its pictures */
	private final ExecutorService pages = Executors.newFixedThreadPool(3, work -> daemon(work, "plug-in page"));
	private final Map<String, PluginPage> inside;
	private final PluginPictures<?> pictures;
	/** how large a folder is, by path; null while it is counted */
	private final Map<File, Long> sizes = new HashMap<File, Long>();
	/** by what names the file */
	private final Map<String, Picture> shown = new HashMap<String, Picture>();
	/** the ids of the plug-ins that are parts of UnBBayes */
	private final Set<String> parts = new LinkedHashSet<String>();

	private final Collection<PluginCopy> others;
	private final Around around;
	private PluginSet set;
	/** null if it can't be read */
	private WaitingChanges waiting;
	/** the clock reads it too */
	private volatile Blocked blocked;
	private PluginExchange.Trouble trouble;
	private boolean anotherOpen;
	/** whether there are changes that couldn't be written down */
	private boolean unsaved;
	/** the ids of the plug-ins that the loader couldn't start */
	private Set<String> notStarted = Collections.emptySet();
	private Map<String, String> notStartedNeeding = Collections.emptyMap();

	/** what the last start changed, by the name of the plug-in */
	private Map<String, StartMemory.Change> changed = Collections.emptyMap();
	private final Map<String, PluginEntry> entries = new TreeMap<String, PluginEntry>();
	private Runnable listener = () -> { };

	private Connection connection = Connection.CHECKING;
	private PluginList list;
	/** the plug-ins that Update all takes, with those that they bring */
	private List<PluginEntry> updatable = Collections.emptyList();
	/** the versions that <i>Update all</i> asks for. The newest one of each isn't always part of a plan that fits */
	private List<PluginRelease> together = Collections.emptyList();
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
	 * @param reader makes a picture from the bytes of a PNG, or null if it is damaged. It isn't called on the interface thread
	 * @param ui runs something on the interface thread, later
	 */
	public static PluginShelf open(File folder, Collection<PluginCopy> others, Version core, Function<byte[], ?> reader, Executor ui) throws IOException {
		return new PluginShelf(folder, others, core, new PluginDownload(), PluginPage.readAll(), PluginPictures.getFolder(), reader, new Around() {
			@Override
			public Blocked getBlocked() {
				try {
					return lock(folder).mayChange() ? null : Blocked.ANOTHER_OPEN;
				} catch (PluginFolderLock.NoLocksException e) {
					Debug.println(PluginShelf.class, "Nobody can tell who uses " + folder, e);
					return Blocked.NO_LOCKS;
				} catch (IOException e) {
					Debug.println(PluginShelf.class, "Can't change plug-ins in " + folder, e);
					return Blocked.NOT_WRITABLE;
				}
			}

			@Override
			public boolean isAnotherOpen() {
				try {
					return lock(folder).isAnotherOpen();
				} catch (IOException e) { // getBlocked says it
					Debug.println(PluginShelf.class, "Nobody can tell who uses " + folder, e);
					return false;
				}
			}
		}, ui);
	}

	private static synchronized PluginFolderLock lock(File folder) throws IOException {
		PluginFolderLock lock = lock(folder, 0);
		lock.started();
		return lock;
	}

	/**
	 * The one lock of a folder that this program holds, for the start of the program and for the window.
	 * @param patienceMs see {@link PluginFolderLock#open(File, long)}; only used when it is opened here
	 */
	static synchronized PluginFolderLock lock(File folder, long patienceMs) throws IOException {
		PluginFolderLock lock = LOCKS.get(folder.getAbsoluteFile());
		if (lock == null) {
			lock = PluginFolderLock.open(folder, patienceMs);
			LOCKS.put(folder.getAbsoluteFile(), lock);
		}
		return lock;
	}

	/** For tests: with a server on this computer and other texts. @param kept the folder for the screenshots */
	PluginShelf(File folder, Collection<PluginCopy> others, Version core, PluginDownload download, Map<String, PluginPage> texts, File kept,
			Function<byte[], ?> reader, Around around, Executor ui) throws IOException {
		this.folder = folder;
		this.others = new ArrayList<PluginCopy>(others);
		this.around = around;
		this.core = core;
		this.download = download;
		this.installer = new PluginInstaller(folder, download, new PluginUnpacker(), new Disk());
		this.ui = ui;
		this.inside = texts;
		this.pictures = new PluginPictures<Object>(download, kept, texts.values(), reader);
		texts.forEach((name, page) -> entry(name).page = page);
		read(around.getBlocked());
		anotherOpen = blocked == Blocked.ANOTHER_OPEN || around.isAnotherOpen();
		refresh();
		clock.scheduleWithFixedDelay(this::lookAround, LOOK, LOOK, TimeUnit.MILLISECONDS);
	}

	/** Reads what is on the disk now. @param now what the others and the disk allow */
	private void read(Blocked now) throws IOException {
		trouble = PluginExchange.getTrouble(folder);
		boolean isReadable = trouble == null || trouble.isReadable();
		blocked = now != null ? now : trouble == null ? null : isReadable ? Blocked.UNFINISHED : Blocked.UNREADABLE;
		WaitingChanges changes = null;
		if (isReadable) {
			try {
				changes = new WaitingChanges(folder, others, core);
			} catch (IOException e) { // just now
				Debug.println(getClass(), "Can't read what waits for the restart", e);
				blocked = blocked == null || blocked == Blocked.UNFINISHED ? Blocked.UNREADABLE : blocked;
			}
		}
		this.waiting = changes;
		if (changes != null) {
			this.set = changes.getSet();
		} else {
			List<PluginCopy> copies = new ArrayList<PluginCopy>(others);
			copies.addAll(PluginCopy.readUserFolder(folder));
			this.set = new PluginSet(copies, core);
		}
		addCopies();
	}

	/**
	 * Looks, on the thread of the clock, whether the other UnBBayes was closed. What that one left to do is read then. The installed plug-ins
	 * are the same, because files are exchanged only while a single UnBBayes is starting.
	 */
	private void lookAround() {
		Blocked before = blocked;
		if (closed || before == Blocked.NOT_WRITABLE || before == Blocked.NO_LOCKS) { // Try again looks once. Each look would fail
			return;
		}
		boolean another = around.isAnotherOpen();
		Blocked now = blocked == Blocked.ANOTHER_OPEN ? around.getBlocked() : Blocked.ANOTHER_OPEN;
		ui.execute(() -> {
			if (closed) {
				return;
			}
			boolean isFree = blocked == Blocked.ANOTHER_OPEN && now != Blocked.ANOTHER_OPEN;
			boolean isOther = another != anotherOpen;
			anotherOpen = another;
			if (isFree) {
				readAgain(now);
			} else if (isOther) {
				listener.run();
			}
		});
	}

	private void readAgain(Blocked now) {
		try {
			read(now);
		} catch (IOException e) {
			Debug.println(getClass(), "Can't read the plug-ins", e);
			blocked = Blocked.NOT_WRITABLE;
		}
		refresh();
	}

	/** <i>Try again</i> for {@link Blocked#NOT_WRITABLE}: looks whether the folder can be written now, and saves what couldn't be saved. */
	public void retry() {
		if (blocked != Blocked.NOT_WRITABLE) {
			return;
		}
		if (unsaved) {
			blocked = null;
			save();
			refresh();
		} else {
			readAgain(around.getBlocked());
		}
	}

	/**
	 * Puts aside what can't be read, for {@link Blocked#UNREADABLE}. <b>Restart then.</b>
	 * @throws IOException if a file couldn't be moved. It can be done again
	 */
	public void putAside() throws IOException {
		if (blocked != Blocked.UNREADABLE) {
			return;
		}
		File kept = KeptFiles.getFolder();
		if (kept == null) {
			throw new IOException("There is no folder of the user");
		}
		PutAside.run(folder, others, kept);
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
		parts.clear();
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
		entry.unused = null;
		PluginCopy copy = entry.getCopy();
		if (copy == null) {
			return;
		}
		if (entry.used != null) {
			if (!Collections.disjoint(notStarted, entry.used.getContains().keySet())) {
				entry.problem = Problem.DIDNT_START;
				return;
			}
			for (String id : entry.used.getContains().keySet()) {
				if (notStartedNeeding.containsKey(id)) {
					entry.problem = Problem.NEEDS_UNUSABLE;
					entry.problemName = notStartedNeeding.get(id);
					return;
				}
			}
			explainNewer(entry, used);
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

	/** Says why an older copy is in use, if the newest one can't be. */
	private void explainNewer(PluginEntry entry, Map<String, PluginCopy> used) {
		Version now = entry.used.getContains().get(entry.getId());
		if (now == null) { // versions of the ZIP and of its plug-ins can't be compared
			return;
		}
		PluginCopy newest = entry.used;
		for (PluginCopy each : entry.copies) {
			Version version = each.getContains().get(entry.getId());
			if (version != null && version.compareTo(newest.getContains().get(entry.getId())) > 0) {
				newest = each;
			}
		}
		if (newest == entry.used) {
			return;
		}
		if (!newest.getUnBBayes().allows(core)) {
			entry.unused = newest;
			entry.problem = Problem.NEWEST_NEEDS_UNBBAYES;
			Version from = newest.getUnBBayes().getFrom();
			entry.problemVersion = from.getMajor() < core.getMajor() ? String.valueOf(from.getMajor()) : text(from);
			return;
		}
		for (Map.Entry<String, PluginNeed> each : newest.getNeeds().entrySet()) {
			PluginCopy there = used.get(each.getKey());
			if (!each.getValue().allows(there == null ? null : there.getContains().get(each.getKey()))) {
				entry.unused = newest;
				entry.problem = Problem.NEWEST_NEEDS_ANOTHER;
				entry.problemName = each.getKey();
				return;
			}
		}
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

	/** @return why the last start couldn't finish, for {@link Blocked#UNFINISHED}; null if it did */
	public PluginExchange.Trouble getTrouble() {
		return trouble;
	}

	/** @return whether another UnBBayes is open. A restart changes nothing until it is closed */
	public boolean isAnotherOpen() {
		return anotherOpen;
	}

	/**
	 * Says which plug-ins the loader couldn't start, so that they need attention (#4558). Entries are explained again at once.
	 * @param ids ids of plug-ins, not names of ZIPs
	 * @param needing those that didn't start because of one that they need, each with the id of that one
	 */
	public void setNotStarted(Set<String> ids, Map<String, String> needing) {
		notStarted = new HashSet<String>(ids);
		notStartedNeeding = new HashMap<String, String>(needing);
		addCopies();
		refresh();
	}

	/**
	 * @param changed what the last start changed, by the name of the plug-in, so that the window says it (#4558)
	 */
	public void setChanged(Map<String, StartMemory.Change> changed) {
		this.changed = new HashMap<String, StartMemory.Change>(changed);
		// one that was removed and isn't in the list, such as one added by hand, has no copy left; it still says that it went
		changed.forEach((name, change) -> {
			if (change.isRemoved()) {
				entry(name);
			}
		});
		listener.run();
	}

	/** @return what the last start did to this one; null if nothing, or if it was said already */
	public StartMemory.Change getLastChange(PluginEntry entry) {
		return changed.get(entry.getId());
	}

	/** @return how many changes the last start made; 0 if there is nothing to say about them */
	public int getMade() {
		return changed.size();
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
		return entries.values().stream()
				.filter(each -> each.isInstalled() || each.page != null && (list == null || each.newest != null || each.forNewer != null)
						|| getLastChange(each) != null && getLastChange(each).isRemoved())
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
				if (state != Connection.OFFLINE) { // those that needed the internet are tried again when they are shown
					shown.values().removeIf(each -> each.kind == Picture.Kind.NEEDS_INTERNET);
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
	private boolean isNewer(PluginEntry entry) {
		PluginCopy copy = entry.getCopy();
		if (entry.newest == null || copy == null) {
			return false;
		}
		if (!copy.getUnBBayes().allows(core)) { // one for this UnBBayes always updates one that it refuses, whatever the numbers say (#4730)
			return true;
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

	/** @return the copy that <i>Remove</i> takes in the list: the one that the list shows, or else another one in the user's folder; null if there is none */
	static PluginCopy getRemovable(PluginEntry entry) {
		PluginCopy shown = entry.unused != null ? entry.unused : entry.getCopy(); // the one with the problem
		return shown != null && shown.isChangeable() ? shown : entry.copies.stream().filter(PluginCopy::isChangeable).findFirst().orElse(null);
	}

	/** @return the copy that the row and the page are about: the one in use, or the one with the problem. The others are {@link PluginFacts#getLeftovers()} */
	static PluginCopy getMain(PluginEntry entry) {
		return entry.problem == null ? entry.getCopy() : getRemovable(entry);
	}

	/**
	 * @return what waits for the plug-in itself; null if nothing does. A removal of an unused copy isn't that, also if this package installed
	 *         that copy: then its change has the name of the plug-in
	 */
	private WaitingChange getChange(PluginEntry entry) {
		if (waiting == null) {
			return null;
		}
		WaitingChange named = waiting.get(entry.getId());
		if (named != null && named.getRelease() != null) {
			return named;
		}
		PluginCopy main = getMain(entry);
		return main == null ? named : main.isChangeable() ? waiting.get(main.getKey()) : null;
	}

	/** @return whether this copy is removed at the restart. One that a new release takes the place of isn't meant */
	boolean isLeaving(PluginCopy copy) {
		WaitingChange waits = waiting == null || !copy.isChangeable() ? null : waiting.get(copy.getKey());
		return waits != null && waits.getRelease() == null;
	}

	/** Says for each entry what happens to it now, and starts to look for what a click would do. */
	private void refresh() {
		change++;
		List<PluginEntry> offered = new ArrayList<PluginEntry>();
		for (PluginEntry each : entries.values()) {
			each.takenBackWith.clear();
			each.removable = null;
			each.coming = null;
			each.notChanged = null;
			each.other = null;
			each.replacement = null;
			each.leaving = 0;
			PluginCopy main = getMain(each);
			Offer before = each.offer;
			each.offer = null;
			WaitingChange waits = getChange(each);
			String key = waits == null ? each.getId() : waits.getKey();
			for (PluginCopy copy : each.copies) { // the plug-in itself stays when an unused copy of it goes
				each.leaving += copy != main && isLeaving(copy) ? 1 : 0;
			}
			if (waits != null) {
				each.coming = waits.getRelease();
				each.failure = null;
				each.failedWith = null;
				each.state = waits.getRelease() == null ? State.REMOVED
						: downloading != null && queue.get(each.getId()) == downloading ? State.DOWNLOADING
						: queue.containsKey(each.getId()) ? State.WAITS
						: waits.getFailure() != null ? State.NOT_CHANGED
						: each.isInstalled() ? State.UPDATED : State.INSTALLED;
				if (each.state == State.NOT_CHANGED || waits.getRelease() == null && waits.getFailure() != null) {
					each.state = State.NOT_CHANGED;
					each.notChanged = waits.getFailure();
					blame(each, waits);
				}
				String own = key;
				waiting.getTakenBackWith(key).stream().filter(one -> !one.getKey().equals(own)).map(this::getEntryOf).forEach(each.takenBackWith::add);
				continue;
			}
			PluginCopy removable = getRemovable(each);
			each.removable = removable != null && waiting != null && waiting.get(removable.getKey()) != null ? null : removable;
			if (each.failure != null && list != null) {
				each.failed = asPublishedNow(each); // what Try again would get
			}
			each.replacement = list == null || each.failure != null ? null : getReplacement(each);
			if (each.replacement != null) {
				// if the new one has to come first, it isn't known yet whether it can
				each.state = getReplacing(each) == null ? State.CAN_REPLACE : State.CHECKING;
				offered.add(each);
				each.offer = before;
				continue;
			}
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

	/** Looks which other plug-in is to blame for a change that the last start couldn't make. */
	private void blame(PluginEntry entry, WaitingChange change) {
		if (change.getFailure() != WaitingChange.Failure.NEEDS_ANOTHER) {
			return;
		}
		Map<String, PluginNeed> needs = change.getRelease() == null ? Collections.<String, PluginNeed>emptyMap() : change.getRelease().getNeeds();
		for (Map.Entry<String, PluginNeed> need : needs.entrySet()) {
			for (WaitingChange each : waiting.getChanges()) {
				Version version = each == change || each.getRelease() == null ? null : each.getRelease().getContains().get(need.getKey());
				if (version != null && (each.getFailure() != null || !need.getValue().allows(version))) {
					blame(entry, getEntryOf(each), need.getValue().allows(version) ? PluginEntry.Blame.NEEDED : PluginEntry.Blame.STOPS, each.getTo());
					return;
				}
			}
			PluginCopy there = set.getUsed().get(need.getKey());
			if (!need.getValue().allows(there == null ? null : there.getContains().get(need.getKey()))) {
				PluginEntry other = find(need.getKey());
				Version from = need.getValue().getFrom();
				blame(entry, other == null ? new PluginEntry(need.getKey()) : other, PluginEntry.Blame.NEEDED, from == null ? "" : from.toString());
				return;
			}
		}
		waiting.getChanges().stream().filter(each -> each.getFailure() != null && each.getFailure() != WaitingChange.Failure.NEEDS_ANOTHER).findFirst()
				.ifPresent(each -> blame(entry, getEntryOf(each), PluginEntry.Blame.TOGETHER, null));
	}

	private static void blame(PluginEntry entry, PluginEntry other, PluginEntry.Blame why, String version) {
		entry.other = other;
		entry.blame = why;
		entry.otherVersion = version;
	}

	/** @return the plug-in that this one became part of, if that one can take its place; null otherwise */
	private PluginEntry getReplacement(PluginEntry entry) {
		String name = entry.page == null ? null : entry.page.getReplacedBy();
		PluginEntry next = name == null ? null : entries.get(name);
		if (next == null || waiting == null || entry.removable == null || !next.isInstalled() && next.newest == null) {
			return null;
		}
		WaitingChange waits = getChange(next);
		if (waits != null && waits.getRelease() == null) {
			return null; // it goes away
		}
		// others may still need the old one, unless the new one has everything that was in it
		boolean hasAll = next.newest != null && next.newest.getContains().keySet().containsAll(entry.removable.getContains().keySet());
		WaitingChanges.Removal removal = waiting.getRemovedWith(entry.removable);
		return hasAll || removal.getRemoved().size() == 1 && removal.getTakenBack().isEmpty() && removal.getStopping().isEmpty() ? next : null;
	}

	/** @return the version of the one that comes in its place; null if that one is there or comes already */
	private PluginRelease getReplacing(PluginEntry entry) {
		PluginEntry next = entry.replacement;
		return next == null || next.isInstalled() && !isNewer(next) || getChange(next) != null ? null : next.newest;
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
			together = Collections.emptyList();
			slow = false;
			return;
		}
		int now = change;
		PluginList published = list;
		List<InstalledPlugin> installed = waiting.getInstalled();
		Map<PluginEntry, PluginRelease> releases = new LinkedHashMap<PluginEntry, PluginRelease>();
		offered.forEach(each -> releases.put(each, each.replacement != null ? getReplacing(each) : each.getRelease()));
		// one whose replacement is there already needs no plan
		releases.values().removeIf(each -> each == null);
		List<PluginEntry> updates = offered.stream().filter(PluginEntry::isInstalled).collect(Collectors.toList());
		// the version that failed may not fit any more, after something else was changed: then the newest one is tried
		Map<PluginEntry, PluginRelease> newest = new HashMap<PluginEntry, PluginRelease>();
		offered.stream().filter(each -> each.failure != null && each.newest != null && each.newest != each.getRelease()).forEach(each -> newest.put(each, each.newest));
		clock.schedule(() -> ui.execute(() -> {
			if (now == change && offered.stream().anyMatch(each -> each.state == State.CHECKING)) {
				slow = true;
				listener.run();
			}
		}), SLOW, TimeUnit.MILLISECONDS);
		thinking.execute(() -> {
			Map<PluginEntry, UpdatePlan> plans = new LinkedHashMap<PluginEntry, UpdatePlan>();
			releases.forEach((entry, release) -> {
				UpdatePlan plan = UpdatePlan.of(Collections.singleton(release), installed, published, core);
				if (!plan.isPossible() && newest.containsKey(entry)) {
					UpdatePlan other = UpdatePlan.of(Collections.singleton(newest.get(entry)), installed, published, core);
					plan = other.isPossible() ? other : plan;
				}
				plans.put(entry, plan);
			});
			List<PluginRelease> all = new ArrayList<PluginRelease>();
			Set<PluginEntry> replaced = new LinkedHashSet<PluginEntry>();
			UpdatePlan together = null;
			for (PluginEntry each : updates) { // one that stops another is left out, and also one that does so only together with others
				if (!releases.containsKey(each)) {
					replaced.add(each);
				} else if (all.contains(releases.get(each))) { // two became part of the same one, or that one is updated itself
					replaced.add(each);
				} else if (isQuiet(plans.get(each))) {
					all.add(releases.get(each));
					UpdatePlan more = UpdatePlan.of(all, installed, published, core);
					if (isQuiet(more)) {
						together = more;
						replaced.add(each);
					} else {
						all.remove(all.size() - 1);
					}
				}
			}
			UpdatePlan plan = together;
			ui.execute(() -> {
				if (now == change) { // otherwise another answer is on its way
					offer(plans, plan, replaced);
				}
			});
		});
	}

	private static boolean isQuiet(UpdatePlan plan) {
		return plan.isPossible() && plan.getStopping().isEmpty();
	}

	/** @param included the entries that Update all takes, as far as they aren't in the plan themselves */
	private void offer(Map<PluginEntry, UpdatePlan> plans, UpdatePlan plan, Set<PluginEntry> included) {
		slow = false;
		together = plan == null ? Collections.<PluginRelease>emptyList() : new ArrayList<PluginRelease>(plan.getWanted());
		plans.forEach((entry, own) -> {
			if (own.isPossible()) {
				if (entry.failure != null) {
					entry.failed = own.getWanted().get(0);
				}
				Offer offer = new Offer(own.getWanted().get(0), own.isCertain());
				own.getAlsoUpdated().forEach(each -> offer.alsoUpdated.add(entry(each.getName())));
				own.getAlsoInstalled().forEach(each -> offer.alsoInstalled.add(entry(each.getName())));
				own.getStopping().stream().map(each -> find(each.getId())).filter(each -> each != null && !offer.stopping.contains(each)).forEach(offer.stopping::add);
				entry.offer = offer;
			} else {
				entry.offer = null;
				entry.everyWayTried = own.isCertain();
				if (entry.failure != null) { // trying again can't help any more, so the row says that and not why it failed
					entry.failure = null;
					entry.failedWith = null;
					entry.failed = null;
					entry.state = State.NO_WAY;
				}
			}
			if (entry.state == State.CHECKING) {
				entry.state = !own.isPossible() ? State.NO_WAY : entry.replacement != null ? State.CAN_REPLACE
						: entry.isInstalled() ? State.CAN_UPDATE : State.CAN_INSTALL;
			}
		});
		Set<PluginEntry> all = new LinkedHashSet<PluginEntry>();
		if (plan != null) {
			plan.getWanted().forEach(each -> all.add(entry(each.getName())));
			plan.getAlsoUpdated().forEach(each -> all.add(entry(each.getName())));
		}
		included.stream().filter(each -> each.replacement != null).forEach(all::add);
		all.removeIf(each -> !each.isInstalled()); // one that only comes in the place of another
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
		List<PluginEntry> old = wanted.stream().filter(each -> each.replacement != null).collect(Collectors.toList());
		List<PluginRelease> releases = wanted.stream().map(each -> each.replacement == null ? each.getRelease() : getReplacing(each))
				.filter(each -> each != null).distinct().collect(Collectors.toList());
		get(releases, old);
	}

	/** <i>Update all</i>: updates those in {@link #getUpdatable()}, each to the version that was looked for. */
	public void getAll() {
		if (blocked != null || waiting == null || list == null || updatable.isEmpty()) {
			return;
		}
		get(together, updatable.stream().filter(each -> each.replacement != null).collect(Collectors.toList()));
	}

	/** @param old those that go, because they became part of another one */
	private void get(List<PluginRelease> releases, List<PluginEntry> old) {
		if (releases.isEmpty()) {
			replace(old);
			save();
			refresh();
			return;
		}
		UpdatePlan plan = UpdatePlan.of(releases, waiting.getInstalled(), list, core);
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
		replace(old);
		if (idle) {
			downloadNext();
		}
		refresh();
	}

	/** Removes those that became part of another one, which is there or comes. */
	private void replace(List<PluginEntry> old) {
		for (PluginEntry each : old) {
			if (each.removable != null && waiting.get(each.removable.getKey()) == null) {
				WaitingChanges.Removal removal = waiting.getRemovedWith(each.removable);
				if (removal.getRemoved().size() == 1 && removal.getTakenBack().isEmpty() && removal.getStopping().isEmpty()) {
					waiting.remove(each.removable);
				}
			}
		}
	}

	/** @return the removals of those that became part of this one, and that stay if it doesn't come */
	private List<WaitingChange> getReplacedBy(String name) {
		return waiting.getChanges().stream().filter(each -> each.getRelease() == null).filter(each -> {
			PluginEntry entry = getEntryOf(each);
			return entry.page != null && name.equals(entry.page.getReplacedBy());
		}).collect(Collectors.toList());
	}

	/**
	 * <i>Try again</i> for plug-ins that failed, and for changes that the last start couldn't make because their download isn't ready.
	 * @param again entries in {@link State#FAILED} or {@link State#NOT_CHANGED}
	 */
	public void getAgain(Collection<PluginEntry> again) {
		if (blocked != null || waiting == null || list == null) {
			return;
		}
		boolean wasWaiting = false;
		for (PluginEntry each : again) {
			if (each.state == State.NOT_CHANGED && each.coming != null) {
				WaitingChange waits = waiting.get(each.getId());
				if (waits != null) {
					fail(each.getId(), Kind.NOT_READY);
					wasWaiting = true;
				}
				each.coming = null; // the next refresh would do it
			}
		}
		if (wasWaiting) {
			save();
		}
		List<PluginEntry> failed = again.stream().filter(each -> each.failure != null).collect(Collectors.toList());
		failed.forEach(each -> each.failed = asPublishedNow(each));
		get(getFitting(failed));
		if (wasWaiting) {
			refresh();
		}
	}

	/**
	 * Each of them can be tried again alone, but maybe not all at once.
	 * @return as many as fit together, the first ones first. The others keep their button. All of them if not even one fits
	 */
	private List<PluginEntry> getFitting(List<PluginEntry> failed) {
		List<PluginEntry> fitting = new ArrayList<PluginEntry>();
		List<PluginRelease> releases = new ArrayList<PluginRelease>();
		for (PluginEntry each : failed) {
			if (each.getRelease() == null || releases.contains(each.getRelease())) {
				continue;
			}
			releases.add(each.getRelease());
			if (UpdatePlan.of(releases, waiting.getInstalled(), list, core).isPossible()) {
				fitting.add(each);
			} else {
				releases.remove(releases.size() - 1);
			}
		}
		return fitting.isEmpty() ? failed : fitting;
	}

	/** <i>Don't update</i>, <i>Don't install</i> and <i>Don't remove</i>: takes back changes that the last start couldn't make. */
	public void giveUp(Collection<PluginEntry> entries) {
		entries.forEach(this::undo);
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
				if (problem.getKind() == Kind.NOT_SAVED) {
					entry(job.release.getName()).notSaved = getReason(job.release, problem);
				}
				fail(job.release.getName(), problem.getKind());
				if (problem.getKind() == Kind.RESTART_FIRST) { // downloading again doesn't help
					trouble = PluginExchange.getTrouble(folder);
					blocked = trouble == null ? null : trouble.isReadable() ? Blocked.UNFINISHED : Blocked.UNREADABLE;
				}
			}
		}
		save();
		if (downloading == job) {
			downloadNext();
		}
		refresh();
	}

	/** @return why a file couldn't be saved: the system says it in its own language, if at all, so this looks itself */
	private PluginEntry.NotSaved getReason(PluginRelease release, PluginInstallException problem) {
		File there = folder;
		while (there != null && !there.isDirectory()) {
			there = there.getParentFile();
		}
		if (there != null && there.getUsableSpace() < UNPACKED * release.getSize()) {
			return PluginEntry.NotSaved.DISK_FULL;
		}
		for (Throwable each = problem; each != null; each = each.getCause()) {
			if (each instanceof AccessDeniedException) {
				return PluginEntry.NotSaved.NOT_ALLOWED;
			}
		}
		return there == null || !there.canWrite() ? PluginEntry.NotSaved.NOT_ALLOWED : PluginEntry.NotSaved.IN_USE;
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
		boolean isRemoval = waiting.get(key).getRelease() == null;
		waiting.getTakenBackWith(key).forEach(this::forget);
		waiting.takeBack(key);
		if (!isRemoval) {
			getReplacedBy(key).forEach(each -> waiting.takeBack(each.getKey()));
		}
	}

	/** Stops the download of a change that isn't made any more. */
	private void forget(WaitingChange change) {
		if (change.getRelease() != null) {
			drop(queue.remove(change.getRelease().getName()));
		}
		batch.remove(change.getKey());
	}

	/**
	 * What waited was written down at an earlier time. Since then the address or the check sum can have been corrected.
	 * @return the version that failed as the list has it now; the newest one if the list no longer has it
	 */
	private PluginRelease asPublishedNow(PluginEntry entry) {
		if (entry.failed == null) {
			return null;
		}
		return list.getReleases(entry.failed.getName()).stream().filter(each -> each.getVersion().equals(entry.failed.getVersion())).findFirst()
				.orElse(entry.newest != null ? entry.newest : entry.failed);
	}

	private void save() {
		try {
			unsaved = true;
			List<WaitingChange> gone = waiting.save().stream().filter(each -> !queue.containsKey(each.getKey()) && each.getFailure() == null)
					.collect(Collectors.toList());
			if (!gone.isEmpty()) { // somebody deleted what was ready. Nothing is left out in silence
				gone.stream().filter(each -> waiting.get(each.getKey()) != null).forEach(each -> fail(each.getKey(), Kind.NOT_READY));
				waiting.save();
			}
			unsaved = false;
		} catch (IOException e) {
			Debug.println(getClass(), "Can't write down what waits for the restart", e);
			blocked = blocked == null ? Blocked.NOT_WRITABLE : blocked;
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
		WaitingChange waits = getChange(entry);
		if (waits != null) {
			takeBack(waits.getKey());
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

	PluginEntry getEntryOf(PluginCopy copy) {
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

	/** Removes a copy that isn't used, at the restart. The plug-in itself stays as it is. */
	public void remove(PluginFacts.Leftover leftover) {
		if (blocked != null || !leftover.isRemovable() || waiting.get(leftover.copy.getKey()) != null) {
			return;
		}
		waiting.remove(leftover.copy);
		save();
		refresh();
	}

	/** Takes back {@link #remove(PluginFacts.Leftover)}. */
	public void undo(PluginFacts.Leftover leftover) {
		if (blocked == null) {
			takeBack(leftover.copy.getKey());
			save();
			refresh();
		}
	}

	/** @return how many copies that aren't used go away at the restart, besides those in {@link State#REMOVED} */
	public int getLeaving() {
		return entries.values().stream().mapToInt(each -> each.leaving).sum();
	}

	/** @return what the page of a plug-in says about it, as things are now */
	public PluginFacts getFacts(PluginEntry entry) {
		return new PluginFacts(this, entry);
	}

	/**
	 * Counts the bytes of a plug-in on the disk. The listener hears when that is done.
	 * @return the bytes of what is installed, or of what waits for the restart if it is new; -1 while they are counted
	 */
	public long getSizeOnDisk(PluginEntry entry) {
		List<File> files = entry.getCopy() != null ? entry.getCopy().getFiles()
				: Collections.singletonList(folder.toPath().resolve(PluginInstaller.ARRIVING).resolve(PluginInstaller.READY).resolve(entry.getId() + "-" + entry.getNewVersion()).toFile());
		long all = 0;
		for (File each : files) {
			if (!sizes.containsKey(each)) {
				sizes.put(each, null);
				later(() -> {
					long size = count(each);
					ui.execute(() -> {
						sizes.put(each, size);
						listener.run();
					});
				});
			}
			all = all < 0 || sizes.get(each) == null ? -1 : all + sizes.get(each);
		}
		return all;
	}

	private static long count(File root) {
		try (Stream<Path> all = Files.walk(root.toPath())) {
			return all.map(Path::toFile).filter(File::isFile).mapToLong(File::length).sum();
		} catch (IOException | UncheckedIOException e) {
			Debug.println(PluginShelf.class, "Can't count " + root, e);
			return 0;
		}
	}

	/**
	 * Gets a screenshot, from this computer or from the internet. Call it only when it is shown: nothing is loaded before. The listener hears
	 * when there is something else to show.
	 */
	public Picture getPicture(PluginScreenshot wanted) {
		String key = wanted.toString();
		Picture now = shown.get(key);
		if (now == null) {
			now = new Picture(Picture.Kind.LOADING, null);
			shown.put(key, now);
			boolean canLoad = connection != Connection.OFFLINE && wanted.getPath() == null; // only the list knows the address
			later(() -> {
				Picture arrived = load(wanted, canLoad);
				ui.execute(() -> {
					shown.put(key, arrived);
					listener.run();
				});
			});
		}
		// until the list is there, nobody knows whether it can be loaded
		return now.kind == Picture.Kind.NEEDS_INTERNET && connection == Connection.CHECKING ? new Picture(Picture.Kind.LOADING, null) : now;
	}

	private Picture load(PluginScreenshot wanted, boolean canLoad) {
		try {
			Object image = canLoad ? pictures.get(wanted) : pictures.find(wanted);
			return new Picture(image == null ? Picture.Kind.NEEDS_INTERNET : Picture.Kind.READY, image);
		} catch (PluginInstallException e) {
			Debug.println(getClass(), "Can't get the picture " + wanted, e);
			return new Picture(e.getKind() == Kind.OFFLINE || e.getKind() == Kind.DOWNLOAD_STOPPED ? Picture.Kind.NEEDS_INTERNET : Picture.Kind.UNUSABLE, null);
		}
	}

	private void later(Runnable work) {
		if (!closed) {
			pages.execute(work);
		}
	}

	/** @return null if the list couldn't be read yet */
	PluginList getList() {
		return list;
	}

	/** @return null if what waits can't be read */
	WaitingChanges getWaiting() {
		return waiting;
	}

	Version getCore() {
		return core;
	}

	boolean isPart(String id) {
		return parts.contains(id);
	}

	/** @return the texts that UnBBayes came with; null if it has none for this one */
	PluginPage getPageInside(String name) {
		return inside.get(name);
	}

	URI getPageOf(PluginRelease release) {
		return download.getPage(release);
	}

	/** For tests: a list that can't be used. */
	void setConnection(Connection connection) {
		this.connection = connection;
	}

	/** For tests: one of the published versions. */
	PluginRelease getRelease(String name, String version) {
		return list.getReleases(name).stream().filter(each -> each.getVersion().equals(version)).findFirst().get();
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
		clock.shutdown(); // not at once: an interrupted thread would close the file with the locks
		downloads.shutdown();
		pages.shutdownNow();
	}
}
