package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JTextField;
import javax.swing.text.DefaultEditorKit;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.draw.UShape;
import unbbayes.gui.EditMenu.Command;
import unbbayes.gui.EditMenu.Target;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.gui.util.Shortcuts;

/**
 * No Edit command changes a network while it compiles (#4217): not from the menu, which the layer over the window doesn't cover,
 * and not with a shortcut on the canvas. When the compilation ends, or fails, they work again.
 */
public class EditWhileCompilingTest {

	private static final Command[] CHANGES = { Command.UNDO, Command.REDO, Command.CUT, Command.PASTE, Command.DELETE };

	/** Junction tree that waits for the test before it runs, and fails if the test wants it to. */
	private static class HeldAlgorithm extends JunctionTreeAlgorithm {
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);
		volatile boolean fails;

		@Override
		public void run() throws IllegalStateException {
			started.countDown();
			try {
				release.await(60, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			if (fails) {
				throw new IllegalStateException("the test wants this compilation to fail");
			}
			super.run();
		}
	}

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private GraphPane canvas;
	private EditMenu menu;
	private final HeldAlgorithm algorithm = new HeldAlgorithm();

	@Before
	public void openAsia() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(() -> {
			net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI()));
			window = new NetworkWindow(net);
			canvas = window.getGraphPane();
			canvas.update(); // draws the nodes
			canvas.setPasteWarningHandler(null);
			menu = new EditMenu(unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName()), () -> window);
			// one step to take back and one to do again: X is deleted, L's deletion was undone
			select("X");
			canvas.deleteSelection();
			select("L");
			canvas.copySelection();
			canvas.deleteSelection();
			canvas.undo();
			assertTrue(canvas.canUndo());
			assertTrue(canvas.canRedo());
			select("L");
		});
	}

	@After
	public void close() throws Throwable {
		algorithm.release.countDown();
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	@Test
	public void noCommandChangesTheNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			int nodes = net.getNodeCount();
			window.setCompiling(true);
			nothingChanges(nodes);
			assertEquals("copying only reads", Target.CANVAS, EditMenu.resolveTarget(Command.COPY, null, window));
			assertEquals("selecting only reads", Target.CANVAS, EditMenu.resolveTarget(Command.SELECT_ALL, null, window));
			window.setCompiling(false);
			allWorkAgain(nodes);
		});
	}

	@Test
	public void norWhileTheBeliefsAreUpdated() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			int nodes = net.getNodeCount();
			window.setUpdating(true);
			nothingChanges(nodes);
			window.setUpdating(false);
			allWorkAgain(nodes);
		});
	}

	@Test
	public void theyWorkAgainAfterACompilationThatFailed() throws Throwable {
		algorithm.fails = true;
		int nodes = net.getNodeCount();
		List<String> errors = new ArrayList<String>(); // a dialog would wait for a click, and keep the keyboard from later tests
		window.getNetworkController().getSENController().setErrorReporter((title, message) -> errors.add(message));
		Thread compilation = startCompilation();
		EdtTestSupport.runOnEdt(() -> nothingChanges(nodes));
		algorithm.release.countDown();
		compilation.join(60000);
		assertFalse("the compilation has ended", compilation.isAlive());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.singletonList("the test wants this compilation to fail"), errors);
			assertFalse(window.isCompiled());
			allWorkAgain(nodes);
		});
	}

	@Test
	public void theBeliefsBelongToTheNetworkThatShows() throws Throwable {
		int nodes = net.getNodeCount();
		Thread compilation = startCompilation();
		EdtTestSupport.runOnEdt(() -> nothingChanges(nodes));
		algorithm.release.countDown();
		compilation.join(60000);
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.isCompiled());
			assertEquals(nodes, net.getNodeCount());
			assertEquals(Target.NONE, EditMenu.resolveTarget(Command.PASTE, null, window));
			window.changeToPNEditionPane();
			allWorkAgain(nodes);
		});
	}

	@Test
	public void aTextFieldKeepsItsOwnCommands() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JTextField field = new JTextField("abc");
			field.getInputMap().put(Command.UNDO.getAccelerator(), DefaultEditorKit.beepAction);
			window.setCompiling(true);
			assertEquals(Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(Command.UNDO, field, window));
			assertEquals(Target.FOCUSED_COMPONENT, EditMenu.resolveTarget(Command.PASTE, field, window));
			window.setCompiling(false);
		});
	}

	/** A field that is left because the compilation starts applies its text then. */
	@Test
	public void whatAFieldAppliesAtTheStartCanBeUndoneLater() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window.setCompiling(true);
			assertNotNull(canvas.captureNodeForUndo(net.getNode("L")));
			window.setCompiling(false);
			window.setBCompiled(true);
			assertNull("nothing is recorded in compiled mode", canvas.captureNodeForUndo(net.getNode("L")));
			window.setBCompiled(false);
		});
	}

	private Thread startCompilation() throws Throwable {
		Thread[] compilation = new Thread[1];
		EdtTestSupport.runOnEdt(() -> {
			window.getNetworkController().getSENController().setInferenceAlgorithm(algorithm);
			window.getNetWindowEdition().getBtnCompile().doClick();
			compilation[0] = CompilationThread.t;
		});
		assertTrue("the compilation runs", algorithm.started.await(60, TimeUnit.SECONDS));
		return compilation[0];
	}

	private void nothingChanges(int nodes) {
		assertTrue(window.isCompiling());
		assertFalse(canvas.isStructureEditable());
		for (Command command : CHANGES) {
			assertEquals(command.name(), Target.NONE, EditMenu.resolveTarget(command, null, window));
			assertFalse("the new bar's button and the menu item are off: " + command, menu.canPerform(command));
			menu.perform(command);
			EditMenu.performOnCanvas(command, canvas);
			assertEquals(command.name(), nodes, net.getNodeCount());
		}
		for (int key : new int[] { KeyEvent.VK_Z, KeyEvent.VK_X, KeyEvent.VK_V }) {
			press(key);
			assertEquals("shortcut " + KeyEvent.getKeyText(key), nodes, net.getNodeCount());
		}
		assertNotNull(net.getNode("L"));
		assertNull(net.getNode("X"));
	}

	private void allWorkAgain(int nodes) {
		canvas.undo();
		assertNotNull("Undo brings the deleted node back", net.getNode("X"));
		canvas.redo();
		assertEquals(nodes, net.getNodeCount());
		canvas.redo();
		assertNull("Redo deletes the other one again", net.getNode("L"));
		for (Command command : new Command[] { Command.CUT, Command.PASTE, Command.DELETE }) {
			assertEquals(command.name(), Target.CANVAS, EditMenu.resolveTarget(command, null, window));
		}
		canvas.pasteFromClipboard();
		assertEquals(nodes, net.getNodeCount());
	}

	private void press(int key) {
		KeyListener keys = canvas.new CopyPasteKeyManager();
		keys.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, Shortcuts.menuKey(key).getModifiers(), key, KeyEvent.CHAR_UNDEFINED));
	}

	private void select(String name) {
		for (Node node : net.getNodes()) {
			canvas.getNodeUShape(node).setState(UShape.STATE_NONE, null);
		}
		canvas.getNodeUShape(net.getNode(name)).setState(UShape.STATE_SELECTED, null);
	}
}
