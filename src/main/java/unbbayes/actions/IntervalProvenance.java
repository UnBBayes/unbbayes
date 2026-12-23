package unbbayes.actions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.BoundsResult;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.RowRanges;

/**
 * Turns the ranges of a session's {@link Provenance} into the {@link RowRanges} that
 * {@link unbbayes.prs.bn.PosteriorBounds} takes, and says in the answer which tables' ranges were used
 * and which tables were treated as points (issue #2588, design {@code docs/design/interval-answers.md}).
 * <p>
 * The engine in {@code unbbayes.prs.bn} knows nothing about provenance, sources or files; this class is the
 * one place that maps one to the other. What it reads:
 * <ul>
 * <li>a table's {@link Provenance#effective(int) effective entry} for each row: the row's own entry, which
 * already inherits the table's source, reference and range, else the table's;</li>
 * <li>its {@code range}: <code>[low, high]</code> for the probability of the node's first state, or one
 * <code>[low, high]</code> per state.</li>
 * </ul>
 * A row without a range is a point (the table's own numbers). A table whose provenance was recorded for another
 * layout (an arc or a state was added or removed since, {@link Provenance#fits}) is read as having none, and the
 * answer says so, because otherwise the interval would silently become the ordinary posterior.
 * <p>
 * The row number of {@link RowRanges#rowOf} and the one of {@link CptLayout} are the same (the table's first
 * parent variable varies fastest in both), which {@code IntervalProvenanceTest} checks on a node with two parents.
 */
final class IntervalProvenance {

	/** Why a table's ranges were not used. */
	static final String NO_PROVENANCE = "no provenance: every row is a point";
	/** The table has a source but no row has a range. */
	static final String NO_RANGE = "no range given: every row is a point";
	/** The provenance no longer fits the table. */
	static final String STALE = "its provenance was recorded for another layout of the table (an arc or a state "
			+ "changed), so its ranges were dropped: every row is a point";

	private final RowRanges ranges;
	/** The ranged rows by node name, with their source, reference and range. */
	private final Map<String, List<JSONObject>> rangedRows;
	/** Chance nodes with no usable range, with the reason. */
	private final Map<String, String> points;

	private IntervalProvenance(RowRanges ranges, Map<String, List<JSONObject>> rangedRows, Map<String, String> points) {
		this.ranges = ranges;
		this.rangedRows = rangedRows;
		this.points = points;
	}

	/**
	 * Reads every chance node of the session's network.
	 *
	 * @param session the session whose provenance to read
	 * @return the ranges and the report of what was used and what is a point
	 */
	static IntervalProvenance of(NetworkSession session) {
		RowRanges.Builder builder = RowRanges.builder();
		Map<String, List<JSONObject>> ranged = new LinkedHashMap<String, List<JSONObject>>();
		Map<String, String> points = new LinkedHashMap<String, String>();
		for (Node node : session.getNetwork().getNodes()) {
			CptLayout layout = Provenance.layoutOrNull(node);
			if (layout == null) {
				continue; // decision and utility nodes have no chance table
			}
			ProbabilisticNode chance = (ProbabilisticNode) node;
			Provenance kept = session.getProvenance(node);
			if (kept == null) {
				points.put(node.getName(), NO_PROVENANCE);
				continue;
			}
			if (!kept.fits(layout)) {
				points.put(node.getName(), STALE);
				continue;
			}
			List<JSONObject> rows = new ArrayList<JSONObject>();
			for (int row = 0; row < layout.getRowCount(); row++) {
				JSONObject entry = kept.effective(row);
				JSONArray range = entry == null ? null : entry.optJSONArray("range");
				if (range == null) {
					continue;
				}
				if (range.length() > 0 && range.get(0) instanceof JSONArray) {
					double[] low = new double[range.length()];
					double[] high = new double[range.length()];
					for (int s = 0; s < low.length; s++) {
						low[s] = range.getJSONArray(s).getDouble(0);
						high[s] = range.getJSONArray(s).getDouble(1);
					}
					builder.perState(chance, row, low, high);
				} else {
					builder.firstState(chance, row, range.getDouble(0), range.getDouble(1));
				}
				JSONObject described = new JSONObject();
				described.put("given", layout.configuration(row));
				described.put("source", entry.optString("source"));
				if (entry.has("reference")) {
					described.put("reference", entry.getString("reference"));
				}
				described.put("range", range);
				rows.add(described);
			}
			if (rows.isEmpty()) {
				points.put(node.getName(), NO_RANGE);
			} else {
				ranged.put(node.getName(), rows);
			}
		}
		return new IntervalProvenance(builder.build(), ranged, points);
	}

	/** @return the ranges to give {@link unbbayes.prs.bn.PosteriorBounds#compute}; empty if every table is a point */
	RowRanges getRanges() {
		return ranges;
	}

	/** @return the names of the tables that have at least one ranged row, in network order */
	List<String> rangedTables() {
		return new ArrayList<String>(rangedRows.keySet());
	}

	/** @return the tables treated as points, with the reason, in network order */
	Map<String, String> pointTables() {
		return new LinkedHashMap<String, String>(points);
	}

	/**
	 * True if some table has ranges, usable or dropped because they no longer fit the table (#2589): the desktop
	 * shows its bounds display only for such a network.
	 */
	boolean hasRanges() {
		return !rangedRows.isEmpty() || points.containsValue(STALE);
	}

	/**
	 * The part of a bounds answer that C3 adds to {@link BoundsResult}'s numbers: which tables' ranges
	 * the bounds used (with each ranged row's source, reference and range), and which tables were treated as
	 * points and why.
	 *
	 * @param result the bounds that were computed from {@link #getRanges()}
	 * @return {@code {"tablesUsed": [...], "tablesNotNeeded": [...], "tablesAsPoints": [...]}}
	 */
	JSONObject report(BoundsResult result) {
		List<String> used = new ArrayList<String>();
		for (RowRanges.RangedRow row : result.getUsedRows()) {
			if (!used.contains(row.getNode().getName())) {
				used.add(row.getNode().getName());
			}
		}
		JSONArray tablesUsed = new JSONArray();
		JSONArray notNeeded = new JSONArray();
		for (Map.Entry<String, List<JSONObject>> e : rangedRows.entrySet()) {
			JSONObject table = new JSONObject();
			table.put("node", e.getKey());
			table.put("rows", new JSONArray(e.getValue()));
			(used.contains(e.getKey()) ? tablesUsed : notNeeded).put(table);
		}
		JSONArray asPoints = new JSONArray();
		for (Map.Entry<String, String> e : points.entrySet()) {
			asPoints.put(new JSONObject().put("node", e.getKey()).put("why", e.getValue()));
		}
		JSONObject ret = new JSONObject();
		ret.put("tablesUsed", tablesUsed);
		// ranged, but the evidence cuts them off from the query or nothing depends on them: not points, not used
		ret.put("tablesNotNeeded", notNeeded);
		ret.put("tablesAsPoints", asPoints);
		return ret;
	}
}
