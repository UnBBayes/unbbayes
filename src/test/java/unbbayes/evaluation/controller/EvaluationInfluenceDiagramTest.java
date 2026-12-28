package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.DistributionRefusedTest;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * #306: the Evaluate action must not run on an influence diagram. Its samplers read every node as a chance node,
 * so the dialog ended in "class unbbayes.prs.id.DecisionNode cannot be cast to class unbbayes.prs.bn.ProbabilisticNode".
 */
public class EvaluationInfluenceDiagramTest {

	private Locale before;

	@Before
	public void english() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void locale() {
		Locale.setDefault(before);
	}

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

	/** Each network gets its own reason, and one that can be evaluated gets none. */
	@Test
	public void theReasonFitsTheNetwork() throws Exception {
		GuiResources english = new GuiResources();
		assertEquals(null, EvaluationController.getRefusal(load("asia.net")));
		assertEquals(english.getString("evaluationNoDecisionNodes"), EvaluationController.getRefusal(load("car_buyer.net")));
		assertEquals(english.getString("evaluationNotProbabilisticNetwork"), EvaluationController.getRefusal(null));
	}

	/** The states of a number are only the steps it is calculated with, so evaluating them would mislead: the refusal names it (#4031). */
	@Test
	public void aNumberIsRefusedByName() throws Exception {
		ProbabilisticNetwork oven = DistributionRefusedTest.oven();
		assertTrue("its nodes are chance nodes, so this check alone lets it through", EvaluationController.canEvaluate(oven));
		assertEquals("This network can't be evaluated, because Temperature is a number.\n"
				+ "Evaluate works only when every node has states.", EvaluationController.getRefusal(oven));
		Locale.setDefault(new Locale("pt"));
		assertEquals("Esta rede n\u00e3o pode ser avaliada, porque Temperature \u00e9 um n\u00famero.\n"
				+ "Avaliar s\u00f3 funciona quando todos os n\u00f3s t\u00eam estados.", EvaluationController.getRefusal(oven));
	}

	/** The message names the node as its card does: by its label, or by its name if the label is empty. */
	@Test
	public void theNumberIsNamedAsOnItsCard() throws Exception {
		ProbabilisticNetwork oven = DistributionRefusedTest.oven();
		oven.getNode("Temperature").setLabel("Oven temperature");
		assertTrue(EvaluationController.getRefusal(oven).contains("because Oven temperature is a number"));
		oven.getNode("Temperature").setLabel("");
		assertTrue(EvaluationController.getRefusal(oven).contains("because Temperature is a number"));
	}

	/** A continuous node of before 4.53.0 is a number too, and no decision or utility node. */
	@Test
	public void anOldContinuousNodeIsRefusedByName() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("old");
		ContinuousNode size = new ContinuousNode();
		size.setName("Size");
		net.addNode(size);
		assertTrue(EvaluationController.getRefusal(net).contains("because Size is a number"));
	}

	/** States whose table comes from a distribution are states: they can be evaluated. */
	@Test
	public void statesFromADistributionCanBeEvaluated() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("coin");
		ProbabilisticNode coin = new ProbabilisticNode();
		coin.setName("Coin");
		coin.appendState("true");
		coin.appendState("false");
		coin.getProbabilityFunction().addVariable(coin);
		net.addNode(coin);
		coin.setNumericPart(NumericPart.discrete(NumericParser.discrete("bernoulli(0.3)", Arrays.asList("true", "false"),
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap()))));
		NumericTables.compute(net);
		assertEquals(null, EvaluationController.getRefusal(net));
	}
}
