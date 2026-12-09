package unbbayes.web.network;

import java.awt.geom.Point2D;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.prs.Node;

/**
 * A network's whole state as one JSON document, for a client that starts from scratch
 * (issue #765): {@code {networkId, version, name, nodes, edges, hierarchy?, evidence, defaultTables,
 * dataNotice}} (the hierarchy of folders only while it has one, #969), where each node has {@code name, type, states, parents, children, description?,
 * x, y} and, for a chance node, {@code table: {rows: [{given, probabilities}], defaultTable}} in
 * {@code get_cpt}'s row order. It is built from the action layer's own reads, so it says what
 * {@code describe_network} and {@code get_cpt} say.
 */
final class NetworkState {

	private NetworkState() {
	}

	/** The state of the session's network at {@code version}; {@code name} is null and lists are empty before {@code new_network}. */
	static JSONObject of(ActionRegistry actions, NetworkSession session, String networkId, long version) {
		JSONObject ret = new JSONObject().put("networkId", networkId).put("version", version);
		if (session.getNetwork() == null) {
			return ret.put("name", JSONObject.NULL).put("nodes", new JSONArray()).put("edges", new JSONArray())
					.put("evidence", new JSONObject()).put("defaultTables", new JSONArray());
		}
		JSONObject described = read(actions, session, "describe_network", null);
		ret.put("name", described.get("name"));
		JSONArray nodes = described.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject entry = nodes.getJSONObject(i);
			Node node = session.getNetwork().getNode(entry.getString("name"));
			Point2D.Double position = node.getPosition();
			entry.put("x", position.getX()).put("y", position.getY());
			if ("chance".equals(entry.getString("type")) || "utility".equals(entry.getString("type"))) {
				JSONObject table = read(actions, session, "get_cpt", new JSONObject().put("node", node.getName()));
				entry.put("table", new JSONObject().put("rows", table.get("rows")).put("defaultTable",
						table.getBoolean("defaultTable")));
			}
		}
		ret.put("nodes", nodes);
		ret.put("edges", described.get("edges"));
		if (described.has("hierarchy")) {
			ret.put("hierarchy", described.get("hierarchy"));
		}
		ret.put("evidence", described.get("evidence"));
		ret.put("defaultTables", described.get("defaultTables"));
		ret.put("dataNotice", described.opt("dataNotice"));
		return ret;
	}

	private static JSONObject read(ActionRegistry actions, NetworkSession session, String action, JSONObject args) {
		ActionResult result = actions.run(session, action, args);
		if (!result.isOk()) {
			throw new IllegalStateException(action + " failed while reading the state: " + result.getError().getMessage());
		}
		return result.getData();
	}
}
