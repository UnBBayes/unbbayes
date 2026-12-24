package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.Color;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.util.Collections;

import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.PrOwlIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;

/** A model says whether it has changes that aren't saved, so that UnBBayes asks before it closes (#3068). */
public class MTheoryUnsavedChangesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private ModelController controller;

	@Before
	public void openStarTrek() throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		controller = new ModelController(model);
		model.startTrackingChanges();
	}

	private interface Step {
		void run() throws Exception;
	}

	/** Every kind of change counts by itself: each one is made on a model that has no other. */
	private void counts(String what, Step change) throws Exception {
		assertFalse("before: " + what, model.hasUnsavedChanges());
		change.run();
		assertTrue(what, model.hasUnsavedChanges());
		model.markSaved();
	}

	private MFrag mfrag(String name) {
		MFrag found = model.getMFragByName(name);
		assertNotNull(name, found);
		return found;
	}

	private ResidentNode resident(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag.getDomainResidentNodeByName(name) != null) {
				return mfrag.getDomainResidentNodeByName(name);
			}
		}
		throw new AssertionError("no resident node " + name);
	}

	@Test
	public void everyKindOfChangeCounts() throws Exception {
		MFrag danger = mfrag("DangerToSelf_MFrag");
		ResidentNode node = resident("DangerToSelf");
		ObjectEntity starship = model.getObjectEntityContainer().getObjectEntityByName("Starship");
		ObjectEntity time = model.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		OrdinaryVariable variable = danger.getOrdinaryVariableList().get(0);

		counts("the MTheory's name", () -> controller.renameMTheory("Renamed"));
		counts("its description", () -> model.setDescription("new"));
		counts("a new MFrag", () -> controller.insertMFrag());
		counts("an MFrag's name", () -> controller.renameMFrag(danger, "Renamed_MFrag"));
		counts("a moved node", () -> node.setPosition(node.getPosition().getX() + 1, node.getPosition().getY()));
		counts("a node's size", () -> node.setSize(node.getWidth() + 1, node.getHeight()));
		counts("a node's colour", () -> node.setColor(Color.RED));
		counts("a node's description", () -> node.setDescription("new"));
		counts("a table", () -> node.setTableFunction(node.getTableFunction() + " "));
		counts("a state", () -> controller.addPossibleValue(node, "newState"));
		counts("a state that is globally exclusive", () -> node.getPossibleValueLinkList().get(0)
				.setGloballyExclusive(!node.getPossibleValueLinkList().get(0).isGloballyExclusive()));
		counts("an edge", () -> danger.removeEdge(danger.getEdges().get(0)));
		counts("a context node", () -> controller.delete(danger.getContextNodeList().get(0)));
		counts("a variable's type", () -> variable.setValueType(variable.getValueType() == time.getType() ? starship.getType() : time.getType()));
		counts("a resident node's name", () -> controller.renameResidentNode(node, "RenamedNode"));
		counts("a deleted node", () -> controller.delete(node));
		counts("an entity", () -> controller.createObjectEntity(starship));
		counts("an entity's instance", () -> controller.createEntityInstance(starship, "enterprise"));
	}

	/** Its changes can't be told, so closing asks; and after a save it doesn't ask again (#3314). */
	@Test
	public void aModelThatCantBeReadCountsAsChangedUntilItIsSaved() {
		MultiEntityBayesianNetwork broken = new MultiEntityBayesianNetwork("Broken") {
			@Override
			public String getDescription() {
				throw new IllegalStateException("can't be read");
			}
		};
		assertFalse("nobody tracks it", broken.hasUnsavedChanges());
		broken.startTrackingChanges();
		assertTrue(broken.hasUnsavedChanges());
		broken.startTrackingChanges(); // a second editor
		assertTrue(broken.hasUnsavedChanges());
		broken.markSaved();
		assertFalse(broken.hasUnsavedChanges());
	}

	@Test
	public void theFormulaOfAContextNodeCounts() throws Exception {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ContextNode node : mfrag.getContextNodeList()) {
				if (!node.getFormulaTree().getChildren().isEmpty()) {
					counts("the formula of " + node.getName(), () -> node.getFormulaTree().getChildren().remove(0));
					return;
				}
			}
		}
		fail("no formula with a part");
	}

	@Test
	public void aChangeThatIsTakenBackIsNone() throws Exception {
		ResidentNode node = resident("DangerToSelf");
		String table = node.getTableFunction();
		node.setTableFunction("[ High = 1 ]");
		assertTrue(model.hasUnsavedChanges());
		node.setTableFunction(table);
		assertFalse(model.hasUnsavedChanges());
		model.setDescription(""); // panels write an empty text where there was none
		assertFalse(model.hasUnsavedChanges());
	}

	@Test
	public void aSecondEditorOfTheModelKeepsTheChanges() {
		model.setDescription("new");
		model.startTrackingChanges();
		assertTrue("the model moved to another window, and nothing was saved", model.hasUnsavedChanges());
	}

	@Test
	public void savingTakesTheChangesAway() throws Exception {
		File file = new File(folder.getRoot(), "saved.ubf");
		model.setDescription("new");
		new UbfIO().save(file, model);
		assertFalse(model.hasUnsavedChanges());

		MultiEntityBayesianNetwork reopened = new UbfIO().loadMebn(file);
		assertEquals("new", reopened.getDescription());
		// what is in the comparison is in the file. #3293: this node's state isn't globally exclusive any more
		assertEquals(Collections.singleton("MFrag StarshipData_MFrag/resident IsOwnStarship"),
				MTheoryContent.of(model).differences(MTheoryContent.of(reopened)));
	}

	@Test
	public void aFormatWithItsOwnWriterTakesThemAwayToo() throws Exception {
		model.setDescription("new");
		new UbfIO() { // as those of PR-OWL 2 do
			@Override
			public void saveMebn(File file, MultiEntityBayesianNetwork mebn) {
				// the file doesn't matter here
			}
		}.save(new File(folder.getRoot(), "saved.ubf"), model);
		assertFalse(model.hasUnsavedChanges());
	}

	@Test
	public void aSaveThatFailsKeepsThem() {
		model.setDescription("new");
		try {
			new UbfIO().save(new File(folder.getRoot(), "missing/saved.ubf"), model);
			fail("there is no such folder");
		} catch (IOException expected) {
			assertTrue(model.hasUnsavedChanges());
		}
	}

	/** Also when a node was moved, which an .owl file doesn't keep: nothing could tell the user why UnBBayes asks again. */
	@Test
	public void anOwlFileTakesThemAway() throws Exception {
		ResidentNode node = resident("DangerToSelf");
		node.setPosition(node.getPosition().getX() + 1, node.getPosition().getY());
		new PrOwlIO().save(new File(folder.getRoot(), "saved.owl"), model);
		assertFalse(model.hasUnsavedChanges());
	}

	/** Opening, evidence and a query aren't changes; an edit is one, also after the model moved to another window. */
	@Test
	public void theClassicWindowSaysIt() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		MultiEntityBayesianNetwork small = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI()));
		SwingUtilities.invokeAndWait(() -> {
			try {
				MEBNNetworkWindow window = new MEBNNetworkWindow(small);
				MEBNController classic = (MEBNController) window.getController();
				assertFalse("just opened", window.hasUnsavedChanges());

				classic.loadFindingsFile(new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI()));
				assertFalse("loading evidence", window.hasUnsavedChanges());
				assertNotNull(classic.executeQuery(Collections.singletonList(
						new MEBNQueryService().createQuery(small, "RX1", "a", "b", "c"))));
				assertFalse("a query and its network", window.hasUnsavedChanges());
				((ResidentNode) small.getDomainMFragList().get(0).getResidentNodeList().get(0)).cleanRandomVariableFindingList();
				assertFalse("findings", window.hasUnsavedChanges());

				small.setDescription("new");
				classic.loadFindingsFile(new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI()));
				assertTrue("a change before the evidence stays unsaved", window.hasUnsavedChanges());
				assertTrue("in another window too", new MEBNNetworkWindow(small).hasUnsavedChanges());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}
}
