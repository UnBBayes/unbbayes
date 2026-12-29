package unbbayes.gui;

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.text.JTextComponent;

import unbbayes.controller.NetworkController;
import unbbayes.controller.SENController;
import unbbayes.gui.util.Shortcuts;

/**
 * The application's Edit menu: Undo, Redo, Cut, Copy, Paste, Delete and Select All.
 * <p>
 * Each command goes to whatever the user is working in:
 * <ol>
 * <li>a focused component with its own binding for the command's key, such as a text field
 * (node name, description) or a CPT table, gets its own copy/paste;</li>
 * <li>otherwise, the canvas that the selected window says can be edited now, if it is an
 * {@link EditableCanvasWindow} (a {@link NetworkWindow} in edit mode, or another editor's window);</li>
 * <li>otherwise nothing happens.</li>
 * </ol>
 * Undo and Redo act on the selected window's canvas (issue #12): they are enabled
 * when it has something to undo or redo, and their labels name the edit ("Undo Delete").
 * A focused text field with its own undo binding handles them itself.
 */
public class EditMenu extends JMenu {

	private static final long serialVersionUID = 1L;

	/** The commands of the Edit menu, in menu order. */
	public enum Command {
		UNDO(Shortcuts.menuKey(KeyEvent.VK_Z)),
		REDO(Shortcuts.menuKey(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK)),
		CUT(Shortcuts.menuKey(KeyEvent.VK_X)),
		COPY(Shortcuts.menuKey(KeyEvent.VK_C)),
		PASTE(Shortcuts.menuKey(KeyEvent.VK_V)),
		DELETE(null), // no accelerator: Delete/Backspace must keep working inside text fields
		SELECT_ALL(Shortcuts.menuKey(KeyEvent.VK_A));

		private final KeyStroke accelerator;

		Command(KeyStroke accelerator) {
			this.accelerator = accelerator;
		}

		/** The menu accelerator, or null if the command has none. */
		public KeyStroke getAccelerator() {
			return accelerator;
		}
	}

	/** Where a command will go, see {@link EditMenu#resolveTarget}. */
	public enum Target {
		/** The focused component handles it with its own key binding. */
		FOCUSED_COMPONENT,
		/** The selected window's canvas handles it. */
		CANVAS,
		/** The selected window is compiled: undo and redo act on its evidence (#4031). */
		EVIDENCE,
		/** Nothing can handle it right now. */
		NONE
	}

	/** Supplies the selected internal window (the frame's desktop selection). */
	public interface WindowSupplier {
		JInternalFrame getSelectedWindow();
	}

	private final WindowSupplier windows;
	private final Map<Command, JMenuItem> items = new EnumMap<Command, JMenuItem>(Command.class);
	/** The plain labels ("Undo", "Redo"), shown when there is nothing to name. */
	private final Map<Command, String> labels = new EnumMap<Command, String>(Command.class);

	/**
	 * Builds the menu.
	 *
	 * @param resource GUI resource bundle with the {@code editMenu}, {@code undoItem}, ... keys
	 * @param windows  gives the selected internal window when a command runs
	 */
	public EditMenu(ResourceBundle resource, WindowSupplier windows) {
		super(resource.getString("editMenu"));
		this.windows = windows;
		setMnemonic(resource.getString("editMenuMn").charAt(0));

		add(Command.UNDO, resource.getString("undoItem"));
		add(Command.REDO, resource.getString("redoItem"));
		addSeparator();
		add(Command.CUT, resource.getString("cutItem"));
		add(Command.COPY, resource.getString("copyItem"));
		add(Command.PASTE, resource.getString("pasteItem"));
		add(Command.DELETE, resource.getString("deleteItem"));
		addSeparator();
		add(Command.SELECT_ALL, resource.getString("selectAllItem"));

		// Refresh enabled states when the menu opens, so the user sees what applies now.
		// When it closes, re-enable the commands again: a disabled item also disables its
		// accelerator, and the state could be stale by the time the user presses the key.
		addMenuListener(new MenuListener() {
			public void menuSelected(MenuEvent e) {
				refreshEnabledState();
			}

			public void menuDeselected(MenuEvent e) {
				enableAllAvailable();
			}

			public void menuCanceled(MenuEvent e) {
				enableAllAvailable();
			}
		});
		enableAllAvailable();
	}

