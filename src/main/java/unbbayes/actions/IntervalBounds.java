package unbbayes.actions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.bn.BoundsRefusedException;
import unbbayes.prs.bn.BoundsResult;
import unbbayes.prs.bn.PosteriorBounds;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Interval answers, the one place that joins the pieces (issue #2588, C3; #1335): the session's own findings, the
 * ranges of its provenance and {@link PosteriorBounds}.
 * <p>
 * {@link PosteriorBounds#compute} ignores findings set on the network and observes only the {@code evidence} it is
 * given. So the answer to "what is P(query | what the user has observed), given the ranges?" is right only if this
 * class turns the session's current findings ({@link NetworkSession#getEvidence()}) into that argument. The desktop
 * evidence panel and the MCP tool both reach the bounds through here (C4, #2589), so neither can leave the user's
 * evidence out. A finding the bounds cannot use (anything but "the node is in state S") is refused with its name,
 * never skipped, because skipping it would silently give the interval of a different question.
 */
final class IntervalBounds {

	private IntervalBounds() {
	}

	/**
	 * The bounds of one chance node, given the session's current findings and the ranges of its provenance.
	 *
	 * @param session the session whose network, findings and provenance to use
	 * @param queryName the chance node whose states are bounded
	 * @return {@code {"node", "states", "lower", "upper", "method", "vertexCombinations", "rowsDropped", "evidence",
	 *         "tablesUsed", "tablesNotNeeded", "tablesAsPoints"}}; {@code method} is {@code "exact"} or
	 *         {@code "outer"}, the words of the design note's output section
	 * @throws ActionException if the node is not a chance node, the network has a number, a finding is not a hard one, or the bounds
	 *         are refused
	 */
	static JSONObject answer(NetworkSession session, String queryName) throws ActionException {
		ProbabilisticNode query = StructureActions.chanceNode(session, queryName);
		// an interval around an approximate probability would look like a guarantee that it isn't (#2803)
		NumericNodes.requireNoNumber(session.requireNetwork(), "Bounds can't be calculated in");
		Map<ProbabilisticNode, Integer> evidence = hardEvidence(session);
		IntervalProvenance provenance = IntervalProvenance.of(session);
		BoundsResult bounds;
		try {
			bounds = PosteriorBounds.compute(session.requireNetwork(), query, evidence, provenance.getRanges());
		} catch (BoundsRefusedException refused) {
			throw new ActionException(ActionException.BOUNDS_REFUSED, refused.getMessage(), null, refused);
		}
		JSONArray lower = new JSONArray();
		JSONArray upper = new JSONArray();
		for (int s = 0; s < query.getStatesSize(); s++) {
			lower.put(bounds.getLower(s));
			upper.put(bounds.getUpper(s));
		}
		JSONObject ret = provenance.report(bounds);
		ret.put("node", queryName);
		ret.put("states", new JSONArray(NetworkSession.states(query)));
		ret.put("lower", lower);
		ret.put("upper", upper);
		// lower case, as the design note writes it and as the summaries and the desktop display quote it (C4, #2589)
		ret.put("method", bounds.getMethod().name().toLowerCase(java.util.Locale.ROOT));
		ret.put("vertexCombinations", bounds.getVertexCombinations());
		ret.put("rowsDropped", bounds.getDroppedRows().size());
		ret.put("evidence", InferenceActions.evidenceJSON(session.getEvidence()));
		return ret;
	}

	/**
	 * The session's findings as the hard evidence {@link PosteriorBounds} takes.
	 *
	 * @throws ActionException naming the first finding that is not "the node is in state S"
	 */
	static Map<ProbabilisticNode, Integer> hardEvidence(NetworkSession session) throws ActionException {
		Map<ProbabilisticNode, Integer> ret = new LinkedHashMap<ProbabilisticNode, Integer>();
		for (Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			Finding finding = entry.getValue();
			if (finding.getKind() != Finding.Kind.STATE) {
				throw new ActionException(ActionException.BOUNDS_FINDING_NOT_HARD, "Bounds take only findings of the form \""
						+ entry.getKey() + " is in state S\", but " + entry.getKey() + " has: " + finding.describe()
						+ ". Leaving it out would answer a different question.",
						"Remove that finding, or set it as a state, then ask again.");
			}
			ProbabilisticNode node = StructureActions.chanceNode(session, entry.getKey());
			List<String> states = NetworkSession.states(node);
			int index = states.indexOf(finding.getState());
			if (index < 0) {
				throw new ActionException(ActionException.BOUNDS_FINDING_STALE, "The finding on " + entry.getKey() + " names state \""
						+ finding.getState() + "\", which the node no longer has.", "Set the finding again.");
			}
			ret.put(node, index);
		}
		return ret;
	}
}
