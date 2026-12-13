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