	private void add(final Command command, String label) {
		JMenuItem item = new JMenuItem(new AbstractAction(label) {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				perform(command);
			}
		});
		if (command.getAccelerator() != null) {
			item.setAccelerator(command.getAccelerator());
		}
		items.put(command, item);
		labels.put(command, label);
		add(item);
	}

	/** The menu item for {@code command} (for tests and for the undo/redo work). */
	public JMenuItem getItem(Command command) {
		return items.get(command);
	}

	/** Runs {@code command} on the current target; does nothing if there is none. */
	public void perform(Command command) {
		Component focus = focusOwner();
		JInternalFrame window = windows.getSelectedWindow();
		switch (resolveTarget(command, focus, window)) {
		case FOCUSED_COMPONENT:
			performOnFocusedComponent(command, (JComponent) focus);
			break;
		case CANVAS:
		case EVIDENCE:
			GraphPane canvas = editableCanvasOf(window) != null ? editableCanvasOf(window) : evidenceOf(command, window);
			if (isDuplicateOfKeyboardShortcut(command, canvas, System.nanoTime())) {
				break; // the canvas already ran this key press itself
			}
			performOnCanvas(command, canvas);
			break;
		default:
			break; // nothing to act on
		}
	}

	/**
	 * Decides where {@code command} goes. Pure, so it can be unit tested.
	 *
	 * @param command        the Edit command
	 * @param focusOwner     the component with keyboard focus, may be null
	 * @param selectedWindow the selected internal window, may be null
	 * @return the target, never null
	 */
	static Target resolveTarget(Command command, Component focusOwner, JInternalFrame selectedWindow) {
		if (focusOwner instanceof JComponent && !(focusOwner instanceof GraphPane)
				&& hasOwnHandler(command, (JComponent) focusOwner)) {
			return Target.FOCUSED_COMPONENT;
		}
		GraphPane canvas = editableCanvasOf(selectedWindow);
		if (canvas == null) {
			return evidenceOf(command, selectedWindow) != null ? Target.EVIDENCE : Target.NONE;
		}
		if ((command == Command.UNDO && !canvas.canUndo()) || (command == Command.REDO && !canvas.canRedo())) {
			return Target.NONE; // nothing to undo or redo
		}
		if (command != Command.COPY && command != Command.SELECT_ALL && !canvas.isStructureEditable()) {
			return Target.NONE; // e.g. while the network compiles (#4217); copying and selecting only read
		}
		return Target.CANVAS;
	}

	/** The canvas of a compiled window whose evidence {@code command} can change now, else null. */
	private static GraphPane evidenceOf(Command command, JInternalFrame window) {
		if (!(window instanceof NetworkWindow) || !((NetworkWindow) window).isCompiled()
				|| ((NetworkWindow) window).isCompiling()) {
			return null;
		}
		GraphPane shown = ((NetworkWindow) window).getGraphPane();
		ViewSteps steps = shown == null ? null : shown.stepsOfBothViews();
		if (steps != null) {
			return command == Command.SELECT_ALL || command == Command.UNDO && steps.canUndo() || command == Command.REDO && steps.canRedo() ? shown : null;
		}
		NetworkController controller = ((NetworkWindow) window).getController();
		SENController evidence = controller == null ? null : controller.getSENController();
		boolean can = evidence != null && (command == Command.UNDO ? evidence.canUndoEvidence()
				: command == Command.REDO && evidence.canRedoEvidence());
		return can ? ((NetworkWindow) window).getGraphPane() : null;
	}

	/** The canvas that {@code window} says can be edited now, else null. */
	private static GraphPane editableCanvasOf(JInternalFrame window) {
		return window instanceof EditableCanvasWindow ? ((EditableCanvasWindow) window).getEditableCanvas() : null;
	}

	/** True if {@code component} handles {@code command} itself (text fields, tables...). */
	private static boolean hasOwnHandler(Command command, JComponent component) {
		if (command == Command.DELETE) {
			// Delete has no accelerator; only text components know how to delete a selection
			return component instanceof JTextComponent;
		}
		return component.getActionForKeyStroke(command.getAccelerator()) != null;
	}

	private static void performOnFocusedComponent(Command command, JComponent component) {
		if (command == Command.DELETE) {
			JTextComponent text = (JTextComponent) component;
			if (text.isEditable()) {
				text.replaceSelection("");
			}
			return;
		}
		ActionListener action = component.getActionForKeyStroke(command.getAccelerator());
		if (action != null) {
			action.actionPerformed(new ActionEvent(component, ActionEvent.ACTION_PERFORMED, null));
		}
	}

	/**
	 * True if the canvas's own key listener has just run the same shortcut, so running it
	 * again from the menu would, for example, paste twice.
	 */
	static boolean isDuplicateOfKeyboardShortcut(Command command, GraphPane canvas, long nowNanos) {
		KeyStroke key = command.getAccelerator();
		return key != null && canvas.wasJustHandledByKeyboard(key.getKeyCode(), nowNanos);
	}

	/** Runs a command on a canvas; package-private for tests. */
	static void performOnCanvas(Command command, GraphPane canvas) {
		switch (command) {
		case CUT:
			canvas.cutSelection();
			break;
		case COPY:
			canvas.copySelection();
			break;
		case PASTE:
			canvas.pasteFromClipboard();
			break;
		case DELETE:
			canvas.deleteSelection();
			break;
		case SELECT_ALL:
			canvas.selectAllNodes();
			break;
		case UNDO:
			canvas.undo();
			break;
		case REDO:
			canvas.redo();
			break;
		default:
			break;
		}
	}

	/**
	 * Enables each item only if its command has a target right now, and names the edit that
	 * Undo and Redo would act on ("Undo Delete", "Redo Paste").
	 */
	void refreshEnabledState() {
		for (Map.Entry<Command, JMenuItem> entry : items.entrySet()) {
			entry.getValue().setEnabled(canPerform(entry.getKey()));
		}
		items.get(Command.UNDO).setText(nameNow(Command.UNDO));
		items.get(Command.REDO).setText(nameNow(Command.REDO));
	}

	/** @return whether {@code command} has something to act on right now */
	boolean canPerform(Command command) {
		return resolveTarget(command, focusOwner(), windows.getSelectedWindow()) != Target.NONE;
	}

	/** @return the command's label; for Undo and Redo with the step they would act on now, if it has a name */
	String nameNow(Command command) {
		JInternalFrame window = windows.getSelectedWindow();
		GraphPane canvas = editableCanvasOf(window);
		GraphPane compiled = canvas == null ? evidenceOf(command, window) : null;
		ViewSteps steps = canvas != null ? canvas.stepsOfBothViews() : compiled != null ? compiled.stepsOfBothViews() : null;
		if (steps != null && !isForFocus(command, focusOwner(), window)) {
			if (command == Command.UNDO && (compiled != null || steps.isUndoElsewhere())) {
				return steps.getUndoTip();
			}
			if (command == Command.REDO && (compiled != null || steps.isRedoElsewhere())) {
				return steps.getRedoTip();
			}
		}
		if (canvas != null && !isForFocus(command, focusOwner(), window)) {
			if (command == Command.UNDO && canvas.canUndo()) {
				return canvas.getUndoManager().getUndoPresentationName();
			}
			if (command == Command.REDO && canvas.canRedo()) {
				return canvas.getUndoManager().getRedoPresentationName();
			}
		}
		return labels.get(command);
	}

	/** @return whether there is nothing to undo because an update has just changed the network of the window for good (#2989) */
	boolean isNetworkUpdated() {
		JInternalFrame window = windows.getSelectedWindow();
		GraphPane canvas = window instanceof NetworkWindow ? ((NetworkWindow) window).getGraphPane() : null;
		ViewSteps steps = canvas == null ? null : canvas.stepsOfBothViews();
		return steps != null && steps.isNetworkUpdated();
	}

	private static Component focusOwner() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getPermanentFocusOwner();
	}

	/** The edit of the network isn't named when a text takes back its own typing. */
	private static boolean isForFocus(Command command, Component focus, JInternalFrame window) {
		return resolveTarget(command, focus, window) == Target.FOCUSED_COMPONENT;
	}

	/**
	 * Enables every item and restores the plain labels, so every accelerator works while the
	 * menu is closed; a command with nothing to act on then does nothing.
	 */
	void enableAllAvailable() {
		for (Map.Entry<Command, JMenuItem> entry : items.entrySet()) {
			entry.getValue().setEnabled(true);
			entry.getValue().setText(labels.get(entry.getKey()));
		}
	}
}
