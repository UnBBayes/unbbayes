import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import javax.swing.AbstractButton;
import javax.swing.JDesktopPane;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Steps shared by the OOBN and MSBN tutorial scenarios (issues #417, #418): find the plug-ins' windows, click
 * in their lists and trees the way a mouse does, and reach the section (sub-network) shown in an MSBN window.
 * <p>
 * The OOBN and MSBN classes come from plug-ins, so they are reached by class name and reflection; the
 * scenarios compile against the core alone.
 */
final class MSBNSteps {

	private MSBNSteps() {
	}

	/**
	 * Waits until the main window's desktop shows an internal window of the given class.
	 *
	 * @param frame the main window
	 * @param simpleName the window's class name without its package, e.g. {@code MSBNWindow}
	 * @return the window
	 * @throws Exception if none appears within a minute
	 */
	static JInternalFrame waitForWindow(UnBBayesFrame frame, String simpleName) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> {
				JDesktopPane desktop = Dialogs.component(frame.getContentPane(), JDesktopPane.class);
				for (JInternalFrame f : desktop.getAllFrames()) {
					if (f.getClass().getSimpleName().equals(simpleName) && f.isVisible()) {
						found[0] = f;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no window " + simpleName + " appeared");
	}

	/**
	 * Maximizes an internal window and brings it to the front, as its title bar's button does.
	 *
	 * @param window the window
	 * @throws Exception if it cannot be maximized
	 */
	static void maximize(JInternalFrame window) throws Exception {
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
				window.setSelected(true);
				window.toFront();
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
	}

	/**
	 * Double-clicks the item of a list whose text is {@code text}, with the left button.
	 *
	 * @param list the list
	 * @param text the item's text
	 * @throws Exception if the list has no such item
	 */
	static void doubleClick(JList<?> list, String text) throws Exception {
		Shots.onEdt(() -> {
			int index = -1;
			for (int i = 0; i < list.getModel().getSize(); i++) {
				if (text.equals(String.valueOf(list.getModel().getElementAt(i)))) {
					index = i;
				}
			}
			if (index < 0) {
				throw new IllegalStateException("no item " + text + " in the list");
			}
			list.ensureIndexIsVisible(index);
			Rectangle cell = list.getCellBounds(index, index);
			click(list, cell, 1);
			click(list, cell, 2);
		});
		Shots.settle();
	}

	/**
	 * Clicks, later on the event thread, the row of a tree whose node shows {@code text}: in a compiled MSBN
	 * window, a click on a section asks whether to shift attention to it.
	 *
	 * @param tree the tree
	 * @param text the row's text, or the name of the section it shows as {@code name(id)}
	 */
	static void clickLater(JTree tree, String text) {
		javax.swing.SwingUtilities.invokeLater(() -> {
			for (int row = 0; row < tree.getRowCount(); row++) {
				TreePath path = tree.getPathForRow(row);
				Object node = path.getLastPathComponent();
				Object shown = node instanceof DefaultMutableTreeNode ? ((DefaultMutableTreeNode) node).getUserObject()
						: node;
				// a section shows as "name(id)"
				if (text.equals(String.valueOf(shown)) || String.valueOf(shown).startsWith(text + "(")) {
					tree.setSelectionPath(path);
					Rectangle bounds = tree.getRowBounds(row);
					tree.dispatchEvent(event(tree, MouseEvent.MOUSE_PRESSED, bounds, 1));
					tree.dispatchEvent(event(tree, MouseEvent.MOUSE_RELEASED, bounds, 1));
					return;
				}
			}
			throw new IllegalStateException("no row " + text + " in the tree");
		});
	}

	/**
	 * Clicks a section in the tree of a compiled MSBN window and waits for the question whether to shift
	 * attention to it (a message dialog, found by its kind, since its text may be translated one day).
	 *
	 * @param sections the tree of sections
	 * @param section the section's name
	 * @return the question's dialog
	 * @throws Exception if no question appears within a minute
	 */
	static JDialog shiftAttention(JTree sections, String section) throws Exception {
		clickLater(sections, section);
		for (int i = 0; i < 300; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && has((Container) w, JOptionPane.class)) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no question to shift attention to " + section);
	}

	/**
	 * Clicks Yes in a question dialog (Sim in Portuguese, as Swing translates it) and waits for what it does.
	 *
	 * @param dialog the dialog
	 * @throws Exception if it has no Yes button
	 */
	static void yes(JDialog dialog) throws Exception {
		AbstractButton yes = Dialogs.button(dialog, UIManager.getString("OptionPane.yesButtonText"));
		if (yes == null) {
			yes = Dialogs.button(dialog, "Yes");
		}
		if (yes == null) {
			throw new IllegalStateException("no Yes button in " + dialog);
		}
		Dialogs.clickLater(yes);
		Shots.settle();
	}

	/**
	 * Clicks the compile button of an MSBN window, as the reader does, and waits for the compilation.
	 *
	 * @param msbnWindow the MSBN window
	 * @throws Exception if the window has no compile button
	 */
	static void compile(JInternalFrame msbnWindow) throws Exception {
		Dialogs.clickLater((AbstractButton) field(msbnWindow, "compileBtn"));
		Shots.settle();
	}

	/**
	 * Enters a finding as a double-click on a state in the evidence tree does, then clicks Propagate evidence.
	 *
	 * @param section the network window of the active section
	 * @param node the node's name
	 * @param state the state's name
	 * @throws Exception if the node or state is not there
	 */
	static void evidence(NetworkWindow section, String node, String state) throws Exception {
		Shots.onEdt(() -> section.getEvidenceTree().selectTreeItemByState(section.getNet().getNode(node), state));
		Shots.settle();
		Shots.onEdt(() -> section.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
	}

	/** Sends a press, a release and a click with the left button, as the given click of a series. */
	private static void click(Component target, Rectangle where, int count) {
		target.dispatchEvent(event(target, MouseEvent.MOUSE_PRESSED, where, count));
		target.dispatchEvent(event(target, MouseEvent.MOUSE_RELEASED, where, count));
		target.dispatchEvent(event(target, MouseEvent.MOUSE_CLICKED, where, count));
	}

	@SuppressWarnings("deprecation") // the plug-ins test getModifiers() == BUTTON1_MASK
	private static MouseEvent event(Component target, int id, Rectangle where, int count) {
		return new MouseEvent(target, id, System.currentTimeMillis(), InputEvent.BUTTON1_MASK,
				where.x + where.width / 2, where.y + where.height / 2, count, false, MouseEvent.BUTTON1);
	}

	/**
	 * The section shown in an MSBN window: its network window, whose evidence tree and Propagate button the
	 * reader uses.
	 *
	 * @param msbnWindow the MSBN window
	 * @return the network window of its active section
	 * @throws Exception if the window has no controller or no active section
	 */
	static NetworkWindow activeSection(JInternalFrame msbnWindow) throws Exception {
		return (NetworkWindow) field(call(msbnWindow, "getController"), "active");
	}

	/**
	 * Reads a field of an object, declared in its class or a superclass.
	 *
	 * @param target the object
	 * @param name the field's name, e.g. {@code compileBtn}
	 * @return its value
	 * @throws Exception if there is no such field
	 */
	static Object field(Object target, String name) throws Exception {
		for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
			try {
				Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				return f.get(target);
			} catch (NoSuchFieldException e) {
				// look in the superclass
			}
		}
		throw new NoSuchFieldException(name + " in " + target.getClass());
	}

	/**
	 * Calls a public method without arguments.
	 *
	 * @param target the object
	 * @param method the method's name
	 * @return what it returns
	 * @throws Exception if there is no such method or it fails
	 */
	static Object call(Object target, String method) throws Exception {
		Method m = target.getClass().getMethod(method);
		Object[] result = new Object[1];
		Exception[] error = new Exception[1];
		Shots.onEdt(() -> {
			try {
				result[0] = m.invoke(target);
			} catch (Exception e) {
				error[0] = e;
			}
		});
		if (error[0] != null) {
			throw error[0];
		}
		return result[0];
	}

	/**
	 * @param root where to look
	 * @param type the component class
	 * @return whether it contains a component of that class
	 */
	static boolean has(Container root, Class<?> type) {
		return Dialogs.component(root, type) != null;
	}
}
