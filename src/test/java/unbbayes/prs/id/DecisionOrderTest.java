package unbbayes.prs.id;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runners.model.Statement;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.controller.SENController;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TablesRefusedException;
import unbbayes.prs.bn.TreeVariable;
import javax.swing.undo.UndoManager;

/**
 * Tests of {@link DecisionOrder} (#4120): decisions without an order between them are calculated only where every order gives the same
 * answers. The right numbers come from {@link Diagram#listPlans}, which lists <b>all</b> plans and uses only the tables.
 */
public class DecisionOrderTest {

	private static final double DELTA = .01;

	private static final int SHORT = 4;

	/**
	 * A Build runs one round in {@value #SHORT}, the nightly Build all of them (#3624): GitHub names the event that started a Build. To run
	 * them all here: <code>mvn test -Dtest=DecisionOrderTest -Dunbbayes.test.full=true</code>.
	 */
	private static final int PART = "schedule".equals(System.getenv("GITHUB_EVENT_NAME")) || Boolean.getBoolean("unbbayes.test.full") ? 1 : SHORT;

	/** the seed of the round that runs, or null */
	private Integer seed;

	/** A failure names the seed, also when a calculation throws something. */
	@Rule
	public final TestRule namesTheSeed = (test, description) -> new Statement() {
		@Override
		public void evaluate() throws Throwable {
			try {
				test.evaluate();
			} catch (Throwable failure) {
				if (seed == null) {
					throw failure;
				}
				throw new AssertionError("new Random(" + seed + "): " + failure, failure);
			}
		}
	};

	// ---- the rule ----

	@Test
	public void separateParts() throws Exception {
		// X -> A with its utility, and B with one of its own: B knows less, but nothing joins them
		Diagram diagram = new Diagram("X", "A:X", "B").utility("X A", 1, 2, 3, 4).utility("B", 5, 6);
		assertOrder(diagram, true, "B", "A"); // the fewest known chance nodes first

		diagram.utility("A B", 0, 0, 0, 0); // joins the parts, even with zeros
		assertMissing(diagram, "A", "B");
	}

	@Test
	public void theSameIsKnown() throws Exception {
		assertOrder(new Diagram("A", "B").utility("A B", 10, 0, 0, 9), true, "A", "B");
		assertOrder(new Diagram("X", "B:X", "A:X").utility("A B", 10, 0, 0, 9), true, "A", "B");
		// B knows X from C, which comes before it
		assertOrder(new Diagram("X", "C:X", "B:C", "A:X").utility("A B", 10, 0, 0, 9), true, "A", "C", "B");
	}

	/** An arc also passes on what is known, so a pair that was fine can fail after another one is settled. */
	@Test
	public void anArcCanMakeAnotherPairFail() throws Exception {
		String[] utility = { "A B", "B C", "C X" };
		Diagram before = new Diagram("X", "A", "B", "C");
		Diagram after = new Diagram("X", "A:X", "B:A", "C");
		for (String parents : utility) {
			before.utility(parents, 1, 2, 3, 4);
			after.utility(parents, 1, 2, 3, 4);
		}
		assertOrder(before, true, "A", "B", "C");
		assertMissing(after, "A", "C");
	}

	@Test
	public void theArcsGiveTheOrder() throws Exception {
		assertOrder(new Diagram("B", "X:B", "A:X").utility("A B", 1, 2, 3, 4), false, "B", "A");
		assertOrder(new Diagram("X"), false);
	}

	/** Neither the place of the nodes in the file nor the way the calculation goes may change the order. */
	@Test
	public void thePlaceInTheFileDoesNotMatter() throws Exception {
		Random random = new Random(1);
		for (int run = 0; run < 500; run++) {
			ProbabilisticNetwork net = new Diagram(random).build();
			String before = describe(DecisionOrder.of(net.getNodes()));
			List<Node> nodes = new ArrayList<Node>(net.getNodes());
			Collections.shuffle(nodes, random);
			assertEquals("run " + run, before, describe(DecisionOrder.of(nodes)));
		}
	}

	// ---- the numbers ----

