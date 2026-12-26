package unbbayes.gui;

import java.awt.Component;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

import javax.swing.JOptionPane;

/**
 * What is asked before a network with numeric nodes is saved or closed (issue #4031), so that nobody loses lines or a text
 * without a word:
 * <ul>
 * <li>before saving, if something is marked, because a file has what the network has;</li>
 * <li>before closing, if only what is marked isn't in the file.</li>
 * </ul>
 * See "When something is wrong" in docs/design/numeric-nodes.md.
 */
final class SaveQuestions {

	/** The question names this many nodes, so that it fits on the screen. */
	private static final int NAMED = 5;

	private final Component parent;
	private final ResourceBundle resource;
	/** what was marked when a file was written after <i>Save anyway</i> */
	private final Map<NetworkWindow, List<MarkedLines>> savedAnyway = new WeakHashMap<NetworkWindow, List<MarkedLines>>();
	/** whether the last question about saving ended with <i>Correct first</i> */
	private boolean correcting;

	/** @param parent what the questions are shown over */
	SaveQuestions(Component parent, ResourceBundle resource) {
		this.parent = parent;
		this.resource = resource;
	}

	/**
	 * Asks before a file gets less than the user sees. After <i>Save anyway</i> the question comes again only when what is marked
	 * has changed, or when the window closes after saving, because then it is lost.
	 * @param closes whether the window closes once it is saved
	 * @return whether to save; if not, the first place to correct is shown
	 */
	boolean savesWithMarks(NetworkWindow window, boolean closes) {
		correcting = false;
		List<MarkedLines> marked = window.getMarkedLines();
		if (marked.isEmpty() || !closes && isSame(marked, savedAnyway.get(window))) {
			return true;
		}
		StringBuilder message = new StringBuilder(resource.getString("saveMarked")).append("\n\n");
		for (MarkedLines each : marked.subList(0, Math.min(NAMED, marked.size()))) {
			message.append("    ").append(each.getWhatIsSaved()).append('\n');
		}
		if (marked.size() > NAMED) {
			message.append("    ").append(GraphPane.text("pasteMore", marked.size() - NAMED)).append('\n');
		}
		message.append('\n').append(resource.getString(closes ? "saveMarkedLost" : "saveMarkedStays"));
		// Esc and the button that closes the question save nothing, but only the button goes to the place
		int answer = ask("saveMarkedTitle", message.toString(), "saveCorrectFirst", "saveAnyway");
		if (answer == 0) {
			correcting = true;
			window.showMarkedLines();
		}
		return answer == 1;
	}

	/** Remembers what was marked when the window was written to a file, so that saving again doesn't ask about the same. */
	void saved(NetworkWindow window) {
		savedAnyway.put(window, window.getMarkedLines());
	}

	/** @return whether the last {@link #savesWithMarks} brought the user to a place to correct, which then needs their whole attention */
	boolean isCorrecting() {
		return correcting;
	}

	/**
	 * Asks before a window closes whose file lacks only what is marked.
	 * @return whether to close it; if the user wants to correct it, the first place is shown
	 */
	boolean closesWithMarks(NetworkWindow window) {
		String lacks = getWhatFileLacks(window);
		if (lacks == null) {
			return true;
		}
		int answer = ask("closeMarkedTitle", lacks, "saveCorrectFirst", "closeAnyway", "closeCancel");
		if (answer == 0) {
			window.showMarkedLines();
		}
		return answer == 1;
	}

	/** @return a sentence about what is marked, which no file has; null if nothing is marked */
	String getWhatFileLacks(NetworkWindow window) {
		List<MarkedLines> marked = window.getMarkedLines();
		return marked.isEmpty() ? null
				: GraphPane.text("closeMarked", NumberEditing.together(marked.stream().map(each -> each.getNode().getName()).collect(Collectors.toList())));
	}

	private static boolean isSame(List<MarkedLines> marked, List<MarkedLines> before) {
		if (before == null || before.size() != marked.size()) {
			return false;
		}
		for (int i = 0; i < marked.size(); i++) {
			if (!marked.get(i).isSameAs(before.get(i))) {
				return false;
			}
		}
		return true;
	}

	/** @return which button, the first being the main one; negative for Esc and the button that closes the question */
	private int ask(String title, String message, String... buttons) {
		Object[] words = new Object[buttons.length];
		for (int i = 0; i < words.length; i++) {
			words[i] = resource.getString(buttons[i]);
		}
		return JOptionPane.showOptionDialog(parent, message, resource.getString(title), JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, words, words[0]);
	}
}
