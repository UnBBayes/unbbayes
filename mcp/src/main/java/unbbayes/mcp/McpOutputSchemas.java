package unbbayes.mcp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The {@code outputSchema} of every tool (#1011): the shape of the {@code structuredContent} a call returns, so a
 * client sees it before the call and can check what comes back.
 * <p>
 * Every result has the same envelope, a success or a failure: {@code ok}, {@code action}, usually the
 * {@code network}'s id, and then either {@code summary} and the tool's own {@code data}, or an {@code error}. A
 * failed call is a result too (with {@code isError} set), and the same schema covers it, so {@code ok} is the
 * only required property and each tool's {@code data} schema lists what a success holds. Properties are typed
 * where the action always sets them, and {@code additionalProperties} stays open: the schemas describe the
 * result, they do not forbid a new field in a later release.
 * <p>
 * Kept here, not in the core's actions, as the cues of {@link McpHints} are (one place for the stdio server and
 * the web server's {@code /mcp}); a test fails when a served tool has no schema, and runs every tool to check its
 * real result against its schema.
 */
public final class McpOutputSchemas {

	private static final Map<String, JSONObject> DATA = new LinkedHashMap<String, JSONObject>();

	// ---- small builders -------------------------------------------------------------------------------------

	private static JSONObject type(String type) {
		return new JSONObject().put("type", type);
	}

	private static JSONObject str() {
		return type("string");
	}

	private static JSONObject num() {
		return type("number");
	}

	private static JSONObject bool() {
		return type("boolean");
	}

	private static JSONObject any() {
		return new JSONObject();
	}

	/** A value that is either null or of this type. */
	private static JSONObject orNull(String type) {
		return new JSONObject().put("type", new JSONArray().put(type).put("null"));
	}

	private static JSONObject list(JSONObject items) {
		return type("array").put("items", items);
	}

	/** A free-form object (node name to finding, state to count, ...). */
	private static JSONObject map() {
		return type("object");
	}

	/** An object with these properties ({@code name, schema, name, schema, ...}); {@code required} lists the names always set. */
	private static JSONObject obj(String required, Object... namesAndSchemas) {
		JSONObject properties = new JSONObject();
		for (int i = 0; i < namesAndSchemas.length; i += 2) {
			properties.put((String) namesAndSchemas[i], namesAndSchemas[i + 1]);
		}
		JSONObject ret = type("object").put("properties", properties);
		JSONArray names = new JSONArray();
		for (String name : required.split(",")) {
			if (!name.trim().isEmpty()) {
				names.put(name.trim());
			}
		}
		if (names.length() > 0) {
			ret.put("required", names);
		}
		return ret;
	}

	private static void put(String tool, JSONObject data) {
		DATA.put(tool, data);
	}

	// ---- shapes several tools share -------------------------------------------------------------------------

	/** One row of a table: the parents' states it is for, and the probabilities (or utilities) of the node's states. */
	private static JSONObject row() {
		return obj("given,probabilities", "given", map(), "probabilities", list(num()));
	}

	/** What a node that is a number says beside its distribution (#2803). */
	private static JSONObject number() {
		return obj("type,bins", "type", str(), "bins", num(), "unit", str(), "edges", list(num()));
	}

	/** What get_cpt, set_cpt, suggest_cpt and set_cpt_from_counts return: the node's table. */
	private static JSONObject table(Object... more) {
		JSONObject ret = obj("node,states,parents,rows,defaultTable", "node", str(), "states", list(str()), "parents", list(str()),
				"parentStates", map(), "rows", list(row()), "defaultTable", bool(), "distribution", str(), "number", number());
		for (int i = 0; i < more.length; i += 2) {
			ret.getJSONObject("properties").put((String) more[i], more[i + 1]);
		}
		return ret;
	}

	/** What follows from the best choices while a decision is open (#627); null when every decision has a finding. */
	private static JSONObject bestPlan() {
		JSONObject node = obj("node,status", "node", str(), "status", str(), "states", list(str()),
				"expectedUtilities", list(orNull("number")), "probabilities", list(num()), "best", list(str()), "results",
				list(obj("given,probability,expectedUtilities,best", "given", map(), "probability", num(),
						"expectedUtilities", list(orNull("number")), "best", list(str()))),
				"assumes", map(), "assumesBestOf", str(), "decision", str());
		return obj("firstOpenDecision,nodes", "firstOpenDecision", str(), "order", str(), "nodes", list(node))
				.put("type", new JSONArray().put("object").put("null"));
	}

	private static JSONObject posterior() {
		return obj("node,probabilities", "node", str(), "states", list(str()), "probabilities", list(num()));
	}

	private static JSONObject node() {
		return obj("name,type,states", "name", str(), "type", str(), "states", list(str()), "description", str(),
				"parents", list(str()), "children", list(str()), "x", num(), "y", num(), "number", number());
	}

	/** The network as describe_network and open_network show it. */
	private static JSONObject network(Object... more) {
		JSONObject ret = obj("name,nodes,edges,compiled,allTablesSet", "name", str(), "file", orNull("string"),
				"nodes", list(node()), "edges", list(obj("from,to", "from", str(), "to", str())), "evidence", map(),
				"compiled", bool(), "allTablesSet", bool(), "defaultTables", list(str()), "undo", any(), "redo", any(),
				"dataNotice", str());
		for (int i = 0; i < more.length; i += 2) {
			ret.getJSONObject("properties").put((String) more[i], more[i + 1]);
		}
		return ret;
	}

	static {
		// start a network
		put("new_network", obj("name", "name", str()));
		put("create_network", obj("name,nodes,arcs", "name", str(), "nodes", num(), "arcs", num(), "refusedArcs", list(any()),
				"defaultTables", list(str()), "defaultTableReasons", map(), "defaultRows", list(any()),
				"check", obj("compiles,count,problems", "compiles", bool(), "count", num(), "problems", list(any()))));
		put("open_network", network("warnings", list(any()), "provenanceFile", orNull("string")));
		put("save_network", obj("path,nodeCount", "path", str(), "nodeCount", num(), "defaultTables", list(str()),
				"provenanceFile", orNull("string"), "provenanceNotSaved", list(any())));
		// look
		put("describe_network", network());
		put("get_cpt", table());
		put("check_network", obj("compiles,count,problems", "compiles", bool(), "count", num(), "problems", list(any())));
		put("junction_tree", obj("cliques,separators", "cliques",
				list(obj("index,nodes,entries", "index", num(), "nodes", list(str()), "entries", num())), "separators",
				list(obj("from,to,nodes", "from", num(), "to", num(), "nodes", list(str()), "entries", num())),
				"log", str(), "logTruncated", bool()));
		// build
		put("add_node", obj("name,states,type", "name", str(), "states", list(str()), "type", str(), "x", num(), "y", num(),
				"defaultTable", bool()));
		put("remove_node", obj("removed", "removed", str(), "childrenChanged", list(any()), "notes", list(str())));
		put("rename_node", obj("name,oldName", "name", str(), "oldName", str()));
		put("set_states", obj("name,states,oldStates", "name", str(), "states", list(str()), "oldStates", list(str()),
				"tablesToReview", list(str()), "notes", list(str())));
		put("add_edge", obj("from,to", "from", str(), "to", str(), "parentsOfChild", list(str()), "rows", num()));
		put("remove_edge", obj("from,to", "from", str(), "to", str()));
		put("move_node", obj("name,x,y", "name", str(), "x", num(), "y", num()));
		put("layout_network", obj("moved", "moved", list(obj("name,x,y", "name", str(), "x", num(), "y", num()))));
		put("set_explanation", obj("name,explanation", "name", str(), "explanation", bool(), "description", str(),
				"phrases", list(any())));
		put("set_hierarchy", obj("hierarchy", "hierarchy", list(any())));
		put("set_node_color", obj("name", "name", str(), "color", orNull("string")));
		put("rename_network", obj("name", "name", str()));
		put("set_cpt", table());
		put("suggest_cpt", table("suggested", bool()));
		put("set_cpt_noisy_or", table());
		put("set_cpt_from_counts", table("countTotal", num(), "rowsWithoutCounts", list(any()), "zeroProbabilities", num(),
				"provenance", map()));
		put("set_distribution", obj("node,states,parents,distribution", "node", str(), "states", list(str()), "parents", list(str()),
				"distribution", str(), "number", number(), "notes", list(str())));
		// learn from data; served only with the Learning plug-in (#736)
		put("load_data", obj("name,rows,missing,columns", "name", str(), "rows", num(), "path", str(), "missing", num(),
				"columns", list(obj("name,states,missing", "name", str(), "states", list(str()), "missing", num()))));
		put("learn_network", network("arcs", list(list(str())), "data", str(), "seconds", num(), "stopped_early", bool(),
				"report", map()));
		put("fit_cpts", obj("fitted,data,ignoredColumns", "fitted", list(str()), "data", str(), "ignoredColumns", list(str()),
				"pseudocount", num(), "prior", str(), "priorNotes", map(), "rowsWithMissingValues", num(),
				"emIterations", num(), "emConverged", bool()));
		// ask
		put("compile", obj("nodes,cliques", "nodes", num(), "cliques", num(), "cliqueTableEntries", num(),
				"defaultTables", list(str()), "notes", list(str())));
		put("set_evidence", obj("evidence", "evidence", map(), "probabilityOfEvidence", orNull("number"), "notes", list(str())));
		put("clear_evidence", obj("evidence", "evidence", map(), "cleared", list(str())));
		put("query", obj("posteriors,evidence", "posteriors", list(posterior()), "evidence", map(),
				"probabilityOfEvidence", orNull("number"), "algorithm", str(), "compiledNow", bool(), "defaultTables", list(str()),
				"notes", list(str())));
		put("bounds", obj("node,states,lower,upper,method", "node", str(), "states", list(str()), "lower", list(num()),
				"upper", list(num()), "method", str(), "vertexCombinations", num(), "rowsDropped", num(), "evidence", map(),
				"tablesUsed", list(obj("node,rows", "node", str(), "rows", list(any()))),
				"tablesNotNeeded", list(obj("node,rows", "node", str(), "rows", list(any()))),
				"tablesAsPoints", list(obj("node,why", "node", str(), "why", str()))));
		put("d_separated", obj("dSeparated,x,y", "dSeparated", bool(), "x", list(str()), "y", list(str()), "z", list(str()),
				"dSeparatedFromX", list(str())));
		put("evidence_impact", obj("target,state,impacts", "target", str(), "state", str(), "prior", num(), "with", num(),
				"biggest", orNull("string"), "pathNodes", list(str()), "evidence", map(), "algorithm", str(),
				"compiledNow", bool(), "impacts", list(obj("node", "node", str(), "finding", str(), "label", str(),
						"with", num(), "without", num(), "difference", num(), "absoluteDifference", num(),
						"direction", str(), "dSeparated", bool(), "morePaths", bool(),
						"paths", list(obj("nodes,text", "nodes", list(str()), "text", str()))))));
		put("query_scenarios", obj("scenarios,targets", "scenarios", list(obj("posteriors,probabilityOfEvidence",
				"probabilityOfEvidence", orNull("number"), "posteriors", list(posterior()))), "targets",
				list(obj("node,states", "node", str(), "states", list(str()))), "notes", list(str())));
		put("expected_utilities", obj("decisions", "decisions", list(obj("node,options,expectedUtilities,best", "node", str(),
				"options", list(str()), "expectedUtilities", list(orNull("number")), "impossible", list(str()), "best", orNull("string"), "bestOptions", list(str()), "fixedByEvidence", bool(),
				"noUtilities", any(), "noBest", any())),
				"bestPlan", bestPlan(), "evidence", map(), "algorithm", str()));
		put("evaluate", obj("target,pcc", "target", str(), "states", list(str()), "pcc", num(), "standardError", num(),
				"sampleSize", num(), "method", str(), "conditions", map(), "confusionMatrix", list(list(num())),
				"impossibleStates", list(str()), "unsampledStates", list(any()), "evidence", list(obj("node,marginalImprovement", "node", str(), "cost", num(),
						"costRate", num(), "individualPcc", num(), "marginalPcc", num(), "marginalImprovement", num()))));
		put("bayes_update", obj("prior,posterior,steps", "prior", num(), "posterior", num(), "probabilityOfEvidence", num(),
				"hypothesis", str(), "source", str(), "assumption", str(), "steps",
				list(obj("test,result,posterior", "test", str(), "result", str(), "posterior", num(),
						"probabilityOfEvidence", num()))));
		// undo
		put("undo", obj("edit", "edit", str(), "notes", list(str())));
		put("redo", obj("edit", "edit", str(), "notes", list(str())));
		put("batch", obj("results", "results", list(obj("action,ok", "action", str(), "ok", bool(), "data", map(),
				"inverse", map()))));
	}

	private McpOutputSchemas() {
	}

	/** The tools that have a schema (read-only). */
	public static Map<String, JSONObject> all() {
		return Collections.unmodifiableMap(DATA);
	}

	/**
	 * The {@code outputSchema} of a tool: the envelope every result has, with the tool's own {@code data}.
	 *
	 * @param tool the tool's name
	 * @return the schema, or null if the tool has none
	 */
	public static JSONObject of(String tool) {
		JSONObject data = DATA.get(tool);
		if (data == null) {
			return null;
		}
		JSONObject error = obj("code,message", "code", str(), "message", str(), "hint", str());
		JSONObject properties = new JSONObject();
		properties.put("ok", bool().put("description", "True when the call worked; false when 'error' says why it did not"));
		properties.put("action", str());
		properties.put("network", orNull("string").put("description", "The id of the network the call acted on or started"));
		properties.put("summary", str().put("description", "One sentence saying what happened, for the user"));
		properties.put("undoable", bool());
		properties.put("inverse", map().put("description", "The call that undoes this one"));
		properties.put("data", new JSONObject(data.toString()));
		properties.put("error", error);
		return type("object").put("properties", properties).put("required", new JSONArray().put("ok"));
	}
}