	/** One best value is 10 and the other 5: X is known at B only if A, which sees it, comes first. */
	@Test
	public void whereTheOrderMatters() throws Exception {
		Diagram diagram = new Diagram("X", "A:X", "B").utility("X B", 10, 0, 0, 10);
		diagram.tables.put("X", new double[] { .5 });
		assertEquals(10, diagram.listPlans(Arrays.asList("A", "B"), none()).get("best"), 1e-9);
		assertEquals(5, diagram.listPlans(Arrays.asList("B", "A"), none()).get("best"), 1e-9);
		assertMissing(diagram, "A", "B");

		ProbabilisticNetwork net = diagram.build();
		try {
			new JunctionTreeAlgorithm(net).run();
			fail("The order matters and is missing");
		} catch (IllegalStateException expected) {
			// the window shows this text, so no Java name comes before it
			assertEquals(DecisionOrder.of(net.getNodes()).getMissingText(Locale.getDefault()),
					SENController.compilationErrorMessage(expected, net, null));
		}
		try {
			BestPlan.of(net);
			fail("The order matters and is missing");
		} catch (IllegalStateException expected) {
			assertEquals(DecisionOrder.of(net.getNodes()).getMissingText(Locale.getDefault()), expected.getMessage());
		}
		ActionResult result = expectedUtilities(net);
		assertFalse(result.toString(), result.isOk());
		assertTrue(result.toString(), result.toString().contains("A and B"));
	}

	/** The window shows the same numbers as the list of all plans, whichever order the arcs would give, and no arc is added. */
	@Test
	public void everyOrderGivesTheSameNumbers() throws Exception {
		int separate = 0;
		int passed = 0;
		int different = 0;
		for (int run : seeds(12000)) {
			Diagram diagram = new Diagram(new Random(run));
			DecisionOrder order = DecisionOrder.of(diagram.build().getNodes());
			if (order.isFound() && !order.isChosen()) {
				continue;
			}
			List<Map<String, Double>> plans = new ArrayList<Map<String, Double>>();
			for (List<String> next : diagram.allOrders()) {
				plans.add(diagram.listPlans(next, none()));
			}
			if (plans.contains(null)) {
				continue; // too many plans to list
			}
			if (!order.isFound()) {
				different += plans.stream().anyMatch(plan -> Math.abs(plan.get("best") - plans.get(0).get("best")) > DELTA) ? 1 : 0;
				continue;
			}
			passed++;
			separate += new Diagram(new Random(run)).isOneKnowingMore() ? 1 : 0;
			ProbabilisticNetwork net = diagram.build();
			int edges = net.getEdges().size();
			Map<String, Double> numbers = calculate(net, none());
			assertEquals("run " + run, edges, net.getEdges().size());
			assertFalse("run " + run, OptionValues.isReadAtTheRoot((DecisionNode) net.getNode(order.getDecisions().get(0).getName())));
			for (int i = 0; i < plans.size(); i++) {
				String where = "run " + run + ", " + diagram.allOrders().get(i);
				assertSame(where, plans.get(i), numbers);
				assertSame(where, plans.get(i), calculate(diagram.build(diagram.allOrders().get(i)), none()));
			}
		}
		assertTrue("passed " + passed + ", with separate parts " + separate + ", failed and different " + different,
				passed > 3000 / PART && separate > 500 / PART && different > 300 / PART);
	}

	/** Options chosen and evidence entered. With evidence after an open decision, what is shown has the meaning in {@link MissingUtilities}. */
	@Test
	public void everyOrderGivesTheSameNumbersWithEvidence() throws Exception {
		int before = 0;
		int late = 0;
		int lateApart = 0;
		int hidden = 0;
		for (int run : seeds(20000)) {
			Random random = new Random(run);
			Diagram diagram = new Diagram(random);
			DecisionOrder order = DecisionOrder.of(diagram.build().getNodes());
			if (!order.isChosen()) {
				continue;
			}
			Map<String, Integer> entered = new HashMap<String, Integer>();
			for (String name : diagram.parents.keySet()) {
				if (random.nextInt(diagram.isDecision(name) ? 4 : 2) == 0) {
					entered.put(name, random.nextInt(2));
				}
			}
			boolean isLate = diagram.decisions().stream().anyMatch(decision -> diagram.hasEvidenceBelow(decision, entered));
			Map<String, Double> numbers = calculate(diagram.build(), entered);
			hidden += diagram.decisions().stream().anyMatch(decision -> !numbers.containsKey(decision + "=0") && !numbers.containsKey(decision + "=1")) ? 1 : 0;
			boolean isCounted = false;
			for (List<String> next : diagram.allOrders()) {
				Map<String, Double> plans = diagram.listPlans(next, entered);
				if (plans == null) {
					continue;
				}
				String where = "run " + run + ", " + next + ", " + entered;
				assertSame(where, plans, numbers);
				// an arc also passes on what is known, so more numbers can be behind a "?", and never fewer
				Map<String, Double> withArcs = calculate(diagram.build(next), entered);
				assertSame(where, plans, withArcs);
				assertTrue(where, numbers.keySet().containsAll(withArcs.keySet()));
				isCounted = true;
			}
			if (isCounted) {
				before += isLate ? 0 : 1;
				late += isLate ? 1 : 0;
				lateApart += isLate && diagram.isOneKnowingMore() ? 1 : 0;
			}
		}
		assertTrue("before " + before + ", late " + late + ", in separate parts " + lateApart + ", hidden " + hidden,
				before > 2000 / PART && late > 2000 / PART && lateApart > 100 / PART && hidden > 100 / PART);
	}

