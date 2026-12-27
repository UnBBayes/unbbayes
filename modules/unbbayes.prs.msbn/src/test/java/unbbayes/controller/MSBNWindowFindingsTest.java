package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/** Findings in several sections of <i>starTrek</i>, with the buttons of the window (#4269, #3093). */
public class MSBNWindowFindingsTest {

	private SingleAgentMSBN msbn;
	private MSBNController controller;
	private final List<String> problems = new ArrayList<String>();

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		msbn = DefaultMSBNIO.newInstance().loadMSBN(new File("examples/msbn/starTrek"));
		onEdt(() -> {
			controller = new MSBNController(msbn) {
				@Override
				void showProblem(String problem) {
					problems.add(problem);
				}
			};
			controller.compile();
			controller.open(section("StarShip0"));
		});
	}

	@After
	public void close() throws Throwable {
		if (controller != null) {
			onEdt(() -> controller.getPanel().dispose());
		}
	}

	private interface Task {
		void run() throws Exception;
	}

	/** Runs it where Swing does, and passes on what it throws. */
	private static void onEdt(Task task) throws Throwable {
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				task.run();
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		if (thrown[0] != null) {
			throw thrown[0];
		}
	}

	private SubNetwork section(String id) {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			if (msbn.getNetAt(i).getId().equals(id)) {
				return msbn.getNetAt(i);
			}
		}
		throw new AssertionError(id);
	}

	/** @return a node of the open section */
	private TreeVariable node(String name) {
		return (TreeVariable) controller.getActive().getSingleEntityNetwork().getNode(name);
	}

	private void find(String name, String state) {
		TreeVariable node = node(name);
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				node.addFinding(i);
				controller.getActive().getNetWindowCompilation().getPropagate().doClick();
				return;
			}
		}
		throw new AssertionError(name + " = " + state);
	}

	private void assertPercent(double expected, String name, String state) {
		TreeVariable node = node(name);
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				assertEquals(name + " = " + state, expected, 100 * node.getMarginalAt(i), 0.006);
				return;
			}
		}
		throw new AssertionError(name + " = " + state);
	}

	/** The table of #4269. */
	@Test
	public void aFindingInASecondSection() throws Throwable {
		onEdt(() -> {
			assertPercent(8.12, "StarShip0_HarmPotential", "True");
			controller.open(section("Zone8"));
			find("Zone8_ZoneEShips", "C2");
			assertPercent(74.69, "Zone8_ZoneNature", "PlanetarySystem");
			controller.open(section("StarShip0"));
			assertPercent(57.45, "StarShip0_HarmPotential", "True");
			find("StarShip0_CloakMode", "True");
			assertPercent(62.00, "StarShip0_HarmPotential", "True");
			controller.open(section("Zone8"));
			assertPercent(70.96, "Zone8_ZoneNature", "PlanetarySystem");
		});
		assertEquals(Arrays.asList(), problems);
	}

	/** The table of #3093: from the section with the finding, and from another one. */
	@Test
	public void resetBeliefsClearsEverySection() throws Throwable {
		for (String from : new String[] {"Zone8", "StarShip0"}) {
			onEdt(() -> {
				controller.open(section("Zone8"));
				assertPercent(80, "Zone8_ZoneNature", "DeepSpace");
				find("Zone8_ZoneEShips", "C2");
				controller.open(section(from));
				controller.getActive().getNetWindowCompilation().getReset().doClick();
				controller.open(section("StarShip0"));
				assertPercent(8.12, "StarShip0_HarmPotential", "True");
				controller.open(section("Zone8"));
				assertPercent(80, "Zone8_ZoneNature", "DeepSpace");
				assertFalse(node("Zone8_ZoneEShips").hasEvidence());
			});
		}
		assertEquals(Arrays.asList(), problems);
	}

	/** Undo goes back in the open section, and the finding of the other one stays. */
	@Test
	public void undoKeepsTheOtherSections() throws Throwable {
		onEdt(() -> {
			controller.open(section("Zone8"));
			find("Zone8_ZoneEShips", "C2");
			controller.open(section("StarShip0"));
			SENController section = controller.getActive().getNetworkController().getSENController();
			find("StarShip0_CloakMode", "True");
			find("StarShip0_CloakMode", "False");
			section.undoEvidence();
			assertPercent(62.00, "StarShip0_HarmPotential", "True");
		});
	}

	/** An algorithm that was chosen in edit mode knows only one section, and new probabilities too. */
	@Test
	public void theOptionsDontChangeTheAlgorithm() throws Throwable {
		onEdt(() -> {
			JunctionTreeAlgorithm other = new JunctionTreeAlgorithm();
			other.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			controller.getActive().getNetworkController().setInferenceAlgorithm(other);
			controller.compile();
			TreeVariable node = node("StarShip0_HarmPotential");
			float[] weights = new float[node.getStatesSize()];
			Arrays.fill(weights, 1);
			node.addLikeliHood(weights);
			controller.getActive().getNetWindowCompilation().getPropagate().doClick();
			assertPercent(8.12, "StarShip0_HarmPotential", "True"); // as new probabilities, the states would be equal
			int nodes = 0;
			for (Node each : section("StarShip0").getNodes()) {
				nodes += section("StarShip0").isEvidenceNode(each) ? 1 : 0;
			}
			assertEquals(1, nodes);
		});
	}

	/** It would be calculated in the open section alone. */
	@Test
	public void aNumberIsntObserved() throws Throwable {
		onEdt(() -> {
			SENController section = controller.getActive().getNetworkController().getSENController();
			section.getAnswer().observe(Collections.singletonMap((ProbabilisticNode) node("StarShip0_HarmPotential"), NumericFinding.value(1)));
			try {
				section.getInferenceAlgorithm().propagate();
				fail("it was calculated");
			} catch (IllegalArgumentException e) {
				assertEquals(MSBNController.text("numberInSection"), e.getMessage());
			}
		});
	}
}
