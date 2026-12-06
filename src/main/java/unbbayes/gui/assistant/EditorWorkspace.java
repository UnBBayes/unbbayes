package unbbayes.gui.assistant;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.StepUndo;
import unbbayes.prs.Node;
import unbbayes.assistant.Workspace;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The assistant's tools on the network open in an editor window (issue #489).
 * <ul>
 * <li><b>Reads</b> run on a copy of the network, made on the Swing thread, so a query never
 * compiles, resets or clears evidence in the user's window.</li>
 * <li><b>Edits</b> the user applied run on the Swing thread, on the window's network, and go
 * into the canvas's own undo history as one step; the canvas is redrawn after each change and
 * after each undo or redo of it.</li>
 * </ul>
 */
public class EditorWorkspace implements Workspace {

	private final NetworkWindow window;
	private final ActionRegistry registry;
	private UndoableEdit lastApplied;

	/**
	 * @param window   the editor window; its network must be a {@link ProbabilisticNetwork}
	 *                 (see {@link #supports})
	 * @param registry the actions
	 */
	public EditorWorkspace(NetworkWindow window, ActionRegistry registry) {
		this.window = window;
		this.registry = registry;
	}

	/** True if the assistant can work on this window's network (BNs and influence diagrams). */
	public static boolean supports(NetworkWindow window) {
		return window != null && window.getNet() instanceof ProbabilisticNetwork;
	}

	/** The window. */
	public NetworkWindow getWindow() {
		return window;
	}

	/** True if the window is in edit mode, where applied changes are allowed. */
	public boolean isEditable() {
		return !window.isCompiled();
	}

	public ActionResult read(String action, JSONObject args) {
		final ProbabilisticNetwork copy;
		try {
			copy = onSwingThread(new Callable<ProbabilisticNetwork>() {
				public ProbabilisticNetwork call() throws Exception {
					return copy((ProbabilisticNetwork) window.getNet());
				}
			});
		} catch (Exception e) {
			return ActionResult.failed(action, new ActionException(ActionException.INTERNAL,
					"could not copy the network to read it: " + e.getMessage(), null, e));
		}
		return registry.run(new NetworkSession(copy, new UndoManager(), null), action, args);
	}

	public ActionResult apply(final JSONArray calls, final String stepName) {
		try {
			return onSwingThread(new Callable<ActionResult>() {
				public ActionResult call() {
					if (!isEditable()) {
						return ActionResult.failed("batch", new ActionException(ActionException.INVALID_ARGUMENTS,
								"the network is compiled; switch to edit mode to change it"));
					}
					final GraphPane canvas = window.getGraphPane();
					Runnable redraw = new Runnable() {
						public void run() {
							window.getNetworkController().unselectAll();
							canvas.update();
							canvas.repaint();
						}
					};
					NetworkSession session = new NetworkSession((ProbabilisticNetwork) window.getNet(),
							canvas.getUndoManager(), redraw);
					JSONObject args = new JSONObject().put("actions", calls);
					if (stepName != null) {
						args.put("name", stepName);
					}
					ActionResult result = registry.run(session, "batch", args);
					lastApplied = result.isOk() ? session.getLastStep() : null;
					if (result.isOk()) {
						select(touchedNodes(result));
					}
					return result;
				}
			});
		} catch (Exception e) {
			return ActionResult.failed("batch",
					new ActionException(ActionException.INTERNAL, "could not apply: " + e.getMessage(), null, e));
		}
	}

	public UndoableEdit lastApplied() {
		return lastApplied;
	}

	public boolean undo(final UndoableEdit step) {
		return history(step, true);
	}

	public boolean redo(final UndoableEdit step) {
		return history(step, false);
	}

	/** Undoes or redoes {@code step} in the canvas's history, on the Swing thread, and redraws. */
	private boolean history(final UndoableEdit step, final boolean undo) {
		try {
			return onSwingThread(new Callable<Boolean>() {
				public Boolean call() {
					if (!isEditable()) {
						return false; // the canvas's history belongs to edit mode
					}
					GraphPane canvas = window.getGraphPane();
					boolean ret = undo ? StepUndo.undo(canvas.getUndoManager(), step)
							: StepUndo.redo(canvas.getUndoManager(), step);
					canvas.update();
					canvas.repaint();
					return ret;
				}
			});
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * The nodes a batch created or changed, by their real names, from its results: a node's
	 * {@code name}, an edge's {@code from} and {@code to}, a table's {@code node}. Removed nodes
	 * are gone, so they are left out by {@link #select}.
	 */
	static Set<String> touchedNodes(ActionResult batch) {
		Set<String> ret = new LinkedHashSet<String>();
		JSONArray results = batch.getData() == null ? null : batch.getData().optJSONArray("results");
		for (int i = 0; results != null && i < results.length(); i++) {
			JSONObject data = results.getJSONObject(i).optJSONObject("data");
			if (data == null) {
				continue;
			}
			for (String key : new String[] { "name", "from", "to", "node" }) {
				Object value = data.opt(key);
				if (value instanceof String) {
					ret.add((String) value);
				}
			}
		}
		return ret;
	}

	/**
	 * Selects the named nodes on the canvas, so the user sees what the assistant changed (issue
	 * #702). Must run on the Swing thread, after the canvas has its shapes.
	 */
	private void select(Set<String> names) {
		GraphPane canvas = window.getGraphPane();
		for (String name : names) {
			Node node = window.getNet().getNode(name);
			if (node != null && canvas.getNodeUShape(node) != null) {
				canvas.selectNode(node);
			}
		}
		canvas.repaint();
	}

	/** A copy of {@code network}, through a temporary Hugin .net file (names, states, tables). */
	static ProbabilisticNetwork copy(ProbabilisticNetwork network) throws IOException {
		File file = File.createTempFile("unbbayes-assistant-", ".net");
		try {
			NetIO io = new NetIO();
			io.save(file, network);
			return (ProbabilisticNetwork) io.load(file);
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException(e.getMessage(), e);
		} finally {
			if (!file.delete()) {
				file.deleteOnExit();
			}
		}
	}

	/** Runs {@code work} on the Swing thread and waits for it. */
	static <T> T onSwingThread(final Callable<T> work) throws Exception {
		if (SwingUtilities.isEventDispatchThread()) {
			return work.call();
		}
		final AtomicReference<T> result = new AtomicReference<T>();
		final AtomicReference<Exception> failure = new AtomicReference<Exception>();
		try {
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					try {
						result.set(work.call());
					} catch (Exception e) {
						failure.set(e);
					}
				}
			});
		} catch (InvocationTargetException e) {
			throw new IOException(e.getCause());
		}
		if (failure.get() != null) {
			throw failure.get();
		}
		return result.get();
	}
}
