package unbbayes.actions;

import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * {@code bounds} (issue #2589, C4 of the interval answers, #1335): the lower and the upper probability of each
 * state of a chance node, given the session's findings, over every choice of the table rows inside the ranges
 * their provenance gives ({@code set_cpt}'s {@code range}). Design: {@code docs/design/interval-answers.md}.
 * <p>
 * All the work is in {@link IntervalBounds#answer}, which the desktop's bounds display calls too, so both answer
 * the same question and refuse the same findings (soft, likelihood or stale ones). This class only reads the
 * argument and writes the one-line summary. The summary names the method, because an outer interval read as
 * exact is the failure the design note warns about ("Risk: an outer bound read as exact").
 */
final class Bounds extends AbstractAction {

	Bounds() {
		super("bounds",
				"Returns the lower and the upper probability of each state of a chance node, given the session's "
						+ "findings, over every choice of the table rows inside the ranges their provenance gives "
						+ "(set_cpt's range). 'method' is 'exact' (every corner of the ranges was tried) or 'outer' "
						+ "(too many corners: the interval contains the true one and may be wider). Also says which "
						+ "tables' ranges were used, which were not needed and which were read as points. Takes only "
						+ "findings of the form 'node is in state S'. Changes nothing.",
				Schema.object().required("node", Schema.string("The chance node whose states are bounded")), true);
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		String node = args.string("node");
		JSONObject data = IntervalBounds.answer(session, node);
		return ok(summary(data), data, false);
	}

	/**
	 * One line a reader can quote: the node's first state's interval, the evidence and the method, e.g.
	 * {@code "Disease = yes: between 0.0507 and 0.393 given Test = positive (exact; 2 tables' ranges used)"}.
	 * When no range was used the interval is the ordinary posterior, and the line says so instead of
	 * suggesting an uncertainty that is not there.
	 *
	 * @param data the answer of {@link IntervalBounds#answer}
	 */
	static String summary(JSONObject data) {
		String state = data.getJSONArray("states").getString(0);
		double lower = data.getJSONArray("lower").getDouble(0);
		double upper = data.getJSONArray("upper").getDouble(0);
		JSONObject evidence = data.getJSONObject("evidence");
		StringBuilder sb = new StringBuilder(data.getString("node")).append(" = ").append(state).append(": ");
		int used = data.getJSONArray("tablesUsed").length();
		if (used == 0) {
			sb.append(format(lower));
		} else {
			sb.append("between ").append(format(lower)).append(" and ").append(format(upper));
		}
		sb.append(evidence.length() == 0 ? " with no findings" : " given " + findings(evidence));
		if (used == 0) {
			sb.append(" (no table's range matters here, so this is the ordinary probability)");
		} else {
			sb.append(" (").append(data.getString("method")).append("; ").append(used)
					.append(used == 1 ? " table's range used)" : " tables' ranges used)");
		}
		return sb.toString();
	}

	/** Three significant digits, as the other actions' summaries quote probabilities. */
	private static String format(double p) {
		return String.format(Locale.ROOT, "%.3g", p);
	}

	/** {@code "Test = positive, Age = old"}. */
	private static String findings(JSONObject evidence) {
		StringBuilder sb = new StringBuilder();
		for (String key : evidence.keySet()) {
			Object value = evidence.get(key);
			sb.append(sb.length() == 0 ? "" : ", ").append(key).append(" = ")
					.append(value instanceof JSONArray || value instanceof JSONObject ? value.toString() : value);
		}
		return sb.toString();
	}
}
