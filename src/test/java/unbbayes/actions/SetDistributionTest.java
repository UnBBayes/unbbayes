package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;

/** {@code set_distribution} (#2803, part 6): the oven of the guide, built with actions alone. */
public class SetDistributionTest extends ActionTestSupport {

	private static final String TEMPERATURE = "{'node': 'Temperature', 'type': 'Real', 'unit': 'C', 'distribution': "
			+ "'case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }'}";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void build() {
		ok("new_network", "{'name': 'Oven'}");
		for (String name : new String[] { "Faulty", "Temperature", "Alarm", "Smoke" }) {
			ok("add_node", "{'name': '" + name + "', 'states': ['true', 'false']}");
		}
		ok("set_cpt", "{'node': 'Faulty', 'probabilities': [0.05, 0.95]}");
		ok("add_edge", "{'from': 'Faulty', 'to': 'Temperature'}");
		ok("add_edge", "{'from': 'Temperature', 'to': 'Alarm'}");
		ok("add_edge", "{'from': 'Temperature', 'to': 'Smoke'}");
	}

	private void oven() {
		ok("set_distribution", TEMPERATURE);
		ok("set_distribution", "{'node': 'Alarm', 'distribution': 'case { Temperature >= 80 -> true; else -> false }'}");
		ok("set_distribution", "{'node': 'Smoke', 'distribution': 'bernoulli(logistic(0.2 * Temperature - 18))'}");
	}

	private ActionResult run(String action, String args) {
		return actions.run(session, action, json(args));
	}

	private JSONObject node(String name) {
		for (Object each : ok("describe_network", null).getJSONArray("nodes")) {
			if (((JSONObject) each).getString("name").equals(name)) {
				return (JSONObject) each;
			}
		}
		throw new AssertionError(name);
	}

	/** The guide's answers: exact with an alarm and with a value, approximate with smoke. */
	@Test
	public void theOvenOfTheGuide() {
		oven();
		String[][] answers = { { "'Alarm': 'true'", "0.9991", "exact" }, { "'Temperature': {'value': 75}", "0.5896", "exact" },
				{ "'Smoke': 'true'", "0.8177", "approximate" } };
		for (String[] answer : answers) {
			JSONObject query = ok("query", "{'targets': ['Faulty'], 'evidence': {" + answer[0] + "}}");
			assertEquals(answer[0], Double.parseDouble(answer[1]), posterior(query, "Faulty")[0], 5e-5);
			assertTrue(query.toString(), query.getJSONArray("posteriors").getJSONObject(0).getString("precision").equals(answer[2]));
		}
		assertTrue("nothing is left to fill in", session.nodesWithDefaultTables().isEmpty());
	}

	/** What describe_network and get_cpt say about such nodes. */
	@Test
	public void theDescriptions() {
		oven();
		JSONObject temperature = node("Temperature");
		assertEquals("{\"type\":\"Real\",\"bins\":32,\"unit\":\"C\"}".length(), temperature.getJSONObject("number").toString().length());
		assertEquals("C", temperature.getJSONObject("number").getString("unit"));
		assertEquals("case { Faulty = true -> normal(mean: 85, sd: 10); else -> normal(mean: 60, sd: 5) }",
				temperature.getString("distribution"));
		assertEquals(32, temperature.getJSONArray("states").length());
		assertFalse(node("Alarm").has("number"));
		assertTrue(node("Alarm").has("distribution"));
		assertFalse(node("Faulty").has("distribution"));
		assertTrue(ok("get_cpt", "{'node': 'Temperature'}").has("number"));
		assertTrue(ok("get_cpt", "{'node': 'Alarm'}").has("distribution"));
	}

