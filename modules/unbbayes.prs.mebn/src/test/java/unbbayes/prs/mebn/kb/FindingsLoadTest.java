package unbbayes.prs.mebn.kb;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.FindingsLoad.Choice;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** A load says what clashes with the model and what couldn't be used (#3388). Nothing here needs a display. */
public class FindingsLoadTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");
	private static final File MODEL = new File(FOLDER, "StarTrek.ubf");
	private static final File SITUATION = new File(FOLDER, "KnowledgeBase_Situation1.plm");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private ModelController controller;

	@Before
	public void open() throws Exception {
		model = new UbfIO().loadMebn(MODEL);
		controller = new ModelController(model);
	}

	/** PowerLoom is one for the whole program. */
	@After
	public void takeTheKnowledgeBaseAway() {
		if (controller.getKnowledgeBaseInUse() != null) {
			((PowerLoomKB) controller.getKnowledgeBase()).destroy();
		}
	}

	private static File situation(TemporaryFolder folder, String... more) throws Exception {
		File file = folder.newFile();
		String text = new String(Files.readAllBytes(SITUATION.toPath()), StandardCharsets.UTF_8);
		Files.write(file.toPath(), (text + "\n" + String.join("\n", more) + "\n").getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private File file(String... lines) throws Exception {
		File file = folder.newFile("small" + folder.getRoot().list().length + ".plm");
		Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** Loads what has no differences. */
	private FindingsLoad load(File file) throws Exception {
		FindingsLoad load = controller.readFindings(file);
		controller.loadFindings(load, null);
		return load;
	}

	private static List<String> problems(FindingsLoad load) {
		List<String> all = new ArrayList<String>();
		for (FindingsLoad.Problem problem : load.getProblems()) {
			all.add(problem.getLines() + " " + problem);
		}
		return all;
	}

	private static List<String> of(MultiEntityBayesianNetwork model, String node) {
		List<String> all = new ArrayList<String>();
		for (RandomVariableFinding finding : model.getDomainResidentNode(node).getRandomVariableFindingList()) {
			all.add(finding.getArguments()[0].getName() + "=" + finding.getState().getName());
		}
		Collections.sort(all);
		return all;
	}

	/** @return everything a load can change */
	private static String content(MultiEntityBayesianNetwork model) {
		TreeSet<String> all = new TreeSet<String>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				all.add(finding.toString());
			}
		}
		for (ObjectEntityInstance instance : model.getObjectEntityContainer().getListEntityInstances()) {
			String before = instance instanceof ObjectEntityInstanceOrdereable
					? " after " + ((ObjectEntityInstanceOrdereable) instance).getPrev() : "";
			all.add(instance.getInstanceOf() + ": " + instance.getName() + before);
		}
		all.add("names " + new TreeSet<String>(model.getNamesUsed()));
		return all.toString();
	}

	@Test
	public void aFileThatFitsGivesWhatTheOldLoadGives() throws Exception {
		FindingsLoad load = load(SITUATION);
		assertEquals(36, load.countObservations());
		assertTrue(problems(load).toString(), load.getProblems().isEmpty());

		MultiEntityBayesianNetwork other = new UbfIO().loadMebn(MODEL);
		ModelController old = new ModelController(other);
		assertTrue(old.loadFindings(SITUATION));
		((PowerLoomKB) old.getKnowledgeBase()).destroy();
		assertEquals(content(other), content(model));

		FindingsLoad again = load(SITUATION);
		assertTrue("the same values are no differences", again.getDifferences().isEmpty());
		assertEquals("the same file adds nothing", content(other), content(model));
	}

	/** Each knowledge base makes its own PowerLoom module the current one, and PowerLoom prints names of another module with their path. */
	@Test
	public void aLoadAfterAnotherKnowledgeBaseWasMadeKeepsTheNames() throws Exception {
		assertTrue(controller.loadFindings(SITUATION));
		String before = content(model);
		PowerLoomKB other = PowerLoomKB.getNewInstanceKB();
		try {
			assertTrue(controller.loadFindings(SITUATION));
			assertEquals("the same file adds nothing", before, content(model));
		} finally {
			other.destroy();
		}
	}

	@Test
	public void anotherValueInTheModelNeedsAChoice() throws Exception {
		load(file("(ASSERT (= (STARSHIPCLASS ST2) FRIGATE))", "(ASSERT (CLOAKMODE ST1))", "(ASSERT (= (STARSHIPCLASS ST9) CRUISER))"));
		String before = content(model);

		FindingsLoad load = controller.readFindings(situation(folder, "(ASSERT (not (CLOAKMODE ST1)))"));
		assertEquals("reading changes nothing", before, content(model));
		List<String> found = new ArrayList<String>();
		for (FindingsLoad.Difference difference : load.getDifferences()) {
			found.add(difference.getHere().getNode().getName() + "(" + difference.getHere().getArguments()[0].getName() + ")="
					+ difference.getHere().getState() + " / " + difference.getRead().getState());
		}
		// PowerLoom drops the file's value of a true/false node without a word if it has another one already
		assertEquals(Arrays.asList("CloakMode(ST1)=true / false", "StarshipClass(ST2)=Frigate / WarBird"), found);
		try {
			controller.loadFindings(load, null);
			fail("it chose in silence");
		} catch (IllegalArgumentException e) {
			assertEquals("nothing was loaded", before, content(model));
		}

		controller.loadFindings(load, Choice.KEEP);
		assertEquals(Arrays.asList("ST1=Freighter", "ST2=Frigate", "ST9=Cruiser"), of(model, "StarshipClass"));
		assertTrue(of(model, "CloakMode").contains("ST1=true") && !of(model, "CloakMode").contains("ST1=false"));

		load = controller.readFindings(situation(folder, "(ASSERT (not (CLOAKMODE ST1)))"));
		controller.loadFindings(load, Choice.REPLACE);
		assertEquals(Arrays.asList("ST1=Freighter", "ST2=WarBird", "ST9=Cruiser"), of(model, "StarshipClass"));
		assertTrue(of(model, "CloakMode").contains("ST1=false") && !of(model, "CloakMode").contains("ST1=true"));
	}

	@Test
	public void uncertainEvidenceAndAPlainValueAreADifference() throws Exception {
		load(file("(ASSERT (STARSHIP_LABEL ST2))"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		ObjectEntityInstance ship = model.getObjectEntityContainer().getEntityInstanceByName("ST2");
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {ship},
				new SoftEvidenceEntity("WarBird", Arrays.asList(0.5f, 0.5f), true), model));
		FindingsLoad load = controller.readFindings(SITUATION);
		assertEquals("also with the same name", 1, load.getDifferences().size());
		controller.loadFindings(load, Choice.KEEP);
		assertEquals(2, node.getRandomVariableFindingList().size());
		assertTrue(node.getRandomVariableFindingList().stream().anyMatch(one -> one.getState() instanceof SoftEvidenceEntity));
	}

	@Test
	public void whatDoesNotFitIsLeftOutWithItsLineAndReason() throws Exception {
		FindingsLoad load = load(file("; a comment (ASSERT", // it isn't a finding
				"(ASSERT (STARSHIP_LABEL ST1))",
				"(ASSERT (ZONE_LABEL Z1))",
				"(ASSERT (= (STARSHIPCLASS ST1) TUGBOAT))",
				"(ASSERT (= (STARSHIPCLASS Z1) CRUISER))",
				"(ASSERT (= (STARSHIPZONE ST1) ST1))",
				"(ASSERT (ISOWNSTARSHIP ST1 Z1))",
				"(ASSERT (= (COLOUR ST1) RED))",
				"(ASSERT (= (STARSHIPCLASS ST77) CRUISER))",
				"(ASSERT (= (OPERATORSPECIES ST1) ABSURD))"));
		assertEquals(Arrays.asList(
				"[4] StarshipClass(ST1) = TUGBOAT: not one of its states",
				"[5] StarshipClass(Z1) = CRUISER: Z1 isn't a Starship",
				"[6] StarshipZone(ST1) = ST1: ST1 isn't a Zone",
				"[7] IsOwnStarship(ST1, Z1) = true: IsOwnStarship takes 1 argument, not 2",
				"[8] COLOUR(ST1) = RED: this model has no node COLOUR",
				"[9] ST77 was added: no line declares it",
				"[10] OperatorSpecies(ST1) = ABSURD: not one of its states"), problems(load));
		assertEquals(6, load.getProblems().stream().filter(FindingsLoad.Problem::isLeftOut).count());
		assertEquals(1, load.countObservations());
		assertEquals(Arrays.asList("ST77=Cruiser"), of(model, "StarshipClass"));
	}

	/** Leaving the second declaration out would answer without the entity, so nothing of such a file is loaded (#4413). */
	@Test
	public void aFileThatDeclaresOneNameForTwoTypesIsRefused() throws Exception {
		String before = content(model);
		try {
			load(file("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (ZONE_LABEL Z1))", "(ASSERT (STARSHIP_LABEL Z1))"));
			fail("it was loaded");
		} catch (FindingsLoad.SharedNameException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Z1") && e.getMessage().contains("Zone")
					&& e.getMessage().contains("Starship"));
		}
		assertEquals(before, content(model));
	}

	@Test
	public void twoValuesInTheFileAreBothLeftOut() throws Exception {
		FindingsLoad load = load(file("(ASSERT (STARSHIP_LABEL ST1))",
				"(ASSERT (= (STARSHIPCLASS ST1) CRUISER))",
				"(ASSERT (CLOAKMODE ST1))",
				"(ASSERT (= (STARSHIPCLASS ST1) FRIGATE))",
				"(ASSERT (not (CLOAKMODE ST1)))",
				"(ASSERT (ISOWNSTARSHIP ST1))",
				"(assert (isownstarship st1))"));
		assertEquals(Arrays.asList("[2, 4] StarshipClass(ST1): the file has two values for it",
				"[3, 5] CloakMode(ST1): the file has two values for it"), problems(load));
		assertEquals("the same value twice is one value", Arrays.asList("ST1=true"), of(model, "IsOwnStarship"));
		assertEquals(1, load.countObservations());
	}

	@Test
	public void aValueThatPowerLoomRefusesIsSaidAndTheOneHereStays() throws Exception {
		String line = "(ASSERT (= (OPERATORSPECIES ST3) UNKNOWN))";
		load(file("(ASSERT (= (OPERATORSPECIES ST3) FRIEND))"));
		FindingsLoad load = controller.readFindings(situation(folder, line));
		assertEquals(1, load.getProblems().size());
		assertEquals("OperatorSpecies(ST3) = UNKNOWN: the knowledge base can't store the value UNKNOWN",
				load.getProblems().get(0).toString());
		controller.loadFindings(load, Choice.REPLACE);
		assertEquals(Arrays.asList("ST3=Friend"), of(model, "OperatorSpecies"));
		assertTrue(controller.refuses("Unknown"));
		assertFalse(controller.refuses("Friend"));
	}

	@Test
	public void aFileThatStopsMakingSenseLoadsNothing() throws Exception {
		load(file("(ASSERT (= (STARSHIPCLASS ST2) FRIGATE))"));
		String before = content(model);
		assertEquals("a bracket is missing at the end", 2, unreadable("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (STARSHIP_LABEL ST6)"));
		assertEquals("one is missing in the middle", 1, unreadable("(ASSERT (STARSHIP_LABEL ST5)", "(ASSERT (STARSHIP_LABEL ST6))"));
		assertEquals("one too many", 3, unreadable("(ASSERT (STARSHIP_LABEL ST5))", "", ")"));
		assertEquals("a bar that never closes", 1, unreadable("(ASSERT (STARSHIP_LABEL |ST5))", "(ASSERT (STARSHIP_LABEL ST6))"));
		assertEquals(before, content(model));
	}

	private int unreadable(String... lines) throws Exception {
		try {
			controller.readFindings(file(lines));
		} catch (FindingsFile.UnreadableException e) {
			return e.getLine();
		}
		throw new AssertionError("it was read");
	}

	/** The classic editor's load says which lines it left out, and loads the rest (#4948). */
	@Test
	public void theOldLoadSaysWhichLinesItCouldNotRead() throws Exception {
		assertTrue(controller.loadFindings(situation(folder)));
		assertEquals("a file without faults gives no message", Collections.emptyList(), controller.getNotRead());

		assertTrue(controller.loadFindings(file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (STARSHIPCLASS ST5))",
				"(ASSERT (= (STARSHIPCLASS ST5) NOSUCHCLASS))", "(ASSERT (NOSUCHNODE ST5))", "(ASSERT (ISOWNSTARSHIP ST5))")));
		assertTrue("what could be read is loaded", of(model, "IsOwnStarship").contains("ST5=true"));
		assertEquals(controller.describeNotRead(), 3, controller.getNotRead().size());
		assertTrue(controller.describeNotRead(), controller.getNotRead().get(0).contains("2"));
		assertTrue(controller.describeNotRead(), controller.getNotRead().get(2).contains("NOSUCHNODE"));

		assertTrue(controller.loadFindings(situation(folder)));
		assertEquals("the next load starts again", Collections.emptyList(), controller.getNotRead());
	}

	/** A file saved before with an entity called not as a bare word: it is read, and so is the line after it (#5064). */
	@Test
	public void theOldLoadReadsAnEntityCalledNot() throws Exception {
		ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByName("Starship");
		model.getObjectEntityContainer().addEntityInstance(type.addInstance("not"));
		model.getNamesUsed().add("not");
		assertTrue(controller.loadFindings(file("(ASSERT (ISOWNSTARSHIP not))", "(ASSERT (STARSHIP_LABEL ST5))",
				"(ASSERT (ISOWNSTARSHIP ST5))")));
		assertEquals(of(model, "IsOwnStarship").toString(), 2, of(model, "IsOwnStarship").size());
		assertEquals(Collections.emptyList(), controller.getNotRead());
	}

	/** An operator stays one with a comment between it and its parenthesis, as a file typed by hand can have (#5064). */
	@Test
	public void theOldLoadReadsAnOperatorAfterAComment() throws Exception {
		assertTrue(controller.loadFindings(file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT ( ; why; (", "",
				"; more", " not (ISOWNSTARSHIP ST5)))")));
		assertEquals(of(model, "IsOwnStarship").toString(), 1, of(model, "IsOwnStarship").size());
		assertEquals(Collections.emptyList(), controller.getNotRead());
	}

	/** Two values and a line that can't be loaded: the lines are loaded without both, and both are named (#4948). */
	@Test
	public void theOldLoadNamesAnObservationWithTwoValuesThatIsDropped() throws Exception {
		assertTrue(controller.loadFindings(file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (= (STARSHIPCLASS ST5) CRUISER))",
				"(ASSERT (= (STARSHIPCLASS ST5) FRIGATE))", "(ASSERT (STARSHIPCLASS ST5))")));
		assertTrue(of(model, "StarshipClass").toString(), of(model, "StarshipClass").isEmpty());
		assertEquals(controller.describeNotRead(), 2, controller.getNotRead().size());
		assertTrue(controller.describeNotRead(), controller.describeNotRead().contains("StarshipClass(ST5): "));
	}

	/** A relation stated both true and false isn't loaded: the old load says so (#4948). */
	@Test
	public void theOldLoadNamesARelationStatedTrueAndFalse() throws Exception {
		assertTrue(controller.loadFindings(file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (ISOWNSTARSHIP ST5))",
				"(ASSERT (NOT (ISOWNSTARSHIP ST5)))")));
		assertTrue(of(model, "IsOwnStarship").toString(), of(model, "IsOwnStarship").isEmpty());
		assertTrue(controller.describeNotRead() + controller.describeLeftOut(),
				controller.describeNotRead().contains("IsOwnStarship(ST5)"));
	}

	/** The whole message of the old editor, and a file with a bracket missing, which loads nothing (#4948). */
	@Test
	public void theOldLoadsMessageSaysThatTheRestWasLoadedOrThatNothingWas() throws Exception {
		assertTrue(controller.loadFindings(situation(folder)));
		assertEquals("", controller.describeLoadProblems("Loaded, but."));
		assertTrue(controller.loadFindings(file("(ASSERT (NOSUCHNODE ST5))")));
		assertEquals("Loaded, but.\n" + controller.describeNotRead(), controller.describeLoadProblems("Loaded, but."));
		String before = content(model);
		File broken = file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (STARSHIP_LABEL ST6)");
		try {
			controller.loadFindings(broken);
			throw new AssertionError("it was loaded");
		} catch (MEBNException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(broken.getName()) && e.getMessage().contains("2"));
		}
		assertEquals(before, content(model));
	}

	@Test
	public void otherWaysToWriteALineAreRead() throws Exception {
		FindingsLoad load = load(file("(assert (STARSHIP_LABEL |ST5|)) #| a comment",
				"over two lines |# (assert (STARSHIP_LABEL ST6))",
				"(ASSERT",
				"   (STARSHIPCLASS |ST5| CRUISER))",
				"(ASSERT (= FRIGATE (STARSHIPCLASS ST6)))",
				"(ASSERT (FORALL (?S) (=> (STARSHIP_LABEL ?S) (ISOWNSTARSHIP ?S))))"));
		assertTrue(problems(load).toString(), load.getProblems().isEmpty());
		assertEquals(Arrays.asList("ST5=Cruiser", "ST6=Frigate"), of(model, "StarshipClass"));
	}

	private void onTheModel(String node, String entity, String state) {
		ResidentNode resident = model.getDomainResidentNode(node);
		resident.addRandomVariableFinding(new RandomVariableFinding(resident,
				new ObjectEntityInstance[] {model.getObjectEntityContainer().getEntityInstanceByName(entity)},
				resident.getPossibleValueByName(state).getState(), model));
	}

	/** A rule of the file can need a finding that the model had before, and the knowledge base has both kinds after the load. */
	@Test
	public void aRuleUsesWhatTheModelHadBefore() throws Exception {
		load(file("(ASSERT (STARSHIP_LABEL ST5))", "(ASSERT (STARSHIP_LABEL ST6))"));
		onTheModel("StarshipClass", "ST5", "Cruiser");
		FindingsLoad load = load(file("(ASSERT (= (STARSHIPCLASS ST6) CRUISER))", "(ASSERT (= (STARSHIPCLASS ST5) CRUISER))",
				"(ASSERT (FORALL (?S) (=> (= (STARSHIPCLASS ?S) CRUISER) (= (OPERATORSPECIES ?S) KLINGON))))"));
		assertTrue(problems(load).toString(), load.getProblems().isEmpty());
		assertEquals(Arrays.asList("ST5=Cruiser", "ST6=Cruiser"), of(model, "StarshipClass"));
		assertEquals(Arrays.asList("ST5=Klingon", "ST6=Klingon"), of(model, "OperatorSpecies"));
	}

	/** Only the model's finding makes the rules say something, and they say two things: neither is used, and the list tells. */
	@Test
	public void rulesThatGiveTwoValuesWithTheModelsFindingAreSaid() throws Exception {
		load(file("(ASSERT (STARSHIP_LABEL ST5))"));
		onTheModel("StarshipClass", "ST5", "Cruiser");
		FindingsLoad load = load(file("(ASSERT (FORALL (?S) (=> (= (STARSHIPCLASS ?S) CRUISER) (= (OPERATORSPECIES ?S) KLINGON))))",
				"(ASSERT (FORALL (?S) (=> (= (STARSHIPCLASS ?S) CRUISER) (= (OPERATORSPECIES ?S) ROMULAN))))"));
		assertEquals(Collections.<String>emptyList(), of(model, "OperatorSpecies"));
		assertEquals(Arrays.asList("[] OperatorSpecies(ST5): the file has two values for it"), problems(load));
		assertEquals(Arrays.asList("ST5=Cruiser"), of(model, "StarshipClass"));
	}

	@Test
	public void aProgramGetsTheListWithItsAnswers() throws Exception {
		HeadlessMebn.Model loaded = HeadlessMebn.load(MODEL, situation(folder, "(ASSERT (= (STARSHIPCLASS ST3) TUGBOAT))"));
		HeadlessMebn.Result result = HeadlessMebn.query(loaded, null, Arrays.asList(new HeadlessMebn.Question("HarmPotential", "ST2", "T0")));
		assertEquals(1, result.getKnowledgeBaseProblems().size());
		String problem = result.getKnowledgeBaseProblems().get(0);
		assertTrue(problem, problem.matches("Line \\d+: StarshipClass\\(ST3\\) = TUGBOAT: not one of its states"));
		assertTrue(result.toJson().contains("\"knowledgeBaseProblems\":[\"Line "));

		loaded = HeadlessMebn.load(MODEL, SITUATION);
		result = HeadlessMebn.query(loaded, null, Arrays.asList(new HeadlessMebn.Question("HarmPotential", "ST2", "T0")));
		assertEquals(1.0, result.getAnswers().get(0).getMarginal("true"), 1e-6);
		assertFalse(result.toJson().contains("knowledgeBaseProblems"));

		File broken = situation(folder, "(ASSERT (STARSHIP_LABEL ST6)");
		try {
			HeadlessMebn.query(HeadlessMebn.load(MODEL, broken), null, Arrays.asList(new HeadlessMebn.Question("HarmPotential", "ST2", "T0")));
			fail("it was read");
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertEquals(HeadlessMebn.ErrorCode.BAD_INPUT, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("it stops making sense at line"));
		}
	}
}
