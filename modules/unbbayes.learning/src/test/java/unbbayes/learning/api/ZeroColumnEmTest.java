package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** A column that no complete row has, in a table that was all zeros, starts even (#4639). */
public class ZeroColumnEmTest {

	private static final File CHEST = new File("examples/Chest_Clinic.txt");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void aRootWithoutAnyValueGetsATable() throws Exception {
		assertTables(classic(new int[][] { { -1, 1 }, { -1, 0 } }, new int[] { 1, 1 }));
	}

	@Test
	public void aRootWhoseOnlyValueIsInARowThatCountsZeroGetsATable() throws Exception {
		assertTables(classic(new int[][] { { -1, 1 }, { 2, 0 } }, new int[] { 2, 0 }));
	}

	/** A parent with no value in any row is a hidden variable: its children must still depend on it. */
	@Test
	public void aHiddenParentWithoutAnyValueIsStillTiedToItsChildren() throws Exception {
		List<LearningNode> nodes = new ArrayList<LearningNode>();
		ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
		for (String name : Arrays.asList("H", "B", "C")) {
			LearningNode node = new LearningNode(name, nodes.size());
			node.appendState("s0");
			node.appendState("s1");
			node.getProbabilityFunction().addVariable(node);
			nodes.add(node);
			net.addNode(node);
		}
		for (LearningNode child : nodes.subList(1, 3)) {
			child.addParent(nodes.get(0));
			nodes.get(0).addChild(child);
		}
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, nodes);
		kit.setLearnedNet(net);
		kit.setData(nodes, new int[][] { { -1, 0, 0 }, { -1, 1, 1 }, { -1, 0, 1 } }, new int[] { 45, 45, 10 }, 3, true);
		kit.forceParameterLearning();

		assertTables(net);
		PotentialTable b = nodes.get(1).getProbabilityFunction();
		assertTrue("P(B = s0 | H) differs: " + b.getValue(0) + ", " + b.getValue(2),
				Math.abs(b.getValue(0) - b.getValue(2)) > 0.1);
	}

	@Test
	public void oneMissingValueInTheExampleStillGivesTheNetwork() throws Exception {
		ProbabilisticNetwork whole = learn(CHEST);
		ProbabilisticNetwork gap = learn(withGaps(Integer.MAX_VALUE));
		assertTables(gap);
		int compared = 0;
		for (Node node : gap.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			PotentialTable other = ((ProbabilisticNode) whole.getNode(node.getName())).getProbabilityFunction();
			if (table.tableSize() != other.tableSize()) {
				continue;
			}
			int states = node.getStatesSize();
			for (int start = 0; start < table.tableSize(); start += states) {
				// a column that no row has is even in both; one that the missing value left has too few rows to compare
				if (other.getValue(start) == 1f / states || table.getValue(start) == 1f / states) {
					continue;
				}
				for (int k = 0; k < states; k++) {
					assertEquals(node.getName() + " " + (start + k), other.getValue(start + k), table.getValue(start + k),
							0.01f);
				}
				compared++;
			}
		}
		assertTrue("columns were compared: " + compared, compared > 8);
	}

	@Test
	public void gapsInEveryFortiethRowStillGiveTheNetwork() throws Exception {
		assertTables(learn(withGaps(40)));
	}

	/** The classic learning window's way, with the same file. */
	@Test
	public void theClassicWayGivesTablesForTheFileWithOneMissingValue() throws Exception {
		TextModeConstructionController data = new TextModeConstructionController(withGaps(Integer.MAX_VALUE), null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, data.getVariablesList());
		kit.setData(data.getVariablesList(), data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber(),
				data.isCompacted());
		kit.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "GES", "BIC", "" });
		kit.setClassVariableIndex(-1);
		kit.buildNet(true);
		kit.runParameterLearning(data.getVariablesList(), data.getMatrix(), data.getRepeatingRows(), data.getCaseNumber());
		assertTables(kit.getLearnedNet());
	}

	private static ProbabilisticNetwork learn(File file) throws Exception {
		return new LearningRun(LearningRequest.of(LearningData.read(file)).resamples(0).build()).learn().createNetwork();
	}

	/** The example with the first value of the first column, and of every {@code every}th row after it, missing. */
	private File withGaps(int every) throws Exception {
		List<String> lines = new ArrayList<String>(Files.readAllLines(CHEST.toPath(), StandardCharsets.ISO_8859_1));
		for (long row = 1; row < lines.size(); row += every) {
			lines.set((int) row, lines.get((int) row).replaceFirst("^\\s*\\S+", "?"));
		}
		File file = folder.newFile("gaps" + every + ".txt");
		Files.write(file.toPath(), lines, StandardCharsets.ISO_8859_1);
		return file;
	}

	/** Two nodes of three states and no arc, as the classic calculation gets them. */
	private static ProbabilisticNetwork classic(int[][] rows, int[] counts) throws Exception {
		List<LearningNode> nodes = new ArrayList<LearningNode>();
		ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
		for (String name : Arrays.asList("A", "B")) {
			LearningNode node = new LearningNode(name, nodes.size());
			node.appendState("s0");
			node.appendState("s1");
			node.appendState("s2");
			node.getProbabilityFunction().addVariable(node);
			nodes.add(node);
			net.addNode(node);
		}
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, nodes);
		kit.setLearnedNet(net);
		kit.setData(nodes, rows, counts, rows.length, true);
		kit.forceParameterLearning();
		return net;
	}

	private static void assertTables(ProbabilisticNetwork net) {
		assertTrue(net.getNodeCount() > 1);
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int start = 0; start < table.tableSize(); start += node.getStatesSize()) {
				float sum = 0;
				for (int k = 0; k < node.getStatesSize(); k++) {
					sum += table.getValue(start + k);
				}
				assertEquals(node.getName() + " column at " + start, 1f, sum, 1e-4f);
			}
		}
	}
}
