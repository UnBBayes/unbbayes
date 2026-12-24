package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.TextModeRunner;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGeneratorBuilder;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;

/**
 * Steps of an ordered type that a program adds without an order (#3550). They all looked like the first one: a question about a
 * later step got the first step's answer, and saving kept only one of them. ZoneMD(z, t) of the Star Trek example depends on
 * ZoneMD(z, t-1), and its TimeStep has T0 to T3. The numbers are checked against the sum over all worlds, on a smaller model, in
 * {@code StepBeforeTest} of the plug-in that learns MTheories.
 */
public class StepOrderTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");
	private static final double[] FIRST_STEP = { 0.2, 0.5, 0.3 };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Model model;

	@Before
	public void load() throws Exception {
		model = HeadlessMebn.load(STAR_TREK);
	}

	private static ObjectEntity steps(MultiEntityBayesianNetwork mebn) {
		return mebn.getObjectEntityContainer().getObjectEntityByName("TimeStep");
	}

	/** Adds steps as a program does that says nothing about their order. */
	private static List<ObjectEntityInstanceOrdereable> add(MultiEntityBayesianNetwork mebn, String... names) throws Exception {
		List<ObjectEntityInstanceOrdereable> added = new ArrayList<ObjectEntityInstanceOrdereable>();
		for (String name : names) {
			ObjectEntityInstance step = steps(mebn).addInstance(name);
			mebn.getObjectEntityContainer().addEntityInstance(step);
			added.add((ObjectEntityInstanceOrdereable) step);
		}
		return added;
	}

	private static void clear(MultiEntityBayesianNetwork mebn) {
		ObjectEntityContainer all = mebn.getObjectEntityContainer();
		all.clearAllInstances(steps(mebn));
	}

	/** Each step with the ones before and after it, in the order of the list that users see. */
	private static String links(MultiEntityBayesianNetwork mebn) {
		StringBuilder text = new StringBuilder();
		for (ObjectEntityInstanceOrdereable step : ObjectEntityInstanceOrdereable.inOrder(steps(mebn))) {
			text.append(name(step.getPrev())).append('<').append(step.getName()).append('>').append(name(step.getProc())).append(' ');
		}
		return text.toString().trim();
	}

	private static String name(ObjectEntityInstance step) {
		return step == null ? "" : step.getName();
	}

	/** Asks for ZoneMD at a step, when it was High at another one. */
	private static double[] ask(Model model, String high, String asked, String... stepsOfTheCall) throws Exception {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		entities.put("Zone", Collections.singletonList("Z9"));
		if (stepsOfTheCall.length > 0) {
			entities.put("TimeStep", Arrays.asList(stepsOfTheCall));
		}
		return HeadlessMebn.query(model, entities,
				Arrays.asList(new Finding("ZoneMD", new String[] { "Z9", high }, "High"),
						new Finding("StarshipZone", new String[] { "ST0" }, "Z9"),
						new Finding("ZoneNature", new String[] { "Z9" }, "DeepSpace")),
				Collections.singletonList(new Question("ZoneMD", "Z9", asked)), new Options()).getAnswers().get(0).getMarginals();
	}

	private static String refused(ErrorCode code, Model model, String... stepsOfTheCall) throws Exception {
		try {
			fail(Arrays.toString(ask(model, "T0", "T3", stepsOfTheCall)));
			return null;
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), code, e.getCode());
			return e.getMessage();
		}
	}

	// ---- the steps of a call ----

	@Test
	public void theStepsOfACallComeAfterTheModelsInTheOrderGiven() throws Exception {
		Model linked = HeadlessMebn.load(STAR_TREK);
		List<ObjectEntityInstanceOrdereable> all = ObjectEntityInstanceOrdereable.inOrder(steps(linked.getMebn()));
		all.addAll(add(linked.getMebn(), "Late", "Early"));
		ObjectEntityInstanceOrdereable.link(all);
		double[] right = ask(linked, "T3", "Early");
		assertArrayEquals(right, ask(model, "T3", "Early", "Late", "Early"), 0);
		assertArrayEquals("with the model's own", right, ask(model, "T3", "Early", "T0", "T2", "T3", "Late", "Early"), 0);
		assertTrue(Arrays.toString(right), Math.abs(right[0] - FIRST_STEP[0]) > 0.1);
		assertArrayEquals("one step nearer", ask(linked, "T3", "Late"), ask(model, "T3", "Late", "Late", "Early"), 0);
	}

	@Test
	public void aCallCanGiveAllTheStepsOfAModelThatHasNone() throws Exception {
		double[] right = ask(model, "T0", "T3");
		clear(model.getMebn());
		assertArrayEquals(right, ask(model, "S1", "S4", "S1", "S2", "S3", "S4"), 0);
		assertEquals("", links(model.getMebn()));
	}

	@Test
	public void aCallThatHasTheModelsStepsInAnotherOrderStops() throws Exception {
		String message = refused(ErrorCode.BAD_ARGUMENTS, model, "T1", "T0");
		assertTrue(message, message.contains("TimeStep as T1, T0") && message.contains("another order: T0, T1, T2, T3."));
		message = refused(ErrorCode.BAD_ARGUMENTS, model, "T9", "t2");
		assertTrue(message, message.contains("TimeStep as T9, t2") && message.contains("T0, T1, T2, T3, and then the new ones."));
	}

	@Test
	public void theModelIsAsBeforeAfterACall() throws Exception {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		String before = links(mebn);
		assertEquals("<T0>T1 T0<T1>T2 T1<T2>T3 T2<T3>", before);
		ask(model, "T0", "T5", "T4", "T5");
		assertEquals(before, links(mebn));
		refused(ErrorCode.BAD_ARGUMENTS, model, "T1", "T0");
		assertEquals("also when it fails", before, links(mebn));
		assertNull(mebn.getObjectEntityContainer().getEntityInstanceByName("T4"));

		Model withFile = HeadlessMebn.load(STAR_TREK, facts("T0", "T1", "F1"));
		double[] first = ask(withFile, "T3", "C1", "C1");
		assertEquals("also with a file of facts", before, links(withFile.getMebn()));
		assertArrayEquals(first, ask(withFile, "T3", "C1", "C1"), 0);
		assertArrayEquals("the file's steps come before the call's", ask(model, "T3", "C1", "F1", "C1"), first, 0);
	}

	private File facts(String... names) throws Exception {
		StringBuilder text = new StringBuilder("(IN-DIALECT :KIF)\n\n");
		for (String name : names) {
			text.append("(ASSERT (TIMESTEP_LABEL ").append(name).append("))\n");
		}
		File file = folder.newFile("facts" + folder.getRoot().list().length + ".plm");
		Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	// ---- a model whose steps have no order ----

	@Test
	public void aQuestionThatNeedsTheStepBeforeStops() throws Exception {
		add(model.getMebn(), "X");
		String message = refused(ErrorCode.SSBN_FAILED, model);
		assertEquals("The SSBN could not be built: The steps of TimeStep have no order, so nobody can tell which one is before another."
				+ " These have none before them: T0, X. Only the first step may have none.", message);
		message = refused(ErrorCode.SSBN_FAILED, model, "Y");
		assertTrue("the call can't say where X belongs: " + message, message.contains("T0, X, Y."));

		clear(model.getMebn());
		add(model.getMebn(), "T0", "T1", "T2", "T3");
		message = refused(ErrorCode.SSBN_FAILED, model);
		assertTrue(message, message.contains("T0, T1, T2, T3."));
	}

	@Test
	public void aCallWithAllTheStepsGivesThemAnOrder() throws Exception {
		double[] right = ask(model, "T0", "T3");
		clear(model.getMebn());
		add(model.getMebn(), "T3", "T1", "T0", "T2");
		String before = links(model.getMebn());
		assertArrayEquals(right, ask(model, "T0", "T3", "T0", "T1", "T2", "T3"), 0);
		assertEquals(before, links(model.getMebn()));

		List<ObjectEntityInstanceOrdereable> all = ObjectEntityInstanceOrdereable.inOrder(steps(model.getMebn()));
		ObjectEntityInstanceOrdereable.link(all.subList(0, 2)); // T3, T1
		String message = refused(ErrorCode.BAD_ARGUMENTS, model, "T0", "T1", "T2", "T3");
		assertTrue(message, message.contains("another order: T3, T1."));
	}

	@Test
	public void aFileOfFactsWithAllTheStepsGivesThemAnOrder() throws Exception {
		double[] right = ask(model, "T0", "T3");
		Model withFile = HeadlessMebn.load(STAR_TREK, facts("T0", "T1", "T2", "T3"));
		clear(withFile.getMebn());
		add(withFile.getMebn(), "T3", "T1", "T0", "T2");
		assertArrayEquals(right, ask(withFile, "T0", "T3"), 0);
		add(withFile.getMebn(), "X");
		String message = refused(ErrorCode.SSBN_FAILED, withFile);
		assertTrue(message, message.contains("T3, T1, T0, T2, X."));
	}

	/** PowerLoom works out that T8 and T9 are steps, and gives them in an order that isn't the file's. */
	@Test
	public void stepsThatAFileOfFactsUsesButDoesNotDeclareHaveNoPlace() throws Exception {
		File used = facts();
		String lines = "(ASSERT (= (ZONEMD Z1 T8) HIGH))\n(ASSERT (= (ZONEMD Z1 T9) HIGH))\n";
		Files.write(used.toPath(), lines.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
		String message = refused(ErrorCode.SSBN_FAILED, HeadlessMebn.load(STAR_TREK, used));
		assertTrue(message, message.contains("T8") && message.contains("T9"));
		File declared = facts("T8", "T9");
		Files.write(declared.toPath(), lines.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
		ask(HeadlessMebn.load(STAR_TREK, declared), "T0", "T3"); // is answered
	}

	@Test
	public void aQuestionThatDoesNotNeedTheOrderIsAnswered() throws Exception {
		Question question = new Question("OperatorSpecies", "ST1");
		double[] before = HeadlessMebn.query(model, null, Collections.singletonList(question)).getAnswers().get(0).getMarginals();
		add(model.getMebn(), "X", "Y");
		assertArrayEquals(before, HeadlessMebn.query(model, null, Collections.singletonList(question)).getAnswers().get(0).getMarginals(), 0);
	}

	/** The Bayes-Ball algorithm goes from step to step in code of its own. */
	@Test
	public void theBayesBallAlgorithmStopsToo() throws Exception {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		add(mebn, "X");
		ObjectEntityContainer all = mebn.getObjectEntityContainer();
		ObjectEntityInstance zone = all.getEntityInstanceByName("Z1");
		observe(mebn, "ZoneNature", zone, mebn.getCategoricalStatesEntityContainer().getCategoricalState("DeepSpace"));
		observe(mebn, "StarshipZone", all.getEntityInstanceByName("ST0"), zone);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		try {
			new TextModeRunner().createKnowledgeBase(kb, mebn);
			fail(new BayesBallSSBNGeneratorBuilder().buildSSBNGenerator().generateSSBN(Collections.singletonList(
					new MEBNQueryService().createQuery(mebn, "ZoneMD", new String[] { "Z1", "T2" })), kb).getNetwork().getNodes().toString());
		} catch (ImplementationRestrictionException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("TimeStep") && e.getMessage().contains("T0, X."));
		} finally {
			kb.clearKnowledgeBase();
		}
	}

	private static void observe(MultiEntityBayesianNetwork mebn, String node, ObjectEntityInstance argument, Entity value) {
		ResidentNode resident = mebn.getDomainResidentNode(node);
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, new ObjectEntityInstance[] { argument }, value, mebn));
	}

	// ---- saving, and the list that users see ----

	@Test
	public void savingKeepsEveryStepAndSaysToCheckTheOrder() throws Exception {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		List<String> told = new ArrayList<String>();
		mebn.setSaveNotices(told::add);
		File file = new File(folder.getRoot(), "steps.ubf");
		UbfIO.getInstance().save(file, mebn);
		assertEquals("the steps have an order", Collections.emptyList(), told);

		add(mebn, "Z", "A");
		UbfIO.getInstance().save(file, mebn);
		assertEquals(Collections.singletonList("The steps of TimeStep had no order. The file has them as T0, T1, T2, T3, Z, A."
				+ " Check that this is the right order."), told);
		assertEquals("<T0>T1 T0<T1>T2 T1<T2>T3 T2<T3> <Z> <A>", links(mebn));
		assertEquals("<T0>T1 T0<T1>T2 T1<T2>T3 T2<T3>Z T3<Z>A Z<A>", links((MultiEntityBayesianNetwork) UbfIO.getInstance().load(file)));

		clear(mebn);
		add(mebn, "t9", "t10", "t1");
		UbfIO.getInstance().save(file, mebn);
		assertEquals("in the order they were added", "<t9>t10 t9<t10>t1 t10<t1>", links((MultiEntityBayesianNetwork) UbfIO.getInstance().load(file)));
	}

	@Test
	public void movingAStepSetsTheOrderThatTheListShows() throws Exception {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		clear(mebn);
		List<ObjectEntityInstanceOrdereable> added = add(mebn, "A", "B", "C");
		assertTrue(StepOrder.isMissing(steps(mebn)));
		ObjectEntityInstanceOrdereable.downEntityInstance(added.get(0));
		assertEquals("<B>A B<A>C A<C>", links(mebn));
		ObjectEntityInstanceOrdereable.upEntityInstance(added.get(2));
		assertEquals("<B>C B<C>A C<A>", links(mebn));
		ObjectEntityInstanceOrdereable.upEntityInstance(added.get(1));
		ObjectEntityInstanceOrdereable.downEntityInstance(added.get(0));
		assertEquals("at the ends it stays", "<B>C B<C>A C<A>", links(mebn));
	}

	@Test
	public void theListShowsEveryStepWhateverTheLinksAre() throws Exception {
		MultiEntityBayesianNetwork mebn = model.getMebn();
		clear(mebn);
		List<ObjectEntityInstanceOrdereable> s = add(mebn, "A", "B", "C", "D");
		s.get(3).setPrev(s.get(2));
		s.get(2).setProc(s.get(3));
		assertEquals("those with a place come first", "<C>D C<D> <A> <B>", links(mebn));
		s.get(2).setPrev(s.get(3)); // a loop
		assertEquals("<A> <B> D<C>D C<D>", links(mebn));
	}
}
