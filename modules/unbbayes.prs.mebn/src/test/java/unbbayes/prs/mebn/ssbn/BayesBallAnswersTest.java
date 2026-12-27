package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.TextModeRunner;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGeneratorBuilder;

/** The Bayes-Ball Algorithm gives the answers of the Default Algorithm (#4204). */
public class BayesBallAnswersTest extends NumberTestModel {

	private Random random;

	/** The probability of true. */
	private double bayesBall(String node, String... arguments) throws Exception {
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		try {
			for (Finding finding : findings()) {
				RandomVariableFinding observed = HeadlessMebn.toFinding(mebn, finding);
				((ResidentNode) observed.getNode()).addRandomVariableFinding(observed);
			}
			new TextModeRunner().createKnowledgeBase(kb, mebn);
			SSBN ssbn = new BayesBallSSBNGeneratorBuilder().buildSSBNGenerator().generateSSBN(
					Collections.singletonList(new MEBNQueryService().createQuery(mebn, node, arguments)), kb);
			Node asked = ssbn.getNetwork().getNode(node + "__" + String.join("_", arguments));
			for (int state = 0; state < asked.getStatesSize(); state++) {
				if (asked.getStateAt(state).equals("true")) {
					return ((ProbabilisticNode) asked).getMarginalAt(state);
				}
			}
			throw new AssertionError(asked + " has no state true");
		} finally {
			kb.clearKnowledgeBase();
			for (ResidentNode resident : mebn.getDomainResidentNodes()) {
				resident.cleanRandomVariableFindingList();
			}
		}
	}

	private double defaultAlgorithm(String node, String... arguments) throws Exception {
		return HeadlessMebn.query(new Model(mebn, null, "", ""), null, findings(), Collections.singletonList(new Question(node, arguments)), new Options())
				.getAnswers().get(0).getMarginal("true");
	}

	/** A thing was in R2 at T0 and is in R1 at T1. Slow(X1, T1) was 0.345 in place of 0.4185, and with the report Slow(X1, T0) was 0.31 in place of 0.669. */
	@Test
	public void theStepBeforeHasItsOwnParentsAndReports() throws Exception {
		steps("lpd2 { true: 0.3, rest }", "lpd2 case { any { r : Rough(r) } -> { true: 0.8, rest }; any { p : Slow(x, p) } -> { true: 0.6, rest }; else -> { true: 0.1, rest } }",
				"lpd2 case { Slow(z, s) -> { true: 0.9, rest }; else -> { true: 0.2, rest } }", null, "T0", "T1");
		find("At", "R2", "X1", "T0");
		find("At", "R1", "X1", "T1");
		assertEquals(0.4185, defaultAlgorithm("Slow", "X1", "T1"), 1e-6);
		assertEquals(0.4185, bayesBall("Slow", "X1", "T1"), 1e-6);
		find("Seen", "true", "X1", "T0");
		assertEquals(0.31 * 0.9 / (0.31 * 0.9 + 0.69 * 0.2), bayesBall("Slow", "X1", "T0"), 1e-6);
	}

	private void steps(String rough, String slow, String seen, String wetter, String... steps) throws Exception {
		type("Region", "R1", "R2");
		type("Vehicle", "X1");
		ordered("TimeStep", steps);
		mfrag("Rough_MFrag", "q:Region").bool("Rough", "q").setTableFunction(rough);
		mfrag("At_MFrag", "y:Vehicle", "u:TimeStep").entity("At", "Region", "y", "u");
		MFragOf m = mfrag("Slow_MFrag", "x:Vehicle", "t:TimeStep", "p:TimeStep", "r:Region");
		ResidentNode slowNode = m.bool("Slow", "x", "t");
		slowNode.setTableFunction(slow);
		m.input("Slow", "x", "p");
		m.input("Rough", "r");
		m.link("r", "At", "x", "t");
		if (wetter != null) { // a second node that depends on its own step before
			ResidentNode wetterNode = m.bool("Wetter", "x", "t");
			wetterNode.setTableFunction(wetter);
			m.edge(slowNode, wetterNode);
			InputNode before = new InputNode("I_Wetter", m.mfrag);
			m.mfrag.addInputNode(before);
			before.setInputInstanceOf(wetterNode);
			before.getResidentNodePointer().addOrdinaryVariable(m.mfrag.getOrdinaryVariableByName("x"), 0);
			before.getResidentNodePointer().addOrdinaryVariable(m.mfrag.getOrdinaryVariableByName("p"), 1);
			before.updateLabel();
			m.edge(before, wetterNode);
		}
		MFragOf seenMFrag = mfrag("Seen_MFrag", "z:Vehicle", "s:TimeStep");
		seenMFrag.bool("Seen", "z", "s").setTableFunction(seen);
		seenMFrag.input("Slow", "z", "s");
	}

