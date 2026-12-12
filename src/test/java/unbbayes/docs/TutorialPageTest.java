package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the page reader that tutorial tests use (issue #410).
 */
public class TutorialPageTest {

	@Test
	public void cellsDropEmphasisAndKeepEscapedPipes() {
		assertEquals(Arrays.asList("T Has tuberculosis", "1.04 %", "9.24 %"),
				TutorialPage.cells("| T Has tuberculosis | 1.04 % | **9.24 %** |"));
		assertEquals(Arrays.asList("Node", "P(yes | X = yes)"), TutorialPage.cells("| Node | P(yes \\| X = yes) |"));
		assertEquals(Arrays.asList("X", "yes"), TutorialPage.cells("| `X` | `yes` |"));
	}

	@Test
	public void numbersAcceptADecimalPointOrComma() {
		assertEquals(9.24, TutorialPage.number("9.24 %"), 0);
		assertEquals(9.24, TutorialPage.number("9,24 %"), 0);
		assertEquals(50, TutorialPage.number("50"), 0);
		assertEquals(0.05, TutorialPage.number("0.05"), 0);
	}

	@Test(expected = AssertionError.class)
	public void aSentenceIsNotANumber() {
		TutorialPage.number("0.05 if A = yes");
	}

	@Test
	public void rowKeyIsTheFirstWord() {
		assertEquals("T", TutorialPage.Table.key(Arrays.asList("T Has tuberculosis", "1 %")));
		assertEquals("A", TutorialPage.Table.key(Arrays.asList("A", "1 %")));
	}

	@Test
	public void tablesAreFoundByColumnHeader() throws Exception {
		TutorialPage page = TutorialPage.read("docs/get-started/first-network.md");
		TutorialPage.Table table = page.tableWithColumn("P(yes | X = yes)");
		assertEquals(3, table.header().size());
		List<String> first = table.rows().get(0);
		assertEquals("T", TutorialPage.Table.key(first));
		assertEquals(9.24, table.number(first, 2), 0);
	}

	@Test(expected = AssertionError.class)
	public void aMissingColumnFailsWithTheFileName() throws Exception {
		TutorialPage.read("docs/get-started/first-network.md").tableWithColumn("No such column");
	}

	@Test
	public void aMarkerQuotedInProseDoesNotCount() throws Exception {
		// the tutorials index shows the marker as an example, in backticks
		assertNull(TutorialPage.read("docs/tutorials/index.md").testClassName());
	}

	@Test
	public void aMarkedPageNamesItsTest() throws Exception {
		assertEquals(FirstNetworkPageTest.class.getName(),
				TutorialPage.read("docs/get-started/first-network.md").testClassName());
	}

	@Test
	public void aPageWithoutMarkerHasNoTestClass() throws Exception {
		assertNull(TutorialPage.read("docs/get-started/install.md").testClassName());
	}

	/** A plug-in module's test finds the repository folder, where the docs are, above its own folder (#443). */
	@Test
	public void theRepositoryFolderIsFoundFromAModule() throws Exception {
		File repository = TutorialPage.projectFile(".").getCanonicalFile();
		File module = new File(repository, "modules/unbbayes.learning");
		assertEquals(repository, TutorialPage.repositoryFolder(module).getCanonicalFile());
		assertEquals(repository, TutorialPage.repositoryFolder(repository).getCanonicalFile());
	}
}
