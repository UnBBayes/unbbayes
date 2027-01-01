package unbbayes.gui.mebn.plugin;

import java.util.Objects;

import unbbayes.prs.Node;

/**
 * One note of {@link ModelNotes}: a heading and a sentence, and if wanted a link to a node and a button.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class ModelNote {

	private final boolean warning;
	private final boolean missing;
	private final String heading;
	private final String sentence;
	private final Node node;
	private final String button;
	private final Runnable action;

	public ModelNote(String heading, String sentence) {
		this(Objects.requireNonNull(heading), Objects.requireNonNull(sentence), null, null, null, false, false);
	}

	private ModelNote(String heading, String sentence, Node node, String button, Runnable action, boolean warning,
			boolean missing) {
		this.heading = heading;
		this.sentence = sentence;
		this.node = node;
		this.button = button;
		this.action = action;
		this.warning = warning;
		this.missing = missing;
	}

	/** @return this note with a link that shows the node */
	public ModelNote about(Node node) {
		return new ModelNote(heading, sentence, node, button, action, warning, missing);
	}

	/** @return this note with a button, such as <i>Details</i>; the action runs on the interface thread */
	public ModelNote with(String button, Runnable action) {
		return new ModelNote(heading, sentence, node, Objects.requireNonNull(button), Objects.requireNonNull(action), warning,
				missing);
	}

	/** @return this note as a warning, which the editor shows in a box of its own: something was lost or may be wrong */
	public ModelNote asWarning() {
		return new ModelNote(heading, sentence, node, button, action, true, missing);
	}

	/**
	 * @return this note as a warning about something that is <i>missing in the file</i> that was read: saving over that file
	 *         would lose it for good, so the editor asks before the first save over it
	 */
	public ModelNote asMissing() {
		return new ModelNote(heading, sentence, node, button, action, true, true);
	}

	/** @return whether the note is about something missing in the file */
	public boolean isMissing() {
		return missing;
	}

	/** @return whether the note is a warning */
	public boolean isWarning() {
		return warning;
	}

	/**
	 * @return a line that is only a link, under the notes of a heading, for what belongs to all of them, such as
	 *         <i>Details</i>; its {@link #getSentence()} is empty
	 */
	public static ModelNote link(String heading, String words, Runnable action) {
		return new ModelNote(heading, "").with(words, action);
	}

	public String getHeading() {
		return heading;
	}

	public String getSentence() {
		return sentence;
	}

	/** @return the node to link to, or null */
	public Node getNode() {
		return node;
	}

	/** @return the button's words, or null for no button */
	public String getButton() {
		return button;
	}

	/** @return what the button does, or null */
	public Runnable getAction() {
		return action;
	}
}
