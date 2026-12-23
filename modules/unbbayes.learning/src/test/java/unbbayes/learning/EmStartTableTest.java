package unbbayes.learning;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The table EM starts from (#2719): {@link LearningToolkit#startTable(Node, ProbabilisticNode)} matches the cells of
 * the node's table to EM's copy by variable name, whatever the order of the variables. Before the fix a different order
 * gave a uniform table, so a node without data was a fair coin during EM and its children were learned wrong.
 */
public class EmStartTableTest {

	private static ProbabilisticNode node(String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int s = 0; s < states; s++) {
			node.appendState("s" + s);
		}
		return node;
	}

	/** A table of {@code owner} over itself, then the parents in this order, every cell a different value. */
	private static ProbabilisticNode withTable(ProbabilisticNode owner, Node... variables) {
		PotentialTable table = owner.getProbabilityFunction();
		table.addVariable(owner);
		for (Node variable : variables) {
			table.addVariable(variable);
		}
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, cell + 1);
		}
		return owner;
	}

	/** The cell of {@code table} for these states, given by variable name. */
	private static float valueAt(PotentialTable table, Map<String, Integer> states) {
		int[] coord = new int[table.getVariablesSize()];
		for (int v = 0; v < coord.length; v++) {
			coord[v] = states.get(table.getVariableAt(v).getName());
		}
		return table.getValue(table.getLinearCoord(coord));
	}

	/** Every cell of the copy equals the original's cell for the same states of the same variables. */
	private static void assertSameCellsByName(PotentialTable original, PotentialTable copy) {
		assertEquals(original.tableSize(), copy.tableSize());
		for (int cell = 0; cell < copy.tableSize(); cell++) {
			int[] coord = copy.getMultidimensionalCoord(cell);
			Map<String, Integer> states = new HashMap<String, Integer>();
			for (int v = 0; v < coord.length; v++) {
				states.put(copy.getVariableAt(v).getName(), coord[v]);
			}
			assertEquals("cell " + cell + " " + states, valueAt(original, states), copy.getValue(cell), 0f);
		}
	}

	private static void assertUniform(PotentialTable table, int states) {
		for (int cell = 0; cell < table.tableSize(); cell++) {
			assertEquals("cell " + cell, 1f / states, table.getValue(cell), 0f);
		}
	}

	@Test
	public void reversedParentsAreMatchedByName() {
		// the order a .net file gives: the table holds the parents in the reverse of the copy's order
		ProbabilisticNode a = node("A", 3), b = node("B", 2), c = node("C", 4);
		ProbabilisticNode x = withTable(node("X", 2), c, b, a);
		ProbabilisticNode copy = withTable(node("X", 2), node("A", 3), node("B", 2), node("C", 4));
		LearningToolkit.startTable(x, copy);
		assertSameCellsByName(x.getProbabilityFunction(), copy.getProbabilityFunction());
	}

	@Test
	public void aPermutationOfTheParentsIsMatchedByName() {
		// not a reversal: B, C, A against A, B, C, with 3, 2 and 4 states so a wrong stride shows
		ProbabilisticNode a = node("A", 3), b = node("B", 2), c = node("C", 4);
		ProbabilisticNode x = withTable(node("X", 2), b, c, a);
		ProbabilisticNode copy = withTable(node("X", 2), node("A", 3), node("B", 2), node("C", 4));
		LearningToolkit.startTable(x, copy);
		assertSameCellsByName(x.getProbabilityFunction(), copy.getProbabilityFunction());
	}

	@Test
	public void theSameOrderIsCopiedCellByCell() {
		ProbabilisticNode a = node("A", 3), b = node("B", 2);
		ProbabilisticNode x = withTable(node("X", 2), a, b);
		ProbabilisticNode copy = withTable(node("X", 2), node("A", 3), node("B", 2));
		LearningToolkit.startTable(x, copy);
		for (int cell = 0; cell < copy.getProbabilityFunction().tableSize(); cell++) {
			assertEquals(cell + 1, copy.getProbabilityFunction().getValue(cell), 0f);
		}
	}

	@Test
	public void otherVariablesGiveAUniformStart() {
		ProbabilisticNode a = node("A", 2), b = node("B", 2);
		ProbabilisticNode x = withTable(node("X", 2), a, b);
		ProbabilisticNode copy = withTable(node("X", 2), node("A", 2), node("D", 2));
		LearningToolkit.startTable(x, copy);
		assertUniform(copy.getProbabilityFunction(), 2);
	}

	@Test
	public void aVariableWithOtherStatesGivesAUniformStart() {
		ProbabilisticNode a = node("A", 2), b = node("B", 3);
		ProbabilisticNode x = withTable(node("X", 2), a, b);
		// same names and the same table size (2 x 2 x 3 = 2 x 3 x 2), but B has 2 states and A 3
		ProbabilisticNode copy = withTable(node("X", 2), node("B", 2), node("A", 3));
		LearningToolkit.startTable(x, copy);
		assertUniform(copy.getProbabilityFunction(), 2);
	}

	/**
	 * The fault itself: a deterministic OR without data, whose table lists its parents in another order than
	 * {@link Node#getParents()}. Its child must be learned as if OR were a complete column of the data.
	 */
	@Test
	public void aHiddenDeterministicNodeKeepsItsTableDuringEm() throws Exception {
		// rows of A, B, C, with C noisily following OR = A or B; OR itself is not in the data
		List<int[]> rows = new ArrayList<int[]>();
		int[][] kinds = { { 0, 0, 0 }, { 0, 0, 1 }, { 0, 1, 0 }, { 0, 1, 1 }, { 1, 0, 0 }, { 1, 0, 1 }, { 1, 1, 0 },
				{ 1, 1, 1 } };
		int[] repeat = { 40, 4, 6, 30, 3, 21, 2, 14 };
		for (int k = 0; k < kinds.length; k++) {
			for (int r = 0; r < repeat[k]; r++) {
				rows.add(kinds[k]);
			}
		}

		// 1: OR hidden, with its table over (OR, B, A) while its parents are A then B
		LearningNode a = learningNode("A", 0), b = learningNode("B", 1), c = learningNode("C", 2);
		ProbabilisticNode or = node("OR", 2);
		or.getProbabilityFunction().addVariable(or);
		or.getProbabilityFunction().addVariable(b);
		or.getProbabilityFunction().addVariable(a);
		for (int cell = 0; cell < 8; cell++) {
			int[] coord = or.getProbabilityFunction().getMultidimensionalCoord(cell);
			int orValue = (coord[1] == 1 || coord[2] == 1) ? 1 : 0;
			or.getProbabilityFunction().setValue(cell, coord[0] == orValue ? 1f : 0f);
		}
		link(a, or);
		link(b, or);
		link(or, c);
		ProbabilisticNetwork hiddenNet = new ProbabilisticNetwork("hidden");
		for (Node n : Arrays.asList(a, b, or, c)) {
			hiddenNet.addNode(n);
		}
		int[][] abc = rows.toArray(new int[0][]);
		learn(hiddenNet, Arrays.asList(a, b, c), abc);

		// 2: the same network with OR as a complete column, computed from A and B
		LearningNode a2 = learningNode("A", 0), b2 = learningNode("B", 1), or2 = learningNode("OR", 2),
				c2 = learningNode("C", 3);
		link(a2, or2);
		link(b2, or2);
		link(or2, c2);
		ProbabilisticNetwork completeNet = new ProbabilisticNetwork("complete");
		for (Node n : Arrays.asList(a2, b2, or2, c2)) {
			completeNet.addNode(n);
		}
		int[][] abOrC = new int[abc.length][];
		for (int r = 0; r < abc.length; r++) {
			abOrC[r] = new int[] { abc[r][0], abc[r][1], (abc[r][0] == 1 || abc[r][1] == 1) ? 1 : 0, abc[r][2] };
		}
		learn(completeNet, Arrays.asList(a2, b2, or2, c2), abOrC);

		PotentialTable learned = c.getProbabilityFunction(), expected = c2.getProbabilityFunction();
		for (int cell = 0; cell < expected.tableSize(); cell++) {
			assertEquals("C cell " + cell, expected.getValue(cell), learned.getValue(cell), 1e-4f);
		}
	}

	private static LearningNode learningNode(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static void link(Node parent, Node child) throws Exception {
		child.addParent(parent);
		parent.addChild(child);
		if (child instanceof LearningNode) {
			((ProbabilisticNode) child).getProbabilityFunction().addVariable(parent);
		}
	}

	private static void learn(ProbabilisticNetwork net, List<LearningNode> variables, int[][] data) {
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, variables);
		kit.setLearnedNet(net);
		kit.runParameterLearning(variables, data, null, data.length);
	}
}
