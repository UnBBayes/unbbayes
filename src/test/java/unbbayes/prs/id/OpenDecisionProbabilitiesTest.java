package unbbayes.prs.id;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The probability of the findings and the chance nodes while a decision is open (#3488): they are what they'd be if its option had been
 * picked at random, each one equally likely, and nobody had said which.
 */
public class OpenDecisionProbabilitiesTest {

	private ProbabilisticNetwork net = new ProbabilisticNetwork("open");
	private JunctionTreeAlgorithm algorithm;

	private <T extends Node> T add(T node, String name, int states, Node... parents) throws Exception {
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		if (node instanceof ProbabilisticNode) {
			table(node).addVariable(node);
		}
		net.addNode(node);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		return node;
	}

	/** @param first the probability of the first of two states, for each combination of the parents; the first parent changes fastest */
	private ProbabilisticNode chance(String name, double[] first, Node... parents) throws Exception {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, 2, parents);
		for (int i = 0; i < first.length; i++) {
			table(node).setValue(2 * i, (float) first[i]);
			table(node).setValue(2 * i + 1, (float) (1 - first[i]));
		}
		return node;
	}

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}

	private void compile() {
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	private void check(double probability, double belief, ProbabilisticNode node) {
		algorithm.propagate();
		assertEquals(probability, net.PET(), 1e-6);
		assertEquals(belief, node.getMarginalAt(0), 1e-6);
		assertEquals(1 - belief, node.getMarginalAt(1), 1e-6);
		algorithm.reset();
	}

	/** The issue's example, where 0.385 came out. */
	@Test
	public void twoFindingsAreNotIndependent() throws Exception {
		DecisionNode d = add(new DecisionNode(), "D", 2);
		ProbabilisticNode x = chance("X", new double[] { .9, .5 }, d);
		ProbabilisticNode y = chance("Y", new double[] { .7, .4 }, d);
		compile();
		x.addFinding(0);
		y.addFinding(0);
		check(.415, 1, x);
	}

	/** The Research lead's example. */
	@Test
	public void anOptionCountsAsMuchAsItMakesTheFindingsProbable() throws Exception {
		DecisionNode d = add(new DecisionNode(), "D", 2);
		ProbabilisticNode a = chance("A", new double[] { .5 });
		ProbabilisticNode x = chance("X", new double[] { .9, .3, .2, .2 }, a, d);
		ProbabilisticNode y = chance("Y", new double[] { .7, .4 }, d);
		compile();
		check(1, .5, a);
		x.addFinding(0);
		check(.4, .6875, a);
		x.addFinding(0);
		y.addFinding(0);
		check(.25, .71, a);
		x.addFinding(0);
		d.addFinding(0);
		check(.6, .75, a);
		x.addFinding(0);
		d.addFinding(1);
		check(.2, .5, a);
	}

	/** #3490's example: a reaction that only the drug can cause. The reaction showed 50%, and with three options 33%. */
	@Test
	public void anImpossibleOptionCountsZero() throws Exception {
		for (int options = 2; options <= 3; options++) {
			net = new ProbabilisticNetwork("drug");
			DecisionNode drug = add(new DecisionNode(), "Drug", options);
			ProbabilisticNode sick = chance("Sick", new double[] { .5 });
			ProbabilisticNode reaction = chance("Reaction", options == 2 ? new double[] { .1, 0 } : new double[] { .1, 0, 0 }, drug);
			add(new UtilityNode(), "U", 0, drug, sick);
			compile();
			reaction.addFinding(0);
			check(.1 / options, 1, reaction);
			reaction.addFinding(0);
			check(.1 / options, .5, sick);
		}
	}

	/** The findings are 0.01^100 under the second option, which no float can hold, but its expected utility is still 3.4. */
	@Test
	public void anOptionThatIsVeryImprobableKeepsItsExpectedUtility() throws Exception {
		DecisionNode d = add(new DecisionNode(), "D", 2);
		ProbabilisticNode q = chance("Q", new double[] { .3 });
		UtilityNode u = add(new UtilityNode(), "U", 0, d, q);
		for (int i = 0; i < 4; i++) {
			((PotentialTable) u.getProbabilityFunction()).setValue(i, i + 1); // d changes fastest
		}
		List<ProbabilisticNode> findings = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < 100; i++) {
			findings.add(chance("X" + i, new double[] { .9, .01 }, d));
		}
		compile();
		for (ProbabilisticNode finding : findings) {
			finding.addFinding(0);
		}
		algorithm.propagate();
		assertEquals(2.4, d.getMarginalAt(0), 1e-5);
		assertEquals(3.4, d.getMarginalAt(1), 1e-5);
		assertEquals(Math.log(.5) + 100 * Math.log(.9), net.getJunctionTree().getLogN(), 1e-4);
	}

	/** Against the sum over all combinations: one or two open decisions, a made one, findings and likelihoods, with zeros in the tables. */
	@Test
	public void randomNetworks() throws Exception {
		int checked = 0;
		int impossible = 0;
		for (int run = 0; run < 1500; run++) {
			Random random = new Random(run);
			net = new ProbabilisticNetwork("random");
			List<Node> nodes = new ArrayList<Node>();
			for (int i = 0; i < 6; i++) {
				List<Node> parents = new ArrayList<Node>();
				for (Node node : nodes) {
					if (random.nextInt(5) < 2) {
						parents.add(node);
					}
				}
				boolean isDecision = i == 1 || i == 3 && run % 3 > 0;
				if (isDecision && i == 3) {
					parents.remove(nodes.get(1)); // the order of the decisions needs an arc
					parents.add(nodes.get(1));
				}
				Node node = add(isDecision ? new DecisionNode() : new ProbabilisticNode(), "N" + i, 2 + random.nextInt(2),
						parents.toArray(new Node[0]));
				for (int c = 0; !isDecision && c < table(node).tableSize(); c += node.getStatesSize()) {
					double sum = 0;
					double[] row = new double[node.getStatesSize()];
					for (int s = 0; s < row.length; s++) {
						row[s] = random.nextInt(4) == 0 ? 0 : random.nextDouble();
						sum += row[s];
					}
					for (int s = 0; s < row.length; s++) {
						table(node).setValue(c + s, (float) (sum == 0 ? 1. / row.length : row[s] / sum));
					}
				}
				nodes.add(node);
			}
			add(new UtilityNode(), "U", 0, nodes.get(1), nodes.get(5));
			compile();

			double[][] finding = new double[6][];
			int combinations = 1;
			for (int i = 0; i < 6; i++) {
				Node node = nodes.get(i);
				finding[i] = new double[node.getStatesSize()];
				boolean isDecision = node instanceof DecisionNode;
				int kind = random.nextInt(4);
				int state = random.nextInt(node.getStatesSize());
				float[] likelihood = new float[node.getStatesSize()];
				for (int s = 0; s < likelihood.length; s++) {
					likelihood[s] = kind == 0 ? s == state ? 1 : 0 : kind == 1 && !isDecision ? (s + 1f) / likelihood.length : 1;
					finding[i][s] = likelihood[s];
				}
				if (kind == 0 && isDecision) {
					((DecisionNode) node).addFinding(state);
				} else if (kind == 0) {
					((ProbabilisticNode) node).addFinding(state);
				} else if (isDecision) {
					combinations *= node.getStatesSize();
				} else if (kind == 1) {
					((ProbabilisticNode) node).addLikeliHood(likelihood);
				}
			}
			double[][] sums = new double[6][3];
			double all = addUp(nodes, finding, 0, new int[6], sums) / combinations;
			if (all == 0) {
				impossible++;
				try {
					algorithm.propagate();
				} catch (RuntimeException e) {
					continue;
				}
				assertEquals("run " + run, 0, net.PET(), 0);
				continue;
			}
			algorithm.propagate();
			assertEquals("run " + run, 1, net.PET() / all, 1e-4);
			for (int i = 0; i < 6; i++) {
				for (int s = 0; nodes.get(i) instanceof ProbabilisticNode && s < finding[i].length; s++) {
					assertEquals("run " + run + ", " + nodes.get(i) + " = " + s, sums[i][s] / combinations / all,
							((ProbabilisticNode) nodes.get(i)).getMarginalAt(s), 1e-5);
					checked++;
				}
			}
		}
		assertTrue(checked + " numbers, " + impossible + " impossible", checked > 10000 && impossible > 50);
	}

	/** Adds up the product of all tables and findings, and for each state the part that has it. */
	private static double addUp(List<Node> nodes, double[][] finding, int i, int[] state, double[][] sums) {
		if (i == nodes.size()) {
			double product = 1;
			for (int n = 0; n < i; n++) {
				product *= finding[n][state[n]];
				if (nodes.get(n) instanceof ProbabilisticNode) {
					PotentialTable table = table(nodes.get(n));
					int[] cell = new int[table.getVariablesSize()];
					for (int v = 0; v < cell.length; v++) {
						cell[v] = state[nodes.indexOf(table.getVariableAt(v))];
					}
					product *= table.getValue(cell);
				}
			}
			for (int n = 0; n < i; n++) {
				sums[n][state[n]] += product;
			}
			return product;
		}
		double sum = 0;
		for (state[i] = 0; state[i] < nodes.get(i).getStatesSize(); state[i]++) {
			sum += addUp(nodes, finding, i + 1, state, sums);
		}
		return sum;
	}
}