	/** The plan is compared for the chosen order only: it shows a later decision for the best choice at the earlier one. */
	@Test
	public void theBestPlanOfTheChosenOrder() throws Exception {
		int first = 0;
		int next = 0;
		int results = 0;
		for (int run : seeds(12000)) {
			Diagram diagram = new Diagram(new Random(run));
			ProbabilisticNetwork net = diagram.build();
			DecisionOrder order = DecisionOrder.of(net.getNodes());
			if (!order.isChosen()) {
				continue;
			}
			List<String> names = order.getDecisions().stream().map(Node::getName).collect(Collectors.toList());
			if (diagram.listPlans(names, none()) == null) {
				continue;
			}
			new JunctionTreeAlgorithm(net).run();
			BestPlan plan = BestPlan.of(net);
			assertEquals("run " + run, names.get(0), plan.getFirstOpenDecision());
			for (BestPlan.Entry entry : plan.getEntries()) {
				String name = entry.getNode().getName();
				if (!diagram.isDecision(name)) {
					continue;
				}
				String where = "run " + run + ", " + name;
				Map<String, Integer> given = new HashMap<String, Integer>();
				entry.getAssumedChoices().forEach((node, state) -> given.put(node, Integer.valueOf(state.substring(1))));
				if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
					assertOptions(where, diagram.listPlans(names, given), name, entry.getValues());
					first += given.isEmpty() ? 1 : 0;
					next += given.isEmpty() ? 0 : 1;
				}
				for (BestPlan.Result result : entry.getResults()) {
					Map<String, Integer> then = new HashMap<String, Integer>(given);
					result.getGiven().forEach((node, state) -> then.put(node, Integer.valueOf(state.substring(1))));
					assertOptions(where + " " + then, diagram.listPlans(names, then), name, result.getExpectedUtilities());
					results++;
				}
			}
		}
		assertTrue("first " + first + ", next " + next + ", results " + results, first > 1000 / PART && next > 1000 / PART && results > 500 / PART);
	}

	/**
	 * X has three states and both decisions see it. What is known about X comes from likelihood evidence on Y. In half of the networks,
	 * one of the three options of B is ruled out. U depends on X and on both decisions.
	 */
	@Test
	public void threeStatesAndLikelihoods() throws Exception {
		for (int run = 0; run < 300; run++) {
			Random random = new Random(run);
			double[] x = { .2, .3, .5 };
			double[] y = random.doubles(3, .1, .9).map(value -> (float) value).toArray(); // P(Y = s0 | X)
			float[] likelihood = { 1, .25f };
			double[][][] u = new double[3][3][3]; // X, A, B
			int ruledOut = run % 2 == 0 ? random.nextInt(3) : -1;
			double[] weight = new double[3];
			for (int i = 0; i < 3; i++) {
				weight[i] = x[i] * (y[i] * likelihood[0] + (1 - y[i]) * likelihood[1]);
				for (double[] row : u[i]) {
					Arrays.setAll(row, k -> random.nextInt(100) - 50);
				}
			}
			for (String arc : new String[] { "", "AB", "BA" }) {
				ProbabilisticNetwork net = new ProbabilisticNetwork("net");
				for (Node node : new Node[] { new ProbabilisticNode(), new ProbabilisticNode(), new DecisionNode(), new DecisionNode() }) {
					node.setName("XYAB".substring(net.getNodeCount(), net.getNodeCount() + 1));
					for (int i = 0; i < (node.getName().equals("Y") ? 2 : 3); i++) {
						node.appendState("s" + i);
					}
					if (node instanceof ProbabilisticNode) {
						((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
					}
					net.addNode(node);
				}
				UtilityNode utility = new UtilityNode();
				utility.setName("U");
				utility.getProbabilityFunction().addVariable(utility);
				net.addNode(utility);
				for (String edge : ("XY XA XB XU AU BU " + arc).trim().split(" ")) {
					net.addEdge(new Edge(net.getNode(edge.substring(0, 1)), net.getNode(edge.substring(1))));
				}
				for (int i = 0; i < 3; i++) {
					((ProbabilisticNode) net.getNode("X")).getProbabilityFunction().setValue(i, (float) x[i]);
					((ProbabilisticNode) net.getNode("Y")).getProbabilityFunction().setValue(2 * i, (float) y[i]);
					((ProbabilisticNode) net.getNode("Y")).getProbabilityFunction().setValue(2 * i + 1, (float) (1 - y[i]));
					for (int k = 0; k < 9; k++) {
						utility.getProbabilityFunction().setValue(i + 3 * k, (float) u[i][k % 3][k / 3]);
					}
				}
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				((ProbabilisticNode) net.getNode("Y")).addLikeliHood(likelihood);
				if (ruledOut >= 0) {
					((DecisionNode) net.getNode("B")).addFinding(ruledOut, true);
				}
				algorithm.propagate();
				for (int option = 0; option < 3; option++) {
					double a = 0;
					double b = 0;
					for (int i = 0; i < 3; i++) {
						double bestB = Double.NEGATIVE_INFINITY;
						double bestA = Double.NEGATIVE_INFINITY;
						for (int other = 0; other < 3; other++) {
							bestB = other == ruledOut ? bestB : Math.max(bestB, u[i][option][other]);
							bestA = Math.max(bestA, u[i][other][option]);
						}
						a += weight[i] / Arrays.stream(weight).sum() * bestB;
						b += weight[i] / Arrays.stream(weight).sum() * bestA;
					}
					String where = "run " + run + ", arc " + arc + ", option " + option;
					assertEquals(where, a, ((DecisionNode) net.getNode("A")).getMarginalAt(option), DELTA);
					if (option != ruledOut) {
						assertEquals(where, b, ((DecisionNode) net.getNode("B")).getMarginalAt(option), DELTA);
					}
				}
			}
		}
	}

	/** The refusal names both decisions and says what an arc means, in both languages. */
	@Test
	public void theRefusalSaysWhatToDo() throws Exception {
		DecisionOrder order = DecisionOrder.of(new Diagram("X", "A:X", "B").utility("X B", 10, 0, 0, 10).build().getNodes());
		String english = order.getMissingText(Locale.ROOT);
		assertTrue(english, english.contains("decisions A and B") && english.contains("from A to B: then B knows what A knew"));
		String portuguese = order.getMissingText(new Locale("pt"));
		assertTrue(portuguese, portuguese.contains("decis\u00f5es A e B") && portuguese.contains("de A para B"));
		for (String text : Arrays.asList(english, portuguese)) {
			assertFalse(text, text.contains("{") || text.contains("ordena"));
		}
	}

	/** The plan says so only where the arcs leave the order of open decisions to UnBBayes. */
	@Test
	public void thePlanSaysThatTheOrderIsFree() throws Exception {
		assertEquals("These decisions can be made in any order; the plan starts with A.", chosenText(new Diagram("B", "A"), none()));
		assertEquals("Some of these decisions can be made in any order; the plan starts with A.",
				chosenText(new Diagram("A", "B:A", "C"), none()));
		assertEquals("", chosenText(new Diagram("A", "B:A", "C:B"), none()));
		// once A is made, only B and C are left
		assertEquals("These decisions can be made in any order; the plan starts with B.",
				chosenText(new Diagram("A", "B", "C"), Collections.singletonMap("A", 0)));
		assertEquals("", chosenText(new Diagram("A", "B"), Collections.singletonMap("A", 0)));
	}

	private static String chosenText(Diagram diagram, Map<String, Integer> made) throws Exception {
		for (String name : new ArrayList<String>(diagram.parents.keySet())) {
			diagram.utility(name, 1, 2);
		}
		ProbabilisticNetwork net = diagram.build();
		if (!made.isEmpty()) {
			new JunctionTreeAlgorithm(net).run();
			made.forEach((name, state) -> ((TreeVariable) net.getNode(name)).addFinding(state));
		}
		return DecisionOrder.of(net.getNodes()).getChosenText();
	}

	/** B gets its answer although A, which knows X, has none yet. */
	@Test
	public void theActionAnswers() throws Exception {
		Diagram diagram = new Diagram("X", "A:X", "B").utility("X A", 0, 10, 20, 0).utility("B", 5, 6);
		diagram.tables.put("X", new double[] { .5 });
		ActionResult result = expectedUtilities(diagram.build());
		assertTrue(result.toString(), result.isOk());
		JSONObject data = result.getData();
		assertEquals("B", data.getJSONObject("bestPlan").getString("firstOpenDecision"));
		assertEquals("These decisions can be made in any order; the plan starts with B.", data.getJSONObject("bestPlan").getString("order"));
		assertTrue(result.getSummary(), result.getSummary().endsWith(" These decisions can be made in any order; the plan starts with B."));
		for (int i = 0; i < 2; i++) {
			JSONObject decision = data.getJSONArray("decisions").getJSONObject(i);
			boolean isA = decision.getString("node").equals("A");
			// A = s0 has 10 and A = s1 has 20, each for one half of the cases; the best of B adds 6. For B, the best use of X adds 15
			assertEquals(isA ? 11 : 20, decision.getJSONArray("expectedUtilities").getDouble(0), 1e-4);
			assertEquals(isA ? 16 : 21, decision.getJSONArray("expectedUtilities").getDouble(1), 1e-4);
			assertEquals("s1", decision.getString("best"));
		}
	}

	/** Three decisions: the plan has no numbers for the third one yet, and the answer says so. */
	@Test
	public void theActionSaysWhichDecisionsHaveNoNumbers() throws Exception {
		Diagram diagram = new Diagram("A", "B", "C").utility("A", 1, 2).utility("B", 3, 4).utility("C", 5, 6);
		String summary = expectedUtilities(diagram.build()).getSummary();
		assertTrue(summary, summary.endsWith("Until then, it has no numbers for C. These decisions can be made in any order; the plan starts with A."));
	}

	/** Who asks for an order given by arcs still gets the refusal: the generators of multi-entity decision graphs do. */
	@Test
	public void theStrictCheckStays() throws Exception {
		try {
			new JunctionTreeAlgorithm().sortDecisionNodes(new Diagram("A", "B").utility("A B", 1, 2, 3, 4).build());
			fail("No arc gives the order");
		} catch (Exception expected) {
			assertFalse(String.valueOf(expected.getMessage()).isEmpty());
		}
	}

	/**
	 * {@link ProbabilisticNetwork#compile()}, the older way, gives the numbers of all plans and those of
	 * {@link JunctionTreeAlgorithm#run()} (#4148), also for what is entered after it, and again after it is taken back.
	 */
	@Test
	public void theOlderWayToCompile() throws Exception {
		int ordered = 0;
		int chosen = 0;
		for (int run : seeds(3000)) {
			Random random = new Random(run);
			Diagram diagram = new Diagram(random);
			ProbabilisticNetwork net = diagram.build();
			DecisionOrder order = DecisionOrder.of(net.getNodes());
			if (!order.isFound()) {
				continue;
			}
			Map<String, Integer> entered = new HashMap<String, Integer>();
			for (String name : diagram.parents.keySet()) {
				if (random.nextInt(4) == 0) {
					entered.put(name, random.nextInt(2));
				}
			}
			List<String> names = order.getDecisions().stream().map(Node::getName).collect(Collectors.toList());
			net.compile();
			for (Map<String, Integer> each : Arrays.asList(none(), entered, none())) {
				String where = "run " + run + ", " + each;
				net.initialize();
				each.forEach((name, state) -> ((TreeVariable) net.getNode(name)).addFinding(state));
				net.updateEvidences();
				Map<String, Double> numbers = shown(net, each);
				Map<String, Double> plans = diagram.listPlans(names, each);
				if (plans != null) {
					assertSame(where, plans, numbers);
				}
				Map<String, Double> right = calculate(diagram.build(), each);
				assertEquals(where, right.keySet(), numbers.keySet());
				right.forEach((key, value) -> assertEquals(where + ", " + key, value, numbers.get(key), 1e-6));
			}
			ordered += order.isChosen() ? 0 : 1;
			chosen += order.isChosen() ? 1 : 0;
		}
		assertTrue("ordered " + ordered + ", chosen " + chosen, ordered > 300 / PART && chosen > 300 / PART);
	}

	/** Where the order matters and is missing, the older way refuses with the same text and no name of a Java class before it. */
	@Test
	public void theOlderWayToCompileRefuses() throws Exception {
		ProbabilisticNetwork net = new Diagram("X", "A:X", "B").utility("X B", 10, 0, 0, 10).build();
		try {
			net.compile();
			fail("The order matters and is missing");
		} catch (IllegalStateException expected) {
			assertEquals(DecisionOrder.of(net.getNodes()).getMissingText(Locale.getDefault()), expected.getMessage());
		}
		((ProbabilisticNode) net.getNode("X")).getProbabilityFunction().setValue(0, 7); // and .7 for s1
		net.addEdge(new Edge(net.getNode("A"), net.getNode("B")));
		try {
			net.compile();
			fail("A table doesn't sum to 1");
		} catch (Exception expected) {
			assertEquals("X", ((TablesRefusedException) expected.getCause()).getNamed().getNode().getName());
		}
	}

	// ---- helpers ----

	private static Map<String, Integer> none() {
		return Collections.emptyMap();
	}

	private static ActionResult expectedUtilities(ProbabilisticNetwork net) {
		return ActionRegistry.standard().run(new NetworkSession(net, new UndoManager(), null), "expected_utilities", null);
	}

	private static String describe(DecisionOrder order) {
		return order.isFound() ? order.isChosen() + " " + order.getDecisions().stream().map(Node::getName).collect(Collectors.toList())
				: "missing " + order.getFirst().getName() + " " + order.getSecond().getName();
	}

	/** @return the seeds of the rounds: 0 to rounds - 1 at night, and the first part of them in every other Build */
	private Iterable<Integer> seeds(int rounds) {
		Iterator<Integer> seeds = IntStream.range(0, rounds / PART).iterator();
		return () -> new Iterator<Integer>() {
			@Override
			public boolean hasNext() {
				seed = null; // what fails after the last round has no seed
				return seeds.hasNext();
			}

			@Override
			public Integer next() {
				seed = seeds.next();
				return seed;
			}
		};
	}

	private static void assertOrder(Diagram diagram, boolean isChosen, String... names) throws Exception {
		assertEquals(isChosen + " " + Arrays.asList(names), describe(DecisionOrder.of(diagram.build().getNodes())));
	}

	private static void assertMissing(Diagram diagram, String first, String second) throws Exception {
		assertEquals("missing " + first + " " + second, describe(DecisionOrder.of(diagram.build().getNodes())));
	}

	/** Every number that is shown has to be right; "name=option" is an expected utility, and a chance node has the probability of s0. */
	private static void assertSame(String where, Map<String, Double> right, Map<String, Double> shown) {
		shown.forEach((key, value) -> {
			if (right.containsKey(key)) {
				assertEquals(where + ", " + key, right.get(key), value, DELTA);
			}
		});
	}

	private static void assertOptions(String where, Map<String, Double> plans, String decision, double[] values) {
		for (int option = 0; option < 2; option++) {
			assertEquals(where + " = s" + option, plans.get(decision + "=" + option), values[option], DELTA);
		}
	}

	/** @return what the window shows, without the numbers for which it has a "?" */
	private static Map<String, Double> calculate(ProbabilisticNetwork net, Map<String, Integer> entered) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		entered.forEach((name, state) -> ((TreeVariable) net.getNode(name)).addFinding(state));
		algorithm.propagate();
		return shown(net, entered);
	}

	private static Map<String, Double> shown(ProbabilisticNetwork net, Map<String, Integer> entered) {
		Map<DecisionNode, MissingUtilities> missing = MissingUtilities.of(net);
		Map<String, Double> shown = new HashMap<String, Double>();
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				shown.put(node.getName(), (double) ((ProbabilisticNode) node).getMarginalAt(0));
			} else if (node instanceof DecisionNode && !missing.containsKey(node)) {
				for (int option = 0; option < 2; option++) {
					if (entered.getOrDefault(node.getName(), option) == option) {
						shown.put(node.getName() + "=" + option, (double) ((DecisionNode) node).getMarginalAt(option));
					}
				}
			}
		}
		return shown;
	}

	/** An influence diagram with two states for each node. A name from A to M is a decision, one from N to Z a chance node. */
	private static final class Diagram {

		/** the parents of each node, by name */
		final Map<String, List<String>> parents = new java.util.TreeMap<String, List<String>>();
		/** for a chance node, the probability of s0 for each combination of its parents; the first parent changes fastest */
		final Map<String, double[]> tables = new HashMap<String, double[]>();
		final List<List<String>> utilityParents = new ArrayList<List<String>>();
		final List<double[]> utilities = new ArrayList<double[]>();

		/** @param nodes such as "A:X Y" for A with the parents X and Y */
		Diagram(String... nodes) {
			for (String node : nodes) {
				String[] parts = node.split(":");
				parents.put(parts[0], parts.length == 1 ? new ArrayList<String>() : Arrays.asList(parts[1].split(" ")));
				double[] table = new double[1 << parents.get(parts[0]).size()];
				Arrays.fill(table, .3);
				tables.put(parts[0], table);
			}
		}

		/** Two or three decisions, one to four chance nodes and up to three utilities. */
		Diagram(Random random) {
			List<String> names = new ArrayList<String>(Arrays.asList("A", "B", "C").subList(0, 2 + random.nextInt(2)));
			names.addAll(Arrays.asList("W", "X", "Y", "Z").subList(0, 1 + random.nextInt(4)));
			Collections.shuffle(names, random);
			double density = .15 + .35 * random.nextDouble();
			for (String name : names) {
				List<String> from = new ArrayList<String>();
				for (String earlier : names.subList(0, names.indexOf(name))) {
					if (from.size() < 3 && random.nextDouble() < density) {
						from.add(earlier);
					}
				}
				parents.put(name, from);
				tables.put(name, random.doubles(1 << from.size(), .1, .9).map(value -> (float) value).toArray());
			}
			for (int i = random.nextInt(3); i >= 0; i--) {
				List<String> from = names.stream().filter(name -> random.nextDouble() < .45).limit(3).collect(Collectors.toList());
				if (from.isEmpty()) {
					from.add("A");
				}
				utility(String.join(" ", from), random.ints(1 << from.size(), -50, 50).asDoubleStream().toArray());
			}
		}

		Diagram utility(String from, double... values) {
			utilityParents.add(Arrays.asList(from.split(" ")));
			utilities.add(values);
			return this;
		}

		boolean isDecision(String name) {
			return name.charAt(0) <= 'M';
		}

		List<String> decisions() {
			return parents.keySet().stream().filter(this::isDecision).collect(Collectors.toList());
		}

		List<String> chance() {
			return parents.keySet().stream().filter(name -> !isDecision(name)).collect(Collectors.toList());
		}

		private boolean isAbove(String name, String node) {
			return parents.get(node).stream().anyMatch(parent -> parent.equals(name) || isAbove(name, parent));
		}

		/** @return whether an open decision can still change something that is entered, not through a decision that is made */
		boolean hasEvidenceBelow(String name, Map<String, Integer> entered) {
			return !(isDecision(name) && entered.containsKey(name)) && parents.keySet().stream().filter(child -> parents.get(child).contains(name))
					.anyMatch(child -> !isDecision(child) && entered.containsKey(child) || hasEvidenceBelow(child, entered));
		}

		/** @return whether two decisions without an order know different chance nodes, so that only separate parts can let them pass */
		boolean isOneKnowingMore() {
			List<String> names = decisions();
			return names.stream().anyMatch(one -> names.stream().anyMatch(
					two -> !one.equals(two) && !isAbove(one, two) && !isAbove(two, one) && !known(one).equals(known(two))));
		}

		private List<String> known(String decision) {
			return chance().stream().filter(node -> parents.get(decision).contains(node)
					|| decisions().stream().anyMatch(earlier -> isAbove(earlier, decision) && parents.get(earlier).contains(node)))
					.collect(Collectors.toList());
		}

		/** @return every order of the decisions that the arcs allow */
		List<List<String>> allOrders() {
			List<List<String>> orders = new ArrayList<List<String>>();
			addOrders(new ArrayList<String>(), orders);
			return orders;
		}

		private void addOrders(List<String> begin, List<List<String>> orders) {
			if (begin.size() == decisions().size()) {
				orders.add(begin);
			}
			for (String next : decisions()) {
				if (!begin.contains(next) && decisions().stream().allMatch(other -> begin.contains(other) || !isAbove(other, next))) {
					List<String> more = new ArrayList<String>(begin);
					more.add(next);
					addOrders(more, orders);
				}
			}
		}

		/** @param order decisions that get an arc from each to the next; none to leave the network as it is */
		ProbabilisticNetwork build(List<String> order) throws Exception {
			ProbabilisticNetwork net = new ProbabilisticNetwork("net");
			for (String name : parents.keySet()) {
				Node node = isDecision(name) ? new DecisionNode() : new ProbabilisticNode();
				node.setName(name);
				node.appendState("s0");
				node.appendState("s1");
				if (!isDecision(name)) {
					((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
				}
				net.addNode(node);
			}
			for (String name : parents.keySet()) {
				for (String parent : parents.get(name)) {
					net.addEdge(new Edge(net.getNode(parent), net.getNode(name)));
				}
				if (!isDecision(name)) {
					PotentialTable table = ((ProbabilisticNode) net.getNode(name)).getProbabilityFunction();
					for (int i = 0; i < tables.get(name).length; i++) {
						table.setValue(2 * i, (float) tables.get(name)[i]);
						table.setValue(2 * i + 1, (float) (1 - tables.get(name)[i]));
					}
				}
			}
			for (int i = 0; i < utilities.size(); i++) {
				UtilityNode node = new UtilityNode();
				node.setName("Utility" + i);
				node.getProbabilityFunction().addVariable(node);
				net.addNode(node);
				for (String parent : utilityParents.get(i)) {
					net.addEdge(new Edge(net.getNode(parent), node));
				}
				for (int k = 0; k < utilities.get(i).length; k++) {
					node.getProbabilityFunction().setValue(k, (float) utilities.get(i)[k]);
				}
			}
			for (int i = 1; i < order.size(); i++) {
				if (!parents.get(order.get(i)).contains(order.get(i - 1))) {
					net.addEdge(new Edge(net.getNode(order.get(i - 1)), net.getNode(order.get(i))));
				}
			}
			return net;
		}

		ProbabilisticNetwork build() throws Exception {
			return build(Collections.<String>emptyList());
		}

		/** @return the nodes' places among all nodes; a node's state is the bit at its place */
		private int[] places(List<String> nodes) {
			List<String> all = new ArrayList<String>(parents.keySet());
			return nodes.stream().mapToInt(all::indexOf).toArray();
		}

		/** @return the row of a table for the states of its parents, the first of which changes fastest */
		private static int row(int[] places, int states) {
			int row = 0;
			for (int i = 0; i < places.length; i++) {
				row |= (states >> places[i] & 1) << i;
			}
			return row;
		}

		/**
		 * Lists every plan: for each open decision, an option for each state of the chance nodes that are known by then in this order. An
		 * open decision with evidence below it has one option for all of them, as in {@link MissingUtilities}.
		 * @return the best expected utility of all plans ("best") and of those that always take an option ("A=0"), given what is entered;
		 *         null if there are more than 4096 plans
		 */
		Map<String, Double> listPlans(List<String> order, Map<String, Integer> entered) {
			Map<String, List<String>> known = new HashMap<String, List<String>>();
			Map<String, Integer> firstBit = new HashMap<String, Integer>();
			List<String> seen = new ArrayList<String>();
			int bits = 0;
			for (String decision : order) {
				parents.get(decision).stream().filter(node -> !isDecision(node) && !seen.contains(node)).forEach(seen::add);
				if (!entered.containsKey(decision)) {
					known.put(decision, hasEvidenceBelow(decision, entered) ? Collections.<String>emptyList() : new ArrayList<String>(seen));
					firstBit.put(decision, bits);
					bits += 1 << known.get(decision).size();
				}
			}
			if (bits > 12) {
				return null;
			}
			// The states of all nodes are the bits of a number, and each combination is calculated once, before the plans. Doing it for each
			// plan, with a map of states, took most of the time of these tests.
			int[] chance = places(chance());
			double[][] tablesOfChance = chance().stream().map(tables::get).toArray(double[][]::new);
			int[][] parentsOfChance = chance().stream().map(node -> places(parents.get(node))).toArray(int[][]::new);
			int[][] parentsOfUtilities = utilityParents.stream().map(this::places).toArray(int[][]::new);
			int enteredNodes = 0;
			int enteredStates = 0;
			for (String name : entered.keySet()) {
				int place = places(Collections.singletonList(name))[0];
				enteredNodes |= 1 << place;
				enteredStates |= entered.get(name) << place;
			}
			double[] joints = new double[1 << parents.size()];
			double[] weighted = new double[joints.length];
			for (int states = 0; states < joints.length; states++) {
				if ((states & enteredNodes) != enteredStates) {
					continue; // stays 0
				}
				double joint = 1;
				for (int k = 0; k < chance.length; k++) {
					double first = tablesOfChance[k][row(parentsOfChance[k], states)];
					joint *= (states >> chance[k] & 1) == 0 ? first : 1 - first;
				}
				joints[states] = joint;
				for (int k = 0; k < parentsOfUtilities.length; k++) {
					weighted[states] += joint * utilities.get(k)[row(parentsOfUtilities[k], states)];
				}
			}
			List<String> open = new ArrayList<String>(known.keySet());
			int[] decided = places(open);
			int[] decidedBit = open.stream().mapToInt(firstBit::get).toArray();
			int[][] decidedRow = open.stream().map(decision -> places(known.get(decision))).toArray(int[][]::new);
			int chanceNodes = Arrays.stream(chance).map(place -> 1 << place).sum();
			Map<String, Double> best = new HashMap<String, Double>();
			for (int plan = 0; plan < 1 << bits; plan++) {
				double probability = 0;
				double utility = 0;
				for (int i = 0; i < 1 << chance.length; i++) {
					int states = enteredStates & ~chanceNodes;
					for (int k = 0; k < chance.length; k++) {
						states |= (i >> k & 1) << chance[k];
					}
					for (int k = 0; k < decided.length; k++) {
						states |= (plan >> decidedBit[k] + row(decidedRow[k], states) & 1) << decided[k];
					}
					probability += joints[states];
					utility += weighted[states];
				}
				best.merge("best", utility / probability, Math::max);
				for (String decision : order) {
					int choices = known.containsKey(decision) ? 1 << known.get(decision).size() : 0;
					int choice = known.containsKey(decision) ? plan >> firstBit.get(decision) & (1 << choices) - 1 : 0;
					if (choices == 0) {
						best.merge(decision + "=" + entered.get(decision), utility / probability, Math::max);
					} else if (choice == 0 || choice == (1 << choices) - 1) {
						best.merge(decision + "=" + (choice == 0 ? 0 : 1), utility / probability, Math::max);
					}
				}
			}
			return best;
		}
	}
}
