package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.TableLines.Obstacle;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** Typed tables as lines with limits (#2804, docs/design/numeric-nodes.md): what the lines say is what the table said. */
public class TableLinesTest {

	private static final NumericType SCALE = NumericType.real(0, 80);
	private static final int STEPS = 8;

	private ProbabilisticNetwork net;
	private ProbabilisticNode heat;
	private ProbabilisticNode wear;
	private ProbabilisticNode test;
	private ProbabilisticNode mode;

	@Before
	public void build() {
		net = new ProbabilisticNetwork("Tables");
		heat = number("Heat");
		wear = number("Wear");
		test = add("Test", "yes", "no");
		mode = add("Mode", "low", "middle", "high");
	}

	private ProbabilisticNode add(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		for (int i = 0; i < states.length; i++) {
			node.getProbabilityFunction().setValue(i, 1f / states.length);
		}
		net.addNode(node);
		return node;
	}

	private ProbabilisticNode number(String name) {
		ProbabilisticNode node = add(name, "a");
		NumericEdit.change(net, Collections.singletonMap(node, NumericPart.numeric(SCALE, NumericParser.numeric("uniform(0, 80)", SCALE,
				ParentTypes.of(Collections.emptyMap(), Collections.emptyMap())), Collections.<Double>emptyList(), STEPS)), "", null);
		assertEquals(STEPS, node.getStatesSize());
		return node;
	}

	private ProbabilisticNode below(String name, int states, Node... parents) throws Exception {
		ProbabilisticNode child = add(name, Arrays.copyOf(new String[] { "on", "off", "broken" }, states));
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
		PotentialTable table = child.getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, i % states == 0 ? 1 : 0);
		}
		return child;
	}

	private static List<Parent> parentsOf(Node node) {
		List<Parent> parents = new ArrayList<Parent>();
		for (Node each : node.getParents()) {
			parents.add(NumericNodes.isNumber(each) ? Parent.number(each.getName(), null, ((ProbabilisticNode) each).getNumericPart().getType())
					: Parent.withStates(each.getName(), null, NetworkSession.states(each)));
		}
		return parents;
	}

	private static TableLines read(ProbabilisticNode node) {
		return TableLines.of(node, parentsOf(node), Locale.ENGLISH);
	}

	private static float[] values(ProbabilisticNode node) {
		return Arrays.copyOf(node.getProbabilityFunction().getValues(), node.getProbabilityFunction().tableSize());
	}

	/** Typed, read as lines and calculated from them again: the same table, whatever the order of the nodes above. */
	@Test
	public void theLinesGiveTheSameTable() throws Exception {
		Node[][] orders = { { heat }, { test, heat }, { heat, test }, { mode, heat, test }, { test, mode }, { heat, mode } };
		float[][] columns = { { 1, 0, 0 }, { 0.07f, 0.93f, 0 }, { 0.2f, 0.3f, 0.5f }, { 1 / 3f, 1 / 3f, 1 / 3f } };
		Random random = new Random(2804);
		int shown = 0;
		for (int round = 0; round < 300; round++) {
			int states = 2 + random.nextInt(2);
			ProbabilisticNode child = below("Child" + round, states, orders[round % orders.length]);
			PotentialTable table = child.getProbabilityFunction();
			float[] column = columns[0];
			int change = 2 + random.nextInt(6); // one column in so many differs from the one before
			for (int cell = 0; cell < table.tableSize(); cell += states) {
				column = random.nextInt(change) == 0 ? columns[random.nextInt(states == 2 ? 2 : 4)] : column;
				for (int state = 0; state < states; state++) {
					table.setValue(cell + state, column[state]);
				}
			}
			float[] typed = values(child);
			TableLines read = read(child);
			if (read.getLines() == null) {
				assertEquals(Obstacle.TOO_MANY, read.getObstacle());
			} else {
				shown++;
				String said = "round " + round + ": " + read.getLines().toPart(null).getDistribution();
				assertEquals(said, Collections.emptyList(), read.getLines().getMistakes());
				NumericEdit.change(net, Collections.singletonMap(child, read.getLines().toPart(null)), "", null);
				assertArrayEquals(said, typed, values(child), 1e-6f);
			}
			net.removeNode(child);
		}
		assertTrue("only " + shown, shown > 250);
	}

	/** The case that most columns share is the last line, so it needs no condition. */
	@Test
	public void theCommonCaseIsOtherwise() throws Exception {
		ProbabilisticNode child = below("Child", 2, mode);
		child.getProbabilityFunction().setValue(2, 0.25f);
		child.getProbabilityFunction().setValue(3, 0.75f);
		assertEquals("case { Mode = middle -> categorical([0.25, 0.75]); else -> categorical([1, 0]) }",
				read(child).getLines().toPart(null).getDistribution().toString());
	}

	/** A node above that changes nothing isn't named. */
	@Test
	public void whatChangesNothingIsLeftOut() throws Exception {
		ProbabilisticNode child = below("Child", 2, test, heat);
		assertEquals("categorical([1, 0])", read(child).getLines().toPart(null).getDistribution().toString());
		assertEquals(Collections.emptyList(), TableLines.numbersIn(child));
	}

	@Test
	public void whatLinesCannotShow() throws Exception {
		ProbabilisticNode child = below("Child", 2, heat, wear);
		PotentialTable table = child.getProbabilityFunction();
		table.setValue(0, 0.5f);
		table.setValue(1, 0.5f);
		assertEquals(Obstacle.SEVERAL_NUMBERS, read(child).getObstacle());
		assertEquals(Arrays.<Node>asList(heat, wear), TableLines.numbersIn(child));
		child = below("Other", 2, heat);
		child.getProbabilityFunction().setValue(0, 0.5f);
		assertEquals(Obstacle.NOT_FULL, read(child).getObstacle());
		assertNull(read(child).getLines());
	}

	/** Six cases with eight steps each, all different. */
	@Test
	public void moreThanFortyLinesStayATable() throws Exception {
		ProbabilisticNode child = below("Child", 2, heat, test, mode);
		PotentialTable table = child.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell += 2) {
			table.setValue(cell, cell / 128f);
			table.setValue(cell + 1, 1 - cell / 128f);
		}
		assertEquals(Obstacle.TOO_MANY, read(child).getObstacle());
	}
}
