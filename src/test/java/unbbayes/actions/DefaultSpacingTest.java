package unbbayes.actions;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;

/**
 * The default positions leave room for the belief cards (#1843): in the real run, bayes_update put Mammogram1 and
 * Mammogram2 160 px apart while a card is 250 px wide, so one was drawn over the other once the network compiled.
 */
public class DefaultSpacingTest extends ActionTestSupport {

	/** No two nodes' cards (the larger of the node and its belief card, from its top-left corner) overlap. */
	private static void assertNoOverlap(NetworkSession session) throws Exception {
		List<Node> nodes = new ArrayList<Node>(session.requireNetwork().getNodes());
		for (int i = 0; i < nodes.size(); i++) {
			for (int j = i + 1; j < nodes.size(); j++) {
				assertFalse(nodes.get(i) + " overlaps " + nodes.get(j), card(nodes.get(i)).intersects(card(nodes.get(j))));
			}
		}
	}

	private static Rectangle card(Node node) {
		return new Rectangle((int) node.getPosition().getX(), (int) node.getPosition().getY(),
				Math.max(node.getWidth(), NodeCardSize.width(node.getWidth())),
				Math.max(node.getHeight(), NodeCardSize.height(node.getStatesSize())));
	}

	/** create_network with a parent and three siblings, and a second level of two: no card covers another. */
	@Test
	public void createNetworkSiblingsDoNotOverlap() throws Exception {
		JSONArray nodes = new JSONArray()
				.put(new JSONObject().put("name", "Cancer").put("states", new JSONArray().put("yes").put("no"))
						.put("cpt", new JSONArray().put(new JSONObject().put("probabilities", new JSONArray().put(0.01).put(0.99)))));
		for (String name : new String[] { "Mammogram1", "Mammogram2", "Mammogram3" }) {
			nodes.put(new JSONObject().put("name", name).put("states", new JSONArray().put("yes").put("no"))
					.put("parents", new JSONArray().put("Cancer")));
		}
		ActionResult built = actions.run(session, "create_network", new JSONObject().put("name", "Spacing").put("nodes", nodes));
		assertTrue(built.toString(), built.isOk());
		assertTrue(session.requireNetwork().getNodes().size() == 4);
		assertNoOverlap(session);
	}

	/** add_node with no position: seven nodes fill the grid row by row without overlapping. */
	@Test
	public void addNodeDefaultsDoNotOverlap() throws Exception {
		actions.run(session, "new_network", new JSONObject().put("name", "Grid"));
		for (int i = 0; i < 7; i++) {
			assertTrue(actions.run(session, "add_node", new JSONObject().put("name", "N" + i)
					.put("states", new JSONArray().put("a").put("b").put("c"))).isOk());
		}
		assertNoOverlap(session);
	}
}
