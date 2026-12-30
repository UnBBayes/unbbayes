package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.FindingsCheck.Outcome;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;

/** What the <i>Beliefs</i> view shows of an answer with numbers (#4151), with the ServerRoom example. */
public class NumberAnswerTest {

	private static final File FOLDER = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");

	private ModelController commands;
	private Answer answer;
	private SSBN ssbn;

	@Before
	public void ask() throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File(FOLDER, "ServerRoom.ubf"));
		commands = new ModelController(model);
		commands.loadFindings(new File(FOLDER, "ServerRoom.plm"));
		Query query = new MEBNQueryService().createQuery(model, "Alarm", new String[] {"R1"});
		ssbn = commands.query(Collections.singletonList(query));
		answer = Answer.of(ssbn, query, model);
	}

	/** PowerLoom is one for the whole program. */
	@After
	public void close() {
		commands.clearKnowledgeBase();
	}

	private Node node(String name) {
		for (Node node : answer.getNodes()) {
			if (answer.nameOf(node).equalsIgnoreCase(name)) {
				return node;
			}
		}
		throw new AssertionError(name + " isn't in " + names(answer.getNodes()));
	}

	private List<String> names(List<Node> nodes) {
		return nodes.stream().map(answer::nameOf).map(String::toLowerCase).sorted().collect(Collectors.toList());
	}

	@Test
	public void theArcsAreThoseOfTheModelAlsoBehindAnObservedNumber() {
		assertEquals("[reading(s1), reading(s2), reading(s3)]", names(answer.parentsOf(node("Alarm(R1)"))).toString());
		assertEquals("[temperature(r1)]", names(answer.parentsOf(node("Reading(S1)"))).toString());
	}

	@Test
	public void anObservedNumberShowsItsValueAndNothingElse() {
		Node read = node("Reading(S1)");
		assertFalse(answer.isNumber(read));
		assertTrue(answer.isKnown(read));
		assertEquals(Collections.singletonList(0), answer.statesOf(read));
		assertEquals("28.4 \u00b0C", answer.observedState(read));
		assertEquals("28.4 \u00b0C", read.getStateAt(0));
	}

	@Test
	public void aNumberHasAnAverageAndNoStates() {
		Node temperature = node("Temperature(R1)");
		assertTrue(answer.isNumber(temperature));
		assertTrue(answer.statesOf(temperature).isEmpty());
		assertNotNull(answer.numberOf(temperature));
		assertNull("states have a reason, numbers have it on their panel", answer.whyClose(temperature));
	}

	@Test
	public void theReasonNamesTheNodesAsTheModelDoes() {
		String why = answer.whyClose(node("Alarm(R1)"));
		assertTrue(why, why.contains(answer.nameOf(node("Temperature(R1)"))));
		assertFalse(why, why.contains("__"));
		assertEquals("Core's panel reads it from the label", answer.nameOf(node("Temperature(R1)")), node("Temperature(R1)").getLabel());
	}

	/** The alarm's table compares the unread reading with 30, so the network has a node that asks the same as the panel's field (#4201). */
	@Test
	public void theChanceOfAValueOrMoreIsThatOfANodeThatAsksTheSame() {
		Node reading = node("Reading(S3)");
		Map<Node, BinEdges> helpers = ssbn.getNumbers().getHelperRanges();
		assertEquals(1, helpers.size());
		Map.Entry<Node, BinEdges> helper = helpers.entrySet().iterator().next();
		int last = helper.getValue().getBinCount() - 1;
		double asked = ((ProbabilisticNode) helper.getKey()).getMarginalAt(last);
		assertTrue(String.valueOf(asked), asked > 0 && asked < 1);
		assertEquals(asked, answer.getNumbers().getAnswer().getChanceFrom(reading, helper.getValue().getEdge(last)), 1e-4);
	}

	/** The view's own calculation takes as long as the query for a large network, so it must not be on the window's thread. */
	@Test
	public void theAnswerIsPreparedOnTheQuestionsThread() throws Exception {
		Query query = new MEBNQueryService().createQuery(commands.getModel(), "Alarm", new String[] {"R1"});
		CountDownLatch told = new CountDownLatch(1);
		AtomicReference<Boolean> onWindowThread = new AtomicReference<Boolean>();
		assertTrue(new QueryRun("ServerRoom", commands, query, result -> onWindowThread.set(SwingUtilities.isEventDispatchThread()),
				result -> told.countDown(), System::currentTimeMillis).start());
		assertTrue(told.await(60, TimeUnit.SECONDS));
		assertEquals("prepared first, on another thread", Boolean.FALSE, onWindowThread.get());
	}

	@Test
	public void whatIsTriedOnAStateMovesTheNumbersToo() {
		Node cooling = node("Cooling(R1)"), temperature = node("Temperature(R1)");
		double before = answer.numberOf(temperature).getAverage();
		assertEquals(Outcome.ANSWERED, answer.observe(cooling, 0));
		assertTrue(before != answer.numberOf(temperature).getAverage());
		answer.takeBack(cooling);
		assertEquals(before, answer.numberOf(temperature).getAverage(), 1e-6);
	}
}
