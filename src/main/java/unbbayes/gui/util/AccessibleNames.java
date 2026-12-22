package unbbayes.gui.util;

import java.awt.Component;
import java.awt.Container;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JComponent;

/**
 * Gives the buttons that show only an icon an accessible name, so that VoiceOver, other screen readers and UI
 * automation read "Compile" instead of an unnamed button (issue #1853).
 * <p>
 * Swing takes a button's accessible name from its text; an icon button has none, and the name stays empty even when
 * the button has a tooltip. The network window's toolbars are made of such buttons. {@link #fromToolTips(Container)}
 * sets each unnamed button's name to its tooltip, which is already translated (English and Portuguese come from the
 * same bundles as the tooltip), and keeps it equal to the tooltip if the tooltip changes later. A button the
 * program named on purpose, or that has text, keeps its name.
 */
public final class AccessibleNames {

	/** The property a component fires when its tooltip changes ({@link JComponent#setToolTipText}). */
	private static final String TOOL_TIP_PROPERTY = "ToolTipText";

	private AccessibleNames() {
	}

	/**
	 * Names every unnamed button under {@code root} (the root included) after its tooltip, and follows later
	 * tooltip changes. Calling it twice on the same tree is harmless.
	 *
	 * @param root a window, toolbar or panel
	 * @return how many buttons were named now
	 */
	public static int fromToolTips(Container root) {
		int named = 0;
		for (AbstractButton button : buttons(root)) {
			if (hasName(button)) {
				continue;
			}
			String toolTip = button.getToolTipText();
			if (toolTip != null && !toolTip.trim().isEmpty()) {
				button.getAccessibleContext().setAccessibleName(toolTip);
				follow(button);
				named++;
			}
		}
		return named;
	}

	/**
	 * The buttons under {@code root} that a screen reader would read as blank: no text, no accessible name, so
	 * whatever the tooltip says is not what it hears. A test walks the toolbars with this and expects none.
	 */
	public static List<AbstractButton> unnamedButtons(Container root) {
		List<AbstractButton> unnamed = new ArrayList<AbstractButton>();
		for (AbstractButton button : buttons(root)) {
			if (!hasName(button)) {
				unnamed.add(button);
			}
		}
		return unnamed;
	}

	/** Every button under {@code root}, the root included, in the order of the component tree. */
	public static List<AbstractButton> buttons(Component root) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		collect(root, found);
		return found;
	}

	private static void collect(Component component, List<AbstractButton> found) {
		if (component instanceof AbstractButton) {
			found.add((AbstractButton) component);
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				collect(child, found);
			}
		}
	}

	private static boolean hasName(AbstractButton button) {
		String text = button.getText();
		if (text != null && !text.trim().isEmpty()) {
			return true;
		}
		String name = button.getAccessibleContext().getAccessibleName();
		return name != null && !name.trim().isEmpty();
	}

	/** Keeps the accessible name equal to the tooltip, as long as the name is the one this class gave. */
	private static void follow(final AbstractButton button) {
		for (PropertyChangeListener existing : button.getPropertyChangeListeners(TOOL_TIP_PROPERTY)) {
			if (existing instanceof ToolTipFollower) {
				return;
			}
		}
		button.addPropertyChangeListener(TOOL_TIP_PROPERTY, new ToolTipFollower());
	}

	/** Copies a new tooltip to the accessible name if the name still equals the old tooltip. */
	private static final class ToolTipFollower implements PropertyChangeListener {
		public void propertyChange(PropertyChangeEvent event) {
			AbstractButton button = (AbstractButton) event.getSource();
			String current = button.getAccessibleContext().getAccessibleName();
			Object old = event.getOldValue();
			Object now = event.getNewValue();
			boolean ours = current == null || current.isEmpty() || current.equals(old);
			if (ours && now instanceof String && !((String) now).trim().isEmpty()) {
				button.getAccessibleContext().setAccessibleName((String) now);
			}
		}
	}
}
