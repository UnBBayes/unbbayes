package unbbayes.actions;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Compiling leaves the tables the user entered exactly as they were (#863). Before, every compile
 * normalized each CPT column by its float sum, so 0.39 became 0.39000002 after the first compile
 * and 0.38999996 after a recompile: a read-only call changed the network.
 */
public class CompileKeepsTablesTest extends ActionTestSupport {

	/** The table of {@code node} as stored, as float bits, so even the last bit is compared. */
	private int[] bits(String node) {
		PotentialTable table = ((ProbabilisticNode) session.getNetwork().getNode(node)).getProbabilityFunction();
		int[] ret = new int[table.tableSize()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = Float.floatToIntBits(table.getValue(i));
		}
		return ret;
	}

	private static void assertSame(int[] expected, int[] actual) {
		assertEquals(expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertEquals("cell " + i + ": " + Float.intBitsToFloat(expected[i]) + " became "
					+ Float.intBitsToFloat(actual[i]), expected[i], actual[i]);
		}
	}

	/** The sequence of the issue: compile, query, evidence, then a recompile after impossible evidence. */
	@Test
	public void compileAndRecompileKeepTheTables() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'D', 'states': ['lo', 'mid', 'hi']}");
		ok("set_cpt", "{'node': 'D', 'probabilities': [0.39, 0.41, 0.2]}");
		ok("add_node", "{'name': 'E', 'states': ['lo', 'mid', 'hi']}");
		ok("add_edge", "{'from': 'D', 'to': 'E'}");
		ok("set_cpt", "{'node': 'E', 'probabilities': [[0.39, 0.41, 0.2], [0.1, 0.3, 0.6], [0.7, 0.2, 0.1]]}");
		ok("add_node", "{'name': 'B', 'states': ['lo', 'mid', 'hi']}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.5, 0.5, 0]}");
		int[] d = bits("D");
		int[] e = bits("E");
		int[] b = bits("B");

		ok("compile", "{}");
		ok("query", "{}");
		ok("set_evidence", "{'evidence': {'D': 'hi'}}");
		// probability 0: the session drops the tree and the next query compiles again
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "set_evidence", "{'evidence': {'B': 'hi'}}");
		ok("compile", "{}");
		ok("query", "{}");

		assertSame(d, bits("D"));
		assertSame(e, bits("E"));
		assertSame(b, bits("B"));
	}
}
