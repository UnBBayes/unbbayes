package unbbayes.actions;

import java.util.ArrayList;
import java.util.List;

import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * {@code undo} and {@code redo} (issue #486): the session's undo history, which in the editor
 * is the editor's own, so these take back edits made with the mouse too.
 */
public final class HistoryActions {

	private HistoryActions() {
	}

	/** Every action of this class. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new Undo());
		ret.add(new Redo());
		return ret;
	}

	/** {@code undo}. */
	static final class Undo extends AbstractAction {
		Undo() {
			super("undo", "Takes back the last edit to the network, like Edit > Undo. Evidence the edit "
					+ "removed or moved comes back; evidence set since is kept.",
					Schema.object(), false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			UndoManager undo = session.getUndoManager();
			if (session.isGroupOpen() || !undo.canUndo()) {
				throw new ActionException(ActionException.NOTHING_TO_UNDO, "there is nothing to undo");
			}
			String name = session.getUndoName();
			try {
				undo.undo();
			} catch (CannotUndoException e) {
				throw new ActionException(ActionException.INTERNAL, "could not undo: " + NetworkSession.describe(e),
						null, e);
			}
			return done(session, getName(), name);
		}
	}

	/** {@code redo}. */
	static final class Redo extends AbstractAction {
		Redo() {
			super("redo", "Does again the last edit that undo took back, like Edit > Redo.", Schema.object(), false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			UndoManager undo = session.getUndoManager();
			if (session.isGroupOpen() || !undo.canRedo()) {
				throw new ActionException(ActionException.NOTHING_TO_UNDO, "there is nothing to redo");
			}
			String name = session.getRedoName();
			try {
				undo.redo();
			} catch (CannotRedoException e) {
				throw new ActionException(ActionException.INTERNAL, "could not redo: " + NetworkSession.describe(e),
						null, e);
			}
			return done(session, getName(), name);
		}
	}

	/** After undo or redo: the tree is stale and some evidence may no longer fit. */
	private static ActionResult done(NetworkSession session, String action, String name) {
		session.invalidate();
		List<String> notes = session.pruneEvidence();
		JSONObject data = new JSONObject().put("edit", name).put("notes", new JSONArray(notes));
		return ActionResult.ok(action, (action.equals("undo") ? "Undid " : "Redid ") + name + "." + (notes.isEmpty() ? "" : " " + String.join(" ", notes)), data, false);
	}
}
