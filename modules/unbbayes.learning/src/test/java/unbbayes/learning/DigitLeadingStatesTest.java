package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
 * Data values that start with a digit (or a '.' or '-') are read as one whole value (issue #891).
 * Before the fix the readers' {@code StreamTokenizer} still parsed numbers, so {@code 5to12} was read
 * as the number 5 and the word {@code to12}, rows got extra columns, and learning failed with an
 * {@code ArrayIndexOutOfBoundsException}.
 */
public class DigitLeadingStatesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** A tab-separated file shaped like bnlearn's Child, with states such as 5to12 and 0to3_days. */
	private File childLike() throws IOException {
		File data = tmp.newFile("child-like.txt");
		String text = "Age\tDuration\tScore\n" //
				+ "5to12\t0to3_days\t1\n" //
				+ "0to3\t4to10_days\t2\n" //
				+ "5to12\t4to10_days\t-1\n" //
				+ "0to3\t0to3_days\t.5\n" //
				+ "5to12\t0to3_days\t1\n";
		Files.write(data.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return data;
	}

	private static String[] states(Node node) {
		String[] ret = new String[node.getStatesSize()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = node.getStateAt(i);
		}
		return ret;
	}

	@Test
	public void textModeReaderKeepsWholeValues() throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(childLike(), null);
		List<LearningNode> variables = controller.getVariablesList();

		assertEquals(3, variables.size());
		assertArrayEquals(new String[] { "5to12", "0to3" }, states(variables.get(0)));
		assertArrayEquals(new String[] { "0to3_days", "4to10_days" }, states(variables.get(1)));
		// plain numbers are whole words too: "1", not "1.0"
		assertArrayEquals(new String[] { "1", "2", "-1", ".5" }, states(variables.get(2)));

		assertEquals(5, controller.getCaseNumber());
		assertArrayEquals(new int[] { 0, 1, 2 }, controller.getMatrix()[2]);
	}

	@Test
	public void guiReaderKeepsWholeValues() throws IOException {
		ConstructionController controller = new ConstructionController(childLike());
		assertTrue(controller.isLoaded());
		assertEquals(3, controller.getVariables().size());
		assertArrayEquals(new String[] { "5to12", "0to3" }, states(controller.getVariables().get(0)));
		assertArrayEquals(new String[] { "0to3_days", "4to10_days" }, states(controller.getVariables().get(1)));
		assertEquals(5, controller.getCaseNumber());
	}

	/** Count columns (compressed data) are words now too; both readers parse them from the text. */
	@Test
	public void countValuesAreParsedFromWords() throws IOException {
		java.io.StreamTokenizer cols = new java.io.StreamTokenizer(new java.io.StringReader("3 12 4.0"));
		new TextModeConstructionController(childLike(), null).setColsConstraints(cols);
		cols.nextToken();
		assertEquals(3, TextModeConstructionController.parseCount(cols));
		cols.nextToken();
		assertEquals(12, ConstructionController.parseCount(cols));
		cols.nextToken();
		assertEquals(4, TextModeConstructionController.parseCount(cols));
	}

	/** The reproduction from the issue: K2 on digit-leading states runs and learns a network. */
	@Test
	public void k2LearnsFromDigitLeadingStates() throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(childLike(), null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, controller.getVariablesList());
		kit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(new String[] { AlgorithmController.PARADIGMS.Scoring.name(),
				AlgorithmController.SCORING_ALGORITHMS.K2.name(), AlgorithmController.METRICS.GH.name(), "" });
		kit.buildNet(true);
		kit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber());
		ProbabilisticNetwork net = kit.getLearnedNet();
		assertEquals(3, net.getNodeCount());
		assertEquals(2, net.getNode("Age").getStatesSize());
	}
}
