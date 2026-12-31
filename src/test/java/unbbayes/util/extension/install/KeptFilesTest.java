package unbbayes.util.extension.install;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeNoException;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.extension.install.KeptFiles.Kept;

/** The user's own files in a plug-in's folder (#4068). A mistake here could lose somebody's model. */
public class KeptFilesTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;
	private File kept;

	@Before
	public void setUp() {
		folder = new Folder(root.getRoot());
		kept = new File(root.getRoot(), "kept");
	}

	private static PluginList list() throws IOException {
		return Folder.list("models, 1.0.0", "models, 2.0.0", "base, 1.0.0", "base, 2.0.0");
	}

	private static void write(File plugins, String file, String text) throws IOException {
		Path path = plugins.toPath().resolve(file);
		Files.createDirectories(path.getParent());
		Files.write(path, text.getBytes(StandardCharsets.UTF_8));
	}

	/** @return every file below a folder, with what is in it */
	private static Map<String, String> files(File folder) throws IOException {
		Map<String, String> files = new TreeMap<String, String>();
		if (folder.isDirectory()) {
			try (Stream<Path> all = Files.walk(folder.toPath())) {
				for (Path each : all.filter(Files::isRegularFile).collect(Collectors.toList())) {
					files.put(folder.toPath().relativize(each).toString().replace('\\', '/'), new String(Files.readAllBytes(each), StandardCharsets.UTF_8));
				}
			}
		}
		return files;
	}

	private void remove(String key) throws IOException {
		WaitingChanges waiting = folder.waiting();
		waiting.remove(waiting.getSet().getCopy(key));
		waiting.save();
	}

	private List<Kept> keep() {
		return KeptFiles.keep(folder.plugins, kept, true, new Disk());
	}

	private void assertNothingIsLeft() {
		assertEquals("nothing of the old folders is left", 0, new File(folder.plugins, ".replaced").list().length);
	}

	/** One model that is new, one that is changed in an example of many files, and what the system wrote. */
	private void work() throws IOException {
		write(folder.plugins, "models/mine.net", "mine");
		write(folder.plugins, "models/examples/many/parts/Part.oobn", "part, changed");
		write(folder.plugins, "models/examples/.DS_Store", "the system's");
		write(folder.plugins, "models/examples/other/.DS_Store", "the system's");
	}

	private static final String WORK = "{models/examples/many/Main.oobn=main 1.0.0, models/examples/many/parts/Part.oobn=part, changed, models/mine.net=mine}";

	private void assertWorkIsKept(List<Kept> result) throws IOException {
		assertEquals("[models-1.0.0 [models/examples/many/parts/Part.oobn, models/mine.net] in models-1.0.0]", result.toString());
		assertFalse(result.get(0).isWhole());
		assertEquals(new File(kept, "models-1.0.0"), result.get(0).getFolder());
		assertEquals(WORK, files(result.get(0).getFolder()).toString());
		assertNothingIsLeft();
		assertEquals("only once", "[]", keep().toString());
	}

	@Test
	public void remove() throws Exception {
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		assertWorkIsKept(keep());
		assertEquals("{}", folder.files().toString());
	}

	@Test
	public void update() throws Exception {
		folder.install(list(), "models 1.0.0");
		work();
		folder.add(list(), "models 2.0.0");
		folder.restart();
		assertWorkIsKept(keep());
		assertEquals("part 2.0.0", folder.files().get("models/examples/many/parts/Part.oobn"));
		assertFalse(folder.files().containsKey("models/mine.net"));
	}

	/** The one that came with UnBBayes is used again, and the newer copy goes. */
	@Test
	public void goBack() throws Exception {
		Folder.unzip(folder.program, "models", Folder.manifest("models", "0.9.0", "5.0.0"));
		Map<String, String> program = files(folder.program);
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		assertWorkIsKept(keep());
		assertEquals("models 0.9.0", Folder.names(folder.others()));
		assertEquals("the program's folder isn't touched", program, files(folder.program));
	}

	/** An older copy that was added by hand: nobody can tell which files are the user's. */
	@Test
	public void theCleanUpOfAnOlderCopy() throws Exception {
		folder.install(list(), "base 2.0.0");
		Folder.unzip(folder.plugins, "base-old", Folder.manifest("base", "1.0.0", "5.0.0"));
		write(folder.plugins, "base-old/examples/mine.net", "mine");
		Map<String, String> before = files(new File(folder.plugins, "base-old"));
		remove("base-old/");
		folder.restart();
		List<Kept> result = keep();
		assertEquals("[base-1.0.0 all in base-1.0.0]", result.toString());
		assertTrue(result.get(0).isWhole());
		assertEquals(before, files(result.get(0).getFolder()));
		assertNothingIsLeft();
		assertEquals("base 2.0.0", folder.installed());
	}

	/** The same for one that is a ZIP in the folder for plug-ins. */
	@Test
	public void aZipThatWasAddedByHand() throws Exception {
		Files.createDirectories(folder.plugins.toPath());
		byte[] zip = Zips.zip("plugin.xml", Folder.manifest("zipped", "1.0.0", "5.0.0"));
		Files.write(folder.plugins.toPath().resolve("zipped.zip"), zip);
		remove("zipped.zip/");
		folder.restart();
		assertEquals("[zipped-1.0.0 all in zipped-1.0.0]", keep().toString());
		assertArrayEquals(zip, Files.readAllBytes(kept.toPath().resolve("zipped-1.0.0/zipped.zip")));
		assertNothingIsLeft();
	}

	@Test
	public void nothingOfTheUsers() throws Exception {
		folder.install(list(), "models 1.0.0", "base 1.0.0");
		write(folder.plugins, "models/examples/many/Thumbs.db", "the system's");
		Files.delete(folder.plugins.toPath().resolve("models/examples/single.net"));
		folder.add(list(), "models 2.0.0", "base 2.0.0");
		folder.restart();
		assertEquals("[]", keep().toString());
		assertFalse("no empty folder", kept.exists());
		assertNothingIsLeft();
	}

	/** As in the real plug-ins, a folder can group the examples. The others in it aren't kept, so that the user finds what is theirs. */
	@Test
	public void anExampleInAGroup() throws Exception {
		folder.install(list(), "models 1.0.0");
		write(folder.plugins, "models/examples/group/One/mine.net", "mine");
		write(folder.plugins, "models/examples/group/new.net", "new");
		write(folder.plugins, "models/examples/my folder/a.net", "a");
		remove("models");
		folder.restart();
		keep();
		assertEquals("{examples/group/One/One.net=one 1.0.0, examples/group/One/mine.net=mine, examples/group/new.net=new, examples/my folder/a.net=a}",
				files(new File(kept, "models-1.0.0/models")).toString());
		assertNothingIsLeft();
	}

	/** A model of two files directly in examples opens from kept only with both (#4072). */
	@Test
	public void theOtherFileOfAModelGoesWithIt() throws Exception {
		folder.install(list(), "models 1.0.0");
		write(folder.plugins, "models/examples/single.owl", "mine");
		remove("models");
		folder.restart();
		assertEquals("[models-1.0.0 [models/examples/single.owl] in models-1.0.0]", keep().toString());
		assertEquals("{examples/single.net=single 1.0.0, examples/single.owl=mine}", files(new File(kept, "models-1.0.0/models")).toString());
		assertNothingIsLeft();
	}

	/** With only one plug-in in the ZIP, its folder's name isn't repeated. */
	@Test
	public void aZipWithOnePlugin() throws Exception {
		folder.install(Folder.list("models!, 1.0.0"), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		keep();
		assertEquals(WORK.replace("models/", ""), files(new File(kept, "models-1.0.0")).toString());
	}

	@Test
	public void nothingInKeptIsWrittenOver() throws Exception {
		write(kept, "models-1.0.0/mine.net", "an older one");
		write(kept, "models-1.0.0-2", "a file with this name");
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		assertEquals("models-1.0.0-3", keep().get(0).getFolder().getName());
		Map<String, String> all = files(kept);
		assertEquals("an older one", all.get("models-1.0.0/mine.net"));
		assertEquals("a file with this name", all.get("models-1.0.0-2"));
		assertEquals("mine", all.get("models-1.0.0-3/models/mine.net"));
	}

	/** The note says which files are the user's. If it can't be read, everything stays. */
	@Test
	public void aNoteThatCannotBeRead() throws Exception {
		folder.install(list(), "models 1.0.0");
		remove("models");
		folder.restart();
		String place = new File(folder.plugins, ".replaced").list()[0];
		write(folder.plugins, ".replaced/" + place + "/files.json", "{");
		assertEquals("[models-1.0.0 all in models-1.0.0]", keep().toString());
		assertEquals("models 1.0.0", files(kept).get("models-1.0.0/models/code.txt"));
		assertEquals("the part too", "1.0.0", files(kept).get("models-1.0.0/part.models-1.0.0/lib/code.txt"));
		assertNothingIsLeft();
	}

	/** A link is the user's, and what it points to isn't touched. */
	@Test
	public void aLink() throws Exception {
		write(root.getRoot(), "work/far.net", "far away");
		folder.install(list(), "models 1.0.0");
		try {
			Files.createSymbolicLink(folder.plugins.toPath().resolve("models/link"), root.getRoot().toPath().resolve("work"));
			// this one says the same as the published file, but it is the user who put it there
			write(root.getRoot(), "work/single.net", "single 1.0.0");
			Files.delete(folder.plugins.toPath().resolve("models/examples/single.net"));
			Files.createSymbolicLink(folder.plugins.toPath().resolve("models/examples/single.net"), root.getRoot().toPath().resolve("work/single.net"));
		} catch (IOException | UnsupportedOperationException e) {
			assumeNoException("Windows allows it only to some users", e);
		}
		remove("models");
		folder.restart();
		assertEquals("[models-1.0.0 [models/examples/single.net, models/link] in models-1.0.0]", keep().toString());
		assertTrue(Files.isSymbolicLink(kept.toPath().resolve("models-1.0.0/models/link")));
		assertEquals("{far.net=far away, single.net=single 1.0.0}", files(new File(root.getRoot(), "work")).toString());
	}

	/** Folders that the next start may have to move back stay, and so do they while another UnBBayes is open. */
	@Test
	public void notNow() throws Exception {
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		Map<String, String> before = files(folder.plugins);
		assertEquals("[]", KeptFiles.keep(folder.plugins, kept, false, new Disk()).toString());
		assertEquals("without a home folder", "[]", KeptFiles.keep(folder.plugins, null, true, new Disk()).toString());
		write(folder.plugins, ".arriving/exchange.json", "{}");
		assertEquals("[]", keep().toString());
		Files.delete(folder.plugins.toPath().resolve(".arriving/exchange.json"));
		assertEquals(before, files(folder.plugins));
		assertWorkIsKept(keep());
	}

	@Test
	public void theFolder() {
		assertEquals(new File(System.getProperty("user.home"), ".unbbayes/kept"), KeptFiles.getFolder());
		assertEquals("no plug-ins folder", "[]", keep().toString());
	}

	// ---- the program is stopped in the middle, or a file is in use

	/** Not an exception that anything catches: the program is gone. */
	private static final class Stopped extends Error {

		private static final long serialVersionUID = 1L;
	}

	/** Stops the program before a step, or lets this and all later steps fail. */
	private static final class BadDisk extends Disk {

		private final int last;
		private final boolean isStopping;
		private final Path otherDisk;
		private int steps;
		/** The step that puts the first new folder where the old one was; 0 before it. */
		private int swap;

		/**
		 * @param last the first step that isn't done; 0 to do all of them
		 * @param otherDisk a folder that is on another disk; null if there is only one
		 */
		private BadDisk(int last, boolean isStopping, File otherDisk) {
			this.last = last;
			this.isStopping = isStopping;
			this.otherDisk = otherDisk == null ? null : otherDisk.toPath().toAbsolutePath();
		}

		private void step(Path file) throws IOException {
			steps++;
			if (last > 0 && steps >= last) {
				if (isStopping) {
					throw new Stopped();
				}
				throw new FileSystemException(file.toString());
			}
		}

		@Override
		void move(Path from, Path to) throws IOException {
			if (otherDisk != null && from.startsWith(otherDisk) != to.startsWith(otherDisk)) {
				throw new AtomicMoveNotSupportedException(from.toString(), to.toString(), "another disk");
			}
			if (swap == 0 && from.toString().contains(PluginInstaller.READY)) {
				swap = steps + 1;
			}
			step(from);
			super.move(from, to);
		}

		@Override
		void write(Path file, String text) throws IOException {
			step(file);
			super.write(file, text);
		}

		@Override
		void copy(Path from, Path to) throws IOException {
			if (last > 0 && steps + 1 == last) { // half of the file arrives
				Files.write(to, new byte[1]);
			}
			step(from);
			super.copy(from, to);
		}

		@Override
		void delete(Path file) throws IOException {
			step(file);
			super.delete(file);
		}

		@Override
		void flush(FileChannel file) {
			// the power doesn't fail here
		}
	}

	private static void copy(File from, File to) throws IOException {
		try (Stream<Path> all = Files.walk(from.toPath())) {
			for (Path each : all.collect(Collectors.toList())) {
				Files.copy(each, to.toPath().resolve(from.toPath().relativize(each).toString()), LinkOption.NOFOLLOW_LINKS);
			}
		}
	}

	/** What the user has, by what is in the files: it must be somewhere at any moment. */
	private static void assertAllIsThere(String where, File root) throws IOException {
		List<String> texts = files(root).entrySet().stream().filter(each -> !each.getKey().contains("/.part-")).map(Map.Entry::getValue).collect(Collectors.toList());
		for (String text : new String[] { "mine", "part, changed", "main 1.0.0", "by hand", "an older one" }) {
			assertTrue(where + ": " + text + " is lost. " + files(root), texts.contains(text));
		}
	}

	/** What the user has to be told, by the plug-in. */
	private static final Map<String, String> TOLD = new TreeMap<String, String>();

	static {
		TOLD.put("hand-1.0.0", "hand-1.0.0 all in hand-1.0.0");
		TOLD.put("models-1.0.0", "models-1.0.0 [models/examples/many/parts/Part.oobn, models/mine.net] in models-1.0.0-2");
	}

	private static String keep(File root, BadDisk disk) {
		return KeptFiles.keep(new File(root, "5/plugins"), new File(root, "kept"), true, disk).toString();
	}

	/**
	 * Stops at each step, or lets it fail; then the same at some step of the next start; and then a start that finishes. On one disk, and
	 * with <code>kept</code> on another one.
	 */
	@Test
	public void stoppedOrFailedAtEachStep() throws Exception {
		File first = root.newFolder("first");
		folder = new Folder(first);
		folder.install(list(), "models 1.0.0", "base 1.0.0");
		work();
		Folder.unzip(folder.plugins, "hand", Folder.manifest("hand", "1.0.0", "5.0.0"));
		write(folder.plugins, "hand/mine.net", "by hand");
		write(first, "kept/models-1.0.0/mine.net", "an older one");
		WaitingChanges waiting = folder.add(list(), "models 2.0.0");
		waiting.remove(waiting.getSet().getCopy("hand/"));
		waiting.remove(waiting.getSet().getCopy("base"));
		waiting.save();
		folder.restart();

		File good = new File(root.getRoot(), "good");
		copy(first, good);
		assertEquals(TOLD.values().toString(),
				keep(good, new BadDisk(0, true, null)));
		Map<String, String> finished = files(good);
		assertAllIsThere("finished", good);

		int cases = 0;
		for (boolean isStopping : new boolean[] { true, false }) {
			for (boolean twoDisks : new boolean[] { false, true }) {
				File counted = new File(root.getRoot(), "counted-" + isStopping + twoDisks);
				copy(first, counted);
				BadDisk counter = new BadDisk(0, true, twoDisks ? new File(counted, "kept") : null);
				keep(counted, counter);
				assertEquals("with two disks: " + twoDisks, finished, files(counted));
				for (int step : Steps.of(counter.steps, counter.swap)) {
					String where = (isStopping ? "stopped before step " : "failing from step ") + step + (twoDisks ? ", two disks" : "");
					File each = new File(root.getRoot(), "case-" + cases++);
					copy(first, each);
					File other = twoDisks ? new File(each, "kept") : null;
					StringBuilder told = new StringBuilder();
					for (int bad : new int[] { step, 1 + step % 5 }) {
						try {
							told.append(keep(each, new BadDisk(bad, isStopping, other)));
						} catch (Stopped e) { // the program is gone, and what it wanted to say. If the plan is gone too, nobody knows it any more
							for (String one : new String[] { "hand-1.0.0", "models-1.0.0" }) {
								told.append(files(new File(each, "5/plugins/.replaced")).keySet().stream().noneMatch(name -> name.startsWith(one)) ? TOLD.get(one) : "");
							}
						}
						assertAllIsThere(where, each);
					}
					told.append(keep(each, new BadDisk(0, true, other)));
					assertAllIsThere(where, each);
					for (String one : TOLD.values()) {
						assertTrue(where + ": the user isn't told " + one + ", only " + told, told.indexOf(one) >= 0);
					}
					assertEquals(where, finished, files(each));
				}
			}
		}
		assertTrue(cases + " cases", cases > (Steps.ALL ? 100 : 20));
	}

	/** The old files are only deleted after the copy on the other disk was compared with them. */
	@Test
	public void aCopyThatIsNotTheSame() throws Exception {
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		Disk disk = new Disk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (from.startsWith(kept.toPath()) != to.startsWith(kept.toPath())) {
					throw new AtomicMoveNotSupportedException(from.toString(), to.toString(), "another disk");
				}
				super.move(from, to);
			}

			@Override
			void copy(Path from, Path to) throws IOException {
				Files.write(to, "something else".getBytes(StandardCharsets.UTF_8));
			}
		};
		assertEquals("[]", KeptFiles.keep(folder.plugins, kept, true, disk).toString());
		assertFalse(new File(kept, "models-1.0.0").exists());
		assertWorkIsKept(keep());
	}

	/** The start was stopped just before the move, and then somebody else took the name. */
	@Test
	public void theNameIsTakenInTheMeantime() throws Exception {
		folder.install(list(), "models 1.0.0");
		work();
		remove("models");
		folder.restart();
		for (int step = 1; !new File(kept, "models-1.0.0").exists(); step++) {
			File place = new File(folder.plugins, ".replaced").listFiles()[0];
			if (new File(place, "keep.json").exists() && files(place).get("keep.json").contains("\"to\"")) {
				write(kept, "models-1.0.0/mine.net", "somebody else's");
				assertEquals("models-1.0.0-2", keep().get(0).getFolder().getName());
				break;
			}
			try {
				KeptFiles.keep(folder.plugins, kept, true, new BadDisk(step, true, null));
			} catch (Stopped e) {
				// the program is gone
			}
		}
		assertEquals("{mine.net=somebody else's}", files(new File(kept, "models-1.0.0")).toString());
		assertEquals(WORK, files(new File(kept, "models-1.0.0-2")).toString());
	}

	/** Somebody saves into the old folder while the rest is deleted: that file isn't deleted with it. */
	@Test
	public void aFileThatComesLater() throws Exception {
		folder.install(list(), "models 1.0.0");
		remove("models");
		folder.restart();
		Path place = new File(folder.plugins, ".replaced").listFiles()[0].toPath();
		KeptFiles.keep(folder.plugins, kept, true, new Disk() {
			@Override
			void delete(Path file) throws IOException {
				if (file.endsWith("code.txt")) {
					Files.write(place.resolve("files/models/late.net"), "late".getBytes(StandardCharsets.UTF_8));
				}
				super.delete(file);
			}
		});
		assertEquals("late", files(place.toFile()).get("files/models/late.net"));
		assertEquals("[models-1.0.0 [models/late.net] in models-1.0.0]", keep().toString());
		assertEquals("{models-1.0.0/models/late.net=late}", files(kept).toString());
		assertEquals(Collections.emptyMap(), files(new File(folder.plugins, ".replaced")));
	}
}
