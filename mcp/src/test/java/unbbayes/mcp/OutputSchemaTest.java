package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Every tool declares an {@code outputSchema} (#1011), and the real result of every tool, a success and a
 * failure, conforms to it. The validator below handles the subset of JSON Schema the schemas use: type (one or
 * several), properties, required and items.
 */
public class OutputSchemaTest {

	/** The problems of a value against a schema, each naming the path. */
	static List<String> validate(Object value, JSONObject schema, String path) {
		List<String> problems = new ArrayList<String>();
		Object type = schema.opt("type");
		if (type != null && !typeMatches(value, type)) {
			problems.add(path + ": expected " + type + " but got " + describe(value));
			return problems;
		}
		if (value instanceof JSONObject) {
			JSONObject object = (JSONObject) value;
			JSONArray required = schema.optJSONArray("required");
			for (int i = 0; required != null && i < required.length(); i++) {
				if (!object.has(required.getString(i))) {
					problems.add(path + ": missing " + required.getString(i));
				}
			}
			JSONObject properties = schema.optJSONObject("properties");
			for (int i = 0; properties != null && i < properties.names().length(); i++) {
				String name = properties.names().getString(i);
				if (object.has(name)) {
					problems.addAll(validate(object.get(name), properties.getJSONObject(name), path + "." + name));
				}
			}
		}
		if (value instanceof JSONArray && schema.has("items")) {
			JSONArray array = (JSONArray) value;
			for (int i = 0; i < array.length(); i++) {
				problems.addAll(validate(array.get(i), schema.getJSONObject("items"), path + "[" + i + "]"));
			}
		}
		return problems;
	}

	private static boolean typeMatches(Object value, Object type) {
		if (type instanceof JSONArray) {
			for (int i = 0; i < ((JSONArray) type).length(); i++) {
				if (typeMatches(value, ((JSONArray) type).getString(i))) {
					return true;
				}
			}
			return false;
		}
		switch ((String) type) {
		case "string": return value instanceof String;
		case "number": return value instanceof Number;
		case "boolean": return value instanceof Boolean;
		case "array": return value instanceof JSONArray;
		case "object": return value instanceof JSONObject;
		case "null": return value == JSONObject.NULL;
		default: return true;
		}
	}

	private static String describe(Object value) {
		return value == JSONObject.NULL ? "null" : value.getClass().getSimpleName() + " " + value;
	}

	private McpTools tools;
	private final Set<String> succeeded = new HashSet<String>();
	private final Set<String> failed = new HashSet<String>();

	/** Calls the tool, checks the result against its schema, and returns it. */
	private JSONObject call(String name, String args) {
		JSONObject result = tools.call(name, new JSONObject(args.replace('\'', '"')));
		JSONObject schema = McpOutputSchemas.of(name);
		assertNotNull("no outputSchema for " + name, schema);
		List<String> problems = validate(result, schema, name);
		assertTrue(problems + " in " + result, problems.isEmpty());
		(result.getBoolean("ok") ? succeeded : failed).add(name);
		return result;
	}

	private JSONObject ok(String name, String args) {
		JSONObject result = call(name, args);
		assertTrue(name + " failed: " + result, result.getBoolean("ok"));
		return result;
	}

	/** Every offered tool has an outputSchema in tools/list, an object with a required ok. */
	@Test
	public void everyToolListsAnOutputSchema() {
		tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		JSONArray definitions = tools.definitions();
		for (int i = 0; i < definitions.length(); i++) {
			JSONObject definition = definitions.getJSONObject(i);
			JSONObject schema = definition.optJSONObject("outputSchema");
			assertNotNull(definition.getString("name") + " has no outputSchema", schema);
			assertEquals("object", schema.getString("type"));
			assertEquals("ok", schema.getJSONArray("required").getString(0));
			assertNotNull(schema.getJSONObject("properties").getJSONObject("data"));
		}
		// ...and no schema for a tool that is not served
		Set<String> served = new HashSet<String>();
		for (int i = 0; i < definitions.length(); i++) {
			served.add(definitions.getJSONObject(i).getString("name"));
		}
		Set<String> declared = new HashSet<String>(McpOutputSchemas.all().keySet());
		declared.removeAll(McpTools.LEARNING_TOOLS); // served only with the Learning jar; LearningIT checks them
		assertEquals(served, declared);
	}

	/** Every tool is run, so its real result is checked against the schema, and a failure's too. */
	@Test
	public void theRealResultOfEveryToolConformsToItsSchema() {
		tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		ok("open_network", "{'path':'asia.net'}");
		ok("describe_network", "{}");
		ok("get_cpt", "{'node':'L'}");
		ok("check_network", "{}");
		ok("compile", "{}");
		ok("junction_tree", "{}");
		ok("set_evidence", "{'evidence':{'X':'yes'}}");
		ok("query", "{'targets':['L']}");
		ok("evidence_impact", "{'target':'L','state':'yes'}");
		ok("query_scenarios", "{'scenarios':[{'X':'yes'},{'X':'no'}],'targets':['L']}");
		// #2589: asia has no ranges, so every table is listed as a point
		ok("bounds", "{'node':'L'}");
		ok("d_separated", "{'x':'A','y':['S']}");
		ok("clear_evidence", "{}");
		ok("evaluate", "{'target':'L','evidence':['X','S']}");
		ok("suggest_cpt", "{'node':'L','probabilities':[[0.1,0.9],[0.2,0.8]]}");
		ok("set_cpt", "{'node':'S','probabilities':[[0.5,0.5]]}");
		ok("set_cpt_noisy_or", "{'node':'B','state':'yes','causes':[{'parent':'S','state':'yes','probability':0.3}],'leak':0.1}");
		ok("set_cpt_from_counts", "{'node':'S','counts':[{'given':{},'state':'yes','count':10},{'given':{},'state':'no','count':20}]}");
		// #2803: a number in the network, and #3360: no P(evidence) once its value was observed, in all three tools that give one
		ok("add_node", "{'name':'Heat','states':['a','b']}");
		ok("add_edge", "{'from':'S','to':'Heat'}");
		JSONObject number = ok("set_distribution", "{'node':'Heat','type':'Real[0..200]','unit':'C','edges':[50],"
				+ "'distribution':'case { S = yes -> uniform(0, 100); else -> uniform(50, 200) }'}").getJSONObject("data");
		assertEquals("C", number.getJSONObject("number").getString("unit"));
		ok("get_cpt", "{'node':'Heat'}");
		ok("describe_network", "{}");
		assertTrue(ok("set_evidence", "{'evidence':{'Heat':{'value':75}}}").getJSONObject("data").isNull("probabilityOfEvidence"));
		assertTrue(ok("query", "{'targets':['S']}").getJSONObject("data").isNull("probabilityOfEvidence"));
		assertTrue(ok("query_scenarios", "{'scenarios':[{'Heat':{'value':75}}],'targets':['S']}").getJSONObject("data")
				.getJSONArray("scenarios").getJSONObject(0).isNull("probabilityOfEvidence"));
		ok("query", "{'targets':['Heat'],'evidence':{'Heat':{'range':[40,80]}}}");
		ok("clear_evidence", "{}");
		ok("remove_node", "{'name':'Heat'}");
		ok("add_node", "{'name':'Z','states':['a','b']}");
		ok("add_edge", "{'from':'S','to':'Z'}");
		ok("remove_edge", "{'from':'S','to':'Z'}");
		ok("rename_node", "{'name':'Z','new_name':'Zed'}");
		ok("set_states", "{'name':'Zed','states':['a','b','c']}");
		ok("move_node", "{'name':'Zed','x':10,'y':20}");
		// #1729: the whole network is laid out; Zed at (10, 20) is sure to move, so "moved" has entries
		ok("layout_network", "{}");
		ok("set_explanation", "{'name':'Zed','description':'hi','explanation':true}");
		ok("set_node_color", "{'name':'Zed','color':'#ff0000'}");
		ok("set_hierarchy", "{'hierarchy':['X',{'folder':'F','items':['S']}]}");
		ok("rename_network", "{'name':'Asia2'}");
		ok("remove_node", "{'name':'Zed'}");
		ok("undo", "{}");
		ok("redo", "{}");
		ok("batch", "{'actions':[{'action':'add_node','args':{'name':'Q','states':['a','b']}}]}");
		ok("save_network", "{'path':'output-schema-test.net'}");
		ok("new_network", "{'name':'N2'}");
		ok("create_network", "{'name':'Flu','nodes':[{'name':'Flu','states':['yes','no'],'cpt':[[0.1,0.9]]}]}");
		// #2286: the optional lists of create_network's result, filled: a node with no table (defaultTables, defaultTableReasons),
		// a table with a row left out (defaultRows) and an arc refused (refusedArcs); Claude Desktop validated this and rejected it
		JSONObject partial = ok("create_network", "{'name':'Partial','nodes':["
				+ "{'name':'A','states':['y','n']},"
				+ "{'name':'B','states':['y','n'],'parents':['A'],'cpt':[{'given':{'A':'y'},'probabilities':[0.9,0.1]}]},"
				+ "{'name':'C','states':['y','n'],'parents':['B'],'cpt':[[0.5,0.5],[0.5,0.5]]}]}");
		assertEquals("A", partial.getJSONObject("data").getJSONArray("defaultTables").getString(0));
		assertTrue(partial.getJSONObject("data").getJSONObject("defaultTableReasons").has("A"));
		assertTrue(partial.getJSONObject("data").getJSONArray("defaultRows").length() > 0);
		// a create_network that fails leaves the network that was open as it was: nothing is created (#2286)
		JSONObject refused = call("create_network", "{'name':'Broken','nodes':[{'name':'X','states':['y','n'],'cpt':[[0.9,0.5]]}]}");
		assertTrue(!refused.getBoolean("ok"));
		assertEquals("Partial", ok("describe_network", "{}").getJSONObject("data").getString("name"));
		ok("bayes_update", "{'prior':0.01,'results':[{'sensitivity':0.9,'false_positive_rate':0.1,'result':'positive'}]}");
		ok("open_network", "{'path':'car_buyer.net'}");
		ok("expected_utilities", "{}");
		// a failure is a result too, and the same schema holds
		JSONObject failure = call("query", "{'targets':['nope']}");
		assertTrue(!failure.getBoolean("ok"));
		call("open_network", "{'path':'no-such-file.net'}");
		call("describe_network", "{'network':'n99'}");
		java.io.File saved = new java.io.File(Fixtures.path("output-schema-test.net"));
		saved.delete();

		Set<String> all = new HashSet<String>(McpOutputSchemas.all().keySet());
		all.removeAll(succeeded);
		all.removeAll(McpTools.LEARNING_TOOLS); // LearningIT runs these, with the real learner
		assertTrue("tools whose success was not checked: " + all, all.isEmpty());
	}

	/** The validator itself: a wrong type or a missing required property is a problem. */
	@Test
	public void theValidatorCatchesAWrongShape() {
		JSONObject schema = McpOutputSchemas.of("query");
		assertTrue(!validate(new JSONObject("{'ok':'yes'}".replace('\'', '"')), schema, "q").isEmpty());
		assertTrue(!validate(new JSONObject("{'ok':true,'data':{'posteriors':[{'node':'A','probabilities':['x']}],'evidence':{}}}".replace('\'', '"')),
				schema, "q").isEmpty());
		assertTrue(validate(new JSONObject("{'ok':true,'data':{'posteriors':[],'evidence':{}}}".replace('\'', '"')), schema, "q").isEmpty());
	}
}
