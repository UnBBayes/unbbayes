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

	/** A → B → C, where B given A is the parameter. */
	private void chain(String whenYes, String whenNo) {
		ok("new_network", "{'name': 'Chain'}");
		for (String name : new String[] { "A", "B", "C" }) {
			ok("add_node", "{'name': '" + name + "', 'states': ['yes', 'no']}");
		}
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.5, 0.5]}");
		ok("set_cpt", "{'node': 'B', 'rows': [{'given': {'A': 'yes'}, 'probabilities': " + whenYes + "},"
				+ "{'given': {'A': 'no'}, 'probabilities': " + whenNo + "}]}");
		ok("set_cpt", "{'node': 'C', 'rows': [{'given': {'B': 'yes'}, 'probabilities': [0.9, 0.1]},"
				+ "{'given': {'B': 'no'}, 'probabilities': [0.3, 0.7]}]}");
	}

	/** Several nodes (#3494): each one on its numbers, whatever the order, and the probability is that of the other evidence. */
	@Test
	public void severalNodesEndOnTheirTargets() {
		chain("[0.8, 0.2]", "[0.2, 0.8]");
		for (String evidence : new String[] { "'A': {'soft': [0.68, 0.32]}, 'B': {'soft': [0.8, 0.2]}",
				"'B': {'soft': [0.8, 0.2]}, 'A': {'soft': [0.68, 0.32]}" }) {
			JSONObject q = ok("query", "{'evidence': {" + evidence + "}}");
			assertArrayEquals(new double[] { 0.68, 0.32 }, posterior(q, "A"), 1e-5);
			assertArrayEquals(new double[] { 0.8, 0.2 }, posterior(q, "B"), 1e-5);
			assertArrayEquals(new double[] { 0.78, 0.22 }, posterior(q, "C"), 1e-5);
			assertEquals(1, q.getDouble("probabilityOfEvidence"), EPS);
			q = ok("query", "{'evidence': {" + evidence + ", 'C': 'yes'}}");
			assertArrayEquals(new double[] { 0.68, 0.32 }, posterior(q, "A"), 1e-5);
			assertArrayEquals(new double[] { 0.8, 0.2 }, posterior(q, "B"), 1e-5);
			assertEquals("P(C = yes)", 0.6, q.getDouble("probabilityOfEvidence"), EPS);
		}
	}

	/** The evidence is what was given: when C is taken back or changed, the targets still hold (#3804). */
	@Test
	public void targetsHoldWhenAnotherFindingChanges() {
		chain("[0.8, 0.2]", "[0.2, 0.8]");
		ok("set_evidence", "{'evidence': {'C': 'yes', 'B': {'soft': [0.3, 0.7]}}}");
		assertEquals(0.3, posterior(ok("query", "{}"), "B")[0], 1e-5);
		ok("set_evidence", "{'evidence': {'C': 'no'}}");
		assertEquals(0.3, posterior(ok("query", "{}"), "B")[0], 1e-5);
		ok("clear_evidence", "{'nodes': ['C']}");
		assertEquals(0.3, posterior(ok("query", "{}"), "B")[0], 1e-5);
	}

	/** B is a copy of A, so 60% and 30% can't both be true. */
	@Test
	public void targetsThatDontFit() {
		chain("[1, 0]", "[0, 1]");
		ActionException e = fails(ActionException.IMPOSSIBLE_EVIDENCE, "query",
				"{'evidence': {'A': {'soft': [0.6, 0.4]}, 'B': {'soft': [0.3, 0.7]}}}");
		assertEquals("UnBBayes found no probabilities that fit all of these numbers: A = yes 60%, B = yes 30%.", e.getMessage());
		assertEquals("Change or remove one of them.", e.getHint());
		e = fails(ActionException.IMPOSSIBLE_EVIDENCE, "query",
				"{'evidence': {'C': 'no', 'A': {'soft': [0.6, 0.4]}, 'B': {'soft': [0.3, 0.7]}}}");
		assertEquals("Change or remove one of them, or remove other evidence.", e.getHint());
		assertEquals("nothing is left of it", 0.5, posterior(ok("query", "{}"), "A")[0], EPS);
	}

	/** B is yes whenever A is, and both get 30%: the answer is only close, and every summary says so. */
	@Test
	public void targetsThatOnlyJustFit() {
		chain("[1, 0]", "[0.5, 0.5]");
		String evidence = "'evidence': {'A': {'soft': [0.3, 0.7]}, 'B': {'soft': [0.3, 0.7]}}";
		String[][] calls = { { "query", "{" + evidence + "}" }, { "evidence_impact", "{'target': 'C', 'state': 'yes', " + evidence + "}" },
				{ "query_scenarios", "{'targets': ['A'], 'scenarios': [" + evidence.substring("'evidence': ".length()) + "]}" },
				{ "set_evidence", "{" + evidence + "}" } };
		for (String[] call : calls) {
			ActionResult result = actions.run(session, call[0], json(call[1]));
			assertTrue(call[0] + ": " + result, result.isOk());
			assertTrue(call[0] + ": " + result, result.toString().contains("only just fit together"));
		}
		assertEquals(0.3, posterior(ok("query", "{}"), "A")[0], 1e-3);
		ok("set_evidence", "{'evidence': {'B': {'soft': [0.6, 0.4]}}}");
		assertTrue(!actions.run(session, "query", new JSONObject()).toString().contains("only just fit"));
	}

	/** A decision that is still open counts as picked at random (#3488), so a node lands on its target with it. */
	@Test
	public void withAnOpenDecision() {
		ok("new_network", "{'name': 'Drug'}");
		ok("add_node", "{'name': 'Drug', 'type': 'decision', 'states': ['give', 'wait']}");
		ok("add_node", "{'name': 'Reaction', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Rash', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Value', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Drug', 'to': 'Reaction'}");
		ok("add_edge", "{'from': 'Reaction', 'to': 'Rash'}");
		ok("add_edge", "{'from': 'Reaction', 'to': 'Value'}");
		ok("set_cpt", "{'node': 'Reaction', 'rows': [{'given': {'Drug': 'give'}, 'probabilities': [0.3, 0.7]},"
				+ "{'given': {'Drug': 'wait'}, 'probabilities': [0.01, 0.99]}]}");
		ok("set_cpt", "{'node': 'Rash', 'rows': [{'given': {'Reaction': 'yes'}, 'probabilities': [0.8, 0.2]},"
				+ "{'given': {'Reaction': 'no'}, 'probabilities': [0.1, 0.9]}]}");
		JSONObject q = ok("query", "{'evidence': {'Reaction': {'soft': [0.4, 0.6]}}}");
		assertEquals(0.4, posterior(q, "Reaction")[0], 1e-5);
		q = ok("query", "{'evidence': {'Reaction': {'soft': [0.4, 0.6]}, 'Rash': {'soft': [0.5, 0.5]}}}");
		assertEquals(0.4, posterior(q, "Reaction")[0], 1e-5);
		assertEquals(0.5, posterior(q, "Rash")[0], 1e-5);
	}

	/** A target of 0 on one of two nodes: the state stays at 0. */
	@Test
	public void aTargetOfZero() {
		chain("[0.8, 0.2]", "[0.2, 0.8]");
		JSONObject q = ok("query", "{'evidence': {'A': {'soft': [0, 1]}, 'C': {'soft': [0.7, 0.3]}}}");
		assertEquals(0, posterior(q, "A")[0], 0);
		assertEquals(0.7, posterior(q, "C")[0], 1e-5);
	}
}
