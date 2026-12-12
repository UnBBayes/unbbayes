package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests of {@code check_network} (issue #720): each kind of problem is found on a network broken
 * on purpose, goes away once fixed, and the check never changes the network.
 */
public class CheckActionsTest extends ActionTestSupport {

	private void openAsia() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
	}

	/** The problems of a check_network result, as "kind:node" ("kind:" for the whole network). */
	private List<String> problems() {
		JSONArray list = ok("check_network", null).getJSONArray("problems");
		List<String> ret = new ArrayList<String>();
		for (int i = 0; i < list.length(); i++) {
			JSONObject p = list.getJSONObject(i);
			assertFalse("every problem has a fix: " + p, p.getString("fix").isEmpty());
			assertFalse("every problem says what is wrong: " + p, p.getString("problem").isEmpty());
			ret.add(p.getString("kind") + ":" + (p.isNull("node") ? "" : p.getString("node")));
		}
		return ret;
	}

	/** asia as shipped is healthy: no problems, and it compiles. */
	@Test
	public void asiaHasNoProblems() {
		openAsia();
		JSONObject r = ok("check_network", null);
		assertEquals(0, r.getInt("count"));
		assertTrue(r.getBoolean("compiles"));
		assertEquals("No problems found.", actions.run(session, "check_network", null).getSummary());
	}

	/** Decision and utility nodes of an influence diagram are not flagged for their tables or states. */
	@Test
	public void influenceDiagramHasNoProblems() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/car_buyer.net").getAbsolutePath() + "'}");
		assertEquals(list(), problems());
	}

	/** The check is read-only: the network, its undo history and its compiled state are untouched. */
	@Test
	public void changesNothing() {
		openAsia();
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'B', 'to': 'Fever'}");
		String before = ok("describe_network", null).toString();
		String undo = session.getUndoName();
		ActionResult r = actions.run(session, "check_network", null);
		assertTrue(r.isOk());
		assertFalse(r.isUndoable());
		assertTrue(actions.get("check_network").isReadOnly());
		assertEquals(before, ok("describe_network", null).toString());
		assertEquals(undo, session.getUndoName());
		assertFalse("the copy was compiled, not the session's network", session.isCompiled());
	}

	/** A child added with no table has a default_table; set_cpt fixes it. */
	@Test
	public void defaultTableOfANewChild() {
		openAsia();
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'B', 'to': 'Fever'}");
		assertEquals(list("default_table:Fever"), problems());
		ok("set_cpt", "{'node': 'Fever', 'rows': [{'given': {'B': 'yes'}, 'probabilities': [0.6, 0.4]},"
				+ "{'given': {'B': 'no'}, 'probabilities': [0.1, 0.9]}]}");
		assertEquals(list(), problems());
	}

	/** A node with no arcs is isolated; its own default prior is not flagged (no parents). */
	@Test
	public void isolatedNode() {
		openAsia();
		ok("add_node", "{'name': 'Noise', 'states': ['yes', 'no']}");
		assertEquals(list("isolated_node:Noise"), problems());
		ok("remove_node", "{'name': 'Noise'}");
		assertEquals(list(), problems());
		// a network of one node is not "isolated"
		ok("new_network", "{'name': 'One'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
		assertEquals(list(), problems());
	}

	/** A table set uniform in every row means its parents do nothing. */
	@Test
	public void uniformTable() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'rows': [{'given': {'Disease': 'yes'}, 'probabilities': [0.5, 0.5]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.5, 0.5]}]}");
		assertEquals(list("uniform_table:Test"), problems());
	}

	/**
	 * Rows that don't sum to 1 are listed once, as rows_not_summing: the compile failure they
	 * cause is not listed again.
	 */
	@Test
	public void rowsNotSumming() throws Exception {
		buildDiseaseTest();
		PotentialTable table = ((ProbabilisticNode) session.node("Test")).getProbabilityFunction();
		table.setValue(0, 0.7f); // first row: 0.7 + 0.1
		JSONObject r = ok("check_network", null);
		assertEquals(list("rows_not_summing:Test"), problems());
		assertFalse(r.getBoolean("compiles"));
		assertTrue(r.getJSONArray("problems").getJSONObject(0).getString("problem").startsWith("1 of the 2 rows"));
	}

	/** Placeholder and empty state names are unnamed_state; set_states fixes them. */
	@Test
	public void unnamedStates() throws Exception {
		buildDiseaseTest();
		ok("set_states", "{'name': 'Disease', 'states': ['state0', 'state1']}");
		assertEquals(list("unnamed_state:Disease"), problems());
		ok("set_states", "{'name': 'Disease', 'states': ['yes', 'no']}");
		assertEquals(list(), problems());

		assertTrue(CheckActions.isPlaceholderState("State 0"));
		assertTrue(CheckActions.isPlaceholderState("Estado 1"));
		assertTrue(CheckActions.isPlaceholderState("state_2"));
		assertTrue(CheckActions.isPlaceholderState(" "));
		assertTrue(CheckActions.isPlaceholderState(null));
		assertFalse(CheckActions.isPlaceholderState("yes"));
		assertFalse(CheckActions.isPlaceholderState("stage1"));
		assertFalse(CheckActions.isPlaceholderState("statement"));
	}

	/** Five parents, or more than MANY_ROWS rows with fewer parents, make a large_table. */
	@Test
	public void largeTables() {
		ok("new_network", "{'name': 'Big'}");
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		for (int i = 0; i < CheckActions.MANY_PARENTS; i++) {
			ok("add_node", "{'name': 'P" + i + "', 'states': ['a', 'b']}");
			ok("add_edge", "{'from': 'P" + i + "', 'to': 'C'}");
		}
		assertTrue(problems().contains("large_table:C"));

		ok("new_network", "{'name': 'Wide'}");
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		for (int i = 0; i < 3; i++) {
			ok("add_node", "{'name': 'P" + i + "', 'states': ['a', 'b', 'c', 'd', 'e']}");
			ok("add_edge", "{'from': 'P" + i + "', 'to': 'C'}");
		}
		// 125 rows, 3 parents
		assertTrue(problems().contains("large_table:C"));
	}

	/** A network that can't compile for another reason gets does_not_compile, with no node. */
	@Test
	public void doesNotCompile() {
		ok("new_network", "{'name': 'Empty'}");
		JSONObject r = ok("check_network", null);
		assertEquals(list("does_not_compile:"), problems());
		assertFalse(r.getBoolean("compiles"));
		assertTrue(r.getJSONArray("problems").getJSONObject(0).isNull("node"));

		// the session's limits apply to the copy too
		openAsia();
		session.setMaxCliqueEntries(4);
		assertEquals(list("does_not_compile:"), problems());
	}

	/** An already compiled network is not copied again; the verdict is the session's. */
	@Test
	public void compiledNetworkCompiles() throws Exception {
		openAsia();
		session.ensureCompiled();
		assertTrue(ok("check_network", null).getBoolean("compiles"));
	}

	/** No network, no check; unknown arguments are rejected. */
	@Test
	public void needsANetwork() {
		fails(ActionException.NO_NETWORK, "check_network", null);
		openAsia();
		fails(ActionException.INVALID_ARGUMENTS, "check_network", "{'node': 'A'}");
	}

	/** Several problems are listed in network order, with the count. */
	@Test
	public void severalProblems() {
		openAsia();
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'B', 'to': 'Fever'}");
		ok("add_node", "{'name': 'Noise', 'states': ['state0', 'state1']}");
		assertEquals(list("default_table:Fever", "unnamed_state:Noise", "isolated_node:Noise"), problems());
		JSONObject r = ok("check_network", null);
		assertEquals(3, r.getInt("count"));
		assertTrue(r.getBoolean("compiles"));
		assertNull(r.opt("notListed"));
	}

	/** A parent whose states all give the same row makes no difference: duplicate_rows (#734). */
	@Test
	public void parentWithNoEffect() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Age', 'states': ['young', 'old']}");
		ok("set_cpt", "{'node': 'Age', 'probabilities': [0.5, 0.5]}");
		ok("add_edge", "{'from': 'Age', 'to': 'Test'}");
		ok("set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes', 'Age': 'young'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'yes', 'Age': 'old'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'no', 'Age': 'young'}, 'probabilities': [0.05, 0.95]},"
				+ "{'given': {'Disease': 'no', 'Age': 'old'}, 'probabilities': [0.05, 0.95]}]}");
		JSONObject r = ok("check_network", null);
		assertEquals(list("duplicate_rows:Test"), problems());
		String problem = r.getJSONArray("problems").getJSONObject(0).getString("problem");
		assertTrue(problem, problem.contains("Age makes no difference to Test"));

		// Age matters when Disease is no: two equal rows alone are not a problem
		ok("set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes', 'Age': 'young'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'yes', 'Age': 'old'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'no', 'Age': 'young'}, 'probabilities': [0.05, 0.95]},"
				+ "{'given': {'Disease': 'no', 'Age': 'old'}, 'probabilities': [0.1, 0.9]}]}");
		assertEquals(list(), problems());
	}

	/** Deterministic rows that repeat (a logical OR) are not duplicate_rows. */
	@Test
	public void deterministicRowsMayRepeat() {
		ok("new_network", "{'name': 'Or'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'B', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Either', 'states': ['yes', 'no']}");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.4, 0.6]}");
		ok("add_edge", "{'from': 'A', 'to': 'Either'}");
		ok("add_edge", "{'from': 'B', 'to': 'Either'}");
		ok("set_cpt", "{'node': 'Either', 'rows': ["
				+ "{'given': {'A': 'yes', 'B': 'yes'}, 'probabilities': [1, 0]},"
				+ "{'given': {'A': 'yes', 'B': 'no'}, 'probabilities': [1, 0]},"
				+ "{'given': {'A': 'no', 'B': 'yes'}, 'probabilities': [1, 0]},"
				+ "{'given': {'A': 'no', 'B': 'no'}, 'probabilities': [0, 1]}]}");
		assertEquals(list(), problems());
	}

	/** Entries near 0 or 1 are extreme_probability; exact 0 and 1 are not (#734). */
	@Test
	public void extremeProbabilities() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.0005, 0.9995]}");
		JSONObject r = ok("check_network", null);
		assertEquals(list("extreme_probability:Disease"), problems());
		String problem = r.getJSONArray("problems").getJSONObject(0).getString("problem");
		assertTrue(problem, problem.contains("2 probabilities"));
		assertTrue(problem, problem.contains("5.0E-4") || problem.contains("0.0005"));
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0, 1]}");
		assertEquals(list(), problems());
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.001, 0.999]}");
		assertEquals(list("extreme_probability:Disease"), problems());
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.002, 0.998]}");
		assertEquals(list(), problems());
		// exactly 0.001 on the low side alone (0.001f is a little above 0.001: #881)
		ok("set_states", "{'name': 'Disease', 'states': ['yes', 'no', 'maybe']}");
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.001, 0.5, 0.499]}");
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[0.9, 0.1], [0.05, 0.95], [0.5, 0.5]]}");
		assertEquals(list("extreme_probability:Disease"), problems());

		assertTrue(CheckActions.CheckNetwork.isExtreme(0.0009f));
		assertTrue(CheckActions.CheckNetwork.isExtreme(0.9999f));
		assertFalse(CheckActions.CheckNetwork.isExtreme(0f));
		assertFalse(CheckActions.CheckNetwork.isExtreme(1f));
		assertFalse(CheckActions.CheckNetwork.isExtreme(0.01f));
		assertTrue(CheckActions.CheckNetwork.isExtreme(0.001f));
		assertTrue(CheckActions.CheckNetwork.isExtreme(0.999f));
		assertFalse(CheckActions.CheckNetwork.isExtreme(0.0011f));
		assertFalse(CheckActions.CheckNetwork.isExtreme(0.9989f));
	}

	/** A connected group cut off from the main part is unreachable_nodes (#734). */
	@Test
	public void unreachableNodes() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Wet', 'states': ['yes', 'no']}");
		ok("set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}");
		ok("add_edge", "{'from': 'Rain', 'to': 'Wet'}");
		ok("set_cpt", "{'node': 'Wet', 'probabilities': [[0.9, 0.1], [0.1, 0.9]]}");
		JSONObject r = ok("check_network", null);
		assertEquals(list("unreachable_nodes:Rain"), problems());
		String problem = r.getJSONArray("problems").getJSONObject(0).getString("problem");
		assertTrue(problem, problem.contains("[Rain, Wet]"));
		assertTrue(problem, problem.contains("Disease"));
		// joined to the rest, the problem goes away
		ok("add_edge", "{'from': 'Disease', 'to': 'Rain'}");
		ok("set_cpt", "{'node': 'Rain', 'probabilities': [[0.3, 0.7], [0.2, 0.8]]}");
		assertEquals(list(), problems());
	}

	/** A clique of more than LARGE_CLIQUE_ENTRIES entries is a large_clique (#734). */
	@Test
	public void largeClique() {
		ok("new_network", "{'name': 'Wide'}");
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		for (int i = 0; i < 5; i++) {
			ok("add_node", "{'name': 'P" + i + "', 'states': ['s0', 's1', 's2', 's3', 's4', 's5', 's6', 's7', 's8', 's9']}");
			ok("add_edge", "{'from': 'P" + i + "', 'to': 'C'}");
		}
		// one clique {C, P0..P4} of 2 * 10^5 entries
		JSONObject r = ok("check_network", null);
		assertTrue(r.toString(), r.getBoolean("compiles"));
		List<String> found = problems();
		assertTrue(found.toString(), found.contains("large_clique:"));
		assertTrue(found.toString(), found.contains("large_table:C"));
	}

	private static List<String> list(String... items) {
		List<String> ret = new ArrayList<String>();
		for (String item : items) {
			ret.add(item);
		}
		return ret;
	}
}
