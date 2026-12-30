package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.prefs.Preferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The evidence files of a model of the user's own (#4741). */
public class EvidenceFilesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Preferences before;
	private File model;

	@Before
	public void setUp() throws Exception {
		before = EvidenceFiles.remembered;
		EvidenceFiles.remembered = Preferences.userRoot().node("unbbayes-test-evidence-files");
		model = folder.newFile("model.ubf");
	}

	@After
	public void tearDown() throws Exception {
		Preferences mine = EvidenceFiles.remembered;
		EvidenceFiles.remembered = before; // first: nothing reads a removed node
		mine.removeNode();
	}

	@Test
	public void theFolderListsWhatCanBeReadByNameAtMostFive() throws Exception {
		for (String name : new String[] { "f.plm", "B.plm", "a.PLM", "notes.txt", "e.plm", "d.plm", "c.plm" }) {
			folder.newFile(name);
		}
		new File(folder.newFolder("sub"), "deep.plm").createNewFile();
		assertEquals(Arrays.asList("a.PLM", "B.plm", "c.plm", "d.plm", "e.plm"),
				names(EvidenceFiles.inFolder(model, new String[] { "plm" })));
	}

	@Test
	public void theFilesUsedLastComeNewestFirstWithoutThoseGoneOrListed() throws Exception {
		File one = folder.newFile("one.plm"), two = folder.newFile("two.plm"), gone = folder.newFile("gone.plm");
		EvidenceFiles.remember(model, one);
		EvidenceFiles.remember(model, gone);
		EvidenceFiles.remember(model, two);
		EvidenceFiles.remember(model, one);
		gone.delete();
		assertEquals(Arrays.asList("one.plm", "two.plm"), names(EvidenceFiles.usedLast(model, Collections.<File>emptyList())));
		assertEquals(Arrays.asList("two.plm"), names(EvidenceFiles.usedLast(model, Arrays.asList(one.getAbsoluteFile()))));
		assertEquals("each model has its own", 0,
				EvidenceFiles.usedLast(folder.newFile("other.ubf"), Collections.<File>emptyList()).size());
	}

	@Test
	public void aLongLineIsCutWhereItSaysLeast() {
		String text = "0123456789012345678901234567890123456789012345678901234567890123456789";
		assertEquals(text.substring(0, 55) + "\u2026", KnowledgeBaseMenu.cut(text, false, 56));
		assertEquals("\u2026" + text.substring(15), KnowledgeBaseMenu.cut(text, true, 56));
		assertEquals("short", KnowledgeBaseMenu.cut("short", false, 56));
	}

	@Test
	public void aFolderIsSaidFromTheUsersOwnAndCutBetweenFolders() {
		String home = System.getProperty("user.home"), s = File.separator;
		assertEquals("Documents" + s + "Exercises", EvidenceFiles.said(new File(home, "Documents" + s + "Exercises")));
		assertEquals(home, EvidenceFiles.said(new File(home)));
		String line = "in Documents" + s + "2026" + s + "Exercises";
		assertEquals(line, EvidenceFiles.cutBetweenFolders(line, 40));
		assertEquals("in \u2026" + s + "2026" + s + "Exercises", EvidenceFiles.cutBetweenFolders(line, 22));
		assertEquals("in \u2026" + s + "Exer\u2026", EvidenceFiles.cutBetweenFolders(line, 10));
	}

	private static List<String> names(List<File> files) {
		List<String> names = new ArrayList<String>();
		for (File file : files) {
			names.add(file.getName());
		}
		return names;
	}
}
