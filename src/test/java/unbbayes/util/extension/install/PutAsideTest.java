package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.PluginExchange.Result;
import unbbayes.util.extension.install.PluginExchange.Trouble;
import unbbayes.util.extension.install.WaitingChange.Failure;

/** When nothing can be changed: what the start tells, and <i>Put them aside and restart</i> (#4070). */
public class PutAsideTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;

	@Before
	public void setUp() {
		folder = new Folder(root.getRoot());
	}

	/** Not an exception that anything catches: the program is gone. */
	private static final class Stopped extends Error {

		private static final long serialVersionUID = 1L;
	}

	/** Stops the program before a step, and can have <code>kept</code> on another disk. */
	private static class BadDisk extends Disk {

		private final int last;
		private final String otherDisk;
		private int steps;

		/** @param last the first step that isn't done; 0 to do all of them */
		BadDisk(int last, String otherDisk) {
			this.last = last;
			this.otherDisk = otherDisk;
		}

		private void step() {
			if (++steps == last) {
				throw new Stopped();
			}
		}

		@Override
		void move(Path from, Path to) throws IOException {
			step();
			if (otherDisk != null && from.toString().contains(otherDisk) != to.toString().contains(otherDisk)) {
				throw new AtomicMoveNotSupportedException(from.toString(), to.toString(), "another disk");
			}
			super.move(from, to);
		}

		@Override
		void write(Path file, String text) throws IOException {
			step();
			super.write(file, text);
		}

		@Override
		void copy(Path from, Path to) throws IOException {
			step();
			super.copy(from, to);
		}

		@Override
		void delete(Path file) throws IOException {
			step();
			super.delete(file);
		}

		@Override
		void flush(FileChannel file) {
			// the power doesn't fail here
		}
	}

	/** Refuses to move one folder in either direction, as Windows does while a file in it is open. */
	private static Disk inUse(int from) {
		int[] count = { 0 };
		return new BadDisk(0, null) {
			@Override
			void move(Path source, Path to) throws IOException {
				if (++count[0] >= from) {
					throw new FileSystemException(source.toString());
				}
				super.move(source, to);
			}
		};
	}

	private static PluginList list() throws IOException {
		return Folder.list("base, 1.0.0", "base, 2.0.0", "gone, 1.0.0", "new, 1.0.0");
	}

	/** One that changes, one that is installed and one that is removed. */
	private void prepare() throws IOException {
		folder.install(list(), "base 1.0.0", "gone 1.0.0");
		Files.write(folder.plugins.toPath().resolve("base/mine.net"), "my model".getBytes(StandardCharsets.UTF_8));
		WaitingChanges waiting = folder.add(list(), "base 2.0.0", "new 1.0.0");
		waiting.remove(waiting.getSet().getCopy("gone"));
		waiting.save();
	}

	private Path arriving(Folder one, String name) {
		return one.plugins.toPath().resolve(".arriving").resolve(name);
	}

	private static void copy(Path from, Path to) throws IOException {
		Files.createDirectories(to.getParent());
		try (Stream<Path> all = Files.walk(from)) {
			for (Path each : all.collect(Collectors.toList())) {
				Files.copy(each, to.resolve(from.relativize(each).toString()), LinkOption.NOFOLLOW_LINKS);
			}
		}
	}

	/** @return how often each text is in a file below the folder */
	private static Map<String, Integer> texts(File below) throws IOException {
		Map<String, Integer> texts = new TreeMap<String, Integer>();
		try (Stream<Path> all = Files.walk(below.toPath())) {
			for (Path each : all.filter(one -> one.getFileName().toString().matches("code.txt|mine.net")).collect(Collectors.toList())) {
				texts.merge(new String(Files.readAllBytes(each), StandardCharsets.UTF_8), 1, Integer::sum);
			}
		}
		return texts;
	}

	private static String ids(Folder one) throws IOException {
		return PluginCopy.readUserFolder(one.plugins).stream().flatMap(each -> each.getContains().keySet().stream()).distinct().sorted()
				.collect(Collectors.joining(" "));
	}

	private static boolean stop(int step, Folder one, File kept, String otherDisk) throws IOException {
		try {
			PutAside.run(one.plugins, one.others(), kept, new BadDisk(step, otherDisk));
			return false;
		} catch (Stopped e) {
			return true;
		}
	}

	/**
	 * The start is stopped before each step, and its journal is damaged then. Every plug-in has a copy afterwards, no file is lost, and nothing
	 * is wrong any more. Putting them aside is stopped too, at a step that moves on with the first one, so that all are met.
	 */
	@Test
	public void stoppedBeforeEachStep() throws Exception {
		prepare();
		Path original = root.getRoot().toPath().resolve("5");
		Map<String, Integer> all = texts(original.toFile());
		int damaged = 0;
		int stopped = 0;
		boolean more = true;
		for (int step = 1; more; step++) {
			Folder one = new Folder(new File(root.getRoot(), "case-" + step));
			File kept = new File(one.plugins.getParentFile().getParentFile(), "kept");
			copy(original, one.plugins.getParentFile().toPath());
			try {
				one.restart(new BadDisk(step, null));
				more = false;
			} catch (Stopped e) {
				if (!Files.exists(arriving(one, "exchange.json"))) {
					continue;
				}
			}
			if (!more) {
				break;
			}
			String where = "stopped before step " + step;
			Files.write(arriving(one, "exchange.json"), "{".getBytes(StandardCharsets.UTF_8));
			Map<String, String> before = one.files();
			Result result = one.restart();
			assertFalse(where, result.getTrouble().isReadable());
			assertTrue(where, result.getNotDone().stream().allMatch(each -> each.getFailure() == Failure.BLOCKED));
			assertEquals(where + ": a start changes nothing then", before, one.files());

			String otherDisk = step % 2 == 0 ? File.separator + "kept" + File.separator : null;
			if (stop(1 + step % 11, one, kept, otherDisk)) {
				stopped++;
				assertNotNull(where + ": it can be done again", PluginExchange.getTrouble(one.plugins));
			}
			assertFalse(where, stop(0, one, kept, otherDisk));
			assertNull(where, PluginExchange.getTrouble(one.plugins));
			assertTrue(where + ": " + ids(one), ids(one).startsWith("base gone") && ids(one).contains("part.base part.gone"));
			for (Map.Entry<String, Integer> each : all.entrySet()) {
				assertTrue(where + ": lost " + each.getKey(), texts(one.plugins.getParentFile().getParentFile()).getOrDefault(each.getKey(), 0) >= each.getValue());
			}
			result = one.restart();
			assertNull(where, result.getTrouble());
			assertEquals(where + ": nothing waits any more", 0, result.getDone().size() + result.getNotDone().size());
			one.install(list(), "new 1.0.0", "base 2.0.0"); // and it goes on as always
			assertTrue(where + ": " + one.installed(), one.installed().contains("new 1.0.0"));
			damaged++;
		}
		assertTrue(damaged + " and " + stopped, damaged > 10 && stopped > damaged / 2);
	}

	/**
	 * Only the list of what waits is damaged, and an update got stuck at each of its moves. Putting it aside is stopped before each step, and
	 * done again: the journal was used at the first try, so it must not be used once more (review of #4452).
	 */
	@Test
	public void itCanBeDoneAgainIfTheJournalCouldBeRead() throws Exception {
		int cases = 0;
		for (int stuck = 2; stuck <= 6; stuck++) {
			boolean more = true;
			for (int step = 1; more; step++) {
				String where = "stuck at move " + stuck + ", stopped before step " + step;
				Folder one = new Folder(new File(root.getRoot(), stuck + "-" + step));
				File kept = new File(root.getRoot(), "kept-" + stuck + "-" + step);
				one.install(list(), "base 1.0.0");
				Map<String, String> before = one.files();
				one.add(list(), "base 2.0.0");
				one.restart(inUse(stuck));
				assertTrue(where, Files.exists(arriving(one, "exchange.json")));
				Files.write(arriving(one, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
				more = stop(step, one, kept, null);
				if (more && PluginExchange.getTrouble(one.plugins) != null) {
					assertFalse(where + ": it can be done again", PluginExchange.getTrouble(one.plugins).isReadable());
					assertFalse(where, stop(0, one, kept, null));
				}
				assertNull(where, PluginExchange.getTrouble(one.plugins));
				assertNull(where, one.restart().getTrouble());
				assertNull(where, one.restart().getTrouble());
				assertEquals(where, before, one.files());
				assertEquals(where, "base 1.0.0", one.installed());
				cases++;
			}
		}
		assertTrue(String.valueOf(cases), cases > 40);
	}

	/** The same without a crash: <code>kept</code> can't be made at the first try. */
	@Test
	public void itCanBeDoneAgainAfterAnError() throws Exception {
		folder.install(list(), "base 1.0.0");
		Map<String, String> before = folder.files();
		folder.add(list(), "base 2.0.0");
		folder.restart(inUse(4));
		Files.write(arriving(folder, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
		Path kept = root.getRoot().toPath().resolve("kept");
		Files.write(kept, new byte[0]); // a file where a folder should be
		try {
			PutAside.run(folder.plugins, folder.others(), kept.toFile());
			org.junit.Assert.fail("it can't be kept");
		} catch (IOException expected) {
			Files.delete(kept);
		}
		File to = PutAside.run(folder.plugins, folder.others(), kept.toFile());
		assertTrue("the journal is kept too", new File(to, "exchange.json").exists());
		assertNull(PluginExchange.getTrouble(folder.plugins));
		assertEquals(before, folder.files());
	}

	/** The downloads were deleted too, so what had begun has no folder to go back to (review of #4468). */
	@Test
	public void theDownloadsAreGoneToo() throws Exception {
		for (int stuck = 2; stuck <= 6; stuck++) {
			String where = "stuck at move " + stuck;
			Folder one = new Folder(new File(root.getRoot(), "stuck-" + stuck));
			one.install(list(), "base 1.0.0");
			Map<String, String> before = one.files();
			one.add(list(), "base 2.0.0");
			one.restart(inUse(stuck));
			PluginInstaller.deleteQuietly(arriving(one, "ready"));
			Files.write(arriving(one, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
			PutAside.run(one.plugins, one.others(), new File(root.getRoot(), "kept-" + stuck));
			assertNull(where, PluginExchange.getTrouble(one.plugins));
			assertEquals(where, before, one.files());
		}
	}

	/** An old copy of one that was removed long ago is still in <code>.replaced</code>. It only comes back if nobody can tell what had begun. */
	@Test
	public void aRemovedOneStaysAwayIfTheJournalTellsEnough() throws Exception {
		for (boolean hasBegun : new boolean[] { false, true }) {
			Folder one = new Folder(new File(root.getRoot(), "begun-" + hasBegun));
			one.install(list(), "base 1.0.0");
			Folder.unzip(new File(one.plugins, ".replaced/gone-1.0.0/files"), "gone", Folder.manifest("gone", "1.0.0", "5.0.0"));
			one.add(list(), "base 2.0.0");
			if (hasBegun) {
				one.restart(inUse(4));
			}
			assertEquals(hasBegun, Files.exists(arriving(one, "exchange.json")));
			Files.write(arriving(one, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
			PutAside.run(one.plugins, one.others(), new File(root.getRoot(), "kept"));
			assertEquals("base 1.0.0", one.installed());
		}
	}

	/** Only the list of what waits is damaged. Nothing had begun, so nothing comes back. */
	@Test
	public void onlyWhatWaitsCannotBeRead() throws Exception {
		prepare();
		Map<String, String> before = folder.files();
		Files.write(arriving(folder, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
		assertFalse(PluginExchange.getTrouble(folder.plugins).isReadable());
		File kept = new File(root.getRoot(), "kept");
		Files.createDirectories(kept.toPath().resolve("not-changed"));
		File to = PutAside.run(folder.plugins, folder.others(), kept);
		assertEquals("nothing in kept is written over", new File(kept, "not-changed-2"), to);
		assertTrue(new File(to, "ready/base-2.0.0/files/base/code.txt").exists());
		assertEquals("{", new String(Files.readAllBytes(to.toPath().resolve("changes.json")), StandardCharsets.UTF_8));
		assertEquals(before, folder.files());
		assertNull(PluginExchange.getTrouble(folder.plugins));
		assertNull("nothing to do", PutAside.run(folder.plugins, folder.others(), kept));
	}

	/** The journal can be read, so what had begun is taken back as at any start, also a new version of which only one folder is there. */
	@Test
	public void theJournalCanBeRead() throws Exception {
		folder.install(list(), "base 1.0.0");
		folder.add(list(), "base 2.0.0");
		Map<String, String> before = folder.files();
		folder.restart(inUse(5)); // both old folders and their note went, one new folder came, and none of them can be taken back
		assertEquals("base 2.0.0", folder.files().get("base/code.txt"));
		assertTrue(PluginExchange.getTrouble(folder.plugins).isReadable());
		Files.write(arriving(folder, "changes.json"), "{".getBytes(StandardCharsets.UTF_8));
		PutAside.run(folder.plugins, folder.others(), new File(root.getRoot(), "kept"));
		assertEquals(before, folder.files());
		assertEquals("base 1.0.0", folder.installed());
	}

	/** What comes back is the newest one, and it isn't taken for one that was added by hand. */
	@Test
	public void theNewestComesBackWithItsNote() throws Exception {
		folder.install(list(), "base 1.0.0");
		Folder.unzip(new File(folder.plugins, ".replaced/base-0.9.0-older/files"), "base", Folder.manifest("base", "0.9.0", "5.0.0"));
		folder.add(list(), "base 2.0.0");
		folder.restart(inUse(4)); // both old folders and their note went, and nothing came
		assertEquals("", folder.installed());
		Files.write(arriving(folder, "exchange.json"), "{".getBytes(StandardCharsets.UTF_8));
		PutAside.run(folder.plugins, folder.others(), new File(root.getRoot(), "kept"));
		List<PluginCopy> copies = PluginCopy.readUserFolder(folder.plugins);
		assertEquals("[base 1.0.0]", copies.toString());
		assertTrue("with its note", copies.get(0).isInstalled());
	}

	@Test
	public void aNewOneCannotBeMissing() throws Exception {
		folder.add(list(), "gone 1.0.0");
		Trouble trouble = folder.restart(inUse(2)).getTrouble();
		assertTrue(trouble.isReadable());
		assertEquals("[]", trouble.getMissing().toString());
	}

	/** A file stays in use: the first start says something else than the later ones, and names what may be missing. */
	@Test
	public void theStartCannotFinish() throws Exception {
		folder.install(list(), "base 1.0.0");
		folder.add(list(), "base 2.0.0", "new 1.0.0");
		assertNull(PluginExchange.getTrouble(folder.plugins));
		Trouble first = folder.restart(inUse(2)).getTrouble();
		assertTrue(first.isReadable());
		assertFalse(first.isAgain());
		assertEquals("[base]", first.getMissing().toString());
		Result second = folder.restart(inUse(1));
		assertTrue(second.getTrouble().isAgain());
		assertTrue(second.getNotDone().stream().allMatch(each -> each.getFailure() == Failure.BLOCKED));
		assertNull("it isn't for this one", PutAside.run(folder.plugins, folder.others(), new File(root.getRoot(), "kept")));
		assertNull(folder.restart().getTrouble());
		assertEquals("base 2.0.0, new 1.0.0", folder.installed());
		assertFalse(Files.exists(arriving(folder, "unfinished")));
	}

	/** The program was stopped in the middle, so the next start is the first one that couldn't finish. */
	@Test
	public void whatMayBeMissing() throws Exception {
		folder.install(list(), "base 1.0.0");
		folder.add(list(), "base 2.0.0");
		for (int step = 1; !Files.exists(arriving(folder, "exchange.json")); step++) {
			try {
				folder.restart(new BadDisk(step, null));
			} catch (Stopped e) {
				// the program is gone
			}
		}
		Trouble trouble = PluginExchange.getTrouble(folder.plugins);
		assertEquals("[base]", trouble.getMissing().toString());
		assertFalse(trouble.isAgain());
	}

	@Test
	public void theFolderCannotBeWritten() throws Exception {
		prepare();
		Assume.assumeTrue("only where the owner's rights can be taken away", folder.plugins.setWritable(false));
		try {
			Assume.assumeFalse("the administrator may write anywhere", new File(folder.plugins, "try").mkdir());
			List<WaitingChange> notDone = folder.restart(new BadDisk(0, null)).getNotDone();
			assertTrue(notDone.toString(), notDone.stream().anyMatch(each -> each.getFailure() == Failure.NOT_WRITABLE));
			assertTrue(notDone.stream().noneMatch(each -> each.getFailure() == Failure.IN_USE));
		} finally {
			assertTrue(folder.plugins.setWritable(true));
		}
	}
}
