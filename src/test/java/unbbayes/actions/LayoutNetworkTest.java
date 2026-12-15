package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Tests {@code layout_network} and {@link LayeredLayout} (issue #1729). */
public class LayoutNetworkTest extends ActionTestSupport {

	/**
	 * A network with a long arc and a diamond, all nodes piled on one spot, as a model that
	 * placed every node at (100, 100) leaves it: Season → Rain → Wet, Season → Sprinkler → Wet,
	 * Season → Wet, and Wet → Slippery.
	 */
	private ProbabilisticNetwork pile() {
		ok("new_network", "{'name': 'Garden'}");
		for (String name : new String[] { "Slippery", "Wet", "Sprinkler", "Rain", "Season" }) {
			ok("add_node", "{'name': '" + name + "', 'states': ['yes', 'no'], 'x': 100, 'y': 100}");
		}
		ok("add_edge", "{'from': 'Season', 'to': 'Rain'}");
		ok("add_edge", "{'from': 'Season', 'to': 'Sprinkler'}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Wet'}");
		ok("add_edge", "{'from': 'Sprinkler', 'to': 'Wet'}");
		ok("add_edge", "{'from': 'Season', 'to': 'Wet'}");
		ok("add_edge", "{'from': 'Wet', 'to': 'Slippery'}");
		return session.getNetwork();
	}

	/** After the layout no two node boxes overlap, and every arc points down. */
	@Test
	public void noOverlapsAndCausesAboveEffects() {
		ProbabilisticNetwork net = pile();
		JSONObject data = ok("layout_network", null);
		assertEquals(5, data.getJSONArray("moved").length());
		List<Node> nodes = new ArrayList<Node>(net.getNodes());
		for (int i = 0; i < nodes.size(); i++) {
			for (int j = i + 1; j < nodes.size(); j++) {
				assertFalse(nodes.get(i).getName() + " overlaps " + nodes.get(j).getName(),
						overlap(nodes.get(i), nodes.get(j)));
			}
		}
		for (Node child : nodes) {
			for (Node parent : child.getParents()) {
				assertTrue(parent.getName() + " is not above " + child.getName(),
						bottom(parent) < top(child));
			}
		}
		// longest path: Wet is below both Rain and Sprinkler, not beside them, though Season is its parent too
		Map<Node, Integer> layers = LayeredLayout.layers(nodes);
		assertEquals(Integer.valueOf(0), layers.get(net.getNode("Season")));
		assertEquals(Integer.valueOf(1), layers.get(net.getNode("Rain")));
		assertEquals(Integer.valueOf(2), layers.get(net.getNode("Wet")));
		assertEquals(Integer.valueOf(3), layers.get(net.getNode("Slippery")));
	}

	/** The whole layout is one undo step, and its inverse puts every node back as well. */
	@Test
	public void oneUndoStepAndAnInverse() {
		ProbabilisticNetwork net = pile();
		Map<String, double[]> before = positions(net);
		ActionResult result = actions.run(session, "layout_network", null);
		assertTrue(result.toString(), result.isOk());
		assertTrue(result.isUndoable());
		assertFalse(same(before, positions(net)));
		Map<String, double[]> after = positions(net);
		ok("undo", null);
		assertTrue(same(before, positions(net)));
		ok("redo", null);
		assertTrue(same(after, positions(net)));
		// the inverse, run as a call, is a batch of move_node calls that restores the old places
		JSONObject inverse = result.toJSON().getJSONObject("inverse");
		assertEquals("batch", inverse.getString("action"));
		ActionResult back = actions.run(session, "batch", inverse.getJSONObject("args"));
		assertTrue(back.toString(), back.isOk());
		assertTrue(same(before, positions(net)));
	}

	/** A second layout moves nothing, and is no undo step. The same network always lays out alike. */
	@Test
	public void stableAndDeterministic() {
		ProbabilisticNetwork net = pile();
		ok("layout_network", null);
		Map<String, double[]> first = positions(net);
		ActionResult again = actions.run(session, "layout_network", null);
		assertTrue(again.isOk());
		assertFalse(again.isUndoable());
		assertEquals(0, again.getData().getJSONArray("moved").length());
		// a fresh session building the same network the same way gets the same places
		LayoutNetworkTest twin = new LayoutNetworkTest();
		ProbabilisticNetwork copy = twin.pile();
		twin.ok("layout_network", null);
		assertTrue(same(first, positions(copy)));
	}

	/** An empty network lays out without moving anything. */
	@Test
	public void emptyNetwork() {
		ok("new_network", "{'name': 'Empty'}");
		ActionResult result = actions.run(session, "layout_network", null);
		assertTrue(result.toString(), result.isOk());
		assertFalse(result.isUndoable());
	}

	/** Wide rows: ten roots and one child of all of them still keep their boxes apart, centred. */
	@Test
	public void wideRowsDoNotOverlap() {
		ok("new_network", "{'name': 'Wide'}");
		ok("add_node", "{'name': 'Effect', 'states': ['yes', 'no']}");
		for (int i = 0; i < 10; i++) {
			ok("add_node", "{'name': 'Cause" + i + "', 'states': ['yes', 'no']}");
			ok("add_edge", "{'from': 'Cause" + i + "', 'to': 'Effect'}");
		}
		ok("layout_network", null);
		ProbabilisticNetwork net = session.getNetwork();
		List<Node> nodes = new ArrayList<Node>(net.getNodes());
		for (int i = 0; i < nodes.size(); i++) {
			for (int j = i + 1; j < nodes.size(); j++) {
				assertFalse(overlap(nodes.get(i), nodes.get(j)));
			}
		}
		// the single child sits under the middle of its ten parents
		double left = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		for (Node node : nodes) {
			if (node.getName().startsWith("Cause")) {
				left = Math.min(left, node.getPosition().getX());
				right = Math.max(right, node.getPosition().getX());
			}
		}
		assertEquals((left + right) / 2, net.getNode("Effect").getPosition().getX(), 1e-6);
	}

	private static boolean overlap(Node a, Node b) {
		double ax = a.getPosition().getX();
		double ay = a.getPosition().getY();
		double bx = b.getPosition().getX();
		double by = b.getPosition().getY();
		return Math.abs(ax - bx) < (LayeredLayout.boxWidth(a) + LayeredLayout.boxWidth(b)) / 2
				&& Math.abs(ay - by) < (LayeredLayout.boxHeight(a) + LayeredLayout.boxHeight(b)) / 2;
	}

	private static double top(Node node) {
		return node.getPosition().getY() - LayeredLayout.boxHeight(node) / 2;
	}

	private static double bottom(Node node) {
		return node.getPosition().getY() + LayeredLayout.boxHeight(node) / 2;
	}

	private static Map<String, double[]> positions(ProbabilisticNetwork net) {
		Map<String, double[]> ret = new HashMap<String, double[]>();
		for (Node node : net.getNodes()) {
			ret.put(node.getName(), new double[] { node.getPosition().getX(), node.getPosition().getY() });
		}
		return ret;
	}

	private static boolean same(Map<String, double[]> a, Map<String, double[]> b) {
		if (!a.keySet().equals(b.keySet())) {
			return false;
		}
		for (String name : a.keySet()) {
			if (a.get(name)[0] != b.get(name)[0] || a.get(name)[1] != b.get(name)[1]) {
				return false;
			}
		}
		return true;
	}
}
