package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.registry.Version;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;
import unbbayes.util.extension.install.WaitingChange.Failure;

/**
 * Makes the {@link WaitingChanges} at the start of UnBBayes, before any plug-in is loaded.
 * <p>
 * <b>Whenever the program is stopped, also in the middle, every plug-in is the old or the new version after the next start.</b> Nothing is
 * copied or unpacked here: whole folders are moved, and each move is done or not done. It goes like this for each plug-in, or for those
 * that need each other in a circle:
 * <ol>
 * <li>The moves are written to the file {@value #JOURNAL}.</li>
 * <li>The old folders go to {@value #REPLACED}, and then the new ones come from {@value PluginInstaller#READY}.</li>
 * <li>The file says that all is done. <b>This is the moment when the new version counts.</b></li>
 * <li>The change is taken off the waiting ones, and the file is deleted.</li>
 * </ol>
 * If a move fails, those before it are taken back at once. If the program is stopped, the next start does that, or finishes when step 3 was
 * reached. The other plug-ins go on, except those that need the failed one.
 * <p>
 * <b>Nothing in {@value #REPLACED} is deleted here,</b> because the user can have saved files in an old folder. {@link KeptFiles} keeps those,
 * and then deletes the rest.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginExchange {

	static final String JOURNAL = "exchange.json";
	static final String REPLACED = ".replaced";
	/** How many starts in a row couldn't put things in order. It is there only while that is so. */
	static final String UNFINISHED = "unfinished";
	private static final int FORMAT = 1;

	/**
	 * Why nothing can be changed until it is repaired. It is told by the files alone, so the start and the window, which opens later, say the
	 * same.
	 */
	public static final class Trouble {

		private final boolean readable;
		private final boolean again;
		private final List<String> missing;

		private Trouble(boolean readable, boolean again, List<String> missing) {
			this.readable = readable;
			this.again = again;
			this.missing = missing;
		}

		/**
		 * @return true if the last start couldn't finish or take back its changes, mostly because a file is in use. The next start tries again.
		 *         False if what it wrote down can't be read: then no start can go on, until {@link PutAside#run} was called
		 */
		public boolean isReadable() {
			return readable;
		}

		/** @return whether more than one start in a row has tried it */
		public boolean isAgain() {
			return again;
		}

		/** @return the names of the plug-ins that may be missing now; empty if nobody knows */
		public List<String> getMissing() {
			return Collections.unmodifiableList(missing);
		}
	}

	/** What the start did. */
	public static final class Result {

		private final List<WaitingChange> done = new ArrayList<WaitingChange>();
		private final List<WaitingChange> notDone = new ArrayList<WaitingChange>();
		private Trouble trouble;

		/** @return why nothing can be changed any more before it is repaired; null if all is in order */
		public Trouble getTrouble() {
			return trouble;
		}

		/** @return what was changed: updated, new or removed */
		public List<WaitingChange> getDone() {
			return Collections.unmodifiableList(done);
		}

		/** @return what goes on waiting. {@link WaitingChange#getFailure()} says why; null if another UnBBayes is open */
		public List<WaitingChange> getNotDone() {
			return Collections.unmodifiableList(notDone);
		}
	}

	private final Path plugins;
	private final Path arriving;
	private final Collection<PluginCopy> others;
	private final Version core;
	private final Disk disk;
	private final Result result = new Result();

	private PluginExchange(File plugins, Collection<PluginCopy> others, Version core, Disk disk) {
		this.plugins = plugins.toPath().toAbsolutePath().normalize();
		this.arriving = this.plugins.resolve(PluginInstaller.ARRIVING);
		this.others = others;
		this.core = core;
		this.disk = disk;
	}

	/**
	 * @param plugins the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param others the plug-ins in the other folders that UnBBayes loads, see {@link PluginCopy#readOtherFolder(File)}
	 * @param core the version of the UnBBayes that is starting
	 * @param lock of the same folder. If it isn't {@linkplain PluginFolderLock#isAlone() alone}, nothing is changed
	 * @return what was done
	 * @throws IOException if the folder can't be read. UnBBayes can start in any case
	 */
	public static Result run(File plugins, Collection<PluginCopy> others, Version core, PluginFolderLock lock) throws IOException {
		return run(plugins, others, core, lock.isAlone(), new Disk());
	}

	/** For tests: a disk that stops the program. */
	static Result run(File plugins, Collection<PluginCopy> others, Version core, boolean alone, Disk disk) throws IOException {
		PluginExchange exchange = new PluginExchange(plugins, others, core, disk);
		if (alone) {
			exchange.run();
		} else {
			exchange.allNotDone(null);
		}
		exchange.result.trouble = getTrouble(plugins);
		return exchange.result;
	}

	/**
	 * @param plugins the folder for the user's plug-ins
	 * @return what stops all changes in it; null if nothing does. It only reads
	 */
	public static Trouble getTrouble(File plugins) {
		Path folder = plugins.toPath().toAbsolutePath().normalize();
		Path arriving = folder.resolve(PluginInstaller.ARRIVING);
		try {
			List<WaitingChange> waiting = WaitingChanges.read(arriving);
			if (!Files.exists(arriving.resolve(JOURNAL))) {
				return null;
			}
			Journal journal = new Journal(folder);
			// one that is new wasn't there before, and nobody misses one that goes
			List<String> missing = waiting.stream().filter(each -> !journal.done && journal.isOf(each) && each.getFrom() != null && each.getRelease() != null)
					.map(WaitingChange::getName).collect(Collectors.toList());
			return new Trouble(true, getStarts(arriving) > 1, missing);
		} catch (IOException e) {
			Debug.println(PluginExchange.class, "What the last start left can't be read", e);
			return new Trouble(false, false, Collections.<String>emptyList());
		}
	}

	private static int getStarts(Path arriving) {
		Path file = arriving.resolve(UNFINISHED);
		try {
			return Files.exists(file) ? Integer.parseInt(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).trim()) : 0;
		} catch (IOException | NumberFormatException e) { // then it is told as if it were the first time
			Debug.println(PluginExchange.class, "Can't read " + file, e);
			return 0;
		}
	}

	/** Counts this start if it leaves something for the next one. */
	private void count() {
		Path file = arriving.resolve(UNFINISHED);
		try {
			if (Files.exists(arriving.resolve(JOURNAL))) {
				disk.write(file, String.valueOf(getStarts(arriving) + 1));
			} else if (Files.exists(file)) {
				disk.delete(file);
			}
		} catch (IOException e) {
			Debug.println(PluginExchange.class, "Can't count this start", e);
		}
	}

	private void allNotDone(Failure why) {
		try {
			WaitingChanges.read(arriving).forEach(each -> result.notDone.add(each.withFailure(why)));
		} catch (IOException e) { // the trouble tells it
			Debug.println(PluginExchange.class, "Nobody knows what waits", e);
		}
	}

	private void run() throws IOException {
		Trouble before = getTrouble(plugins.toFile());
		if (before != null && !before.isReadable()) {
			allNotDone(Failure.BLOCKED);
			return;
		}
		if (before != null) {
			try {
				recover();
			} catch (IOException e) {
				Debug.println(PluginExchange.class, "What the last start left can't be put in order now. The next start tries again", e);
				allNotDone(Failure.BLOCKED);
				count();
				return;
			}
		}
		exchange();
		count();
	}

	private void exchange() throws IOException {
		List<WaitingChange> waiting = WaitingChanges.read(arriving);
		if (waiting.isEmpty()) {
			return;
		}
		List<PluginCopy> copies = new ArrayList<PluginCopy>(others);
		copies.addAll(PluginCopy.readUserFolder(plugins.toFile()));
		PluginSet set = new PluginSet(copies, core);
		PluginInstaller.putBackWhatWasReady(arriving, disk); // what can't be put back is NOT_READY below
		Map<String, Failure> failures = new LinkedHashMap<String, Failure>();
		for (WaitingChange each : waiting) {
			if (each.getRelease() != null && !each.getRelease().getUnBBayes().allows(core)) {
				failures.put(each.getKey(), Failure.OTHER_UNBBAYES);
			} else if (each.getRelease() != null && !isComplete(WaitingChanges.getReady(arriving, each.getRelease()))) {
				failures.put(each.getKey(), Failure.NOT_READY);
			}
		}
		List<WaitingChange> applied = new ArrayList<WaitingChange>();
		List<WaitingChange> group = new ArrayList<WaitingChange>();
		List<List<WaitingChange>> steps = new ArrayList<List<WaitingChange>>();
		skipThoseThatNeed(failures, set, waiting, applied);
		for (List<WaitingChange> each : getGroups(set, waiting, failures.keySet())) {
			group.addAll(each);
			List<WaitingChange> after = new ArrayList<WaitingChange>(applied);
			steps.forEach(after::addAll);
			after.addAll(group);
			if (set.isWorking(after)) { // the program can be stopped after each of them, so each has to work without the later ones
				steps.add(group);
				group = new ArrayList<WaitingChange>();
			}
		}
		for (List<WaitingChange> step : steps) {
			if (step.stream().anyMatch(each -> failures.containsKey(each.getKey()))) {
				continue;
			}
			try {
				exchange(step, set, waiting, applied);
				applied.addAll(step);
				result.done.addAll(step);
			} catch (IOException e) {
				Debug.println(PluginExchange.class, "Not changed now, and tried again at the next start: " + step, e);
				Failure why = canWrite() && !isDenied(e) ? Failure.IN_USE : Failure.NOT_WRITABLE;
				step.forEach(each -> failures.put(each.getKey(), why));
				if (Files.exists(arriving.resolve(JOURNAL))) { // it couldn't be taken back, or not written down. The next start has to do it
					break;
				}
				skipThoseThatNeed(failures, set, waiting, applied);
			}
		}
		for (WaitingChange each : waiting) {
			if (!applied.contains(each)) {
				result.notDone.add(each.withFailure(failures.getOrDefault(each.getKey(), Failure.IN_USE)));
			}
		}
		if (!Files.exists(arriving.resolve(JOURNAL))) {
			try {
				WaitingChanges.write(disk, arriving, result.notDone);
				WaitingChanges.deleteUnused(arriving, result.notDone);
			} catch (IOException e) { // what is done is written down already, only the reasons aren't
				Debug.println(PluginExchange.class, "Can't write down why something wasn't changed", e);
			}
		}
	}

	/** @return whether a file can be made in the folder. The rights that a system names don't tell it everywhere, so this tries it */
	private boolean canWrite() {
		try {
			Files.delete(Files.createTempFile(plugins, ".try", null));
			return true;
		} catch (IOException e) {
			Debug.println(PluginExchange.class, "Can't write in " + plugins, e);
			return false;
		}
	}

	/**
	 * @return whether a move failed for the rights on a folder, and not because a file is in use: one plug-in's folder can be read-only
	 *         while the folder for plug-ins isn't (#4558). Windows says "access denied" for an open file too, where the rights allow the move
	 */
	private static boolean isDenied(IOException problem) {
		if (!(problem instanceof AccessDeniedException)) {
			return false;
		}
		AccessDeniedException denied = (AccessDeniedException) problem;
		return Stream.of(denied.getFile(), denied.getOtherFile()).filter(Objects::nonNull).map(name -> Paths.get(name)).anyMatch(path -> {
			Path parent = path.getParent();
			// a folder that moves to another one needs the right to be changed itself, and both folders around it
			return Files.isDirectory(path) && !Files.isWritable(path) || parent != null && Files.isDirectory(parent) && !Files.isWritable(parent);
		});
	}

	private static void skipThoseThatNeed(Map<String, Failure> failures, PluginSet set, List<WaitingChange> waiting, List<WaitingChange> applied) {
		Set<String> back = set.getTakenBackWith(waiting, failures.keySet());
		if (applied.stream().anyMatch(each -> back.contains(each.getKey()))) { // what is done works without all the others
			waiting.forEach(each -> back.add(each.getKey()));
			applied.forEach(each -> back.remove(each.getKey()));
		}
		back.forEach(each -> failures.putIfAbsent(each, Failure.NEEDS_ANOTHER));
	}

	/**
	 * @return the changes that can be made one after the other, so that a failure keeps back as few as possible. Those that others need come
	 *         first. Those that need each other are together
	 */
	private static List<List<WaitingChange>> getGroups(PluginSet set, List<WaitingChange> waiting, Set<String> without) {
		List<WaitingChange> left = waiting.stream().filter(each -> !without.contains(each.getKey())).collect(Collectors.toList());
		Map<String, Set<String>> takenBack = new LinkedHashMap<String, Set<String>>();
		left.forEach(each -> takenBack.put(each.getKey(), set.getTakenBackWith(left, Collections.singleton(each.getKey()))));
		// what more others need takes more back with it
		left.sort((a, b) -> Integer.compare(takenBack.get(b.getKey()).size(), takenBack.get(a.getKey()).size()));
		List<List<WaitingChange>> groups = new ArrayList<List<WaitingChange>>();
		Set<String> grouped = new HashSet<String>();
		for (WaitingChange each : left) {
			if (!grouped.contains(each.getKey())) {
				List<WaitingChange> group = left.stream().filter(other -> takenBack.get(each.getKey()).contains(other.getKey())
						&& takenBack.get(other.getKey()).contains(each.getKey())).collect(Collectors.toList());
				group.forEach(other -> grouped.add(other.getKey()));
				groups.add(group);
			}
		}
		return groups;
	}

	/** Whether everything that was unpacked is still there and the same, and nothing else. */
	private static boolean isComplete(Path ready) {
		try {
			JSONObject files = new JSONObject(new String(Files.readAllBytes(ready.resolve(PluginInstaller.NOTE)), StandardCharsets.UTF_8))
					.getJSONObject("files");
			Map<String, String> found = new TreeMap<String, String>();
			Path root = ready.resolve(PluginInstaller.FILES);
			Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
					found.put(relative(root, file), attributes.isRegularFile() ? KeptFiles.sha256(file) : "a link");
					return FileVisitResult.CONTINUE;
				}
			});
			Map<String, String> published = new TreeMap<String, String>();
			files.keySet().forEach(each -> published.put(each, files.getString(each)));
			return !found.isEmpty() && found.equals(published);
		} catch (IOException | JSONException e) {
			Debug.println(PluginExchange.class, "Not ready: " + ready, e);
			return false;
		}
	}

	/** Makes the changes of one group, all or none. */
	private void exchange(List<WaitingChange> group, PluginSet set, List<WaitingChange> waiting, List<WaitingChange> applied) throws IOException {
		List<Path[]> moves = new ArrayList<Path[]>();
		Set<Path> leaving = new HashSet<Path>();
		Path installed = Files.createDirectories(plugins.resolve(PluginCopy.INSTALLED));
		for (WaitingChange each : group) { // first all that go: a new folder often has the name of an old one
			PluginCopy old = set.getCopy(each.getKey());
			List<Path> gone = new ArrayList<Path>();
			if (old != null) {
				old.getFolders().forEach(folder -> gone.add(plugins.resolve(folder)));
			}
			String name = each.getName().replaceAll("[^A-Za-z0-9._-]", "_"); // of one added by hand, it is an id that can be anything
			Path note = installed.resolve(name + ".json");
			boolean hasNote = isNoted(each) && Files.exists(note);
			if (gone.isEmpty() && !hasNote) {
				continue;
			}
			String version = old == null ? "gone" : old.getVersion().replaceAll("[^A-Za-z0-9._-]", "_"); // that can be anything too
			Path place = plugins.resolve(REPLACED).resolve(name + "-" + version + "-" + UUID.randomUUID().toString().substring(0, 8));
			Files.createDirectories(place.resolve(PluginInstaller.FILES));
			for (Path folder : gone) {
				moves.add(new Path[] { folder, place.resolve(PluginInstaller.FILES).resolve(folder.getFileName()) });
				leaving.add(folder);
			}
			if (hasNote) {
				moves.add(new Path[] { note, place.resolve(PluginInstaller.NOTE) });
			}
		}
		Set<Path> taken = new HashSet<Path>();
		for (WaitingChange each : group) {
			if (each.getRelease() != null) {
				Path ready = WaitingChanges.getReady(arriving, each.getRelease());
				JSONObject folders = new JSONObject();
				for (Path folder : list(ready.resolve(PluginInstaller.FILES))) {
					Path to = getFreePlace(folder.getFileName().toString(), leaving, taken);
					taken.add(to);
					moves.add(new Path[] { folder, to });
					folders.put(folder.getFileName().toString(), to.getFileName().toString());
				}
				JSONObject note = new JSONObject(new String(Files.readAllBytes(ready.resolve(PluginInstaller.NOTE)), StandardCharsets.UTF_8));
				disk.write(ready.resolve("installed.json"), note.put("folders", folders).toString(1));
				moves.add(new Path[] { ready.resolve("installed.json"), installed.resolve(each.getName() + ".json") });
			}
		}
		writeJournal(group, moves, false);
		try {
			for (Path[] move : moves) {
				disk.move(move[0], move[1]);
			}
			writeJournal(group, moves, true);
		} catch (IOException e) {
			takeBack(moves);
			disk.delete(arriving.resolve(JOURNAL));
			throw e;
		}
		try {
			finish(group, waiting.stream().filter(each -> !applied.contains(each)).collect(Collectors.toList()));
		} catch (IOException e) { // the new versions are in place and count. The next start finishes this
			Debug.println(PluginExchange.class, "The plug-ins are changed, but that isn't written down yet: " + group, e);
			applied.addAll(group);
			result.done.addAll(group);
			throw e;
		}
	}

	private static boolean isNoted(WaitingChange change) {
		return change.getKey().equals(change.getName()); // the key of one that was added by hand has a slash
	}

	/** Somebody can have put another plug-in into a folder with this name. It stays, and the loader takes the newest of each plug-in. */
	private Path getFreePlace(String name, Set<Path> leaving, Set<Path> taken) {
		return getFreePlace(plugins, name, leaving, taken);
	}

	static Path getFreePlace(Path plugins, String name, Set<Path> leaving, Set<Path> taken) {
		Path place = plugins.resolve(name);
		for (int i = 2; taken.contains(place) || Files.exists(place, LinkOption.NOFOLLOW_LINKS) && !leaving.contains(place); i++) {
			place = plugins.resolve(name + "-" + i);
		}
		return place;
	}

	private static List<Path> list(Path folder) throws IOException {
		List<Path> all = new ArrayList<Path>();
		try (DirectoryStream<Path> each = Files.newDirectoryStream(folder)) {
			each.forEach(all::add);
		}
		Collections.sort(all);
		return all;
	}

	private void writeJournal(List<WaitingChange> group, List<Path[]> moves, boolean done) throws IOException {
		JSONArray changes = new JSONArray();
		// with the version, because the user can want something else for the same plug-in before the next start
		group.forEach(each -> changes.put(new JSONArray().put(each.getKey()).put(each.getTo() == null ? "" : each.getTo())));
		JSONArray all = new JSONArray();
		moves.forEach(each -> all.put(new JSONArray().put(relative(plugins, each[0])).put(relative(plugins, each[1]))));
		disk.write(arriving.resolve(JOURNAL),
				new JSONObject().put("format", FORMAT).put("done", done).put("changes", changes).put("moves", all).toString(1));
	}

	private static String relative(Path root, Path file) {
		return root.relativize(file).toString().replace('\\', '/');
	}

	/** Takes the changes off the waiting ones, and then the journal has nothing to say any more. */
	private void finish(Collection<WaitingChange> group, Collection<WaitingChange> waiting) throws IOException {
		Set<WaitingChange> left = new LinkedHashSet<WaitingChange>(waiting);
		left.removeAll(group);
		WaitingChanges.write(disk, arriving, left);
		disk.delete(arriving.resolve(JOURNAL));
	}

	private void takeBack(List<Path[]> moves) throws IOException {
		takeBack(moves, disk);
	}

	/** Undoes the moves that were made, the last one first. It can be stopped too, and done again. */
	static void takeBack(List<Path[]> moves, Disk disk) throws IOException {
		for (int i = moves.size() - 1; i >= 0; i--) {
			Path from = moves.get(i)[0];
			Path to = moves.get(i)[1];
			// the same name can be there twice: as an old folder that goes, and as the new one. Only a move that was made left its first place
			if (Files.exists(to, LinkOption.NOFOLLOW_LINKS) && !Files.exists(from, LinkOption.NOFOLLOW_LINKS) && !isOldThere(moves, i)) {
				// somebody can have deleted the downloads since then. Without their folder, no start would come to the old version (#4070)
				Files.createDirectories(from.getParent());
				disk.move(to, from);
			}
		}
	}

	/**
	 * If the downloads were deleted, a new folder is missing in its first place although it was never moved. What has its name in the
	 * plug-ins' folder is then the old one, which must stay.
	 *
	 * @return whether the old folder that had to leave the target of this move first is still there, or there again
	 */
	private static boolean isOldThere(List<Path[]> moves, int move) {
		Path place = moves.get(move)[1];
		for (Path[] earlier : moves.subList(0, move)) {
			if (earlier[0].equals(place)) {
				// the folder that it goes to is made before the first move. If that is gone too, nothing can be told from it
				return !Files.exists(earlier[1], LinkOption.NOFOLLOW_LINKS) && Files.isDirectory(earlier[1].getParent());
			}
		}
		return false;
	}

	/** What the last start, which was stopped, left to do. */
	private void recover() throws IOException {
		Journal journal = new Journal(plugins);
		if (journal.done) {
			List<WaitingChange> waiting = WaitingChanges.read(arriving);
			List<WaitingChange> group = waiting.stream().filter(journal::isOf).collect(Collectors.toList());
			finish(group, waiting);
			result.done.addAll(group);
		} else {
			takeBack(journal.moves);
			disk.delete(arriving.resolve(JOURNAL));
		}
	}

	/** What {@link PluginExchange#writeJournal} wrote. */
	static final class Journal {

		final boolean done;
		final List<Path[]> moves = new ArrayList<Path[]>();
		private final Map<String, String> made = new LinkedHashMap<String, String>();

		/** @throws IOException if it can't be read */
		Journal(Path plugins) throws IOException {
			Path file = plugins.resolve(PluginInstaller.ARRIVING).resolve(JOURNAL);
			try {
				JSONObject text = new JSONObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
				if (text.getInt("format") != FORMAT) {
					throw new JSONException("format " + text.getInt("format"));
				}
				done = text.getBoolean("done");
				for (Object each : text.getJSONArray("changes")) {
					made.put(((JSONArray) each).getString(0), ((JSONArray) each).getString(1));
				}
				for (Object each : text.getJSONArray("moves")) {
					moves.add(new Path[] { inside(plugins, ((JSONArray) each).getString(0)), inside(plugins, ((JSONArray) each).getString(1)) });
				}
			} catch (JSONException | ClassCastException | IllegalArgumentException e) {
				throw new IOException(file + " can't be read: " + e.getMessage(), e);
			}
		}

		/** @return whether this change, to this version, was being made */
		boolean isOf(WaitingChange change) {
			return (change.getTo() == null ? "" : change.getTo()).equals(made.get(change.getKey()));
		}

		private static Path inside(Path plugins, String name) {
			Path path = plugins.resolve(name).normalize();
			if (!path.startsWith(plugins) || path.equals(plugins)) {
				throw new IllegalArgumentException(name + " is outside");
			}
			return path;
		}
	}
}
