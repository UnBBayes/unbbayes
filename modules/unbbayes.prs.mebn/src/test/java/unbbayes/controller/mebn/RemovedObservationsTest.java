package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;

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
	public void theKnowledgeBaseIsAskedBeforeItSaves() throws Exception {
		PowerLoomKB asked = new PowerLoomKB(990001) {
			@Override
			public void takeOutRemovedFindings(MultiEntityBayesianNetwork mebn, List<RandomVariableFinding> removed) {
				removed.forEach(finding -> takenOut.add(finding.getState().getName()));
			}
		};
		controller.setKnowledgeBase(asked);
		controller.saveFindings(folder.newFile());
		assertTrue("nothing removed, nothing asked", takenOut.isEmpty());
		remove();
		controller.saveFindings(folder.newFile());
		assertEquals(Arrays.asList("Cruiser"), takenOut);
	}
}
