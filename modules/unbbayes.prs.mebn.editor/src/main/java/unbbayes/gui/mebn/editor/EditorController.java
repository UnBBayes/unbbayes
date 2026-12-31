package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.controller.NetworkController;
import unbbayes.controller.mebn.MFragCommands;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.CycleFoundException;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.util.mebn.extension.manager.MEBNPluginNodeManager;

/**
 * What the canvas asks of its window: the MFrag it draws, the commands that edit it, and what is selected. The commands
 * themselves are in {@link ModelController}, which the classic editor uses too.
 * <p>
 * The selection is a list of nodes of the current MFrag, or, when no node is selected, the MFrag or the model. The
 * canvas reports it in steps (first nothing, then each node), so the listener is told once, after the event that
 * changed it.
 */
class EditorController extends NetworkController implements MFragCommands {

	private final ModelController commands;
	private final Runnable listener;
	/** What the canvas draws when the model has no MFrag. */
	private final Graph nothing = new ProbabilisticNetwork("");
	/** Compared by identity: two nodes with the same name, such as a variable and a resident node, are equal. */
	private final List<Node> selected = new ArrayList<Node>();
	private boolean modelSelected;
	private boolean told = true;
	private boolean edited;
	/** Whether something changed that isn't a step of <i>Undo</i>. */
	private boolean editedForGood;
	private boolean renamed;
	private Consumer<ResidentNode> beforeDeleting = node -> { };

	/** @param listener is told on the interface thread when the selection, the MFrag that is drawn or the model has changed */
	EditorController(MultiEntityBayesianNetwork model, Runnable listener) {
		this.commands = new ModelController(model);
		this.listener = listener;
	}

	/** @param action is given each resident node before it is deleted, from the canvas or the side bar, or after a plug-in deleted it */
	void beforeDeleting(Consumer<ResidentNode> action) {
		beforeDeleting = action;
	}

	private void delete(Object element) {
		if (element instanceof ResidentNode) {
			beforeDeleting.accept((ResidentNode) element);
		}
		NodeFormulaTree condition = element instanceof ContextNode ? ((ContextNode) element).getFormulaTree() : null;
		commands.delete(element);
		if (condition != null) {
			condition.forget(); // nothing here brings it back: the clipboard has a copy of its own (#3580)
		}
	}

	ModelController getModelController() {
		return commands;
	}

	MultiEntityBayesianNetwork getModel() {
		return commands.getModel();
	}

	/** @return the selected nodes, in the order they were selected; empty when none is */
	List<Node> getSelectedNodes() {
		return Collections.unmodifiableList(selected);
	}

	/** @return the selected node, if it is the only one; else the MFrag that is drawn; or the model */
	Object getSelection() {
		if (selected.size() == 1) {
			return selected.get(0);
		}
		MFrag mfrag = getCurrentMFrag();
		return modelSelected || mfrag == null ? getModel() : mfrag;
	}

	/** Selects the model itself. The MFrag that is drawn stays. */
	void selectModel() {
		selected.clear();
		modelSelected = true;
		changed();
	}

	/** Makes an MFrag the current one, with no node selected. The canvas must be drawn again. */
	void setCurrentMFrag(MFrag mfrag) {
		getModel().setCurrentMFrag(mfrag);
		unselectAll();
	}

	/** @return whether something in the model was edited that <i>Undo</i> can't take back, since the last time this was asked */
	boolean takeEditedForGood() {
		boolean was = editedForGood;
		editedForGood = false;
		return was;
	}

	/** @return whether the model was edited since the last time this was asked */
	boolean takeEdited() {
		boolean was = edited;
		edited = false;
		return was;
	}

	/** @return whether the canvas must be drawn again, because a name it may show was changed from outside it */
	boolean takeRenamed() {
		boolean was = renamed;
		renamed = false;
		return was;
	}

	/** @return what the user wrote about the model, an MFrag or a node; a new node's description is its name, which says nothing */
	static String getDescription(Object element) {
		String text = element instanceof MFrag ? ((MFrag) element).getDescription()
				: element instanceof Node ? ((Node) element).getDescription()
						: ((MultiEntityBayesianNetwork) element).getDescription();
		return text == null || text.equals(RenameField.nameOf(element)) ? "" : text;
	}

	static void setDescription(Object element, String text) {
		if (element instanceof MFrag) {
			((MFrag) element).setDescription(text);
		} else if (element instanceof Node) {
			((Node) element).setDescription(text);
		} else {
			((MultiEntityBayesianNetwork) element).setDescription(text);
		}
	}

	/**
	 * Gives the model, an MFrag, a resident node or a variable another name.
	 *
	 * @return the tables that a resident node's or variable's new name changes, and those it can't; null for the model or an MFrag
	 * @throws DuplicatedNameException if something in the model has the name
	 * @throws ReservedWordException   if the file format or the knowledge base uses the word
	 */
	LpdRename rename(Object element, String name) throws DuplicatedNameException, ReservedWordException {
		LpdRename tables = null;
		boolean described = !(element instanceof Node) || !((Node) element).getName().equals(((Node) element).getDescription());
		if (element instanceof MFrag) {
			commands.renameMFrag((MFrag) element, name);
		} else if (element instanceof ResidentNode) {
			tables = commands.renameResidentNodeAndTables((ResidentNode) element, name);
		} else if (element instanceof OrdinaryVariable) {
			tables = commands.renameOrdinaryVariableAndTables((OrdinaryVariable) element, name);
		} else {
			commands.renameMTheory(name);
		}
		if (!described) { // still only its name, not a text about it
			((Node) element).setDescription(((Node) element).getName());
		}
		renamed = true;
		edited();
		return tables;
	}

