package unbbayes.gui.mebn.auxiliary;

import java.awt.Component;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

import javax.swing.JOptionPane;

import unbbayes.controller.mebn.ModelController;

/**
 * The names that the classic editor takes for a model, an MFrag, a node, a variable or an entity: letters, digits and _, with
 * no digit at the start. XML doesn't allow a digit there, so such a name was saved in a file that couldn't be opened again, or
 * that opened with another name (issue #3243).
 */
public final class NameRule {

	/**
	 * The names that {@link ModelController#isFileName} takes, and an empty text, so that a field that is being emptied isn't
	 * red. The editor doesn't take that as a name.
	 */
	public static final Pattern PATTERN = Pattern.compile("|" + ModelController.FILE_NAME.pattern());

	/** Shows a text beside a component. Tests replace it. */
	private static BiConsumer<Component, String[]> dialog = (parent, texts) -> JOptionPane.showMessageDialog(parent, texts[0], texts[1],
			JOptionPane.ERROR_MESSAGE);

	private NameRule() {
	}

	/**
	 * Tells the user why a name isn't taken.
	 *
	 * @param parent what the dialog belongs to; may be null
	 * @param name a name that doesn't match {@link #PATTERN}
	 * @param resource the texts of the MEBN editor
	 */
	public static void showError(Component parent, String name, ResourceBundle resource) {
		boolean digit = !name.isEmpty() && name.charAt(0) >= '0' && name.charAt(0) <= '9';
		dialog.accept(parent, new String[] { resource.getString(digit ? "nameStartsWithDigit" : "nameError"), resource.getString("nameException") });
	}

	/** Tells the user that something in the model already has the name. */
	public static void showTaken(Component parent, ResourceBundle resource) {
		dialog.accept(parent, new String[] { resource.getString("nameAlreadyExists"), resource.getString("nameException") });
	}

	/** @return the one before */
	static BiConsumer<Component, String[]> setDialog(BiConsumer<Component, String[]> newDialog) {
		BiConsumer<Component, String[]> before = dialog;
		dialog = newDialog;
		return before;
	}
}
