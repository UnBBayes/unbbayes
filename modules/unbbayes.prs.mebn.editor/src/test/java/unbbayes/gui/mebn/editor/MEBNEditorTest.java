package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.DefaultCellEditor;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.gui.mebn.editor.resources.Resources;
import unbbayes.gui.mebn.editor.resources.Resources_pt;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** The new editor's window opens a model, shows it, and keeps its side bar, canvas and inspector in step (#2877). */
public class MEBNEditorTest {

	/** The tests run in the MEBN module's folder. */
	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");

	private MultiEntityBayesianNetwork starTrek;
	private MEBNEditor editor;

	/** An error in something that was left for later would only be printed: this keeps it, and {@link #on} throws it. */
	private static volatile Throwable uncaught;
	private Thread.UncaughtExceptionHandler before;

	@Before
	public void needsADisplay() {
		before = Thread.getDefaultUncaughtExceptionHandler();
		uncaught = null;
		Thread.setDefaultUncaughtExceptionHandler((thread, error) -> uncaught = error);
	}

	@After
	public void putTheHandlerBack() {
		Thread.setDefaultUncaughtExceptionHandler(before);
	}

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private interface Step {
		void run() throws Exception;
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static void on(Step step) throws Exception {
		Exception[] failed = new Exception[1];
		Error[] wrong = new Error[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Exception e) {
				failed[0] = e;
			} catch (Error e) {
				wrong[0] = e;
			}
		});
		if (failed[0] != null) {
			throw failed[0];
		}
		if (wrong[0] != null) {
			throw wrong[0];
		}
		SwingUtilities.invokeAndWait(() -> { });
		if (uncaught != null) {
			throw new AssertionError("on the interface thread", uncaught);
		}
	}

	private void open(int width) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		starTrek = new UbfIO().loadMebn(STAR_TREK);
		on(() -> show(new MEBNEditor(starTrek, null, Locale.ENGLISH), width));
	}

	/** Lays the editor out without a window. */
	private void show(MEBNEditor shown, int width) {
		editor = shown;
		editor.setSize(width, 700);
		layOut(editor);
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private List<String> rows() {
		JTree tree = editor.getModelTree().getTree();
		List<String> rows = new ArrayList<>();
		for (int i = 0; i < tree.getRowCount(); i++) {
			rows.add(tree.convertValueToText(tree.getPathForRow(i).getLastPathComponent(), false, false, false, i, false));
		}
		return rows;
	}

	private MFrag mfrag(String name) {
		for (MFrag mfrag : starTrek.getDomainMFragList()) {
			if (mfrag.getName().equals(name)) {
				return mfrag;
			}
		}
		throw new AssertionError("no MFrag " + name);
	}

	private void selectRow(String name) {
		int row = rows().indexOf(name);
		assertTrue(name + " in " + rows(), row >= 0);
		editor.getModelTree().getTree().setSelectionRow(row);
	}

	private String selectedRow() {
		TreePath path = editor.getModelTree().getTree().getSelectionPath();
		return path == null ? null : rows().get(editor.getModelTree().getTree().getRowForPath(path));
	}

	@Test
	public void theTreeShowsTheModelAndItsMFrags() throws Exception {
		open(1280);
		on(() -> {
			List<String> expected = new ArrayList<>(Collections.singletonList(starTrek.getName()));
			for (MFrag mfrag : starTrek.getDomainMFragList()) {
				expected.add(mfrag.getName());
			}
			assertEquals(9, expected.size());
			assertEquals(expected, rows());
			editor.getModelTree().getTree().expandRow(rows().indexOf("DangerToSelf_MFrag"));
			int at = rows().indexOf("DangerToSelf_MFrag");
			assertEquals("DangerToSelf(s, t)", rows().get(at + 1));
			assertEquals(new HashSet<>(Arrays.asList("HarmPotential(st, t)", "OperatorSpecies(st)")),
					new HashSet<>(rows().subList(at + 2, at + 4)));
		});
	}

	@Test
	public void aNodeSelectedInTheTreeIsSelectedOnTheCanvas() throws Exception {
		open(1280);
		on(() -> editor.getModelTree().getTree().expandRow(rows().indexOf("DangerToSelf_MFrag")));
		int[] asked = new int[1];
		on(() -> asked[0] = editor.getCanvas().focusRequests);
		on(() -> selectRow("DangerToSelf(s, t)"));
		on(() -> {
			assertSame(mfrag("DangerToSelf_MFrag"), editor.getController().getCurrentMFrag());
			Node node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
			assertEquals(Collections.singletonList(node), editor.getController().getSelectedNodes());
			assertEquals(UShape.STATE_SELECTED, editor.getCanvas().getNodeUShape(node).getState());
			assertEquals("Resident node", editor.getInspector().getTitle());
			assertTrue(editor.getColumns().isPanelOpen());
			assertEquals("the arrows go on moving through the tree", asked[0], editor.getCanvas().focusRequests);
		});
	}

	/** Scrolling moves the canvas, and the classic canvas forgets its selection then. */
	@Test
	public void aNodeTheCanvasScrollsToStaysSelected() throws Exception {
		open(1280);
		Node node = mfrag("Starship_MFrag").getResidentNodeList().get(0);
		on(() -> selectRow("Starship_MFrag"));
		on(() -> {
			UShape shape = editor.getCanvas().getNodeUShape(node);
			editor.getCanvas().setPreferredSize(new java.awt.Dimension(4000, 4000));
			editor.getCanvas().setSize(4000, 4000);
			shape.setLocation(3000, 3000);
		});
		on(() -> editor.getModelTree().getTree().expandRow(rows().indexOf("Starship_MFrag")));
		on(() -> selectRow(Part.label(node, new Words(Locale.ENGLISH))));
		on(() -> {
			assertTrue("it scrolled", editor.getCanvas().getY() < 0);
			assertEquals(UShape.STATE_SELECTED, editor.getCanvas().getNodeUShape(node).getState());
			assertEquals(1, editor.getCanvas().getSelectedShapes().size());
		});
	}

	private void choose(Object element, String item) {
		((AbstractButton) find(editor.getModelTree().menuOf(element), item)).doClick();
	}

	private static List<String> names(Container menu) {
		List<String> names = new ArrayList<>();
		for (Component item : menu.getComponents()) {
			if (item instanceof AbstractButton) {
				names.add(item.getName());
			}
		}
		return names;
	}

	/** Types a name in the field that F2, a double-click or the menu opens, and presses Enter. */
	private boolean rename(Object element, String name) {
		JTree tree = editor.getModelTree().getTree();
		editor.getModelTree().rename(element);
		assertTrue(tree.isEditing());
		((JTextField) ((DefaultCellEditor) tree.getCellEditor()).getComponent()).setText(name);
		return tree.stopEditing();
	}

	@Test
	public void theTreesMenuHasWhatEachRowCanDo() throws Exception {
		open(1280);
		on(() -> {
			ModelTree tree = editor.getModelTree();
			MFrag mfrag = mfrag("DangerToSelf_MFrag");
			assertEquals(Arrays.asList("menuRename", "menuAddMFrag"), names(tree.menuOf(starTrek)));
			assertEquals(Arrays.asList("menuRename", "menuAddResident", "menuAddInput", "menuAddContext", "menuAddVariable", "mapHide",
					"menuDelete"), names(tree.menuOf(mfrag)));
			assertEquals(Arrays.asList("menuRename", "menuDelete"),
					names(tree.menuOf(mfrag.getResidentNodeList().get(0))));
			JPopupMenu input = tree.menuOf(mfrag.getInputNodeList().get(0));
			assertEquals(Collections.singletonList("menuDelete"), names(input));
			assertEquals("no line above the only item", 1, input.getComponentCount());
			assertEquals("the menu teaches the key", KeyStroke.getKeyStroke("F2"),
					((JMenuItem) find(tree.menuOf(mfrag), "menuRename")).getAccelerator());
		});
	}

	/** The last row can be a node, and deleting a node asks nothing. */
	@Test
	public void aRightClickBelowTheRowsIsAboutTheModel() throws Exception {
		open(1280);
		on(() -> {
			ModelTree tree = editor.getModelTree();
			JTree rows = tree.getTree();
			rows.expandRow(rows.getRowCount() - 1);
			int last = rows.getRowCount() - 1;
			assertTrue(elementAt(rows.getPathForRow(last)) instanceof Node);
			Rectangle row = rows.getRowBounds(last);
			assertEquals(rows.getPathForRow(last), tree.rowForMenu(row.x + 2, row.y + row.height - 1));
			assertEquals("beside the name", rows.getPathForRow(last), tree.rowForMenu(row.x + row.width + 50, row.y + 1));
			assertSame(starTrek, elementAt(tree.rowForMenu(row.x + 2, row.y + row.height)));
			assertSame(starTrek, elementAt(tree.rowForMenu(row.x + 2, row.y + row.height + 200)));
		});
	}

	private static Object elementAt(TreePath path) {
		return ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
	}

	/** A model from elsewhere can have two nodes with one name. */
	@Test
	public void twoNodesWithOneNameAreTwoNodes() throws Exception {
		open(1280);
		MFrag self = mfrag("DangerToSelf_MFrag"), others = mfrag("DangerToOthers_MFrag");
		ResidentNode one = self.getResidentNodeList().get(0), two = others.getResidentNodeList().get(0);
		Node variable = self.getOrdinaryVariableList().get(0), input = self.getInputNodeList().get(0);
		on(() -> {
			one.setName("Danger");
			two.setName("Danger");
			variable.setName("Danger");
			input.setName("Danger");
			assertNotEquals(one, two);
			editor.getModelTree().setModel(starTrek);
			editor.getCanvas().resetGraph();
		});
		for (Node node : Arrays.asList(one, two, one, input)) {
			on(() -> editor.getModelTree().select(node == two ? others : self));
			on(() -> editor.getModelTree().getTree().setSelectionPath(rowOf(node)));
			on(() -> {
				assertSame(node == two ? others : self, editor.getController().getCurrentMFrag());
				assertEquals(1, editor.getController().getSelectedNodes().size());
				assertSame(node, editor.getController().getSelectedNode());
				assertSame(node, elementAt(editor.getModelTree().getTree().getSelectionPath()));
				assertEquals(1, editor.getCanvas().getSelectedShapes().size());
				assertSame(node, editor.getCanvas().getSelectedShapes().get(0).getNode());
			});
		}
		on(() -> {
			editor.getController().unselectAll();
			Node context = self.getContextNodeList().get(0);
			context.setName("Danger");
			editor.getController().selectNode(one);
			editor.getController().selectNode(context);
			assertEquals("both are selected", 2, editor.getController().getSelectedNodes().size());
		});
	}

	/** The row of this very node, in an MFrag that it opens. */
	private TreePath rowOf(Node node) {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) editor.getModelTree().getTree().getModel().getRoot();
		for (Object row : Collections.list(root.depthFirstEnumeration())) {
			if (((DefaultMutableTreeNode) row).getUserObject() == node) {
				return new TreePath(((DefaultMutableTreeNode) row).getPath());
			}
		}
		throw new AssertionError("no row for " + node);
	}

	/** Enter must not delete: the question opens on Cancel. */
	@Test
	public void theQuestionBeforeDeletingSaysWhatItsButtonsDo() throws Exception {
		open(1280);
		on(() -> {
			JOptionPane question = editor.question("Delete <html><b>x?", "Delete");
			assertEquals(Arrays.asList("Delete", "Cancel"), Arrays.asList(question.getOptions()));
			assertEquals("Cancel", question.getInitialValue());
			assertNull("a name is text", ((JComponent) question.getMessage())
					.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
		});
	}

	@Test
	public void theMenuAddsAndDeletes() throws Exception {
		open(1280);
		MFrag zone = mfrag("Zone_MFrag");
		on(() -> selectRow("Zone_MFrag"));
		on(() -> assertSame(zone, editor.getController().getCurrentMFrag()));
		MFrag danger = mfrag("DangerToSelf_MFrag");
		on(() -> choose(danger, "menuAddResident"));
		on(() -> {
			assertSame(danger, editor.getController().getCurrentMFrag());
			assertEquals(2, danger.getResidentNodeList().size());
			Node added = danger.getResidentNodeList().get(1);
			assertEquals(Collections.singletonList(added), editor.getController().getSelectedNodes());
			assertEquals(Part.label(added, new Words(Locale.ENGLISH)), selectedRow());
			for (Node node : danger.getNodes()) {
				assertTrue(node + " is above it",
						node == added || node.getPosition().getY() + node.getHeight() <= added.getPosition().getY());
			}
		});
		int inputs = danger.getInputNodeList().size(), contexts = danger.getContextNodeList().size();
		on(() -> choose(danger, "menuAddInput"));
		on(() -> choose(danger, "menuAddContext"));
		on(() -> {
			assertEquals(inputs + 1, danger.getInputNodeList().size());
			assertEquals(contexts + 1, danger.getContextNodeList().size());
		});
		on(() -> choose(danger.getResidentNodeList().get(1), "menuDelete"));
		on(() -> {
			assertEquals(1, danger.getResidentNodeList().size());
			assertEquals("DangerToSelf_MFrag", selectedRow());
		});
		on(() -> choose(starTrek, "menuAddMFrag"));
		on(() -> {
			assertEquals(9, starTrek.getDomainMFragList().size());
			assertEquals(starTrek.getDomainMFragList().get(8).getName(), selectedRow());
		});
	}

	@Test
	public void deletingAnMFragAsksFirstAndLeavesNothingBehind() throws Exception {
		open(1280);
		MFrag starship = mfrag("Starship_MFrag");
		ResidentNode species = null;
		for (ResidentNode node : starship.getResidentNodeList()) {
			species = node.getName().equals("OperatorSpecies") ? node : species;
		}
		assertNotNull(species);
		InputNode[] copy = new InputNode[1];
		for (InputNode input : mfrag("DangerToSelf_MFrag").getInputNodeList()) {
			copy[0] = input.getInputInstanceOf() == species ? input : copy[0];
		}
		assertNotNull(copy[0]);
		List<String> asked = new ArrayList<>();
		on(() -> {
			editor.setConfirm(question -> !asked.add(question));
			choose(starship, "menuDelete");
			assertEquals(1, asked.size());
			assertTrue(asked.get(0), asked.get(0).contains("Starship_MFrag"));
			assertTrue("the input nodes that stay (#3384): " + asked.get(0), asked.get(0).contains(
					"- " + copy[0].getName() + " in DangerToSelf_MFrag: OperatorSpecies"));
			assertEquals("the answer was no", 8, starTrek.getDomainMFragList().size());
			editor.setConfirm(question -> true);
			choose(starship, "menuDelete");
		});
		on(() -> {
			assertEquals(7, starTrek.getDomainMFragList().size());
			assertFalse(rows().toString(), rows().contains("Starship_MFrag"));
			assertNull("the copy has nothing to copy now", copy[0].getInputInstanceOf());
			assertEquals(" ", copy[0].getLabel());
			assertFalse("its nodes' names are free", starTrek.getNamesUsed().contains("OperatorSpecies"));
			assertFalse(starTrek.getNamesUsed().contains("Starship_MFrag"));
		});
	}

	/** The Delete key on a variable that is an argument: the formulas of other MFrags lose it, so it asks (#3323). */
	@Test
	public void deletingAnArgumentThatOtherMFragsUseAsksFirst() throws Exception {
		open(1280);
		MFrag data = mfrag("StarshipData_MFrag");
		ResidentNode zone = starTrek.getDomainResidentNode("StarshipZone");
		unbbayes.prs.mebn.OrdinaryVariable ship = zone.getOrdinaryVariableList().get(0);
		List<String> asked = new ArrayList<>();
		on(() -> {
			editor.setConfirm(question -> !asked.add(question));
			editor.getController().getModelController().getModel().setCurrentMFrag(data);
			editor.getCanvas().resetGraph();
			editor.getCanvas().getNodeUShape(ship).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.getCanvas().DeleteSelectedShape();
			assertEquals(asked.toString(), 1, asked.size());
			assertTrue(asked.get(0), asked.get(0).contains("StarshipExistence_MFrag: ( StarshipZone(st) = z )"));
			assertEquals(1, zone.getOrdinaryVariableList().size());
			editor.setConfirm(question -> true);
			editor.getCanvas().DeleteSelectedShape();
			assertTrue(zone.getOrdinaryVariableList().isEmpty());
			assertTrue(mfrag("StarshipExistence_MFrag").getContextNodeList().stream()
					.anyMatch(context -> context.getLabel().equals("( StarshipZone() = z )")));
		});
	}

	/** Side bar and canvas: a no deletes nothing, and the question names the formulas that would be left without the node (#3245). */
	@Test
	public void deletingANodeThatAFormulaNamesAsksFirst() throws Exception {
		open(1280);
		MFrag data = mfrag("StarshipData_MFrag");
		ResidentNode zone = starTrek.getDomainResidentNode("StarshipZone");
		List<String> asked = new ArrayList<>();
		on(() -> {
			editor.setConfirm(question -> !asked.add(question));
			choose(zone, "menuDelete");
			assertEquals(asked.toString(), 1, asked.size());
			assertTrue(asked.get(0), asked.get(0).contains("StarshipZone") && asked.get(0).contains("Starship_MFrag"));
			choose(data, "menuDelete");
			assertEquals("one question for the MFrag, with the formulas in it", 2, asked.size());
			assertTrue(asked.get(1), asked.get(1).contains("StarshipData_MFrag and all its nodes")
					&& asked.get(1).contains("StarshipZone"));
			assertEquals("a line is a label", asked.get(1).split("\n").length,
					((JComponent) editor.question(asked.get(1), "Delete").getMessage()).getComponentCount());
			editor.getController().getModelController().getModel().setCurrentMFrag(data);
			editor.getCanvas().resetGraph();
			editor.getCanvas().getNodeUShape(zone).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.getCanvas().DeleteSelectedShape();
			assertEquals("the Delete key asks too", 3, asked.size());
			assertTrue(data.getResidentNodeList().contains(zone));
			assertNotNull("its shape stays", editor.getCanvas().getNodeUShape(zone));
			editor.setConfirm(question -> true);
			editor.getCanvas().DeleteSelectedShape();
			assertFalse(data.getResidentNodeList().contains(zone));
			assertNull(editor.getCanvas().getNodeUShape(zone));
		});
	}

	/** A table and observations can't be brought back, so every way of deleting asks, and names them (#4769). */
	@Test
	public void deletingANodeWithATableOrObservationsAsksFirst() throws Exception {
		open(1280);
		MFrag data = mfrag("StarshipData_MFrag");
		List<String> asked = new ArrayList<>();
		on(() -> {
			editor.setConfirm(question -> !asked.add(question));
			editor.getController().getModelController().getModel().setCurrentMFrag(data);
			editor.getCanvas().resetGraph();
			ResidentNode drawn = (ResidentNode) editor.getController().insertResidentNode(100, 100);
			editor.getCanvas().update();
			editor.getCanvas().getNodeUShape(drawn).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.getCanvas().DeleteSelectedShape();
			assertEquals("a node just drawn goes without a question: " + asked, 0, asked.size());
			assertFalse(data.getResidentNodeList().contains(drawn));

			ResidentNode species = starTrek.getDomainResidentNode("OperatorSpecies");
			String name = Part.label(species, new Words(Locale.ENGLISH));
			species.setTableFunction("[ Cardassian = 1 ]");
			species.addRandomVariableFinding(new RandomVariableFinding(species,
					new ObjectEntityInstance[0], species.getPossibleValueLinkList().get(0).getState(), starTrek));
			editor.getController().getModelController().getModel().setCurrentMFrag(species.getMFrag());
			editor.getCanvas().resetGraph();
			editor.getCanvas().getNodeUShape(species).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.getCanvas().DeleteSelectedShape();
			assertEquals(1, asked.size());
			String question = asked.get(0);
			assertTrue(question, question.startsWith("Delete " + name + "?\nYou lose:\n- " + name
					+ ": its probability table and 1 observation\n"));
			assertTrue(question, question.contains("These tables use what you delete, and will have a problem until you correct them: "
					+ "DangerToSelf, CloakMode, StarshipClass."));
			assertTrue(question, question.contains("Undo brings everything back."));
			editor.getCanvas().cutSelection();
			assertEquals("Cut keeps the table, which Paste brings back", question.replace("its probability table and ", ""),
					asked.get(1));
			choose(species, "menuDelete");
			assertEquals("and the tree", question, asked.get(2));
			choose(species.getMFrag(), "menuDelete");
			assertTrue("one question for the MFrag: " + asked.get(3), asked.get(3).contains("all its nodes")
					&& asked.get(3).contains("its probability table and 1 observation"));
			assertTrue("nothing changes on Cancel", species.getMFrag().getResidentNodeList().contains(species)
					&& species.getRandomVariableFindingList().size() == 1);
			MFrag shown = editor.getController().getModelController().getModel().getCurrentMFrag();
			ResidentNode written = (ResidentNode) editor.getController().insertResidentNode(200, 100);
			written.setTableFunction("[ true = 1 ]");
			editor.getCanvas().update();
			editor.getCanvas().setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(written).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.getCanvas().cutSelection();
			assertEquals("Paste brings the table back, so there is nothing to ask: " + asked, 4, asked.size());
			assertFalse(shown.getResidentNodeList().contains(written));
			editor.getCanvas().setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(species).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			editor.setConfirm(q -> true);
			editor.getCanvas().DeleteSelectedShape();
			assertFalse(species.getMFrag().getResidentNodeList().contains(species));

			editor.setConfirm(q -> !asked.add(q));
			MFrag open = editor.getController().getModelController().getModel().getCurrentMFrag();
			ResidentNode typed = (ResidentNode) editor.getController().insertResidentNode(300, 100);
			editor.getCanvas().update();
			editor.openTable(typed);
			editor.getDock().getTable().getScript().setText("[ true = 1 ]");
			editor.getCanvas().setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(typed).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
			int before = asked.size();
			editor.getCanvas().DeleteSelectedShape();
			editor.getCanvas().cutSelection();
			assertEquals("text that isn't applied is lost by both: " + asked, before + 2, asked.size());
			assertTrue(asked.get(before), asked.get(before).contains("its probability table"));
			assertTrue(open.getResidentNodeList().contains(typed));
			editor.setConfirm(q -> true);
			editor.getCanvas().DeleteSelectedShape();
			assertFalse(open.getResidentNodeList().contains(typed));
		});
	}

	@Test
	public void theModelAnMFragAndAResidentNodeAreRenamedInTheTree() throws Exception {
		open(1280);
		MFrag zone = mfrag("Zone_MFrag");
		ResidentNode danger = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		on(() -> assertTrue(rename(starTrek, "Voyager")));
		on(() -> assertTrue(rename(zone, "Region")));
		on(() -> selectRow("DangerToSelf_MFrag"));
		on(() -> editor.getModelTree().getTree().expandRow(rows().indexOf("DangerToSelf_MFrag")));
		on(() -> selectRow("DangerToSelf(s, t)"));
		on(() -> assertTrue(rename(danger, "Risk")));
		on(() -> {
			assertEquals("Voyager", starTrek.getName());
			assertEquals("Voyager", rows().get(0));
			assertEquals("Region", zone.getName());
			assertTrue(rows().toString(), rows().contains("Region"));
			assertEquals("Risk(s, t)", selectedRow());
			assertEquals("the node is still selected", Collections.singletonList(danger),
					editor.getController().getSelectedNodes());
			assertEquals(UShape.STATE_SELECTED, editor.getCanvas().getNodeUShape(danger).getState());
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().contains("Risk"));
		});
	}

	@Test
	public void aNameThatCanNotBeUsedKeepsTheFieldOpenAndSaysWhy() throws Exception {
		open(1280);
		MFrag zone = mfrag("Zone_MFrag");
		on(() -> {
			for (String wrong : Arrays.asList("", "two words", "regi\u00e3o", "1abc", "9", "SRData_MFrag")) {
				editor.getStatus().setText("");
				assertFalse(wrong, rename(zone, wrong));
				assertFalse(wrong, editor.getStatus().getText().isEmpty());
			}
			JComponent field = (JComponent) ((DefaultCellEditor) editor.getModelTree().getTree().getCellEditor()).getComponent();
			assertEquals("the outline can be seen, with the focus and without",
					Collections.singleton(CanvasPalette.current().warning()),
					new HashSet<>(Arrays.asList((Color[]) field.getClientProperty("JComponent.outline"))));
			editor.getModelTree().getTree().cancelEditing();
			assertEquals("the reason goes too", "Ready.", editor.getStatus().getText());
			assertEquals("Zone_MFrag", zone.getName());
			assertTrue("its own name is no problem", rename(zone, "Zone_MFrag"));
			ResidentNode danger = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
			for (Object element : Arrays.asList(starTrek, zone, danger)) {
				assertFalse(rename(element, "1abc"));
				assertEquals("A name can't start with a digit.", editor.getStatus().getText());
				editor.getModelTree().getTree().cancelEditing();
			}
		});
	}

	/** What the names that are allowed are for: the model is saved, and opens again. */
	@Test
	public void aModelWithNewNamesOpensAgain() throws Exception {
		open(1280);
		ResidentNode danger = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		MFrag zone = mfrag("Zone_MFrag");
		on(() -> assertTrue(rename(starTrek, "_Voyager1")));
		on(() -> assertTrue(rename(zone, "_Region1")));
		on(() -> assertTrue(rename(danger, "_risk1")));
		// a Mac's temporary folder is behind a link, and a model saved through a link can't be opened
		File file = new File(folder.getRoot().getCanonicalFile(), "renamed.ubf");
		new UbfIO().saveMebn(file, starTrek);
		MultiEntityBayesianNetwork again = new UbfIO().loadMebn(file);
		assertEquals("_Voyager1", again.getName());
		assertNotNull(again.getMFragByName("_Region1"));
		assertNotNull(again.getDomainResidentNode("_risk1"));
	}

	/** New rows end the edit, and used to give the name to the node that was just deleted. */
	@Test
	public void aNodeThatIsGoneIsNotRenamed() throws Exception {
		open(1280);
		ResidentNode danger = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		on(() -> selectRow("DangerToSelf_MFrag"));
		on(() -> {
			JTree tree = editor.getModelTree().getTree();
			editor.getModelTree().rename(danger);
			((JTextField) ((DefaultCellEditor) tree.getCellEditor()).getComponent()).setText("Changed");
			editor.getController().deleteSelected(danger);
		});
		on(() -> {
			assertFalse(editor.getModelTree().getTree().isEditing());
			assertEquals("DangerToSelf", danger.getName());
			assertFalse("the name is free", starTrek.getNamesUsed().contains("Changed"));
			// an edit of something that is still there ends as before: the name is taken over
			editor.getModelTree().rename(starTrek);
			((JTextField) ((DefaultCellEditor) editor.getModelTree().getTree().getCellEditor()).getComponent()).setText("Voyager");
			editor.getController().deleteSelected(mfrag("DangerToSelf_MFrag").getInputNodeList().get(0));
		});
		on(() -> assertEquals("Voyager", starTrek.getName()));
	}

	@Test
	public void aDoubleClickRenamesAndAClickDoesNot() throws Exception {
		open(1280);
		on(() -> {
			JTree tree = editor.getModelTree().getTree();
			for (int clicks = 1; clicks <= 2; clicks++) {
				MouseEvent click = new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, 5, 5,
						clicks, false, MouseEvent.BUTTON1);
				assertEquals(clicks == 2, tree.getCellEditor().isCellEditable(click));
			}
			tree.setSelectionRow(0);
			Object f2 = tree.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke("F2"));
			tree.getActionMap().get(f2).actionPerformed(new ActionEvent(tree, ActionEvent.ACTION_PERFORMED, "F2"));
			assertTrue(tree.isEditing());
			tree.cancelEditing();
			assertEquals("a double-click doesn't open or close the row too", 0, tree.getToggleClickCount());
			MFrag danger = mfrag("DangerToSelf_MFrag");
			assertFalse(ModelTree.canRename(danger.getInputNodeList().get(0)));
			assertFalse(ModelTree.canRename(danger.getContextNodeList().get(0)));
		});
	}

	/** A wide window shows every node of an MFrag and needs no bar; a small one starts at the nodes' top left corner. */
	@Test
	public void anMFragOpensAtItsNodes() throws Exception {
		open(1280);
		for (MFrag mfrag : starTrek.getDomainMFragList()) {
			on(() -> editor.getModelTree().getCommands().open(mfrag));
			on(() -> {
				Rectangle nodes = editor.getCanvas().getContentBounds();
				Rectangle seen = editor.getCanvas().getVisibleRect();
				JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, editor.getCanvas());
				assertEquals(mfrag.getName(), seen.width < nodes.x + nodes.width, pane.getHorizontalScrollBar().isVisible());
				assertTrue(mfrag.getName() + ": " + seen + nodes, nodes.x >= seen.x && nodes.y >= seen.y);
				assertTrue("no empty place first", seen.x == 0 || seen.contains(nodes.x, nodes.y));
				assertEquals("all of them if they fit", nodes.width <= seen.width && nodes.height <= seen.height,
						seen.contains(nodes));
			});
		}
		// nodes far away from the corner
		MFrag far = starTrek.getMFragByName("DangerToSelf_MFrag");
		on(() -> {
			for (Node node : far.getNodes()) {
				node.setPosition(node.getPosition().x + 3000, node.getPosition().y + 2000);
			}
			show(new MEBNEditor(starTrek, null, Locale.ENGLISH), 1280);
			editor.getModelTree().getCommands().open(far);
		});
		on(() -> {
			Rectangle nodes = editor.getCanvas().getContentBounds();
			assertTrue("they are far away", nodes.x > 2000);
			assertTrue(editor.getCanvas().getVisibleRect() + " " + nodes,
					editor.getCanvas().getVisibleRect().contains(nodes.x, nodes.y));
		});
	}

	/** A name that is too long is cut at its end, with all of it in its tooltip, and the side bar never slides sideways. */
	@Test
	public void aLongNameInTheTreeIsCutAtItsEnd() throws Exception {
		open(1280);
		String name = "An_MFrag_whose_name_is_much_longer_than_the_side_bar_is_wide";
		MFrag mfrag = starTrek.getDomainMFragList().get(0);
		on(() -> assertNull(editor.getModelTree().getCommands().rename(mfrag, name)));
		on(() -> {
			JTree tree = editor.getModelTree().getTree();
			assertEquals("as wide as the side bar", tree.getParent().getWidth(), tree.getWidth());
			int row = 0;
			while (((DefaultMutableTreeNode) tree.getPathForRow(row).getLastPathComponent()).getUserObject() != mfrag) {
				row++;
			}
			Rectangle place = tree.getRowBounds(row);
			assertTrue("it is longer", place.x + place.width > tree.getWidth());
			assertEquals(name, tree.getToolTipText(new MouseEvent(tree, MouseEvent.MOUSE_MOVED, 0, 0, place.x + 5, place.y + 5, 0, false)));
			Component shown = tree.getCellRenderer().getTreeCellRendererComponent(tree, tree.getPathForRow(row).getLastPathComponent(),
					false, false, false, row, false);
			shown.setBounds(place);
			assertEquals("the row ends where the tree does", tree.getWidth(), shown.getX() + shown.getWidth());
			Rectangle other = tree.getRowBounds(row + 1);
			assertNull("a name that fits", tree.getToolTipText(
					new MouseEvent(tree, MouseEvent.MOUSE_MOVED, 0, 0, other.x + 5, other.y + 5, 0, false)));
			tree.startEditingAtPath(tree.getPathForRow(row));
			Component field = find(tree, "rename");
			assertEquals("so does its field", tree.getWidth(), field.getX() + field.getWidth());
			tree.cancelEditing();
		});
	}

	@Test
	public void moreOpensTheOptionsForThisModel() throws Exception {
		open(1280);
		on(() -> assertEquals(Arrays.asList("savePicture", "options"), names(editor.moreMenu())));
		OptionsWindow[] options = new OptionsWindow[1];
		on(() -> {
			options[0] = editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins());
			options[0].setFocusableWindowState(false);
			options[0].setModal(false); // or this step would wait for a person
			((AbstractButton) find(editor.moreMenu(), "options")).doClick();
		});
		on(() -> {
			assertTrue(options[0].isShowing());
			assertSame("the plug-ins are the same, so it is the same window", options[0],
					editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins()));
			options[0].dispose();
			// what is chosen there is the new editor's
			LaskeySSBNGenerator chosen = new LaskeySSBNGenerator(new LaskeyAlgorithmParameters());
			editor.getClassicViews().controller().setSSBNGenerator(chosen);
			assertSame(chosen, editor.getController().getModelController().getSSBNGenerator());
		});
	}

	@Test
	public void aNameIsNeverDrawnAsHtml() throws Exception {
		open(1280);
		on(() -> {
			javax.swing.JToolTip tip = editor.getModelTree().getTree().createToolTip();
			tip.setTipText("<html><img src='file:/x.png'>long");
			assertNull(tip.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
		});
	}

	@Test
	public void aNodeSelectedOnTheCanvasIsSelectedInTheTree() throws Exception {
		open(1280);
		on(() -> selectRow("DangerToSelf_MFrag"));
		Node node = mfrag("DangerToSelf_MFrag").getContextNodeList().get(0);
		on(() -> {
			editor.getCanvas().getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
			editor.getCanvas().onSelectionChanged();
		});
		on(() -> {
			assertEquals(Part.label(node, new Words(Locale.ENGLISH)), selectedRow());
			assertEquals("Context node", editor.getInspector().getTitle());
		});
		// a variable has no row of its own: its MFrag is selected
		on(() -> {
			editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(mfrag("DangerToSelf_MFrag").getOrdinaryVariableList().get(0))
					.setState(UShape.STATE_SELECTED, null);
			editor.getCanvas().onSelectionChanged();
		});
		on(() -> {
			assertEquals("DangerToSelf_MFrag", selectedRow());
			assertEquals("Variable", editor.getInspector().getTitle());
		});
	}

	@Test
	public void aNodeDeletedOnTheCanvasLeavesTheTree() throws Exception {
		open(1280);
		on(() -> editor.getModelTree().getTree().expandRow(rows().indexOf("DangerToSelf_MFrag")));
		on(() -> selectRow("IsOwnStarship(s)"));
		on(() -> {
			Node node = editor.getController().getSelectedNode();
			editor.getCanvas().onShapeDeleted(editor.getCanvas().getNodeUShape(node));
		});
		on(() -> {
			assertFalse(rows().toString(), rows().contains("IsOwnStarship(s)"));
			assertTrue("the MFrag stays open", rows().contains("DangerToSelf(s, t)"));
			assertEquals("DangerToSelf_MFrag", selectedRow());
			assertEquals("MFrag", editor.getInspector().getTitle());
		});
	}

	@Test
	public void theFilterFindsNodesAndPutsTheTreeBack() throws Exception {
		open(1280);
		List<String> before = new ArrayList<>();
		on(() -> selectRow("Zone_MFrag"));
		on(() -> before.addAll(rows()));
		on(() -> editor.getModelTree().getFilter().setText("dangertoself("));
		on(() -> assertEquals(Arrays.asList(starTrek.getName(), "DangerToSelf_MFrag", "DangerToSelf(s, t)"), rows()));
		on(() -> editor.getModelTree().getFilter().setText("no such name"));
		on(() -> assertEquals(Collections.singletonList(starTrek.getName()), rows()));
		on(() -> assertTrue(((JTextComponent) find(editor, "filterNothing")).getText().contains("no such name")));
		on(() -> assertNull(selectedRow()));
		on(() -> editor.getModelTree().getFilter().setText(""));
		on(() -> assertEquals(before, rows()));
		on(() -> assertEquals("Zone_MFrag", selectedRow()));
	}

	@Test
	public void theInspectorComesBackOnTheNextSelectionOnlyWhenThereIsRoom() throws Exception {
		open(1280);
		on(() -> editor.getColumns().setPanelOpen(false));
		on(() -> selectRow("Zone_MFrag"));
		on(() -> assertTrue(editor.getColumns().isPanelOpen()));
		open(900);
		on(() -> assertFalse(editor.getColumns().isPanelOpen()));
		on(() -> selectRow("Zone_MFrag"));
		on(() -> assertFalse("it would cover the canvas", editor.getColumns().isPanelOpen()));
	}

	@Test
	public void anEmptyModelOffersTheFirstMFrag() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		starTrek = new MultiEntityBayesianNetwork("New");
		on(() -> show(new MEBNEditor(starTrek, null, Locale.ENGLISH), 1280));
		on(() -> {
			assertTrue(find(editor, "emptyModel").isVisible());
			assertFalse("nothing to filter", find(editor, "modelFilter").isVisible());
			assertFalse("nothing can show the examples", find(editor, "openExample").isVisible());
			((AbstractButton) find(editor, "addFirstMFrag")).doClick();
		});
		on(() -> {
			assertFalse(find(editor, "emptyModel").isVisible());
			assertEquals(1, starTrek.getDomainMFragList().size());
			assertEquals(starTrek.getDomainMFragList().get(0).getName(), selectedRow());
		});
	}

	@Test
	public void aWindowOpensAFile() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		on(() -> {
			MEBNEditorWindow window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(STAR_TREK);
			assertEquals(8, window.getEditor().getModel().getDomainMFragList().size());
			assertTrue(window.getTitle(), window.getTitle().endsWith("StarTrek.ubf"));
			assertSame(window.getEditor().getModel(), window.getPersistingGraph());
			// the first MFrag's nodes were too close, which the user has to know; the title has the file's name
			assertEquals(new Words().get("nodesMovedApart"), window.getEditor().getStatus().getText());
			window.dispose();
		});
	}

	/** Tests, pictures and screen readers find each control, in any language. */
	@Test
	public void everyControlHasANameAndWords() throws Exception {
		open(1280);
		on(() -> {
			for (String name : Arrays.asList("editorHeader", "viewModel", "viewMap", "viewBeliefs", "knowledgeBase", "more",
					"ask", "tabModel", "tabVariables", "tabEntities", "tabEvidence", "modelFilter", "modelTree",
					"mfragCanvas", "inspector", "closePanel", "statusLine")) {
				assertNotNull(name, find(editor, name));
			}
			checkButtons(editor);
			assertNull(find(editor, "no such control"));
		});
	}

	private static void checkButtons(Container parent) {
		for (Component child : parent.getComponents()) {
			// a hidden one, such as the status line's action while there is nothing to offer, has no words yet
			if (child instanceof AbstractButton && child.isVisible() && !child.getClass().getName().startsWith("com.formdev")
					&& !child.getClass().getName().startsWith("com.apple.laf") // the arrow of a combo box on macOS
					&& !child.getClass().getName().startsWith("javax.swing.plaf")) {
				String words = child.getAccessibleContext().getAccessibleName();
				assertTrue(child.getName() + " has no words", words != null && !words.trim().isEmpty());
				assertNotNull(words + " has no name", child.getName());
			}
			if (child instanceof Container) {
				checkButtons((Container) child);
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

	@Test
	public void aConditionIsShownWithoutParenthesesItDoesNotNeed() {
		assertEquals("\u00ac (s = st)", Part.tidy("( \u00ac ( s = st ) )"));
		assertEquals("(a = b) \u2227 (c = d)", Part.tidy("( ( a = b ) \u2227 ( c = d ) )"));
		assertEquals("(a = b) \u2227 (c = d)", Part.tidy("(a = b) \u2227 (c = d)"));
		assertEquals("IsOwnStarship(s)", Part.tidy("IsOwnStarship(s)"));
		assertEquals("(s", Part.tidy("(s"));
		assertEquals("", Part.tidy("( )"));
	}

	@Test
	public void bothLanguagesHaveTheSameWords() {
		assertEquals(keys(new Resources()), keys(new Resources_pt()));
	}

	private static Set<String> keys(ResourceBundle words) {
		return new HashSet<>(Collections.list(words.getKeys()));
	}
}