	/** What a call leaves out stays, and empty values take the unit and the edges away. */
	@Test
	public void changingANumber() {
		oven();
		ok("set_distribution", "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'type': 'Real[-inf..inf]', 'unit': 'F', 'bins': 8,"
				+ " 'edges': [55, 72.5]}");
		JSONObject data = ok("set_distribution", "{'node': 'Temperature', 'distribution': 'normal(61, 5)'}");
		assertEquals("normal(mean: 61, sd: 5)", data.getString("distribution"));
		assertEquals("F", data.getJSONObject("number").getString("unit"));
		assertEquals(8, data.getJSONObject("number").getInt("bins"));
		assertEquals("[55,72.5]", data.getJSONObject("number").getJSONArray("edges").toString());
		assertEquals(8, data.getJSONArray("states").length());
		data = ok("set_distribution", "{'node': 'Temperature', 'distribution': 'normal(61, 5)', 'unit': '', 'edges': []}");
		assertFalse(data.getJSONObject("number").has("unit"));
		assertFalse(data.getJSONObject("number").has("edges"));
	}

	/** One undo step, with the states, the flag of a default table and the source of the numbers. */
	@Test
	public void undo() {
		for (String table : new String[] { null, "{'node': 'Temperature', 'probabilities': [[0.2, 0.8], [0.4, 0.6]], 'source': 'user'}" }) {
			if (table != null) {
				ok("set_cpt", table);
			}
			String before = ok("get_cpt", "{'node': 'Temperature'}").toString();
			ok("set_distribution", TEMPERATURE);
			String after = ok("get_cpt", "{'node': 'Temperature'}").toString();
			assertFalse(after, after.contains("provenance") || after.contains("\"defaultTable\":true"));
			ok("undo", null);
			assertEquals(before, ok("get_cpt", "{'node': 'Temperature'}").toString());
			ok("redo", null);
			assertEquals(after, ok("get_cpt", "{'node': 'Temperature'}").toString());
			ok("undo", null);
		}
	}

	/** The source of numbers that were typed doesn't stay on a table that is calculated now, also when its size is the same. */
	@Test
	public void theOldSourceGoes() {
		ok("set_cpt", "{'node': 'Smoke', 'probabilities': [[0.9, 0.1], [0.2, 0.8]], 'source': 'user', 'reference': 'a guess'}");
		ok("set_distribution", "{'node': 'Smoke', 'distribution': 'bernoulli(0.5)'}");
		assertNull(session.getProvenance(session.getNetwork().getNode("Smoke")));
		ok("undo", null);
		assertEquals("a guess", ok("get_cpt", "{'node': 'Smoke'}").getJSONObject("provenance").getString("reference"));
		ok("redo", null);
		assertNull(session.getProvenance(session.getNetwork().getNode("Smoke")));
	}

	/** More edges than the session allows states. */
	@Test
	public void tooManyEdges() {
		StringBuilder edges = new StringBuilder("0");
		for (int i = 1; i < 50; i++) {
			edges.append(", ").append(i);
		}
		String call = "{'node': 'Temperature', 'type': 'Real', 'distribution': 'normal(60, 5)', 'bins': 1, 'edges': [" + edges;
		assertTrue(fails(ActionException.TOO_LARGE, "set_distribution", call + "]}").getMessage().contains("51 bins"));
		assertEquals(50, ok("set_distribution", call.replace(", 49", "") + "]}").getJSONArray("states").length());
	}

	/** A width above the largest double gave a table with NaN and a success (#3852). */
	@Test
	public void aRangeTooWideToCalculateIsRefused() {
		String before = ok("describe_network", null).toString();
		String message = fails(ActionException.INVALID_TABLE, "set_distribution",
				"{'node': 'Temperature', 'type': 'Real', 'bins': 4, 'distribution': 'uniform(-1.7e308, 1.7e308)'}").getMessage();
		assertTrue(message, message.contains("too wide"));
		assertEquals(before, ok("describe_network", null).toString());
	}

