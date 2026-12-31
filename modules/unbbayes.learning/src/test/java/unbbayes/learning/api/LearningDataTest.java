package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.DataTable;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.api.LearningDataException.Kind;
import unbbayes.prs.bn.LearningNode;

/** Reading the data of a request (#3130). */
public class LearningDataTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File file(String text) throws IOException {
		File file = folder.newFile();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static void assertRow(LearningData data, int row, String... values) {
		for (int c = 0; c < values.length; c++) {
			assertEquals(Optional.ofNullable(values[c]), data.getValue(row, data.getNames().get(c)));
		}
	}

	@Test
	public void aSemicolonInACommentDoesNotSeparateAFileWithBlanks() throws Exception {
		assertEquals(Arrays.asList("a", "b", "c"),
				LearningData.read(file("a b c % id; group\n1 2 3\n")).getNames());
		assertEquals(Arrays.asList("fat%", "age"), LearningData.read(file("fat%;age\n1;2\n")).getNames());
		assertEquals("semicolons in comments don't count", Arrays.asList("A", "B"),
				LearningData.read(file("A B % first; note\nyes no % x; y\nno yes\n")).getNames());
		assertEquals("as the next row has one too", Arrays.asList("rate_(%)", "age"),
				LearningData.read(file("rate (%);age\n1;2\n")).getNames());
	}

	@Test
	public void theExamplesReadAsTodaysReaderReadsThem() throws Exception {
		for (String name : new String[] { "Chest_Clinic", "contact-lenses", "contact-lenses_missing", "zoo4" }) {
			File file = new File("examples/" + name + ".txt");
			TextModeConstructionController today = new TextModeConstructionController(file, null);
			LearningData data = LearningData.read(file);
			assertEquals(name, today.getCaseNumber(), data.getRowCount());
			List<LearningNode> nodes = today.getVariablesList();
			assertEquals(name, nodes.size(), data.getNames().size());
			for (int c = 0; c < nodes.size(); c++) {
				LearningNode node = nodes.get(c);
				assertEquals(name, node.getName(), data.getNames().get(c));
				assertEquals(name, node.getStatesSize(), data.getStates(node.getName()).size());
				for (int r = 0; r < data.getRowCount(); r++) {
					int state = today.getMatrix()[r][node.getPos()];
					assertEquals(name + ", row " + r + ", " + node.getName(),
							state < 0 ? Optional.empty() : Optional.of(node.getStateAt(state)),
							data.getValue(r, node.getName()));
				}
			}
		}
	}

	@Test
	public void aCommaInTheFirstRowMeansCommas() throws Exception {
		LearningData data = LearningData.read(file("\uFEFFName one,B\r\n\"a, \"\"b\"\"\",x\r\n\r\n,X\r\n?,y"));
		assertEquals(Arrays.asList("Name_one", "B"), data.getNames());
		assertEquals(Arrays.asList("Name one", "B"), data.getNamesInFile());
		assertEquals(3, data.getRowCount());
		assertRow(data, 0, "a_b_", "x");
		assertRow(data, 1, null, "x"); // X and x are one state
		assertRow(data, 2, null, "y");
		assertEquals(2, data.getMissingCount("Name_one"));
		assertEquals(Optional.of(','), data.getSeparator());
		assertTrue(data.isFromFile());
	}

	@Test
	public void theReadersChoicesAreUsedAndKept() throws Exception {
		LearningData data = LearningData.from(file("a;n;b\n1;2;-99\n0;3;1\n")).separator(';').missing("-99", "NA")
				.countColumn("n").read();
		assertEquals(Arrays.asList("a", "b"), data.getNames());
		assertRow(data, 0, "1", null);
		assertEquals(2, data.getCount(0));
		assertEquals(5, data.getCaseCount());
		assertEquals(Optional.of("n"), data.getReader().get().getCountColumn());
		assertEquals(Optional.of(';'), data.getSeparator());
	}

	@Test
	public void aFileWithoutNamesGetsNumberedOnes() throws Exception {
		LearningData data = LearningData.from(file("% a comment, with a comma\nx y\ny x % more\n")).firstRowHasNames(false)
				.read();
		assertEquals(Arrays.asList("V1", "V2"), data.getNames());
		assertRow(data, 0, "x", "y");
		assertEquals(2, data.getRowCount());
	}

