package unbbayes.actions;

import java.io.File;

import javax.swing.undo.UndoManager;

import org.json.JSONObject;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The desktop's way to the interval answers (issue #2589, C4): the bounds display under the evidence tree asks
 * here, and this class asks {@link IntervalBounds#answer}, the code the {@code bounds} action and the MCP tool use.
 * So the window gets the same numbers and the same refusals (a soft or likelihood finding, a stale one, evidence
 * that may have probability 0) as an assistant would.
 * <p>
 * The desktop keeps no provenance of its own: the ranges live in the side file {@code <file>.provenance.json}
 * that {@code save_network} writes (#735). This class reads that file onto a copy of the window's network, so
 * an edit made in the window since the save is handled as {@code open_network} handles it: a table whose layout
 * or numbers no longer match its record loses its ranges and is named in {@code tablesAsPoints}.
 * <p>
 * Every call works on its own new session and never touches the window's network; the caller passes a copy.
 */
public final class WindowBounds {

	private WindowBounds() {
	}

	/**
	 * A session on {@code copy} with the ranges of the side file next to {@code networkFile}, if there is one.
	 *
	 * @param copy        a copy of the window's network (it is used, not copied again)
	 * @param networkFile the window's file, or null for a network never saved
	 * @return the session; a side file that cannot be read, or parts of it that no longer fit, give no ranges, as
	 *         {@code open_network} reads them (its warnings are not shown here: the answer's {@code tablesAsPoints}
	 *         says why a table is a point)
	 */
	private static NetworkSession session(ProbabilisticNetwork copy, File networkFile) {
		NetworkSession session = new NetworkSession(copy, new UndoManager(), null);
		if (networkFile != null) {
			session.replaceNetwork(copy, networkFile);
			Provenance.read(session, networkFile);
		}
		return session;
	}

	/**
	 * True if a provenance side file ({@code <file>.provenance.json}) is next to {@code networkFile}: a cheap check
	 * on the Swing thread, so a window without one never copies its network to look for ranges (review of #2821).
	 *
	 * @param networkFile the window's file, or null for a network never saved
	 */
	public static boolean hasSideFile(File networkFile) {
		return networkFile != null && Provenance.hasSideFile(networkFile);
	}

	/**
	 * True if some table of the network has a range in the side file (whether or not it still fits the table).
	 * The display stays out of the way of every network that has none.
	 *
	 * @param copy        a copy of the window's network
	 * @param networkFile the window's file, or null
	 */
	public static boolean hasRanges(ProbabilisticNetwork copy, File networkFile) {
		if (networkFile == null) {
			return false;
		}
		return IntervalProvenance.of(session(copy, networkFile)).hasRanges();
	}

	/**
	 * The bounds of one chance node of the window, given the window's findings.
	 *
	 * @param copy        a copy of the window's network, without findings
	 * @param networkFile the window's file, or null
	 * @param findings    the window's findings, as {@code set_evidence} takes them ({@code {"Node": "state"}}, or
	 *                    {@code {"Node": {"likelihood": [...]}}} for soft evidence, which the bounds refuse)
	 * @param node        the chance node to bound
	 * @return the {@code bounds} action's result: on success its data and summary, otherwise its error
	 */
	public static ActionResult answer(ProbabilisticNetwork copy, File networkFile, JSONObject findings, String node) {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = session(copy, networkFile);
		if (findings != null && findings.length() > 0) {
			ActionResult set = actions.run(session, "set_evidence", new JSONObject().put("evidence", findings));
			if (!set.isOk()) {
				return set;
			}
		}
		return actions.run(session, "bounds", new JSONObject().put("node", node));
	}
}
