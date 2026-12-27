package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.evaluation.AEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.example.TextModeRunner;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.id.BestPlan;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Programs that calculate from the numbers of a propagation say so when the findings can't all be true, instead of going on with
 * the zeros it leaves (#3188). A and B always agree with X, so A = yes and B = no can't both be true.
 */
public class ImpossibleEvidenceCallersTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** From zeros, both options would be the best one. */
	@Test
	public void theBestPlan() throws Exception {
		ProbabilisticNetwork net = network(true);
		new JunctionTreeAlgorithm(net).run();
		contradict(net);
		try {
			BestPlan.of(net);
			fail("There is no plan for these findings");
		} catch (ImpossibleEvidenceException expected) {
			assertFalse(expected.isTooImprobable());
		}
		((TreeVariable) net.getNode("B")).addFinding(0); // now they agree, and X = yes: 10 for go, 1 for stop
		assertEquals(Arrays.asList("go"), BestPlan.of(net).getEntries().iterator().next().getBest());
	}

	/** The same when the decision waits for a result, C, that isn't known yet: the plan is made for each of its states. */
	@Test
	public void theBestPlanForEachResult() throws Exception {
		ProbabilisticNetwork net = network(true);
		net.addEdge(new Edge(net.getNode("C"), net.getNode("D")));
		new JunctionTreeAlgorithm(net).run();
		assertEquals(2, resultsOfD(net).size());
		contradict(net);
		try {
			BestPlan.of(net);
			fail("There is no plan for these findings");
		} catch (ImpossibleEvidenceException expected) {
			assertFalse(expected.isTooImprobable());
		}
	}

	/**
	 * Without findings there is a plan, however rare a result is. Here all four alarms are on with a probability of 1e-40, which
	 * is no reason to refuse the plan: nobody entered that they are.
	 */
	@Test
	public void theBestPlanWithRareResults() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("alarms");
		Node fault = chance(net, "Fault", null, .01f, .99f);
		DecisionNode decision = decision(net, "repair", "wait");
		for (int i = 0; i < 4; i++) {
			net.addEdge(new Edge(chance(net, "Alarm" + i, fault, 2e-10f, 1, 1e-10f, 1), decision));
		}
		utility(net, fault, decision, -100, -200, -1000, 0); // repair with and without a fault, then wait
		new JunctionTreeAlgorithm(net).run();
		List<BestPlan.Result> results = resultsOfD(net);
		assertEquals(16, results.size());
		BestPlan.Result allOn = null;
		for (BestPlan.Result result : results) {
			if (!result.getGiven().containsValue("no")) {
				allOn = result;
			}
		}
		double faultIfAllOn = .01 * 16 / (.01 * 16 + .99); // each alarm is twice as likely with a fault
		assertEquals(1.15e-40, allOn.getProbability(), 1e-43);
		assertEquals(-100 * faultIfAllOn - 200 * (1 - faultIfAllOn), allOn.getExpectedUtilities()[0], .01);
		assertEquals(-1000 * faultIfAllOn, allOn.getExpectedUtilities()[1], .01);
		assertEquals(Arrays.asList("wait"), allOn.getBest());
	}

	private static List<BestPlan.Result> resultsOfD(ProbabilisticNetwork net) {
		for (BestPlan.Entry entry : BestPlan.of(net).getEntries()) {
			if (entry.getNode() == net.getNode("D")) {
				return entry.getResults();
			}
		}
		throw new AssertionError("no entry for D");
	}

	/** From zeros, no state of X could happen, and the PCC would be 0. */
	@Test
	public void theSampledEvaluation() throws Exception {
		ProbabilisticNetwork net = network(false);
		new JunctionTreeAlgorithm(net).run();
		contradict(net);
		AEvaluation evaluation = new FastLWApproximateEvaluation(100);
		try {
			evaluation.evaluate(net, list("X"), list("C"), false);
			fail("There is no evaluation for these findings");
		} catch (EvaluationException expected) {
			assertTrue(expected.getMessage(), expected.getMessage() != null && !expected.getMessage().isEmpty());
		}
		// the network is left as after an evaluation that works
		assertFalse(((TreeVariable) net.getNode("A")).hasEvidence());
		assertEquals(.3f, ((TreeVariable) net.getNode("X")).getMarginalAt(0), 1e-6);
		evaluation.evaluate(net, list("X"), list("A"), false);
		assertEquals(1, evaluation.getEvidenceSetPCC(), 1e-6);
	}

	/** The command line says it, and prints no table of zeros. */
	@Test
	public void theCommandLine() throws Exception {
		ProbabilisticNetwork net = network(false);
		File file = folder.newFile("n.net");
		new NetIO().save(file, net);
		File findings = folder.newFile("findings.txt");
		Files.write(findings.toPath(), Arrays.asList("A: yes", "B: no"));
		File output = new File(folder.getRoot(), "out.txt");
		PrintStream err = System.err;
		ByteArrayOutputStream said = new ByteArrayOutputStream();
		System.setErr(new PrintStream(said, true));
		try {
			TextModeRunner.main(new String[] { "-n", file.getPath(), "-i", findings.getPath(), "-o", output.getPath() });
		} finally {
			System.setErr(err);
		}
		assertTrue(said.toString(), said.toString().contains("Error: "));
		assertTrue("no table of zeros", output.length() == 0);
	}

	private static void contradict(ProbabilisticNetwork net) {
		((TreeVariable) net.getNode("A")).addFinding(0);
		((TreeVariable) net.getNode("B")).addFinding(1);
	}

	private static List<String> list(String name) {
		return new ArrayList<String>(Arrays.asList(name));
	}

	private static ProbabilisticNetwork network(boolean isDiagram) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		Node x = chance(net, "X", null, .3f, .7f);
		chance(net, "A", x, 1, 0, 0, 1);
		chance(net, "B", x, 1, 0, 0, 1);
		chance(net, "C", x, .8f, .2f, .4f, .6f);
		if (isDiagram) {
			utility(net, x, decision(net, "go", "stop"), 10, -5, 1, 2);
		}
		return net;
	}

	private static DecisionNode decision(ProbabilisticNetwork net, String... options) {
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		for (String option : options) {
			decision.appendState(option);
		}
		net.addNode(decision);
		return decision;
	}

	/** @param values for the first option and each state of the chance node, then for the second option */
	private static void utility(ProbabilisticNetwork net, Node chance, DecisionNode decision, float... values) throws Exception {
		UtilityNode utility = new UtilityNode();
		utility.setName("U");
		utility.getProbabilityFunction().addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(chance, utility));
		net.addEdge(new Edge(decision, utility));
		fill(utility.getProbabilityFunction(), values);
	}

	private static Node chance(ProbabilisticNetwork net, String name, Node parent, float... values) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		fill(node.getProbabilityFunction(), values);
		return node;
	}

	private static void fill(PotentialTable table, float... values) {
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}
}
