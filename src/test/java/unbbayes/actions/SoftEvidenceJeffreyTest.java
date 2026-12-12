package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;

/**
 * Soft evidence by Jeffrey's rule, {"soft": [...]} (issue #967): the desktop's junction tree
 * option "use soft evidence instead of likelihood evidence".
 */
public class SoftEvidenceJeffreyTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	/** Alone, soft evidence moves the node to the target and its child by the rule. */
	@Test
	public void movesTheNodeToTheTarget() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Disease': {'soft': [0.3, 0.7]}}}");
		JSONObject q = ok("query", "{}");
		assertArrayEquals(new double[] { 0.3, 0.7 }, posterior(q, "Disease"), EPS);
		// P'(positive) = 0.3 * 0.9 + 0.7 * 0.05
		assertEquals(0.3 * 0.9 + 0.7 * 0.05, posterior(q, "Test")[0], EPS);
	}

	/** Targets are normalised, like the desktop's. */
	@Test
	public void targetsAreNormalised() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Disease': {'soft': [3, 7]}}}");
		assertArrayEquals(new double[] { 0.3, 0.7 }, posterior(ok("query", "{}"), "Disease"), EPS);
	}

	/** With a hard finding elsewhere, the node still ends up at the target given that finding. */
	@Test
	public void landsOnTheTargetGivenTheOtherFindings() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Age', 'states': ['old', 'young']}");
		ok("add_edge", "{'from': 'Age', 'to': 'Disease'}");
		ok("set_cpt", "{'node': 'Age', 'probabilities': [0.4, 0.6]}");
		ok("set_cpt", "{'node': 'Disease', 'rows': ["
				+ "{'given': {'Age': 'old'}, 'probabilities': [0.05, 0.95]},"
				+ "{'given': {'Age': 'young'}, 'probabilities': [0.01, 0.99]}]}");
		ok("set_evidence", "{'evidence': {'Test': 'positive', 'Disease': {'soft': [0.5, 0.5]}}}");
		JSONObject q = ok("query", "{}");
		assertArrayEquals(new double[] { 0.5, 0.5 }, posterior(q, "Disease"), 1e-5);
		assertEquals(1.0, posterior(q, "Test")[0], EPS);
		// Age given Disease is unchanged by the rule: P'(old) = sum_d P(old | d, positive) * 0.5
		double pOldYes = 0.4 * 0.05 / (0.4 * 0.05 + 0.6 * 0.01);
		double pOldNo = 0.4 * 0.95 / (0.4 * 0.95 + 0.6 * 0.99);
		assertEquals(0.5 * pOldYes + 0.5 * pOldNo, posterior(q, "Age")[0], 1e-5);
	}

	/** The same numbers as the desktop with its option on: hard finding first, then the soft one. */
	@Test
	public void matchesTheDesktop() throws Exception {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': {'not': 'negative'}, 'Disease': {'soft': [0.2, 0.8]}}}");
		JSONObject q = ok("query", "{}");

		ProbabilisticNetwork net = new ProbabilisticNetwork("D");
		ProbabilisticNode disease = node("Disease", "yes", "no");
		ProbabilisticNode test = node("Test", "positive", "negative");
		net.addNode(disease);
		net.addNode(test);
		net.addEdge(new unbbayes.prs.Edge(disease, test));
		disease.getProbabilityFunction().setValue(0, 0.01f);
		disease.getProbabilityFunction().setValue(1, 0.99f);
		float[] cpt = { 0.9f, 0.1f, 0.05f, 0.95f };
		for (int i = 0; i < cpt.length; i++) {
			test.getProbabilityFunction().setValue(i, cpt[i]);
		}
		JunctionTreeAlgorithm desktop = new JunctionTreeAlgorithm(net);
		desktop.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		desktop.run();
		test.addFinding(1, true);
		desktop.propagate();
		disease.addLikeliHood(new float[] { 0.2f, 0.8f });
		desktop.propagate();
		assertEquals(disease.getMarginalAt(0), posterior(q, "Disease")[0], 1e-5);
		assertEquals(test.getMarginalAt(0), posterior(q, "Test")[0], 1e-5);
	}

	private static ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		ProbabilisticTable table = (ProbabilisticTable) node.getProbabilityFunction();
		table.addVariable(node);
		return node;
	}

	/** describe_network and the evidence list give the form back as it came. */
	@Test
	public void roundTripsAsJson() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Disease': {'soft': [0.25, 0.75]}}}");
		JSONObject evidence = ok("describe_network", null).getJSONObject("evidence");
		assertEquals(0.25, evidence.getJSONObject("Disease").getJSONArray("soft").getDouble(0), 0);
	}

	/** Wrong lengths, negative values and targets the other findings rule out fail. */
	@Test
	public void validation() {
		buildDiseaseTest();
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Disease': {'soft': [1]}}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Disease': {'soft': [-1, 2]}}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Disease': {'soft': [0, 0]}}}");
		ok("set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [1, 0]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
		ActionResult r = actions.run(session, "set_evidence",
				new JSONObject("{'evidence': {'Test': 'negative', 'Disease': {'soft': [0.5, 0.5]}}}"));
		assertEquals(ActionException.IMPOSSIBLE_EVIDENCE, r.getError().getCode());
		assertTrue(r.getError().getMessage(), r.getError().getMessage().contains("yes"));
	}
}
