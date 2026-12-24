package unbbayes.gui.mebn;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.context.IncompleteConditions;
import unbbayes.util.ResourceController;

/** Tells the user, when a model was opened, which conditions have to be written again because something is missing in them (#3545). */
public final class IncompleteConditionsMessage {

	private IncompleteConditionsMessage() { }

	/**
	 * Shows the message in a dialog once the window is on the screen; it does nothing when every condition is complete.
	 *
	 * @param window the window of the model that was just opened
	 */
	public static void showFor(Component window, MultiEntityBayesianNetwork mebn) {
		String message = IncompleteConditions.message(mebn);
		if (message == null || GraphicsEnvironment.isHeadless()) {
			return;
		}
		ResourceBundle words = ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.resources.Resources.class.getName());
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(window, message, words.getString("warning"),
				JOptionPane.WARNING_MESSAGE));
	}
}
