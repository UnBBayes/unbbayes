package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionResult;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The parts of the bounds display that need no window (#2589): how it reads the findings shown in the window, and
 * the lines it writes under the table. Headless; {@link BoundsPanelTest} drives the real window.
 */
public class BoundsPanelFindingsTest {

	private static ProbabilisticNetwork network() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		for (String name : new String[] { "A", "B", "C" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.appendState("x");
			node.appendState("y");
			node.initMarginalList();
			net.addNode(node);
		}
		return net;
	}

	/** A hard finding is its state; a "not" finding entered but not yet propagated is a likelihood, never a state. */
	@Test
	public void hardAndNotFindings() {
		ProbabilisticNetwork net = network();
		((ProbabilisticNode) net.getNode("A")).addFinding(1);
		((ProbabilisticNode) net.getNode("B")).addFinding(0, true);
		JSONObject findings = BoundsPanel.findingsShown(net);
		assertEquals("y", findings.getString("A"));
		assertEquals("[0,1]", findings.getJSONObject("B").getJSONArray("likelihood").toString());
		assertTrue("no finding on C", !findings.has("C"));
	}

	/** Soft evidence is passed as a likelihood, which the bounds then refuse. */
	@Test
	public void softEvidenceIsALikelihood() {
		ProbabilisticNetwork net = network();
		((ProbabilisticNode) net.getNode("C")).addLikeliHood(new float[] { 0.8f, 0.2f });
		JSONObject findings = BoundsPanel.findingsShown(net);
		assertEquals(0.8, findings.getJSONObject("C").getJSONArray("likelihood").getDouble(0), 1e-6);
	}

	/** After impossible evidence every marginal is 0; a hard finding is still its state (#2923). */
	@Test
	public void hardFindingWithZeroMarginals() {
		ProbabilisticNetwork net = network();
		ProbabilisticNode a = (ProbabilisticNode) net.getNode("A");
		a.addFinding(1);
		a.setMarginalAt(0, 0f);
		a.setMarginalAt(1, 0f);
		assertEquals("y", BoundsPanel.findingsShown(net).getString("A"));
	}

	/** The method line says exact or outer with the number of corners, or that no range matters. */
	@Test
	public void methodLines() {
		JSONObject exact = new JSONObject("{\"method\": \"exact\", \"vertexCombinations\": 8, \"tablesUsed\": [{}]}");
		JSONObject outer = new JSONObject("{\"method\": \"outer\", \"vertexCombinations\": 9000, \"tablesUsed\": [{}]}");
		JSONObject none = new JSONObject("{\"method\": \"exact\", \"vertexCombinations\": 1, \"tablesUsed\": []}");
		assertTrue(BoundsPanel.methodText(exact), BoundsPanel.methodText(exact).contains("8"));
		assertTrue(BoundsPanel.methodText(outer), BoundsPanel.methodText(outer).contains("9"));
		assertTrue(!BoundsPanel.methodText(exact).equals(BoundsPanel.methodText(outer)));
		assertTrue(!BoundsPanel.methodText(none).equals(BoundsPanel.methodText(exact)));
	}

	/** A known refusal is explained in the user's language; an unknown one shows the action's own message. */
	@Test
	public void refusalLines() {
		ActionResult known = ActionResult.failed("bounds", new ActionException(ActionException.BOUNDS_FINDING_NOT_HARD,
				"english detail"));
		ActionResult other = ActionResult.failed("bounds", new ActionException(ActionException.BOUNDS_REFUSED,
				"the evidence has probability zero under some tables"));
		assertTrue(BoundsPanel.refusalText(known, null), !BoundsPanel.refusalText(known, null).contains("english detail"));
		assertTrue(BoundsPanel.refusalText(other, null), BoundsPanel.refusalText(other, null).contains("probability zero"));
	}
}