	/** The limit also counts for what the text brings, to the node itself and to a number above it. */
	@Test
	public void tooManyBinsInTheText() {
		StringBuilder bins = new StringBuilder();
		StringBuilder limits = new StringBuilder();
		for (int i = 0; i < 60; i++) {
			bins.append(i == 0 ? "" : ", ").append(i).append("..").append(i + 1).append(": ").append(i < 50 ? "0.02" : "0");
			limits.append("Temperature < ").append(i).append(" -> bernoulli(0.").append(10 + i).append("); ");
		}
		String own = "{'node': 'Temperature', 'type': 'Real', 'distribution': 'bins { " + bins + " }'}";
		String above = "{'node': 'Alarm', 'distribution': 'case { " + limits + "else -> true }'}";
		ok("set_distribution", TEMPERATURE);
		for (String call : new String[] { own, above }) {
			String before = ok("describe_network", null).toString();
			String message = fails(ActionException.TOO_LARGE, "set_distribution", call).getMessage();
			assertTrue(message, message.startsWith("Temperature would have ") && message.endsWith("the limit here is 50"));
			assertEquals(before, ok("describe_network", null).toString());
		}
		// a network that has more already, such as one from a file, can still be changed
		session.setMaxStates(100);
		ok("set_distribution", "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'bins': 80}");
		session.setMaxStates(50);
		assertEquals(80, ok("set_distribution", "{'node': 'Temperature', 'distribution': 'normal(61, 5)'}").getJSONArray("states").length());
	}

	/** A child's typed table that is the same for all states keeps its source when it is resized; a row's own only if they agree. */
	@Test
	public void theSourceOfAChildsTable() {
		ok("add_edge", "{'from': 'Faulty', 'to': 'Alarm'}"); // Alarm's parents: Temperature, Faulty
		String row = "{'given': {'Temperature': '%s', 'Faulty': '%s'}, 'probabilities': [%s, %s]%s}";
		String literature = ", 'source': 'literature', 'reference': 'Lee'";
		String rows = String.format(row, "true", "true", 0.9, 0.1, literature) + "," + String.format(row, "false", "true", 0.9, 0.1, literature)
				+ "," + String.format(row, "true", "false", 0.2, 0.8, "%s") + "," + String.format(row, "false", "false", 0.2, 0.8, "");
		for (String third : new String[] { "", literature }) {
			ok("set_cpt", "{'node': 'Alarm', 'source': 'user', 'reference': 'Ana', 'rows': [" + rows.replace("%s", third) + "]}");
			String before = ok("get_cpt", "{'node': 'Alarm'}").toString();
			JSONObject result = ok("set_distribution", TEMPERATURE);
			assertEquals(result.toString(), !third.isEmpty(), result.has("notes") && result.get("notes").toString().contains("single rows of Alarm"));
			JSONObject after = ok("get_cpt", "{'node': 'Alarm'}");
			assertEquals("Ana", after.getJSONObject("provenance").getString("reference"));
			assertEquals(64, after.getJSONArray("rows").length());
			for (Object each : after.getJSONArray("rows")) {
				JSONObject one = (JSONObject) each;
				boolean faulty = one.getJSONObject("given").getString("Faulty").equals("true");
				assertEquals(faulty ? 0.9 : 0.2, one.getJSONArray("probabilities").getDouble(0), 1e-6);
				if (faulty) {
					assertEquals("Lee", one.getJSONObject("provenance").getString("reference"));
				} else {
					assertEquals(!third.isEmpty(), one.has("provenance"));
					assertTrue(one.isNull("provenance"));
				}
			}
			ok("undo", null);
			assertEquals(before, ok("get_cpt", "{'node': 'Alarm'}").toString());
			ok("redo", null);
			assertEquals(after.toString(), ok("get_cpt", "{'node': 'Alarm'}").toString());
			ok("undo", null);
		}
	}

