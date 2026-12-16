package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/** Issue #633: edits that only move nodes keep the compiled junction tree; every other edit still drops it. */
public class LayoutKeepsCompiledTreeTest extends ActionTestSupport {

	private void compiledChain() {
		ok("new_network", "{'name': 'Chain'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no'], 'x': 100, 'y': 100}");
		ok("add_node", "{'name': 'B', 'states': ['yes', 'no'], 'x': 100, 'y': 100}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("compile", null);
		assertTrue(session.isCompiled());
	}

	@Test
	public void moveNodeKeepsTheCompiledTree() {
		compiledChain();
		Object tree = session.getNetwork().getJunctionTree();
		ok("move_node", "{'name': 'B', 'x': 300, 'y': 400}");
		assertTrue("still compiled after a move", session.isCompiled());
		assertSame("the same tree object", tree, session.getNetwork().getJunctionTree());
		// and a query answers from it without compiling again
		JSONObject q = ok("query", "{'targets': ['B']}");
		assertFalse("the query did not compile again", q.getBoolean("compiledNow"));
	}

	@Test
	public void layoutNetworkKeepsTheCompiledTree() {
		compiledChain();
		Object tree = session.getNetwork().getJunctionTree();
		ok("layout_network", null);
		assertTrue(session.isCompiled());
		assertSame(tree, session.getNetwork().getJunctionTree());
	}

	@Test
	public void otherEditsStillDropIt() {
		compiledChain();
		ok("add_node", "{'name': 'C', 'states': ['yes', 'no']}");
		assertFalse("a new node is not a layout edit", session.isCompiled());
		ok("compile", null);
		ok("set_states", "{'name': 'C', 'states': ['x', 'y', 'z']}");
		assertFalse(session.isCompiled());
	}

	@Test
	public void undoOfAMoveStillWorksAndTheAnswersAreTheSame() {
		compiledChain();
		JSONObject before = ok("query", "{'targets': ['B']}");
		ok("move_node", "{'name': 'B', 'x': 300, 'y': 400}");
		ok("undo", null);
		JSONObject after = ok("query", "{'targets': ['B']}");
		assertEquals(posterior(before, "B")[0], posterior(after, "B")[0], 1e-9);
	}
}
