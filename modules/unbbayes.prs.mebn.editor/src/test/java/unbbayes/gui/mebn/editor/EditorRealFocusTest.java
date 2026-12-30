package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Robot;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The editor's window with the real keyboard focus and real keys (issue #2877). It runs only on the virtual display of CI, so
 * that it never takes the keyboard of somebody who works; {@link EditorWindowTest} has the tests for every computer.
 * <p>
 * The display has no window manager, and now and then the window there loses the keyboard by itself (issue #4447). The test
 * then asks for it again. It never does so while the window still has it: an editor that sends the focus to the wrong place,
 * or drops it, fails.
 */
@org.junit.runner.RunWith(org.junit.runners.Parameterized.class)
public class EditorRealFocusTest {

	@org.junit.runners.Parameterized.Parameters
	public static java.util.List<Object[]> fiftyRuns() {
		return java.util.Collections.nCopies(50, new Object[0]);
	}

	private LookAndFeel before;
	private JFrame main;
	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private Robot robot;

	@Before
	public void openStarTrek() throws Exception {
		Assume.assumeTrue("takes the keyboard, so only on CI's own display",
				"true".equals(System.getenv("CI")) && System.getProperty("os.name").startsWith("Linux"));
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		robot = new Robot();
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		on(() -> {
			before = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf()); // the program's own
			main = new JFrame();
			JDesktopPane desktop = new JDesktopPane();
			main.add(desktop);
			main.setBounds(0, 0, 1000, 760);
			main.setVisible(true);
			main.toFront();
			window = new MEBNEditorWindow(starTrek);
			editor = window.getEditor();
			desktop.add(window);
			window.setBounds(0, 0, 920, 700); // the inspector is closed below 1000 px
			window.setVisible(true);
			window.setSelected(true);
			editor.getModelTree().getCommands().open(resident(starTrek, "DangerToSelf"));
			return null;
		});
		waitFor("the window has the keyboard", () -> main.isFocused());
	}

	@After
	public void close() throws Exception {
		if (main != null) {
			on(() -> {
				if (window != null) {
					window.dispose();
				}
				main.dispose();
				UIManager.setLookAndFeel(before);
				return null;
			});
		}
	}

	private static ResidentNode resident(MultiEntityBayesianNetwork model, String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals(name)) {
					return node;
				}
			}
		}
		throw new AssertionError("no resident node " + name);
	}

	private static <T> T on(Callable<T> step) throws Exception {
		FutureTask<T> task = new FutureTask<>(step);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	/**
	 * The display answers a key a little later. If it has taken the keyboard from the window meanwhile, the window asks for it
	 * again, which gives the focus back to the control that had it.
	 */
	private void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.nanoTime() + 5_000_000_000L;
		while (!on(condition)) {
			assertTrue(what + "; the focus is on " + KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()
					+ "; the window has the keyboard: " + on(() -> main.isFocused()), System.nanoTime() < end);
			on(() -> {
				if (!main.isFocused()) {
					main.toFront();
					main.requestFocus();
				}
				return null;
			});
			Thread.sleep(10);
		}
	}

	/** Gives a control the focus before a step. Asked again until it is there: the display can drop a request. */
	private void give(Component control) throws Exception {
		waitFor("it has the focus", () -> {
			if (!control.isFocusOwner()) {
				control.requestFocusInWindow();
			}
			return control.isFocusOwner();
		});
	}

	private void type(int key) {
		robot.keyPress(key);
		robot.keyRelease(key);
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child
					: child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return whether the control with this name has the focus; false while its page isn't there yet */
	private boolean hasFocus(String name) {
		Component control = find(editor, name);
		return control != null && control.isFocusOwner();
	}

	/** Enter opens the inspector on its first control, and Esc closes it and goes back. */
	private void thereAndBack(Component from) throws Exception {
		give(from);
		assertFalse(on(() -> editor.getColumns().isPanelOpen()));
		type(KeyEvent.VK_ENTER);
		waitFor("Enter goes to the inspector",
				() -> editor.getColumns().isPanelOpen() && hasFocus("nodeName"));
		type(KeyEvent.VK_ESCAPE);
		waitFor("Esc closes it and goes back", () -> !editor.getColumns().isPanelOpen() && from.isFocusOwner());
	}

	@Test
	public void enterAndEscGoToTheInspectorAndBack() throws Exception {
		thereAndBack(editor.getCanvas());
		thereAndBack(editor.getModelTree().getTree());
	}

	/** The pages make their buttons again after every edit, and the way back goes to the link that opened the page (#2878). */
	@Test
	public void theFocusStaysWhereItWasOnAPage() throws Exception {
		on(() -> {
			editor.getColumns().setPanelOpen(true);
			return null;
		});
		give(on(() -> find(editor, "editArguments")));
		type(KeyEvent.VK_SPACE);
		waitFor("in the page", () -> hasFocus("back"));
		Component before = on(() -> find(editor, "removeArgument"));
		give(before);
		on(() -> {
			editor.setConfirm(question -> true);
			return null;
		});
		type(KeyEvent.VK_SPACE);
		waitFor("on the next one's Remove", () -> find(editor, "removeArgument") != before
				&& hasFocus("removeArgument"));
		give(on(() -> find(editor, "back")));
		type(KeyEvent.VK_SPACE);
		waitFor("on the link again", () -> hasFocus("editArguments"));
	}

	/** The model gets the condition in the middle of the typing, and the canvas is drawn again: all keys must still arrive. */
	@Test
	public void aConditionIsTypedWithoutLosingTheFocus() throws Exception {
		MFrag mfrag = editor.getModel().getMFragByName("DangerToSelf_MFrag");
		on(() -> {
			editor.getModelTree().getCommands().open(mfrag.getContextNodeList().get(0));
			editor.getColumns().setPanelOpen(true);
			return null;
		});
		waitFor("the inspector shows it", () -> find(editor, "condition") != null);
		JTextComponent condition = on(() -> {
			JTextComponent field = (JTextComponent) find(editor, "condition");
			field.setText("");
			return field;
		});
		give(condition);
		String typed = "s = s or t = t";
		for (char key : typed.toCharArray()) {
			type(key == '=' ? KeyEvent.VK_EQUALS : KeyEvent.getExtendedKeyCodeForChar(key));
		}
		waitFor("everything is there", () -> ((JTextComponent) find(editor, "condition")).getText().equals(typed));
		assertTrue(on(() -> hasFocus("condition")));
		type(KeyEvent.VK_ENTER);
		waitFor("shown as on the canvas", () -> ((JTextComponent) find(editor, "condition")).getText().equals("(s = s) \u2228 (t = t)"));
		type(KeyEvent.VK_TAB);
		waitFor("Tab goes to the first operator", () -> hasFocus("insertOperator"));
	}
}