	@Test
	public void aCommentBeforeTheNamesIsPassedOver() throws Exception {
		LearningData data = LearningData.read(file("% a note\n%another\nA,B\n1,2\n%3,4\n"));
		assertEquals(Arrays.asList("A", "B"), data.getNames());
		assertRow(data, 0, "1", "2");
		assertRow(data, 1, "%3", "4"); // after the names, it is a value
		assertEquals(Arrays.asList("%fat", "age"), LearningData.read(file("%fat,age\n1,2\n")).getNames());
		LearningData spaced = LearningData.read(file("% body fat,age\n1,2\n3,4\n"));
		assertEquals(Arrays.asList("% body fat", "age"), spaced.getNamesInFile());
		assertEquals(2, spaced.getRowCount());
		assertRefused(Kind.WRONG_NUMBER_OF_VALUES, 3, LearningData.from(file("% note\nA,B\n1\n")));
	}

	@Test
	public void countsThatAreAllZeroAreNoRows() throws Exception {
		LearningData data = LearningData.from(file("a b n\nx y 0\ny x 0\n")).countColumn("n").read();
		List<LearningProblem> problems = LearningRequest.of(data).build().check();
		assertEquals(LearningProblem.Kind.NO_ROWS, problems.get(0).getKind());
		assertTrue(problems.get(0).stopsRun());
	}

	@Test
	public void aLastColumnOfCountsIsSuggestedAndNotUsed() throws Exception {
		File file = file("a Count\nx 2\ny 10\n");
		LearningData data = LearningData.read(file);
		assertEquals(Optional.of("Count"), data.getSuggestedCountColumn());
		assertFalse(data.hasCounts());
		assertEquals(12, LearningData.from(file).countColumn("Count").read().getCaseCount());
		assertEquals(Optional.empty(), LearningData.read(file("a count\nx 2\ny few\n")).getSuggestedCountColumn());
		assertEquals(Optional.empty(), LearningData.read(file("count a\n2 1\n")).getSuggestedCountColumn());
	}

	@Test
	public void aBadLineIsNamed() throws Exception {
		assertRefused(Kind.WRONG_NUMBER_OF_VALUES, 4, LearningData.from(file("a b\n\nx y\nx y z\n")));
		assertRefused(Kind.WRONG_NUMBER_OF_VALUES, 4, LearningData.from(file("a,b\n\"x\ny\",z\nx\n")));
		assertRefused(Kind.QUOTE_NOT_CLOSED, 2, LearningData.from(file("a,b\nx,\"y\nz,z\n")));
		assertRefused(Kind.NOT_A_COUNT, 3, LearningData.from(file("a n\nx 1\nx -1\n")).countColumn("n"));
		assertRefused(Kind.COLUMN_WITHOUT_NAME, 1, LearningData.from(file("a,,b\nx,y,z\n")));
		assertRefused(Kind.REPEATED_NAME, 0, LearningData.from(file("a a\nx y\n")));
		assertRefused(Kind.NO_SUCH_COUNT_COLUMN, 0, LearningData.from(file("a b\nx y\n")).countColumn("n"));
		assertRefused(Kind.EMPTY, 0, LearningData.from(file("")));
		assertRefused(Kind.EMPTY, 0, LearningData.from(file("a b\n")));
	}

	private static void assertRefused(Kind kind, int line, LearningDataReader reader) throws IOException {
		try {
			reader.read();
			fail("read a file with " + kind);
		} catch (LearningDataException e) {
			assertEquals(e.getMessage(), kind, e.getKind());
			assertEquals(e.getMessage(), line, e.getLine());
		}
	}

	@Test
	public void aProgramsRowsAreTaken() {
		DataTable table = new DataTable("t", Arrays.asList("a", "b"),
				Arrays.asList(new String[] { "x", null }, new String[] { "y", "z" }));
		LearningData data = LearningData.of(table, false);
		assertRow(data, 0, "x", null);
		assertRow(data, 1, "y", "z");
		assertFalse(data.isFromFile());
		assertFalse(data.getReader().isPresent());
	}
}
