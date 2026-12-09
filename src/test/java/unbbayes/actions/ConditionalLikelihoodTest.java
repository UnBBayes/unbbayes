package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;

/** Conditional likelihood evidence, {"conditional": [...]} (issue #966), against the desktop. */
public class ConditionalLikelihoodTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	/** Test given Disease: L(Test = positive | yes) = 0.9 / 0.1, L(. | no) = 0.3 / 0.7. */
	private static final String FINDING = "{'Test': {'conditional': ["
			+ "{'given': {'Disease': 'yes'}, 'weights': [0.9, 0.1]},"
			+ "{'given': {'Disease': 'no'}, 'weights': [0.3, 0.7]}]}}";

	/** The posterior is the prior times the likelihood, normalised: P(d, t) L(t | d). */
	@Test
	public void weighsEachCombination() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': " + FINDING + "}");
		JSONObject q = ok("query", "{}");
		double[][] joint = { { 0.01 * 0.9, 0.01 * 0.1 }, { 0.99 * 0.05, 0.99 * 0.95 } };
		double[][] l = { { 0.9, 0.1 }, { 0.3, 0.7 } };
		double yes = joint[0][0] * l[0][0] + joint[0][1] * l[0][1];
		double no = joint[1][0] * l[1][0] + joint[1][1] * l[1][1];
		assertEquals(yes / (yes + no), posterior(q, "Disease")[0], EPS);
		double positive = joint[0][0] * l[0][0] + joint[1][0] * l[1][0];
		assertEquals(positive / (yes + no), posterior(q, "Test")[0], EPS);
	}

	/**
	 * A conditional likelihood and Jeffrey's soft evidence (#967) together: the soft finding is
	 * worked out after the conditional one is in, so its node still lands on its target.
	 */
	@Test
	public void worksWithJeffreySoftEvidence() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Age', 'states': ['old', 'young']}");
		ok("add_edge", "{'from': 'Age', 'to': 'Disease'}");
		ok("set_cpt", "{'node': 'Age', 'probabilities': [0.3, 0.7]}");
		ok("set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Disease': 'yes'}, 'weights': [0.9, 0.1]},"
				+ "{'given': {'Disease': 'no'}, 'weights': [0.3, 0.7]}]},"
				+ "'Age': {'soft': [0.6, 0.4]}}}");
		JSONObject q = ok("query", "{}");
		assertEquals(0.6, posterior(q, "Age")[0], 1e-5);
	}

	/** The same numbers as the desktop's dialog: addLikeliHood with the given nodes, then propagate. */
	@Test
	public void matchesTheDesktop() throws Exception {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Age', 'states': ['old', 'young']}");
		ok("add_edge", "{'from': 'Age', 'to': 'Disease'}");
		ok("set_cpt", "{'node': 'Age', 'probabilities': [0.3, 0.7]}");
		ok("set_cpt", "{'node': 'Disease', 'rows': ["
				+ "{'given': {'Age': 'old'}, 'probabilities': [0.04, 0.96]},"
				+ "{'given': {'Age': 'young'}, 'probabilities': [0.01, 0.99]}]}");
		ok("set_evidence", "{'evidence': {'Disease': {'conditional': ["
				+ "{'given': {'Age': 'old'}, 'weights': [0.8, 0.2]},"
				+ "{'given': {'Age': 'young'}, 'weights': [0.4, 0.6]}]}}}");
		JSONObject q = ok("query", "{}");

		ProbabilisticNetwork net = new ProbabilisticNetwork("D");
		ProbabilisticNode age = node(net, "Age", new float[] { 0.3f, 0.7f });
		ProbabilisticNode disease = node(net, "Disease", null);
		ProbabilisticNode test = node(net, "Test", null);
		net.addEdge(new Edge(age, disease));
		net.addEdge(new Edge(disease, test));
		float[] d = { 0.04f, 0.96f, 0.01f, 0.99f };
		float[] t = { 0.9f, 0.1f, 0.05f, 0.95f };
		for (int i = 0; i < 4; i++) {
			disease.getProbabilityFunction().setValue(i, d[i]);
			test.getProbabilityFunction().setValue(i, t[i]);
		}
		JunctionTreeAlgorithm desktop = new JunctionTreeAlgorithm(net);
		desktop.run();
		List<INode> given = new ArrayList<INode>();
		given.add(age);
		disease.addLikeliHood(new float[] { 0.8f, 0.2f, 0.4f, 0.6f }, given);
		desktop.propagate();
		assertEquals(age.getMarginalAt(0), posterior(q, "Age")[0], 1e-6);
		assertEquals(disease.getMarginalAt(0), posterior(q, "Disease")[0], 1e-6);
		assertEquals(test.getMarginalAt(0), posterior(q, "Test")[0], 1e-6);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, float[] prior) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState(name.equals("Age") ? "old" : name.equals("Test") ? "positive" : "yes");
		node.appendState(name.equals("Age") ? "young" : name.equals("Test") ? "negative" : "no");
		((ProbabilisticTable) node.getProbabilityFunction()).addVariable(node);
		net.addNode(node);
		if (prior != null) {
			node.getProbabilityFunction().setValue(0, prior[0]);
			node.getProbabilityFunction().setValue(1, prior[1]);
		}
		return node;
	}

	/** Weights above 1 are divided by their sum, as the desktop's dialog does: only ratios matter. */
	@Test
	public void weightsAboveOneAreScaled() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': " + FINDING + "}");
		double expected = posterior(ok("query", "{}"), "Disease")[0];
		ok("set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Disease': 'yes'}, 'weights': [9, 1]},"
				+ "{'given': {'Disease': 'no'}, 'weights': [3, 7]}]}}}");
		assertEquals(expected, posterior(ok("query", "{}"), "Disease")[0], EPS);
	}

	/** describe_network gives it back; a rename of a given node follows. */
	@Test
	public void roundTripsAndFollowsRenames() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': " + FINDING + "}");
		double before = posterior(ok("query", "{}"), "Disease")[0];
		ok("rename_node", "{'name': 'Disease', 'new_name': 'Illness'}");
		JSONObject evidence = ok("describe_network", null).getJSONObject("evidence");
		assertEquals("yes", evidence.getJSONObject("Test").getJSONArray("conditional").getJSONObject(0)
				.getJSONObject("given").getString("Illness"));
		assertEquals(before, posterior(ok("query", "{}"), "Illness")[0], EPS);
	}

	/** Missing rows, the node itself, unknown nodes and states, and nodes in no common clique fail. */
	@Test
	public void validation() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Far', 'states': ['a', 'b']}");
		ok("set_cpt", "{'node': 'Far', 'probabilities': [0.5, 0.5]}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Disease': 'yes'}, 'weights': [0.9, 0.1]}]}}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Test': 'positive'}, 'weights': [0.9, 0.1]}]}}}");
		fails(ActionException.UNKNOWN_STATE, "set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Disease': 'maybe'}, 'weights': [0.9, 0.1]}]}}}");
		fails(ActionException.UNKNOWN_NODE, "set_evidence", "{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Moon': 'full'}, 'weights': [0.9, 0.1]}]}}}");
		ActionResult far = actions.run(session, "set_evidence", new JSONObject("{'evidence': {'Test': {'conditional': ["
				+ "{'given': {'Far': 'a'}, 'weights': [0.9, 0.1]}, {'given': {'Far': 'b'}, 'weights': [0.2, 0.8]}]}}}"));
		assertEquals(ActionException.INVALID_EVIDENCE, far.getError().getCode());
		assertTrue(far.getError().getMessage(), far.getError().getMessage().contains("clique"));
	}

	/** After remove_edge the conditional finding is dropped at the next compile, with a note (#992). */
	@Test
	public void staleConditionalIsDroppedAtCompile() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': " + FINDING + "}");
		ok("remove_edge", "{'from': 'Disease', 'to': 'Test'}");
		JSONObject q = ok("query", "{}");
		assertTrue(q.toString(), q.getJSONArray("notes").getString(0).contains("Test"));
		assertEquals(0, q.getJSONObject("evidence").length());
	}
}
