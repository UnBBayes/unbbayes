package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.Query;

/** What the user removes is recorded, and a knowledge base is asked to take it out before it saves (#4947). */
public class RemovedObservationsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private ModelController controller;
	private ResidentNode type;
	private ObjectEntityInstance[] ship;
	private final List<String> takenOut = new ArrayList<String>();

	@Before
	public void open() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		controller = new ModelController(model);
		controller.loadFindings(plm("(ASSERT (STARSHIP_LABEL ST1))"));
		type = model.getDomainResidentNode("StarshipClass");
		ship = new ObjectEntityInstance[] { model.getObjectEntityContainer().getEntityInstanceByName("ST1") };
		controller.addFinding(type, ship, state("Cruiser"));
	}

	private File plm(String... lines) throws Exception {
		File file = folder.newFile();
		String module = "/PL-KERNEL-KB/PL-USER/FINDINGS_" + folder.getRoot().listFiles().length;
		Files.write(file.toPath(), ("(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE " + module + " :CASE-SENSITIVE? FALSE)\n(IN-MODULE " + module
				+ ")\n(IN-DIALECT :KIF)\n" + String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private Entity state(String name) {
		return type.getPossibleValueByName(name).getState();
	}

	private List<String> removed() {
		return RemovedObservations.of(model).get().stream().map(finding -> finding.getState().getName()).collect(Collectors.toList());
	}

	private void remove() {
		controller.removeFinding(type.getRandomVariableFindingList().get(0));
	}

	@Test
	public void aRemovedObservationIsRecordedUntilTheModelHasItAgain() {
		remove();
		assertTrue(type.getRandomVariableFindingList().isEmpty());
		assertEquals(Arrays.asList("Cruiser"), removed());
		controller.addFinding(type, ship, state("Cruiser")); // an Undo
		assertTrue(removed().isEmpty());
		remove(); // and a Redo
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	/** A removal stays dealt with in an ontology until the model has the observation again, after which it can be removed again. */
	@Test
	public void anObservationThatIsBackIsNotTakenOutOfAnOntologyAnyMore() {
		RemovedObservations record = RemovedObservations.of(model);
		Object ontology = new Object();
		remove();
		record.takenOutOf(ontology).addAll(record.get());
		record.settledIn(ontology).addAll(record.get());
		assertEquals(1, record.takenOutOf(ontology).size());
		controller.addFinding(type, ship, state("Cruiser"));
		record.get();
		assertTrue(record.takenOutOf(ontology).isEmpty());
		assertTrue(record.settledIn(ontology).isEmpty());
	}

	/** A knowledge base may leave an ontology for another one, as after "Load evidence"; the record must not keep it. */
	@Test
	public void theRecordDoesNotKeepAnOntologyAlive() throws Exception {
		Object ontology = new Object();
		RemovedObservations.of(model).takenOutOf(ontology);
		RemovedObservations.of(model).settledIn(ontology);
		WeakReference<Object> left = new WeakReference<Object>(ontology);
		ontology = null;
		for (int i = 0; i < 100 && left.get() != null; i++) {
			System.gc();
			Thread.sleep(10);
		}
		assertNull(left.get());
	}

	/** The Undo of the editor's steps (#4820) puts back what the model held, and the record isn't part of that. */
	@Test
	public void anUndoStepDoesNotForgetALaterRemoval() {
		KeptModel before = KeptModel.of(model);
		type.setDescription("changed by the step");
		KeptModel after = before.again();
		remove();
		before.restore();
		assertEquals("first removal, after the step", Arrays.asList("Cruiser"), removed());
		controller.addFinding(type, ship, state("Cruiser"));
		before = KeptModel.of(model);
		type.setDescription("changed again");
		before.again();
		remove();
		before.restore();
		after.restore();
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	/** For a knowledge base that writes its file: what stands where something was removed, the same value or another. */
	@Test
	public void whatStandsWhereAnObservationWasRemovedIsKnown() {
		assertTrue(RemovedObservations.of(model).inPlace().isEmpty());
		remove();
		assertTrue("nothing there", RemovedObservations.of(model).inPlace().isEmpty());
		controller.addFinding(type, ship, state("WarBird"));
		assertEquals("WarBird", RemovedObservations.of(model).inPlace().get(0).getState().getName());
		assertEquals(1, RemovedObservations.of(model).inPlace().size());
	}

	/** As get() does: a record of the node as it was says nothing about the node with other arguments. */
	@Test
	public void aNodeThatGotMoreArgumentsHasNothingInPlace() throws Exception {
		remove();
		for (String name : new String[] { "x", "y" }) {
			OrdinaryVariable variable = new OrdinaryVariable(name, ship[0].getType(), type.getMFrag());
			type.addArgument(variable, true);
		}
		controller.addFinding(type, new ObjectEntityInstance[] { ship[0], ship[0], ship[0] }, state("Cruiser"));
		assertTrue(RemovedObservations.of(model).inPlace().isEmpty());
	}

	@Test
	public void clearRecordsAndEmptyingForALoadDoesNot() {
		controller.emptyFindings();
		assertTrue(removed().isEmpty());
		loadFindings(readCruiser());
		controller.clearFindings();
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	private FindingsLoad readCruiser() {
		try {
			return controller.readFindings(plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))"));
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	private void loadFindings(FindingsLoad load) {
		controller.loadFindings(load, FindingsLoad.Choice.REPLACE);
	}

	@Test
	public void aPreviewRecordsNothingAndALoadForgetsWhatItRead() throws Exception {
		readCruiser();
		assertTrue(removed().isEmpty());
		remove();
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))");
		loadFindings(controller.readFindings(file));
		assertTrue(removed().isEmpty());
		controller.emptyFindings();
		assertTrue("forgotten, not only there", removed().isEmpty());
	}

	@Test
	public void theClassicLoadForgetsWhatItRead() throws Exception {
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))");
		remove();
		controller.loadFindings(file);
		assertEquals(1, type.getRandomVariableFindingList().size());
		type.cleanRandomVariableFindingList();
		assertTrue(removed().isEmpty());
	}

	@Test
	public void theValueThatALoadReplacesIsRecorded() throws Exception {
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) FRIGATE))");
		loadFindings(controller.readFindings(file));
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	@Test
	public void aRemovedNumberIsRecordedToo() {
		ResidentNode mass = model.getDomainResidentNode("StarshipClass");
		mass.getRandomVariableFindingList().clear();
		controller.makeNumber(mass, new NodeNumber(NumericType.parse("Real").withUnit("km")));
		controller.addFinding(mass, ship, NumberEntity.of(3));
		remove();
		assertEquals(1, RemovedObservations.of(model).get().size());
	}

	@Test
	public void keepMineStillHasTheRemovedValueTakenOut() throws Exception {
		remove();
		controller.addFinding(type, ship, state("Frigate"));
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))");
		controller.loadFindings(controller.readFindings(file), FindingsLoad.Choice.KEEP);
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	@Test
	public void aLoadThatFailsForgetsNothing() throws Exception {
		remove();
		File file = plm("(ASSERT (STARSHIP_LABEL ST1))", "(ASSERT (= (STARSHIPCLASS ST1) CRUISER))");
		PowerLoomKB failing = new PowerLoomKB(990002) {
			@Override
			public void insertRandomVariableFinding(RandomVariableFinding finding) {
				throw new IllegalStateException("the engine fails");
			}
		};
		controller.addFinding(type, ship, state("Frigate"));
		FindingsLoad load = controller.readFindings(file);
		controller.setKnowledgeBase(failing);
		try {
			controller.loadFindings(load, FindingsLoad.Choice.REPLACE);
			fail("the engine fails");
		} catch (IllegalStateException expected) {
		}
		type.cleanRandomVariableFindingList(); // as the editor's put-back does
		assertEquals(Arrays.asList("Cruiser"), removed());
	}

	@Test
	public void aRenameKeepsTheNamesThatWereRemoved() throws Exception {
		remove();
		controller.renameEntityInstance(ship[0], "Enterprise");
		assertEquals("ST1", RemovedObservations.of(model).get().get(0).getArguments()[0].getName());
		controller.addFinding(type, ship, state("Cruiser"));
		remove();
		assertEquals(2, removed().size());
	}

	/** The classic editor's two question paths need a window, and are run by the MEBNController tests. */
	@Test
	public void theKnowledgeBaseIsAskedBeforeAQuestion() {
		controller.setKnowledgeBase(asking(990003));
		remove();
		try {
			controller.query(Collections.<Query>emptyList());
		} catch (Exception e) {
			// no question to answer: only the call before it counts
		}
		assertEquals(Arrays.asList("Cruiser"), takenOut);
	}

	private PowerLoomKB asking(int id) {
		return new PowerLoomKB(id) {
			@Override
			public void takeOutRemovedFindings(MultiEntityBayesianNetwork mebn, List<RandomVariableFinding> removed) {
				removed.forEach(finding -> takenOut.add(finding.getState().getName()));
			}
		};
	}

	@Test
	public void theKnowledgeBaseIsAskedBeforeItSaves() throws Exception {
		controller.setKnowledgeBase(asking(990001));
		controller.saveFindings(folder.newFile());
		assertTrue("nothing removed, nothing asked", takenOut.isEmpty());
		remove();
		controller.saveFindings(folder.newFile());
		assertEquals(Arrays.asList("Cruiser"), takenOut);
	}
}
