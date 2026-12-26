package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeNoException;
import static org.junit.Assume.assumeTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The folders of the questions, which have values of the user's tables, when UnBBayes is ended by force (#3994). */
public class AskFoldersTest {

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	/** An UnBBayes with a question going on, until its input ends; then it is gone without tidying up. */
	public static final class Asks {
		public static void main(String[] args) throws Exception {
			LearnRun run = new LearnRun(null, null, null, null, null);
			run.fake = LearnMTheoryTest.fake("sleep");
			AskCommand command = new AskCommand(new RunFolder(new File(args[0])), null, run, new File(args[1]));
			JSONArray known = new JSONArray("[{\"node\": \"Machine.Kind\", \"row\": 43, \"state_number\": 2}]");
			SwingUtilities.invokeAndWait(() -> command.ask(new AskProgram.Question("Reading.Temp", 7, known, false, false), reply -> { }));
			while (!AskCommand.isAnyGoing()) {
				Thread.sleep(10);
			}
			System.out.println("asked");
			System.in.read();
			Runtime.getRuntime().halt(0);
		}
	}

	private static File[] asked(File places) {
		File[] all = new File(places, "asked").listFiles();
		return all == null ? new File[0] : all;
	}

	@Test
	public void whatAForcedEndLeavesGoesAtTheNextStart() throws Exception {
		File places = new File(tmp.getRoot(), "questions"), temp = tmp.newFolder("temp");
		Process p = new ProcessBuilder(FakeMebnLearning.java(), "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"), Asks.class.getName(), tmp.newFolder("run").getPath(), places.getPath())
				.redirectErrorStream(true).start();
		try {
			BufferedReader said = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
			String line = said.readLine();
			while (line != null && !line.equals("asked")) {
				line = said.readLine();
			}
			assertEquals("asked", line);
			assertEquals(1, asked(places).length);
			assertTrue(new File(asked(places)[0], "known.json").exists());
			AskCommand.sweep(places, temp);
			assertTrue("another UnBBayes still uses it", new File(asked(places)[0], "known.json").exists());
			p.getOutputStream().close();
			p.waitFor();
			assertEquals(1, asked(places).length);
			AskCommand.sweep(places, temp);
			assertEquals(0, asked(places).length);
		} finally {
			p.destroyForcibly();
		}
	}

	private File old(File temp, String name, int hours) throws IOException {
		File dir = new File(temp, name);
		assertTrue(dir.mkdir());
		Files.write(new File(dir, "known.json").toPath(), new byte[] { '[', ']' });
		assertTrue(dir.setLastModified(System.currentTimeMillis() - hours * 3600 * 1000L));
		return dir;
	}

	/** They were in the system's temporary folder, without a lock, where other programs and other users have files too. */
	@Test
	public void theFoldersOfEarlierVersionsGoAfterADay() throws Exception {
		File temp = tmp.newFolder("temp"), places = new File(tmp.getRoot(), "questions");
		File left = old(temp, "mebn-learning-ask1234567890", 25), now = old(temp, "mebn-learning-ask1234567891", 23);
		File other = old(temp, "mebn-learning-asked", 25), installs = old(temp, "mebn-learning-1234567890", 25);
		File file = new File(temp, "mebn-learning-ask1234567892");
		assertTrue(file.createNewFile() && file.setLastModified(1000));
		AskCommand.sweep(places, temp);
		assertFalse(left.exists());
		for (File f : new File[] { now, other, installs, file }) {
			assertTrue(f.getName(), f.exists());
		}
		assertFalse("nothing was asked", places.exists());
	}

	/** Three folders of which the first in the list can't be removed: the sweep gets to it before the others. */
	private void sweepsTheOthers(File parent, File[] dirs, File places, File temp) throws IOException {
		File first = parent.listFiles()[0], file = new File(first, "known.json");
		try (FileInputStream open = new FileInputStream(file)) { // Windows doesn't remove an open file
			first.setWritable(false); // the other systems remove nothing from such a folder
			AskCommand.sweep(places, temp);
			assumeTrue("this user may remove it all the same", file.exists());
			for (File dir : dirs) {
				assertEquals(dir.getName(), dir.equals(first), dir.exists());
			}
		} finally {
			first.setWritable(true);
		}
	}

	@Test
	public void anOldFolderThatStaysDoesNotKeepTheOthers() throws Exception {
		File temp = tmp.newFolder("temp"), places = new File(tmp.getRoot(), "questions");
		File[] dirs = new File[3];
		for (int i = 0; i < dirs.length; i++) {
			dirs[i] = old(temp, "mebn-learning-ask123456789" + i, 25);
		}
		sweepsTheOthers(temp, dirs, places, temp);
	}

	@Test
	public void aQuestionsFolderThatStaysDoesNotKeepTheOthers() throws Exception {
		File temp = tmp.newFolder("temp"), places = tmp.newFolder("questions"), home = new File(places, "asked");
		assertTrue(home.mkdir());
		File[] dirs = new File[3];
		for (int i = 0; i < dirs.length; i++) {
			dirs[i] = old(home, "now-" + i, 1);
			assertTrue(new File(dirs[i], "in-use").createNewFile());
		}
		sweepsTheOthers(home, dirs, places, temp);
	}

	@Test
	public void aLinkWithSuchANameIsLeftAlone() throws Exception {
		File temp = tmp.newFolder("temp"), target = old(tmp.getRoot(), "target", 25), link = new File(temp, "mebn-learning-ask1234567890");
		try {
			Files.createSymbolicLink(link.toPath(), target.toPath());
		} catch (IOException | UnsupportedOperationException e) {
			assumeNoException("this system lets this user make no links", e);
		}
		AskCommand.sweep(new File(tmp.getRoot(), "questions"), temp);
		assertTrue(Files.isSymbolicLink(link.toPath()));
		assertArrayEquals(new String[] { "known.json" }, target.list());
	}
}
