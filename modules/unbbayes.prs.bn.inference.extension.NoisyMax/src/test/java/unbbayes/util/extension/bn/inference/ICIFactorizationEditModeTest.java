package unbbayes.util.extension.bn.inference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;

/**
 * <i>Junction Tree with ICI</i> takes Noisy-MAX tables apart to calculate, and puts them back in edit mode. These tests
 * check that edit mode always shows what the user entered (#4359), and that only a real Noisy-MAX table is taken apart
 * (#4360).
 */
public class ICIFactorizationEditModeTest {

	private static final int FEVER = 3;

	/** Cold, Flu and Malaria with their probabilities, and Fever as their Noisy-MAX: the plug-in's Fever.net. */
	private static ProbabilisticNetwork fever(float cold, float flu, float malaria) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("Fever");
		float[] prior = { cold, flu, malaria };
		String[] names = { "Cold", "Flu", "Malaria", "Fever" };
		for (int i = 0; i < names.length; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(names[i]);
			node.appendState("no");
			node.appendState("yes");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			if (i < FEVER) {
				node.getProbabilityFunction().setValue(0, 1 - prior[i]);
				node.getProbabilityFunction().setValue(1, prior[i]);
			}
		}
		for (int i = 0; i < FEVER; i++) {
			net.addEdge(new Edge(net.getNodeAt(i), net.getNodeAt(FEVER)));
		}
		noisyMax(table(net, "Fever"), .5f, .5f, .5f);
		return net;
	}

	private static PotentialTable table(ProbabilisticNetwork net, String node) {
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction();
	}

	/** Fills the table with Noisy-MAX, as the tab <i>Noisy Min/Max/XOR/Add</i> does: a number for each cause alone. */
	private static void noisyMax(PotentialTable table, float... alone) {
		int[] cell = new int[table.getVariablesSize()];
		for (int i = 0; i < alone.length; i++) {
			cell[i + 1] = 1;
			cell[0] = 0;
			table.setValue(cell, 1 - alone[i]);
			cell[0] = 1;
			table.setValue(cell, alone[i]);
			cell[i + 1] = 0;
		}
		new SimpleICICPTConverter(Distribution.NOISY_MAX).forceCPTToIndependenceCausalInfluence(table);
	}

	private static void setFeverWithoutCause(ProbabilisticNetwork net, float probability) {
		table(net, "Fever").setValue(0, 1 - probability);
		table(net, "Fever").setValue(1, probability);
	}

	private static float yes(ProbabilisticNetwork net, String node) {
		return ((ProbabilisticNode) net.getNode(node)).getMarginalAt(1);
	}

	/** The algorithm of the program, and the same one with the plug-in's other class that takes tables apart. */
	private static List<ICIFactorizationJunctionTreeAlgorithm> algorithms() {
		ICIFactorizationJunctionTreeAlgorithm other = new ICIFactorizationJunctionTreeAlgorithm();
		other.setFactorizationHandlerList(new ArrayList<ICINodeFactorizationHandler>(
				Collections.singletonList(new SimpleICITemporalFactorizationHandler())));
		return Arrays.asList(new ICIFactorizationJunctionTreeAlgorithm(), other);
	}

	/** Nodes, parents in their order, and tables, as text. */
	private static String entered(ProbabilisticNetwork net) {
		StringBuilder text = new StringBuilder();
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			text.append(node.getName()).append(" <-");
			for (INode parent : node.getParentNodes()) {
				text.append(' ').append(parent.getName());
			}
			text.append(" | table of");
			for (int i = 0; i < table.getVariablesSize(); i++) {
				text.append(' ').append(table.getVariableAt(i).getName());
			}
			for (int i = 0; i < table.tableSize(); i++) {
				text.append(' ').append(table.getValue(i));
			}
			text.append('\n');
		}
		return text.toString();
	}

	/** The window's way back to editing (#54), also a second time. */
	@Test
	public void returnToEditingPutsTheNetworkBack() throws Exception {
		for (ICIFactorizationJunctionTreeAlgorithm algorithm : algorithms()) {
			ProbabilisticNetwork net = fever(.3f, .1f, .01f);
			String entered = entered(net);
			algorithm.setNetwork(net);
			algorithm.run();
			assertTrue("the table must be taken apart", net.getNodeCount() > 4);
			algorithm.returnToEditing();
			assertEquals(entered, entered(net));
			algorithm.returnToEditing();
			assertEquals(entered, entered(net));
		}
	}

	/** A compile that fails after any number of new nodes leaves nothing of them behind (#54). */
	@Test
	public void aCompileThatFailsHalfwayIsUndone() throws Exception {
		for (int allowed = 0; allowed < 4; allowed++) { // three leak nodes and one divorcing node
			final int made = allowed;
			NoisyMaxTemporalFactorizationHandler failing = new NoisyMaxTemporalFactorizationHandler() {
				private int nodes = 0;
				@Override
				protected ProbabilisticNode addNewNodeToNet(String name, Double x, Double y, ProbabilisticNode main,
						ProbabilisticNetwork network) {
					if (nodes++ == made) {
						throw new IllegalStateException("stop here");
					}
					return super.addNewNodeToNet(name, x, y, main, network);
				}
			};
			ICIFactorizationJunctionTreeAlgorithm algorithm = new ICIFactorizationJunctionTreeAlgorithm();
			algorithm.setFactorizationHandlerList(new ArrayList<ICINodeFactorizationHandler>(
					Collections.singletonList(failing)));
			ProbabilisticNetwork net = fever(.3f, .1f, .01f);
			String entered = entered(net);
			algorithm.setNetwork(net);
			try {
				algorithm.run();
				fail("the compile must fail after " + made + " nodes");
			} catch (IllegalStateException expected) {
				assertEquals("stop here", expected.getMessage());
			}
			algorithm.returnToEditing();
			assertEquals("after " + made + " nodes", entered, entered(net));
		}
	}

	/** The first example of #4359. */
	@Test
	public void aChangedTableStaysChanged() throws Exception {
		for (ICIFactorizationJunctionTreeAlgorithm algorithm : algorithms()) {
			ProbabilisticNetwork net = fever(.3f, .1f, .01f);
			noisyMax(table(net, "Fever"), .4f, .8f, .9f);
			algorithm.setNetwork(net);
			algorithm.run();
			assertEquals(.1977f, yes(net, "Fever"), 1e-4f);
			assertTrue("the table must be taken apart", net.getNodeCount() > 4);
			algorithm.defactorize();

			setFeverWithoutCause(net, .2f);
			String entered = entered(net);
			for (int i = 0; i < 3; i++) {
				algorithm.run();
				assertEquals(.3224f, yes(net, "Fever"), 1e-4f);
				algorithm.defactorize();
				assertEquals(entered, entered(net));
			}
		}
	}

	/** The second example of #4359. */
	@Test
	public void aRemovedArcStaysRemoved() throws Exception {
		for (ICIFactorizationJunctionTreeAlgorithm algorithm : algorithms()) {
			ProbabilisticNetwork net = fever(.3f, .1f, .01f);
			noisyMax(table(net, "Fever"), .4f, .8f, .9f);
			algorithm.setNetwork(net);
			algorithm.run();
			algorithm.defactorize();

			net.removeEdge(net.getEdge(net.getNode("Malaria"), net.getNode("Fever")));
			String entered = entered(net);
			for (int i = 0; i < 3; i++) {
				algorithm.run();
				algorithm.defactorize();
				assertEquals(entered, entered(net));
			}
			assertEquals(2, net.getNode("Fever").getParentNodes().size());
		}
	}

	/** Random changes between compiles, each with the numbers of the junction tree. */
	@Test
	public void seriesOfChangesStay() throws Exception {
		Random random = new Random(4359);
		int takenApart = 0;
		for (int round = 0; round < 60; round++) {
			ProbabilisticNetwork net = fever(random.nextFloat(), random.nextFloat(), random.nextFloat());
			ProbabilisticNetwork plain = fever(0, 0, 0);
			ICIFactorizationJunctionTreeAlgorithm algorithm = algorithms().get(round % 2);
			algorithm.setNetwork(net);
			for (int change = 0; change < 6; change++) {
				PotentialTable table = table(net, "Fever");
				Node cause = net.getNodeAt(random.nextInt(FEVER));
				Edge edge = net.getEdge(cause, net.getNode("Fever"));
				int kind = random.nextInt(4);
				if (kind == 0 && edge != null) {
					net.removeEdge(edge);
				} else if (kind == 1 && edge == null) {
					net.addEdge(new Edge(cause, net.getNode("Fever")));
				} else if (kind == 2) {
					for (int i = 0; i < table.tableSize(); i += 2) {
						float value = random.nextFloat();
						table.setValue(i, 1 - value);
						table.setValue(i + 1, value);
					}
				} else if (table.getVariablesSize() > 1) {
					float[] alone = new float[table.getVariablesSize() - 1];
					for (int i = 0; i < alone.length; i++) {
						alone[i] = random.nextFloat();
					}
					noisyMax(table, alone);
				}
				String entered = entered(net);

				// the same network for the junction tree
				Node fever = plain.getNode("Fever");
				for (INode parent : new ArrayList<INode>(fever.getParentNodes())) {
					plain.removeEdge(plain.getEdge((Node) parent, fever));
				}
				for (int i = 1; i < table.getVariablesSize(); i++) {
					plain.addEdge(new Edge(plain.getNode(table.getVariableAt(i).getName()), fever));
				}
				for (Node node : plain.getNodes()) {
					table(plain, node.getName()).setValues(table(net, node.getName()).getValues());
				}
				new JunctionTreeAlgorithm(plain).run();

				algorithm.run();
				if (net.getNodeCount() > 4) {
					takenApart++;
				}
				assertEquals("round " + round + ", change " + change, yes(plain, "Fever"), yes(net, "Fever"), 1e-5f);
				algorithm.defactorize();
				assertEquals("round " + round + ", change " + change, entered, entered(net));
			}
		}
		assertTrue("tables taken apart: " + takenApart, takenApart > 50);
	}

	/** The example of #4360: a fever without any cause has the probability 0.00003. */
	@Test
	public void rareEventsAreRight() throws Exception {
		ProbabilisticNetwork net = fever(.0001f, .0001f, .0001f);
		noisyMax(table(net, "Fever"), .4f, .8f, .9f);
		setFeverWithoutCause(net, .00003f);
		ICIFactorizationJunctionTreeAlgorithm algorithm = new ICIFactorizationJunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		assertEquals(.000240f, yes(net, "Fever"), 1e-6f);
		((ProbabilisticNode) net.getNode("Fever")).addFinding(1);
		algorithm.propagate();
		assertEquals(.3750f, yes(net, "Malaria"), 1e-3f);
		assertEquals(.3334f, yes(net, "Flu"), 1e-3f);
		assertEquals(.1667f, yes(net, "Cold"), 1e-3f);
	}

	/** No cause alone gives a fever, only Cold and Flu together do, rarely. Noisy-MAX would say never. */
	@Test
	public void aRareEffectOfTwoCausesTogetherIsRight() throws Exception {
		ProbabilisticNetwork net = fever(.5f, .5f, .5f);
		noisyMax(table(net, "Fever"), 0, 0, 0);
		for (int malaria = 0; malaria < 2; malaria++) {
			table(net, "Fever").setValue(new int[] { 0, 1, 1, malaria }, 1 - .00004f);
			table(net, "Fever").setValue(new int[] { 1, 1, 1, malaria }, .00004f);
		}
		ICIFactorizationJunctionTreeAlgorithm algorithm = new ICIFactorizationJunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		assertEquals(.00001f, yes(net, "Fever"), 1e-7f);
	}

	/** The column "no cause" counts once for each parent, so not even a large margin lets it differ. */
	@Test
	public void theColumnWithoutCauseMustBeExact() throws Exception {
		PotentialTable table = table(fever(.3f, .1f, .01f), "Fever");
		noisyMax(table, .4f, .8f, .9f);
		NoisyMaxCPTConverter checker = new NoisyMaxCPTConverter();
		checker.setProbErrorMargin(.01f);
		assertTrue(checker.isICI(table));
		table.setValue(0, 1 - 1e-6f);
		table.setValue(1, 1e-6f);
		assertFalse(checker.isICI(table));
	}

	/** The tables that the plug-in fills are recognized, and also those calculated with <code>double</code>. */
	@Test
	public void noisyMaxTablesAreRecognized() throws Exception {
		Random random = new Random(4360);
		NoisyMaxCPTConverter checker = new NoisyMaxCPTConverter();
		for (int round = 0; round < 200; round++) {
			int causes = 3 + round % 6;
			PotentialTable table = new ProbabilisticNode().getProbabilityFunction();
			for (int i = 0; i <= causes; i++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("X" + i);
				node.appendState("no");
				node.appendState("yes");
				table.addVariable(node);
			}
			float[] alone = new float[causes];
			for (int i = 0; i < causes; i++) {
				alone[i] = (float) (random.nextDouble() * Math.pow(10, -random.nextInt(6)));
			}
			noisyMax(table, alone);
			assertTrue("round " + round, checker.isICI(table));

			for (int column = 1; column < table.tableSize() / 2; column++) {
				double no = 1;
				for (int i = 0; i < causes; i++) {
					no *= (column >> i & 1) == 1 ? 1 - (double) alone[i] : 1;
				}
				table.setValue(2 * column, (float) no);
				table.setValue(2 * column + 1, (float) (1 - no));
			}
			assertTrue("round " + round + ", calculated with double", checker.isICI(table));
		}
	}

	/** The option has a name and an explanation in both languages. */
	@Test
	public void theOptionIsExplained() {
		for (java.util.ListResourceBundle texts : Arrays.asList(new NoisyMaxResources(), new NoisyMaxResources_pt())) {
			assertTrue(texts.getString("errorMarginLabel").contains("Noisy-MAX (\u03b5)"));
			assertFalse(texts.getString("errorMarginToolTip").isEmpty());
		}
		TemporalFactorizationInferenceAlgorithmOptionPanel panel = new TemporalFactorizationInferenceAlgorithmOptionPanel();
		assertEquals(NoisyMaxTexts.get("errorMarginLabel"), panel.getLabel().getText());
		assertEquals(NoisyMaxTexts.get("errorMarginToolTip"), panel.getTextField().getToolTipText());
	}
}
