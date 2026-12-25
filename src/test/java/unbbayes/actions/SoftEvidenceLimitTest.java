package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

/**
 * Soft evidence is fitted in rounds, and no server can stop that from outside. So an action stops by itself
 * after {@link NetworkSession#setSoftEvidenceLimit a time limit}, which counts for the whole call (#3886).
 */
public class SoftEvidenceLimitTest extends ActionTestSupport {

	private static final String BOTH = "{'Disease': {'soft': [0.3, 0.7]}, 'Test': {'soft': [0.6, 0.4]}}";

	/** Each look at this clock takes one second, so a test counts the looks instead of waiting. */
	private final AtomicLong seconds = new AtomicLong();

	@Before
	public void setUp() {
		buildDiseaseTest();
		session.setClock(() -> Duration.ofSeconds(seconds.getAndIncrement()).toNanos());
		session.setSoftEvidenceLimit(Duration.ZERO);
	}

	/** @return how many seconds an action takes by the clock of this test, without a limit */
	private long secondsOf(String action, String args) {
		session.setSoftEvidenceLimit(Duration.ofDays(1));
		long before = seconds.get();
		ok(action, args);
		session.setSoftEvidenceLimit(Duration.ZERO);
		return seconds.get() - before;
	}

	/** The servers wait 30 s (local MCP server) and 60 s (web server): the action has to answer before that. */
	@Test
	public void theLimitIsBelowTheServers() {
		assertTrue(NetworkSession.DEFAULT_SOFT_EVIDENCE_LIMIT.compareTo(Duration.ofSeconds(30)) < 0);
		assertTrue(NetworkSession.DEFAULT_SOFT_EVIDENCE_LIMIT.compareTo(Duration.ZERO) > 0);
	}

	@Test
	public void aCallOverTheLimitChangesNothing() {
		ok("set_evidence", "{'evidence': {'Disease': {'soft': [0.2, 0.8]}}}");
		String before = ok("query", "{}").toString();
		String evidence = ok("describe_network", "{}").get("evidence").toString();
		session.setSoftEvidenceLimit(Duration.ofSeconds(4));

		ActionException e = fails(ActionException.TIMEOUT, "set_evidence", "{'evidence': " + BOTH + "}");
		assertTrue(e.getMessage(), e.getMessage().contains("after 4.0 s, before every node"));
		assertEquals("Give soft evidence to fewer nodes, or ask for less in one call.", e.getHint());

		session.setSoftEvidenceLimit(Duration.ZERO);
		assertEquals(evidence, ok("describe_network", "{}").get("evidence").toString());
		assertEquals(before, ok("query", "{}").toString());
	}

	/** After a refusal, the same question has its full time again. */
	@Test
	public void theNextCallStartsAgain() {
		String query = "{'evidence': " + BOTH + "}";
		long needed = secondsOf("query", query);
		session.setSoftEvidenceLimit(Duration.ofSeconds(3));
		fails(ActionException.TIMEOUT, "query", query);
		session.setSoftEvidenceLimit(Duration.ofSeconds(needed + 1));
		JSONObject answer = ok("query", query);
		assertArrayEquals(new double[] { 0.3, 0.7 }, posterior(answer, "Disease"), 1e-5);
		assertArrayEquals(new double[] { 0.6, 0.4 }, posterior(answer, "Test"), 1e-5);
	}

	/** One question fits in the limit, but three of them in one call don't: the time isn't counted from zero for each. */
	@Test
	public void theLimitCountsForAllScenariosTogether() {
		String one = "{'scenarios': [" + BOTH + "]}";
		String three = "{'scenarios': [" + BOTH + ", " + BOTH + ", " + BOTH + "]}";
		long needed = secondsOf("query_scenarios", one);
		assertTrue(secondsOf("query_scenarios", three) > needed + 1);
		session.setSoftEvidenceLimit(Duration.ofSeconds(needed + 1));
		ok("query_scenarios", one);
		fails(ActionException.TIMEOUT, "query_scenarios", three);
	}

	@Test
	public void theLimitCountsForAllOfEvidenceImpact() {
		ok("add_node", "{'name': 'Treated', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Test', 'to': 'Treated'}");
		ok("set_cpt", "{'node': 'Treated', 'probabilities': [[0.9, 0.1], [0.2, 0.8]]}");
		ok("set_evidence", "{'evidence': " + BOTH + "}");
		String args = "{'target': 'Treated', 'state': 'yes'}";
		long all = secondsOf("evidence_impact", args);
		long one = secondsOf("query", "{}");
		assertTrue(all + " and " + one, all > one + 1);
		session.setSoftEvidenceLimit(Duration.ofSeconds(one + 1));
		ok("query", "{}");
		fails(ActionException.TIMEOUT, "evidence_impact", args);
	}

	/** A batch is one call: its actions share the time, and if it runs out, none of them counts. */
	@Test
	public void theLimitCountsForAWholeBatch() {
		String set = "{'action': 'set_evidence', 'args': {'evidence': " + BOTH + "}}";
		String one = "{'actions': [" + set + "]}";
		String three = "{'actions': [{'action': 'add_node', 'args': {'name': 'New', 'states': ['a', 'b']}}, " + set + ", " + set + ", "
				+ set + "]}";
		long needed = secondsOf("batch", one);
		ok("clear_evidence", "{}");
		session.setSoftEvidenceLimit(Duration.ofSeconds(needed + 1));
		fails(ActionException.TIMEOUT, "batch", three);
		JSONObject after = ok("describe_network", "{}");
		assertEquals(2, after.getJSONArray("nodes").length());
		assertEquals("{}", after.get("evidence").toString());
	}

	/** Evidence of the other kinds isn't fitted, so the limit doesn't touch it. */
	@Test
	public void otherEvidenceHasNoLimit() {
		session.setSoftEvidenceLimit(Duration.ofNanos(1));
		ok("query", "{'evidence': {'Test': 'positive', 'Disease': {'likelihood': [0.8, 0.2]}}}");
	}

	@Test(expected = IllegalArgumentException.class)
	public void aLimitIsNotNegative() {
		session.setSoftEvidenceLimit(Duration.ofSeconds(-1));
	}
}
