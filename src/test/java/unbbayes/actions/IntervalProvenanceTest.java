package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.BoundsResult;
import unbbayes.prs.bn.PosteriorBounds;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.RowRanges;

/**
 * C3 of the interval answers (issue #2588): the provenance ranges of a session become the {@link RowRanges} of
 * {@link PosteriorBounds}, ranges survive save and open, and the answer names the tables whose ranges it used and
 * the tables it treated as points.
 */
public class IntervalProvenanceTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The disease-test network with a literature range on the test's sensitivity row and none on the other. */
	private void rangedDiseaseTest() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
				+ "'reference': 'doi:10.1/prev', 'range': [0.005, 0.02]}");
		ok("set_cpt", "{'node': 'Test', 'source': 'llm', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'source': 'literature', "
				+ "'reference': 'doi:10.1000/182', 'range': [0.85, 0.95]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
	}

	private static ProbabilisticNode node(IntervalProvenanceTest t, NetworkSession s, String name) {
		return (ProbabilisticNode) s.getNetwork().getNode(name);
	}

	/** The ranged rows become ranges, rows without one stay points, and the report names both kinds. */
	@Test
	public void rangedRowsBecomeRangesAndTheRestArePoints() {
		rangedDiseaseTest();
		IntervalProvenance mapped = IntervalProvenance.of(session);
		// Disease: the table's range covers its one row; Test: only the "Disease = yes" row has one
		assertEquals(2, mapped.getRanges().size());
		assertEquals(java.util.Arrays.asList("Disease", "Test"), mapped.rangedTables());
		assertTrue(mapped.pointTables().isEmpty());

		ProbabilisticNetwork net = session.getNetwork();
		BoundsResult bounds = PosteriorBounds.compute(net, node(this, session, "Disease"),
				Collections.singletonMap(node(this, session, "Test"), 0), mapped.getRanges());
		// with the prevalence in [0.005, 0.02] and the sensitivity in [0.85, 0.95], P(Disease|positive) is an interval around 0.1538
		assertTrue(bounds.toString(), bounds.getLower(0) < 0.1538 && bounds.getUpper(0) > 0.1538);

		JSONObject report = mapped.report(bounds);
		JSONArray used = report.getJSONArray("tablesUsed");
		assertEquals(report.toString(), 2, used.length());
		JSONObject test = null;
		for (int i = 0; i < used.length(); i++) {
			if (used.getJSONObject(i).getString("node").equals("Test")) {
				test = used.getJSONObject(i);
			}
		}
		JSONObject row = test.getJSONArray("rows").getJSONObject(0);
		assertEquals("yes", row.getJSONObject("given").getString("Disease"));
		assertEquals("literature", row.getString("source"));
		assertEquals("doi:10.1000/182", row.getString("reference"));
		assertEquals(0.85, row.getJSONArray("range").getDouble(0), EPS);
		assertEquals(1, test.getJSONArray("rows").length());
		assertEquals(0, report.getJSONArray("tablesAsPoints").length());
	}

	/** A table with no provenance, or one with a source but no range, is named as a point, with the reason. */
	@Test
	public void tablesWithoutRangesAreNamedAsPoints() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'user'}"); // source, no range
		IntervalProvenance mapped = IntervalProvenance.of(session);
		assertTrue(mapped.getRanges().isEmpty());
		Map<String, String> points = mapped.pointTables();
		assertEquals(IntervalProvenance.NO_RANGE, points.get("Disease"));
		assertEquals(IntervalProvenance.NO_PROVENANCE, points.get("Test"));
		JSONObject report = mapped.report(PosteriorBounds.compute(session.getNetwork(), node(this, session, "Disease"),
				Collections.<ProbabilisticNode, Integer>emptyMap(), mapped.getRanges()));
		assertEquals(2, report.getJSONArray("tablesAsPoints").length());
		assertEquals(0, report.getJSONArray("tablesUsed").length());
		// no ranges: the interval is the ordinary posterior
		BoundsResult plain = PosteriorBounds.compute(session.getNetwork(), node(this, session, "Disease"),
				Collections.<ProbabilisticNode, Integer>emptyMap(), mapped.getRanges());
		assertEquals(0.01, plain.getLower(0), EPS);
		assertEquals(0.01, plain.getUpper(0), EPS);
	}

	/** A table changed after its provenance was recorded loses its ranges, and the report says why. */
	@Test
	public void aStaleProvenanceIsNamedNotSilentlyDropped() {
		rangedDiseaseTest();
		ok("add_node", "{'name': 'Season', 'states': ['winter', 'summer']}");
		ok("add_edge", "{'from': 'Season', 'to': 'Test'}"); // Test's table has another layout now
		IntervalProvenance mapped = IntervalProvenance.of(session);
		assertEquals(IntervalProvenance.STALE, mapped.pointTables().get("Test"));
		assertEquals(java.util.Collections.singletonList("Disease"), mapped.rangedTables());
	}

	/** The ranges are what the side file stores: after save and open the same ranges and the same report come back. */
	@Test
	public void rangesSurviveSaveAndOpen() throws Exception {
		rangedDiseaseTest();
		File file = new File(folder.getRoot(), "ranged.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		NetworkSession fresh = new NetworkSession();
		ActionResult opened = actions.run(fresh, "open_network", json("{'path': '" + file.getPath() + "'}"));
		assertTrue(opened.toString(), opened.isOk());
		IntervalProvenance before = IntervalProvenance.of(session);
		IntervalProvenance after = IntervalProvenance.of(fresh);
		assertEquals(before.getRanges().size(), after.getRanges().size());
		assertEquals(before.rangedTables(), after.rangedTables());
		assertEquals(before.pointTables(), after.pointTables());
		BoundsResult b = PosteriorBounds.compute(session.getNetwork(), node(this, session, "Disease"),
				Collections.singletonMap(node(this, session, "Test"), 0), before.getRanges());
		BoundsResult a = PosteriorBounds.compute(fresh.getNetwork(), (ProbabilisticNode) fresh.getNetwork().getNode("Disease"),
				Collections.singletonMap((ProbabilisticNode) fresh.getNetwork().getNode("Test"), 0), after.getRanges());
		assertEquals(b.getLower(0), a.getLower(0), EPS);
		assertEquals(b.getUpper(0), a.getUpper(0), EPS);
		assertEquals(before.report(b).toString(), after.report(a).toString());
	}

	/**
	 * Row numbers: with two parents, the range set on the row "A=second, B=first" lands on that row of the
	 * engine's numbering, so the bounds move when exactly that row is the one the evidence selects.
	 */
	@Test
	public void rowNumbersAgreeWithTheEnginesForTwoParents() {
		ok("new_network", "{'name': 'TwoParents'}");
		ok("add_node", "{'name': 'A', 'states': ['first', 'second']}");
		ok("add_node", "{'name': 'B', 'states': ['first', 'second', 'third']}");
		ok("add_node", "{'name': 'C', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.5, 0.5]}");
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.2, 0.3, 0.5]}");
		StringBuilder rows = new StringBuilder();
		for (String a : new String[] { "first", "second" }) {
			for (String b : new String[] { "first", "second", "third" }) {
				boolean ranged = a.equals("second") && b.equals("first");
				rows.append(rows.length() == 0 ? "" : ",").append("{'given': {'A': '").append(a).append("', 'B': '")
						.append(b).append("'}, 'probabilities': [0.4, 0.6]").append(ranged ? ", 'source': 'user', 'range': [0.1, 0.7]" : "").append('}');
			}
		}
		ok("set_cpt", "{'node': 'C', 'rows': [" + rows + "]}");
		IntervalProvenance mapped = IntervalProvenance.of(session);
		assertEquals(1, mapped.getRanges().size());
		ProbabilisticNode a = node(this, session, "A");
		ProbabilisticNode b = node(this, session, "B");
		ProbabilisticNode c = node(this, session, "C");
		// no ranged row matters when A=first: P(C=yes | A=first, B=first) is the point 0.4
		java.util.Map<ProbabilisticNode, Integer> first = new java.util.LinkedHashMap<ProbabilisticNode, Integer>();
		first.put(a, 0);
		first.put(b, 0);
		BoundsResult pointRow = PosteriorBounds.compute(session.getNetwork(), c, first, mapped.getRanges());
		assertEquals(0.4, pointRow.getLower(0), EPS);
		assertEquals(0.4, pointRow.getUpper(0), EPS);
		// the ranged row is "A=second, B=first": that evidence gives its range
		java.util.Map<ProbabilisticNode, Integer> ranged = new java.util.LinkedHashMap<ProbabilisticNode, Integer>();
		ranged.put(a, 1);
		ranged.put(b, 0);
		BoundsResult rangedRow = PosteriorBounds.compute(session.getNetwork(), c, ranged, mapped.getRanges());
		assertEquals(0.1, rangedRow.getLower(0), EPS);
		assertEquals(0.7, rangedRow.getUpper(0), EPS);
		assertFalse(mapped.report(rangedRow).getJSONArray("tablesUsed").length() == 0);
	}
}
