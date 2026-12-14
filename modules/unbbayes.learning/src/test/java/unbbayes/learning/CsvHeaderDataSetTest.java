package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The Learning readers take CSV with a header row (#1084), the format of spreadsheets and of every other BN tool.
 * Before the fix a CSV file was read as one variable per line, named by the whole header
 * ({@code "Asia,Smoker,Cancer"}), so nothing could be learned from it.
 */
public class CsvHeaderDataSetTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String CSV = "Asia,Smoker,Cancer\r\n" //
			+ "No visit,yes,absent\r\n" //
			+ "Visit,no,present\r\n" //
			+ "No visit,,absent\r\n" // a missing value
			+ "No visit,yes,present\r\n";

	/** The same data as a whitespace table, the format the readers took before. */
	private static final String TXT = "Asia Smoker Cancer\n" //
			+ "No_visit yes absent\n" //
			+ "Visit no present\n" //
			+ "No_visit ? absent\n" //
			+ "No_visit yes present\n";

	private File file(String name, String text) throws IOException {
		File f = tmp.newFile(name);
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private static String[] names(List<? extends Node> nodes) {
		String[] ret = new String[nodes.size()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = nodes.get(i).getName();
		}
		return ret;
	}

	private static String[] states(Node node) {
		String[] ret = new String[node.getStatesSize()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = node.getStateAt(i);
		}
		return ret;
	}

	private static void assertSameData(TextModeConstructionController expected, TextModeConstructionController actual) {
		assertArrayEquals(names(expected.getVariablesList()), names(actual.getVariablesList()));
		for (int i = 0; i < expected.getVariablesList().size(); i++) {
			assertArrayEquals(states(expected.getVariablesList().get(i)), states(actual.getVariablesList().get(i)));
		}
		assertEquals(expected.getCaseNumber(), actual.getCaseNumber());
		assertArrayEquals(expected.getMatrix(), actual.getMatrix());
	}

	@Test
	public void textModeReaderReadsCsvLikeTheSameTable() throws IOException {
		TextModeConstructionController csv = new TextModeConstructionController(file("asia.csv", CSV), null);
		TextModeConstructionController txt = new TextModeConstructionController(file("asia.txt", TXT), null);

		assertArrayEquals(new String[] { "Asia", "Smoker", "Cancer" }, names(csv.getVariablesList()));
		assertArrayEquals(new String[] { "No_visit", "Visit" }, states(csv.getVariablesList().get(0)));
		assertEquals(-1, csv.getMatrix()[2][1]); // the empty field is a missing value
		assertSameData(txt, csv);
	}

	/** A stream has no file name: its first line decides, as for a CSV saved as {@code .txt}. */
	@Test
	public void aStreamIsReadAsCsvWhenItsHeaderHasCommas() throws IOException {
		TextModeConstructionController fromStream = new TextModeConstructionController(
				new ByteArrayInputStream(CSV.getBytes(StandardCharsets.UTF_8)), (ProbabilisticNetwork) null);
		TextModeConstructionController csvAsTxt = new TextModeConstructionController(file("saved-as.txt", CSV), null);
		TextModeConstructionController txt = new TextModeConstructionController(file("asia.txt", TXT), null);
		assertSameData(txt, fromStream);
		assertSameData(txt, csvAsTxt);
	}

	@Test
	public void dialogReaderReadsCsv() throws IOException {
		ConstructionController controller = new ConstructionController(file("asia.csv", CSV));
		assertTrue(controller.isLoaded());
		List<Node> variables = controller.getVariables();
		assertArrayEquals(new String[] { "Asia", "Smoker", "Cancer" }, names(variables));
		assertArrayEquals(new String[] { "yes", "no" }, states(variables.get(1)));
		assertEquals(4, controller.getCaseNumber());
	}

	/** Excel's "CSV UTF-8" starts with a byte order mark; it must not end up in the first variable's name. */
	@Test
	public void aByteOrderMarkIsDropped() throws IOException {
		byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
		for (String name : new String[] { "excel.csv", "excel.txt" }) {
			File f = tmp.newFile(name);
			byte[] body = (name.endsWith(".csv") ? CSV : TXT).getBytes(StandardCharsets.UTF_8);
			byte[] all = new byte[bom.length + body.length];
			System.arraycopy(bom, 0, all, 0, bom.length);
			System.arraycopy(body, 0, all, bom.length, body.length);
			Files.write(f.toPath(), all);
			TextModeConstructionController controller = new TextModeConstructionController(f, null);
			assertEquals(name, "Asia", controller.getVariablesList().get(0).getName());
			assertEquals(name, 4, controller.getCaseNumber());
		}
	}

	/**
	 * Quotes inside values reach the readers' StreamTokenizer, whose default quote characters would read
	 * from one quote to the next as a single value; they are read as '_' and every other value stays in place.
	 */
	@Test
	public void quotesInsideValuesKeepTheColumnsInPlace() throws IOException {
		String csv = "Diagnosis,Note,Age\n" //
				+ "Alzheimer's,\"say \"\"hi\"\"\",old\n" //
				+ "none,plain,young\n" //
				+ "Alzheimer's,plain,old\n";
		TextModeConstructionController controller = new TextModeConstructionController(file("quotes.csv", csv), null);
		List<LearningNode> variables = controller.getVariablesList();
		assertArrayEquals(new String[] { "Diagnosis", "Note", "Age" }, names(variables));
		assertArrayEquals(new String[] { "Alzheimer_s", "none" }, states(variables.get(0)));
		assertArrayEquals(new String[] { "say_hi_", "plain" }, states(variables.get(1)));
		assertArrayEquals(new String[] { "old", "young" }, states(variables.get(2)));
		assertEquals(3, controller.getCaseNumber());
		assertArrayEquals(new int[] { 0, 1, 0 }, controller.getMatrix()[2]);
	}

	/** End to end: a network is learned from a CSV file, with one node per column. */
	@Test
	public void k2LearnsFromCsv() throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(file("asia.csv", CSV), null);
		List<LearningNode> variables = controller.getVariablesList();
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, variables);
		kit.setData(variables, controller.getMatrix(), controller.getRepeatingRows(), controller.getCaseNumber(),
				controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(new String[] { AlgorithmController.PARADIGMS.Scoring.name(),
				AlgorithmController.SCORING_ALGORITHMS.K2.name(), AlgorithmController.METRICS.GH.name(), "" });
		kit.buildNet(true);
		kit.runParameterLearning(variables, controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber());
		assertEquals(3, kit.getLearnedNet().getNodeCount());
	}
}
