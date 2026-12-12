package unbbayes.prs.undo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.util.ArrayMap;

/**
 * An undoable edit to one node's explanation (issue #970), with no widget: whether it is an
 * explanation node, its explanation text and its explanation phrases. It keeps them before and
 * after as two {@link State}s and writes one back on undo and redo, then runs an optional
 * refresh so a frontend can redraw. Like {@link NodePositionEdit}.
 * <p>
 * Writing a state back gives the node a new phrase map rather than changing the one it has,
 * because clones of a node share that map.
 */
public class ExplanationEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** A node's explanation at one moment; see {@link #capture(Node)}. */
	public static final class State {
		private final int informationType;
		private final String description;
		private final List<ExplanationPhrase> phrases;

		private State(Node node) {
			this.informationType = node.getInformationType();
			this.description = node.getExplanationDescription();
			this.phrases = new ArrayList<ExplanationPhrase>();
			ArrayMap<String, ExplanationPhrase> map = node.getPhrasesMap();
			if (map != null) {
				for (String key : map.getKeys()) {
					ExplanationPhrase phrase = map.get(key);
					if (phrase != null) {
						phrases.add(copy(phrase));
					}
				}
			}
		}

		/** True if the node was an explanation node. */
		public boolean isExplanation() {
			return informationType == Node.EXPLANATION_TYPE;
		}

		/** The explanation text; may be null. */
		public String getDescription() {
			return description;
		}

		/** Copies of the phrases, in the node's order. */
		public List<ExplanationPhrase> getPhrases() {
			List<ExplanationPhrase> ret = new ArrayList<ExplanationPhrase>();
			for (ExplanationPhrase phrase : phrases) {
				ret.add(copy(phrase));
			}
			return Collections.unmodifiableList(ret);
		}

		boolean sameAs(State other) {
			if (informationType != other.informationType
					|| !(description == null ? other.description == null : description.equals(other.description))
					|| phrases.size() != other.phrases.size()) {
				return false;
			}
			for (int i = 0; i < phrases.size(); i++) {
				ExplanationPhrase a = phrases.get(i);
				ExplanationPhrase b = other.phrases.get(i);
				if (!equal(a.getNode(), b.getNode()) || a.getEvidenceType() != b.getEvidenceType()
						|| !equal(a.getPhrase(), b.getPhrase())) {
					return false;
				}
			}
			return true;
		}

		void restore(Node node) {
			node.setInformationType(informationType);
			node.setExplanationDescription(description);
			node.setPhrasesMap(phraseMap(phrases));
		}
	}

	private static boolean equal(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}

	private static ExplanationPhrase copy(ExplanationPhrase phrase) {
		return new ExplanationPhrase(phrase.getPhrase(), phrase.getNode(), phrase.getEvidenceType());
	}

	/** A new phrase map holding copies of {@code phrases}, keyed by node name. */
	public static ArrayMap<String, ExplanationPhrase> phraseMap(List<ExplanationPhrase> phrases) {
		ArrayMap<String, ExplanationPhrase> map = new ArrayMap<String, ExplanationPhrase>();
		for (ExplanationPhrase phrase : phrases) {
			map.put(phrase.getNode(), copy(phrase));
		}
		return map;
	}

	/** The node's explanation now, to pass to {@link #between} after changing it. */
	public static State capture(Node node) {
		return new State(node);
	}

	private final transient Node node;
	private final State before;
	private final State after;
	private final String name;
	private final transient Runnable refresh;

	private ExplanationEdit(Node node, State before, State after, String name, Runnable refresh) {
		this.node = node;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * The edit that took {@code node} from {@code before} to its explanation now, or null if
	 * nothing changed.
	 *
	 * @param node    the node, already changed
	 * @param before  its explanation before, from {@link #capture(Node)}
	 * @param name    the edit's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 */
	public static ExplanationEdit between(Node node, State before, String name, Runnable refresh) {
		State after = new State(node);
		if (after.sameAs(before)) {
			return null;
		}
		return new ExplanationEdit(node, before, after, name, refresh);
	}

	/** The node changed. */
	public Node getNode() {
		return node;
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		apply(before);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		apply(after);
	}

	private void apply(State state) {
		try {
			state.restore(node);
		} finally {
			if (refresh != null) {
				refresh.run();
			}
		}
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
