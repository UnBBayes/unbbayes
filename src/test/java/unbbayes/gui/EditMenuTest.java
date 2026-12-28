package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ResourceBundle;

import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.gui.EditMenu.Command;
import unbbayes.gui.EditMenu.Target;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.clipboard.InternalClipboard;

/**
 * Unit tests for {@link EditMenu}: where each command goes and what it does on the canvas.
 * Real key presses and the macOS menu bar are checked separately (screenshots and an
 * end-to-end run, see the pull request).
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class EditMenuTest {

	private NetworkWindow window;
	private ProbabilisticNetwork net;

	@BeforeClass
	public static void useFlatLaf() {
		// FlatLaf maps text-field shortcuts to ⌘ on macOS and Ctrl elsewhere, like Shortcuts
		FlatLightLaf.setup();
	}

	@Before
	public void loadNetwork() throws Throwable {
		// build the window on the EDT and let its layout finish before the test (#64)
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
				net = (ProbabilisticNetwork) new NetIO().load(input);
				window = new NetworkWindow(net);
				window.getGraphPane().update();
				InternalClipboard.getInstance().putToClipboard(null);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void closeWindow() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	private EditMenu menu(final JInternalFrame selected) {
		ResourceBundle resource = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources");
		return new EditMenu(resource, new EditMenu.WindowSupplier() {
			public JInternalFrame getSelectedWindow() {
				return selected;
			}
		});
	}

	@Test
	public void menuHasAllItemsWithStandardShortcuts() {
		EditMenu menu = menu(null);
		for (Command command : Command.values()) {
			assertNotNull(command.name(), menu.getItem(command));
		}
		assertEquals(Command.COPY.getAccelerator(), menu.getItem(Command.COPY).getAccelerator());
		assertEquals(null, menu.getItem(Command.DELETE).getAccelerator());
	}

	/**
	 * Undo/Redo (#12): enabled only when the canvas has something to undo or redo while the
	 * menu is open, labelled with the edit, and they act on the canvas.
	 */
	@Test
	public void undoAndRedoFollowTheCanvasHistory() {
		EditMenu menu = menu(window);
		menu.refreshEnabledState();
		assertFalse("nothing to undo yet", menu.getItem(Command.UNDO).isEnabled());
		assertFalse(menu.getItem(Command.REDO).isEnabled());
		assertTrue(menu.getItem(Command.PASTE).isEnabled());

		int before = net.getNodeCount();
		GraphPane pane = window.getGraphPane();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		EditMenu.performOnCanvas(Command.DELETE, pane);
		assertEquals(before - 1, net.getNodeCount());

		menu.refreshEnabledState();
		assertTrue(menu.getItem(Command.UNDO).isEnabled());
		assertTrue(menu.getItem(Command.UNDO).getText(),
				menu.getItem(Command.UNDO).getText().length() > menu.getItem(Command.DELETE).getText().length());
		assertEquals(Target.CANVAS, EditMenu.resolveTarget(Command.UNDO, null, window));

		EditMenu.performOnCanvas(Command.UNDO, pane);
		assertEquals(before, net.getNodeCount());
		menu.refreshEnabledState();
		assertTrue(menu.getItem(Command.REDO).isEnabled());
		EditMenu.performOnCanvas(Command.REDO, pane);
		assertEquals(before - 1, net.getNodeCount());
	}

	/** When the menu closes, every item is enabled again with its plain label. */
	@Test
	public void closingTheMenuRestoresPlainLabels() {
		EditMenu menu = menu(window);
		String plain = menu.getItem(Command.UNDO).getText();
		GraphPane pane = window.getGraphPane();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		pane.deleteSelection();
		menu.refreshEnabledState();
		menu.enableAllAvailable();
		assertEquals(plain, menu.getItem(Command.UNDO).getText());
		for (Command command : Command.values()) {
			assertTrue(command.name(), menu.getItem(command).isEnabled());
		}
	}

	/** ⌘Z / ⇧⌘Z on the canvas undo and redo, and are consumed so the menu does not repeat them. */
	@Test
	public void canvasKeysUndoAndRedo() {
		GraphPane pane = window.getGraphPane();
		int before = net.getNodeCount();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		pane.deleteSelection();
		int mask = unbbayes.gui.util.Shortcuts.menuMask();
		java.awt.event.KeyEvent undo = new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L,
				mask, java.awt.event.KeyEvent.VK_Z, 'z');
		pane.new CopyPasteKeyManager().keyPressed(undo);
		assertTrue(undo.isConsumed());
		assertEquals(before, net.getNodeCount());
		java.awt.event.KeyEvent redo = new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L,
				mask | java.awt.event.InputEvent.SHIFT_DOWN_MASK, java.awt.event.KeyEvent.VK_Z, 'Z');
		pane.new CopyPasteKeyManager().keyPressed(redo);
		assertEquals(before - 1, net.getNodeCount());
	}

	@Test
	public void canvasIsTargetWhenNothingElseHasFocus() {
		assertEquals(Target.CANVAS, EditMenu.resolveTarget(Command.COPY, null, window));
		assertEquals(Target.CANVAS, EditMenu.resolveTarget(Command.DELETE, new JPanel(), window));
	}

	@Test
	public void textFieldHandlesItsOwnCopyPasteAndDelete() {
		JTextField field = new JTextField("node name");
		assertEquals(Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(Command.COPY, field, window));
		assertEquals(Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(Command.PASTE, field, window));
		assertEquals(Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(Command.DELETE, field, window));
	}

	@Test
	public void canvasFocusDoesNotCountAsTextComponent() {
		// GraphPane has its own key listener, but Edit commands must reach its methods
		assertEquals(Target.CANVAS, EditMenu.resolveTarget(Command.PASTE, window.getGraphPane(), window));
	}

	@Test
	public void noTargetWithoutNetworkWindow() {
		assertEquals(Target.NONE, EditMenu.resolveTarget(Command.COPY, null, null));
		assertEquals(Target.NONE, EditMenu.resolveTarget(Command.COPY, null, new JInternalFrame()));
		assertEquals(Target.NONE, EditMenu.resolveTarget(Command.UNDO, null, window));
	}

	@Test
	public void selectAllCopyPasteOnCanvasDuplicatesNetwork() {
		int before = net.getNodeCount();
		EditMenu.performOnCanvas(Command.SELECT_ALL, window.getGraphPane());
		EditMenu.performOnCanvas(Command.COPY, window.getGraphPane());
		EditMenu.performOnCanvas(Command.PASTE, window.getGraphPane());
		assertEquals(2 * before, net.getNodeCount());
	}

	@Test
	public void deleteOnCanvasRemovesSelection() {
		int before = net.getNodeCount();
		window.getGraphPane().getNodeUShape(net.getNodes().get(0))
				.setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		EditMenu.performOnCanvas(Command.DELETE, window.getGraphPane());
		assertEquals(before - 1, net.getNodeCount());
	}

	@Test
	public void portugueseLabelsExist() {
		ResourceBundle pt = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources",
				new java.util.Locale("pt"));
		assertEquals("Editar", pt.getString("editMenu"));
		assertEquals("Colar", pt.getString("pasteItem"));
	}

	@Test
	public void menuSkipsACommandTheCanvasJustRanFromTheKeyboard() {
		GraphPane canvas = window.getGraphPane();
		long t = 1000000000L;
		canvas.recordKeyboardCommand(java.awt.event.KeyEvent.VK_V, t);
		// same key press arriving through the menu 10 ms later: skip
		assertTrue(EditMenu.isDuplicateOfKeyboardShortcut(Command.PASTE, canvas, t + 10000000L));
		// a different command is not a duplicate
		assertFalse(EditMenu.isDuplicateOfKeyboardShortcut(Command.COPY, canvas, t + 10000000L));
		// a menu click a second later is a new command
		assertFalse(EditMenu.isDuplicateOfKeyboardShortcut(Command.PASTE, canvas, t + 1000000000L));
		// Delete has no shortcut, so it is never a duplicate
		assertFalse(EditMenu.isDuplicateOfKeyboardShortcut(Command.DELETE, canvas, t));
	}

	@Test
	public void canvasShortcutIsRecorded() {
		GraphPane canvas = window.getGraphPane();
		java.awt.event.KeyEvent paste = new java.awt.event.KeyEvent(canvas, java.awt.event.KeyEvent.KEY_PRESSED, 0L,
				unbbayes.gui.util.Shortcuts.menuMask(), java.awt.event.KeyEvent.VK_V, java.awt.event.KeyEvent.CHAR_UNDEFINED);
		canvas.new CopyPasteKeyManager().keyPressed(paste);
		assertTrue(canvas.wasJustHandledByKeyboard(java.awt.event.KeyEvent.VK_V, System.nanoTime()));
	}

	/**
	 * Selects every node after clearing the controller's selection, through
	 * {@code selectAll}, then checks that every node is highlighted on the canvas and that
	 * the controller was told, as mouse selection does (#92, CORE-26).
	 */
	private void assertSelectAllReachesController(Runnable selectAll) {
		GraphPane pane = window.getGraphPane();
		pane.getController().unselectAll();
		assertEquals(null, pane.getController().getSelectedNode());

		selectAll.run();

		for (unbbayes.prs.Node node : net.getNodes()) {
			assertEquals(node.getName(), unbbayes.draw.UShape.STATE_SELECTED,
					pane.getNodeUShape(node).getState());
		}
		unbbayes.prs.Node selected = pane.getController().getSelectedNode();
		assertNotNull("Select All must update the controller's selection", selected);
		assertTrue(net.getNodes().contains(selected));
		assertEquals(net.getNodeCount(), pane.getSelectedGroup().size());
	}

	/**
	 * Edit > Copy and the menu's enabled-state refresh only read the selection: the
	 * controller keeps the node it had (#95).
	 */
	@Test
	public void copyFromMenuDoesNotChangeControllerSelection() {
		GraphPane pane = window.getGraphPane();
		unbbayes.prs.Node asia = net.getNode("Asia");
		pane.getController().selectNode(asia);
		pane.getNodeUShape(net.getNode("Smoker")).setState(unbbayes.draw.UShape.STATE_SELECTED, null);

		EditMenu menu = menu(window);
		menu.refreshEnabledState();
		EditMenu.performOnCanvas(Command.COPY, pane);
		assertTrue(asia == pane.getController().getSelectedNode());
	}

	/** Edit > Select All updates the controller, not only the canvas (#92). */
	@Test
	public void selectAllFromMenuUpdatesController() {
		assertSelectAllReachesController(new Runnable() {
			public void run() {
				EditMenu.performOnCanvas(Command.SELECT_ALL, window.getGraphPane());
			}
		});
	}

	/** ⌘A / Ctrl+A on the canvas updates the controller, not only the canvas (#92). */
	@Test
	public void selectAllKeyOnCanvasUpdatesController() {
		assertSelectAllReachesController(new Runnable() {
			public void run() {
				GraphPane pane = window.getGraphPane();
				java.awt.event.KeyEvent selectAll = new java.awt.event.KeyEvent(pane,
						java.awt.event.KeyEvent.KEY_PRESSED, 0L, unbbayes.gui.util.Shortcuts.menuMask(),
						java.awt.event.KeyEvent.VK_A, java.awt.event.KeyEvent.CHAR_UNDEFINED);
				pane.new CopyPasteKeyManager().keyPressed(selectAll);
				assertTrue(selectAll.isConsumed());
			}
		});
	}

	/** The window of another editor: no {@link NetworkWindow}, and it says which canvas the menu edits (#3373). */
	private static class OtherWindow extends JInternalFrame implements EditableCanvasWindow {
		private static final long serialVersionUID = 1L;
		private GraphPane canvas;

		@Override
		public GraphPane getEditableCanvas() {
			return canvas;
		}
	}

	@Test
	public void everyCommandReachesTheCanvasOfAnotherEditorsWindow() {
		OtherWindow other = new OtherWindow();
		other.canvas = window.getGraphPane();
		EditMenu menu = menu(other);
		int nodes = net.getNodeCount();

		menu.perform(Command.SELECT_ALL);
		assertEquals(nodes, other.canvas.getSelectedGroup().size());
		menu.perform(Command.COPY);
		menu.perform(Command.PASTE);
		assertEquals(2 * nodes, net.getNodeCount());
		menu.perform(Command.UNDO);
		assertEquals(nodes, net.getNodeCount());
		menu.perform(Command.REDO);
		assertEquals(2 * nodes, net.getNodeCount());
		menu.perform(Command.SELECT_ALL);
		menu.perform(Command.CUT);
		assertEquals(0, net.getNodeCount());
		menu.perform(Command.UNDO);
		assertEquals(2 * nodes, net.getNodeCount());
		menu.perform(Command.SELECT_ALL);
		menu.perform(Command.DELETE);
		assertEquals(0, net.getNodeCount());

		menu.refreshEnabledState();
		assertEquals("Undo names the step", other.canvas.getUndoManager().getUndoPresentationName(),
				menu.getItem(Command.UNDO).getText());
	}

	/** Such as while a question runs: every item is off, and a shortcut does nothing. */
	@Test
	public void nothingHappensWhileAWindowHasNoCanvasToEdit() {
		OtherWindow other = new OtherWindow();
		EditMenu menu = menu(other);
		menu.refreshEnabledState();
		for (Command command : Command.values()) {
			assertFalse(command.name(), menu.getItem(command).isEnabled());
			assertEquals(Target.NONE, EditMenu.resolveTarget(command, null, other));
			menu.perform(command);
		}
		assertEquals("a text field keeps its own", Target.FOCUSED_COMPONENT,
				EditMenu.resolveTarget(Command.COPY, new JTextField(), other));
	}

	@Test
	public void aTextFieldInAnotherEditorsWindowComesBeforeItsCanvas() {
		OtherWindow other = new OtherWindow();
		other.canvas = window.getGraphPane();
		for (Command command : new Command[] {Command.CUT, Command.COPY, Command.PASTE, Command.DELETE, Command.SELECT_ALL}) {
			assertEquals(command.name(), Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(command, new JTextField(), other));
		}
	}

	@Test
	public void aCompiledNetworkHasNoCanvasToEdit() throws Exception {
		assertEquals(window.getGraphPane(), window.getEditableCanvas());
		NetworkWindow compiled = new NetworkWindow(net) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCompiled() {
				return true;
			}
		};
		assertEquals(null, compiled.getEditableCanvas());
		assertEquals(Target.NONE, EditMenu.resolveTarget(Command.PASTE, null, compiled));
		compiled.dispose();
	}
}
