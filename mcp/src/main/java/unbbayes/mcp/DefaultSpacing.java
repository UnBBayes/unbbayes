package unbbayes.mcp;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.NetworkSession;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Keeps the nodes the server places by itself from overlapping once the network is compiled (#1843).
 *
 * <p>The core (4.49.0, from Central) puts default nodes 160 px apart, but a compiled node is a belief card 250 px wide
 * and 54 + 20 px per state high, so a second node's card was drawn over the first's. The core is fixed in 4.50.0
 * ({@code StructureActions.GRID_X} and {@code GRID_Y}); a server release cannot wait for a core release, so this class
 * does the same here: it gives {@code add_node} (alone or in a {@code batch}) the position of the first free cell of a
 * wider grid, and it spreads the grid that {@code create_network} and {@code bayes_update} lay out, but only when two
 * cards of it overlap, so a core that already spaces its nodes is left alone. A position the caller gave with
 * {@code x} and {@code y} is never changed.
 */
final class DefaultSpacing {
	/** A belief card's width in canvas pixels (core: {@code NodeCardSize.MIN_WIDTH}). */
	static final int CARD_WIDTH = 250;
	/** Distance across between default nodes: a card and a gap. */
	static final int GRID_X = CARD_WIDTH + 50;
	/** Distance down between default nodes: a card of eight states (54 + 20 * 8) and a gap. */
	static final int GRID_Y = cardHeight(8) + 40;
	/** The core's old spacing, which {@link #spread} turns into {@link #GRID_X} and {@link #GRID_Y}. */
	private static final int OLD_GRID = 160;
	private static final int ORIGIN_X = 100;
	private static final int ORIGIN_Y = 80;

	private DefaultSpacing() {
	}

	/** The height of a belief card with that many states (core: {@code NodeCardSize.height}). */
	static int cardHeight(int states) {
		return 54 + 20 * states;
	}

	/** Sets {@code x} and {@code y} of an add_node call that has neither, to the first free cell. */
	static void place(NetworkSession session, JSONObject args) {
		List<double[]> taken = occupied(session);
		if (!args.has("x") && !args.has("y")) {
			double[] cell = firstFree(taken);
			args.put("x", cell[0]).put("y", cell[1]);
		}
	}

	/** The same for every add_node of a batch's calls, each one counting the cells the ones before it took. */
	static void place(NetworkSession session, JSONArray calls) {
		List<double[]> taken = occupied(session);
		for (int i = 0; i < calls.length(); i++) {
			JSONObject call = calls.optJSONObject(i);
			if (call == null || !"add_node".equals(call.optString("action"))) {
				continue;
			}
			JSONObject args = call.optJSONObject("args");
			if (args == null) {
				args = new JSONObject();
				call.put("args", args);
			}
			if (args.has("x") || args.has("y")) {
				taken.add(new double[] { args.optDouble("x", 100), args.optDouble("y", 100) });
			} else {
				double[] cell = firstFree(taken);
				args.put("x", cell[0]).put("y", cell[1]);
				taken.add(cell);
			}
		}
	}

	/**
	 * Moves the nodes a create_network or bayes_update laid out to the wider grid, when two of their cards overlap. The
	 * old layout is {@code 100 + 160 * column} by {@code 80 + 160 * level}, so scaling from (100, 80) gives the wide one.
	 */
	static void spread(NetworkSession session) {
		ProbabilisticNetwork net = session.getNetwork();
		if (net == null || !overlaps(net.getNodes())) {
			return;
		}
		for (Node node : net.getNodes()) {
			double x = ORIGIN_X + (node.getPosition().getX() - ORIGIN_X) * GRID_X / OLD_GRID;
			double y = ORIGIN_Y + (node.getPosition().getY() - ORIGIN_Y) * GRID_Y / OLD_GRID;
			node.setPosition(x, y);
		}
	}

	/** True when the belief cards of two of the nodes would overlap. */
	static boolean overlaps(List<Node> nodes) {
		for (int i = 0; i < nodes.size(); i++) {
			for (int j = i + 1; j < nodes.size(); j++) {
				Node a = nodes.get(i);
				Node b = nodes.get(j);
				double ax = a.getPosition().getX();
				double ay = a.getPosition().getY();
				double bx = b.getPosition().getX();
				double by = b.getPosition().getY();
				boolean apart = ax + CARD_WIDTH <= bx || bx + CARD_WIDTH <= ax
						|| ay + cardHeight(a.getStatesSize()) <= by || by + cardHeight(b.getStatesSize()) <= ay;
				if (!apart) {
					return true;
				}
			}
		}
		return false;
	}

	private static List<double[]> occupied(NetworkSession session) {
		List<double[]> ret = new ArrayList<double[]>();
		ProbabilisticNetwork net = session.getNetwork();
		if (net != null) {
			for (Node node : net.getNodes()) {
				ret.add(new double[] { node.getPosition().getX(), node.getPosition().getY() });
			}
		}
		return ret;
	}

	/** The first cell, left to right and top to bottom, five to a row, with no node within half a cell of it. */
	private static double[] firstFree(List<double[]> taken) {
		for (int cell = 0;; cell++) {
			double x = ORIGIN_X + GRID_X * (cell % 5);
			double y = ORIGIN_Y + GRID_Y * (cell / 5);
			boolean free = true;
			for (double[] other : taken) {
				free &= Math.abs(other[0] - x) > GRID_X / 2 || Math.abs(other[1] - y) > GRID_Y / 2;
			}
			if (free) {
				return new double[] { x, y };
			}
		}
	}
}