	@Test
	public void randomModelsWithStepsHaveTheAnswersOfTheDefaultAlgorithm() throws Exception {
		random = new Random(4204);
		int asked = 0;
		for (int k = 0; k < 25; k++) {
			clear();
			String[] steps = k % 2 == 0 ? new String[] { "T0", "T1" } : new String[] { "T0", "T1", "T2" };
			boolean two = random.nextBoolean();
			steps("lpd2 " + chance(), script("any { r : Rough(r) }", "any { p : Slow(x, p) }"), script("Slow(z, s)"),
					two ? script("Slow(x, t) and any { p : Wetter(x, p) }", "Slow(x, t)") : null, steps);
			List<String[]> nodes = new ArrayList<String[]>();
			nodes.add(new String[] { "Rough", "R1" });
			nodes.add(new String[] { "Rough", "R2" });
			for (String step : steps) {
				find("At", "R" + (1 + random.nextInt(2)), "X1", step);
				nodes.add(new String[] { "Slow", "X1", step });
				nodes.add(new String[] { "Seen", "X1", step });
				if (two) {
					nodes.add(new String[] { "Wetter", "X1", step });
				}
			}
			asked += compare(k, nodes);
		}
		assertTrue("asked " + asked, asked > 100);
	}

	/** Makes a third of the nodes findings and asks for each other one in both ways. */
	private int compare(int model, List<String[]> nodes) throws Exception {
		List<String[]> open = new ArrayList<String[]>();
		String known = "";
		for (String[] node : nodes) {
			if (random.nextInt(3) == 0) {
				find(node[0], String.valueOf(random.nextBoolean()), Arrays.copyOfRange(node, 1, node.length));
				known += Arrays.toString(node) + " ";
			} else {
				open.add(node);
			}
		}
		for (String[] node : open) {
			String[] arguments = Arrays.copyOfRange(node, 1, node.length);
			assertEquals(model + ": " + Arrays.toString(node) + ", known " + known, defaultAlgorithm(node[0], arguments), bayesBall(node[0], arguments), 1e-5);
		}
		return open.size();
	}

	/** No flight goes to A1, so Busy(A1) has its default distribution. What is known about its child still counts. */
	@Test
	public void theChildOfADefaultDistributionCounts() throws Exception {
		flights("lpd2 case { any { f : Late(f) } -> { true: 0.7, rest }; else -> { true: 0.4, rest } }", "lpd2 case { Busy(b) -> { true: 0.9, rest }; else -> { true: 0.3, rest } }", 1, 2);
		find("Goal", "A2", "F1");
		find("Shut", "true", "A1");
		assertEquals(0.36 / 0.54, defaultAlgorithm("Busy", "A1"), 1e-6);
		assertEquals(0.36 / 0.54, bayesBall("Busy", "A1"), 1e-6);
	}

	private void flights(String busy, String shut, int flights, int airports) throws Exception {
		String[] flight = { "F1", "F2", "F3" }, airport = { "A1", "A2" };
		type("Flight", Arrays.copyOf(flight, flights));
		type("Airport", Arrays.copyOf(airport, airports));
		MFragOf late = mfrag("Late_MFrag", "x:Flight");
		ResidentNode parent = late.bool("Late", "x"), child = late.bool("Angry", "x");
		parent.setTableFunction("lpd2 " + chance());
		child.setTableFunction(script("Late(x)"));
		late.edge(parent, child);
		MFragOf missed = mfrag("Missed_MFrag", "y:Flight");
		missed.bool("Missed", "y").setTableFunction(script("Late(y) and Angry(y)", "Late(y)"));
		missed.input("Late", "y");
		missed.input("Angry", "y");
		mfrag("Goal_MFrag", "w:Flight").entity("Goal", "Airport", "w");
		MFragOf busyMFrag = mfrag("Busy_MFrag", "a:Airport", "f:Flight");
		busyMFrag.bool("Busy", "a").setTableFunction(busy);
		busyMFrag.input("Late", "f");
		busyMFrag.link("a", "Goal", "f");
		MFragOf shutMFrag = mfrag("Shut_MFrag", "b:Airport");
		shutMFrag.bool("Shut", "b").setTableFunction(shut);
		shutMFrag.input("Busy", "b");
	}

	private String chance() {
		return "{ true: 0." + (random == null ? 5 : 1 + random.nextInt(9)) + ", rest }";
	}

	private String script(String... conditions) {
		StringBuilder script = new StringBuilder("lpd2 case { ");
		for (String condition : conditions) {
			script.append(condition).append(" -> ").append(chance()).append("; ");
		}
		return script + "else -> " + chance() + " }";
	}

	@Test
	public void randomModelsWithoutStepsHaveTheAnswersOfTheDefaultAlgorithm() throws Exception {
		random = new Random(1);
		int asked = 0;
		for (int k = 0; k < 25; k++) {
			clear();
			int flights = 1 + random.nextInt(3), airports = 1 + random.nextInt(2);
			flights(script("any { f : Late(f) }"), script("Busy(b)"), flights, airports);
			for (int i = 1; i <= flights; i++) {
				find("Goal", "A" + (1 + random.nextInt(airports)), "F" + i);
			}
			List<String[]> nodes = new ArrayList<String[]>();
			for (String node : new String[] { "Late", "Angry", "Missed", "Busy", "Shut" }) {
				boolean ofAirport = node.equals("Busy") || node.equals("Shut");
				for (int i = 1; i <= (ofAirport ? airports : flights); i++) {
					nodes.add(new String[] { node, (ofAirport ? "A" : "F") + i });
				}
			}
			asked += compare(k, nodes);
		}
		assertTrue("asked " + asked, asked > 100);
	}
}
