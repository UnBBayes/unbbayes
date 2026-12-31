package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.java.plugin.registry.Version;
import org.java.plugin.standard.StandardPluginLocation;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.Folder.QuickDisk;
import unbbayes.util.extension.install.PluginExchange.Result;
import unbbayes.util.extension.install.WaitingChange.Failure;

/** What happens to the files at the start (#4067). */
public class PluginExchangeTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;

	@Before
	public void setUp() {
		folder = new Folder(root.getRoot());
	}

	private static PluginList list() throws IOException {
		return Folder.list("base, 1.0.0", "base, 2.0.0", "user, 1.0.0, base 1.0.0", "user, 2.0.0, base 2.0.0", "alone, 1.0.0", "alone, 2.0.0",
				"new, 1.0.0, base 2.0.0");
	}

	private static String done(Result result) {
		return Folder.names(result.getDone());
	}

	private static String notDone(Result result) {
		return result.getNotDone().stream().map(each -> each + " " + each.getFailure()).sorted().collect(Collectors.joining(", "));
	}

	private List<String> inside(String name) {
		String[] all = new File(folder.plugins, name).list();
		return all == null ? Collections.<String>emptyList() : Stream.of(all).sorted().collect(Collectors.toList());
	}

	/** An update of two that need each other, one that is new, one that goes, and one that nobody needs. */
	private void prepareAll() throws IOException {
		folder.install(list(), "user 1.0.0", "alone 1.0.0");
		Folder.unzip(folder.plugins, "by-hand", Folder.manifest("hand", "1.0.0", "5.0.0"));
		WaitingChanges waiting = folder.add(list(), "base 2.0.0", "new 1.0.0", "alone 2.0.0");
		waiting.remove(waiting.getSet().getCopy("by-hand/"));
		waiting.save();
	}

	private static final String BEFORE = "alone 1.0.0, base 1.0.0, hand 1.0.0, user 1.0.0";
	private static final String AFTER = "alone 2.0.0, base 2.0.0, new 1.0.0, user 2.0.0";
	private static final String ALL = "alone 1.0.0 -> 2.0.0, base 1.0.0 -> 2.0.0, hand 1.0.0 -> removed, new -> 1.0.0, user 1.0.0 -> 2.0.0";

	@Test
	public void everythingAtOnce() throws Exception {
		prepareAll();
		assertEquals("nothing changes before the restart", BEFORE, folder.installed());
		Result result = folder.restart();
		assertEquals(ALL, done(result));
		assertEquals("", notDone(result));
		assertEquals(AFTER, folder.installed());
		assertEquals("base 2.0.0", folder.files().get("base/code.txt"));
		assertFalse(folder.files().containsKey("by-hand/code.txt"));
		assertFalse("the old part has another folder name", folder.files().containsKey("part.base-1.0.0/plugin.xml"));
		assertEquals("[]", inside(".arriving/ready").toString());
		assertEquals("[ready]", inside(".arriving").toString());
		assertEquals("the next start has nothing to do", "", done(folder.restart()));
		assertEquals(AFTER, folder.installed());
	}

	/** The user can have saved a file in a folder that goes. {@link KeptFiles} looks for it later; until then, everything stays. */
	@Test
	public void nothingThatIsTakenOutIsDeleted() throws Exception {
		folder.install(list(), "user 1.0.0");
		Path mine = Files.write(folder.plugins.toPath().resolve("base/mine.net"), "my model".getBytes());
		WaitingChanges waiting = folder.waiting();
		waiting.remove(waiting.getSet().getCopy("base"));
		waiting.save();
		folder.restart();
		assertFalse(Files.exists(mine));
		assertEquals("", folder.installed());
		String place = inside(".replaced").stream().filter(each -> each.startsWith("base-1.0.0-")).findFirst().get();
		assertEquals("my model", new String(Files.readAllBytes(folder.plugins.toPath().resolve(".replaced/" + place + "/files/base/mine.net"))));
		assertTrue("the note tells which files are the user's", inside(".replaced/" + place).contains("files.json"));
	}

	/** What the loader finds is exactly what is in place, before and after. */
	@Test
	public void theLoaderFindsOnlyWhatIsInPlace() throws Exception {
		prepareAll();
		for (int i = 0; i < 2; i++) {
			for (File each : folder.plugins.listFiles()) {
				assertEquals(each.getName(), !each.getName().startsWith("."), StandardPluginLocation.create(each) != null);
			}
			folder.restart();
		}
	}

	// ---- the program is stopped in the middle

	/** Not an exception that anything catches: the program is gone. */
	private static final class Stopped extends Error {

		private static final long serialVersionUID = 1L;
	}

	/** Stops the program before a step. That is the same as after the one before it. */
	private static final class StoppingDisk extends QuickDisk {

		private final int last;
		private int steps;
		private int moves;
		/** The step, and the move, that puts the first new folder where the old one was; 0 before it. */
		private int swap;
		private int swapMove;

		/** @param last the first step that isn't done; 0 to do all of them */
		StoppingDisk(int last) {
			this.last = last;
		}

		private interface Step {
			void run() throws IOException;
		}

		private void step(Step step) throws IOException {
			steps++;
			if (steps == last) {
				throw new Stopped();
			}
			step.run();
		}

		@Override
		void move(Path from, Path to) throws IOException {
			moves++;
			if (swap == 0 && from.toString().contains(PluginInstaller.READY)) {
				swap = steps + 1;
				swapMove = moves;
			}
			step(() -> super.move(from, to));
		}

		@Override
		void write(Path file, String text) throws IOException {
			step(() -> super.write(file, text));
		}

		@Override
		void delete(Path file) throws IOException {
			step(() -> super.delete(file));
		}
	}

	private static void copy(Path from, Path to) throws IOException {
		try (Stream<Path> all = Files.walk(from)) {
			for (Path each : all.collect(Collectors.toList())) {
				Files.copy(each, to.resolve(from.relativize(each).toString()));
			}
		}
	}

	/** Every file of each plug-in, by the name of its folder without the version: so a half one shows. */
	private static Map<String, String> byPlugin(Map<String, String> files) {
		Map<String, String> all = new TreeMap<String, String>();
		files.forEach((name, text) -> all.merge(name.replaceAll("^part\\.|[-/].*", ""), name + "=" + text + "\n", String::concat));
		return all;
	}

	/**
	 * Stops the exchange at each step. The next start finishes, and in between every plug-in that is in place as a whole is an old or a new
	 * one. Then it stops the next start at each of its steps too.
	 */
	@Test
	public void theProgramIsStoppedAtEachStep() throws Exception {
		prepareAll();
		Path original = root.getRoot().toPath().resolve("5");
		Map<String, String> old = byPlugin(folder.files());
		Folder finished = new Folder(new File(root.getRoot(), "finished"));
		copyTo(original, finished);
		StoppingDisk counter = new StoppingDisk(0);
		finished.restart(counter);
		Map<String, String> now = byPlugin(finished.files());
		assertTrue("a move for each folder and note, and what is written for each group: " + counter.steps, counter.steps > 30);

		AtomicInteger nextStarts = new AtomicInteger();
		eachInParallel(Steps.of(counter.steps, counter.swap), step -> {
			Folder stopped = new Folder(new File(root.getRoot(), "stopped-" + step));
			copyTo(original, stopped);
			stop(stopped, new StoppingDisk(step));
			// the next start is stopped too, at a step that moves on with the first one, so that all are met
			Folder twice = new Folder(new File(root.getRoot(), "twice-" + step));
			copyTo(stopped.plugins.getParentFile().toPath(), twice);
			if (stop(twice, new StoppingDisk(1 + step % 7))) {
				nextStarts.incrementAndGet();
			}
			for (Folder each : new Folder[] { stopped, twice }) {
				String where = "stopped before step " + step;
				// a start that can only put the last one in order, because the new files are gone, shows what a user has then
				Folder onlyOrder = new Folder(new File(root.getRoot(), "order-" + each.plugins.getParentFile().getParentFile().getName()));
				copyTo(each.plugins.getParentFile().toPath(), onlyOrder);
				onlyOrder.restart(new QuickDisk() {
					@Override
					void move(Path from, Path to) throws IOException {
						if (from.toString().contains(PluginInstaller.READY) || to.toString().contains(PluginExchange.REPLACED)) {
							throw new FileSystemException(from.toString());
						}
						super.move(from, to);
					}
				});
				byPlugin(onlyOrder.files()).forEach((name, files) -> assertTrue(where + ": " + name + " is half of one:\n" + files,
						files.equals(old.get(name)) || files.equals(now.get(name))));
				assertTrue(where + ": base and user belong together", onlyOrder.installed().contains("base 1.0.0, ")
						&& onlyOrder.installed().contains("user 1.0.0") || onlyOrder.installed().contains("base 2.0.0, ")
						&& onlyOrder.installed().contains("user 2.0.0"));

				Result result = each.restart(new StoppingDisk(0)); // doesn't stop
				assertEquals(where, "", notDone(result));
				assertEquals(where, now, byPlugin(each.files()));
				assertEquals(where, AFTER, each.installed());
				assertEquals(where, "", Folder.names(each.waiting().getChanges()));
				assertFalse(where, new File(each.plugins, ".arriving/exchange.json").exists());
			}
		});
		assertTrue("the next start was stopped too", nextStarts.get() > Steps.of(counter.steps, counter.swap).length / 2);
	}

	/**
	 * The program is stopped before each step, and then somebody deletes the downloads. The new files have no folder to go back to, but the
	 * next start has to come to the old version all the same (review of #4468).
	 */
	@Test
	public void theDownloadsAreDeletedAfterAStop() throws Exception {
		prepareAll();
		Path original = root.getRoot().toPath().resolve("5");
		Map<String, String> old = byPlugin(folder.files());
		Folder finished = new Folder(new File(root.getRoot(), "finished"));
		copyTo(original, finished);
		StoppingDisk counter = new StoppingDisk(0);
		finished.restart(counter);
		Map<String, String> now = byPlugin(finished.files());
		AtomicInteger begun = new AtomicInteger();
		eachInParallel(Steps.of(counter.steps, counter.swap), step -> {
			String where = "stopped before step " + step;
			Folder one = new Folder(new File(root.getRoot(), "deleted-" + step));
			copyTo(original, one);
			stop(one, new StoppingDisk(step));
			if (new File(one.plugins, ".arriving/exchange.json").exists()) {
				begun.incrementAndGet();
			}
			PluginInstaller.deleteQuietly(one.plugins.toPath().resolve(PluginInstaller.ARRIVING).resolve(PluginInstaller.READY));
			if (step % 2 == 0) { // the next start is stopped too, at a step that moves on
				stop(one, new StoppingDisk(1 + step % 7));
			}

			one.restart(new QuickDisk());
			assertNull(where, PluginExchange.getTrouble(one.plugins));
			byPlugin(one.files()).forEach((name, files) -> assertTrue(where + ": " + name + " is half of one:\n" + files,
					files.equals(old.get(name)) || files.equals(now.get(name))));
			for (String name : new String[] { "alone", "base", "user" }) {
				assertTrue(where + ": " + name + " is gone from " + one.installed(), one.installed().contains(name + " "));
			}
			assertEquals(where + ": base and user belong together", one.installed().contains("base 1.0.0"), one.installed().contains("user 1.0.0"));
		});
		assertTrue("stopped in the middle " + begun + " times", begun.get() > (Steps.ALL ? 10 : 2));
	}

	private interface Case {
		void run(int number) throws Exception;
	}

	/** Runs cases that have folders of their own at the same time: most of their time is spent on the disk. */
	private static void eachInParallel(int[] numbers, Case each) {
		IntStream.of(numbers).parallel().forEach(number -> {
			try {
				each.run(number);
			} catch (Exception e) {
				throw new AssertionError("case " + number, e);
			}
		});
	}

	private static void copyTo(Path from, Folder to) throws IOException {
		Files.createDirectories(to.plugins.getParentFile().getParentFile().toPath());
		copy(from, to.plugins.getParentFile().toPath());
	}

	private static boolean stop(Folder folder, StoppingDisk disk) throws IOException {
		try {
			folder.restart(disk);
			return false;
		} catch (Stopped e) {
			return true;
		}
	}

	/** A plug-in that UnBBayes brings is still there when its update stops halfway, so it isn't named as missing (#4943). */
	@Test
	public void anUpdateOfOneThatUnBBayesBringsNamesNothingAsMissing() throws Exception {
		Folder.unzip(folder.program, "alone-1.0.0", Folder.manifest("alone", "1.0.0", "5.0.0"));
		folder.add(Folder.list("alone, 1.0.0", "alone, 2.0.0"), "alone 2.0.0");
		int told = 0;
		for (int step = 1; step < 100; step++) {
			Folder stopped = new Folder(new File(root.getRoot(), "halfway-" + step));
			copyTo(folder.plugins.getParentFile().toPath(), stopped);
			Folder.unzip(stopped.program, "alone-1.0.0", Folder.manifest("alone", "1.0.0", "5.0.0"));
			if (!stop(stopped, new StoppingDisk(step))) {
				break;
			}
			PluginExchange.Trouble trouble = PluginExchange.getTrouble(stopped.plugins);
			if (trouble != null) {
				told++;
				assertEquals("stopped before step " + step, Collections.emptyList(), trouble.getMissing());
			}
		}
		assertTrue("no stop left anything to tell", told > 0);
	}

	// ---- a file is in use

	/** Refuses to move what is in one folder, as Windows does while a file in it is open. */
	private static Disk inUse(String name) {
		return new QuickDisk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (from.toString().replace('\\', '/').endsWith(name)) {
					throw new FileSystemException(from.toString(), null, "used by another process");
				}
				super.move(from, to);
			}
		};
	}

	@Test
	public void aFileIsInUse() throws Exception {
		prepareAll();
		// base has gone already when its second folder can't go
		Result result = folder.restart(inUse("/plugins/part.base-1.0.0"));
		assertEquals("alone 1.0.0 -> 2.0.0, hand 1.0.0 -> removed", done(result));
		assertEquals("base 1.0.0 -> 2.0.0 IN_USE, new -> 1.0.0 NEEDS_ANOTHER, user 1.0.0 -> 2.0.0 IN_USE", notDone(result));
		assertEquals("alone 2.0.0, base 1.0.0, user 1.0.0", folder.installed());
		assertEquals("base 1.0.0", folder.files().get("base/code.txt"));
		assertEquals("it can be told later too", Failure.IN_USE, folder.waiting().get("base").getFailure());

		assertEquals("base 1.0.0 -> 2.0.0, new -> 1.0.0, user 1.0.0 -> 2.0.0", done(folder.restart()));
		assertEquals(AFTER, folder.installed());
	}

	/** Each move fails once. The others go on, and the next start does the rest. */
	@Test
	public void eachMoveFails() throws Exception {
		prepareAll();
		Path original = root.getRoot().toPath().resolve("5");
		Folder whole = new Folder(new File(root.getRoot(), "whole"));
		copyTo(original, whole);
		StoppingDisk counter = new StoppingDisk(0);
		whole.restart(counter);
		// one move more than there are: then nothing fails
		for (int i : Steps.of(counter.moves + 1, counter.swapMove)) {
			int bad = i;
			int[] count = { 0 };
			Folder one = new Folder(new File(root.getRoot(), "one-" + i));
			copyTo(original, one);
			Result result = one.restart(new QuickDisk() {
				@Override
				void move(Path from, Path to) throws IOException {
					if (++count[0] == bad) {
						throw new FileSystemException(from.toString());
					}
					super.move(from, to);
				}
			});
			boolean failed = count[0] >= bad;
			assertEquals("move " + i, 5, result.getDone().size() + result.getNotDone().size());
			assertEquals("move " + i, !failed, result.getNotDone().isEmpty());
			assertTrue("something else is done", result.getDone().size() > 0);
			one.restart();
			assertEquals("move " + i, AFTER, one.installed());
		}
	}

	/** Not even the way back works. The rest isn't tried, and the next start puts it in order. */
	@Test
	public void theWayBackFailsToo() throws Exception {
		prepareAll();
		int[] count = { 0 };
		Result result = folder.restart(new QuickDisk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (++count[0] > 1) {
					throw new FileSystemException(from.toString());
				}
				super.move(from, to);
			}
		});
		assertEquals("", done(result));
		assertEquals(5, result.getNotDone().size());
		assertTrue(new File(folder.plugins, ".arriving/exchange.json").exists());
		folder.waiting().save(); // the window saves in between, and must not delete what the order needs
		assertEquals("still in use", 5, folder.restart(new QuickDisk() {
			@Override
			void move(Path from, Path to) throws IOException {
				throw new FileSystemException(from.toString());
			}
		}).getNotDone().size());
		assertEquals(ALL, done(folder.restart()));
		assertEquals(AFTER, folder.installed());
	}

	/**
	 * All is taken back, but the journal can't be deleted. Then the user takes back an update. Its download has to stay until the journal is
	 * gone: without it, no later start could put things in order, and nothing could be changed ever again.
	 */
	@Test
	public void undoBeforeTheOrderIsRestored() throws Exception {
		folder.install(list(), "alone 1.0.0");
		folder.add(list(), "alone 2.0.0");
		Result result = folder.restart(new QuickDisk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (from.toString().contains("part.alone-2.0.0")) {
					throw new FileSystemException(from.toString());
				}
				super.move(from, to);
			}

			@Override
			void delete(Path file) throws IOException {
				throw new FileSystemException(file.toString());
			}
		});
		assertEquals("alone 1.0.0 -> 2.0.0 IN_USE", notDone(result));
		assertEquals("alone 1.0.0", folder.installed());
		WaitingChanges waiting = folder.waiting();
		waiting.takeBack("alone");
		waiting.save();
		result = folder.restart();
		assertEquals("", done(result) + notDone(result));
		assertFalse(new File(folder.plugins, ".arriving/exchange.json").exists());
		assertEquals("alone 1.0.0", folder.installed());
		assertEquals("alone 1.0.0", folder.files().get("alone/code.txt"));
	}

	/**
	 * A plug-in is missing after a failure in both directions, so the user downloads it again. That has to wait until the next start has put
	 * everything in order: it finds out what was moved by what is where.
	 */
	@Test
	public void aDownloadBeforeTheOrderIsRestored() throws Exception {
		prepareAll();
		Path original = root.getRoot().toPath().resolve("5");
		int journals = 0;
		for (int first : Steps.of(14)) {
			if (first < 2) {
				continue; // nothing was moved yet
			}
			Folder one = new Folder(new File(root.getRoot(), "from-" + first));
			copyTo(original, one);
			int from = first;
			int[] count = { 0 };
			one.restart(new QuickDisk() {
				@Override
				void move(Path source, Path to) throws IOException {
					if (++count[0] >= from) {
						throw new FileSystemException(source.toString());
					}
					super.move(source, to);
				}
			});
			if (new File(one.plugins, ".arriving/exchange.json").exists()) {
				journals++;
				Map<String, String> before = one.files();
				for (String each : new String[] { "base 2.0.0", "user 2.0.0" }) {
					try {
						one.prepare(Folder.release(list(), each));
						fail("downloaded, with moves failing from " + first);
					} catch (PluginInstallException e) {
						assertEquals(PluginInstallException.Kind.RESTART_FIRST, e.getKind());
					}
				}
				assertEquals("nothing was touched", before, one.files());
			}
			one.restart();
			assertEquals("moves failing from " + first, AFTER, one.installed());
			assertEquals("moves failing from " + first, 1, PluginCopy.readUserFolder(one.plugins).stream().filter(each -> each.getName().equals("base")).count());
		}
		assertTrue(journals + " times", journals > (Steps.ALL ? 5 : 1));
	}

	/**
	 * <i>top</i> 2 needs <i>lib</i> 2 and not <i>old</i> any more, and <i>old</i> stops, as the user knows. When a file of <i>top</i> is in
	 * use, <i>top</i> 1 stays, and that one needs <i>old</i>. So <i>lib</i> has to wait too.
	 */
	@Test
	public void theOldVersionNeedsOneThatStops() throws Exception {
		PluginList list = Folder.list("lib, 1.0.0", "lib, 2.0.0", "old, 1.0.0, lib 1.0.0", "top, 1.0.0, old 1.0.0", "top, 2.0.0, lib 2.0.0");
		folder.install(list, "top 1.0.0");
		folder.add(list, "top 2.0.0");
		Result result = folder.restart(inUse("/plugins/top"));
		assertEquals("", done(result));
		assertEquals("lib 1.0.0 -> 2.0.0 IN_USE, top 1.0.0 -> 2.0.0 IN_USE", notDone(result));
		assertEquals("lib 1.0.0, old 1.0.0, top 1.0.0", folder.installed());
		assertEquals("lib 1.0.0 -> 2.0.0, top 1.0.0 -> 2.0.0", done(folder.restart()));
	}

	/** The new version is in place, but that couldn't be written down. Then the user removes it: that is another change. */
	@Test
	public void removedBeforeItIsWrittenDown() throws Exception {
		folder.install(list(), "base 1.0.0");
		folder.add(list(), "base 2.0.0");
		Result result = folder.restart(new QuickDisk() {
			@Override
			void delete(Path file) throws IOException { // the list of what waits is empty now, so it would be deleted
				throw new FileSystemException(file.toString());
			}
		});
		assertEquals("base 1.0.0 -> 2.0.0", done(result));
		WaitingChanges waiting = folder.waiting();
		waiting.takeBack("base");
		waiting.remove(waiting.getSet().getCopy("base"));
		waiting.save();
		result = folder.restart();
		assertEquals("base 2.0.0 -> removed", done(result));
		assertEquals("", folder.installed());
	}

	/** @return the plug-ins that UnBBayes would load, by its rule: the newest copy of each, if it has what it needs */
	private static Map<String, String> working(Folder folder) throws IOException {
		Map<String, PluginCopy> all = new TreeMap<String, PluginCopy>();
		for (PluginCopy copy : PluginCopy.readUserFolder(folder.plugins)) {
			copy.getContains().forEach((id, version) -> all.merge(id, copy,
					(one, other) -> one.getContains().get(id).compareTo(other.getContains().get(id)) >= 0 ? one : other));
		}
		while (all.values().removeIf(copy -> !copy.getNeeds().entrySet().stream()
				.allMatch(need -> need.getValue().allows(all.containsKey(need.getKey()) ? all.get(need.getKey()).getContains().get(need.getKey()) : null)))) {
			// one that isn't loaded can stop others
		}
		Map<String, String> versions = new TreeMap<String, String>();
		all.forEach((id, copy) -> versions.put(id, copy.getContains().get(id).toString()));
		return versions;
	}

	/** Made-up sets, always the same ones. While each folder in turn is in use, nothing stops that the user doesn't know about. */
	@Test
	public void nothingStopsWithoutAWord() throws Exception {
		Random random = new Random(Integer.getInteger("exchange.seed", 4067));
		String[] names = { "aa", "bb", "cc", "dd", "ee" };
		AtomicInteger starts = new AtomicInteger();
		AtomicInteger stopping = new AtomicInteger();
		int rounds = Integer.getInteger("exchange.rounds", Steps.ALL ? 12 : 3);
		for (int round = 0; round < rounds; round++) {
			List<String> releases = new ArrayList<String>();
			for (int i = 0; i < names.length; i++) {
				for (int major = 1; major <= 2; major++) {
					StringBuilder release = new StringBuilder(names[i] + ", " + major + ".0.0");
					for (int j = 0; j < i; j++) {
						if (random.nextInt(100) < 40) {
							release.append(", " + names[j] + " " + (major == 2 && random.nextInt(100) < 70 ? 2 : 1) + ".0.0");
						}
					}
					releases.add(release.toString());
				}
			}
			PluginList list = Folder.list(releases.toArray(new String[0]));
			Folder first = new Folder(new File(root.getRoot(), "set-" + round));
			first.install(list, names[random.nextInt(5)] + " 1.0.0");
			first.install(list, "ee 1.0.0");
			try {
				first.add(list, names[random.nextInt(5)] + " 2.0.0");
			} catch (IllegalArgumentException e) {
				continue; // not possible
			}
			Map<String, String> before = working(first);
			List<String> folders = new ArrayList<String>();
			for (String each : first.plugins.list()) {
				if (!each.startsWith(".")) {
					folders.add(each);
				}
			}
			Path original = first.plugins.getParentFile().toPath();
			Folder finished = new Folder(new File(root.getRoot(), "finished-" + round));
			copyTo(original, finished);
			finished.restart(new StoppingDisk(0));
			int number = round;
			eachInParallel(IntStream.range(0, folders.size()).toArray(), index -> {
				String busy = folders.get(index);
				Folder one = new Folder(new File(root.getRoot(), "busy-" + number + "-" + busy));
				copyTo(original, one);
				Result result = one.restart(inUse("/plugins/" + busy));
				Map<String, String> now = working(one);
				Set<String> known = result.getDone().stream().flatMap(each -> each.getStops().stream()).collect(Collectors.toSet());
				for (String id : before.keySet()) {
					assertTrue("round " + number + ", " + busy + " is in use: " + id + " stopped. " + releases + "; before " + before + "; now " + now
							+ "; done " + result.getDone() + "; not done " + result.getNotDone(), now.containsKey(id) || known.contains(id));
				}
				one.restart(new StoppingDisk(0));
				assertEquals("round " + number + ", " + busy, working(finished), working(one));
				starts.incrementAndGet();
				stopping.addAndGet(known.isEmpty() ? 0 : 1);
			});
		}
		assertTrue(starts + " starts, " + stopping + " with one that stops", starts.get() > rounds && stopping.get() > rounds / 10);
	}

	/** Windows itself refuses to move a folder with an open file. */
	@Test
	public void anOpenFileOnWindows() throws Exception {
		Assume.assumeTrue("only Windows refuses it", System.getProperty("os.name").startsWith("Windows"));
		prepareAll();
		try (InputStream open = new FileInputStream(new File(folder.plugins, "part.base-1.0.0/lib/code.txt"))) {
			Result result = folder.restart();
			assertNotNull(open);
			assertEquals("base 1.0.0 -> 2.0.0 IN_USE, new -> 1.0.0 NEEDS_ANOTHER, user 1.0.0 -> 2.0.0 IN_USE", notDone(result));
			assertEquals("alone 2.0.0, base 1.0.0, user 1.0.0", folder.installed());
			assertEquals("base 1.0.0", folder.files().get("base/code.txt"));
		}
		assertEquals("base 1.0.0 -> 2.0.0, new -> 1.0.0, user 1.0.0 -> 2.0.0", done(folder.restart()));
		assertEquals(AFTER, folder.installed());
	}

	// ---- something isn't as it was

	@Test
	public void whatWasDownloadedWasChanged() throws Exception {
		prepareAll();
		Files.write(folder.plugins.toPath().resolve(".arriving/ready/base-2.0.0/files/base/code.txt"), "something else".getBytes());
		Files.write(folder.plugins.toPath().resolve(".arriving/ready/alone-2.0.0/files/alone/more.txt"), "added".getBytes());
		Result result = folder.restart();
		assertEquals("hand 1.0.0 -> removed", done(result));
		assertEquals("alone 1.0.0 -> 2.0.0 NOT_READY, base 1.0.0 -> 2.0.0 NOT_READY, new -> 1.0.0 NEEDS_ANOTHER, user 1.0.0 -> 2.0.0 NEEDS_ANOTHER",
				notDone(result));
		assertEquals("alone 1.0.0, base 1.0.0, user 1.0.0", folder.installed());
	}

	/**
	 * <i>alone</i> 2.0.0 was ready, and was downloaded again. The program stopped after it had moved the old one away, and before the new one
	 * was in its place. That was long ago, and the clean-up doesn't take it for a leftover.
	 */
	@Test
	public void whatWasReadyIsPutBack() throws Exception {
		prepareAll();
		Path arriving = folder.plugins.toPath().resolve(".arriving");
		Path ready = arriving.resolve("ready/alone-2.0.0");
		Path old = arriving.resolve("1-2.part.old.part");
		Files.move(ready, old);
		assertTrue(old.toFile().setLastModified(1000000000000L));

		Result result = folder.restart(new QuickDisk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (from.equals(old)) {
					throw new FileSystemException(from.toString(), null, "used by another process");
				}
				super.move(from, to);
			}
		});
		assertEquals("alone 1.0.0 -> 2.0.0 NOT_READY", notDone(result));
		assertTrue("its loss was said, and it is still there", Files.exists(old));
		assertEquals("alone 1.0.0 -> 2.0.0", done(folder.restart()));
		assertFalse(Files.exists(old));
		assertEquals(AFTER, folder.installed());
	}

	/** The user started an older UnBBayes, which can't use what a newer one got ready. */
	@Test
	public void anotherUnBBayes() throws Exception {
		prepareAll();
		Result result = PluginExchange.run(folder.plugins, folder.others(), Version.parse("4.60.0"), true, new Disk());
		assertEquals("hand 1.0.0 -> removed", done(result));
		assertTrue(notDone(result), notDone(result).startsWith("alone 1.0.0 -> 2.0.0 OTHER_UNBBAYES, base 1.0.0 -> 2.0.0 OTHER_UNBBAYES"));
	}

	/** Somebody deleted base in the meantime. What needs it isn't installed, and the rest is. */
	@Test
	public void whatItNeedsIsGone() throws Exception {
		folder.install(list(), "base 1.0.0");
		folder.add(list(), "user 1.0.0", "alone 1.0.0");
		Files.move(folder.plugins.toPath().resolve("base"), root.getRoot().toPath().resolve("elsewhere"));
		Result result = folder.restart();
		assertEquals("alone -> 1.0.0", done(result));
		assertEquals("user -> 1.0.0 NEEDS_ANOTHER", notDone(result));
	}

	/** The new ZIP of <i>base</i> holds one plug-in less, which has a ZIP of its own now. They change together, or not at all. */
	@Test
	public void aPluginGetsAZipOfItsOwn() throws Exception {
		PluginList list = Folder.list("base, 1.0.0", "base!, 1.1.0", "part.base!, 1.1.0, base 1.0.0", "user, 1.0.0, part.base 1.0.0");
		folder.install(list, "user 1.0.0", "base 1.0.0");
		assertEquals("base 1.0.0, user 1.0.0", folder.installed());
		WaitingChanges waiting = folder.add(list, "base 1.1.0");
		assertEquals("base 1.0.0 -> 1.1.0, part.base -> 1.1.0", Folder.names(waiting.getChanges()));
		assertEquals("base 1.0.0 -> 1.1.0, part.base -> 1.1.0", Folder.names(waiting.getTakenBackWith("part.base")));

		Result result = folder.restart(inUse("/ready/part.base-1.1.0/files/part.base"));
		assertEquals("", done(result));
		assertEquals("base 1.0.0, user 1.0.0", folder.installed());
		assertEquals("base 1.0.0 -> 1.1.0, part.base -> 1.1.0", done(folder.restart()));
		assertEquals("base 1.1.0, part.base 1.1.0, user 1.0.0", folder.installed());
		assertEquals("part.base 1.1.0", folder.files().get("part.base/code.txt"));
	}

	/** Another plug-in has a folder with the same name. It isn't touched. */
	@Test
	public void theNameOfTheFolderIsTaken() throws Exception {
		Folder.unzip(folder.plugins, "alone", Folder.manifest("something", "1.0.0", "5.0.0"));
		folder.install(list(), "alone 1.0.0");
		assertEquals("alone 1.0.0, something 1.0.0", folder.installed());
		assertEquals("alone 1.0.0", folder.files().get("alone-2/code.txt"));
		folder.install(list(), "alone 2.0.0");
		assertEquals("alone 2.0.0, something 1.0.0", folder.installed());
		assertEquals("alone 2.0.0", folder.files().get("alone-2/code.txt"));
	}

	/** Somebody unzipped another version over an installed one. It counts as added by hand, and isn't replaced. */
	@Test
	public void anotherVersionWasUnzippedOverIt() throws Exception {
		folder.install(list(), "alone 1.0.0");
		Folder.unzip(folder.plugins, "alone", Folder.manifest("alone", "1.5.0", "5.0.0"));
		Folder.unzip(folder.plugins, "part.alone-1.0.0", Folder.manifest("part.alone", "1.5.0", "5.0.0"));
		folder.install(list(), "alone 2.0.0");
		assertEquals("alone 1.5.0, alone 2.0.0, part.alone 1.5.0", folder.installed());
	}

	@Test
	public void aZipThatWasAddedByHand() throws Exception {
		Files.createDirectories(folder.plugins.toPath());
		Files.write(folder.plugins.toPath().resolve("hand.zip"), Zips.zip("plugin.xml", Folder.manifest("hand", "1.0.0", "5.0.0")));
		Files.write(folder.plugins.toPath().resolve("notes.txt"), "mine".getBytes());
		WaitingChanges waiting = folder.waiting();
		assertEquals("hand 1.0.0", folder.installed());
		waiting.remove(waiting.getSet().getCopy("hand.zip/"));
		waiting.save();
		assertEquals("hand 1.0.0 -> removed", done(folder.restart()));
		assertEquals("[notes.txt]", folder.files().keySet().toString());
	}

	@Test
	public void theJournalPointsOutside() throws Exception {
		prepareAll();
		Path file = folder.plugins.toPath().resolve(".arriving/exchange.json");
		Path outside = Files.write(root.getRoot().toPath().resolve("outside.txt"), new byte[1]);
		Files.write(file, "{\"format\": 1, \"done\": false, \"changes\": [], \"moves\": [[\"moved.txt\", \"../../outside.txt\"]]}".getBytes());
		assertEquals(5, folder.restart().getNotDone().size());
		assertTrue(Files.exists(outside));
		assertEquals(BEFORE, folder.installed());
	}

	@Test
	public void nothingWaits() throws Exception {
		assertEquals("", done(folder.restart()));
		assertFalse("no folder is made", folder.plugins.exists());
	}

	/** What is there is written down as the user sees it after the restart. */
	@Test
	public void fromAndTo() throws Exception {
		prepareAll();
		for (WaitingChange each : folder.restart().getDone()) {
			if (each.getName().equals("base")) {
				assertEquals("1.0.0", each.getFrom());
				assertEquals("2.0.0", each.getTo());
			} else if (each.getName().equals("new")) {
				assertNull(each.getFrom());
			} else if (each.getName().equals("hand")) {
				assertNull(each.getTo());
			}
		}
	}

	@Test
	public void aNewerFormatOfWhatWaits() throws Exception {
		prepareAll();
		Path file = folder.plugins.toPath().resolve(".arriving/changes.json");
		Files.write(file, "{\"format\": 2}".getBytes());
		assertFalse(folder.restart().getTrouble().isReadable());
		assertEquals(BEFORE, folder.installed());
		assertTrue("it is left for the UnBBayes that wrote it", Files.exists(file));
	}
}
