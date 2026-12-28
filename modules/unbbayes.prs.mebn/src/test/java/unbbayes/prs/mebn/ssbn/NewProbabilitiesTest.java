package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.LIKELIHOOD;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.REPORT;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.STATES;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.TYPE;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.normalized;
import static unbbayes.prs.mebn.ssbn.UncertainEvidencePruningTest.uncertain;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.SessionUndoManager;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * New probabilities beside other evidence (#3482): each finding is entered as its own kind, whatever the order, and the answer is the one that Core
 * gives for the same network and findings, except for new probabilities on several nodes (#3495). The model is the one of {@link UncertainEvidencePruningTest}.
 */
public class NewProbabilitiesTest {

	private static final double[] WANTED = {0.2, 0.3, 0.5};
	private static final Question TYPE_OF_1 = new Question("ObjectType", "Obj1");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** The facts of the last model that was made. */
	private File facts;

	/** Both reports are about Obj1. */
	private Model twoReports(String... more) throws Exception {
		return UncertainEvidencePruningTest.model(facts = folder.newFile(), false, 1, more);
	}

	/** Each report is about an object of its own, and both depend on the weather. */
	private Model twoObjects(String... more) throws Exception {
		return UncertainEvidencePruningTest.model(facts = folder.newFile(), true, 2, more);
	}

	private static double[] ask(Model model, Question question, boolean prune) throws Exception {
		return HeadlessMebn.query(model, Collections.<Finding>emptyList(), Collections.singletonList(question), new Options().prune(prune))
				.getAnswers().get(0).getMarginals();
	}

	/** Asks without pruning about the model that was made last, and gives all of the answer. */
	private SSBN build(Model model, String node, String entity) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		FindingsLoad load = FindingsLoad.read(model.getMebn(), kb, facts);
		load.apply(null);
		load.complete(kb);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] {LaskeyAlgorithmParameters.DO_INITIALIZATION,
				LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_CPT_GENERATION,
				LaskeyAlgorithmParameters.COMPILE_AND_INITIALIZE_SSBN}) {
			parameters.setParameterValue(step, "true");
		}
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "false");
		return service.generateSSBN(Collections.singletonList(service.createQuery(model.getMebn(), node, entity)), kb,
				new LaskeySSBNGenerator(parameters));
	}

	private static double[] marginals(Node node) {
		double[] marginals = new double[STATES.length];
		for (int i = 0; i < marginals.length; i++) {
			marginals[i] = marginal(node, STATES[i]);
		}
		return marginals;
	}

	private static double marginal(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return ((TreeVariable) node).getMarginalAt(i);
			}
		}
		throw new AssertionError(node + " has no " + state);
	}

	/** The example of the issue: one report has a likelihood, the other new probabilities. */
	@Test
	public void theOrderOfTheFindingsSaysNothing() throws Exception {
		double[] type = new double[3], report = new double[3], answer = new double[3];
		for (int s = 0; s < 3; s++) { // the first report first
			for (int r = 0; r < 3; r++) {
				type[s] += TYPE[s] * REPORT[s][r] * LIKELIHOOD[r];
			}
		}
		type = normalized(type);
		for (int s = 0; s < 3; s++) {
			for (int r = 0; r < 3; r++) {
				report[r] += type[s] * REPORT[s][r];
			}
		}
		for (int s = 0; s < 3; s++) {
			for (int r = 0; r < 3; r++) {
				answer[s] += WANTED[r] * type[s] * REPORT[s][r] / report[r];
			}
		}
		for (boolean likelihoodFirst : new boolean[] {true, false}) {
			Model model = twoReports();
			if (likelihoodFirst) {
				uncertain(model, "ImageTypeReport", "Rpt1", LIKELIHOOD, true);
			}
			uncertain(model, "ImageTypeReport", "Rpt2", WANTED, false);
			if (!likelihoodFirst) {
				uncertain(model, "ImageTypeReport", "Rpt1", LIKELIHOOD, true);
			}
			String order = likelihoodFirst ? "likelihood first" : "new probabilities first";
			for (boolean prune : new boolean[] {true, false}) {
				assertArrayEquals(order, answer, ask(model, TYPE_OF_1, prune), 1e-6);
				assertArrayEquals(order + ": the node is on its numbers", WANTED, ask(model, new Question("ImageTypeReport", "Rpt2"), prune), 1e-6);
			}
		}
	}

	/** @return what Core gives for each node of a network with the same findings */
	private static JSONArray core(ProbabilisticNetwork network, JSONObject evidence) {
		JSONArray targets = new JSONArray();
		for (Node node : network.getNodes()) {
			targets.put(node.getName());
		}
		return ActionRegistry.standard().run(new NetworkSession(network, new SessionUndoManager(), null), "query",
				new JSONObject().put("targets", targets).put("evidence", evidence)).getData().getJSONArray("posteriors");
	}

	/**
	 * Asks, and then gives Core the same network with the same findings. New probabilities on one node are Core's soft evidence. On several nodes,
	 * Core fits them together from 4.53.0 on, and MEBN doesn't until #3495: each node gets its numbers divided by its probabilities without any
	 * new ones. So Core gets that as likelihood evidence, which is the same in every version.
	 * TODO #3495: give Core soft evidence for several nodes too.
	 */
	private void checkWithCore(Model model) throws Exception {
		SSBN answer = build(model, "ObjectType", "Obj1");
		ProbabilisticNetwork network = answer.getProbabilisticNetwork();
		Map<String, float[]> ours = new LinkedHashMap<String, float[]>();
		for (Node node : network.getNodes()) {
			float[] numbers = new float[node.getStatesSize()];
			for (int state = 0; state < numbers.length; state++) {
				numbers[state] = ((TreeVariable) node).getMarginalAt(state);
			}
			ours.put(node.getName(), numbers);
		}
		answer.getAlgorithm().reset(); // takes the findings back
		JSONObject evidence = new JSONObject();
		Map<String, double[]> given = new LinkedHashMap<String, double[]>();
		for (SimpleSSBNNode finding : answer.getFindingList()) {
			if (finding.getProbNode() == null) {
				continue;
			}
			ProbabilisticNode node = finding.getProbNode();
			if (!(finding.getState() instanceof SoftEvidenceEntity)) {
				evidence.put(node.getName(), finding.getState().getName());
				continue;
			}
			double[] numbers = new double[node.getStatesSize()];
			for (int state = 0; state < numbers.length; state++) {
				int at = Arrays.asList(STATES).indexOf(node.getStateAt(state));
				numbers[state] = at < 0 ? 0 : WANTED[at];
			}
			given.put(node.getName(), numbers);
		}
		if (given.size() > 1) {
			JSONArray before = core(network, evidence);
			for (int i = 0; i < before.length(); i++) {
				double[] numbers = given.get(before.getJSONObject(i).getString("node"));
				for (int state = 0; numbers != null && state < numbers.length; state++) {
					numbers[state] = numbers[state] == 0 ? 0 : numbers[state] / before.getJSONObject(i).getJSONArray("probabilities").getDouble(state);
				}
			}
		}
		for (Map.Entry<String, double[]> each : given.entrySet()) {
			evidence.put(each.getKey(), new JSONObject().put(given.size() > 1 ? "likelihood" : "soft", new JSONArray(each.getValue())));
		}
		JSONArray expected = core(network, evidence);
		assertTrue(expected.length() > 3);
		for (int i = 0; i < expected.length(); i++) {
			JSONArray numbers = expected.getJSONObject(i).getJSONArray("probabilities");
			String name = expected.getJSONObject(i).getString("node");
			assertEquals(name, numbers.length(), ours.get(name).length);
			for (int state = 0; state < numbers.length(); state++) {
				assertEquals(name + ", state " + state, numbers.getDouble(state), ours.get(name)[state], 2e-5);
			}
		}
	}

	@Test
	public void oneNodeBesideOrdinaryEvidenceIsAsInCore() throws Exception {
		Model model = twoObjects("(= (IMAGETYPEREPORT RPT2) TRACKED)");
		uncertain(model, "ImageTypeReport", "Rpt1", WANTED, false);
		checkWithCore(model);
	}

	@Test
	public void twoNodesAreAsLikelihoodsInCore() throws Exception {
		for (boolean sameObject : new boolean[] {true, false}) {
			Model model = sameObject ? twoReports() : twoObjects();
			uncertain(model, "ImageTypeReport", "Rpt1", WANTED, false);
			uncertain(model, "ImageTypeReport", "Rpt2", WANTED, false);
			checkWithCore(model);
		}
	}

	/** One node with new probabilities separates its two sides, so the pruner may take one away. */
	@Test
	public void pruningChangesNoAnswer() throws Exception {
		for (String entity : new String[] {"Obj1", "Obj2"}) {
			Model model = twoObjects("(= (IMAGETYPEREPORT RPT2) TRACKED)");
			uncertain(model, "ObjectType", entity, WANTED, false);
			for (Question question : new Question[] {TYPE_OF_1, new Question("ObjectType", "Obj2"), new Question("ImageTypeReport", "Rpt1"),
					new Question("Weather", "Rgn1")}) {
				assertArrayEquals(question + " with numbers on " + entity, ask(model, question, false), ask(model, question, true), 1e-5);
			}
		}
	}

	/** Each of two reports on one object ends near its numbers, and the user is told. */
	@Test
	public void saysWhichNodesMissTheirNumbers() throws Exception {
		Model model = twoReports();
		uncertain(model, "ImageTypeReport", "Rpt1", WANTED, false);
		SSBN one = build(model, "ObjectType", "Obj1");
		assertEquals("one node is on its numbers", 0, one.getMissedNumbers().size());

		uncertain(model, "ImageTypeReport", "Rpt2", new double[] {0.1, 0.1, 0.8}, false);
		SSBN two = build(model, "ObjectType", "Obj1");
		List<NewProbabilities> missed = two.getMissedNumbers();
		assertEquals(2, missed.size());
		assertTrue("the largest difference first", missed.get(0).getLargestDifference() >= missed.get(1).getLargestDifference());
		for (NewProbabilities numbers : missed) {
			boolean first = "ImageTypeReport(Rpt1)".equals(numbers.getName());
			assertTrue(numbers.getName(), first || "ImageTypeReport(Rpt2)".equals(numbers.getName()));
			double[] now = marginals(numbers.getNode()), given = first ? WANTED : new double[] {0.1, 0.1, 0.8};
			double largest = 0;
			for (int i = 0; i < STATES.length; i++) {
				int state = 0;
				while (!numbers.getStateName(state).equals(STATES[i])) {
					state++;
				}
				assertEquals(given[i], numbers.getGiven(state), 1e-6);
				assertEquals(now[i], numbers.getInAnswer(state), 0);
				assertEquals(Math.abs(now[i] - given[i]) > 0.01, numbers.isMissed(state));
				largest = Math.max(largest, Math.abs(now[i] - given[i]));
			}
			assertEquals(largest, numbers.getLargestDifference(), 1e-6);
		}

		// an observation tried on the answer counts as other evidence, so a node alone stays on its numbers
		TreeVariable type = (TreeVariable) one.getProbabilisticNetwork().getNode("ObjectType__Obj1");
		int tracked = marginal((Node) type, "Tracked") == type.getMarginalAt(0) ? 0 : marginal((Node) type, "Tracked") == type.getMarginalAt(1) ? 1 : 2;
		one.getAlgorithm().reset();
		one.addFindings(Collections.singletonMap(type, tracked));
		one.getAlgorithm().propagate();
		assertEquals(0, one.getMissedNumbers().size());
		assertArrayEquals(WANTED, marginals(one.getProbabilisticNetwork().getNode("ImageTypeReport__Rpt1")), 1e-5);

		one.reinitializeSSBN();
		assertArrayEquals("as before", ask(oneReport(), TYPE_OF_1, false), marginals((Node) type), 1e-5);
	}

	/** One warning for each node in the classic editor, the reason once at the end, in the user's language. */
	@Test
	public void theClassicEditorWarnsAboutEachNode() throws Exception {
		Model model = twoReports();
		for (String report : new String[] {"Rpt1", "Rpt2"}) {
			uncertain(model, "ImageTypeReport", report, WANTED, false);
		}
		List<NewProbabilities> missed = build(model, "ObjectType", "Obj1").getMissedNumbers();
		assertEquals(2, missed.size());
		Locale usual = Locale.getDefault();
		try {
			for (boolean english : new boolean[] {true, false}) {
				Locale.setDefault(english ? Locale.ENGLISH : new Locale("pt", "BR"));
				List<SSBNWarning> warnings = SSBNWarning.missedNumbers(missed);
				assertEquals(2, warnings.size());
				for (int i = 0; i < 2; i++) {
					double[] now = marginals(missed.get(i).getNode());
					String[] shown = Arrays.stream(now).mapToObj(one -> String.format(Locale.getDefault(), "%.1f%%", one * 100)).toArray(String[]::new);
					String name = missed.get(i).getName();
					assertEquals((english ? name + " didn't end on your numbers. You gave: " : name + " n\u00e3o ficou com os seus n\u00fameros. Voc\u00ea deu: ")
							+ "NonVehicle 20%, Tracked 30%, Wheeled 50%. " + (english ? "In the answer" : "Na resposta") + ": NonVehicle " + shown[0]
							+ ", Tracked " + shown[1] + ", Wheeled " + shown[2] + ".", warnings.get(i).getExplanation());
					String why = i == 0 ? "" : english ? "You gave probabilities to several nodes." : "Voc\u00ea deu probabilidades para v\u00e1rios n\u00f3s.";
					String detail = warnings.get(i).getDetalhedExplanation();
					assertTrue(detail, i == 0 ? detail.trim().isEmpty() : detail.startsWith(why));
				}
			}
		} finally {
			Locale.setDefault(usual);
		}
		assertEquals("nothing to say", 0, SSBNWarning.missedNumbers(Collections.<NewProbabilities>emptyList()).size());
	}

	private Model oneReport() throws Exception {
		Model model = twoReports();
		uncertain(model, "ImageTypeReport", "Rpt1", WANTED, false);
		return model;
	}

	/** The report can't say NonVehicle about something tracked. */
	@Test
	public void refusesANumberForAnImpossibleState() throws Exception {
		String tracked = "if any obj have ( ObjectType = NonVehicle ) " + UncertainEvidencePruningTest.table(REPORT[0]) + " else [ NonVehicle = 0, Tracked = 0.7, Wheeled = 0.3 ]";
		for (boolean prune : new boolean[] {false, true}) {
			// the evidence is still there: a report about the type, which is known
			Model model = twoReports("(= (OBJECTTYPE OBJ1) TRACKED)");
			UncertainEvidencePruningTest.node(model, "ImageTypeReport").setTableFunction(tracked);
			uncertain(model, "ImageTypeReport", "Rpt1", WANTED, false);
			checkRefused("ImageTypeReport(Rpt1) can't be NonVehicle, because of the other evidence, but you gave it 20%. "
					+ "Set that number to 0, or remove an observation.", model, new Question("ImageTypeReport", "Rpt1"), prune);

			// and here the pruner takes it away, because the question is about the node itself or beyond it
			model = twoReports("(= (IMAGETYPEREPORT RPT1) NONVEHICLE)");
			UncertainEvidencePruningTest.node(model, "ImageTypeReport").setTableFunction(tracked);
			uncertain(model, "ObjectType", "Obj1", new double[] {0.5, 0.5, 0}, false);
			for (Question question : new Question[] {TYPE_OF_1, new Question("ImageTypeReport", "Rpt2")}) {
				checkRefused("ObjectType(Obj1) can't be Tracked, because of the other evidence, but you gave it 50%. "
						+ "Set that number to 0, or remove an observation.", model, question, prune);
			}

			model = twoReports("(= (IMAGETYPEREPORT RPT1) NONVEHICLE)");
			UncertainEvidencePruningTest.node(model, "ImageTypeReport").setTableFunction(tracked);
			uncertain(model, "ObjectType", "Obj1", new double[] {1, 0, 0}, false);
			assertArrayEquals("0 for what can't be is fine", new double[] {1, 0, 0}, ask(model, TYPE_OF_1, prune), 1e-6);
		}
	}

	private static void checkRefused(String message, Model model, Question question, boolean prune) throws Exception {
		try {
			double[] answer = ask(model, question, prune);
			fail(question + ", prune " + prune + " got " + Arrays.toString(answer));
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
			assertEquals(message, e.getMessage());
		}
	}
}
