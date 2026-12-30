package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.TreeSet;

import org.junit.After;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import static org.junit.Assert.fail;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.FindingsLoad.Problem;
import unbbayes.prs.mebn.kb.FindingsLoad.Reason;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * Observations come back as they were when a knowledge base is saved and loaded, whatever the entities are called (#3498, #3264).
 * It uses the calls of the windows' <i>Save</i> and <i>Load Knowledge Base</i>.
 */
public class FindingsNamesTest {

	private static final File MODEL = new File("examples/mebn/StarTrek/StarTrek.ubf");
	private static final File SITUATION = new File("examples/mebn/StarTrek/KnowledgeBase_Situation1.plm");

	/** Each row is one model. The ordinary names are there to show that they stay as they are. */
	private static final String[][] NAMES = {{"ST5", "9", "1abc"}, {"9", "_9", "09", "9.0", "-9"}, {"ST 5", "ST", "5"}, {"st 5", "St5"},
			{"a|b", "a(b", "a)b", "a\"b", "a\\b", "a;b", "a/b", "a'b", "a,b", "a#b"}, {"S\u00e3o Paulo", "S\u00e3o"},
			{"\u0141\u00f3d\u017a", "\u6771\u4eac x", "\u6771", "~U0141~", "\ud83d\ude00"}};

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final List<ModelController> controllers = new ArrayList<ModelController>();

	/** PowerLoom is one for the whole program. */
	@After
	public void takeTheKnowledgeBasesAway() {
		for (ModelController controller : controllers) {
			if (controller.getKnowledgeBaseInUse() != null) {
				((PowerLoomKB) controller.getKnowledgeBase()).destroy();
			}
		}
	}

	private ModelController control(MultiEntityBayesianNetwork mebn) {
		ModelController controller = new ModelController(mebn);
		controllers.add(controller);
		return controller;
	}

	/** Open(x) is true or false, Size(x) has states, and the values of Near(x) are places. */
	private MultiEntityBayesianNetwork model(String... names) throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Places");
		ModelController controller = control(mebn);
		ObjectEntity place = mebn.getObjectEntityContainer().createObjectEntity("Place");
		MFrag mFrag = new MFrag("Place_MFrag", mebn);
		mebn.addDomainMFrag(mFrag);
		mFrag.addOrdinaryVariable(new OrdinaryVariable("x", place.getType(), mFrag));
		ResidentNode open = resident(mFrag, "Open"), size = resident(mFrag, "Size"), near = resident(mFrag, "Near");
		controller.addBooleanAsPossibleValue(open);
		controller.addPossibleValue(size, "Big");
		controller.addPossibleValue(size, "Small");
		near.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
		near.addPossibleValueLink(place);
		for (String name : names) {
			mebn.getObjectEntityContainer().addEntityInstance(place.addInstance(name));
		}
		return mebn;
	}

	private static ResidentNode resident(MFrag mFrag, String name) throws Exception {
		ResidentNode resident = new ResidentNode(name, mFrag);
		mFrag.addResidentNode(resident);
		resident.addArgument(mFrag.getOrdinaryVariableByName("x"), true);
		return resident;
	}

	/** An observation of each node about each place; the value of Near is the next place. */
	private static void observe(MultiEntityBayesianNetwork mebn) {
		List<ObjectEntityInstance> places = mebn.getObjectEntityContainer().getListEntityInstances();
		for (int i = 0; i < places.size(); i++) {
			for (ResidentNode node : mebn.getDomainResidentNodes()) {
				Entity value = node.getName().equals("Near") ? places.get((i + 1) % places.size())
						: node.getPossibleValueLinkList().get(i % 2).getState();
				node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {places.get(i)}, value, mebn));
			}
		}
	}

	private static TreeSet<String> places(MultiEntityBayesianNetwork mebn) {
		TreeSet<String> names = new TreeSet<String>();
		for (ObjectEntityInstance instance : mebn.getObjectEntityContainer().getListEntityInstances()) {
			assertTrue("twice: " + instance.getName(), names.add(instance.getName()));
		}
		return names;
	}

	private static TreeSet<String> observations(MultiEntityBayesianNetwork mebn) {
		TreeSet<String> all = new TreeSet<String>();
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				String observation = node.getName() + "<" + finding.getArguments()[0].getName() + "> = " + finding.getState().getName();
				assertTrue("twice: " + observation, all.add(observation));
			}
		}
		return all;
	}

	private File save(MultiEntityBayesianNetwork mebn) throws Exception {
		File file = new File(folder.newFolder(), "places.plm");
		control(mebn).saveFindings(file);
		return file;
	}

	private File file(String... lines) throws Exception {
		File file = new File(folder.newFolder(), "written.plm");
		Files.write(file.toPath(), String.join("\n", lines).getBytes(Charset.defaultCharset()));
		return file;
	}

	private static String text(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), Charset.defaultCharset());
	}

	/** Into a model that has no places yet: the file brings them. */
	@Test
	public void placesAndObservationsComeBackAsTheyWere() throws Exception {
		for (String[] names : NAMES) {
			MultiEntityBayesianNetwork mebn = model(names);
			observe(mebn);
			assertEquals(3 * names.length, observations(mebn).size());
			File file = save(mebn);

			MultiEntityBayesianNetwork empty = model();
			ModelController controller = control(empty);
			FindingsLoad load = controller.readFindings(file);
			controller.loadFindings(load, null);
			List<String> cut = new ArrayList<String>(); // a question can't reach them, and the load says so
			for (String name : names) {
				if (name.contains("#")) {
					cut.add(name + ": loaded, but a question that reaches it fails; give it another name");
				}
			}
			assertEquals(Arrays.toString(names), cut.toString(), load.getProblems().toString());
			assertEquals(places(mebn), places(empty));
			assertEquals(observations(mebn), observations(empty));

			// the classic window loads in one step
			MultiEntityBayesianNetwork classic = model();
			assertTrue(control(classic).loadFindings(file));
			assertEquals(places(mebn), places(classic));
			assertEquals(observations(mebn), observations(classic));
		}
	}

	/** Into a model that has the places: none is added, and each keeps its name. */
	@Test
	public void theModelsOwnPlacesGetTheirObservations() throws Exception {
		for (String[] names : NAMES) {
			MultiEntityBayesianNetwork mebn = model(names);
			observe(mebn);
			MultiEntityBayesianNetwork other = model(names);
			ModelController controller = control(other);
			controller.loadFindings(controller.readFindings(save(mebn)), null);
			assertEquals(places(mebn), places(other));
			assertEquals(observations(mebn), observations(other));
		}
	}

	/** A file that an older version saved has 1ABC and no word about how it was typed. */
	@Test
	public void aFileWithoutTheTypedNamesStillLoads() throws Exception {
		MultiEntityBayesianNetwork mebn = model("1abc", "9");
		observe(mebn);
		File file = save(mebn);
		String text = text(file);
		assertTrue(text, text.contains(PowerLoomKB.SPELLING_COMMENT + "1abc"));
		assertFalse("only names that PowerLoom changes: " + text, text.contains(PowerLoomKB.SPELLING_COMMENT + "9"));
		MultiEntityBayesianNetwork empty = model();
		ModelController controller = control(empty);
		controller.loadFindings(controller.readFindings(file(text.replaceAll("(?m)^; UnBBayes name.*$", ""))), null);
		assertEquals(new TreeSet<String>(Arrays.asList("1ABC", "9")), places(empty));
		assertEquals(6, observations(empty).size());
	}

	/** The model doesn't tell capitals apart. The file does between bars, so two entities would become one without a word. */
	@Test
	public void twoNamesThatDifferOnlyInCapitalsAreNamed() throws Exception {
		MultiEntityBayesianNetwork empty = model();
		ModelController controller = control(empty);
		FindingsLoad load = controller.readFindings(file("(ASSERT (PLACE_LABEL |Old Town|))", "(ASSERT (PLACE_LABEL |old town|))",
				"(ASSERT (PLACE_LABEL st1))", "(ASSERT (= (SIZE |old town|) BIG))", "(ASSERT (= (SIZE ST1) BIG))"));
		assertEquals("st1 and ST1 are one name in the file too", 1, load.getProblems().size());
		Problem problem = load.getProblems().get(0);
		assertEquals(Reason.SAME_NAME, problem.getReason());
		assertEquals(Collections.singletonList(2), problem.getLines());
		assertEquals(Arrays.asList("Old Town", "old town"), problem.getDetails());
		assertFalse("the observation is loaded", problem.isLeftOut());
		assertEquals("Old Town and old town are one entity here: their names differ only in capitals", problem.toString());
		controller.loadFindings(load, null);
		assertEquals(2, observations(empty).size());
	}

	/** An observation about an entity that PowerLoom refuses was said to have a value that can't be stored. */
	@Test
	public void theReasonIsTheNameThatIsRefused() throws Exception {
		List<Problem> problems = control(model()).readFindings(file("(ASSERT (PLACE_LABEL UNKNOWN))", "(ASSERT (PLACE_LABEL P1))",
				"(ASSERT (= (SIZE UNKNOWN) BIG))", "(ASSERT (= (SIZE P1) BIG))")).getProblems();
		assertEquals("[UNKNOWN: the knowledge base can't store an entity called UNKNOWN, "
				+ "SIZE(UNKNOWN) = BIG: the knowledge base can't store an entity called UNKNOWN]", problems.toString().replace("Size(", "SIZE("));
		assertEquals(Reason.REFUSED_NAME, problems.get(1).getReason());
	}

	/** The answer about a starship is the same whatever it is called, after its situation was loaded and saved again. */
	@Test
	public void aQuestionAboutALoadedNameHasTheSameAnswer() throws Exception {
		double[] expected = harmOf("ST4", SITUATION);
		for (String name : new String[] {"9", "1abc", "ST5x", "ST 4", "S\u00e3o Paulo"}) {
			String text = text(SITUATION).replaceAll("\\bST4\\b", PowerLoomNames.symbol(name).replace("\\", "\\\\"));
			MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(MODEL);
			ModelController controller = control(mebn);
			controller.loadFindings(controller.readFindings(file(text)), null);
			File saved = new File(folder.newFolder(), "again.plm");
			controller.saveFindings(saved);
			assertArrayEquals(name, expected, harmOf(name, saved), 1e-6);
		}
	}

	private static double[] harmOf(String starship, File situation) throws Exception {
		Answer answer = HeadlessMebn.query(HeadlessMebn.load(MODEL, situation), Collections.<Finding>emptyList(),
				Arrays.asList(new Question("HarmPotential", starship, "T0"))).getAnswers().get(0);
		return answer.getMarginals();
	}

	/** PowerLoom takes true and false for its own, and the generator cuts a name at #: they load, and were quiet until a question failed (#4424). */
	@Test
	public void namesThatAQuestionCantReachAreNamedAsTheyLoad() throws Exception {
		File file = file("(ASSERT (PLACE_LABEL TRUE))", "(ASSERT (PLACE_LABEL |a#7|))", "(ASSERT (PLACE_LABEL P1))", "(ASSERT (PLACE_LABEL type))",
				"(ASSERT (= (SIZE |a#7|) BIG))", "(ASSERT (= (SIZE TRUE) BIG))");
		List<Problem> problems = control(model()).readFindings(file).getProblems();
		List<String> unaskable = new ArrayList<String>();
		for (Problem problem : problems) {
			if (problem.getReason() == Reason.CANT_BE_ASKED) {
				assertFalse(problem.isLeftOut());
				unaskable.add(problem.getDetails().get(0));
			}
		}
		assertEquals(Arrays.asList("TRUE", "a#7"), unaskable);

		// the classic window loads in one step, which said nothing about any name
		ModelController classic = control(model());
		assertTrue(classic.loadFindings(file));
		String said = classic.describeUnusableNames();
		assertTrue(said, said.contains("TRUE: loaded, but a question that reaches it fails"));
		assertTrue(said, said.contains("a#7: loaded, but a question that reaches it fails"));
		assertTrue(said, said.contains("type: the knowledge base can't store this name"));
		assertFalse(said, said.contains("P1"));
		assertEquals(3, said.split("\n").length);
	}

	/**
	 * PowerLoom reads ?7 as a variable, so a finding about it would be one about every place. The line is left out and named, in the load that
	 * compares and in the classic window's; a rule written on purpose still loads.
	 */
	@Test
	public void aRowAboutAVariableReachesNoEntity() throws Exception {
		File file = file("(ASSERT (PLACE_LABEL P1))", "(ASSERT (PLACE_LABEL P2))", "(ASSERT (PLACE_LABEL ?7))", "(ASSERT (= (SIZE ?7) BIG))",
				"(PRESUME (OPEN ?7))", "(ASSERT (not (= (SIZE ?7) BIG)))", "(PRESUME (not (= (SIZE ?7) BIG)))",
				"(ASSERT (=> (PLACE_LABEL ?x) (NOT (OPEN ?x))))");

		MultiEntityBayesianNetwork compared = model();
		FindingsLoad load = control(compared).readFindings(file);
		List<String> named = new ArrayList<String>();
		for (Problem problem : load.getProblems()) {
			if (problem.getReason() == Reason.VARIABLE) {
				assertTrue(problem.isLeftOut());
				named.addAll(problem.getDetails());
			}
		}
		assertEquals(Arrays.asList("3", "4", "5", "6", "7"), named);

		MultiEntityBayesianNetwork oneStep = model();
		ModelController classic = control(oneStep);
		assertTrue(classic.loadFindings(file));
		String said = classic.describeUnusableNames();
		assertTrue(said, said.contains("Line 3, PLACE_LABEL(?7)"));
		assertTrue(said, said.contains("Line 4, SIZE(?7) = BIG"));
		assertEquals(said, 5, said.split("\n").length);
		assertEquals(2, oneStep.getObjectEntityContainer().getListEntityInstances().size());
		for (ResidentNode node : oneStep.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				assertEquals("only the rule's: " + finding, "Open", node.getName());
				assertEquals("false", finding.getState().getName());
			}
		}
	}

	/** A question of another window has the engine: entities are still added and renamed, and what needs no engine is still refused. */
	@Test(timeout = 60000)
	public void entitiesAreTypedWhileTheEngineIsBusy() throws Exception {
		final MultiEntityBayesianNetwork mebn = model("P1");
		final ModelController controller = control(mebn);
		ObjectEntity place = mebn.getObjectEntityContainer().getListEntity().get(0);
		final CountDownLatch taken = new CountDownLatch(1);
		final CountDownLatch done = new CountDownLatch(1);
		Thread question = new Thread() {
			@Override
			public void run() {
				try (EngineLock.Hold hold = EngineLock.getInstance().acquireNow("a question")) {
					taken.countDown();
					done.await();
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
			}
		};
		question.start();
		try {
			taken.await();
			controller.createEntityInstance(place, "St5");
			controller.renameEntityInstance(mebn.getObjectEntityContainer().getEntityInstanceByName("St5"), "St6");
			assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("St6"));
			try {
				controller.createEntityInstance(place, "a#7");
				fail("added a#7");
			} catch (ReservedWordException expected) {
				// refused
			}
		} finally {
			done.countDown();
			question.join();
		}
	}

	@Test
	public void aNameThatCantBeUsedIsRefusedAsItIsTyped() throws Exception {
		MultiEntityBayesianNetwork mebn = model("P1");
		ModelController controller = control(mebn);
		ObjectEntity place = mebn.getObjectEntityContainer().getListEntity().get(0);
		for (String name : new String[] {"true", "False", "#7", "type", "UNKNOWN", "class", "Class", "STELLA", "stella"}) {
			try {
				controller.createEntityInstance(place, name);
				fail("added " + name);
			} catch (ReservedWordException expected) {
				// refused
			}
			try {
				controller.renameEntityInstance(mebn.getObjectEntityContainer().getEntityInstanceByName("P1"), name);
				fail("renamed to " + name);
			} catch (ReservedWordException expected) {
				// refused
			}
		}
		controller.createEntityInstance(place, "St 5");
		assertEquals(new TreeSet<String>(Arrays.asList("P1", "St 5")), places(mebn));
	}
}
