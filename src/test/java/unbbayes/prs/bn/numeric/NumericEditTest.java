package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.CannotUndoException;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Tables that stay in step with what they are calculated from, with undo, and what is refused (#2803, part 3). */
public class NumericEditTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final List<Double> NONE = Collections.emptyList();

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("numeric");

	private <T extends Node> T add(T node, String name, List<String> states, Node... parents) {
		node.setName(name);
		states.forEach(node::appendState);
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		}
		network.addNode(node);
		for (Node parent : parents) {
			arc(parent, node);
		}
		return node;
	}

	private Edge arc(Node parent, Node child) {
		Edge edge = new Edge(parent, child);
		try {
			network.addEdge(edge);
		} catch (Exception e) {
			throw new AssertionError(e);
		}
		return edge;
	}

	private ProbabilisticNode written(String name, List<String> states, float[] values, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, states, parents);
		set(node.getProbabilityFunction(), values);
		return node;
	}

	private static void set(PotentialTable table, float... values) {
		assertEquals(values.length, table.tableSize());
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numeric = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (Node parent : parents) {
			if (parent instanceof ProbabilisticNode && ((ProbabilisticNode) parent).getNumericPart() != null
					&& ((ProbabilisticNode) parent).getNumericPart().isNumeric()) {
				numeric.put(parent.getName(), ((ProbabilisticNode) parent).getNumericPart().getType());
			} else {
				states.put(parent.getName(), NumericTables.states(parent));
			}
		}
		return ParentTypes.of(numeric, states);
	}

	private static NumericPart real(String text, Collection<Double> edges, int bins, Node... parents) {
		return NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, types(parents)), edges, bins);
	}

	private ProbabilisticNode number(String name, String text, int bins, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, Arrays.asList("not computed"), parents);
		node.setNumericPart(real(text, NONE, bins, parents));
		return node;
	}

	private ProbabilisticNode child(String name, String text, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	private NumericEdit change(ProbabilisticNode node, NumericPart part) {
		return NumericEdit.change(network, Collections.singletonMap(node, part), "Change", null);
	}

	private static float[] table(ProbabilisticNode node) {
		return Arrays.copyOf(node.getProbabilityFunction().getValues(), node.getProbabilityFunction().tableSize());
	}

	private static BinEdges edges(ProbabilisticNode node) {
		return node.getNumericPart().getEdges();
	}

	private String refused(Runnable change) {
		try {
			change.run();
		} catch (NumericModelException e) {
			return e.getMessage();
		}
		fail("not refused");
		return null;
	}

	/** Another distribution changes the node, its bins and its child. Undo and redo give the same numbers, to the last bit. */
	@Test
	public void anotherDistributionAndBack() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 4);
		ProbabilisticNode y = child("Y", "bernoulli(logistic(X))", x);
		ProbabilisticNode other = written("Other", YES_NO, new float[] { 0.3f, 0.7f });
		NumericEdit first = NumericEdit.update(network, "First", null);
		assertEquals("First", first.getPresentationName());
		NumericPart oldPart = x.getNumericPart();
		float[] oldX = table(x);
		float[] oldY = table(y);
		List<String> oldStates = NumericTables.states(x);
		assertNull("nothing left to do", NumericEdit.update(network, "Again", null));

		assertNull("the same text again", change(x, real("normal(0, 1)", NONE, 4)));

		int[] refreshed = { 0 };
		NumericEdit edit = NumericEdit.change(network, Collections.singletonMap(x, real("normal(5, 2)", Arrays.asList(5.0), 6)),
				"Change", () -> refreshed[0]++);
		assertEquals(6, x.getStatesSize());
		float[] newX = table(x);
		float[] newY = table(y);
		assertEquals(12, newY.length);

		edit.undo();
		assertEquals(oldPart, x.getNumericPart());
		assertEquals(oldStates, NumericTables.states(x));
		assertArrayEquals(oldX, table(x), 0);
		assertArrayEquals(oldY, table(y), 0);
		edit.redo();
		assertArrayEquals(newX, table(x), 0);
		assertArrayEquals(newY, table(y), 0);
		assertEquals(2, refreshed[0]);
		edit.undo();
		first.undo();
		assertEquals(Arrays.asList("not computed"), NumericTables.states(x));
		assertArrayEquals(new float[] { 0.3f, 0.7f }, table(other), 0);
	}

	/** The marginals after undo are those of the earlier tables, also once a finding is set and cleared. */
	@Test
	public void theNetworkCompilesAfterUndo() throws Exception {
		ProbabilisticNode x = number("X", "normal(0, 1)", 8);
		ProbabilisticNode y = child("Y", "case { X > 1 -> true; else -> false }", x);
		NumericEdit.update(network, "First", null);
		NumericEdit edit = change(x, real("normal(1, 1)", NONE, 8));
		assertCompiled(y, 0.5);
		edit.undo();
		assertCompiled(y, 0.158655);
		edit.redo();
		assertCompiled(y, 0.5);
	}

	private void assertCompiled(ProbabilisticNode y, double expected) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		assertEquals(expected, y.getMarginalAt(0), 1e-6);
		y.addFinding(0);
		algorithm.propagate();
		algorithm.reset();
		assertEquals(expected, y.getMarginalAt(0), 1e-6);
	}

	/** A new arc makes the table larger, and one that the distribution needs can't go. */
	@Test
	public void arcsThatComeAndGo() {
		ProbabilisticNode d = written("D", YES_NO, new float[] { 0.3f, 0.7f });
		ProbabilisticNode x = number("X", "normal(0, 1)", 4);
		NumericEdit.update(network, "First", null);
		float[] alone = table(x);

		Edge edge = arc(d, x);
		assertNull("the arc gave both rows the same numbers already", NumericEdit.update(network, "Add Arc", null));
		NumericEdit use = change(x, real("case { D = true -> normal(3, 1); else -> normal(0, 1) }", NONE, 4, d));
		assertEquals(8, table(x).length);
		assertFalse(Arrays.equals(Arrays.copyOf(table(x), 4), Arrays.copyOfRange(table(x), 4, 8)));

		network.removeEdge(edge);
		float[] averaged = table(x);
		assertEquals("X: D isn't one of its parents.", refused(() -> NumericEdit.update(network, "Remove Arc", null)));
		assertArrayEquals("refused, so nothing changed", averaged, table(x), 0);
		try {
			use.undo();
			fail("this table no longer has the variables of the edit");
		} catch (CannotUndoException e) {
			assertTrue("and it can still be undone once the arc is back", use.canUndo());
		}
		arc(d, x);
		use.undo();
		network.removeEdge(network.getEdge(d, x));
		assertArrayEquals(alone, table(x), 1e-7f);
	}

	/** If a new part is refused, the old one is back, with the same table. */
	@Test
	public void aRefusedPartIsTakenBack() {
		ProbabilisticNode x = number("X", "bins { 0..10: 0.5, 10..20: 0.5 }", 1);
		ProbabilisticNode y = child("Y", "case { X < 10 -> true; else -> false }", x);
		NumericEdit.update(network, "First", null);
		NumericPart part = y.getNumericPart();
		float[] cells = table(y);
		String why = refused(() -> change(y, NumericPart.discrete(NumericParser.discrete("bernoulli(X / 20)", YES_NO, types(x)))));
		assertTrue(why, why.startsWith("X: Y uses its value"));
		assertSame(part, y.getNumericPart());
		assertArrayEquals(cells, table(y), 0);
		assertEquals("Z: it isn't in this network.", refused(() -> {
			ProbabilisticNode z = new ProbabilisticNode();
			z.setName("Z");
			change(z, null);
		}));
	}

	/** A node can become an ordinary one: it keeps its states and its table, and nobody calculates them any more. */
	@Test
	public void aNumberBecomesAnOrdinaryNode() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 4);
		NumericEdit.update(network, "First", null);
		float[] cells = table(x);
		NumericEdit edit = change(x, null);
		assertNull(x.getNumericPart());
		assertEquals(4, x.getStatesSize());
		assertArrayEquals(cells, table(x), 0);
		edit.undo();
		assertTrue(x.getNumericPart().isNumeric());
	}

	/** Automatic edges follow a table further up. */
	@Test
	public void edgesFollowTheTablesAbove() {
		ProbabilisticNode d = written("D", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode x = number("X", "case { D = true -> normal(10, 1); else -> normal(0, 1) }", 2, d);
		NumericEdit.update(network, "First", null);
		assertEquals(5, edges(x).getEdge(1), 1e-6);
		set(d.getProbabilityFunction(), 1, 0);
		NumericEdit.update(network, "Table", null);
		assertEquals(10, edges(x).getEdge(1), 1e-6);
	}

	/** A hand-written table under the node holds its bins: other automatic edges are ignored, needed ones are refused. */
	@Test
	public void aHandWrittenTableHoldsTheBins() {
		ProbabilisticNode d = written("D", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode x = number("X", "case { D = true -> normal(10, 1); else -> normal(0, 1) }", 2, d);
		NumericEdit.update(network, "First", null);
		ProbabilisticNode y = written("Y", YES_NO, new float[] { 0.1f, 0.9f, 0.8f, 0.2f }, x);
		BinEdges held = edges(x);

		set(d.getProbabilityFunction(), 1, 0);
		NumericEdit.update(network, "Table", null);
		assertEquals(held, edges(x));
		assertEquals(BinEdges.Origin.AUTOMATIC, edges(x).getOrigin(1));
		change(x, real("case { D = true -> normal(11, 1); else -> normal(0, 1) }", NONE, 2, d));
		assertEquals(held, edges(x));
		assertEquals("P(X < 5) for D = true", 9.87e-10, table(x)[0], 1e-11);

		String more = refused(() -> change(x, real("normal(0, 1)", NONE, 3)));
		assertTrue(more, more.startsWith("X: its bins can't change, because the table of Y was written for the edges"));
		String other = refused(() -> change(x, real("normal(0, 1)", Arrays.asList(7.0), 2)));
		assertTrue(other, other.contains("the table of Y"));
		child("Z", "case { X > 6 -> true; else -> false }", x);
		assertTrue(refused(() -> NumericEdit.update(network, "Arc", null)).contains("the table of Y"));
		assertEquals(held, edges(x));
		assertArrayEquals(new float[] { 0.1f, 0.9f, 0.8f, 0.2f }, table(y), 0);
	}

	/** A table that says the same for every bin, such as one nobody filled in yet, holds no bins: it follows them, undo included. */
	@Test
	public void aTableThatIsTheSameForAllBinsFollowsThem() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 2);
		ProbabilisticNode w = number("W", "normal(0, 1)", 2);
		ProbabilisticNode d = written("D", YES_NO, new float[] { 0.5f, 0.5f });
		NumericEdit.update(network, "First", null);
		// it depends on D and on W, and not on X, which is between them
		float[] small = { 0.1f, 0.9f, 0.2f, 0.8f, 0.1f, 0.9f, 0.2f, 0.8f, 0.3f, 0.7f, 0.4f, 0.6f, 0.3f, 0.7f, 0.4f, 0.6f };
		ProbabilisticNode y = written("Y", YES_NO, small, d, x, w);
		NumericEdit edit = change(x, real("normal(0, 1)", NONE, 3));
		float[] large = { 0.1f, 0.9f, 0.2f, 0.8f, 0.1f, 0.9f, 0.2f, 0.8f, 0.1f, 0.9f, 0.2f, 0.8f,
				0.3f, 0.7f, 0.4f, 0.6f, 0.3f, 0.7f, 0.4f, 0.6f, 0.3f, 0.7f, 0.4f, 0.6f };
		assertEquals(3, x.getStatesSize());
		assertArrayEquals(large, table(y), 0);
		edit.undo();
		assertEquals(2, x.getStatesSize());
		assertArrayEquals(small, table(y), 0);
		edit.redo();
		assertArrayEquals(large, table(y), 0);
		change(x, real("normal(5, 1)", NONE, 3)); // as many bins, at other places
		assertArrayEquals(large, table(y), 0);
		assertTrue(refused(() -> change(w, real("normal(0, 1)", NONE, 3))).contains("the table of Y"));
		assertArrayEquals(large, table(y), 0);
	}

	/** From the review: whole numbers get as many bins as the tables above leave values for. Nobody asked for another number. */
	@Test
	public void aHandWrittenTableHoldsWholeNumbers() {
		NumericType type = NumericType.whole(0, 100);
		for (float[] prior : new float[][] { { 0.5f, 0.9f }, { 0.5f, 1 }, { 1, 0.5f } }) {
			NumericEditTest each = new NumericEditTest();
			ProbabilisticNode d = each.written("D", YES_NO, new float[] { prior[0], 1 - prior[0] });
			ProbabilisticNode x = each.add(new ProbabilisticNode(), "X", Arrays.asList("not computed"), d);
			x.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(
					"case { D = true -> uniform(0, 10); else -> uniform(0, 100) }", type, types(d)), NONE, 32));
			NumericEdit.update(each.network, "First", null);
			BinEdges held = edges(x);
			float[] cells = new float[2 * held.getBinCount()];
			Arrays.fill(cells, 0.5f);
			cells[0] = 0.4f; // a table that is the same for all bins would hold none
			cells[1] = 0.6f;
			each.written("Y", YES_NO, cells, x);
			set(d.getProbabilityFunction(), prior[1], 1 - prior[1]);
			assertNull("only a table that the bins no longer follow", NumericEdit.update(each.network, "Table", null));
			assertEquals(held, edges(x));
		}
	}

	/** From the review: a child that goes takes no edge away from under another child's hand-written table. */
	@Test
	public void aHandWrittenTableHoldsAnEdgeThatNobodyNeedsNow() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 2);
		ProbabilisticNode z = child("Z", "case { X < 0 -> true; X < 1 -> bernoulli(0.5); else -> false }", x);
		NumericEdit.update(network, "First", null);
		written("Y", YES_NO, new float[] { 0.1f, 0.9f, 0.8f, 0.2f, 0.5f, 0.5f }, x);
		network.removeNode(z);
		NumericEdit.update(network, "Remove", null);
		assertEquals(3, edges(x).getBinCount());
		assertEquals(Collections.emptyList(), edges(x).getEdges(BinEdges.Origin.THRESHOLD));
		assertEquals(Arrays.asList(0.0, 1.0), edges(x).getEdges(BinEdges.Origin.AUTOMATIC));
	}

	/** A change in place after undo doesn't reach the numbers that the step keeps. */
	@Test
	public void aStepKeepsItsOwnNumbers() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 4);
		NumericEdit.update(network, "First", null);
		float[] old = table(x);
		NumericEdit edit = change(x, real("normal(0, 1)", Arrays.asList(0.5), 4));
		float[] now = table(x);
		edit.undo();
		x.getProbabilityFunction().setValue(0, 9);
		edit.redo();
		assertArrayEquals(now, table(x), 0);
		x.getProbabilityFunction().setValue(0, 9);
		edit.undo();
		assertArrayEquals(old, table(x), 0);
		edit.redo();
		assertArrayEquals(now, table(x), 0);
	}

	/** New names of a parent and its states, everywhere in the text; two states can swap names. */
	@Test
	public void newNames() {
		ParentTypes types = ParentTypes.of(Collections.singletonMap("W", NumericType.REAL),
				Collections.singletonMap("D", Arrays.asList("a", "b")));
		String[] numeric = {
				"case { not (D = a and W < 2) or W > 9 -> truncate(normal(-W + 1, max(W, 2)), W - 3, 50); D != b -> uniform(W, W + 1);"
						+ " else -> bins { 0..1: 0.5, 1..2: W / W * 0.5 } }", "2 * W" };
		String[] discrete = { "case { D = a -> true; else -> false }", "bernoulli(logistic(W))", "categorical([0.5, W])",
				"categorical(softmax([W, 0]))" };
		Map<String, String> swap = new LinkedHashMap<String, String>();
		swap.put("a", "b");
		swap.put("b", "a");
		for (int i = 0; i < numeric.length + discrete.length; i++) {
			boolean first = i < numeric.length;
			NodeDistribution old = first ? NumericParser.numeric(numeric[i], NumericType.REAL, types)
					: NumericParser.discrete(discrete[i - numeric.length], YES_NO, types);
			String expected = old.toString().replace("W", "`New W`").replace("D = a", "D = #").replace("D != b", "D != a")
					.replace("D = #", "D = b");
			NodeDistribution renamed = old.renamed("W", "New W", Collections.<String, String>emptyMap()).renamed("D", "D", swap);
			assertEquals(expected, renamed.toString());
			assertEquals(old, old.renamed("Other", "X", swap));
		}
	}

	/** Renaming a parent in the network, as the actions do it. */
	@Test
	public void aRenamedParent() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 4);
		ProbabilisticNode y = child("Y", "case { X > 1 -> true; else -> false }", x);
		NumericEdit.update(network, "First", null);
		float[] cells = table(y);
		x.setName("Load");
		assertEquals("Y: X isn't one of its parents.", refused(() -> NumericEdit.update(network, "Rename", null)));
		NumericPart part = y.getNumericPart();
		NumericEdit edit = change(y, part.withDistribution(part.getDistribution().renamed("X", "Load", Collections.<String, String>emptyMap())));
		assertEquals("case { Load > 1 -> true; else -> false }", y.getNumericPart().getDistribution().toString());
		assertArrayEquals(cells, table(y), 0);
		edit.undo();
		assertSame(part, y.getNumericPart());
		assertTrue(refused(() -> part.withDistribution(x.getNumericPart().getDistribution())).contains("numeric node"));
	}

	/** Neither may use a number yet, whichever node was added first, and nothing changes. */
	@Test
	public void decisionsAndUtilitiesUnderANumber() {
		for (int order = 0; order < 4; order++) {
			NumericEditTest each = new NumericEditTest();
			boolean decision = order < 2;
			Node user = decision ? new DecisionNode() : new UtilityNode();
			List<String> options = decision ? Arrays.asList("stay", "go") : Collections.<String>emptyList();
			boolean userFirst = order % 2 == 0;
			if (userFirst) {
				each.add(user, "U", options);
			}
			ProbabilisticNode x = each.number("X", "normal(0, 1)", 4);
			if (!userFirst) {
				NumericEdit.update(each.network, "First", null); // the bins are there already
				each.add(user, "U", options);
			}
			each.arc(x, user);
			List<String> states = NumericTables.states(x);
			assertEquals("U: a " + (decision ? "decision" : "utility node") + " can't use the number X yet. Put a node with states"
					+ " between them.", refused(() -> NumericEdit.update(each.network, "Arc", null)));
			assertEquals(states, NumericTables.states(x));
		}
	}

	/** The example of #3386: cooling makes the temperature lower, and an alarm above 95 costs 100. */
	@Test
	public void aDecisionAboveANumber() throws Exception {
		for (int bins : new int[] { 2, 8, 32 }) {
			NumericEditTest each = new NumericEditTest();
			DecisionNode cool = each.add(new DecisionNode(), "Cool", Arrays.asList("on", "off"));
			ProbabilisticNode temperature = each.number("Temperature", "case { Cool = on -> normal(70, 10); else -> normal(90, 10) }", bins,
					cool);
			ProbabilisticNode alarm = each.child("Alarm", "case { Temperature > 95 -> true; else -> false }", temperature);
			UtilityNode cost = each.add(new UtilityNode(), "Cost", Collections.<String>emptyList(), alarm, cool);
			set(cost.getProbabilityFunction(), -110, -10, -100, 0);
			NumericEdit.update(each.network, "First", null);
			IInferenceAlgorithm algorithm = new JunctionTreeAlgorithm(each.network);
			algorithm.run();
			assertEquals(-10.62097, cool.getMarginalAt(0), 1e-4);
			assertEquals(-30.85375, cool.getMarginalAt(1), 1e-4);
			cool.addFinding(0);
			algorithm.propagate();
			assertEquals(0.00621, alarm.getMarginalAt(0), 1e-5);
			assertNotEquals(0, temperature.getMarginalAt(0), 0);
		}
	}
}
