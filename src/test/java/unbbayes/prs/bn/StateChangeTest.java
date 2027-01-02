package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * What the tables of the children keep when a node gets or loses a state or an option (#4015): each column that still exists keeps its
 * numbers exactly, and the columns of a new state get the average of the others for the same states of the other parents.
 */
public class StateChangeTest {

	/** Each kind of node and child, with the node as the first, the middle and the last of three parents, and one and two states away. */
	@Test
	public void theOtherColumnsKeepTheirNumbers() throws Exception {
		for (boolean decision : new boolean[] { false, true }) {
			for (boolean utility : new boolean[] { false, true }) {
				for (int place = 0; place < 3; place++) {
					for (int change : new int[] { -2, -1, 1, 2 }) {
						check(decision, utility, place, change);
					}
				}
			}
		}
	}

	private static void check(boolean decision, boolean utility, int place, int change) throws Exception {
		String what = "decision " + decision + ", utility " + utility + ", place " + place + ", change " + change;
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		Node changed = add(net, decision ? new DecisionNode() : new ProbabilisticNode(), "Changed", 3);
		Node[] parents = { add(net, new ProbabilisticNode(), "P0", 2), add(net, new ProbabilisticNode(), "P1", 4), null };
		parents[2] = parents[1];
		if (place < 2) {
			System.arraycopy(parents, place, parents, place + 1, 2 - place);
		}
		parents[place] = changed;
		Node child = add(net, utility ? new UtilityNode() : new ProbabilisticNode(), "Child", 2);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
		PotentialTable table = table(child);
		int rows = utility ? 1 : 2;
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, number(table.getMultidimensionalCoord(cell), utility));
		}

		for (int i = 0; i < Math.abs(change); i++) {
			if (change > 0) {
				changed.appendState("new" + i);
			} else {
				changed.removeLastState();
			}
		}

		assertEquals(what, 3 + change, changed.getStatesSize());
		assertEquals(what, rows * 2 * 4 * (3 + change), table.tableSize());
		assertEquals(what, Arrays.asList(child, parents[0], parents[1], parents[2]), table.cloneVariables());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] states = table.getMultidimensionalCoord(cell);
			if (states[place + 1] < 3) {
				assertEquals(what, number(states, utility), table.getValue(cell), 0f);
			} else {
				float sum = 0;
				for (states[place + 1] = 0; states[place + 1] < 3; states[place + 1]++) {
					sum += number(states, utility);
				}
				assertEquals(what, sum / 3, table.getValue(cell), 1e-5f);
			}
		}
	}

	/**
	 * After {@code removeStates()} and new states the table of a child has the right size, wherever the node stands among the parents,
	 * and nothing is left to average: a chance child is uniform and a payoff 0 (#4019).
	 */
	@Test
	public void newStatesAfterAllAreRemoved() throws Exception {
		for (boolean decision : new boolean[] { false, true }) {
			for (boolean utility : new boolean[] { false, true }) {
				for (int place = 0; place < 3; place++) {
					checkAllRemoved(decision, utility, place);
				}
			}
		}
	}

	private static void checkAllRemoved(boolean decision, boolean utility, int place) throws Exception {
		String what = "decision " + decision + ", utility " + utility + ", place " + place;
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		Node changed = add(net, decision ? new DecisionNode() : new ProbabilisticNode(), "Changed", 3);
		Node[] parents = { add(net, new ProbabilisticNode(), "P0", 2), add(net, new ProbabilisticNode(), "P1", 4), null };
		parents[2] = parents[1];
		if (place < 2) {
			System.arraycopy(parents, place, parents, place + 1, 2 - place);
		}
		parents[place] = changed;
		Node child = add(net, utility ? new UtilityNode() : new ProbabilisticNode(), "Child", 2);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
		int cells = (utility ? 1 : 2) * 2 * 4;
		float value = utility ? 0f : 0.5f;

		changed.removeStates();
		changed.appendState("new0");
		assertUniform(what, child, cells, value);
		changed.appendState("new1");
		assertUniform(what, child, cells * 2, value);
		assertEquals(what, Arrays.asList(child, parents[0], parents[1], parents[2]), table(child).cloneVariables());
	}

	/** Two parents without states at once, which leaves the child's table empty until both have one again (#4019). */
	@Test
	public void twoParentsLoseAllStates() throws Exception {
		for (boolean firstBack : new boolean[] { false, true }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("N");
			Node a = add(net, new ProbabilisticNode(), "A", 3);
			Node b = add(net, new ProbabilisticNode(), "B", 2);
			Node child = add(net, new ProbabilisticNode(), "Child", 2);
			net.addEdge(new Edge(a, child));
			net.addEdge(new Edge(b, child));

			a.removeStates();
			b.removeStates();
			(firstBack ? a : b).appendState("x");
			assertEquals(0, table(child).tableSize());
			(firstBack ? b : a).appendState("y");
			assertUniform("first back " + firstBack, child, 2, 0.5f);
		}
	}

	private static void assertUniform(String what, Node child, int size, float value) {
		PotentialTable table = table(child);
		assertEquals(what, size, table.tableSize());
		for (int cell = 0; cell < size; cell++) {
			assertEquals(what, value, table.getValue(cell), 0f);
		}
	}

	/** Another number for each column,which a chance node's two rows share out. */
	private static float number(int[] states, boolean utility) {
		float number = 1 + states[1] + 5 * states[2] + 25 * states[3];
		return utility ? number - 40 : states[0] == 0 ? number / 200 : 1 - number / 200;
	}

	/** A child without a table is left alone, and the child after it gets the right one. It used to end in an exception. */
	@Test
	public void aChildWithoutATableComesFirst() throws Exception {
		for (Node first : new Node[] { new DecisionNode(), new ContinuousNode() }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("N");
			Node changed = add(net, new ProbabilisticNode(), "Changed", 2);
			first.setName("First");
			net.addNode(first);
			Node child = add(net, new ProbabilisticNode(), "Child", 2);
			net.addEdge(new Edge(changed, first));
			net.addEdge(new Edge(changed, child));
			set(table(child), 0.9f, 0.1f, 0.3f, 0.7f);
			changed.appendState("new");
			assertNumbers(table(child), 0.9f, 0.1f, 0.3f, 0.7f, 0.6f, 0.4f);
			changed.removeLastState();
			changed.removeLastState();
			assertNumbers(table(child), 0.9f, 0.1f);
		}
	}

	/** Evidence on the decision doesn't take part: it isn't a part of the network's numbers. */
	@Test
	public void aDecisionThatIsMadeKeepsAllColumns() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		DecisionNode decision = (DecisionNode) add(net, new DecisionNode(), "D", 2);
		Node child = add(net, new ProbabilisticNode(), "Child", 2);
		Node payoff = add(net, new UtilityNode(), "U", 1);
		net.addEdge(new Edge(decision, child));
		net.addEdge(new Edge(decision, payoff));
		set(table(child), 0.9f, 0.1f, 0.3f, 0.7f);
		set(table(payoff), 10, -30);
		decision.initMarginalList();
		decision.addFinding(1);
		decision.appendState("new");
		assertNumbers(table(child), 0.9f, 0.1f, 0.3f, 0.7f, 0.6f, 0.4f);
		assertNumbers(table(payoff), 10, -30, -10);
	}

	/** All states away and new ones: there is nothing to keep, so a chance child is uniform and a payoff 0. */
	@Test
	public void aNodeThatStartsAgain() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		ProbabilisticNode changed = (ProbabilisticNode) add(net, new ProbabilisticNode(), "Changed", 2);
		Node child = add(net, new ProbabilisticNode(), "Child", 2);
		Node payoff = add(net, new UtilityNode(), "U", 1);
		net.addEdge(new Edge(changed, child));
		net.addEdge(new Edge(changed, payoff));
		set(table(child), 0.9f, 0.1f, 0.3f, 0.7f);
		set(table(payoff), 10, -30);
		changed.removeStates();
		changed.appendState("a");
		changed.appendState("b");
		assertNumbers(table(child), 0.5f, 0.5f, 0.5f, 0.5f);
		assertNumbers(table(payoff), 0, 0);
	}

	/** A table that would get too large is refused before anything is taken apart. */
	@Test
	public void aTableThatWouldBeTooLargeChangesNothing() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		ProbabilisticNode changed = (ProbabilisticNode) add(net, new ProbabilisticNode(), "Changed", 1);
		int[] cells = { 2 };
		ProbabilisticNode child = new ProbabilisticNode() {
			private static final long serialVersionUID = 1L;
			private final PotentialTable large = new ProbabilisticTable() {
				private static final long serialVersionUID = 1L;

				@Override
				public int tableSize() {
					return cells[0];
				}
			};

			@Override
			public PotentialTable getProbabilityFunction() {
				return large;
			}
		};
		add(net, child, "Child", 2);
		net.addEdge(new Edge(changed, child));
		cells[0] = 1 << 30;
		String refused = "";
		try {
			changed.appendState("new");
		} catch (TableTooLargeException e) {
			refused = e.toString();
		}
		assertTrue(refused, refused.contains("TableTooLarge"));
		assertEquals(1, changed.getStatesSize());
		assertEquals(1, table(changed).tableSize());
		assertEquals(2, child.getProbabilityFunction().getVariablesSize());
	}

	private static Node add(ProbabilisticNetwork net, Node node, String name, int states) {
		node.setName(name);
		for (int i = node.getStatesSize(); i < states; i++) {
			node.appendState("s" + i);
		}
		if (node instanceof IRandomVariable) {
			table(node).addVariable(node);
		}
		net.addNode(node);
		return node;
	}

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}

	private static void set(PotentialTable table, float... numbers) {
		assertEquals(numbers.length, table.tableSize());
		for (int i = 0; i < numbers.length; i++) {
			table.setValue(i, numbers[i]);
		}
	}

	private static void assertNumbers(PotentialTable table, float... numbers) {
		assertEquals(numbers.length, table.tableSize());
		for (int i = 0; i < numbers.length; i++) {
			assertEquals("cell " + i, numbers[i], table.getValue(i), 1e-6f);
		}
	}
}