	/** Asking for what is there already is no step that undo could take back. */
	@Test
	public void nothingToChange() {
		oven();
		assertFalse(run("set_distribution", TEMPERATURE).isUndoable());
		assertTrue(run("set_distribution", TEMPERATURE.replace("60", "61")).isUndoable());
		String same = "{'node': 'Temperature', 'distribution': 'normal(60, 5)', ";
		for (String change : new String[] { "'bins': 32}", "'bins': 16}", "'edges': [70]}", "'unit': 'F'}", "'type': 'Real[-inf..inf]', 'unit': 'K'}" }) {
			assertTrue(change, run("set_distribution", same + change).isUndoable());
			assertFalse(change, run("set_distribution", same + change).isUndoable());
		}
	}

	/** A refusal says why, and changes nothing. */
	@Test
	public void refusals() {
		oven();
		String[][] calls = {
				{ "{'node': 'Alarm', 'distribution': 'bernoulli(0.5)', 'unit': 'C'}", "Alarm has states" },
				{ "{'node': 'Alarm', 'distribution': 'normal(0, 1)'}", "Alarm: " },
				{ "{'node': 'Smoke', 'distribution': 'case { Faulty = true -> true; else -> false }'}", "Faulty" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'type': 'Real[0..200]'}", "can leave the range" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'type': 'Integer'}", "Real or Int" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'bins': 0}", "at least 1" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'bins': 2.5}", "whole number" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5)', 'bins': 51}", "the limit here is 50" },
				{ "{'node': 'Temperature', 'distribution': 'normal(60, 5'}", "Temperature: " } };
		String before = ok("describe_network", null).getJSONArray("nodes").toString();
		for (String[] call : calls) {
			ActionResult result = run("set_distribution", call[0]);
			assertFalse(call[0], result.isOk());
			assertTrue(result.getError().getMessage(), result.getError().getMessage().contains(call[1]));
			assertEquals(before, ok("describe_network", null).getJSONArray("nodes").toString());
		}
	}

	/** Saved and opened with the actions alone, it gives the same answer. */
	@Test
	public void throughAFile() throws Exception {
		oven();
		double[] expected = posterior(ok("query", "{'targets': ['Faulty'], 'evidence': {'Temperature': {'value': 75}}}"), "Faulty");
		String path = new File(folder.getRoot(), "oven.net").getPath().replace('\\', '/');
		ok("save_network", "{'path': '" + path + "'}");
		JSONObject opened = ok("open_network", "{'path': '" + path + "'}");
		assertTrue(opened.toString(), opened.optJSONArray("warnings") == null || opened.getJSONArray("warnings").length() == 0);
		assertArrayEquals(expected,
				posterior(ok("query", "{'targets': ['Faulty'], 'evidence': {'Temperature': {'value': 75}}}"), "Faulty"), 1e-9);
		Node temperature = session.getNetwork().getNode("Temperature");
		assertEquals("C", NumericNodes.part(temperature).getType().getUnit());
		assertNull(NumericNodes.part(session.getNetwork().getNode("Faulty")));
	}

	/** Arcs first, distributions later: children whose tables nobody filled in yet are no obstacle. */
	@Test
	public void childrenWithDefaultTables() {
		ok("set_distribution", TEMPERATURE);
		assertEquals(32, ok("get_cpt", "{'node': 'Alarm'}").getJSONArray("rows").length());
		assertTrue(session.nodesWithDefaultTables().contains("Alarm"));
		ok("undo", null);
		assertEquals(2, ok("get_cpt", "{'node': 'Alarm'}").getJSONArray("rows").length());
	}

	/** A node whose children have tables that somebody filled in, one column per state, can't become a number with other states. */
	@Test
	public void aChildWithATableOfItsOwn() {
		ok("set_cpt", "{'node': 'Alarm', 'probabilities': [[0.9, 0.1], [0.2, 0.8]]}");
		ActionResult result = run("set_distribution", TEMPERATURE);
		assertFalse(result.isOk());
		assertTrue(result.getError().getMessage(), result.getError().getMessage().contains("Alarm"));
	}
}
