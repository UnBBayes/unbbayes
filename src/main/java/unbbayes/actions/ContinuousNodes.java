package unbbayes.actions;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * Describes the continuous (Gaussian) nodes of a hybrid network as plain data (#1206). Continuous
 * nodes are read-only in the actions and in the web editor: they are listed with their
 * distribution so a client can draw them, but no action edits them or sets evidence on them.
 *
 * <p>
 * A continuous node's distribution is, for each combination of states of its discrete parents,
 * {@code sum(constant[i] * parent[i]) + N(mean, variance)} over its continuous parents.
 */
final class ContinuousNodes {

	private ContinuousNodes() {
	}

	/** True for a continuous node, which the actions only read. */
	static boolean is(Node node) {
		return node instanceof ContinuousNode;
	}

	/**
	 * The distribution of a continuous node as JSON: {@code kind} ("normal"), the names of its
	 * {@code discreteParents} and {@code continuousParents} (the order the constants follow), and
	 * one entry in {@code functions} per combination of discrete-parent states, with that
	 * {@code given} combination (parent name to state name), the {@code mean}, the
	 * {@code variance} and one {@code constants} value per continuous parent.
	 */
	static JSONObject distribution(ContinuousNode node) {
		CNNormalDistribution normal = node.getCnNormalDistribution();
		// Not refreshParents(): it rebuilds the functions and would reset the values the file gave.
		List<Node> discrete = normal.getDiscreteParentList();
		List<Node> continuous = normal.getContinuousParentList();
		JSONObject ret = new JSONObject().put("kind", "normal");
		ret.put("discreteParents", new JSONArray(NetworkSession.names(discrete)));
		ret.put("continuousParents", new JSONArray(NetworkSession.names(continuous)));
		JSONArray functions = new JSONArray();
		for (int f = 0; f < normal.functionSize(); f++) {
			int[] coordinate = normal.getMultidimensionalCoord(f);
			JSONObject given = new JSONObject();
			for (int d = 0; d < discrete.size(); d++) {
				given.put(discrete.get(d).getName(), discrete.get(d).getStateAt(coordinate[d]));
			}
			JSONArray constants = new JSONArray();
			for (int c = 0; c < normal.getConstantListSize(); c++) {
				constants.put(normal.getConstantAt(c, f));
			}
			functions.put(new JSONObject().put("given", given).put("mean", normal.getMean(f))
					.put("variance", normal.getVariance(f)).put("constants", constants));
		}
		ret.put("functions", functions);
		return ret;
	}
}
