package unbbayes.io.mebn.prowl2.owlapi;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import javax.swing.SwingUtilities;

import unbbayes.gui.LoadWarningsDialog;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.LoadWarning;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.ResourceController;

/**
 * What a PR-OWL 2 reader left out of a model, or read in another way, in the language of the user (#3333).
 * The PR-OWL 2 plug-in and its text mode have a copy each, because neither depends on the other.
 */
public final class ReadingWarnings {

	/** {@link LoadWarning#getCode()}: a type is read without the type above it. */
	public static final String NO_PARENT = "TypeWithoutParent";

	/** {@link LoadWarning#getCode()}: the file makes several types one and the same, for example each below the other. */
	public static final String SAME_TYPE = "TypesReadWithoutTheirLinks";

	/** {@link LoadWarning#getCode()}: decision and utility nodes are read as ordinary nodes. */
	public static final String DECISION_NODES = "DecisionNodesReadAsOrdinary";

	/** {@link LoadWarning#getCode()}: a part of a context node's condition isn't in the file (#3564). */
	public static final String INCOMPLETE_CONDITION = "IncompleteCondition";

	/** MEBN 1.24.0 and later tell the user about incomplete conditions, whatever read the model. */
	private static final String MESSAGE_OF_MEBN = "unbbayes.gui.mebn.IncompleteConditionsMessage";

	private final List<LoadWarning> warnings = new ArrayList<LoadWarning>();

	/** @param arguments the names that the message of the code asks for */
	public void add(String code, Object... arguments) {
		String text = ResourceController.newInstance().getBundle(ReadingWarningsResources.class.getName(),
				Locale.getDefault(), ReadingWarnings.class.getClassLoader()).getString(code);
		LoadWarning warning = new LoadWarning(code, MessageFormat.format(text, arguments));
		System.err.println(warning);
		warnings.add(warning);
	}

	/** @return a copy, in the order in which they were found */
	public List<LoadWarning> getAll() {
		return new ArrayList<LoadWarning>(warnings);
	}

	/**
	 * Shows the warnings in the core's dialog, when the main window of UnBBayes is open. The window of MEBN doesn't pass
	 * a reader's warnings on to it, so the reader has to. A program without that window calls {@code getLoadWarnings()}.
	 *
	 * @param file the file that was opened
	 */
	public static void show(File file, Collection<LoadWarning> warnings) {
		if (warnings.isEmpty() || GraphicsEnvironment.isHeadless() || UnBBayesFrame.getIUnBBayes() == null) {
			return;
		}
		List<LoadWarning> shown = new ArrayList<LoadWarning>(warnings);
		if (isShownByMebn()) {
			shown.removeIf(warning -> INCOMPLETE_CONDITION.equals(warning.getCode()));
			if (shown.isEmpty()) {
				return;
			}
		}
		SwingUtilities.invokeLater(() -> new LoadWarningsDialog(UnBBayesFrame.getIUnBBayes(), file, shown).setVisible(true));
	}

	private static boolean isShownByMebn() {
		try {
			Class.forName(MESSAGE_OF_MEBN, false, MultiEntityBayesianNetwork.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}
}
