package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests the compressed data format of {@link TextModeConstructionController}: a data file whose
 * count column (by default {@code tot}) says how many times each row repeats (issue #390).
 * <p>
 * Before the fix, the reader sized the data matrix without the count column but checked it against
 * every column, count column included, so any compressed file failed with
 * {@code IllegalArgumentException: variablesVector.size() != data[0].length}.
 */
public class TextModeConstructionControllerCompressedTest {

	/** The compressed example the UnBBayes-Learning page documents: 24 rows plus a {@code tot} column. */
	private static final String COMPRESSED = "examples/contact-lenses3.txt";

	/** Columns of {@link #COMPRESSED}, without the count column. */
	private static final String[] VARIABLES = { "age", "spectacle", "astigmatism", "tear", "contact" };

	/** K2 with the GH metric, as the golden tests run it. */
	private static final String[] K2_GH = { AlgorithmController.PARADIGMS.Scoring.name(),
			AlgorithmController.SCORING_ALGORITHMS.K2.name(), AlgorithmController.METRICS.GH.name(), "-1.5" };

	/**
	 * The documented example loads: the count column is not a variable, every row is kept, and the
	 * repetitions are read from the count column.
	 */
	@Test
	public void readsTheCompressedExample() throws IOException {
		TextModeConstructionController controller = new TextModeConstructionController(new File(COMPRESSED), null);

		assertTrue("a tot column means compressed data", controller.isCompacted());
		assertEquals(VARIABLES.length, controller.getVariablesList().size());
		for (int i = 0; i < VARIABLES.length; i++) {
			assertEquals(VARIABLES[i], controller.getVariablesList().get(i).getName());
		}
		// the full header, count column included, is kept apart from the learned variables
		assertEquals(VARIABLES.length + 1, controller.getVariablesVectorAsList().size());

		assertEquals(24, controller.getCaseNumber());
		assertEquals(VARIABLES.length, controller.getMatrix()[0].length);
		// in this file the tot column counts 1, 2, ..., 24
		int[] expected = new int[24];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = i + 1;
		}
		assertArrayEquals(expected, controller.getRepeatingRows());
	}

	/**
	 * The list constructor accepts a variables vector that holds the count column next to a matrix
	 * that holds only the data columns, which is the shape the file reader builds.
	 */
	@Test
	public void listConstructorAcceptsCountColumnOutsideTheMatrix() {
		List<LearningNode> vector = new ArrayList<LearningNode>();
		LearningNode a = new LearningNode("A", 0);
		a.setParticipa(true);
		a.appendState("x");
		a.appendState("y");
		vector.add(a);
		LearningNode tot = new LearningNode("tot", 1);
		tot.setParticipa(true);
		tot.isRep(true);
		vector.add(tot);

		int[][] data = { { 0 }, { 1 } };
		int[] repetitions = { 3, 5 };
		TextModeConstructionController controller = new TextModeConstructionController(vector, data, repetitions,
				null);

		assertTrue(controller.isCompacted());
		assertEquals(1, controller.getVariablesList().size());
		assertArrayEquals(repetitions, controller.getRepeatingRows());
	}

	/** Data without a count column still needs as many matrix columns as variables. */
	@Test(expected = IllegalArgumentException.class)
	public void listConstructorRejectsMatrixWiderThanVariables() {
		List<LearningNode> vector = new ArrayList<LearningNode>();
		LearningNode a = new LearningNode("A", 0);
		a.setParticipa(true);
		vector.add(a);
		new TextModeConstructionController(vector, new int[][] { { 0, 0 } }, null, null);
	}

	/**
	 * Learning from the compressed file gives the same network as learning from the same data with
	 * every row written out {@code tot} times: same arcs, same probabilities.
	 */
	@Test
	public void compressedFileLearnsTheSameNetworkAsTheExpandedFile() throws IOException {
		File expanded = expand(new File(COMPRESSED));
		try {
			TextModeConstructionController plain = new TextModeConstructionController(expanded, null);
			assertFalse(plain.isCompacted());
			assertEquals(300, plain.getCaseNumber()); // 1 + 2 + ... + 24

			ProbabilisticNetwork fromCompressed = learn(new TextModeConstructionController(new File(COMPRESSED), null));
			ProbabilisticNetwork fromExpanded = learn(plain);

			assertEquals(LearningAlgorithmsGoldenTest.arcs(fromExpanded), LearningAlgorithmsGoldenTest.arcs(fromCompressed));
			for (Node node : fromExpanded.getNodes()) {
				PotentialTable want = ((ProbabilisticNode) node).getProbabilityFunction();
				PotentialTable got = ((ProbabilisticNode) fromCompressed.getNode(node.getName())).getProbabilityFunction();
				assertEquals(node.getName(), want.tableSize(), got.tableSize());
				for (int i = 0; i < want.tableSize(); i++) {
					assertEquals(node.getName() + "[" + i + "]", want.getValue(i), got.getValue(i), 1e-9);
				}
			}
		} finally {
			expanded.delete();
		}
	}

	/** Runs K2 and parameter learning on the data the controller read. */
	private static ProbabilisticNetwork learn(TextModeConstructionController controller) {
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, controller.getVariablesList());
		kit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(K2_GH);
		kit.buildNet(true);
		kit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber());
		return kit.getLearnedNet();
	}

	/**
	 * Writes the compressed file out in full: the header without its last (count) column, then each
	 * row repeated as many times as its count says.
	 */
	private static File expand(File compressed) throws IOException {
		List<String> lines = Files.readAllLines(compressed.toPath(), StandardCharsets.UTF_8);
		List<String> out = new ArrayList<String>();
		out.add(lines.get(0).trim().replaceFirst("\\s+\\S+$", ""));
		for (String line : lines.subList(1, lines.size())) {
			line = line.trim();
			if (line.isEmpty()) {
				continue;
			}
			int cut = line.lastIndexOf(' ');
			int count = Integer.parseInt(line.substring(cut + 1));
			for (int i = 0; i < count; i++) {
				out.add(line.substring(0, cut));
			}
		}
		File file = File.createTempFile("contact-lenses-expanded-", ".txt");
		Files.write(file.toPath(), out, StandardCharsets.UTF_8);
		return file;
	}
}
