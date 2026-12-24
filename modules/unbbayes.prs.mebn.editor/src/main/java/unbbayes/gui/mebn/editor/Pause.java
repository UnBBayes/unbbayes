package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Container;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JScrollBar;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;

/**
 * Turns off what edits the model while a question is being answered (#2880): the engine reads the live model. Every control in a panel
 * goes off, with a tooltip that says why, except those that {@link #stays stay on} because they only look around. The editor's commands
 * check it too, so this is what the user sees and not the only guard.
 */
final class Pause {

	private static final String BEFORE = Pause.class.getName() + ".before", STAYS = Pause.class.getName() + ".stays";

	private Pause() {
	}

	/** Marks something that only looks around, or that turns itself off, such as a plug-in's panel. */
	static <T extends JComponent> T stays(T part) {
		part.putClientProperty(STAYS, Boolean.TRUE);
		return part;
	}

	/**
	 * Call it again after a panel was filled while it was paused.
	 *
	 * @param parent what holds the controls
	 * @param why    the tooltip of what goes off; null puts everything back as it was
	 */
	static void apply(Container parent, String why) {
		for (Component child : parent.getComponents()) {
			if (!(child instanceof JComponent)) {
				if (child instanceof Container) {
					apply((Container) child, why);
				}
				continue;
			}
			JComponent part = (JComponent) child;
			if (part.getClientProperty(STAYS) != null || part instanceof JScrollBar) {
				continue;
			}
			if (!isControl(part)) {
				apply(part, why);
			} else if (why != null) {
				turnOff(part, why);
			} else if (part.getClientProperty(BEFORE) != null) {
				Object[] before = (Object[]) part.getClientProperty(BEFORE);
				part.putClientProperty(BEFORE, null);
				part.setEnabled((Boolean) before[0]);
				part.setToolTipText((String) before[1]);
			}
		}
	}

	private static void turnOff(JComponent part, String why) {
		Object[] before = (Object[]) part.getClientProperty(BEFORE);
		if (before == null) {
			before = new Object[] {part.isEnabled(), part.getToolTipText()};
			part.putClientProperty(BEFORE, before);
		} else if (part.isEnabled()) {
			before[0] = true; // its panel turned it on meanwhile
		}
		part.setEnabled(false);
		part.setToolTipText(why);
	}

	private static boolean isControl(JComponent part) {
		return part instanceof AbstractButton || part instanceof JComboBox || part instanceof JSpinner || part instanceof JSlider
				|| part instanceof JTable || part instanceof JList || part instanceof JTextComponent && ((JTextComponent) part).isEditable();
	}
}
