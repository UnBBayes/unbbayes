package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2258 (review): two-state helpers give the same posteriors as the old Boolean helpers (true, false, absurd) on the cases where a context can
 * fail or a group is empty: a missing relation finding on an ANY path (the SSBN builder meets an unknown reference, #2118), an entity with no
 * hub, and a hub with no children. Each fixture is exported both ways (a package-private switch) and every posterior is compared at 1e-6, in the
 * hub form and in the direct form.
 */
public class HelperStatesTest {

	private static final double TOL = 1e-6;

	/**
	 * Queries the hub form refuses, with either helper kind, naming the missing relation (a missing relation finding on the hub count's key is an
	 * unknown context for UnBBayes' evaluator; #2273 turned its NullPointerException into this refusal). Not caused by the helper states.
	 */
	private static final List<String> refusedBothWays = new ArrayList<String>();

	private static double[] ask(JSONObject theory, JSONObject fx, List<String> hidden, boolean twoState, boolean hubCounts, String attr, String entity)
			throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setHubCounts(hubCounts);
		exporter.setTwoStateHelpers(twoState);
		MultiEntityBayesianNetwork mebn = exporter.export(theory, "X");
		Findings.load(mebn, fx, hidden);
		try {
			return RoundTrip.query(mebn, exporter, attr, entity).marginals;
		} catch (IllegalStateException e) {
			if (e.getMessage() != null && e.getMessage().contains("#2273") && e.getMessage().contains("fb(c0)")) {
				return null; // refused naming the missing relation (#2273): the caller compares the outcome of the two helper kinds
			}
			throw e;
		}
	}

	private static void sameBothWays(String label, JSONObject fx, boolean hubCounts, int hubs, int children) throws Exception {
		try {
			compare(label, fx, hubCounts, hubs, children);
		} catch (RuntimeException e) {
			throw new RuntimeException(label + ": " + e.getMessage(), e);
		}
	}

	private static void compare(String label, JSONObject fx, boolean hubCounts, int hubs, int children) throws Exception {
		List<String> hidden = java.util.Arrays.asList("Cause");
		for (int x = 0; x < children; x++) {
			for (String attr : new String[] { "W", "V" }) {
				double[] two = ask(new JSONObject(HubCountTest.THEORY), fx, hidden, true, hubCounts, attr, "c" + x);
				double[] bool = ask(new JSONObject(HubCountTest.THEORY), fx, hidden, false, hubCounts, attr, "c" + x);
				assertEquals(label + " " + attr + "(c" + x + "): the engine answers with both helper kinds or with neither", bool == null, two == null);
				if (two == null) {
					refusedBothWays.add(label + ": " + attr + "(c" + x + ")");
					continue;
				}
				assertEquals(two.length, bool.length);
				for (int i = 0; i < two.length; i++) {
					assertEquals(label + " " + attr + "(c" + x + ") state " + i, bool[i], two[i], TOL);
				}
			}
		}
		for (int h = 0; h < hubs; h++) {
			double[] two = ask(new JSONObject(HubCountTest.THEORY), fx, hidden, true, hubCounts, "Q", "p" + h);
			double[] bool = ask(new JSONObject(HubCountTest.THEORY), fx, hidden, false, hubCounts, "Q", "p" + h);
			assertEquals(label + " Q(p" + h + "): the engine answers with both helper kinds or with neither", bool == null, two == null);
			if (two == null) {
				refusedBothWays.add(label + ": Q(p" + h + ")");
				continue;
			}
			for (int i = 0; i < two.length; i++) {
				assertEquals(label + " Q(p" + h + ") state " + i, bool[i], two[i], TOL);
			}
		}
	}

	/** The relation findings of one child on one key are left out: a null key in a world the learner could not have (open-world reading). */
	private static JSONObject without(JSONObject fx, String fk, String child) throws Exception {
		JSONObject copy = new JSONObject(fx.toString());
		JSONArray kept = new JSONArray();
		JSONArray pairs = copy.getJSONObject("relations").getJSONArray(fk);
		for (int i = 0; i < pairs.length(); i++) {
			if (!pairs.getJSONArray(i).getString(0).equals(child)) {
				kept.put(pairs.getJSONArray(i));
			}
		}
		copy.getJSONObject("relations").put(fk, kept);
		return copy;
	}

	private List<String> check(boolean hubCounts) throws Exception {
		refusedBothWays.clear();
		// hub p2 has no child (an empty hub); c0, c1 share p0, c2 is alone on p1
		HubCountTest.World w = HubCountTest.world(3, new int[] { 0, 0, 1 }, new int[] { 0, 0, 1 }, new int[] { 1, 0, 2 });
		JSONObject fx = HubCountTest.findings(w);
		sameBothWays("empty hub", fx, hubCounts, 3, 3);
		// a child without a hub: its fa finding is missing (no hub for the entity), and one whose fb is missing (the ANY path is open)
		sameBothWays("unknown hub (fa finding missing, #2118)", without(fx, "fa", "c2"), hubCounts, 3, 3);
		sameBothWays("missing relation on the ANY path", without(fx, "fb", "c0"), hubCounts, 3, 3);
		sameBothWays("both keys missing", without(without(fx, "fa", "c1"), "fb", "c1"), hubCounts, 3, 3);
		return new ArrayList<String>(refusedBothWays);
	}

	@Test
	public void twoStateAndBooleanHelpersAgreeInTheHubForm() throws Exception {
		// exactly the one query #2273 describes is refused, with both helper kinds, naming fb(c0) (a missing fb finding of c0, asked for W(c0));
		// every other query is answered with both and compared. Any other failure (a NullPointerException, say) fails the test.
		assertEquals(java.util.Arrays.asList("missing relation on the ANY path: W(c0)"), check(true));
	}

	@Test
	public void twoStateAndBooleanHelpersAgreeInTheDirectForm() throws Exception {
		assertEquals("the direct form answers every query with both helper kinds", new ArrayList<String>(), check(false));
	}

	@Test
	public void theSwitchReallyBuildsTheOldBooleanHelpers() throws Exception {
		TheoryExporter old = new TheoryExporter();
		old.setTwoStateHelpers(false);
		MultiEntityBayesianNetwork mebn = old.export(new JSONObject(HubCountTest.THEORY), "O");
		boolean three = false;
		for (unbbayes.prs.mebn.ResidentNode n : HubCountTest.residents(mebn)) {
			if (n.getName().matches(".*_is\\d+")) {
				three |= n.getPossibleValueList().size() == 3 && n.getTypeOfStates() == unbbayes.prs.mebn.IResidentNode.BOOLEAN_RV_STATES;
			}
		}
		assertTrue("with the switch off an indicator is a three-state Boolean node", three);
	}
	/** #2273: the hub form refuses a query whose hub-count key is missing, naming the relation, instead of a NullPointerException. */
	@Test
	public void aMissingKeyFindingIsRefusedNamingTheRelationInTheHubForm() throws Exception {
		HubCountTest.World w = HubCountTest.world(3, new int[] { 0, 0, 1 }, new int[] { 0, 0, 1 }, new int[] { 1, 0, 2 });
		JSONObject fx = without(HubCountTest.findings(w), "fb", "c0");
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(HubCountTest.THEORY), "R");
		Findings.load(mebn, fx, java.util.Arrays.asList("Cause"));
		try {
			RoundTrip.query(mebn, exporter, "W", "c0");
			throw new AssertionError("the query was answered");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("fb(c0)") && e.getMessage().contains("#2273"));
			boolean unknown = false;
			for (Throwable t = e.getCause(); t != null && !unknown; t = t.getCause()) {
				unknown = t instanceof unbbayes.prs.mebn.ssbn.exception.UnknownContextNodeException;
			}
			assertTrue("the evaluator's UnknownContextNodeException is the cause (#2480)", unknown);
		}
		// the direct form answers the same query (open world), and a complete case is not refused
		TheoryExporter direct = new TheoryExporter();
		direct.setHubCounts(false);
		MultiEntityBayesianNetwork dm = direct.export(new JSONObject(HubCountTest.THEORY), "D");
		Findings.load(dm, fx, java.util.Arrays.asList("Cause"));
		assertTrue(RoundTrip.query(dm, direct, "W", "c0").marginals.length == 2);
		MultiEntityBayesianNetwork full = exporter.export(new JSONObject(HubCountTest.THEORY), "F");
		Findings.load(full, HubCountTest.findings(w), java.util.Arrays.asList("Cause"));
		assertTrue(RoundTrip.query(full, exporter, "W", "c0").marginals.length == 2);
	}
}
