package unbbayes.gui;

import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;

/**
 * This dialog indicates that there was an internal error. For example, when a
 * condition assumed to be true was in fact false. This dialog may also be used
 * in order to e-mail notifications to developers with a description of the
 * error.
 * 
 * @author Laecio Lima dos Santos
 * @version 1.0: 06/05/07
 * 
 * @author cardialfly
 * @version 1.1: 02/05/2021 -- deprecated instantiation of static utility class.
 */
public class InternalErrorDialog {
	// TODO conclude the panel, inserting options for error report...

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
					Locale.getDefault(),
					InternalErrorDialog.class.getClassLoader());

	/**
	 * @deprecated utility classes only with static methods should never be
	 *             instantiated. Use {@link #showInternalErrorDialog()} instead.
	 */
	@Deprecated(forRemoval = true, since = "4.22.19")
	public InternalErrorDialog() {
		showInternalErrorDialog();
	}

	/**
	 * Shows a dialog which indicates that there was an internal error. For
	 * example, when a condition assumed to be true was in fact false. This
	 * dialog may also be used in order to e-mail notifications to developers
	 * with a description of the error.
	 */
	public static void showInternalErrorDialog() {
		JOptionPane.showMessageDialog(null, resource.getString("internalError"),
				resource.getString("error"), JOptionPane.ERROR_MESSAGE);
	}

}
