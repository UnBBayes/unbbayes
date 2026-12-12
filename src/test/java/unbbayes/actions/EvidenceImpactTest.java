package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

/**
 * Tests of {@code evidence_impact} (issue #722) on asia.net. Every probability it returns is
 * checked against the {@code query} action with the same findings.
 */
public class EvidenceImpactTest extends ActionTestSupport {

	@Before
	public void openAsia() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
	}

	/** P(node = state | evidence) from the query action. */
	private double query(String node, String state, JSONObject evidence) {
		ActionResult result = actions.run(session, "query",
				new JSONObject().put("targets", new JSONArray().put(node)).put("evidence", evidence));
		assertTrue(result.toString(), result.isOk());
		JSONObject posterior = result.getData().getJSONArray("posteriors").getJSONObject(0);
		JSONArray states = posterior.getJSONArray("states");
		for (int i = 0; i < states.length(); i++) {
			if (states.getString(i).equals(state)) {
				return posterior.getJSONArray("probabilities").getDouble(i);
			}
		}
		throw new AssertionError("no state " + state);
	}

	/** The evidence without one node. */
	private static JSONObject without(JSONObject evidence, String node) {
		JSONObject ret = new JSONObject();
		for (Iterator<String> keys = evidence.keys(); keys.hasNext();) {
			String key = keys.next();
			if (!key.equals(node)) {
				ret.put(key, evidence.get(key));
			}
		}
		return ret;
	}

	private static JSONObject impact(JSONObject data, String node) {
		JSONArray impacts = data.getJSONArray("impacts");
		for (int i = 0; i < impacts.length(); i++) {
			if (impacts.getJSONObject(i).getString("node").equals(node)) {
				return impacts.getJSONObject(i);
			}
		}
		throw new AssertionError("no impact for " + node + " in " + impacts);
	}

	private static List<String> pathTexts(JSONObject impact) {
		List<String> ret = new ArrayList<String>();
		JSONArray paths = impact.getJSONArray("paths");
		for (int i = 0; i < paths.length(); i++) {
			ret.add(paths.getJSONObject(i).getString("text"));
		}
		return ret;
	}

	/**
	 * A smoker with an abnormal X-ray and dyspnoea: every "with" and "without" equals query's
	 * answer, the differences are with minus without, the biggest mover comes first, and the
	 * paths are the d-connecting ones given the other findings.
	 */
	@Test
	public void numbersMatchQuery() {
		JSONObject evidence = json("{'S': 'yes', 'X': 'yes', 'D': 'yes'}");
		ActionResult result = actions.run(session, "evidence_impact",
				new JSONObject().put("target", "L").put("state", "yes").put("evidence", evidence));
		assertTrue(result.toString(), result.isOk());
		JSONObject r = result.getData();
		double with = query("L", "yes", evidence);
		assertEquals(with, r.getDouble("with"), 1e-9);
		assertEquals(query("L", "yes", new JSONObject()), r.getDouble("prior"), 1e-9);
		JSONArray impacts = r.getJSONArray("impacts");
		assertEquals(3, impacts.length());
		double previous = Double.MAX_VALUE;
		for (int i = 0; i < impacts.length(); i++) {
			JSONObject impact = impacts.getJSONObject(i);
			double without = query("L", "yes", without(evidence, impact.getString("node")));
			assertEquals(impact.getString("node"), without, impact.getDouble("without"), 1e-9);
			assertEquals(with - without, impact.getDouble("difference"), 1e-6);
			assertEquals(Math.abs(impact.getDouble("difference")), impact.getDouble("absoluteDifference"), 1e-12);
			assertTrue("sorted by size", impact.getDouble("absoluteDifference") <= previous);
			previous = impact.getDouble("absoluteDifference");
			assertFalse(impact.getBoolean("dSeparated"));
		}
		assertEquals(impacts.getJSONObject(0).getString("node"), r.getString("biggest"));
		assertEquals("yes", impact(r, "S").get("finding"));
		assertEquals("Smoker?", impact(r, "S").getString("label"));
		// S is L's parent; it also reaches L through bronchitis and the observed collider D
		assertEquals(java.util.Arrays.asList("S -> L", "S -> B -> D <- E <- L"), pathTexts(impact(r, "S")));
		assertEquals(java.util.Arrays.asList("X <- E <- L"), pathTexts(impact(r, "X")));
		// D <- B <- S -> L is blocked by the observed S
		assertEquals(java.util.Arrays.asList("D <- E <- L"), pathTexts(impact(r, "D")));
		// the biggest mover's path nodes, for the canvas
		assertTrue(r.getJSONArray("pathNodes").toList().contains("L"));
		assertTrue(r.getJSONArray("pathNodes").toList().contains(r.getString("biggest")));
	}

	/** Explaining away: A reaches L only through the observed collider E. */
	@Test
	public void explainingAwayPath() {
		JSONObject r = ok("evidence_impact", "{'target': 'L', 'evidence': {'A': 'yes', 'E': 'yes'}}");
		assertEquals("yes", r.getString("state")); // the first state when omitted
		JSONObject a = impact(r, "A");
		assertFalse(a.getBoolean("dSeparated"));
		assertEquals(java.util.Arrays.asList("A -> T -> E <- L"), pathTexts(a));
		assertEquals("down", a.getString("direction")); // tuberculosis explains E away
		assertEquals(query("L", "yes", json("{'E': 'yes'}")), a.getDouble("without"), 1e-9);
	}

	/** A finding d-separated from the target moves nothing and has no path. */
	@Test
	public void separatedFindingHasNoImpact() {
		JSONObject r = ok("evidence_impact", "{'target': 'S', 'state': 'yes', 'evidence': {'A': 'yes'}}");
		JSONObject a = impact(r, "A");
		assertTrue(a.getBoolean("dSeparated"));
		assertEquals(0, a.getJSONArray("paths").length());
		assertEquals("none", a.getString("direction"));
		assertTrue(r.isNull("biggest"));
		assertEquals(0, r.getJSONArray("pathNodes").length());
	}

	/**
	 * Soft evidence on E (a likelihood) does not screen X off from L: X still moves L, so it is
	 * not d-separated and has its path through E (review of #784). A hard finding on E would block.
	 */
	@Test
	public void softFindingDoesNotBlock() {
		JSONObject r = ok("evidence_impact", "{'target': 'L', 'evidence': {'X': 'yes', 'E': {'likelihood': [0.8, 0.2]}}}");
		JSONObject x = impact(r, "X");
		assertTrue(x.toString(), Math.abs(x.getDouble("difference")) > EvidenceImpact.NO_CHANGE);
		assertFalse(x.toString(), x.getBoolean("dSeparated"));
		assertTrue(x.toString(), pathTexts(x).contains("X <- E <- L"));

		JSONObject hard = impact(ok("evidence_impact", "{'target': 'L', 'evidence': {'X': 'yes', 'E': 'yes'}}"), "X");
		assertTrue(hard.toString(), hard.getBoolean("dSeparated"));
		assertEquals(0, hard.getJSONArray("paths").length());
	}

	/** "Not" one of two states blocks like a state; a likelihood does not. */
	@Test
	public void whichFindingsBlock() {
		unbbayes.prs.Node e = session.getNetwork().getNode("E");
		assertTrue(EvidenceImpact.blocks(e, Finding.state("yes")));
		assertTrue(EvidenceImpact.blocks(e, Finding.notState("yes")));
		assertFalse(EvidenceImpact.blocks(e, Finding.likelihood(0.8, 0.2)));
	}

	/** The session's evidence is used, and neither it nor later queries change. */
	@Test
	public void usesAndKeepsSessionEvidence() {
		ok("set_evidence", "{'evidence': {'X': 'yes'}}");
		double before = query("L", "yes", new JSONObject());
		JSONObject r = ok("evidence_impact", "{'target': 'L', 'evidence': {'S': 'yes'}}");
		assertEquals(2, r.getJSONArray("impacts").length());
		assertEquals(query("L", "yes", json("{'S': 'yes'}")), r.getDouble("with"), 1e-9);
		assertEquals(1, session.getEvidence().size());
		assertEquals("yes", session.getEvidence().get("X").getState());
		assertEquals(before, query("L", "yes", new JSONObject()), 1e-12);
	}

	/** No evidence: nothing to explain. Bad targets fail with the usual codes. */
	@Test
	public void edges() {
		JSONObject r = ok("evidence_impact", "{'target': 'L'}");
		assertEquals(0, r.getJSONArray("impacts").length());
		assertTrue(r.isNull("biggest"));
		fails(ActionException.INVALID_ARGUMENTS, "evidence_impact", "{'target': 'L', 'evidence': {'L': 'yes'}}");
		fails(ActionException.UNKNOWN_NODE, "evidence_impact", "{'target': 'Nope'}");
		fails(ActionException.UNKNOWN_STATE, "evidence_impact", "{'target': 'L', 'state': 'maybe'}");
		fails(ActionException.INVALID_ARGUMENTS, "evidence_impact", "{}");
		assertTrue(actions.get("evidence_impact").isReadOnly());
	}

	/** Path rules on their own: a collider passes only with a finding on it or below it. */
	@Test
	public void colliderRule() {
		NetworkSession s = session;
		unbbayes.prs.Node a = s.getNetwork().getNode("A");
		unbbayes.prs.Node l = s.getNetwork().getNode("L");
		unbbayes.prs.Node x = s.getNetwork().getNode("X");
		List<List<unbbayes.prs.Node>> paths = new ArrayList<List<unbbayes.prs.Node>>();
		assertFalse(EvidenceImpact.activePaths(a, l, new java.util.HashSet<unbbayes.prs.Node>(),
				java.util.Collections.<unbbayes.prs.Node>emptySet(), paths));
		assertTrue(paths.isEmpty());
		// X below the collider E opens it
		EvidenceImpact.activePaths(a, l, java.util.Collections.singleton(x),
				java.util.Collections.<unbbayes.prs.Node>emptySet(), paths);
		assertEquals("A -> T -> E <- L", EvidenceImpact.describe(paths.get(0)));
	}

	/**
	 * The shortest paths are listed even when many longer ones come first in the search (issue
	 * #913). F has eight children M1..M8, each a parent of N1..N8, each a parent of T: 64 paths of
	 * three arcs, more than a depth-first search collected before it sorted. F -> S -> T, two
	 * arcs, is added last, so a depth-first search reaches it last.
	 */
	@Test
	public void listsTheShortestPathsFirstWhenLongOnesComeFirst() {
		ok("new_network", "{'name': 'Dense'}");
		for (String name : new String[] { "F", "T", "S" }) {
			ok("add_node", "{'name': '" + name + "', 'states': ['yes', 'no']}");
		}
		for (int i = 1; i <= 8; i++) {
			ok("add_node", "{'name': 'M" + i + "', 'states': ['yes', 'no']}");
			ok("add_node", "{'name': 'N" + i + "', 'states': ['yes', 'no']}");
		}
		for (int i = 1; i <= 8; i++) {
			ok("add_edge", "{'from': 'F', 'to': 'M" + i + "'}");
		}
		for (int i = 1; i <= 8; i++) {
			for (int j = 1; j <= 8; j++) {
				ok("add_edge", "{'from': 'M" + i + "', 'to': 'N" + j + "'}");
			}
			ok("add_edge", "{'from': 'N" + i + "', 'to': 'T'}");
		}
		ok("add_edge", "{'from': 'F', 'to': 'S'}");
		ok("add_edge", "{'from': 'S', 'to': 'T'}");
		unbbayes.prs.Node f = session.getNetwork().getNode("F");
		unbbayes.prs.Node t = session.getNetwork().getNode("T");
		List<List<unbbayes.prs.Node>> paths = new ArrayList<List<unbbayes.prs.Node>>();
		boolean more = EvidenceImpact.activePaths(f, t, new java.util.HashSet<unbbayes.prs.Node>(),
				java.util.Collections.<unbbayes.prs.Node>emptySet(), paths);
		assertEquals(EvidenceImpact.MAX_PATHS, paths.size());
		assertEquals("F -> S -> T", EvidenceImpact.describe(paths.get(0)));
		for (int i = 1; i < paths.size(); i++) {
			assertTrue("in order of length", paths.get(i - 1).size() <= paths.get(i).size());
		}
		assertTrue("64 more paths of three arcs", more);
	}

	/** Exactly as many paths as listed: none are said to be left out. */
	@Test
	public void saysNothingIsLeftOutWhenAllPathsAreListed() {
		ok("new_network", "{'name': 'Chain'}");
		for (String name : new String[] { "A", "B", "C" }) {
			ok("add_node", "{'name': '" + name + "', 'states': ['yes', 'no']}");
		}
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		List<List<unbbayes.prs.Node>> paths = new ArrayList<List<unbbayes.prs.Node>>();
		boolean more = EvidenceImpact.activePaths(session.getNetwork().getNode("A"), session.getNetwork().getNode("C"),
				new java.util.HashSet<unbbayes.prs.Node>(), java.util.Collections.<unbbayes.prs.Node>emptySet(), paths);
		assertFalse(more);
		assertEquals(2, paths.size());
		assertEquals("A -> C", EvidenceImpact.describe(paths.get(0)));
		assertEquals("A -> B -> C", EvidenceImpact.describe(paths.get(1)));
	}
}
