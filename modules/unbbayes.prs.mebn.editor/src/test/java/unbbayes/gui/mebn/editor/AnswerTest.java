package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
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
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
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
		assertEquals(38, answer.getNodes().size());
		assertEquals(62, answer.getArcs());
		assertEquals(Arrays.asList("DangerToSelf(ST0, T0)", "HarmPotential(ST1, T0)", "HarmPotential(ST2, T0)",
				"HarmPotential(ST3, T0)", "HarmPotential(ST4, T0)", "OperatorSpecies(ST1)", "OperatorSpecies(ST2)", "OperatorSpecies(ST3)",
				"OperatorSpecies(ST4)"), names(answer.shown(Answer.Scope.PARENTS)));
		List<String> depends = names(answer.shown(Answer.Scope.DEPENDS));
		assertTrue(depends.contains("ZoneNature(Z2)"));
		assertFalse("an effect of something else", depends.contains("ItExists(ST1)"));
		assertEquals(38, answer.shown(Answer.Scope.ALL).size());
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
		assertEquals(18, answer.getKnown().size());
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
		assertArrayEquals(new int[] {8, 0}, new int[] {answer.parentsOf(asked).size(), answer.getWarnings().size()});
	}
}
