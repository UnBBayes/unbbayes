package unbbayes.gui.option.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * The window makes its algorithm with the option panel. With the one of this plug-in, likelihood evidence changes the
 * probabilities just as with Core's junction tree (#3851).
 */
public class WindowLikelihoodEvidenceTest {

	/** A network and the algorithm of a panel, used as the window does it. */
	private static final class Window {
		private final ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		private final JunctionTreeAlgorithm algorithm;

		private Window(JunctionTreeOptionPanel panel) {
			algorithm = (JunctionTreeAlgorithm) panel.getInferenceAlgorithm();
		}

		private ProbabilisticNode chance(String name, String parent, float... table) throws Exception {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			if (parent != null) {
				net.addEdge(new Edge(net.getNode(parent), node));
			}
			for (int cell = 0; cell < table.length; cell++) {
				node.getProbabilityFunction().setValue(cell, table[cell]);
			}
			return node;
		}

		private void compile() {
			algorithm.setNetwork(net);
			algorithm.run();
		}

		private void enter(String name, String condition, float... values) {
			List<INode> conditions = null;
			if (condition != null) {
				conditions = new ArrayList<INode>();
				conditions.add(net.getNode(condition));
			}
			((TreeVariable) net.getNode(name)).addLikeliHood(values, conditions);
			algorithm.propagate();
		}

		/** The same calls as SENController's removeEvidence. */
		private void takeBack(String name) {
			TreeVariable node = (TreeVariable) net.getNode(name);
			node.resetLikelihood();
			node.resetEvidence();
			algorithm.removeVirtualNodes(node);
			algorithm.propagate();
		}

		private float yes(String name) {
			return ((TreeVariable) net.getNode(name)).getMarginalAt(0);
		}
	}

	private Window plugIn;
	private Window core;

	@Before
	public void panels() {
		plugIn = new Window(new IncrementalJunctionTreeOptionPanel());
		core = new Window(new JunctionTreeOptionPanel());
	}

	/** Smoking is the parent of Cancer and Bronchitis. */
	private void smoking() throws Exception {
		for (Window each : new Window[] { plugIn, core }) {
			each.chance("Smoking", null, 0.5f, 0.5f);
			each.chance("Cancer", "Smoking", 0.1f, 0.9f, 0.01f, 0.99f);
			each.chance("Bronchitis", "Smoking", 0.6f, 0.4f, 0.3f, 0.7f);
			each.compile();
		}
	}

	private void assertSame(String when) {
		for (Node node : core.net.getNodes()) {
			if (node instanceof TreeVariable) {
				assertEquals(when + ", " + node.getName(), core.yes(node.getName()), plugIn.yes(node.getName()), 1e-4);
			}
		}
	}

	@Test
	public void enteredReplacedAndTakenBack() throws Exception {
		smoking();
		for (Window each : new Window[] { plugIn, core }) {
			each.enter("Smoking", null, 0.9f, 0.1f);
		}
		assertEquals("0.5 * 0.9 against 0.5 * 0.1", 0.9, plugIn.yes("Smoking"), 1e-4);
		assertSame("entered");
		for (Window each : new Window[] { plugIn, core }) {
			each.enter("Smoking", null, 0.2f, 0.8f);
		}
		assertEquals("replaced, not added", 0.2, plugIn.yes("Smoking"), 1e-4);
		assertSame("replaced");
		for (Window each : new Window[] { plugIn, core }) {
			each.takeBack("Smoking");
		}
		assertEquals("as before", 0.5, plugIn.yes("Smoking"), 1e-4);
		assertSame("taken back");
	}

	@Test
	public void withACondition() throws Exception {
		smoking();
		for (Window each : new Window[] { plugIn, core }) {
			each.enter("Bronchitis", "Smoking", 0.9f, 0.1f, 0.3f, 0.8f);
		}
		// weights: smoking 0.5 * (0.6 * 0.9 + 0.4 * 0.1) = 0.29, not smoking 0.5 * (0.3 * 0.3 + 0.7 * 0.8) = 0.325
		assertEquals(0.29 / 0.615, plugIn.yes("Smoking"), 1e-4);
		assertSame("entered");
		for (Window each : new Window[] { plugIn, core }) {
			each.enter("Bronchitis", "Smoking", 0.1f, 0.9f, 0.5f, 0.5f);
		}
		assertSame("replaced");
		for (Window each : new Window[] { plugIn, core }) {
			each.takeBack("Bronchitis");
		}
		assertEquals("as before", 0.5, plugIn.yes("Smoking"), 1e-4);
		assertSame("taken back");
	}

	@Test
	public void inAnInfluenceDiagram() throws Exception {
		for (Window each : new Window[] { plugIn, core }) {
			each.chance("Rain", null, 0.3f, 0.7f);
			DecisionNode umbrella = new DecisionNode();
			umbrella.setName("Umbrella");
			umbrella.appendState("take");
			umbrella.appendState("leave");
			each.net.addNode(umbrella);
			UtilityNode comfort = new UtilityNode();
			comfort.setName("Comfort");
			comfort.getProbabilityFunction().addVariable(comfort);
			each.net.addNode(comfort);
			each.net.addEdge(new Edge(each.net.getNode("Rain"), comfort));
			each.net.addEdge(new Edge(umbrella, comfort));
			float[] utilities = { 20, 100, 0, 120 };
			for (int cell = 0; cell < utilities.length; cell++) {
				comfort.getProbabilityFunction().setValue(cell, utilities[cell]);
			}
			each.compile();
			each.enter("Rain", null, 0.9f, 0.1f);
		}
		assertEquals("0.27 against 0.07", 0.27 / 0.34, plugIn.yes("Rain"), 1e-4);
		assertSame("entered: the chance and the expected utility");
	}

	/** MarkovEngine and others make the class themselves and count on its default. */
	@Test
	public void onlyThePanelChangesTheSetting() {
		assertFalse(new IncrementalJunctionTreeAlgorithm().isToCreateVirtualNode());
		assertTrue(((IncrementalJunctionTreeAlgorithm) plugIn.algorithm).isToCreateVirtualNode());
	}
}
