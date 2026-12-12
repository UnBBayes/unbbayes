package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

/**
 * The compile-cost estimate and the guard built on it (issue #1263): a network whose junction
 * tree would be too large is refused before compiling, naming its largest clique.
 */
public class CompileCostTest extends ActionTestSupport {

	/** Three parents of five states each, one child of two: the child's clique has 5*5*5*2 = 250 cells. */
	private void buildWide() {
		ok("new_network", "{'name': 'W'}");
		for (String p : new String[] { "P1", "P2", "P3" }) {
			ok("add_node", "{'name': '" + p + "', 'states': ['a', 'b', 'c', 'd', 'e']}");
		}
		ok("add_node", "{'name': 'C', 'states': ['y', 'n']}");
		for (String p : new String[] { "P1", "P2", "P3" }) {
			ok("add_edge", "{'from': '" + p + "', 'to': 'C'}");
		}
	}

	/** The estimate of the disease test: two nodes of two states, one clique of 4 cells. */
	@Test
	public void smallNetwork() {
		buildDiseaseTest();
		CompileCost cost = CompileCost.of(session.getNetwork(), 1000000);
		assertFalse(cost.isOverLimit());
		assertEquals(4, cost.getCells());
		assertEquals(4, cost.getLargestCells());
		assertEquals(Arrays.asList("Disease", "Test"), cost.getLargestClique());
	}

	/** The married parents and the child make the one big clique. */
	@Test
	public void wideChild() {
		buildWide();
		CompileCost cost = CompileCost.of(session.getNetwork(), 1000000);
		assertEquals(250, cost.getLargestCells());
		assertEquals(Arrays.asList("C", "P1", "P2", "P3"), cost.getLargestClique());
	}

	/** The estimate stops once the total passes the limit. */
	@Test
	public void stopsAtTheLimit() {
		buildWide();
		CompileCost cost = CompileCost.of(session.getNetwork(), 100);
		assertTrue(cost.isOverLimit());
		assertTrue(cost.getCells() > 100);
	}

	/** compile refuses, before allocating, and says which clique is the problem. */
	@Test
	public void compileRefusesAHugeTree() {
		buildWide();
		session.setMaxEstimatedCells(100);
		ActionResult r = actions.run(session, "compile", null);
		assertFalse(r.toString(), r.isOk());
		assertEquals(ActionException.TOO_LARGE, r.getError().getCode());
		assertTrue(r.getError().getMessage(), r.getError().getMessage().contains("[C, P1, P2, P3]"));
		assertTrue(r.getError().getHint(), r.getError().getHint().contains("fewer"));
	}

	/** With the limit off, or high enough, the same network compiles. */
	@Test
	public void compilesWithinTheLimit() {
		buildWide();
		session.setMaxEstimatedCells(0);
		assertTrue(actions.run(session, "compile", null).isOk());
		session.setMaxEstimatedCells(10000);
		ok("set_cpt", "{'node': 'P1', 'probabilities': [0.2, 0.2, 0.2, 0.2, 0.2]}");
		assertTrue(actions.run(session, "compile", null).isOk());
	}
}