	/** Removes an MFrag with its nodes. If it was the current one, another takes its place. */
	void deleteMFrag(MFrag mfrag) {
		// one by one: input nodes elsewhere forget the residents, and the names are free again
		for (Node node : new ArrayList<Node>(mfrag.getNodes())) {
			if (node instanceof IMultiEntityNode) {
				delete(node);
			}
		}
		commands.removeMFrag(mfrag);
		edited = true;
		editedForGood = true;
		unselectAll();
	}

	/**
	 * Something else than these commands changed the model. The selection forgets the nodes that are gone, and if the MFrag that
	 * was drawn is gone, the first of the others takes its place.
	 */
	void editedElsewhere() {
		if (!getModel().getDomainMFragList().contains(getCurrentMFrag())) {
			getModel().setCurrentMFrag(
					getModel().getDomainMFragList().isEmpty() ? null : getModel().getDomainMFragList().get(0));
		}
		MFrag mfrag = getCurrentMFrag();
		selected.removeIf(node -> mfrag == null || mfrag.getNodes().stream().noneMatch(one -> one == node));
		renamed = true;
		edited();
	}

	/** Runs a change that something else makes, and tells {@link #beforeDeleting} of the resident nodes that went with it. */
	void editElsewhere(Runnable change) {
		List<ResidentNode> before = residents();
		try {
			change.run();
		} finally {
			List<ResidentNode> after = residents();
			for (ResidentNode node : before) {
				if (after.stream().noneMatch(one -> one == node)) {
					beforeDeleting.accept(node);
				}
			}
		}
	}

	/** @return the resident nodes of every MFrag */
	List<ResidentNode> residents() {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : getModel().getDomainMFragList()) {
			found.addAll(mfrag.getResidentNodeList());
		}
		return found;
	}

	/**
	 * The listener runs after the event that edits the model, so this may be called before the edit is done. That holds only
	 * while no command opens a dialog in the middle of an edit: a dialog runs the events that wait, the listener's too.
	 */
	private void edited() {
		edited = true;
		editedForGood = true;
		changed();
	}

	/** @return whether something changed that no step of <i>Undo</i> takes back, and the editor hasn't heard of it */
	boolean isEditedForGood() {
		return editedForGood;
	}

	/** Takes back what a command said of this: its change is a step of <i>Undo</i>. @param before what was so before the command */
	void keepSteps(boolean before) {
		editedForGood = before;
	}

	/** A resident node was changed, or changed back, by a step of <i>Undo</i>. Its name and its arcs are the same. */
	void editedByStep() {
		edited = true;
		renamed = true; // the canvas shows its states or its limits
		changed();
	}

	private void changed() {
		if (told) {
			told = false;
			SwingUtilities.invokeLater(() -> {
				told = true;
				listener.run();
			});
		}
	}

	// ---- what the canvas asks of a controller ----

	@Override
	public Graph getGraph() {
		MFrag mfrag = getCurrentMFrag();
		return mfrag == null ? nothing : mfrag;
	}

	/** @return null: an MFrag isn't a Bayesian network */
	@Override
	public SingleEntityNetwork getSingleEntityNetwork() {
		return null;
	}

	/** @return null: the classic window isn't there */
	@Override
	public NetworkWindow getScreen() {
		return null;
	}

	@Override
	public void selectNode(Node node) {
		if (node != null && selected.stream().noneMatch(one -> one == node)) {
			selected.add(node);
		}
		modelSelected = false;
		changed();
	}

	@Override
	public void unselectAll() {
		selected.clear();
		modelSelected = false;
		changed();
	}

	@Override
	public Node getSelectedNode() {
		return selected.isEmpty() ? null : selected.get(selected.size() - 1);
	}

	@Override
	public boolean insertEdge(Edge edge) throws Exception {
		edited();
		return commands.insertEdge(edge);
	}

	@Override
	public void deleteSelected(Object element) {
		delete(element);
		selected.removeIf(one -> one == element);
		edited();
	}

	// ---- the commands ----

	@Override
	public MFrag getCurrentMFrag() {
		return getModel().getCurrentMFrag();
	}

	@Override
	public void insertDomainMFrag() {
		commands.insertMFrag();
		edited = true;
		editedForGood = true;
		unselectAll();
	}

	@Override
	public Node insertContextNode(double x, double y) throws MFragDoesNotExistException {
		edited();
		return commands.insertContextNode(x, y);
	}

	@Override
	public Node insertResidentNode(double x, double y) throws MFragDoesNotExistException {
		edited();
		return commands.insertResidentNode(x, y);
	}

	@Override
	public Node insertInputNode(double x, double y) throws MFragDoesNotExistException {
		edited();
		return commands.insertInputNode(x, y);
	}

	@Override
	public OrdinaryVariable insertOrdinaryVariable(double x, double y) throws MFragDoesNotExistException {
		edited();
		return commands.insertOrdinaryVariable(x, y);
	}

	@Override
	public void setInputInstanceOf(InputNode input, ResidentNode resident)
			throws CycleFoundException, OVDontIsOfTypeExpected, ArgumentNodeAlreadySetException {
		input.setInputInstanceOf(resident);
		edited();
	}

	/** The side bar and the inspector read a node's arguments when they show it, so there is nothing to bring up to date. */
	@Override
	public void updateArgumentsOfObject(Object node) {
		edited();
	}

	/** @return the plug-ins' node types: the canvas draws one that is in the model, also a type that this editor doesn't offer */
	@Override
	public MEBNPluginNodeManager getPluginNodeManager() {
		return MEBNPluginNodeManager.newInstance();
	}
}
