package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * GES, the dialog's default learner, with the orientation of #391: its undirected edges become a DAG of the class,
 * with no new v-structure, before the tables are learned (#1672). Before #391 the first node in the list kept both
 * undirected edges as parents, and on the tutorial's data Fumante became a common effect of Cance and Bronquite.
 */
public class UndirectedEdgeOrientationTest {

	/**
	 * The tutorial's data with the dialog's default, GES and BIC: Fumante, a common cause in the class, is not
	 * made a common effect, so Bronquite depends on Cance through it; the two edges are still drawn undirected.
	 */
	@Test
	public void theTutorialDataGiveADagOfTheClass() throws Exception {
		File data = new File("examples/Chest_Clinic.txt");
		assertTrue(data.getAbsolutePath(), data.isFile());
		TextModeConstructionController reader = new TextModeConstructionController(data, null);
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
		learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber(), reader.isCompacted());
		// the dialog's default since #1083 (LearnerDefaults on main): Scoring, GES, BIC
		learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "GES", "BIC", "" });
		learner.buildNet(true);
		learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		ProbabilisticNetwork net = learner.getLearnedNet();

		Node fumante = net.getNode("Fumante");
		assertTrue("Fumante's parents: " + fumante.getParents(), fumante.getParents().size() <= 1);
		int drawnUndirected = 0;
		for (Edge edge : net.getEdges()) {
			drawnUndirected += edge.hasDirection() ? 0 : 1;
		}
		assertEquals("Cance - Fumante and Bronquite - Fumante are drawn undirected", 2, drawnUndirected);

		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		ProbabilisticNode bronquite = (ProbabilisticNode) net.getNode("Bronquite");
		double before = bronquite.getMarginalAt(0);
		ProbabilisticNode xray = (ProbabilisticNode) net.getNode("XRay");
		xray.addFinding(state(xray, "Abnormal"));
		algorithm.propagate();
		// XRay -> TbOrca -> Cance -> Fumante -> Bronquite: an abnormal X-ray makes cancer, smoking and
		// bronchitis likelier; with the old collider at Fumante Bronquite did not move (43.91% both times)
		assertNotEquals("P(Bronquite = " + bronquite.getStateAt(0) + ")", before, bronquite.getMarginalAt(0), 0.005);
	}

	private static int next;

	/** @return a variable; the second argument of LearningNode is its column. */
	private static LearningNode node(String name) {
		return new LearningNode(name, next++);
	}

	private static void mutual(LearningNode a, LearningNode b) {
		a.getParents().add(b);
		b.getParents().add(a);
	}

	private static int state(ProbabilisticNode node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(name)) {
				return i;
			}
		}
		throw new IllegalArgumentException(name);
	}
}
