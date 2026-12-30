package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.DefaultCellEditor;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.StepOrder;

/** The side bar's <i>Entities</i> tab and what the inspector shows about a type or an entity (#2879). */
public class EntityTreeTest {

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private final List<String> asked = new ArrayList<>();

	private static volatile Throwable uncaught;
	private Thread.UncaughtExceptionHandler before;

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void open() throws Exception {
		before = Thread.getDefaultUncaughtExceptionHandler();
		uncaught = null;
		Thread.setDefaultUncaughtExceptionHandler((thread, error) -> uncaught = error);
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setConfirm(question -> {
				asked.add(question);
				return true;
			});
			editor.setSize(1280, 700);
			layOut(editor);
			editor.getSideBar().setSelectedIndex(2);
		});
	}

	@After
	public void putTheHandlerBack() {
		Thread.setDefaultUncaughtExceptionHandler(before);
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		Throwable error = failed[0] != null ? failed[0] : uncaught;
		if (error instanceof Error) {
			throw (Error) error;
		}
		if (error != null) {
			throw new AssertionError("on the interface thread", error);
		}
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private RowTree tree() {
		return editor.getEntityTree().getTree();
	}

	private List<String> rows() {
		List<String> rows = new ArrayList<>();
		for (int i = 0; i < tree().getRowCount(); i++) {
			rows.add(((Entity) RowTree.elementOf(tree().getPathForRow(i))).getName());
		}
		return rows;
	}

	private void select(String name) {
		assertTrue(name + " in " + rows(), rows().contains(name));
		tree().setSelectionRow(rows().indexOf(name));
	}

	private ObjectEntity type(String name) {
		return model.getObjectEntityContainer().getObjectEntityByName(name);
	}

	private ObjectEntityInstance entity(String name) {
		return model.getObjectEntityContainer().getEntityInstanceByName(name);
	}

	/** Something in the inspector. */
	private Component part(String name) {
		return find(editor.getInspector(), name);
	}

	private void press(Component button) {
		assertNotNull(button);
		assertTrue(button.isEnabled());
		((AbstractButton) button).doClick(0);
	}

	private void type(String field, String text) {
		JTextField typed = (JTextField) part(field);
		typed.setText(text);
		typed.postActionEvent();
	}

	/** Does what a key does in a tree or list. */
	private static void key(JComponent in, KeyStroke key) {
		Object name = in.getInputMap().get(key);
		assertNotNull("nothing for " + key, name);
		in.getActionMap().get(name).actionPerformed(new ActionEvent(in, ActionEvent.ACTION_PERFORMED, null));
	}

	private JList<?> order() {
		return (JList<?>) part("entityOrder");
	}

	private List<String> names(String type) {
		List<String> names = new ArrayList<>();
		new Entities(editor.getController().getModelController(), new Words(Locale.ENGLISH)).entitiesOf(type(type))
				.forEach(one -> names.add(one.getName()));
		return names;
	}

	@Test
	public void theTabHasTheTypesWithTheirEntitiesUnderThem() throws Exception {
		on(() -> {
			assertEquals(Arrays.asList("Category", "SensorReport", "Starship", "TimeStep", "Zone"), rows());
			tree().expandRow(3);
			assertEquals(Arrays.asList("TimeStep", "T0", "T1", "T2", "T3", "Zone"), rows().subList(3, 9));
			assertEquals("5", tree().count(type("Starship")));
			assertEquals("4, ordered", tree().count(type("TimeStep")));
			assertEquals("TimeStep, Entity type, 4 entities, ordered", tree().spoken(type("TimeStep")));
			assertFalse("an entity goes to a type", find(editor.getEntityTree(), "addEntity").isEnabled());
		});
	}

	@Test
	public void theFilterFindsTypesAndEntities() throws Exception {
		on(() -> {
			editor.getEntityTree().getFilter().setText("t2");
			assertEquals(Arrays.asList("Starship", "ST2", "TimeStep", "T2"), rows());
			editor.getEntityTree().getFilter().setText("zone");
			assertEquals("a type that matches shows all it has", 4, rows().size());
			editor.getEntityTree().getFilter().setText("nothing has this");
			assertTrue(rows().isEmpty());
			assertTrue(find(editor.getEntityTree(), "entitiesNothing").isVisible());
			editor.getEntityTree().getFilter().setText("");
			assertEquals(5, rows().size());
		});
	}

	@Test
	public void theInspectorIsAboutTheRowUntilTheUserGoesElsewhere() throws Exception {
		on(() -> select("Starship"));
		on(() -> {
			assertEquals("Entity type", editor.getInspector().getTitle());
			assertEquals("Starship", ((JTextField) part("entityName")).getText());
			editor.getSideBar().setSelectedIndex(0);
		});
		on(() -> {
			assertNull("the Model tab is about the canvas", part("entityPanel"));
			editor.getSideBar().setSelectedIndex(2);
		});
		on(() -> assertNotNull("the tab kept its row", part("entityPanel")));
	}

	@Test
	public void aTypeIsRenamedInTheInspectorAndInItsRow() throws Exception {
		ObjectEntity ship = type("Starship");
		on(() -> select("Starship"));
		on(() -> type("entityName", "Zone"));
		on(() -> {
			assertEquals("Starship", ship.getName());
			assertTrue(part("entityNameProblem").isVisible());
			type("entityName", "Vessel");
		});
		on(() -> {
			assertTrue(rows().toString(), rows().contains("Vessel"));
			assertFalse(part("entityNameProblem").isVisible());
			assertSame("the row is still selected", ship, tree().selected());
			editor.getEntityTree().rename(ship);
			assertTrue(tree().isEditing());
			((JTextField) ((DefaultCellEditor) tree().getCellEditor()).getComponent()).setText("Ship");
			assertTrue(tree().stopEditing());
		});
		on(() -> {
			assertEquals("Ship", ship.getName());
			assertEquals("the inspector follows", "Ship", ((JTextField) part("entityName")).getText());
		});
	}

	@Test
	public void entitiesAreAddedOneAfterTheOther() throws Exception {
		on(() -> select("Starship"));
		on(() -> {
			assertFalse(find(editor, "newEntity").getParent().isVisible());
			press(find(editor.getEntityTree(), "addEntity"));
			assertTrue(find(editor, "newEntity").getParent().isVisible());
			type("newEntity", "ST5");
		});
		on(() -> {
			assertEquals("the field is ready for the next one", "", ((JTextField) part("newEntity")).getText());
			type("newEntity", "ST5");
			assertTrue("taken", part("newEntityProblem").isVisible());
			type("newEntity", "ST6");
		});
		on(() -> assertEquals(Arrays.asList("ST0", "ST1", "ST2", "ST3", "ST4", "ST5", "ST6"), names("Starship")));
	}

	/** An entity is known by its name alone, so another type can't have one with it (#4413). */
	@Test
	public void anotherTypesEntityNameIsRefused() throws Exception {
		on(() -> {
			Words words = new Words(Locale.ENGLISH);
			Entities entities = new Entities(editor.getController().getModelController(), words);
			assertEquals(words.get("nameOfEntity", "ST0", "Starship"), entities.addEntity(type("Zone"), "ST0"));
		});
	}

	/** PowerLoom doesn't see capitals: with the types Aa and aa, each had the other's entities too. */
	@Test
	public void twoTypesNeedMoreThanOtherCapitals() throws Exception {
		on(() -> {
			Entities entities = new Entities(editor.getController().getModelController(), new Words(Locale.ENGLISH));
			assertEquals(new Words(Locale.ENGLISH).get("nameTaken", "timestep"), entities.rename(type("Starship"), "timestep"));
			assertNull("the capitals of its own name", entities.rename(type("Starship"), "StarShip"));
			assertEquals("StarShip", type("StarShip").getName());
		});
	}

	/** The names of MFrags and nodes are taken too (#3596). */
	@Test
	public void aTypeDoesNotGetTheNameOfAnMFragOrANode() throws Exception {
		on(() -> {
			Words words = new Words(Locale.ENGLISH);
			Entities entities = new Entities(editor.getController().getModelController(), words);
			MFrag mfrag = model.getDomainMFragList().get(0);
			for (String name : new String[] { mfrag.getName(), mfrag.getResidentNodeList().get(0).getName() }) {
				assertEquals(words.get("nameTaken", name), entities.rename(type("Starship"), name));
				assertEquals("Starship", type("Starship").getName());
			}
		});
	}

	@Test
	public void aTypeAddedUnderAnotherIsShownUnderIt() throws Exception {
		ObjectEntity ship = type("Starship");
		on(() -> select("Starship"));
		on(() -> press(part("addTypeUnder")));
		on(() -> {
			ObjectEntity added = (ObjectEntity) tree().selected();
			assertEquals(Arrays.asList(added), model.getObjectEntityContainer().getChildrenOfObjectEntity(ship));
			assertTrue("its name can be typed at once", tree().isEditing());
			assertSame(ship, RowTree.elementOf(tree().getSelectionPath().getParentPath()));
			tree().cancelEditing();
		});
	}

	@Test
	public void theOrderChangesWithTheButtonsAndTheKeys() throws Exception {
		on(() -> select("TimeStep"));
		on(() -> {
			assertFalse("nothing is selected", part("moveUp").isEnabled());
			order().setSelectedIndex(0);
			assertFalse(part("moveUp").isEnabled());
			press(part("moveDown"));
		});
		on(() -> {
			assertEquals(Arrays.asList("T1", "T0", "T2", "T3"), names("TimeStep"));
			assertEquals("the selection moves along", 1, order().getSelectedIndex());
			key(order(), KeyStroke.getKeyStroke("alt DOWN"));
		});
		on(() -> {
			assertEquals(Arrays.asList("T1", "T2", "T0", "T3"), names("TimeStep"));
			assertEquals("Moved T0: it is now number 3 of 4.", editor.getStatus().getText());
			key(order(), KeyStroke.getKeyStroke("alt UP"));
		});
		on(() -> {
			assertEquals(Arrays.asList("T1", "T0", "T2", "T3"), names("TimeStep"));
			tree().expandRow(rows().indexOf("TimeStep"));
			select("T0");
		});
		on(() -> key(tree(), KeyStroke.getKeyStroke("alt UP")));
		on(() -> {
			assertEquals("also in the side bar", Arrays.asList("T0", "T1", "T2", "T3"), names("TimeStep"));
			assertSame(entity("T0"), tree().selected());
		});
	}

	/** Steps that a program added without an order (#3550). */
	@Test
	public void stepsWithoutAnOrderAreListedAndMovingOneSetsIt() throws Exception {
		on(() -> select("TimeStep"));
		on(() -> {
			assertFalse(part("noOrder").isVisible());
			ObjectEntity steps = type("TimeStep");
			model.getObjectEntityContainer().clearAllInstances(steps);
			for (String name : new String[] {"T9", "T10", "T1"}) {
				model.getObjectEntityContainer().addEntityInstance(steps.addInstance(name));
			}
			select("Starship");
		});
		on(() -> select("TimeStep"));
		on(() -> {
			assertEquals("in the order they were added", Arrays.asList("T9", "T10", "T1"), names("TimeStep"));
			assertEquals(3, order().getModel().getSize());
			assertTrue(part("noOrder").isVisible());
			order().setSelectedIndex(2);
			press(part("moveUp"));
		});
		on(() -> {
			assertEquals(Arrays.asList("T9", "T1", "T10"), names("TimeStep"));
			assertFalse(part("noOrder").isVisible());
			assertFalse(StepOrder.isMissing(type("TimeStep")));
		});
	}

	@Test
	public void onlyATypeWithoutEntitiesBecomesOrdered() throws Exception {
		on(() -> select("Starship"));
		on(() -> {
			assertFalse(part("ordered").isEnabled());
			assertTrue("it says why", part("orderedLine").isVisible());
			select("Category");
		});
		on(() -> {
			assertFalse(part("orderedLine").isVisible());
			press(part("ordered"));
		});
		on(() -> {
			assertTrue(type("Category").isOrdereable());
			assertEquals("0, ordered", tree().count(type("Category")));
		});
	}

	@Test
	public void aNodeThatUsesTheTypeOpensOnTheCanvas() throws Exception {
		on(() -> select("Starship"));
		on(() -> press(part("allUsers")));
		on(() -> {
			assertNull("all are there", part("allUsers"));
			press(part("user"));
		});
		on(() -> {
			Node node = editor.getController().getSelectedNode();
			assertEquals("CloakMode", node.getName());
			assertEquals("Resident node", editor.getInspector().getTitle());
			assertNull(tree().selected());
		});
	}

	@Test
	public void whatTheModelUsesIsNotDeleted() throws Exception {
		on(() -> select("Starship"));
		on(() -> key(tree(), KeyStroke.getKeyStroke("DELETE")));
		on(() -> {
			assertNotNull(type("Starship"));
			assertTrue(asked.isEmpty());
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Starship can't be deleted"));
		});
	}

	@Test
	public void aTypeIsDeletedFromTheInspector() throws Exception {
		on(() -> select("Starship"));
		on(() -> press(part("deleteType")));
		on(() -> {
			assertNotNull("the model uses it", type("Starship"));
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Starship can't be deleted"));
			assertTrue("the button stays on", part("deleteType").isEnabled());
			press(part("addTypeUnder"));
		});
		ObjectEntity[] added = new ObjectEntity[1];
		on(() -> {
			added[0] = (ObjectEntity) editor.getEntityTree().getSelected();
			assertNotNull(added[0]);
			press(part("deleteType"));
		});
		on(() -> {
			assertNull(type(added[0].getName()));
			assertTrue("nothing else is lost", asked.isEmpty());
		});
	}

	@Test
	public void deletingAsksOnlyWhenMoreIsLost() throws Exception {
		on(() -> {
			tree().expandRow(rows().indexOf("Starship"));
			select("ST4");
		});
		on(() -> press(part("deleteEntity")));
		on(() -> {
			assertNull(entity("ST4"));
			assertTrue(asked.isEmpty());
			assertNull("the inspector doesn't show what is gone", part("entityPanel"));
			editor.getEntityTree().menuOf(type("Zone"));
			select("Category");
		});
		on(() -> press(part("addTypeUnder")));
		ObjectEntity[] added = new ObjectEntity[1];
		on(() -> {
			tree().cancelEditing();
			added[0] = (ObjectEntity) tree().selected();
			press(find(editor.getEntityTree(), "addEntity"));
			type("newEntity", "Only1");
		});
		on(() -> {
			editor.setConfirm(question -> !asked.add(question));
			press(find(editor.getEntityTree().menuOf(added[0]), "menuDelete"));
			assertEquals(1, asked.size());
			assertTrue(asked.get(0), asked.get(0).contains("1 entity") && asked.get(0).contains("can't be undone"));
			assertNotNull("the answer was no", entity("Only1"));
			editor.setConfirm(question -> true);
			press(find(editor.getEntityTree().menuOf(added[0]), "menuDelete"));
		});
		on(() -> {
			assertNull(entity("Only1"));
			assertFalse(rows().contains(added[0].getName()));
		});
	}

	@Test
	public void anEmptyModelSaysWhatATypeIs() throws Exception {
		on(() -> {
			editor = new MEBNEditor(new MultiEntityBayesianNetwork("Shop"), null, Locale.ENGLISH);
			assertFalse(editor.getEntityTree().getFilter().isVisible());
			assertTrue(find(editor.getEntityTree(), "entitiesNothing").isVisible());
			press(find(editor.getEntityTree(), "addType"));
		});
		on(() -> {
			assertEquals(1, rows().size());
			assertTrue(editor.getEntityTree().getFilter().isVisible());
			tree().cancelEditing();
		});
	}
}
