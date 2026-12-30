package unbbayes.gui.mebn.plugin;

import java.util.Objects;

import unbbayes.prs.Node;

/**
 * One note of {@link ModelNotes}: a heading and a sentence, and if wanted a link to a node and a button.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class ModelNote {

	private final String heading;
	private final String sentence;
	private final Node node;
	private final String button;
	private final Runnable action;

	public ModelNote(String heading, String sentence) {
		this(Objects.requireNonNull(heading), Objects.requireNonNull(sentence), null, null, null);
	}

	private ModelNote(String heading, String sentence, Node node, String button, Runnable action) {
		this.heading = heading;
		this.sentence = sentence;
		this.node = node;
		this.button = button;
		this.action = action;
	}

	/** @return this note with a link that shows the node */
	public ModelNote about(Node node) {
		return new ModelNote(heading, sentence, node, button, action);
	}

	/** @return this note with a button, such as <i>Details</i>; the action runs on the interface thread */
	public ModelNote with(String button, Runnable action) {
		return new ModelNote(heading, sentence, node, Objects.requireNonNull(button), Objects.requireNonNull(action));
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
