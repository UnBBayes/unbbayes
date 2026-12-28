package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.resources.Resources;
import unbbayes.controller.mebn.resources.Resources_pt;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.SecondFindingException;

/**
 * A node has one finding for the same entities; a second one is refused with a message (#3873). Before, both stayed and the last one
 * counted, or the second was dropped without a word because it had the first one's name.
 */
public class SecondFindingTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private ModelController controller;
	private ResidentNode type;
	private ObjectEntityInstance[] first, other;

	@Before
	public void open() throws Exception {
		File examples = new File("examples/mebn/StarTrek");
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File(examples, "StarTrek.ubf"));
		controller = new ModelController(model);
		controller.loadFindings(plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (STARSHIP_LABEL ST2))"));
		type = model.getDomainResidentNode("StarshipClass");
		assertTrue(type.getRandomVariableFindingList().isEmpty());
		first = new ObjectEntityInstance[] { model.getObjectEntityContainer().getEntityInstanceByName("ST1") };
		other = new ObjectEntityInstance[] { model.getObjectEntityContainer().getEntityInstanceByName("ST2") };
	}

	private File plm(String... lines) throws Exception {
		File file = folder.newFile();
		String module = "\"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\"";
		Files.write(file.toPath(), ("(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE " + module + " :CASE-SENSITIVE? FALSE)\n(IN-MODULE " + module
				+ ")\n(IN-DIALECT :KIF)\n" + String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** The classic form gives each kind its own name, and all of a kind the same one. */
	private static Entity uncertain(boolean likelihood, float... numbers) {
		Float[] list = new Float[numbers.length];
		for (int i = 0; i < list.length; i++) {
			list[i] = numbers[i];
		}
		return new SoftEvidenceEntity(likelihood ? "Likelihood" : "Soft", Arrays.asList(list), likelihood);
	}

	private Entity state(String name) {
		return type.getPossibleValueByName(name).getState();
	}

	private void refused(Entity one, Entity two, String message) {
		type.cleanRandomVariableFindingList();
		controller.addFinding(type, first, one);
		RandomVariableFinding there = type.getRandomVariableFindingList().get(0);
		try {
			controller.addFinding(type, first, two);
			fail("a second finding was taken: " + type.getRandomVariableFindingList());
		} catch (SecondFindingException e) {
			assertEquals(message, e.getMessage());
			assertSame(there, e.getFirst());
		}
		assertEquals(1, type.getRandomVariableFindingList().size());
		assertSame("the first one stays", one, type.getRandomVariableFindingList().get(0).getState());
		controller.addFinding(type, other, two); // another entity can have it
		assertEquals(2, type.getRandomVariableFindingList().size());
	}

	private static final String UNCERTAIN = "ST1 already has uncertain evidence. Remove it first.";

	@Test
	public void twoKindsOfUncertainEvidence() {
		refused(uncertain(true, .1f, .5f, .9f), uncertain(false, .2f, .3f, .5f), UNCERTAIN);
		refused(uncertain(false, .2f, .3f, .5f), uncertain(true, .2f, .3f, .5f), UNCERTAIN); // the same numbers mean something else
	}

	@Test
	public void theSameKindTwice() {
		refused(uncertain(true, .1f, .5f, .9f), uncertain(true, .1f, .5f, .8f), UNCERTAIN);
		refused(uncertain(false, .2f, .3f, .5f), uncertain(false, .5f, .3f, .2f), UNCERTAIN);
	}

	@Test
	public void anOrdinaryFindingAndAnUncertainOne() {
		refused(state("Cruiser"), uncertain(true, .1f, .5f, .9f), "ST1 already has the value Cruiser. Remove it first.");
		refused(uncertain(false, .2f, .3f, .5f), state("Cruiser"), UNCERTAIN);
	}

	@Test
	public void twoOrdinaryFindings() {
		refused(state("Cruiser"), state("Frigate"), "ST1 already has the value Cruiser. Remove it first.");
	}

	@Test
	public void theSameFindingAgainIsNoError() {
		controller.addFinding(type, first, uncertain(true, .1f, .5f, .9f));
		controller.addFinding(type, first, uncertain(true, .1f, .5f, .9f));
		controller.addFinding(type, other, state("Cruiser"));
		controller.addFinding(type, other, state("Cruiser"));
		assertEquals(2, type.getRandomVariableFindingList().size());
	}

	/** The rest of the file is loaded, the model's value stays, and the message says which one counts. */
	@Test
	public void aFileWithAnotherValueStillOpensAndSaysWhichCounts() throws Exception {
		controller.addFinding(type, first, uncertain(true, .1f, .5f, .9f));
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (STARSHIP_LABEL ST2))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))",
				"(ASSERT (= (STARSHIPCLASS ST2) FRIGATE))");
		for (int i = 0; i < 2; i++) { // loading it again says the same, not twice as much
			assertTrue(controller.loadFindings(file));
			assertEquals(Arrays.asList("StarshipClass(ST1) has more than one value. This one counts: uncertain evidence. This one was left out: Cruiser."),
					controller.getLeftOut());
			List<RandomVariableFinding> found = type.getRandomVariableFindingList();
			assertEquals(found.toString(), 2, found.size());
			assertTrue(found.get(0).getState() instanceof SoftEvidenceEntity);
			assertEquals("Frigate", found.get(1).getState().getName());
		}
		controller.clearFindings();
		controller.loadFindings(file);
		assertTrue(controller.getLeftOut().isEmpty());
	}

	/** Two lines of one file: PowerLoom keeps the last one, and the message says so. */
	@Test
	public void aFileWithTwoValuesStillOpensAndSaysWhichCounts() throws Exception {
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (STARSHIP_LABEL ST2))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))",
				"(ASSERT (= (STARSHIPCLASS ST1) FRIGATE))", "(ASSERT (= (STARSHIPCLASS ST2) FRIGATE))", "(ASSERT (= (STARSHIPCLASS ST2) FRIGATE))");
		assertTrue(controller.loadFindings(file));
		assertEquals(2, type.getRandomVariableFindingList().size());
		assertEquals("Frigate", type.getRandomVariableFindingList().get(0).getState().getName());
		assertEquals(Arrays.asList("StarshipClass(ST1) has more than one value. This one counts: Frigate. This one was left out: Cruiser."),
				controller.getLeftOut());
	}

	/** A changed file, loaded over the old one. Each finding keeps the value of its own entities, and the message stays short. */
	@Test
	public void manyOtherValuesGiveAShortMessage() throws Exception {
		int many = 300;
		String[] before = new String[2 * many], after = new String[2 * many];
		for (int i = 0; i < many; i++) {
			before[i] = after[i] = "(ASSERT (STARSHIP_LABEL ST_" + i + "))";
			before[many + i] = "(ASSERT (= (STARSHIPCLASS ST_" + i + ") " + (i % 2 == 0 ? "CRUISER" : "FREIGHTER") + "))";
			after[many + i] = "(ASSERT (= (STARSHIPCLASS ST_" + i + ") FRIGATE))";
		}
		controller.loadFindings(plm(before));
		assertEquals("", controller.describeLeftOut());
		controller.loadFindings(plm(after));
		assertEquals(many, type.getRandomVariableFindingList().size());
		assertEquals(many, controller.getLeftOut().size());
		for (int i = 0; i < many; i++) {
			assertTrue(controller.getLeftOut().contains("StarshipClass(ST_" + i + ") has more than one value. This one counts: "
					+ (i % 2 == 0 ? "Cruiser" : "Freighter") + ". This one was left out: Frigate."));
		}
		String[] lines = controller.describeLeftOut().split("\n");
		assertEquals(11, lines.length);
		assertEquals(controller.getLeftOut().subList(0, 10), Arrays.asList(lines).subList(0, 10));
		assertEquals("... and 290 more.", lines[10]);
	}

	/** The classic window shows the exception's message instead of "loaded". */
	@Test
	public void theClassicWindowSaysIt() throws Exception {
		MultiEntityBayesianNetwork model = controller.getModel();
		MEBNController classic = new MEBNController(model, new MEBNNetworkWindow(model));
		classic.createRandomVariableFinding(type, first, state("Cruiser"));
		try {
			classic.createRandomVariableFinding(type, first, uncertain(true, .1f, .5f, .9f));
			fail("no message");
		} catch (SecondFindingException e) {
			assertEquals("ST1 already has the value Cruiser. Remove it first.", e.getMessage());
		}
		try {
			classic.loadFindingsFile(plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) FRIGATE))"));
			fail("no message");
		} catch (MEBNException e) {
			assertEquals("The file was loaded, but not all of its findings.\n"
					+ "StarshipClass(ST1) has more than one value. This one counts: Cruiser. This one was left out: Frigate.", e.getMessage());
		}
	}

	@Test
	public void theWordsAreThereInPortugueseToo() {
		for (String key : new String[] { "findingAlready", "findingAlreadyAlone", "findingUncertain", "findingUncertainAlone",
				"findingUncertainValue", "findingLeftOut", "findingsLeftOutMore", "loadedButLeftOut" }) {
			String english = new Resources().getString(key), portuguese = new Resources_pt().getString(key);
			assertTrue(key, !english.isEmpty() && !english.equals(portuguese) && !english.contains("'") && !portuguese.contains("'"));
			for (String place : new String[] { "{0}", "{1}", "{2}" }) {
				assertEquals(key, english.contains(place), portuguese.contains(place));
			}
		}
	}
}
