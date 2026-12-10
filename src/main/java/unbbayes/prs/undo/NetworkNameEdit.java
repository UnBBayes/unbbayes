package unbbayes.prs.undo;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Network;

/**
 * An undoable edit that renamed a network (issue #1262), with no widget: it keeps the name before
 * and after, writes one of them back on undo and redo, then runs an optional refresh so a frontend
 * can redraw. Like {@link NodeColorEdit}.
 */
public class NetworkNameEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Network network;
	private final String before;
	private final String after;
	private final String name;
	private final transient Runnable refresh;

	private NetworkNameEdit(Network network, String before, String after, String name, Runnable refresh) {
		this.network = network;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * The edit that took {@code network} from {@code before} to its name now, or null if the name
	 * did not change.
	 *
	 * @param network the network, already renamed
	 * @param before  its name before
	 * @param name    the edit's name in the Edit menu, e.g. "Network Name"
	 * @param refresh run after each undo and redo; may be null
	 */
	public static NetworkNameEdit between(Network network, String before, String name, Runnable refresh) {
		String after = network.getName();
		if (after == null ? before == null : after.equals(before)) {
			return null;
		}
		return new NetworkNameEdit(network, before, after, name, refresh);
	}

	/** The network renamed. */
	public Network getNetwork() {
		return network;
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

	private void apply(String text) {
		try {
			network.setName(text);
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
