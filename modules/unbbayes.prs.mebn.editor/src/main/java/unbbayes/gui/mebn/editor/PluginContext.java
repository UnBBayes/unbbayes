package unbbayes.gui.mebn.editor;

import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import unbbayes.gui.mebn.plugin.CanvasDropHandler;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextAware;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ReservedWordException;

/**
 * The {@link EditorContext} of one editor. It checks what a plug-in asks and passes it on; a plug-in's error in a listener
 * or a drop handler ends there, so that it can't stop the editor or the other plug-ins.
 */
final class PluginContext implements EditorContext {

	/** What the editor does for its plug-ins. The model may be changed when these are called. */
	interface Host {

		void show(MFrag mfrag);

		void select(Node node);

		/** Brings everything up to date after the model was changed, and selects a node, or keeps the selection if it is null. */
		void changed(Node select);

		void openTable(ResidentNode node);

		void say(String text);

		/** @return the middle of what the canvas shows, as a place in the model */
		Point middle();

		void note(String lead, String text);

		void showEntities();
	}

	private final EditorController controller;
	private final Words words;
	private final Host host;
	// copies when they change, because a listener may remove itself while it is told
	private final List<EditorContextListener> listeners = new CopyOnWriteArrayList<EditorContextListener>();
	private final List<CanvasDropHandler> dropHandlers = new CopyOnWriteArrayList<CanvasDropHandler>();
	private boolean paused;

	PluginContext(EditorController controller, Words words, Host host) {
		this.controller = controller;
		this.words = words;
		this.host = host;
	}

	@Override
	public MultiEntityBayesianNetwork getModel() {
		return controller.getModel();
	}

	@Override
	public MFrag getCurrentMFrag() {
		return controller.getCurrentMFrag();
	}

	@Override
	public List<Node> getSelectedNodes() {
		return Collections.unmodifiableList(new ArrayList<Node>(controller.getSelectedNodes()));
	}

	@Override
	public void showMFrag(MFrag mfrag) {
		if (getModel().getDomainMFragList().contains(mfrag)) {
			host.show(mfrag);
		}
	}

	@Override
	public void selectNode(Node node) {
		host.select(node);
	}

	@Override
	public void addNode(Node node, double x, double y) throws MEBNException {
		checkNotPaused();
		if (node instanceof IMEBNPluginNode
				&& controller.getPluginNodeManager().getPluginNodeInformation(node.getClass()) == null) {
			throw new IllegalArgumentException("No plug-in has registered " + node.getClass() + ", so it can't be drawn");
		}
		setContext(node, this);
		boolean added = false;
		try {
			controller.getModelController().addNode(node, x, y);
			added = true;
		} catch (IllegalArgumentException e) {
			String problem = Names.problem(node.getName(), words);
			if (problem != null) {
				throw new MEBNException(problem, e);
			}
			throw e;
		} catch (DuplicatedNameException e) {
			throw new MEBNException(words.get("nameTaken", node.getName()), e);
		} catch (ReservedWordException e) {
			throw new MEBNException(words.get("nameReserved", node.getName()), e);
		} finally {
			if (!added) {
				setContext(node, null);
			}
		}
		host.changed(node);
	}

	@Override
	public void addNode(Node node) throws MEBNException {
		Point middle = host.middle();
		addNode(node, middle.x, middle.y);
	}

	/** Tells a node which editor it is in, if it wants to know. */
	static void setContext(Node node, EditorContext context) {
		if (node instanceof EditorContextAware) {
			((EditorContextAware) node).setEditorContext(context);
		}
	}

	@Override
	public void edit(Runnable change) {
		checkNotPaused();
		try {
			controller.editElsewhere(change);
		} finally {
			host.changed(null); // it may have changed something before it failed
		}
	}

	private void checkNotPaused() {
		if (paused) {
			throw new IllegalStateException(words.get("editingPaused"));
		}
	}

	@Override
	public void openTable(ResidentNode node) {
		host.openTable(node);
	}

	@Override
	public void say(String text) {
		host.say(text);
	}

	@Override
	public void showNote(String lead, String text) {
		host.note(lead, text);
	}

	@Override
	public void showEntities() {
		host.showEntities();
	}

	@Override
	public boolean isEditingPaused() {
		return paused;
	}

	@Override
	public void addListener(EditorContextListener listener) {
		listeners.add(listener);
	}

	@Override
	public void removeListener(EditorContextListener listener) {
		listeners.remove(listener);
	}

	@Override
	public void addDropHandler(CanvasDropHandler handler) {
		dropHandlers.add(handler);
	}

	@Override
	public void removeDropHandler(CanvasDropHandler handler) {
		dropHandlers.remove(handler);
	}

	// ---- for the editor ----

	/** Forgets every listener and drop handler: the plug-ins are loaded again, and their new objects and the nodes add theirs. */
	void forgetPlugins() {
		listeners.clear();
		dropHandlers.clear();
	}

	void setEditingPaused(boolean paused) {
		if (this.paused != paused) {
			this.paused = paused;
			tell(EditorContextListener::editingPausedChanged);
		}
	}

	/** Tells every listener, also after one of them fails. */
	void tell(Consumer<EditorContextListener> what) {
		for (EditorContextListener listener : listeners) {
			try {
				what.accept(listener);
			} catch (RuntimeException | LinkageError e) {
				e.printStackTrace();
			}
		}
	}

	/** @return whether something in one of these forms can be dropped on the canvas now */
	boolean canDrop(DataFlavor[] flavors) {
		return handlerOf(flavors) != null;
	}

	private CanvasDropHandler handlerOf(DataFlavor[] flavors) {
		if (!paused && getCurrentMFrag() != null) {
			for (CanvasDropHandler handler : dropHandlers) {
				try {
					if (handler.accepts(flavors)) {
						return handler;
					}
				} catch (RuntimeException | LinkageError e) {
					e.printStackTrace();
				}
			}
		}
		return null;
	}

	/** @return whether a plug-in used what was dropped */
	boolean drop(Transferable data, double x, double y) {
		CanvasDropHandler handler = handlerOf(data.getTransferDataFlavors());
		try {
			return handler != null && handler.drop(data, x, y);
		} catch (Exception | LinkageError e) {
			failed(e);
			return false;
		}
	}

	/** Shows why something a plug-in did failed. The message of a fault in the code isn't for the user. */
	void failed(Throwable e) {
		if (!(e instanceof MEBNException)) { // such as a name that is taken: no fault of the plug-in
			e.printStackTrace();
		}
		boolean fault = e instanceof RuntimeException || e instanceof Error;
		say(fault || e.getMessage() == null || e.getMessage().isEmpty() ? words.get("pluginError") : e.getMessage());
	}
}
