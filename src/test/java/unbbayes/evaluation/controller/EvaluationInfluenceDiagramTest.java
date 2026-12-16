package unbbayes.evaluation.controller;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * #306: the Evaluate action must not run on an influence diagram. Its samplers read every node as a chance node,
 * so the dialog ended in "class unbbayes.prs.id.DecisionNode cannot be cast to class unbbayes.prs.bn.ProbabilisticNode".
 */
public class EvaluationInfluenceDiagramTest {

	private static ProbabilisticNetwork load(String name) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/" + name));
	}

	/** An influence diagram (decision and utility nodes) cannot be evaluated; the guard says so before any dialog opens. */
	@Test
	public void anInfluenceDiagramCannotBeEvaluated() throws Exception {
		assertFalse(EvaluationController.canEvaluate(load("car_buyer.net")));
	}

	/** A Bayesian network, whose nodes are all chance nodes, still can. */
	@Test
	public void aBayesianNetworkCanBeEvaluated() throws Exception {
		assertTrue(EvaluationController.canEvaluate(load("asia.net")));
	}

	/** The message shown for an influence diagram exists in English and Portuguese and is not the generic one. */
	@Test
	public void theMessageForAnInfluenceDiagramIsInBothLanguages() {
		for (java.util.ResourceBundle bundle : new java.util.ResourceBundle[] { new GuiResources(), new GuiResources_pt() }) {
			String text = bundle.getString("evaluationNoDecisionNodes");
			assertFalse(text.isEmpty());
			assertNotEquals(bundle.getString("evaluationNotProbabilisticNetwork"), text);
		}
	}
}
