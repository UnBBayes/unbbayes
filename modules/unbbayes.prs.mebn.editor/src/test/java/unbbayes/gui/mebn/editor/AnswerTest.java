package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ssbn.FindingsCheck.Outcome;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGenerator;
import unbbayes.util.PercentText;

/** What the <i>Beliefs</i> view shows of an answer, and the "what if" on it (#2881), with the StarTrek example. */
public class AnswerTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");

	private MultiEntityBayesianNetwork model;
	private ModelController commands;
	private Answer answer;

	@Before
	public void ask() throws Exception {
		model = new UbfIO().loadMebn(new File(FOLDER, "StarTrek.ubf"));
		commands = new ModelController(model);
		commands.loadFindings(new File(FOLDER, "KnowledgeBase_Situation1.plm"));
		answer = ask("DangerToSelf", "ST0", "T0");
	}

	private Answer ask(String node, String... entities) throws Exception {
		Query query = new MEBNQueryService().createQuery(model, node, entities);
		SSBN ssbn = commands.query(Collections.singletonList(query));
		return Answer.of(ssbn, query, model);
	}

	/** PowerLoom is one for the whole program. */
	@After
	public void close() {
		commands.clearKnowledgeBase();
	}

	private Node node(String name) {
		for (Node node : answer.getNodes()) {
			if (answer.nameOf(node).equals(name)) {
				return node;
			}
		}
		throw new AssertionError(name + " isn't in " + names(answer.getNodes()));
	}

	private List<String> names(Collection<Node> nodes) {
		return nodes.stream().map(answer::nameOf).sorted(Entities.BY_NAME).collect(Collectors.toList());
	}

	private List<Float> numbers() {
		List<Float> numbers = new ArrayList<>();
		for (Node node : answer.getNodes()) {
			for (int i = 0; i < node.getStatesSize(); i++) {
				numbers.add(answer.beliefIn(node, i));
			}
		}
		return numbers;
	}

	private static int state(Node node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(name)) {
				return i;
			}
		}
		throw new AssertionError(node + " has no state " + name);
	}

	@Test
	public void theAnswerAndItsParentsAreAFewOfTheNodes() {
		assertEquals("DangerToSelf(ST0, T0)", answer.nameOf(answer.getAsked()));
		assertEquals(40, answer.getNodes().size());
		assertEquals(69, answer.getArcs());
		assertEquals(Arrays.asList("DangerToSelf(ST0, T0)", "HarmPotential(ST1, T0)", "HarmPotential(ST2, T0)",
				"HarmPotential(ST3, T0)", "HarmPotential(ST4, T0)", "OperatorSpecies(ST1)", "OperatorSpecies(ST2)", "OperatorSpecies(ST3)",
				"OperatorSpecies(ST4)"), names(answer.shown(Answer.Scope.PARENTS)));
		List<String> depends = names(answer.shown(Answer.Scope.DEPENDS));
		assertTrue(depends.contains("ZoneNature(Z2)"));
		assertFalse("an effect of something else", depends.contains("ItExists(ST1)"));
		assertEquals(40, answer.shown(Answer.Scope.ALL).size());
	}

	/** The engine gives some entities back in lower case, and another algorithm gives no list of nodes. */
	@Test
	public void entitiesAreSpelledAsTheUserEnteredThem() throws Exception {
		assertEquals("HarmPotential__st3_T0", node("HarmPotential(ST3, T0)").getName());
		commands.setSSBNGenerator(new BayesBallSSBNGenerator());
		answer = ask("DangerToSelf", "ST0", "T0");
		assertEquals("DangerToSelf(ST0, T0)", answer.nameOf(answer.getAsked()));
		assertEquals("HarmPotential", answer.residentOf(node("HarmPotential(ST3, T0)")).getName());
		for (Node node : answer.getNodes()) {
			String entities = answer.nameOf(node).replaceFirst("[^(]*", "");
			assertEquals(entities.toUpperCase(Locale.ROOT), entities);
		}
		assertEquals("its network leaves one observation out", 17, answer.getKnown().size());
	}

	@Test
	public void theObservationsOfTheKnowledgeBaseAreListedAndStay() {
		assertEquals(19, answer.getKnown().size());
		assertEquals("CloakMode(ST1)", answer.nameOf(answer.getKnown().get(0)));
		Node known = node("StarshipClass(ST1)");
		assertEquals("Freighter", answer.observedState(known));
		List<Float> before = numbers();
		assertSame(Outcome.ANSWERED, answer.observe(known, state(known, "Cruiser")));
		assertTrue(answer.getAdded().isEmpty());
		assertEquals("Freighter", answer.observedState(known));
		assertEquals(before, numbers());
	}

	@Test
	public void whatIsAddedChangesTheNumbersAtOnceAndClearingBringsThemBack() {
		List<Float> before = numbers();
		int observations = findings();
		Node harm = node("HarmPotential(ST3, T0)"), asked = answer.getAsked();
		int un = state(asked, "Un");
		float wasUn = answer.beliefIn(asked, un);

		assertSame(Outcome.ANSWERED, answer.observe(harm, state(harm, "false")));
		assertEquals("false", answer.observedState(harm));
		assertEquals(1, answer.beliefIn(harm, state(harm, "false")), 0.000001);
		assertTrue(answer.beliefIn(asked, un) < wasUn);
		assertEquals(wasUn, answer.beliefBefore(asked, un), 0);
		assertEquals("what is known stays known", "Freighter", answer.observedState(node("StarshipClass(ST1)")));
		assertEquals("the knowledge base doesn't get it", observations, findings());

		answer.observe(node("CloakMode(ST3)"), 0);
		assertEquals(2, answer.getAdded().size());
		answer.clearAdded();
		assertEquals(before, numbers());
		assertTrue(answer.getAdded().isEmpty());
		assertNull(answer.observedState(harm));
	}

	private int findings() {
		Words words = new Words(Locale.ENGLISH);
		return new Evidence(commands, new Entities(commands, words), words).count();
	}

	@Test
	public void aSecondClickTakesItBackAndAnotherStateReplacesIt() {
		List<Float> before = numbers();
		Node harm = node("HarmPotential(ST3, T0)");
		answer.observe(harm, 0);
		List<Float> one = numbers();
		answer.observe(harm, 1);
		assertEquals(1, answer.getAdded().size());
		assertNotEquals(one, numbers());
		answer.observe(harm, 0);
		assertEquals(one, numbers());
		answer.observe(harm, 0);
		assertEquals(before, numbers());
	}

	/** On older versions every number became 0 and stayed wrong (#2923, #2926). */
	@Test
	public void anObservationThatCantBeTrueIsntAdded() {
		Node harm = node("HarmPotential(ST2, T0)"), other = node("HarmPotential(ST3, T0)");
		answer.observe(other, 0);
		List<Float> before = numbers();
		assertEquals("impossible", 0, answer.beliefIn(harm, state(harm, "false")), 0);
		assertSame(Outcome.IMPOSSIBLE, answer.observe(harm, state(harm, "false")));
		assertEquals(Collections.singletonList(other), answer.getAdded());
		assertEquals(before, numbers());
	}

	@Test
	public void numbersNeverRoundToCertainty() {
		PercentText percent = new PercentText(1, Locale.ENGLISH);
		Node harm = node("HarmPotential(ST2, T0)");
		assertEquals("100.0%", percent.format(answer.beliefIn(harm, state(harm, "true"))));
		assertEquals("0.0%", percent.format(answer.beliefIn(harm, state(harm, "false"))));
	}

	/** <i>absurd</i> is hidden only when it is impossible, and no other state ever is. */
	@Test
	public void absurdIsHiddenOnlyWhenItIsImpossible() {
		int shown = 0, hidden = 0;
		for (Node node : answer.getNodes()) {
			List<Integer> states = answer.statesOf(node);
			for (int i = 0; i < node.getStatesSize(); i++) {
				boolean impossible = Answer.isAbsurd(node, i) && answer.beliefIn(node, i) == 0;
				assertEquals(node + " " + node.getStateAt(i), !impossible, states.contains(i));
				if (Answer.isAbsurd(node, i)) {
					hidden += impossible ? 1 : 0;
					shown += impossible ? 0 : 1;
				}
			}
		}
		assertTrue("both cases are in the example: " + shown + ", " + hidden, shown > 0 && hidden > 0);
	}

	@Test
	public void theMostLikelyStateIsTheOneWithTheHighestNumber() {
		Node asked = answer.getAsked();
		assertEquals("Un", asked.getStateAt(answer.mostLikely(asked)));
		// the knowledge base doesn't say in which zone ST0 is, so one message says that each zone counted (#4183)
		assertArrayEquals(new int[] {8, 1}, new int[] {answer.parentsOf(asked).size(), answer.getWarnings().size()});
	}

	/**
	 * The case of #2926: 170 reports for one state and then 170 for another push each state out of the range of a float on the way. The numbers have a
	 * closed form: each report names the true type with 0.98 and each other one with 0.01, so only the difference of the counts matters.
	 */
	@Test
	public void aZeroIsNeverAStateThatWasLostOnTheWay() throws Exception {
		commands.clearKnowledgeBase();
		File vehicles = new File("examples/mebn/VehicleIdentification/VehicleIdentification.ubf");
		model = new UbfIO().loadMebn(vehicles);
		String[] states = {"NonVehicle", "Tracked", "Wheeled"};
		StringBuilder table = new StringBuilder();
		for (int s = 0; s < 3; s++) {
			table.append(s == 2 ? "" : "if any obj have ( ObjectType = " + states[s] + " ) ").append("[ NonVehicle = " + (s == 0 ? 0.98 : 0.01)
					+ ", Tracked = " + (s == 1 ? 0.98 : 0.01) + ", Wheeled = " + (s == 2 ? 0.98 : 0.01) + " ]").append(s == 2 ? "" : " else ");
		}
		model.getDomainResidentNode("ObjectType").setTableFunction("[ NonVehicle = 0.2, Tracked = 0.5, Wheeled = 0.3 ]");
		model.getDomainResidentNode("ImageTypeReport").setTableFunction(table.toString());
		commands = new ModelController(model);
		commands.loadFindings(reports("TRACKED", 170, "WHEELED", 170));
		answer = ask("ObjectType", "Obj1");
		Node type = answer.getAsked();
		assertEquals(0.625, answer.beliefIn(type, state(type, "Tracked")), 1e-4); // 0.5 : 0.3
		assertEquals(0.375, answer.beliefIn(type, state(type, "Wheeled")), 1e-4);
		// and after an observation of the user's, and without it again
		assertEquals(Outcome.ANSWERED, answer.observe(type, state(type, "Wheeled")));
		assertEquals(1, answer.beliefIn(type, state(type, "Wheeled")), 1e-6);
		answer.clearAdded();
		assertEquals(0.625, answer.beliefIn(type, state(type, "Tracked")), 1e-4);
		assertEquals(0.375, answer.beliefIn(type, state(type, "Wheeled")), 1e-4);
	}

	/** A knowledge base with so many reports on one object that name the first type, and then so many that name the second. */
	private static File reports(String first, int firsts, String second, int seconds) throws Exception {
		String module = "\"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\"";
		StringBuilder text = new StringBuilder("(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE " + module + "\n  :CASE-SENSITIVE? FALSE)\n(IN-MODULE " + module
				+ ")\n(IN-DIALECT :KIF)\n(ASSERT (OBJECT_LABEL OBJ1))\n(ASSERT (REGION_LABEL RGN1))\n(ASSERT (= (LOCATION OBJ1) RGN1))\n(ASSERT (TIMESTEP_LABEL T0))\n");
		for (int i = 1; i <= firsts + seconds; i++) {
			String report = String.format("RPT%04d", i); // an alphabetical order is this order too
			text.append("(ASSERT (REPORT_LABEL " + report + "))\n(ASSERT (= (REPORTEDOBJECT " + report + ") OBJ1))\n(ASSERT (= (REPORTEDREGION " + report
					+ ") RGN1))\n(ASSERT (= (IMAGETYPEREPORT " + report + ") " + (i <= firsts ? first : second) + "))\n");
		}
		File file = File.createTempFile("reports", ".plm");
		file.deleteOnExit();
		Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** The engine takes away the arcs from observed numbers and adds nodes that only compare. The answer has the arcs of the model (#4151). */
	@Test
	public void anObservedNumberKeepsItsArcs() throws Exception {
		commands.clearKnowledgeBase();
		File folder = new File(FOLDER.getParentFile(), "ServerRoom");
		model = new UbfIO().loadMebn(new File(folder, "ServerRoom.ubf"));
		commands = new ModelController(model);
		commands.loadFindings(new File(folder, "ServerRoom.plm"));
		List<String> readings = Arrays.asList("Reading(S1)", "Reading(S2)", "Reading(S3)");
		for (boolean number : new boolean[] {false, true}) {
			if (number) { // the observed readings are between two numbers now
				commands.makeNumber(model.getDomainResidentNode("Alarm"), new NodeNumber(NumericType.real(-50, 150)));
				model.getDomainResidentNode("Alarm").setTableFunction("lpd2 truncate(normal(max { s : Reading(s) }, 1), -50, 150)");
			}
			answer = ask("Alarm", "R1");
			assertEquals(readings, names(answer.parentsOf(node("Alarm(R1)"))));
			assertEquals(Arrays.asList("Temperature(R1)"), names(answer.parentsOf(node("Reading(S1)"))));
			assertEquals(Arrays.asList("Alarm(R1)", "Cooling(R1)", "Reading(S1)", "Reading(S2)", "Reading(S3)", "Temperature(R1)"),
					names(answer.shown(Answer.Scope.DEPENDS)));
			assertEquals(7, answer.getArcs());
			assertTrue("the calculated network has fewer", answer.getNetwork().getEdges().stream()
					.noneMatch(arc -> arc.getOriginNode() == node("Reading(S1)")));
		}
	}
}
