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
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.gui.mebn.editor.resources.Resources;
import unbbayes.gui.mebn.editor.resources.Resources_pt;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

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
			assertTrue(window.getEditor().getStatus().getText().contains("StarTrek.ubf"));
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
			if (child instanceof AbstractButton && !child.getClass().getName().startsWith("com.formdev")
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
