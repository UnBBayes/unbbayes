package unbbayes.gui.option.extension;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.AbsorptionJunctionTreeAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Findings that can't all be true are refused before absorption changes the network (#4352). Absorbed findings can't be taken
 * back, and before, the nodes that were left showed 0% or numbers that looked normal.
 */
public class AbsorptionContradictingFindingsTest {

	private static final int NODES = 6;
	private static final int NETWORKS = 400;

	private static ProbabilisticNode add(ProbabilisticNetwork network, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, float... table) {
		node.getProbabilityFunction().setValues(table);
	}

	/** A random network with zeros in its tables. The same random numbers give the same network. */
	private static ProbabilisticNetwork random(Random random) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("random");
		for (int i = 0; i < NODES; i++) {
			int states = 2 + random.nextInt(2);
			ProbabilisticNode node = add(network, "X" + i, states);
			for (int j = Math.max(0, i - 2); j < i; j++) {
				if (random.nextInt(3) > 0) {
					network.addEdge(new Edge(network.getNodeAt(j), node));
				}
			}
			PotentialTable table = node.getProbabilityFunction();
			for (int column = 0; column < table.tableSize(); column += states) {
				float[] numbers = new float[states];
				float sum = 0;
				for (int j = 0; j < states; j++) {
					numbers[j] = random.nextInt(3) == 0 ? 0 : .05f + random.nextFloat();
					sum += numbers[j];
				}
				for (int j = 0; j < states; j++) {
					table.setValue(column + j, sum > 0 ? numbers[j] / sum : j == 0 ? 1 : 0);
				}
			}
		}
		return network;
	}

	/** One to three states or <i>not this state</i>, and sometimes a likelihood. */
	private static void enter(ProbabilisticNetwork network, Random random) {
		List<Integer> order = new ArrayList<Integer>();
		for (int i = 0; i < NODES; i++) {
			order.add(i);
		}
		Collections.shuffle(order, random);
		int findings = 1 + random.nextInt(3);
		for (int i = 0; i < findings; i++) {
			ProbabilisticNode node = (ProbabilisticNode) network.getNode("X" + order.get(i));
			node.addFinding(random.nextInt(node.getStatesSize()), random.nextInt(3) == 0);
		}
		if (random.nextInt(3) == 0) {
			ProbabilisticNode node = (ProbabilisticNode) network.getNode("X" + order.get(findings));
			float[] likelihood = new float[node.getStatesSize()];
			likelihood[random.nextInt(likelihood.length)] = 1;
			likelihood[random.nextInt(likelihood.length)] = .5f;
			node.addLikeliHood(likelihood);
		}
	}

	private static IInferenceAlgorithm compile(JunctionTreeOptionPanel panel, ProbabilisticNetwork network) throws Exception {
		panel.getUseSoftEvidenceCheckBox().setSelected(false); // the vectors are likelihoods, not new probabilities
		panel.commitChanges();
		IInferenceAlgorithm algorithm = panel.getInferenceAlgorithm();
		algorithm.setNetwork(network);
		algorithm.run();
		return algorithm;
	}

	/** Names, arcs, findings and tables, also those of the tree. */
	private static String everything(ProbabilisticNetwork network) {
		StringBuilder text = new StringBuilder();
		for (Node node : network.getNodes()) {
			ProbabilisticNode variable = (ProbabilisticNode) node;
			text.append(node.getName()).append(node.getParentNodes()).append(variable.hasEvidence())
					.append(variable.hasEvidence() ? variable.getEvidence() : -1).append(variable.isNegativeFinding())
					.append(java.util.Arrays.toString(variable.getLikelihood()));
			append(text, variable.getProbabilityFunction());
		}
		for (unbbayes.prs.bn.Clique clique : network.getJunctionTree().getCliques()) {
			append(text, clique.getProbabilityFunction());
		}
		return text.toString();
	}

	private static void append(StringBuilder text, PotentialTable table) {
		for (int i = 0; i < table.tableSize(); i++) {
			text.append(' ').append(table.getValue(i));
		}
		text.append('\n');
	}

	/** Absorption refuses exactly what the junction tree refuses, with its message, and then nothing has changed. */
	@Test
	public void sameAnswerAsTheJunctionTree() throws Exception {
		int refused = 0;
		for (int seed = 0; seed < NETWORKS; seed++) {
			ProbabilisticNetwork plain = random(new Random(seed));
			IInferenceAlgorithm tree = compile(new JunctionTreeOptionPanel(), plain);
			enter(plain, new Random(-seed));
			String message = null;
			try {
				tree.propagate();
				JunctionTreeAlgorithm.checkEvidence(tree);
			} catch (ImpossibleEvidenceException e) {
				message = e.getMessage();
			}

			ProbabilisticNetwork network = random(new Random(seed));
			IInferenceAlgorithm absorption = compile(new AutomaticAbsortionJunctionTreeOptionPanel(), network);
			enter(network, new Random(-seed));
			String before = everything(network);
			try {
				absorption.propagate();
				assertEquals("seed " + seed + " has no message", message, null);
				for (Node node : network.getNodes()) {
					for (int i = 0; i < node.getStatesSize(); i++) {
						assertEquals("seed " + seed + ", " + node + " " + i, ((ProbabilisticNode) plain.getNode(node.getName()))
								.getMarginalAt(i), ((ProbabilisticNode) node).getMarginalAt(i), 1e-4);
					}
				}
			} catch (ImpossibleEvidenceException e) {
				refused++;
				assertEquals("seed " + seed, message, e.getMessage());
				assertEquals("seed " + seed, before, everything(network));
			}
		}
		assertTrue("refused: " + refused, refused > 50 && refused < NETWORKS - 50);
	}

	/** After the message, one finding can be changed, and the other is absorbed. */
	@Test
	public void afterTheMessageAFindingCanBeChanged() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("copy");
		ProbabilisticNode a = add(network, "A", 2), b = add(network, "B", 2), c = add(network, "C", 2);
		network.addEdge(new Edge(a, b));
		network.addEdge(new Edge(a, c));
		fill(a, .5f, .5f);
		fill(b, 1, 0, 0, 1);
		fill(c, .7f, .3f, .4f, .6f);
		IInferenceAlgorithm algorithm = compile(new AutomaticAbsortionJunctionTreeOptionPanel(), network);
		a.addFinding(0);
		b.addFinding(1);
		try {
			algorithm.propagate();
			fail("A and B can't be different");
		} catch (ImpossibleEvidenceException e) {
			assertEquals(3, network.getNodeCount());
		}
		b.addFinding(0);
		algorithm.propagate();
		assertEquals("only C is left", 1, network.getNodeCount());
		assertEquals(.7, c.getMarginalAt(0), 1e-6);
	}

	/** Forty findings of 0.001 and 0.002 have a probability far below the smallest float, but they can all be true. */
	@Test
	public void improbableFindingsAreNotRefused() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("improbable");
		ProbabilisticNode cause = add(network, "Cause", 2);
		fill(cause, .5f, .5f);
		for (int i = 0; i < 40; i++) {
			ProbabilisticNode effect = add(network, "E" + i, 2);
			network.addEdge(new Edge(cause, effect));
			if (i % 2 == 0) {
				fill(effect, .001f, .999f, .002f, .998f);
			} else {
				fill(effect, .002f, .998f, .001f, .999f);
			}
		}
		ProbabilisticNode last = add(network, "Last", 2);
		network.addEdge(new Edge(cause, last));
		fill(last, .7f, .3f, .4f, .6f);
		IInferenceAlgorithm algorithm = compile(new AutomaticAbsortionJunctionTreeOptionPanel(), network);
		for (int i = 0; i < 40; i++) {
			((ProbabilisticNode) network.getNode("E" + i)).addFinding(0);
		}
		algorithm.propagate();
		assertEquals("the findings speak for both states alike", .5, cause.getMarginalAt(0), 1e-3);
		assertEquals(.55, last.getMarginalAt(0), 1e-3);
	}

	/** The copy costs time, so there is one only if there is evidence. */
	@Test
	public void noCopyWithoutEvidence() throws Exception {
		final int[] copies = { 0 };
		AbsorptionJunctionTreeAlgorithm algorithm = new AbsorptionJunctionTreeAlgorithm() {
			@Override
			public ProbabilisticNetwork cloneProbabilisticNetwork(ProbabilisticNetwork network) {
				copies[0]++;
				return super.cloneProbabilisticNetwork(network);
			}
		};
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		ProbabilisticNode a = add(network, "A", 2);
		fill(a, .5f, .5f);
		algorithm.setNetwork(network);
		algorithm.run();
		copies[0] = 0;
		algorithm.fitNewProbabilities();
		assertEquals(0, copies[0]);
		a.addFinding(1);
		algorithm.fitNewProbabilities();
		assertEquals(1, copies[0]);
		assertTrue("the finding still waits", a.hasEvidence());
		assertArrayEquals(new float[] { .5f, .5f }, a.getProbabilityFunction().getValues(), 0);
		assertFalse(a.isNegativeFinding());
	}
}
