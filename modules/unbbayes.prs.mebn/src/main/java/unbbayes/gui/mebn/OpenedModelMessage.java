package unbbayes.gui.mebn;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.context.IncompleteConditions;
import unbbayes.util.ResourceController;

/**
 * Tells the user, when a model was opened, what is missing in its file: the end of the file, steps without a place in the order
 * (#3584), and parts of conditions (#3545).
 */
public final class OpenedModelMessage {

	private OpenedModelMessage() { }

	/**
	 * Shows the message in a dialog once the window is on the screen; it does nothing when nothing is missing.
	 *
	 * @param window the window of the model that was just opened
	 */
	public static void showFor(Component window, MultiEntityBayesianNetwork mebn) {
		String message = about(mebn);
		if (message == null || GraphicsEnvironment.isHeadless()) {
			return;
		}
		String title = mebn.getOpeningNotices().isEmpty() ? IncompleteConditions.title() : ResourceController.newInstance()
				.getBundle(unbbayes.io.mebn.resources.IoUbfResources.class.getName()).getString("UbfIncompleteTitle");
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(window, message, title, JOptionPane.WARNING_MESSAGE));
	}

	/** @return what the user should know, with several lines; null when nothing is missing */
	static String about(MultiEntityBayesianNetwork mebn) {
		List<String> parts = new ArrayList<String>(mebn.getOpeningNotices());
		String conditions = IncompleteConditions.message(mebn);
		if (conditions != null) {
			parts.add(conditions);
		}
		return parts.isEmpty() ? null : String.join("\n\n", parts);
	}
}
