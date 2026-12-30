package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.undo.NodeEdit;

/** Changing the order of a node's states keeps every number with its state (#2986). */
public class StateOrderTest {

	private ProbabilisticNetwork net;
	private ProbabilisticNode before;
	private ProbabilisticNode weather;
	private ProbabilisticNode grass;

	/** Two parents of one child; the node that is reordered stands second, so that its step in the table isn't 1. */
	@Before
	public void network() throws Exception {
		net = new ProbabilisticNetwork("order");
		before = node("before", new String[] { "a", "b" }, 0.3f, 0.7f);
		weather = node("weather", new String[] { "sun", "cloud", "rain" }, 0.5f, 0.3f, 0.2f);
		grass = node("grass", new String[] { "dry", "wet" });
		net.addEdge(new Edge(before, grass));
		net.addEdge(new Edge(weather, grass));
		PotentialTable table = grass.getProbabilityFunction();
		for (int column = 0; column < 6; column++) {
			table.setValue(2 * column, column / 10f);
			table.setValue(2 * column + 1, 1 - column / 10f);
		}
	}

	private ProbabilisticNode node(String name, String[] states, float... prior) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		net.addNode(node);
		node.getProbabilityFunction().addVariable(node); // its table starts with the node itself
		for (int i = 0; i < prior.length; i++) {
			node.getProbabilityFunction().setValue(i, prior[i]);
		}
		return node;
	}

	/** The chance of the grass being dry in each column, by the names of the parents' states. */
	private Map<String, Float> dry(PotentialTable table) {
		Map<String, Float> dry = new HashMap<String, Float>();
		for (int cell = 0; cell < table.tableSize(); cell += 2) {
			int[] place = table.getMultidimensionalCoord(cell);
			dry.put(table.getVariableAt(1).getStateAt(place[1]) + " " + table.getVariableAt(2).getStateAt(place[2]),
					table.getValue(cell));
		}
		return dry;
	}

	@Test
	public void theNumbersGoWithTheirStates() {
		Map<String, Float> was = dry(grass.getProbabilityFunction());
		StateOrder.apply(net, weather, StateOrder.moving(3, 2, 0));
		assertEquals("rain", weather.getStateAt(0));
		assertEquals("sun", weather.getStateAt(1));
		assertEquals("cloud", weather.getStateAt(2));
		assertEquals(0.2f, weather.getProbabilityFunction().getValue(0), 0);
		assertEquals(0.5f, weather.getProbabilityFunction().getValue(1), 0);
		assertEquals(was, dry(grass.getProbabilityFunction()));
	}

	@Test
	public void theBeliefsAreTheSameForEachState() throws Exception {
		net.compile();
		float dry = grass.getMarginalAt(0);
		StateOrder.apply(net, weather, StateOrder.moving(3, 0, 2));
		net.compile();
		assertEquals(dry, grass.getMarginalAt(0), 1e-6f);
		assertEquals(0.5f, weather.getMarginalAt(2), 1e-6f);
	}

	@Test
	public void aFindingStaysWithItsState() throws Exception {
		net.compile();
		weather.addFinding(2); // rain
		StateOrder.apply(net, weather, StateOrder.moving(3, 2, 0));
		assertEquals("rain", weather.getStateAt(weather.getEvidence()));
		assertEquals(1f, weather.getMarginalAt(0), 0);
	}

	@Test
	public void theCountsForLearningGoWithTheirStates() {
		PotentialTable counts = (PotentialTable) weather.getProbabilityFunction().clone();
		counts.setValue(0, 5);
		counts.setValue(1, 3);
		counts.setValue(2, 2);
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "weather", counts);
		StateOrder.apply(net, weather, StateOrder.moving(3, 2, 0));
		assertArrayEquals(new float[] { 2, 5, 3 },
				new float[] { counts.getValue(0), counts.getValue(1), counts.getValue(2) }, 0);
	}

	@Test
	public void undoAndRedoPutEverythingBack() {
		Map<String, Float> was = dry(grass.getProbabilityFunction());
		PotentialTable counts = (PotentialTable) weather.getProbabilityFunction().clone();
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "weather", counts);
		weather.addFinding(1);
		NodeEdit.State state = NodeEdit.capture(net, weather);
		state.moves(StateOrder.moving(3, 1, 2));
		StateOrder.apply(net, weather, StateOrder.moving(3, 1, 2));
		NodeEdit edit = NodeEdit.between(state, "Move", null, null);
		edit.undo();
		assertEquals("cloud", weather.getStateAt(1));
		assertEquals(1, weather.getEvidence());
		assertEquals(0.3f, counts.getValue(1), 0);
		assertEquals(was, dry(grass.getProbabilityFunction()));
		edit.redo();
		assertEquals("cloud", weather.getStateAt(2));
		assertEquals(2, weather.getEvidence());
		assertEquals(0.3f, counts.getValue(2), 0);
		assertEquals(was, dry(grass.getProbabilityFunction()));
	}

	/** Renaming by place, as the Assistant's set_states does, is no move, even when the names are only swapped. */
	@Test
	public void undoOfSwappedNamesLeavesTheCountsAndTheFindingWhereTheyAre() {
		PotentialTable counts = (PotentialTable) before.getProbabilityFunction().clone();
		counts.setValue(0, 90);
		counts.setValue(1, 10);
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "before", counts);
		before.addFinding(0);
		NodeEdit.State state = NodeEdit.capture(net, before);
		before.setStateAt("b", 0);
		before.setStateAt("a", 1);
		NodeEdit edit = NodeEdit.between(state, "Set states", null, null);
		for (int turn = 0; turn < 2; turn++) {
			edit.undo();
			assertEquals("a", before.getStateAt(0));
			assertEquals(90f, counts.getValue(0), 0);
			assertEquals(0, before.getEvidence());
			assertEquals(0.3f, before.getProbabilityFunction().getValue(0), 0);
			edit.redo();
			assertEquals("b", before.getStateAt(0));
			assertEquals(90f, counts.getValue(0), 0);
			assertEquals(0, before.getEvidence());
		}
	}

	@Test
	public void anOrderThatIsNotOneIsRefused() {
		for (int[] wrong : new int[][] { { 0, 1 }, { 0, 0, 1 }, { 0, 1, 3 } }) {
			try {
				weather.reorderStates(wrong);
				fail("accepted " + wrong.length);
			} catch (IllegalArgumentException expected) {
				assertEquals("sun", weather.getStateAt(0));
			}
		}
	}
}
