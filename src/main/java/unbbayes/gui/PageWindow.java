package unbbayes.gui;

/**
 * A window that is a page, not a model, such as a plug-in's page for starting a new one (#4747). Mark a
 * {@link unbbayes.util.extension.UnBBayesModule} with it and:
 * <ul>
 * <li><i>Save</i> and <i>Save as</i> are off while it is in front, with {@link #getSaveOffReason()} as <i>Save</i>'s
 * tooltip;</li>
 * <li>only one window of its class is open: adding another goes to the one that is there.</li>
 * </ul>
 * The module keeps the default {@link unbbayes.util.extension.UnBBayesModule#hasUnsavedChanges()}. Closing it asks
 * nothing, unless {@link #getCloseQuestion()} gives a question.
 */
public interface PageWindow {

	/**
	 * The client property by which a page says that what it was working on is ready: one sentence, or null. In the new
	 * window, the page's tab then has a dot, and the sentence as its tooltip, and the status line of the tab in front says the sentence. It is cleared when
	 * the page's tab is in front, at once if it is there already.
	 */
	String READY = "unbbayes.ready";

	/** @return what <i>Save</i>'s tooltip says about why this page isn't saved, or null for no tooltip */
	default String getSaveOffReason() {
		return null;
	}

	/**
	 * @return what to ask before the page closes, or before the program ends, when that would lose what was done in it;
	 *         null to ask nothing
	 */
	default CloseQuestion getCloseQuestion() {
		return null;
	}

	/** A question with a button that says what it does, next to <i>Cancel</i>, which has the focus. */
	final class CloseQuestion {
		private final String title, text, leave;

		public CloseQuestion(String title, String text, String leave) {
			this.title = title;
			this.text = text;
			this.leave = leave;
		}

		/** @return the dialog's title, the question itself */
		public String getTitle() {
			return title;
		}

		/** @return what would be lost */
		public String getText() {
			return text;
		}

		/** @return the label of the button that goes on */
		public String getLeave() {
			return leave;
		}
	}
}
