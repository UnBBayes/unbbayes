package unbbayes.gui;

import unbbayes.prs.undo.ExplanationEdit;
import unbbayes.io.NetIO;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CompoundEdit;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.geom.Point2D;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.Arrays;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.JViewport;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.undo.UndoableEdit;

import org.apache.commons.math3.util.MultidimensionalCounter.Iterator;

import unbbayes.gui.table.TableFill;
import unbbayes.actions.BinsFromCopy;
import unbbayes.actions.CaseLines;
import unbbayes.actions.NumberOrStates;
import unbbayes.actions.NumericNodes;
import unbbayes.controller.IconController;
import unbbayes.controller.NetworkController;
import unbbayes.controller.SENController;
import unbbayes.draw.IEdgeHolderShape;
import unbbayes.draw.INodeHolderShape;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeDecisionNode;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.draw.UShapeState;
import unbbayes.draw.UShapeUtilityNode;
import unbbayes.draw.extension.IPluginUShape;
import unbbayes.gui.util.Shortcuts;
import unbbayes.gui.table.extension.IProbabilityFunctionPanelBuilder;
import unbbayes.gui.util.commands.LabelUpdaterCommand;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.bn.SelectionSnapshot;
import unbbayes.gui.undo.NodeBoundsEdit;
import unbbayes.prs.undo.ArcTurnEdit;
import unbbayes.prs.undo.NodeColorEdit;
import unbbayes.prs.undo.NodeEdit;
import unbbayes.prs.undo.NodeGroupEdit;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.cpt.IProbabilityFunctionAdapter;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.TableTooLargeException;
import unbbayes.gui.table.CptTableModel;
import unbbayes.prs.bn.numeric.ParentReference;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;
import unbbayes.util.clipboard.InternalClipboard;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;
import unbbayes.util.extension.manager.CorePluginNodeManager;
import unbbayes.util.dseparation.impl.MSeparationUtility;

/**
 * This class has to draw a bayesian network. This is a <code>JPanel</code> and
 * also implements the interfaces MouseListener and MouseMotionListener, in
 * order to capture mouse events and design a bayesian network.
 * 
 * @author Michael S. Onishi
 * @author Rommel N. Carvalho
 * @since June 27, 2001
 * 
 * @author Young
 * @version April 13, 2009 : JPanel Modified by Young.
 * 
 * @author cardialfly
 * @version June 18, 2020 : added label handler
 *          ({@link #getLabelUpdaterChain()}).
 */
public class GraphPane extends UCanvas {
	/** Move y pixels to the new node. */

	/** Move x pixels to the new node. */

	private static final int DEFAULT_DIMENSION = 1500;

	private static final int DEFAULT_WIDTH = 600;

	private static final int DEFAULT_HEIGH = 800;

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	// by young4
	// public NetworkController controller;
	public List<Edge> edgeList;

	// TODO Substituir essa lista de n�s por generics como est� acima com a
	// lista de Edge. Fazer isso em todo lugar que for necess�rio, at� que se
	// possa exluir o NodeList
	public List<Node> nodeList;

	public GraphAction action;

	public static Color backgroundColor;

	public JViewport graphViewport;

	public Dimension visibleDimension;

	public Dimension graphDimension;

	/* Icon Controller */
	public final IconController iconController = IconController.getInstance();

	/** The network shown. Other classes ask {@link #getGraph()}. */
	private ProbabilisticNetwork net;

	private transient Runnable coloursShown;
	private JPopupMenu popup = new JPopupMenu();

	public String PANEMODE_NONE = "None";

	public String PANEMODE_COMPILE = "Compile";

	public String strPaneMode = PANEMODE_NONE;

	// a dto that temporally holds a plugin node's informations.
	private INodeClassDataTransferObject nodeClassDataTransferObject;

	// This object manages plugin-loaded nodes.
	private CorePluginNodeManager pluginNodeManager = CorePluginNodeManager
			.newInstance();
	
	private List<LabelUpdaterCommand> labelHandlers;
	
	/** Whether the filter is on, and not the search. Each network has its own, like the window below (#4580). */
	private Boolean filterNodeFunctionality = false;

	/** Is told which nodes the filter shows, for a view that shows the same network in its own way (#2989). */
	interface FilterListener {

		/**
		 * @param shown the nodes that the filter leaves; null when it shows all of them again
		 * @param links the lines between two of them that are connected through hidden nodes only
		 */
		void filtered(List<Node> shown, List<Edge> links);
	}

	private transient FilterListener filterListener;

	/** @param listener is told what the filter shows, each time it changes */
	void setFilterListener(FilterListener listener) {
		filterListener = listener;
	}

	/** Closes the filter's window, and all nodes show again. A search's window, which is hidden after use, goes too. */
	void closeFilter() {
		if (searchPopup != null) {
			searchPopup.dispose();
			if (!filterNodeFunctionality) { // the filter does this when its window has closed
				searchPopup = null;
				tableScrollPane = null;
			}
		}
	}

	private void tellFiltered(List<Node> shown, List<Component> lines) {
		if (filterListener != null) {
			List<Edge> links = new ArrayList<Edge>();
			for (Component line : lines) {
				if (line.isVisible()) { // those of the choice before are only hidden
					links.add(((UShapeLine) line).getEdge());
				}
			}
			filterListener.filtered(shown, links);
		}
	}
	
	/** The window of the filter or of the search. */
	private transient Window searchPopup = null;
	
	private JPanel mainPanel;

	private JTextField searchText;

	private JToolBar searchToolBar;

	private JTable nodeTable;

	private JScrollPane tableScrollPane = null;

	/**
	 * Implementation of {@link LabelUpdaterCommand} which will set
	 * {@link Node#setLabel(String)} to {@link Node#getName()}.
	 * {@link LabelUpdaterCommand#isCompatible(Node)} will be true for any node,
	 * so this command should be included at the end of
	 * {@link #getLabelUpdaterChain()}.
	 * 
	 * @see #update()
	 * @see #getLabelUpdaterChain()
	 */
	public static final LabelUpdaterCommand UPDATE_LABEL_WITH_NAME = new LabelUpdaterCommand() {
		@Override
		public void updateLabel(Node node) {
			node.setLabel(node.getName());
		}

		@Override
		public boolean isCompatible(Node node) {
			return true;
		}

		@Override
		public String toString() {
			return "UPDATE_LABEL_WITH_NAME@" + super.toString();
		}
	};

	/**
	 * Implementation of {@link LabelUpdaterCommand} which will set
	 * {@link Node#setLabel(String)} to {@link Node#getDescription()}.
	 * {@link LabelUpdaterCommand#isCompatible(Node)} will be true for any node,
	 * so this command should be included at the end of
	 * {@link #getLabelUpdaterChain()}.
	 * 
	 * @see #update()
	 * @see #getLabelUpdaterChain()
	 */
	public static final LabelUpdaterCommand UPDATE_LABEL_WITH_DESCRIPTION = new LabelUpdaterCommand() {
		@Override
		public void updateLabel(Node node) {
			node.setLabel(node.getDescription());
		}

		@Override
		public boolean isCompatible(Node node) {
			return true;
		}

		@Override
		public String toString() {
			return "UPDATE_LABEL_WITH_DESCRIPTION@" + super.toString();
		}
	};

	/**
	 * Implementation of {@link LabelUpdaterCommand} which will set
	 * {@link Node#setLabel(String)} to {@link Node#getAlternativeLabel()}.
	 * {@link LabelUpdaterCommand#isCompatible(Node)} will be true for any node,
	 * so this command should be included at the end of
	 * {@link #getLabelUpdaterChain()}.
	 * 
	 * @see #update()
	 * @see #getLabelUpdaterChain()
	 */
	public static final LabelUpdaterCommand UPDATE_LABEL_WITH_ALTERNATIVE_LABEL = new LabelUpdaterCommand() {
		@Override
		public void updateLabel(Node node) {
			node.setLabel(node.getAlternativeLabel());
		}

		@Override
		public boolean isCompatible(Node node) {
			return true;
		}

		@Override
		public String toString() {
			return "UPDATE_LABEL_WITH_ALTERNATIVE_LABEL@" + super.toString();
		}
	};

	/**
	 * Default implementation of {@link LabelUpdaterCommand} which will call
	 * {@link Node#updateLabel()}.
	 * {@link LabelUpdaterCommand#isCompatible(Node)} will be true for any node,
	 * so this command should be included at the end of
	 * {@link #getLabelUpdaterChain()}.
	 * 
	 * @see #update()
	 * @see #getLabelUpdaterChain()
	 */
	public static final LabelUpdaterCommand DEFAULT_LABEL_UPDATER = new LabelUpdaterCommand() {
		@Override
		public void updateLabel(Node node) {
			node.updateLabel();
		}

		@Override
		public boolean isCompatible(Node node) {
			return true;
		}

		@Override
		public String toString() {
			return "DEFAULT_LABEL_UPDATER@" + super.toString();
		}
	};

	/**
	 * {@link #update()} will set {@link UShapeLine#getUseSelection()} to same
	 * value;
	 * 
	 * @see #update()
	 * @see {@link UShapeLine#getUseSelection()}
	 */
	private boolean toUseSelectionForLines = false;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());

	public GraphPane(JDialog dlg, ProbabilisticNetwork n) {
		super();
		net = n;

		edgeList = net.getEdges();
		nodeList = net.getNodes();

		this.setSize(DEFAULT_HEIGH, DEFAULT_WIDTH);

		graphDimension = new Dimension(DEFAULT_DIMENSION, DEFAULT_DIMENSION);
		visibleDimension = new Dimension(0, 0);
		action = GraphAction.NONE;
		
		setAutoscrolls(true);

		update();

		addKeyListener(new CopyPasteKeyManager());
		addKeyListener(new SearchNodeKeyManager());
	}

	/**
	 * O construtor � respons�vel por iniciar todas as vari�veis que ser�o
	 * utilizadas por essa classe para que se possa desenhar a rede Bayesiana.
	 * 
	 * @param controlador
	 *            o controlador (<code>TControladorTelaPrincipal</code>)
	 * @param graphViewport
	 *            a tela, (<code>TViewport</code>), onde ser� inserida essa
	 *            classe
	 */
	public GraphPane(NetworkController controller, JViewport graphViewport) {
		super();

		this.controller = controller;
		this.graphViewport = graphViewport;
		this.setSize(DEFAULT_HEIGH, DEFAULT_WIDTH);

		edgeList = controller.getGraph().getEdges();
		nodeList = controller.getGraph().getNodes();

		graphDimension = new Dimension(DEFAULT_DIMENSION, DEFAULT_DIMENSION);
		visibleDimension = new Dimension(0, 0);
		action = GraphAction.NONE;
		
		setAutoscrolls(true);

		graphViewport.setViewSize(visibleDimension);

		addKeyListener(new CopyPasteKeyManager());
		addKeyListener(new SearchNodeKeyManager());
	}

	/**
	 * Create a new node based on another one. It clone the node's children as
	 * well recursively.
	 * 
	 * @param originalNode
	 *            node to copy
	 * @param sharedNodes
	 *            this attribute is created in order to not duplicate nodes with
	 *            some network topologies. This is an input/output argument which is filled (will be filled)
	 *            with key = original node, and value = generated nodes.
	 * @return a new cloned node.
	 */
	protected Node addClonedNode(final Node originalNode,
			int xPixelsToCopy, int yPixelsToCopy){
		Debug.println("Cloning " + originalNode);

		Node clonedNode = null;

		double positionX = originalNode.getPosition().getX() + xPixelsToCopy;
		double positionY = originalNode.getPosition().getY() + yPixelsToCopy;
		
		// TODO this if else if else if can be improved with clones or sample object pattern.
		if (originalNode instanceof ProbabilisticNode) {
			clonedNode = controller.insertProbabilisticNode(positionX,
					positionY);
		} else if (originalNode instanceof UtilityNode) {
			clonedNode = controller.insertUtilityNode(positionX, positionY);
		} else if (originalNode instanceof DecisionNode) {
			clonedNode = controller
					.insertDecisionNode(positionX, positionY);
		} else {
			// TODO extend to any type of node.
			// TODO throw new exception "unsupported type of node".
			return null;
		}
	
		// Set general attributes
		
		// Name
		// keep the original name if it is free (e.g. after a cut), otherwise Name_1, Name_2...
		String newName = originalNode.getName();
		if (isNodeNameTaken(newName)) {
			newName = getUniqueName(newName + "_1");
		}
		clonedNode.setName(newName);
		Debug.println("Cloned: " + newName);
		
		// description
		clonedNode.setDescription(originalNode.getDescription());

		// explanation text
		clonedNode.setExplanationDescription(originalNode.getExplanationDescription());
		
		// explanation phrases/triggers
		if (originalNode.getPhrasesMap() != null) {
			Set<Entry<String,ExplanationPhrase>> entrySet = originalNode.getPhrasesMap().entrySet();
			// some implementations may return null 
			// (even though it is not allowed by the signature)
			if (entrySet != null) {
				for (Entry<String, ExplanationPhrase> entry : entrySet) {
					// create a new individual, so that original is untouched
					ExplanationPhrase newPhrase = new ExplanationPhrase(
							entry.getValue().getPhrase(), 
							entry.getValue().getNode(), 
							entry.getValue().getEvidenceType());
					clonedNode.addExplanationPhrase(newPhrase);
				}
			}
		}
	
		// Copy states
		clonedNode.removeStates();
		int numStates = originalNode.getStatesSize();
		for (int i = 0; i < numStates; i++) {
			clonedNode.appendState(originalNode.getStateAt(i));
		}
		
		// Create a new shape for a new node
		createNode(clonedNode);
		selectNode(clonedNode);
		getNodeUShape(clonedNode).setState(UShape.STATE_SELECTED, null);
		
		return clonedNode; 

	}

	/** True if a node in this network already has {@code name}. */
	private boolean isNodeNameTaken(String name) {
		for (Node node : controller.getGraph().getNodes()) {
			if (name.equals(node.getName())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Obtain an unique name comparing a newName with all existing node names.
	 * This algorithm is recursive in order to verify that the new name is
	 * unique.
	 * 
	 * @param newName
	 *            first new proposed unique node name.
	 * @return a unique node name.
	 */
	public String getUniqueName(String newName) {
		List<Node> nodes = controller.getGraph().getNodes();
		for (Node node : nodes) {
			if (newName.equals(node.getName())) {
				int tempNameIndex = newName.lastIndexOf("_") + 1;
				String copyCounter = newName.substring(tempNameIndex);
				int c = Integer.valueOf(copyCounter) + 1;

				newName = newName.substring(0, tempNameIndex) + c;

				return getUniqueName(newName);
			}
		}

		return newName;
	}

	/**
	 * Seta o atributo graphDimension (tamanho da rede Bayesiana) do objeto da
	 * classe GraphPane
	 * 
	 * @param graphDimension
	 *            O novo valor do tamanho da rede (<code>Dimension</code>)
	 * @see Dimension
	 */
	public void setGraphDimension(Dimension graphDimension) {
		this.graphDimension = graphDimension;
	}

	/**
	 * Retorna o objeto selecionado (<code>Object</code>), que pode ser um
	 * <code>Node</code> ou <code>Edge</code>
	 * 
	 * @return O valor do <code>Object</code> selected
	 * @see Object
	 * @see Node
	 * @see Edge
	 */
	public Object getSelected() {
		UShape selectedShape = getSelectedShape();
		if (selectedShape instanceof IEdgeHolderShape) {
			return ((IEdgeHolderShape) selectedShape).getEdge();
		}
		if (selectedShape instanceof INodeHolderShape) {
			return ((INodeHolderShape) selectedShape).getNode();
		}
		return selectedShape;
	}

	/** Draws one node again, as after its name changed; the selection stays as it is. */
	void redraw(Node node) {
		UShape shape = getNodeUShape(node);
		if (shape != null) {
			shape.update();
		}
		repaint();
	}

	public void updateSelectedNode() {
		getSelectedShape().update();
	}

	public void setPaneMode(String str) {
		strPaneMode = str;
	}

	public String getPaneMode() {
		return strPaneMode;
	}
	
	/**
	 * @return 
	 * if {@link #net} is non-null, then returns it.
	 * If {@link #net} is null, then it returns 
	 * reference to {@link #getController()}
	 * and then {@link NetworkController#getGraph()}.
	 * In the latter case, {@link #net} is updated.
	 */
	public Graph getGraph() {
		if (this.net == null) {
			NetworkController controller = getController();
			if (controller != null) {
				Graph graph = controller.getGraph();
				if (graph != null) {
					try {
						this.net = (ProbabilisticNetwork) graph;
					} catch (ClassCastException e) {
						Debug.println(getClass(), "Failed to update network of GraphPane " + this , e);
					}
				}
				return graph;
			}
		}
		return this.net;
	}

	/**
	 * The nodes whose shapes are selected on the canvas, in canvas order.
	 * <p>
	 * Only reads: it does not change the controller's selection (#95). The controller is
	 * told where the selection changes, through {@link #onSelectionChanged()} or
	 * {@link #selectNode(Node)}.
	 * 
	 * @return a new list of the selected nodes; empty if none
	 * @see Node
	 */
	public List<Node> getSelectedGroup() {
		List<Node> selectedGroup = new ArrayList<Node>();

		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED
					&& shape.getNode() != null) {
				selectedGroup.add(shape.getNode());
			}
		}

		return selectedGroup;
	}

	/**
	 * Pega a <code>Dimension</code> tamanhoRede do objeto da classe GraphPane
	 * 
	 * @return A <code>Dimension</code> graphDimension
	 */
	public Dimension getGraphDimension() {
		return this.graphDimension;
	}

	public void setState(String s) {
		super.setState(s);
	}

	/**
	 * Pega o atributo focusTransversable do objeto da classe GraphPane
	 * 
	 * @return True como valor do focusTransversable (m�todo necess�rio para que
	 *         se possa tratar evento de tecla)
	 */
	public boolean isFocusable() {
		return true;
	}

	/**
	 * Pega o atributo graphViewport (<code>JViewport</code>) do objeto da
	 * classe GraphPane
	 * 
	 * @return O graphViewport (container onde essa classe se encontra inserida)
	 * @see JViewport
	 */
	public JViewport getGraphViewport() {
		return this.graphViewport;
	}

	/**
	 * Pega o maior ponto (<code>Point2D.Double</code>) do objeto da classe
	 * GraphPane
	 * 
	 * @return O maior ponto (x,y) existente nessa rede Bayesiana
	 * @see Point2D.Double
	 */
	public Point2D.Double getBiggestPoint() {
		double maiorX = 0;
		double maiorY = 0;

		for (int i = 0; i < nodeList.size(); i++) {
			Node noAux = (Node) nodeList.get(i);
			if (maiorX < noAux.getPosition().getX() + noAux.getWidth()) {
				maiorX = noAux.getPosition().getX() + noAux.getWidth();
			}

			if (maiorY < noAux.getPosition().getY() + noAux.getHeight()) {
				maiorY = noAux.getPosition().getY() + noAux.getHeight();
			}
		}
		if (isNamesPreferred()) { // a box can be larger than its node (#2985)
			for (Component each : getComponents()) {
				if (each instanceof UShape && ((UShape) each).getNode() != null) {
					maiorX = Math.max(maiorX, each.getX() + each.getWidth());
					maiorY = Math.max(maiorY, each.getY() + each.getHeight());
				}
			}
		}
		if (maiorX < visibleDimension.getWidth()) {
			maiorX = graphViewport.getViewSize().getWidth();
		}
		if (maiorY < visibleDimension.getHeight()) {
			maiorY = graphViewport.getViewSize().getHeight();
		}

		return new Point2D.Double(maiorX, maiorY);
	}

	public void showCPT(Node newNode) {
		// set new information of node into tree and table viewer
		if (controller != null) {
			// the if below fixes the problem that selecting ContinuousNode was
			// not updating name and description text field
			if (this.controller.getScreen() != null) {
				PNEditionPane row = this.controller.getScreen().getNetWindowEdition();
				if (row != null) {
					row.commitRow(); // before its fields are filled for this node (#5054)
				}
				if (this.controller.getScreen().getTxtName() != null) {
					this.controller.getScreen().getTxtName()
							.setText(newNode.getName());
				}
				if (this.controller.getScreen().getTxtDescription() != null) {
					this.controller.getScreen().getTxtDescription()
							.setText(newNode.getDescription());
				}
				if (row != null) {
					row.rowShows(newNode);
				}
			}
			if (controller.getGraph() instanceof SingleEntityNetwork) {
				if (!controller.getScreen().isCompiled()) {
					controller.createTable(newNode);
				}
			}
		}
	}

	/**
	 * This method is responsible to treat mouse button events
	 * 
	 * @param e
	 *            <code>MouseEvent</code>
	 * @see MouseEvent
	 */
	public void mouseClicked(MouseEvent e) {
		if (SwingUtilities.isLeftMouseButton(e)) {
			Node newNode = null;

			switch (getAction()) {

			case CREATE_CONTINUOUS_NODE: {
				newNode = controller.insertContinuousNode(e.getX(), e.getY());
				UShapeProbabilisticNode shape = new UShapeProbabilisticNode(
						this,
						newNode,
						(int) newNode.getPosition().x - newNode.getWidth() / 2,
						(int) newNode.getPosition().y - newNode.getHeight() / 2,
						newNode.getWidth(), newNode.getHeight());
				addShape(shape);
				shape.setState(UShape.STATE_SELECTED, null);
				showCPT(newNode);
			}
				break;
			case CREATE_PROBABILISTIC_NODE: {
				newNode = isNamesPreferred() ? controller.insertChanceNode(e.getX(), e.getY())
						: controller.insertProbabilisticNode(e.getX(), e.getY());
				UShapeProbabilisticNode shape = new UShapeProbabilisticNode(
						this,
						newNode,
						(int) newNode.getPosition().x - newNode.getWidth() / 2,
						(int) newNode.getPosition().y - newNode.getHeight() / 2,
						newNode.getWidth(), newNode.getHeight());
				addShape(shape);
				showCPT(newNode);
				shape.setState(UShape.STATE_SELECTED, null);
			}
				break;
			case CREATE_DECISION_NODE: {
				newNode = controller.insertDecisionNode(e.getX(), e.getY());
				UShapeDecisionNode shape = new UShapeDecisionNode(
						this,
						newNode,
						(int) newNode.getPosition().x - newNode.getWidth() / 2,
						(int) newNode.getPosition().y - newNode.getHeight() / 2,
						newNode.getWidth(), newNode.getHeight());
				addShape(shape);
				shape.setState(UShape.STATE_SELECTED, null);
				showCPT(newNode);
			}
				break;
			case CREATE_UTILITY_NODE: {
				newNode = controller.insertUtilityNode(e.getX(), e.getY());
				UShapeUtilityNode shape = new UShapeUtilityNode(
						this,
						newNode,
						(int) newNode.getPosition().x - newNode.getWidth() / 2,
						(int) newNode.getPosition().y - newNode.getHeight() / 2,
						newNode.getWidth(), newNode.getHeight());
				addShape(shape);
				shape.setState(UShape.STATE_SELECTED, null);
				showCPT(newNode);
			}
				break;
			case ADD_PLUGIN_NODE: {
				// build new node
				newNode = this.getNodeDataTransferObject().getNodeBuilder()
						.buildNode();
				newNode.setPosition(e.getX(), e.getY());

				// add new node into network
				this.controller.getNetwork().addNode(newNode);

				// build a new shape for new node
				UShape shape = null;
				try {
					shape = this.getNodeDataTransferObject().getShapeBuilder()
							.build().getUShape(newNode, this);
				} catch (IllegalAccessException e1) {
					throw new RuntimeException(e1);
				} catch (InstantiationException e1) {
					throw new RuntimeException(e1);
				}

				// add shape into this pane (canvas)
				addShape(shape);

				// set this node/shape as selected
				shape.setState(UShape.STATE_SELECTED, null);

				shape.update();

				// notify the probability function panel's builder that a new
				// node is currently "selected" as owner
				this.getNodeDataTransferObject()
						.getProbabilityFunctionPanelBuilder()
						.setProbabilityFunctionOwner(newNode);
				// make sure the reference to the network can be accessed
				try {
					this.getNodeDataTransferObject()
							.getProbabilityFunctionPanelBuilder()
							.setNetwork(this.controller.getNetwork());
				} catch (Exception exp) {
					Debug.println(getClass(),
							"Failed to update network of probability function panel builder",
							exp);
				}

				// display the probability function panel for new node
				this.controller.getScreen().showProbabilityDistributionPanel(
						this.getNodeDataTransferObject()
								.getProbabilityFunctionPanelBuilder());
			}
				break;
			case NONE: {
				if (controller != null)
					controller.unselectAll();
			}
				break;
			}
			if (newNode != null) {
				// the new node's shape is selected: tell the controller (#95)
				onSelectionChanged();
				if (isNamesPreferred()) { // its box is around the click: say so before the canvas can be drawn again from the network
					newNode.setPosition((int) newNode.getPosition().x - newNode.getWidth() / 2,
							(int) newNode.getPosition().y - newNode.getHeight() / 2);
				}
				recordAddedNode(newNode);
				if (toolListener != null) {
					toolListener.toolUsed();
				}
				if (isNamesPreferred() && controller.getScreen() != null) { // its name is ready to type (#2985)
					PNEditionPane editor = controller.getScreen().getNetWindowEdition();
					SwingUtilities.invokeLater(editor::startNaming);
				}
			}
		}

	}

	/**
	 * In the new window, does with the chosen node tool what a click in the middle of the visible canvas does (#2985), so that a
	 * node can be added with the keyboard.
	 *
	 * @return false if no node tool is chosen
	 */
	private boolean addNodeInTheMiddle() {
		GraphAction tool = getAction();
		if (!isNamesPreferred() || tool != GraphAction.CREATE_PROBABILISTIC_NODE && tool != GraphAction.CREATE_DECISION_NODE
				&& tool != GraphAction.CREATE_UTILITY_NODE && tool != GraphAction.ADD_PLUGIN_NODE) {
			return false;
		}
		java.awt.Rectangle visible = getVisibleRect();
		Point2D middle = toModel(new Point2D.Double(visible.getCenterX(), visible.getCenterY()));
		int x = (int) middle.getX();
		int y = (int) middle.getY();
		while (hasNodeAt(x, y)) { // the next one doesn't cover it
			x += 20;
			y += 20;
		}
		mouseClicked(new MouseEvent(this, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
		return true;
	}

	public void mouseReleased(MouseEvent e) {
		super.mouseReleased(e);

		if (SwingUtilities.isLeftMouseButton(e)) {
			// Debug.println(this.getClass(), "Left button released.");
		}

		if (SwingUtilities.isMiddleMouseButton(e)) {
			// Debug.println(this.getClass(), "Middle button released.");
		}

		if (SwingUtilities.isRightMouseButton(e)) {
			// Debug.println(this.getClass(), "Right button released.");

			// View > Names on nodes replaces this menu where the names follow it (#2985)
			if (getPaneMode() == PANEMODE_COMPILE && !isNamesPreferred()) {
				resetPopup();
				popup.setEnabled(true);
				showPopup(popup, e.getComponent(), e.getX(), e.getY()); // under the pointer at any zoom (#59)
			}
		}
	}

	/**
	 * Selects {@code n}'s shape (other selected shapes stay selected) and makes it the
	 * controller's selected node (#95).
	 */
	public void selectNode(Node n) {
		UShape shape = null;
		shape = getNodeUShape(n);
		shape.setState(UShape.STATE_SELECTED, null);
		if (controller != null) {
			controller.selectNode(n);
			followSelection();
		}
	}

	/** Selects these nodes again after the canvas was drawn anew. Nodes that aren't there any more are left out. */
	public void selectAgain(List<Node> nodes) {
		if (nodes.isEmpty()) {
			return;
		}
		for (Node node : nodes) {
			UShape shape = getNodeUShape(node);
			if (shape != null) {
				shape.setState(UShape.STATE_SELECTED, null);
			}
		}
		onSelectionChanged();
	}

	public boolean insertEdge(Edge edge) {
		endTableEditing(); // before the tables change under a number that is being typed

		// Ask the controller to insert the following edge
		try {
			return controller.insertEdge(edge);
		} catch (Exception e) {
    		Debug.println(getClass(), "Error inserting edge", e);
			return false;
		}

	}

	/**
	 * This is equivalent to
	 * {@link #setNodeDataTransferObject(INodeClassDataTransferObject)} followed
	 * by {@link #setAction(GraphAction)}
	 * 
	 * @see #setAction(GraphAction)
	 * @see #setNodeDataTransferObject(INodeClassDataTransferObject)
	 * @param action
	 *            : The action to be taken.
	 * @param dto
	 *            : the data transfer object to set
	 */
	public void setAction(GraphAction action, INodeClassDataTransferObject dto) {
		this.setNodeDataTransferObject(dto);
		this.setAction(action);
	}

	/**
	 * Set the action to be taken.
	 * 
	 * @param action
	 *            The action to be taken.
	 */
	public void setAction(GraphAction action) {
		Toolkit toolkit = Toolkit.getDefaultToolkit();
		Cursor customCursor;

		switch (action) {
		case CREATE_CONTINUOUS_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getContinueNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_PROBABILISTIC_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getEllipsisNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_DECISION_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getDecisionNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_UTILITY_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getUtilityNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_CONTEXT_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getContextNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_INPUT_NODE: {
			customCursor = createToolCursor(toolkit, iconController.getInputNodeCursor()
							.getImage(), new Point(0, 0), "Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_RESIDENT_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getResidentNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_ORDINARYVARIABLE_NODE: {
			customCursor = createToolCursor(toolkit, iconController
					.getOvariableNodeCursor().getImage(), new Point(0, 0),
					"Cursor");
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case CREATE_EDGE: {
			customCursor = createToolCursor(toolkit, iconController
					.getLineCursor().getImage(), new Point(0, 0), "Cursor");
			setCursor(customCursor);
			setState(STATE_CONNECT_COMP);
			// by young4
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		case NONE:// by young2
		{
			setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			setState(STATE_NONE);

			// by young4
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, new Cursor(
					Cursor.MOVE_CURSOR));
			this.setShapeStateAll(STATE_NONE, null);

		}
			break;
		case ADD_PLUGIN_NODE: {
			if (this.getNodeDataTransferObject() == null
					|| this.getNodeDataTransferObject().getCursorIcon() == null) {
				customCursor = new Cursor(Cursor.CROSSHAIR_CURSOR);
			} else {
				customCursor = createToolCursor(toolkit, 
						this.getNodeDataTransferObject().getCursorIcon()
								.getImage(), new Point(0, 0), "Cursor");
			}
			setCursor(customCursor);
			setState(STATE_NONE);
			this.setShapeStateAll(UShape.STATE_CHANGECURSOR, customCursor);
		}
			break;
		default:
			setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			break;
		}

		this.action = action;
		if (toolListener != null) {
			toolListener.toolChanged(action);
		}
	}

	/** Hears about the tool that the canvas has, see {@link #setToolListener(ToolListener)}. */
	interface ToolListener {

		/** The canvas has this tool now; {@link GraphAction#NONE} also when it drew the network again. */
		void toolChanged(GraphAction action);

		/** The user has added a node or an arc with the tool. */
		void toolUsed();

		/** <i>Esc</i> on the canvas. @return false if there is no tool to put down */
		boolean toolCancelled();
	}

	private ToolListener toolListener;

	/** @param listener who shows which tool the canvas has (#2985); null for none */
	void setToolListener(ToolListener listener) {
		this.toolListener = listener;
		removeFocusListener(keyboardGone);
		if (listener != null) {
			addFocusListener(keyboardGone);
		}
	}

	/**
	 * Without the keyboard, the canvas doesn't hear that Ctrl or ⌘ is let go, as after the find key. The next click would then
	 * still add to the selection, and the node couldn't be dragged (#2985).
	 */
	private final transient FocusListener keyboardGone = new FocusAdapter() {
		@Override
		public void focusLost(FocusEvent e) {
			if (STATE_CTRL.equals(getState())) {
				endKey();
			}
		}
	};

	private Runnable selectionListener;

	/** @param listener is told when other nodes are selected, and when nodes were moved (#2985); null for none */
	void setSelectionListener(Runnable listener) {
		this.selectionListener = listener;
	}

	private void selectionOrPlacesChanged() {
		if (selectionListener != null) {
			selectionListener.run();
		}
	}

	private Runnable finder;

	/** @param finder what the find key does while the network isn't compiled (#2985); null for today's search window */
	void setFinder(Runnable finder) {
		this.finder = finder;
	}

	/**
	 * Selects this node alone, as a click on it does, and brings it into view, but the keyboard stays where it is. A node that isn't
	 * on the canvas is left alone.
	 */
	void showNode(Node node) {
		UShape shape = node == null ? null : getNodeUShape(node);
		if (shape == null) {
			return;
		}
		if (shape.getState() != UShape.STATE_SELECTED || getSelectedGroup().size() > 1) {
			boolean before = keyboardStays;
			keyboardStays = true;
			try {
				setShapeStateAll(UShape.STATE_NONE, null);
				shape.setState(UShape.STATE_SELECTED, null);
				onShapeChanged(shape);
				onSelectionChanged();
			} finally {
				keyboardStays = before;
			}
		}
		SwingUtilities.invokeLater(() -> bringIntoView(node)); // the node's table has its height then, and the canvas what is left
	}

	void bringIntoView(Node node) {
		UShape shape = getNodeUShape(node);
		JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
		if (shape == null || pane == null) {
			return;
		}
		Rectangle place = shape.getBounds();
		place.grow(ROOM_AROUND_NODE, ROOM_AROUND_NODE);
		place = place.intersection(new Rectangle(getModelSize()));
		Point2D corner = toView(new Point2D.Double(place.x, place.y));
		Point2D end = toView(new Point2D.Double(place.getMaxX(), place.getMaxY()));
		Rectangle seen = new Rectangle();
		seen.setFrameFromDiagonal(corner, end);
		// not scrollRectToVisible of the canvas: it is in a viewport of its own inside the pane's, which never has to scroll
		pane.getViewport().scrollRectToVisible(SwingUtilities.convertRectangle(this, seen, pane.getViewport()));
	}

	/** How much of the canvas shows around a node that is brought into view. */
	private static final int ROOM_AROUND_NODE = 20;

	/** Puts the tool down and, unlike {@link #setAction(GraphAction)}, leaves what is selected. */
	void putToolDown() {
		action = GraphAction.NONE;
		setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		setState(STATE_NONE);
		setShapeStateAll(UShape.STATE_CHANGECURSOR, new Cursor(Cursor.MOVE_CURSOR));
	}

	/**
	 * The cursor shown while a tool is active. Without a display (headless runs, e.g. tests)
	 * there are no custom cursors and {@link Toolkit#createCustomCursor} throws, so the
	 * default cursor is used and the tool still works.
	 */
	private static Cursor createToolCursor(Toolkit toolkit, java.awt.Image image, Point hotSpot,
			String name) {
		if (GraphicsEnvironment.isHeadless()) {
			return Cursor.getDefaultCursor();
		}
		return toolkit.createCustomCursor(image, hotSpot, name);
	}

	/**
	 * Get the action to be taken.
	 * 
	 * @return The action to be taken.
	 */
	public GraphAction getAction() {
		return action;
	}

	/**
	 * This method literally re-generates the UShape instance for a given
	 * newNode parameter. This is useful when we temporally destroy a
	 * GraphPane's content and want to re-generate it again (e.g. compiling a
	 * network and showing the compilation pane, and then turning back), or
	 * loading a network from file.
	 * 
	 * @param newNode
	 */
	public void createNode(Node newNode) {

		UShape shape = null;

		if (newNode instanceof IPluginNode) {
			try {
				shape = this.getPluginNodeManager()
						.getPluginNodeInformation(newNode.getClass())
						.getShapeBuilder().build().getUShape(newNode, this);
			} catch (IllegalAccessException e) {
				throw new RuntimeException(e);
			} catch (InstantiationException e) {
				throw new RuntimeException(e);
			}
		}

		// FIXME stop using if-instanceof structure and start using object
		// binding to a UShape builder. It could be changen by a factory.
		if (shape == null) {
			// if we could not find a plugin node, start testing ordinal nodes
			if (newNode instanceof ContinuousNode) {
				shape = new UShapeProbabilisticNode(this, newNode,
						(int) newNode.getPosition().x,
						(int) newNode.getPosition().y, newNode.getWidth(),
						newNode.getHeight());
			} else if (newNode instanceof ProbabilisticNode) {
				shape = new UShapeProbabilisticNode(this, newNode,
						(int) newNode.getPosition().x,
						(int) newNode.getPosition().y, newNode.getWidth(),
						newNode.getHeight());
			} else if (newNode instanceof DecisionNode) {
				shape = new UShapeDecisionNode(this, newNode,
						(int) newNode.getPosition().x,
						(int) newNode.getPosition().y, newNode.getWidth(),
						newNode.getHeight());
			} else if (newNode instanceof UtilityNode) {
				shape = new UShapeUtilityNode(this, newNode,
						(int) newNode.getPosition().x,
						(int) newNode.getPosition().y, newNode.getWidth(),
						newNode.getHeight());
			}
		}

		if (shape != null) {
			try {
				addShape(shape);
				shape.setState(UShape.STATE_SELECTED, null);
			} catch (NullPointerException e) {
				throw new RuntimeException(
						"Could not find or set a shape for node: "
								+ newNode.getName(), e);
			}
		}
	}

	public void resizeAllToFitText() {
		if (isNamesPreferred()) { // there the boxes fit their names without a new size for the nodes (#2985)
			fitBoxesToNames();
			setShapeStateAll(UShape.STATE_NONE, null);
			return;
		}

		for (int i = 0; i < this.getComponentCount(); i++) {
			UShape shape = (UShape) this.getComponent(i);
			shape.resizeToFitText();
			shape.repaint();
		}

		updateLines();

		setShapeStateAll(UShape.STATE_NONE, null);
	}
	

	public void showBeliefBarAll() {
		
		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);
			if (shape == null) {
				continue;
			}

			shape.shapeTypeChange(UShapeProbabilisticNode.STYPE_BAR);
			shape.repaint();
			
			Node node = shape.getNode();
			if (node != null) {
				node.setDisplayMode(Node.DISPLAY_MODE_BAR);
			}
		
		}
		fitBoxesToNames(); // the others, now that the cards have their size
	}

	public void compiled(boolean reset, Node selectedNode) {
		setPaneMode(PANEMODE_COMPILE);

		this.removeAll();

		Node n;

		UShape shape = null;

		// Load all nodes.
		for (int i = 0; i < nodeList.size(); i++) {
			n = nodeList.get(i);

			createNode(n);

			if (reset == true && n instanceof ProbabilisticNode) {
				shape = getNodeUShape(n);
			}

			if (n instanceof ContinuousNode || n instanceof ProbabilisticNode) {

				shape = getNodeUShape(n);
				if (shape != null) {
					shape.shapeTypeChange(UShapeProbabilisticNode.STYPE_BAR);
					shape.setState(UShape.STATE_RESIZED, null);
				} else {
					Debug.println(getClass(),
							"Warning. Could not extract shape from getNodeUShape("
									+ n + ")");
				}
			}

		}

		if (controller != null && controller.getGraph() instanceof SingleEntityNetwork) {
			EvidenceNodePlaces.arrange((SingleEntityNetwork) controller.getGraph(), getComponents());
		}

		// Load all Edges
		for (int i = 0; i < edgeList.size(); i++) {
			Edge e = edgeList.get(i);

			if (getNodeUShape(e.getOriginNode()) != null
					&& getNodeUShape(e.getDestinationNode()) != null) {
				UShapeLine line = new UShapeLine(this,
						getNodeUShape(e.getOriginNode()),
						getNodeUShape(e.getDestinationNode()));
				line.setEdge(e);
				// by young 1/23/2010
				line.setLearningLineSelection(false);
				addShape(line);
			}
		}

		// by young4
		setAction(GraphAction.NONE);
		setShapeStateAll(UShape.STATE_NONE, null);
		fitBoxesToNames();
		fitCanvasSizeToAllUShapes();

		if (selectedNode != null) {
			shape = getNodeUShape(selectedNode);
			if (shape != null) {
				shape.setState(UShape.STATE_SELECTED, null);
			}
		}
	}

	/**
	 * In a compiled network, a number opens its small window (#4031). While the network is edited in the window of Core 5.0, a
	 * double-click opens the node's table (#2987).
	 */
	@Override
	protected boolean onShapeOpened(UShape shape) {
		NetworkWindow screen = controller == null ? null : controller.getScreen();
		return screen != null && (screen.openNumber(shape.getNode()) || screen.openTable(shape.getNode()));
	}

	/** In the new window the arc tool stays on when a key is let go; otherwise the next drag would move the node (#2985). */
	@Override
	public void keyReleased(KeyEvent e) {
		endKey();
	}

	private void endKey() {
		setState(toolListener != null && getAction() == GraphAction.CREATE_EDGE ? STATE_CONNECT_COMP : STATE_NONE);
	}

	/** @return whether the middle of a node is there, or almost */
	private boolean hasNodeAt(int x, int y) {
		for (Node node : controller.getNetwork().getNodes()) {
			if (Math.abs(node.getPosition().getX() + node.getWidth() / 2 - x) < 10
					&& Math.abs(node.getPosition().getY() + node.getHeight() / 2 - y) < 10) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <i>Enter</i> adds a node with the chosen tool, or opens the small window of the selected number, as a double-click does.
	 * <i>Esc</i> puts the tool down, but not while an arc is being drawn: the mouse would then move the node.
	 */
	@Override
	protected boolean processKeyBinding(javax.swing.KeyStroke stroke, KeyEvent e, int condition, boolean pressed) {
		if (pressed && condition == WHEN_FOCUSED && e.getKeyCode() == KeyEvent.VK_ESCAPE && e.getModifiersEx() == 0
				&& toolListener != null && dragPoint.x == 0 && dragPoint.y == 0 && toolListener.toolCancelled()) {
			return true;
		}
		if (pressed && condition == WHEN_FOCUSED && e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ENTER
				&& e.getModifiersEx() == 0 && controller != null && controller.getScreen() != null
				&& (addNodeInTheMiddle() || controller.getScreen().openNumber(controller.getSelectedNode())
						|| controller.getScreen().openTable(controller.getSelectedNode()))) {
			return true;
		}
		return super.processKeyBinding(stroke, e, condition, pressed);
	}

	static public int iUpdate = 0;

	/**
	 * Redraws the canvas like {@link #update()}, but the nodes that were selected stay
	 * selected. {@code update()} keeps only the controller's last selected node, so when
	 * the canvas redrew itself on every scroll, scrolling after Select All left a single
	 * node selected and a following Copy copied only that node (issue #64).
	 */
	public void updateKeepingSelection() {
		List<Node> selected = new ArrayList<Node>();
		for (Component component : getComponents()) {
			if (component instanceof UShape) {
				UShape shape = (UShape) component;
				if (UShape.STATE_SELECTED.equals(shape.getState()) && shape.getNode() != null) {
					selected.add(shape.getNode());
				}
			}
		}
		Component keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		// a shape that has the keyboard, as a name being typed, is about to be removed: the canvas takes it then, as before
		boolean before = keyboardStays;
		keyboardStays = keyboard == null || keyboard == this || !SwingUtilities.isDescendingFrom(keyboard, this);
		try {
			update();
			for (Node node : selected) {
				UShape shape = getNodeUShape(node);
				if (shape != null) {
					shape.setState(UShape.STATE_SELECTED, null);
				}
			}
		} finally {
			keyboardStays = before;
		}
	}

	/** True while shapes are selected without a click on them, so that the canvas doesn't take the keyboard. */
	private boolean keyboardStays;

	/**
	 * Every shape asks the canvas to take the keyboard when it is selected. That is right after a click, but not when the canvas
	 * only draws itself again, because it was scrolled or the panel above it got another height: the keyboard then went away from
	 * the text that the user was correcting, and the next <i>Backspace</i> deleted the selected node (issue #4130). Nor when a node
	 * is chosen in the list: the next arrow key is for the list (#2985).
	 */
	@Override
	public void requestFocus() {
		if (!keyboardStays) {
			super.requestFocus();
		}
	}

	/**
	 * @see #getLabelUpdaterChain()
	 */
	@Override
	public void update() {
		
		setFilterNodeButtonOff();
		setPaneMode(PANEMODE_NONE);
		
		// keep track of stroke information for each lines in canvas
		Map<Edge, BasicStroke> edgeToStrokeMap = new HashMap<Edge, BasicStroke>();
		try {
			for (Component comp : getComponents()) {
				try {
					if (comp instanceof UShapeLine) {
						UShapeLine line = (UShapeLine) comp;
						edgeToStrokeMap.put(line.getEdge(), line.getStroke());
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Failed to get stroke for component " + comp + ". Ignoring...", e);
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to retrieve stroke information of lines in canvas. Using default...", e);
		}

		this.removeAll();

		Node n = null;
		Edge e;
		UShape shape = null;

		// Load all nodes.
		for (int i = 0; i < nodeList.size(); i++) {
			n = nodeList.get(i);
			
			// Following code substitutes n.updateLabel();
			for (LabelUpdaterCommand command : getLabelUpdaterChain()) {
				try {
					if (command.isCompatible(n)) {
						command.updateLabel(n);
						// chain of responsibility stops at first successful run.
						break;
					}
				} catch (Exception t) {
					Debug.println(getClass(),
							"Failed to update label of " + n + " with handler "
									+ command + ". Trying next handler...",
							t);
				}
			}
			
			// create node
			createNode(n);
			
			if (n instanceof ContinuousNode || n instanceof ProbabilisticNode
					|| n instanceof IPluginNode) {
				
				shape = getNodeUShape(n);
				
				if (shape != null) {
					try {
						if (!getController().getScreen().isCompiled()) {
							// do not change to default shape type if we seeing the compilation panel
							shape.shapeTypeChange(UShapeProbabilisticNode.STYPE_NONE);
						}
					} catch (Throwable t) {
						// ignore exception
						Debug.println(getClass(), "Failed to change node shape to default", t);
					}
					shape.setState(UShape.STATE_RESIZED, null);
				}
			}
		}

		// Load all Edges
		for (int i = 0; i < edgeList.size(); i++) {
			e = edgeList.get(i);

			// createLine
			if (getNodeUShape(e.getOriginNode()) != null
					&& getNodeUShape(e.getDestinationNode()) != null) {
				UShapeLine line = new UShapeLine(this,
						getNodeUShape(e.getOriginNode()),
						getNodeUShape(e.getDestinationNode()));
				line.setEdge(e);
				// line.setUseSelection();
				// by young 1/23/2010
				line.setLearningLineSelection(this.isToUseSelectionForLines());
				
				// retrieve what was the stroke type
				BasicStroke stroke = edgeToStrokeMap.get(e);
				if (stroke != null) {
					line.setStroke(stroke);
				}
				
				addShape(line);
			}
		}

		// by young4
		setAction(GraphAction.NONE);
		setShapeStateAll(UShape.STATE_NONE, null);
		fitBoxesToNames();
		fitCanvasSizeToAllUShapes();

		if (controller != null) {
			Node selectedNode = controller.getSelectedNode();
			if (selectedNode != null) {
				UShape selectedUshape = this.getNodeUShape(selectedNode);
				if (selectedUshape != null) {
					selectedUshape.setState(UShape.STATE_SELECTED, null);
				}
			}
		}
	}

	public void resetGraph() {

		if (controller == null)
			return;

		edgeList = controller.getGraph().getEdges();
		nodeList = controller.getGraph().getNodes();

		action = GraphAction.NONE;

		JMenuItem item = new JMenuItem(resource.getString("properties"));
		item.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				controller
						.showExplanationProperties((ProbabilisticNode) getSelected());
			}
		});

		popup.add(item);

		update();
		repaint();
	}


	public void resetPopup() {
		popup.removeAll();

		JMenuItem item1 = new JMenuItem("View Name");
		item1.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setLabelUpdaterChain(Collections.singletonList(UPDATE_LABEL_WITH_NAME));
				update();
			}
		});

		JMenuItem item2 = new JMenuItem("View Description");
		item2.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setLabelUpdaterChain(Collections.singletonList(UPDATE_LABEL_WITH_DESCRIPTION));
				update();
			}
		});

		popup.add(item1);
		popup.add(item2);
	}

	public UShapeLine onDrawConnectLineReleased(UShape shapeParent, int x, int y) {
		UShapeLine line = super.onDrawConnectLineReleased(shapeParent, x, y);

		if (line != null) {
			Edge e = new Edge(line.getSource().getNode(), line.getTarget()
					.getNode());
			if (refusesDrawnArc(e)) {
				delShape(line);
				repaint();
				return null;
			}
			if (e != null) {
				// the child's table before the arc grows it, so undo can put it back exactly
				NodeGroupSnapshot.TableState childBefore = NodeGroupSnapshot
						.captureTables(Collections.singletonList(e.getDestinationNode()));
				// Network.addEdge ignores an arc that is already there but still reports
				// success; recording that would make undo remove the existing arc
				boolean isNew = controller == null || controller.getGraph() == null
						|| !controller.getGraph().getEdges().contains(e);
				if (insertEdge(e) == true) {
					if (isNew && !recordAddedArc(e, childBefore)) {
						return null; // the canvas was drawn again without it
					}
					line.setEdge(e);
					line.setLearningLineSelection(this
							.isToUseSelectionForLines());
					if (toolListener != null && getAction() == GraphAction.CREATE_EDGE) {
						toolListener.toolUsed();
					}
				} else {
					delShape(line);
					repaint();
				}
			}
		}

		return line;
	}

	public void onShapeChanged(UShape s) {
		if (s instanceof UShapeState) {
			Node n = ((UShape) s.getParent()).getNode();
			controller.getScreen().getEvidenceTree()
					.selectTreeItemByState(n, s.getName());
			((UShapeProbabilisticNode) s.getParent()).update(s.getName());
		} else if (s instanceof UShapeLine) {

		} else if ((s instanceof IPluginUShape)
				|| (s.getNode() instanceof IPluginNode)) {
			// this is a node inserted by plugin infrastructure

			// Obtains the correct panel builder for currently selected node
			IProbabilityFunctionPanelBuilder builder = null;
			try {
				builder = this.getPluginNodeManager()
						.getPluginNodeInformation(s.getNode().getClass())
						.getProbabilityFunctionPanelBuilder();
			} catch (Exception e) {
				Debug.println(this.getClass(),
						"Could not restore the node panel builder for "
								+ s.getNode().getName(), e);
			}
			if (builder != null) {
				// notify the probability function panel that the current owner
				// (node) is different
				builder.setProbabilityFunctionOwner(s.getNode());
				try {
					builder.setNetwork(this.controller.getGraph());
				} catch (Exception e) {
					Debug.println(getClass(), "Failed to set network of panel builder", e);
				}
				this.controller.getScreen().showProbabilityDistributionPanel(
						builder);
			}
		} else {
			showCPT(s.getNode());
		}
	}

	public void onShapeDeleted(UShape s) {
		if (controller != null) {
			if (s instanceof UShapeLine)
				controller.deleteSelected(((UShapeLine) s).getEdge());
			else {
				controller.deleteSelected(s.getNode());
			}
		} else if (net != null) {
			if (s instanceof UShapeLine) {
				net.removeEdge(((UShapeLine) s).getEdge());
			} else {
				net.removeNode(s.getNode());
			}
		}
	}

	public void onSelectionChanged() {
		if (controller == null)
			return;

		controller.unselectAll();

		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED
					&& shape.getNode() != null) {
				controller.selectNode(shape.getNode());

				if (controller.getScreen().getEvidenceTree() != null)
					controller.getScreen().getEvidenceTree()
							.selectTreeItemByNode(shape.getNode());
			}
		}
		followSelection();
	}

	/** The small window of a number, if it is open, goes to the selected number. */
	private void followSelection() {
		selectionOrPlacesChanged();
		if (controller.getScreen() != null) {
			controller.getScreen().followNumber(controller.getSelectedNode());
		}
	}

	/**
	 * This object is used by GraphPane in order to temporally store all
	 * informations about a node loaded by plugins, between the moment that a
	 * user clicks the "add" button and the moment that the node is actually
	 * created and inserted into canvas. CAUTION: set this before calling
	 * {@link #setAction(GraphAction)}
	 * 
	 * @return the nodeClassDataTransferObject
	 */
	public INodeClassDataTransferObject getNodeDataTransferObject() {
		return nodeClassDataTransferObject;
	}

	/**
	 * This object is used by GraphPane in order to temporally store all
	 * informations about a node loaded by plugins, between the moment that a
	 * user clicks the "add" button and the moment that the node is actually
	 * created and inserted into canvas. CAUTION: set this before calling
	 * {@link #setAction(GraphAction)}
	 * 
	 * @param nodeClassDataTransferObject
	 *            the nodeClassDataTransferObject to set
	 */
	protected void setNodeDataTransferObject(
			INodeClassDataTransferObject nodeClassDataTransferObject) {
		this.nodeClassDataTransferObject = nodeClassDataTransferObject;
	}

	/**
	 * This object manages plugin-loaded nodes.
	 * 
	 * @return the pluginNodeManager
	 */
	protected CorePluginNodeManager getPluginNodeManager() {
		return pluginNodeManager;
	}

	/**
	 * This object manages plugin-loaded nodes.
	 * 
	 * @param pluginNodeManager
	 *            the pluginNodeManager to set
	 */
	protected void setPluginNodeManager(CorePluginNodeManager pluginNodeManager) {
		this.pluginNodeManager = pluginNodeManager;
	}

	/**
	 * {@link #update()} will set {@link UShapeLine#getUseSelection()} to same
	 * value;
	 * 
	 * @see #update()
	 * @see {@link UShapeLine#getUseSelection()}
	 * @return the toUseSelectionForLines
	 */
	public boolean isToUseSelectionForLines() {
		return toUseSelectionForLines;
	}

	/**
	 * {@link #update()} will set {@link UShapeLine#getUseSelection()} to same
	 * value;
	 * 
	 * @see #update()
	 * @see {@link UShapeLine#getUseSelection()}
	 * @param toUseSelectionForLines
	 *            the toUseSelectionForLines to set
	 */
	public void setToUseSelectionForLines(boolean toUseSelectionForLines) {
		this.toUseSelectionForLines = toUseSelectionForLines;
	}
	
	/**
	 * @return the searchPopup
	 */
	public Window getSearchPopup() {
		return searchPopup;
	}
	
	
	
	/**
	 * @return the mainPanel
	 */
	public JPanel getMainPanel() {
		return mainPanel;
	}

	/**
	 * @param mainPanel
	 *            the mainPanel to set
	 */
	public void setMainPanel(JPanel mainPanel) {
		this.mainPanel = mainPanel;
	}

	/**
	 * @return the searchText
	 */
	public JTextField getSearchText() {
		return searchText;
	}

	/**
	 * @param searchText
	 *            the searchText to set
	 */
	public void setSearchText(JTextField searchText) {
		this.searchText = searchText;
	}

	/**
	 * @return the searchToolBar
	 */
	public JToolBar getSearchToolBar() {
		return searchToolBar;
	}

	/**
	 * @param searchToolBar
	 *            the searchToolBar to set
	 */
	public void setSearchToolBar(JToolBar searchToolBar) {
		this.searchToolBar = searchToolBar;
	}

	/**
	 * @return the nodeTable
	 */
	public JTable getNodeTable() {
		return nodeTable;
	}

	/**
	 * @param nodeTable
	 *            the nodeTable to set
	 */
	public void setNodeTable(JTable nodeTable) {
		this.nodeTable = nodeTable;
	}

	/**
	 * @return the tableScrollPane
	 */
	public JScrollPane getTableScrollPane() {
		return tableScrollPane;
	}

	/**
	 * @param tableScrollPane
	 *            the tableScrollPane to set
	 */
	public void setTableScrollPane(JScrollPane tableScrollPane) {
		this.tableScrollPane = tableScrollPane;
	}
	
	public Boolean isFilterNodeFunctionality() {
		return filterNodeFunctionality;
	}
	
	private void unselectAllNodes(){
		for(Node node: nodeList){
			node.setSelected(false);
			UShape shape = getNodeUShape(node);
			if (shape != null) {
				shape.setState(UShape.STATE_NONE, null);
			}
		}
	}
	
	/**
	 * @return a list of commands that will be executed by {@link #update()} in
	 *         order to update the labels of each node. Default value is a list
	 *         only containing {@link #DEFAULT_LABEL_UPDATER}. Commands will be
	 *         executed in a chain, and the first successful run will cause the
	 *         chain to be stopped (so specializations should be added to the
	 *         beginning of the chain).
	 * 
	 * @see #DEFAULT_LABEL_UPDATER
	 * @see #UPDATE_LABEL_WITH_NAME
	 * @see #UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public List<LabelUpdaterCommand> getLabelUpdaterChain() {
		if (labelHandlers == null) {
			labelHandlers = new ArrayList<LabelUpdaterCommand>(1);
		}
		if (labelHandlers.isEmpty()) {
			labelHandlers.add(DEFAULT_LABEL_UPDATER);
		}
		return labelHandlers;
	}

	/**
	 * @param labelUpdaterCommands
	 *            : a list of commands that will be executed by
	 *            {@link #update()} in order to update the labels of each node.
	 *            Default value is a list only containing
	 *            {@link #DEFAULT_LABEL_UPDATER}. Commands will be executed in a
	 *            chain, and the first successful run will cause the chain to be
	 *            stopped (so specializations should be added to the beginning
	 *            of the chain).
	 * 
	 * @see #DEFAULT_LABEL_UPDATER
	 * @see #UPDATE_LABEL_WITH_NAME
	 * @see #UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public void setLabelUpdaterChain(List<LabelUpdaterCommand> labelUpdaterCommands) {
		this.labelHandlers = labelUpdaterCommands;
	}
	

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	@Override
	public void setTextOutputMode(String str) {
		super.setTextOutputMode(str);
		if (str == null) {
			setLabelUpdaterChain(Collections.singletonList(DEFAULT_LABEL_UPDATER));
		} else if (str.equals(TEXTOUTPUTMODEMODE_USE_NAME)) {
			setLabelUpdaterChain(Collections.singletonList(UPDATE_LABEL_WITH_NAME));
		} else if (str.equals(TEXTOUTPUTMODEMODE_USE_DESC)) {
			setLabelUpdaterChain(Collections.singletonList(UPDATE_LABEL_WITH_DESCRIPTION));
		} else {
			setLabelUpdaterChain(Collections.singletonList(DEFAULT_LABEL_UPDATER));
		}
	}
	
	// ---------------------------------------------------------------------------------
	// Edit commands: shared by the canvas key listener and the Edit menu (EditMenu).
	// ---------------------------------------------------------------------------------

	/**
	 * Selects every node on the canvas and tells the controller, as selecting with the mouse
	 * does, so the rest of the window (e.g. the evidence tree) follows (CORE-26).
	 */
	public void selectAllNodes() {
		if (isCompiled() && stepsOfBothViews() != null) { // Beliefs of Core 5.0 shows them as cards
			controller.getScreen().getBeliefs().getCanvas().selectAll();
			return;
		}
		for (Node node : controller.getGraph().getNodes()) {
			UShape shape = getNodeUShape(node);
			if (shape != null) {
				shape.setState(UShape.STATE_SELECTED, null);
			}
		}
		onSelectionChanged();
	}

	/**
	 * True if the network can be edited here: false while its window is in compiled
	 * (inference) mode, where cut, paste and delete must not change the structure (CORE-10), and while
	 * it compiles or its beliefs are updated on a background thread, which would calculate with a network
	 * that changes under it (#4217). Copy and Select All only read, so they work always.
	 */
	public boolean isStructureEditable() {
		return !isCompiled() && !isCompiling();
	}

	private boolean isCompiled() {
		NetworkWindow window = controller == null ? null : controller.getScreen();
		return window != null && window.isCompiled();
	}

	private boolean isCompiling() {
		NetworkWindow window = controller == null ? null : controller.getScreen();
		return window != null && window.isCompiling();
	}

	/** True if at least one node is selected. */
	public boolean hasSelectedNodes() {
		return !getSelectedGroup().isEmpty();
	}

	/**
	 * Copies the selected nodes to UnBBayes's internal clipboard, as a
	 * {@link SelectionSnapshot}: each node's parents and table are frozen now, so later edits
	 * (or a cut) cannot change what gets pasted. Does nothing if no node is selected.
	 */
	public void copySelection() {
		List<Node> group = getSelectedGroup();
		if (!group.isEmpty()) {
			InternalClipboard.getInstance().putToClipboard(
					SelectionSnapshot.capture(controller.getGraph(), group));
		}
	}

	/**
	 * Copies the selected nodes to the internal clipboard, then deletes them from the network.
	 * The snapshot is taken before deleting, so pasting brings back the arcs and tables the
	 * nodes had (issue #9).
	 */
	public void cutSelection() {
		endTableEditing(); // before the tables change under a number that is being typed
		if (!isStructureEditable()) {
			return;
		}
		List<Node> group = getSelectedGroup();
		if (!group.isEmpty()) {
			if (refusesDeletion(group, getSelectedArcs())) {
				return; // before the clipboard changes
			}
			// order matters: deleting first would strip the arcs and shrink the tables
			InternalClipboard.getInstance().putToClipboard(
					SelectionSnapshot.capture(controller.getGraph(), group));
			deleteSelectedRecordingUndo(resource.getString("cutItem"));
		}
	}

	/**
	 * Pastes the nodes on the internal clipboard, near the last mouse position, and selects
	 * the pasted copies. Does nothing if the clipboard holds no nodes.
	 * <p>
	 * What the copies are linked to:
	 * <ul>
	 * <li>arcs between copied nodes are recreated between the copies;</li>
	 * <li>an arc from a parent that was not copied is kept if that parent is in this network
	 * (copy-paste or cut-paste in the same network), so the table is copied exactly;</li>
	 * <li>otherwise (pasting into another network, or the parent was deleted) the copy has no
	 * such parent, its table is averaged over that parent's states, weighted by its marginal
	 * when one is known, and the user is told (see {@link #setPasteWarningHandler}).</li>
	 * </ul>
	 * Node types that cannot be copied yet are skipped, with a warning. So is a node whose table is calculated from a distribution
	 * that uses a parent the copy can't be linked to (issue #3483); a child of such a node follows the same rules.
	 * <p>
	 * If a number above a typed-in table has other bins than when the node was copied, it gets the bins from the copy back. If that
	 * would change something the user chose, the node isn't pasted, with a warning ({@link BinsFromCopy}).
	 */
	@SuppressWarnings("unchecked")
	public void pasteFromClipboard() {
		endTableEditing(); // before the tables change under a number that is being typed
		if (!isStructureEditable()) {
			return;
		}
		Object fromClipboard = InternalClipboard.getInstance().getFromClipboard();
		SelectionSnapshot snapshot;
		if (fromClipboard instanceof SelectionSnapshot) {
			snapshot = (SelectionSnapshot) fromClipboard;
		} else if (fromClipboard instanceof List) {
			// older callers (and plug-ins) may still put a plain list of nodes on the clipboard
			snapshot = SelectionSnapshot.capture(null, (List<Node>) fromClipboard);
		} else {
			return;
		}
		if (snapshot.isEmpty()) {
			return;
		}
		try {
			List<Node> pasted = new ArrayList<Node>();
			Map<ProbabilisticNode, NumericPart> numericParts = new IdentityHashMap<ProbabilisticNode, NumericPart>();
			BinsFromCopy bins = new BinsFromCopy(controller.getNetwork(), resource.getString("pasteItem"), afterUndoOrRedo);
			List<String> warnings = pasteSupport.pasteAndDrawNodes(snapshot, pasted, numericParts, bins);
			String problem = recordPaste(pasted, numericParts, bins, snapshot.getLearnedFromFile());
			if (problem != null) {
				warnings = Collections.singletonList(problem); // nothing was pasted
			}
			if (!warnings.isEmpty() && pasteWarningHandler != null) {
				pasteWarningHandler.accept(warnings);
			}
		} catch (Exception ex) {
			Debug.println(GraphPane.class, "Error pasting", ex);
		}
	}

	/**
	 * Receives the messages a paste produced (parents that could not be linked, nodes that
	 * could not be copied). By default they are shown in a dialog; tests and embedding
	 * applications can replace that. Null means ignore them.
	 */
	private java.util.function.Consumer<List<String>> pasteWarningHandler = new java.util.function.Consumer<List<String>>() {
		public void accept(final List<String> warnings) {
			if (GraphicsEnvironment.isHeadless()) {
				return;
			}
			// later, so the paste finishes and repaints before the dialog appears
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					JOptionPane.showMessageDialog(GraphPane.this, joinLines(warnings),
							resource.getString("pasteWarningTitle"), JOptionPane.INFORMATION_MESSAGE);
				}
			});
		}
	};

	/** Replaces what happens with paste warnings; see {@link #pasteFromClipboard()}. Null ignores them. */
	public void setPasteWarningHandler(java.util.function.Consumer<List<String>> handler) {
		this.pasteWarningHandler = handler;
	}

	private static String joinLines(List<String> lines) {
		StringBuilder text = new StringBuilder();
		for (String line : lines) {
			if (text.length() > 0) {
				text.append('\n');
			}
			text.append(line);
		}
		return text.toString();
	}

	/** Deletes the selected nodes and arcs; does nothing in compiled mode. */
	public void deleteSelection() {
		endTableEditing(); // before the tables change under a number that is being typed
		if (!isStructureEditable()) {
			return;
		}
		DeleteSelectedShape();
	}

	// ---------------------------------------------------------------------------------
	// Undo / redo (issue #12, ADR-002). Recorded: delete, cut, paste, add node, add arc,
	// move, resize, and edits to a node's name, description, states and table.
	// ---------------------------------------------------------------------------------

	/** How many steps undo keeps (ADR-002). */
	public static final int UNDO_LIMIT = 100;

	private final UndoManager undoManager = createUndoManager();

	/** In the windows of Core 5.0 the same list also has the observations made in <i>Beliefs</i> (#2999). */
	private UndoManager createUndoManager() {
		UndoManager manager = WindowStyle.current() == WindowStyle.NEW
				? new ViewSteps(() -> controller == null ? null : controller.getGraph()) : new UndoManager();
		manager.setLimit(UNDO_LIMIT);
		return manager;
	}

	/** This canvas's undo history. */
	public UndoManager getUndoManager() {
		return undoManager;
	}

	/** True if there is an edit to undo and the network can be edited (neither compiled nor compiling). */
	public boolean canUndo() {
		return isStructureEditable() && undoManager.canUndo();
	}

	/** True if there is an edit to redo and the network can be edited (neither compiled nor compiling). */
	public boolean canRedo() {
		return isStructureEditable() && undoManager.canRedo();
	}

	private void endTableEditing() {
		if (controller != null && controller.getScreen() != null) {
			controller.getScreen().endTableEditing();
		}
	}

	private void dropTableEditing() {
		if (controller != null && controller.getScreen() != null) {
			controller.getScreen().dropTableEditing();
		}
	}

	/** Undoes the last recorded edit, if any; in compiled mode, the last change of the evidence. Does nothing while the network compiles. */
	public void undo() {
		if (isCompiling()) {
			return; // also before the typed text is applied, which changes the network too
		}
		dropTableEditing(); // a number that is being typed into the table would otherwise land on top of the step
		applyTypedText(); // it is the last thing the user did
		ViewSteps steps = stepsOfBothViews();
		if (steps != null) {
			try {
				steps.undoWhereMade();
			} catch (CannotUndoException e) {
				Debug.println(GraphPane.class, "Cannot undo; clearing the undo history", e);
				undoManager.discardAllEdits();
			}
			showInNumbers();
		} else if (evidence() != null) {
			evidence().undoEvidence();
		} else if (canUndo()) {
			try {
				undoManager.undo();
			} catch (CannotUndoException e) {
				// e.g. a later edit that undo does not track yet took a deleted node's name;
				// the manager's position is unreliable now, so start a fresh history
				Debug.println(GraphPane.class, "Cannot undo; clearing the undo history", e);
				undoManager.discardAllEdits();
			}
			showInNumbers();
		}
	}

	/** @return the steps of <i>Model</i> and <i>Beliefs</i> of Core 5.0 (#2989); null if this window has no cards, or doesn't show them now */
	ViewSteps stepsOfBothViews() {
		if (!(undoManager instanceof ViewSteps) || !((ViewSteps) undoManager).isConnected()) {
			return null;
		}
		return isCompiled() && !controller.getScreen().getBeliefs().isOpen() ? null : (ViewSteps) undoManager;
	}

	/** @return who takes evidence back in a compiled window, where the network can't be edited (#4031); else null */
	private SENController evidence() {
		return controller == null || controller.getScreen() == null || !controller.getScreen().isCompiled() ? null : controller.getSENController();
	}

	private void applyTypedText() {
		NetworkWindow screen = controller == null ? null : controller.getScreen();
		if (screen != null) {
			screen.applyTypedText();
		}
	}

	/** Redoes the last undone edit, if any; in compiled mode, the last change of the evidence that was undone. Does nothing while the network compiles. */
	public void redo() {
		if (isCompiling()) {
			return;
		}
		dropTableEditing(); // a number that is being typed into the table would otherwise land on top of the step
		applyTypedText();
		ViewSteps steps = stepsOfBothViews();
		if (steps != null) {
			try {
				steps.redoWhereMade();
			} catch (CannotRedoException e) {
				Debug.println(GraphPane.class, "Cannot redo; clearing the undo history", e);
				undoManager.discardAllEdits();
			}
			showInNumbers();
		} else if (evidence() != null) {
			evidence().redoEvidence();
		} else if (canRedo()) {
			try {
				undoManager.redo();
			} catch (CannotRedoException e) {
				Debug.println(GraphPane.class, "Cannot redo; clearing the undo history", e);
				undoManager.discardAllEdits();
			}
			showInNumbers();
		}
	}

	/**
	 * Deletes the selected nodes and arcs, recording the deletion so it can be undone.
	 * Every delete path (Delete key, Edit menu, toolbar) ends here.
	 */
	@Override
	public void DeleteSelectedShape() {
		deleteSelectedRecordingUndo(resource.getString("deleteItem"));
	}

	/**
	 * Deletes the selection like {@link UCanvas#DeleteSelectedShape()}, after capturing it
	 * in a {@link NodeGroupSnapshot} that undo puts back.
	 *
	 * @param editName how the edit is named in the Edit menu ("Delete", "Cut")
	 */
	private void deleteSelectedRecordingUndo(String editName) {
		Graph graph = controller == null ? null : controller.getGraph();
		List<Node> nodes = getSelectedGroup();
		List<Edge> arcs = getSelectedArcs();
		if (!(graph instanceof Network) || (nodes.isEmpty() && arcs.isEmpty())) {
			super.DeleteSelectedShape();
			onSelectionChanged();
			return;
		}
		if (refusesDeletion(nodes, arcs)) {
			return;
		}
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture((Network) graph, nodes, arcs);
		super.DeleteSelectedShape();
		// the deleted shapes are gone: the controller must not keep one of their nodes (#95)
		onSelectionChanged();
		// the table panel may show a node just deleted (or a child that lost a parent)
		refreshTablePanel();
		record(new NodeGroupEdit(snapshot, (Network) graph, true, editName, afterUndoOrRedo));
	}

	/** How many lines a message about several nodes may have. */
	private static final int MAX_LINES = 8;

	/**
	 * Refuses to delete a node or an arc while a distribution uses it (issue #3483), and says so with one line for each.
	 * @return whether it was refused
	 */
	private boolean refusesDeletion(List<Node> nodes, List<Edge> arcs) {
		List<String> lines = new ArrayList<String>();
		boolean onlyArcs = true;
		for (Node node : nodes) {
			List<String> users = new ArrayList<String>();
			for (Node child : node.getChildren()) {
				if (!containsSameNode(nodes, child) && NumericNodes.uses(child, node) && !marksLines(child)) {
					users.add(child.getName());
				}
			}
			if (!users.isEmpty()) {
				onlyArcs = false;
				lines.add(text(users.size() == 1 ? "nodeUsedByOne" : "nodeUsedBySeveral", node.getName(), String.join(", ", users)));
			}
		}
		for (Edge arc : arcs) {
			Node parent = arc.getOriginNode();
			Node child = arc.getDestinationNode();
			if (!containsSameNode(nodes, parent) && !containsSameNode(nodes, child) && NumericNodes.uses(child, parent)
					&& !marksLines(child)) {
				lines.add(text("arcUsedDelete", parent.getName(), child.getName()));
			}
		}
		if (lines.isEmpty()) {
			return false;
		}
		if (lines.size() > MAX_LINES) {
			String more = text("pasteMore", lines.size() - MAX_LINES);
			lines = new ArrayList<String>(lines.subList(0, MAX_LINES));
			lines.add(more);
		}
		tellRefused(onlyArcs && nodes.isEmpty() && arcs.size() == 1 ? "arcNotDeletedTitle" : "nothingDeletedTitle", joinLines(lines));
		return true;
	}

	/** The numbers of this window, or null; they mark lines that name something that goes away (issue #2804). */
	private transient NumberEditing numbers;

	void setNumbers(NumberEditing numbers) {
		this.numbers = numbers;
	}

	private boolean marksLines(Node child) {
		return numbers != null && numbers.isEditable(child);
	}

	static String text(String key, Object... arguments) {
		return java.text.MessageFormat.format(resource.getString(key), arguments);
	}

	/**
	 * Puts an edit that is done into the undo history, with the calculated tables that follow it, as one step (issue #3483). If
	 * they can't follow, the edit is taken back and the user reads why.
	 * @return whether the edit stays
	 */
	private boolean record(UndoableEdit edit) {
		return record(edit, null, Collections::<ProbabilisticNode, NumericPart>emptyMap, UnaryOperator.identity(),
				Collections.<Node, List<String>>emptyMap());
	}

	/**
	 * @param burstKey see {@link #recordNodeEdit}
	 * @param parts gives the nodes that get another distribution with the edit
	 * @param renaming what the edit does to the names in lines that aren't finished
	 * @param statesBefore a node whose states the edit changes, with the ones it had; or nothing
	 */
	private boolean record(UndoableEdit edit, Object burstKey, Supplier<Map<ProbabilisticNode, NumericPart>> parts,
			UnaryOperator<CaseLines> renaming, Map<Node, List<String>> statesBefore) {
		boolean stays = addToHistory(edit, burstKey, parts, renaming, statesBefore);
		showInNumbers(); // a marked node may have gone away, or have another name
		return stays;
	}

	private void showInNumbers() {
		if (numbers != null) {
			numbers.networkChanged();
		}
	}

	/** @return in which numbers fewer steps would make the table of this node smaller, as a line of its own; empty if in none */
	private String wayWithFewerSteps(String tooLarge, Map<String, List<Node>> above) {
		List<Node> numbersInTable = new ArrayList<Node>(above.getOrDefault(tooLarge, Collections.<Node>emptyList()));
		controller.getGraph().getNodes().stream().filter(node -> node.getName().equals(tooLarge)).forEach(numbersInTable::add);
		List<String> names = numbersInTable.stream().filter(node -> numbers != null && numbers.isEditableNumber(node)
				&& NumberOrStates.canChangeSteps(node)).map(Node::getName).collect(Collectors.toList());
		return names.isEmpty() ? "" : "\n" + text("tableTooLargeWay", NumberEditing.together(names, "conditionOr", names.size()));
	}

	private boolean addToHistory(UndoableEdit edit, Object burstKey, Supplier<Map<ProbabilisticNode, NumericPart>> parts,
			UnaryOperator<CaseLines> renaming, Map<Node, List<String>> statesBefore) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (!(graph instanceof Network) || !NumericNodes.anyIn((Network) graph)) {
			undoManager.addEdit(edit);
			return true;
		}
		Map<ProbabilisticNode, NumericPart> changed;
		NumberEditing.Below below;
		try {
			changed = parts.get();
			below = numbers == null ? null : numbers.below(changed, null, renaming, statesBefore);
			changed = below == null ? changed : below.getParts();
		} catch (NumericModelException e) {
			String why = notCalculated(e, graph.getNodes());
			edit.undo();
			tellRefused("nothingChangedTitle", why);
			return false;
		}
		List<Node> nodes = new ArrayList<Node>(graph.getNodes());
		Map<String, List<Node>> above = new HashMap<String, List<Node>>(); // with the new arc, which goes away if it is refused
		nodes.forEach(node -> above.put(node.getName(), new ArrayList<Node>(node.getParents())));
		try {
			UndoableEdit step = NumericNodes.follow((Network) graph, edit, changed, afterUndoOrRedo);
			step = below == null ? step : below.mark(step, afterUndoOrRedo);
			undoManager.addEdit(burstKey == null ? step : new CellEdits(step, burstKey));
			return true;
		} catch (NumericModelException e) {
			String why = notCalculated(e, nodes);
			tellRefused("nothingChangedTitle", e instanceof TableTooLargeException ? why + wayWithFewerSteps(NotCalculated.nodeOf(e, nodes), above) : why);
			return false;
		}
	}

	/**
	 * Makes a change of a numeric node (issue #2804) and records it as one step.
	 * @param change does it, with what to run after each undo and redo, and returns the step, or null if nothing changed
	 * @return null, or why nothing was changed
	 */
	String recordNumberChange(java.util.function.Function<Runnable, UndoableEdit> change) {
		try {
			UndoableEdit edit = change.apply(afterUndoOrRedo);
			if (edit != null) {
				undoManager.addEdit(edit);
				showInNumbers();
			}
			return null;
		} catch (NumericModelException e) {
			return notCalculated(e, controller.getGraph().getNodes());
		}
	}

	/** @return why the change was taken back, for the user; the engine's own message is for developers */
	private static String notCalculated(NumericModelException e, List<Node> nodes) {
		Debug.println(GraphPane.class, "The edit was taken back", e);
		return NotCalculated.text(e, nodes);
	}

	/**
	 * Records that {@code pasted} were just added by a paste, and calculates the tables that come from a distribution, all as one step.
	 * @param numericParts what the tables of some of them are calculated from
	 * @param bins what changed before, so that their typed-in tables fit
	 * @param learnedFromFile the note of the network that the nodes come from, or null
	 * @return null, or why the nodes were taken out again
	 */
	private String recordPaste(List<Node> pasted, Map<ProbabilisticNode, NumericPart> numericParts, BinsFromCopy bins,
			String learnedFromFile) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (graph instanceof Network && !pasted.isEmpty()) {
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture((Network) graph, pasted,
					Collections.<Edge> emptyList());
			UndoableEdit edit = bins.before(
					new NodeGroupEdit(snapshot, (Network) graph, false, resource.getString("pasteItem"), afterUndoOrRedo));
			String noteBefore = LearnedFromFile.textOf(graph);
			LearnedFromFile.addFrom(graph, learnedFromFile); // the tables bring their numbers along (#3408)
			UndoableEdit note = LearnedFromFileEdit.between(graph, noteBefore);
			if (note != null) {
				edit = NumericNodes.together(resource.getString("pasteItem"), Arrays.asList(edit, note));
			}
			if (numericParts.isEmpty()) {
				// ordinary nodes change no calculated table, so one elsewhere can't be a reason to refuse them
				undoManager.addEdit(edit);
				return null;
			}
			List<Node> all = new ArrayList<Node>(((Network) graph).getNodes()); // a refused paste takes its nodes out again
			try {
				undoManager.addEdit(NumericNodes.follow((Network) graph, edit, numericParts, afterUndoOrRedo));
			} catch (NumericModelException e) {
				return notCalculated(e, all);
			}
		}
		return null;
	}

	/** Where every node was when the current drag started; null when no drag is under way. */
	private Map<Node, java.awt.geom.Rectangle2D.Double> boundsAtGestureStart;

	/**
	 * Remembers where every node is, because a move or resize may start (undo slice 4,
	 * ADR-002). Skipped in compiled mode, where nothing is recorded.
	 */
	@Override
	public void onGestureStarted(UShape s) {
		super.onGestureStarted(s);
		Graph graph = controller == null ? null : controller.getGraph();
		if (graph instanceof Network && isStructureEditable()) {
			copyShapeBoundsToNodes();
			boundsAtGestureStart = NodeBoundsEdit.capture(graph.getNodes());
		} else {
			boundsAtGestureStart = null;
		}
	}

	/**
	 * Writes every node shape's location and size into its node. The shapes do this
	 * themselves when their (queued) component events arrive, which can be after the mouse
	 * is released; reading the nodes before that would miss the end of a drag, so a move
	 * or resize was recorded late, merged with the next one, or not at all (#482, #483).
	 */
	private void copyShapeBoundsToNodes() {
		for (Component component : getComponents()) {
			if (component instanceof UShape) {
				((UShape) component).copyBoundsToNode();
			}
		}
	}

	/**
	 * Records the drag that just ended as one "Move" or "Resize" step, however many pixels
	 * the shapes went through. A press and release that moved nothing records nothing.
	 */
	@Override
	public void onGestureEnded(UShape s) {
		super.onGestureEnded(s);
		Map<Node, java.awt.geom.Rectangle2D.Double> before = boundsAtGestureStart;
		boundsAtGestureStart = null;
		Graph graph = controller == null ? null : controller.getGraph();
		if (before == null || !(graph instanceof Network)) {
			return;
		}
		copyShapeBoundsToNodes();
		selectionOrPlacesChanged();
		NodeBoundsEdit edit = NodeBoundsEdit.between(before, graph.getNodes(),
				resource.getString("moveEdit"), resource.getString("resizeEdit"), afterUndoOrRedo);
		if (edit != null) {
			undoManager.addEdit(edit);
			fitBoxesToNames(); // what was in the way may have moved
		}
	}

	/** <i>Align</i> and the equal gaps of <i>Distribute</i> are one step each, like a drag (#4973). */
	@Override
	public void onAlignNodes(String how) {
		asOneMove(() -> super.onAlignNodes(how));
	}

	/** Spreading the chosen nodes across, so that none covers another, is one step (#4973). */
	@Override
	public void redistributeUShapeProbabilisticNode() {
		asOneMove(super::redistributeUShapeProbabilisticNode);
	}

	/** Spreading the chosen nodes down is one step (#4973). */
	@Override
	public void redistributeUShapeProbabilisticNodeVertically() {
		asOneMove(super::redistributeUShapeProbabilisticNodeVertically);
	}

	/**
	 * Runs a command that moves nodes and records it as one "Move" step: it is reported as a gesture. A command that moves nothing
	 * records nothing. A canvas that records such a command itself (the MEBN editor's) overrides this to only run it.
	 *
	 * @param command what moves the nodes
	 */
	protected void asOneMove(Runnable command) {
		onGestureStarted(null);
		try {
			command.run();
		} finally {
			onGestureEnded(null);
		}
	}

	/**
	 * Records that the user just added {@code node} with one of the "add node" tools, so
	 * Edit → Undo removes it again. Nothing is recorded if the node did not end up in the
	 * network (e.g. a plug-in builder failed).
	 */
	private void recordAddedNode(Node node) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (graph instanceof Network && graph.getNodes().contains(node)) {
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture((Network) graph,
					Collections.singletonList(node), Collections.<Edge> emptyList());
			undoManager.addEdit(new NodeGroupEdit(snapshot, (Network) graph, false,
					resource.getString("addNodeEdit"), afterUndoOrRedo));
			addedHere.add(node);
		}
	}

	/** The nodes that the user added with a tool, so that nobody has typed their first table. */
	private final java.util.Set<Node> addedHere = Collections.newSetFromMap(new java.util.IdentityHashMap<Node, Boolean>());

	/** @return whether the user added this node here, with a tool: not from a file, not pasted */
	boolean isAddedHere(Node node) {
		return addedHere.contains(node);
	}

	/**
	 * Records that the user just drew {@code edge}. Undo removes it and writes back the
	 * child's table as it was before ({@code childBefore}), rather than averaging the new
	 * parent away, so edits made to the bigger table don't leak into the restored one.
	 *
	 * @return false if a calculated table couldn't follow, so that the arc is gone again
	 */
	private boolean recordAddedArc(Edge edge, NodeGroupSnapshot.TableState childBefore) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (graph instanceof Network && containsSameEdge(graph.getEdges(), edge)) {
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture((Network) graph,
					Collections.<Node> emptyList(), Collections.singletonList(edge));
			return record(new NodeGroupEdit(snapshot, (Network) graph, false,
					resource.getString("addArcEdit"), afterUndoOrRedo, childBefore));
		}
		return true;
	}

	/**
	 * True if this canvas says no to an arc that would make a cycle, or be the second one between two nodes (issue #3483). A
	 * canvas of its own class, such as those for MEBN fragments and OOBN classes, has its own rules and may override this.
	 */
	protected boolean isDrawnArcChecked() {
		return getClass() == GraphPane.class;
	}

	/** Checks an arc the user has just drawn; if it can't stay, the user reads why. */
	private boolean refusesDrawnArc(Edge drawn) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (!isDrawnArcChecked() || !(graph instanceof Network)) {
			return false;
		}
		Node parent = drawn.getOriginNode();
		Node child = drawn.getDestinationNode();
		if (parent == child) {
			return true; // released on the node where it began: the user changed their mind, or only clicked
		}
		ArcTurnEdit.Refusal refusal = ArcTurnEdit.refusalOfNew((Network) graph, parent, child);
		String message = refusal == null ? numberRefusedBy(parent, child) : "drawArcCycle";
		if (message == null) {
			return false;
		}
		if (refusal == ArcTurnEdit.Refusal.ARC_EXISTS) {
			message = parent.getChildren().contains(child) ? "drawArcExists"
					: WindowStyle.current() == WindowStyle.NEW ? "drawArcOtherWayNew" : "drawArcOtherWay";
		}
		tellArcRefused("drawArcRefusedTitle", message, drawn);
		return true;
	}

	/** @return the message for a decision or a utility node that would depend on a number, or null if the arc is allowed */
	private static String numberRefusedBy(Node parent, Node child) {
		if (!NumericNodes.isNumber(parent)) {
			return null;
		}
		return child instanceof DecisionNode ? "arcNumberToDecision" : child instanceof UtilityNode ? "arcNumberToUtility" : null;
	}

	private void tellArcRefused(String titleKey, String messageKey, Edge edge) {
		tellRefused(titleKey, text(messageKey, edge.getOriginNode().getName(), edge.getDestinationNode().getName()));
	}

	void tellRefused(String titleKey, String message) {
		if (refusalHandler != null) {
			refusalHandler.accept(resource.getString(titleKey), message);
		}
	}

	/** An arc is turned only where the network can be edited, as with every other change of its structure. */
	@Override
	public boolean isArcTurnEnabled() {
		return isStructureEditable();
	}

	/**
	 * Turns an arc as one undo step, with the tables of both nodes (issue #3483). An arc that can't be turned stays, and the
	 * user reads why. A canvas whose graph isn't a {@link Network} with this arc can't record the step and turns it as before.
	 */
	@Override
	public void turnArc(Edge edge) {
		if (!isStructureEditable()) {
			return;
		}
		Graph graph = controller == null ? null : controller.getGraph();
		if (!(graph instanceof Network) || !containsSameEdge(graph.getEdges(), edge)) {
			super.turnArc(edge);
			return;
		}
		ArcTurnEdit.Refusal refusal = ArcTurnEdit.refusal((Network) graph, edge);
		String message = refusal == null ? numberRefusedBy(edge.getDestinationNode(), edge.getOriginNode()) : messageKey(refusal);
		if (message == null && NumericNodes.uses(edge.getDestinationNode(), edge.getOriginNode()) && !marksLines(edge.getDestinationNode())) {
			message = "arcUsedInvert";
		}
		ArcTurnEdit edit = null;
		if (message == null) {
			try {
				edit = ArcTurnEdit.turn((Network) graph, edge, resource.getString(WindowStyle.current() == WindowStyle.NEW ? "invertArcStep" : "invertArcEdit"), afterUndoOrRedo);
			} catch (IllegalArgumentException e) {
				Debug.println(GraphPane.class, "A node refused its new parent", e); // a rule of a plug-in's node
				message = messageKey(ArcTurnEdit.Refusal.PARENT_NOT_ALLOWED);
			}
		}
		if (message != null) {
			tellArcRefused("invertArcRefusedTitle", message, edge);
			return;
		}
		if (record(edit)) {
			afterUndoOrRedo.run();
		}
	}

	private static String messageKey(ArcTurnEdit.Refusal refusal) {
		switch (refusal) {
		case CYCLE:
			return "invertArcCycle";
		case ARC_EXISTS:
			return "invertArcExists";
		default:
			return "invertArcParent";
		}
	}

	/** Shows why an edit was refused, by default in a dialog. */
	private java.util.function.BiConsumer<String, String> refusalHandler = new java.util.function.BiConsumer<String, String>() {
		public void accept(final String title, final String message) {
			if (GraphicsEnvironment.isHeadless()) {
				return;
			}
			// later, so the menu of the arc closes before the dialog appears
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					JOptionPane.showMessageDialog(GraphPane.this, message, title,
							JOptionPane.INFORMATION_MESSAGE);
				}
			});
		}
	};

	/** Replaces what happens when this canvas refuses an edit; it gets the title and the message. Null ignores it. */
	public void setRefusalHandler(java.util.function.BiConsumer<String, String> handler) {
		this.refusalHandler = handler;
	}

	/** True if {@code edges} holds this very edge object ({@link Edge#equals} compares ends). */
	private static boolean containsSameEdge(List<Edge> edges, Edge edge) {
		for (Edge candidate : edges) {
			if (candidate == edge) {
				return true;
			}
		}
		return false;
	}

	/** The arcs whose lines are selected on the canvas. */
	private List<Edge> getSelectedArcs() {
		List<Edge> arcs = new ArrayList<Edge>();
		for (Component component : getComponents()) {
			if (component instanceof UShapeLine
					&& UShape.STATE_SELECTED.equals(((UShapeLine) component).getState())
					&& ((UShapeLine) component).getEdge() != null) {
				arcs.add(((UShapeLine) component).getEdge());
			}
		}
		return arcs;
	}

	/**
	 * After undo or redo: nothing stays selected, the canvas is redrawn from the network,
	 * and the table panel above it is brought up to date (see {@link #refreshTablePanel()}).
	 */
	private final Runnable afterUndoOrRedo = new Runnable() {
		public void run() {
			if (controller != null) {
				controller.unselectAll();
			}
			update();
			refreshTablePanel();
			showInNumbers(); // the assistant undoes steps without this canvas
			repaint();
		}
	};

	/**
	 * Brings the table panel (the CPT, name and description above the canvas) up to date
	 * after undo or redo. If the node it shows is no longer in the network (e.g. "Add Node"
	 * was undone), the panel is cleared, so it does not keep showing a node that is gone;
	 * otherwise it is rebuilt, since the node's table may have changed (e.g. an arc into it
	 * was removed).
	 */
	void refreshTablePanel() {
		NetworkWindow screen = controller == null ? null : controller.getScreen();
		Graph graph = controller == null ? null : controller.getGraph();
		if (screen == null || graph == null) {
			return;
		}
		Node owner = screen.getTableOwner();
		if (owner != null && !showPanelOf(owner)) {
			screen.clearTable();
		}
	}

	/**
	 * Builds the panel above the canvas for a node, the way selecting it does. While the network is compiled, selecting a node only
	 * changes the name and the description there.
	 * @return whether the node is in the network; if not, nothing is changed
	 */
	boolean showPanelOf(Node node) {
		Graph graph = controller == null ? null : controller.getGraph();
		UShape shape = graph != null && containsSameNode(graph.getNodes(), node) ? getNodeUShape(node) : null;
		if (shape == null) {
			return false;
		}
		onShapeChanged(shape);
		return true;
	}

	/** True if {@code nodes} holds this very node object ({@link Node#equals} compares names). */
	private static boolean containsSameNode(List<? extends Node> nodes, Node node) {
		for (Node candidate : nodes) {
			if (candidate == node) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------------------------
	// Undo slice 5 (issue #12, ADR-002): edits to one node's name, description, states
	// and table. Each is one NodeEdit; cell edits to a shown table coalesce.
	// ---------------------------------------------------------------------------------

	/**
	 * The node's properties now, to pass to {@link #recordNodeEdit} after changing it; null
	 * if nothing would be recorded (no network, compiled mode, no node, or a node that is
	 * not in the network). While the network compiles it is recorded: a field that loses the
	 * focus when the compilation starts still applies its text, and that must be undoable later.
	 */
	public NodeEdit.State captureNodeForUndo(Node node) {
		Graph graph = controller == null ? null : controller.getGraph();
		if (node == null || !(graph instanceof Network) || isCompiled()
				|| !containsSameNode(graph.getNodes(), node)) {
			return null; // e.g. a table still shown for a node no longer in the network
		}
		return NodeEdit.capture((Network) graph, node);
	}

	/**
	 * Records the change made to a node since {@code before} as one undo step, unless
	 * nothing changed. Calculated tables follow it, and distributions that name the node or its
	 * states get the new names. A change that isn't possible is taken back, and the user reads
	 * why: the table of a node whose table is calculated, the states of a number, or one that
	 * would leave another node's distribution without a state it uses (issue #3483).
	 *
	 * @param before      {@link #captureNodeForUndo} from just before the change; null
	 *                    records nothing
	 * @param resourceKey key of the step's name in the GUI resources, e.g. "renameEdit"
	 * @param burstKey    consecutive edits with the same non-null key become one step (see
	 *                    {@link NodeEdit#addEdit}); null for a step of its own
	 */
	public void recordNodeEdit(NodeEdit.State before, String resourceKey, Object burstKey) {
		if (before == null) {
			return;
		}
		final Node node = before.getNode();
		NodeEdit edit = NodeEdit.between(before, resource.getString(resourceKey), burstKey,
				new Runnable() {
					public void run() {
						afterNodeEditUndoneOrRedone(node);
					}
				});
		if (edit == null) {
			return;
		}
		boolean otherStates = !stateNames(node).equals(before.getStates());
		boolean otherTable = TABLE_EDITS.contains(resourceKey);
		if (!otherStates && !otherTable && node.getName().equals(before.getName())) {
			undoManager.addEdit(edit); // the description: no table depends on it
			return;
		}
		String refusal = otherStates ? CptTableModel.statesRefusal(node) : otherTable ? CptTableModel.tableRefusal(node) : null;
		if (refusal != null) {
			edit.undo();
			tellRefused("nothingChangedTitle", refusal);
			return;
		}
		if (before.isMove()) {
			record(edit); // no name changed: what names a state stays as written, and the tables are only calculated again
			return;
		}
		record(edit, burstKey, () -> NumericNodes.edited(node, before.getName(), before.getStates()),
				lines -> lines.renamed(before.getName(), node.getName(), NumericNodes.newNames(before.getStates(), node)),
				Collections.singletonMap(node, before.getStates()));
	}

	/** @return whether the node has lines of a formula that aren't finished; they give chances in the order of its states */
	boolean hasUnfinishedLines(Node node) {
		return numbers != null && numbers.hasUnfinishedLines(node);
	}

	/**
	 * As {@link #recordingNodeEdit}, for a change that moves the node's states to other places, so that <i>Undo</i> moves them
	 * back with their numbers (#2986).
	 *
	 * @param order for each new place, the old place of its state
	 */
	void recordingStateMove(Node node, int[] order, Runnable change) {
		endTableEditing();
		NodeEdit.State before = captureNodeForUndo(node);
		if (before != null) {
			before.moves(order);
		}
		try {
			change.run();
		} finally {
			recordNodeEdit(before, "moveStateEdit", null);
		}
	}

	/** Does an entry of the menu <i>Fill</i> with a node's table, as one step of Undo, and draws the table again. */
	void fillTable(Node node, TableFill entry) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		recordingNodeEdit(node, entry.key(), () -> entry.apply(table));
		controller.createTable(node);
	}

	/** The edits that change numbers in a node's table, by the key of their name. */
	private static final List<String> TABLE_EDITS = Collections.unmodifiableList(Arrays.asList("editTableEdit", "tableFunctionEdit",
			"tableFillAddUp", "tableFillShare", "tableFillSame"));

	private static List<String> stateNames(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	/** In the new window, <i>Colour…</i> in the canvas menu is one step of <i>Undo</i>, as the node's panel is (#2986). */
	@Override
	public void onShapeColorChanged(Color color) {
		if (!isStructureEditable()) {
			super.onShapeColorChanged(color);
			return;
		}
		List<Node> chosen = new ArrayList<Node>();
		for (Component each : getComponents()) {
			if (each instanceof UShape && ((UShape) each).getState() == UShape.STATE_SELECTED && ((UShape) each).getNode() != null) {
				chosen.add(((UShape) each).getNode());
			}
		}
		CompoundEdit step = new CompoundEdit();
		for (Node node : chosen) {
			UndoableEdit edit = recoloured(node, color.getRGB());
			if (edit != null) {
				step.addEdit(edit);
			}
		}
		step.end();
		if (WindowStyle.current() != WindowStyle.NEW) {
			super.onShapeColorChanged(color); // the classic window also colours a chosen shape that has no node
		}
		if (step.canUndo() && step.isSignificant()) {
			undoManager.addEdit(step);
			showColours();
		}
	}

	/**
	 * Gives a node a colour of its own, as one step of <i>Undo</i> (#2986). Nothing else about the node changes.
	 *
	 * @param rgb as {@link Node#getColorRGB()}
	 */
	void recolourNode(Node node, int rgb) {
		UndoableEdit edit = recoloured(node, rgb);
		if (edit != null) {
			undoManager.addEdit(edit);
			showColours();
		}
	}

	/**
	 * Paints every node in its colour. Unlike {@link #update()} it leaves the shapes in place, so the selected nodes stay
	 * selected and the keyboard stays where it is.
	 */
	private void showColours() {
		for (Component each : getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() != null) {
				((UShape) each).setBackColor(((UShape) each).getNode().getColor());
			}
		}
		repaint();
		if (coloursShown != null) {
			coloursShown.run();
		}
	}

	/** @param shown run after a node got another colour, or its old one back: for what shows the colour beside the canvas */
	void setColoursShown(Runnable shown) {
		coloursShown = shown;
	}

	/** @return the step that undoes the node's new colour, or null when it had that colour */
	private UndoableEdit recoloured(Node node, int rgb) {
		Integer before = node.getColorRGB();
		node.setColorRGB(rgb);
		return NodeColorEdit.between(node, before, unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.actions.resources.ActionResources.class.getName()).getString("nodeColorEdit"), this::showColours);
	}

	/**
	 * Records a step made in a window beside the canvas, such as <i>Properties</i> or <i>Groups of nodes</i> (#4973).
	 *
	 * @param edit the step, already done
	 */
	void recordStep(UndoableEdit edit) {
		record(edit);
	}

	/** @return what shows the network again after such a step is undone or done again */
	Runnable getStepRefresh() {
		return afterUndoOrRedo;
	}

	/**
	 * Sets the notes of a node, or of the network for no node, as one step of <i>Undo</i> (issue #2986).
	 *
	 * @param node the node, or null for the network's own notes
	 */
	void setNotes(Node node, String notes) {
		String name = resource.getString("notesEdit");
		if (node != null) {
			ExplanationEdit.State before = ExplanationEdit.capture(node);
			node.setExplanationDescription(notes);
			ExplanationEdit edit = ExplanationEdit.between(node, before, name, this::update);
			if (edit != null) {
				record(edit);
			}
			return;
		}
		Network network = (Network) controller.getGraph();
		Object before = network.getProperty(NetIO.NOTES);
		network.addProperty(NetIO.NOTES, notes);
		record(new AbstractUndoableEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public void undo() {
				super.undo();
				network.addProperty(NetIO.NOTES, before == null ? "" : before);
				update();
			}

			@Override
			public void redo() {
				super.redo();
				network.addProperty(NetIO.NOTES, notes);
				update();
			}

			@Override
			public String getPresentationName() {
				return name;
			}
		});
	}

	/**
	 * Runs {@code change} on {@code node} and records what it changed as one undo step
	 * named by {@code resourceKey}. The step is recorded even if {@code change} throws
	 * (part of it may have been done), and the exception then goes on to the caller.
	 */
	public void recordingNodeEdit(Node node, String resourceKey, Runnable change) {
		endTableEditing(); // a number that is being typed counts first, while the table still is the one it was typed into
		NodeEdit.State before = captureNodeForUndo(node);
		try {
			change.run();
		} finally {
			recordNodeEdit(before, resourceKey, null);
		}
	}

	/**
	 * In the new window, gives a node that was just added the full name that was typed, as one <i>Rename</i> step (#2985).
	 *
	 * @return whether it did, see {@link NetworkController#nameNewNode(Node, String)}
	 */
	public boolean nameNewNode(Node node, String typed) {
		if (!isNamesPreferred() || controller == null) {
			return false;
		}
		boolean[] named = new boolean[1];
		recordingNodeEdit(node, "renameEdit", () -> named[0] = controller.nameNewNode(node, typed));
		return named[0];
	}

	/**
	 * Makes these columns add up to 1, as one undo step: each is divided by its sum, and a column of zeros gets the same
	 * probability for every state (#4250). The other columns keep their numbers.
	 */
	void makeColumnsAddUpTo1(Collection<TableCheck.Column> columns) {
		Map<Node, List<TableCheck.Column>> byNode = new java.util.LinkedHashMap<Node, List<TableCheck.Column>>();
		for (TableCheck.Column column : columns) {
			byNode.computeIfAbsent(column.getNode(), node -> new ArrayList<TableCheck.Column>()).add(column);
		}
		List<UndoableEdit> edits = new ArrayList<UndoableEdit>();
		String name = resource.getString("columnsAddUpTo1Edit");
		for (Node node : byNode.keySet()) {
			NodeEdit.State before = captureNodeForUndo(node);
			if (before == null) {
				continue;
			}
			byNode.get(node).forEach(TableCheck.Column::makeAddUpTo1);
			UndoableEdit edit = NodeEdit.between(before, name, null, () -> afterNodeEditUndoneOrRedone(node));
			if (edit != null) {
				edits.add(edit);
			}
		}
		if (!edits.isEmpty()) {
			record(NumericNodes.together(name, edits));
			refreshTablePanel();
		}
	}

	/**
	 * After a node edit is undone or redone: the canvas is redrawn (the name may have
	 * changed) and the node is selected and shown in the table panel, so the user sees
	 * what undo changed. Falls back to the plain refresh if the node is not on the canvas.
	 */
	private void afterNodeEditUndoneOrRedone(Node node) {
		selectAndShow(node);
	}

	/** Selects this node alone and shows its table, name and description. */
	void selectAndShow(Node node) {
		if (controller != null) {
			controller.unselectAll();
		}
		update();
		UShape shape = getNodeUShape(node);
		if (shape != null) {
			shape.setState(UShape.STATE_SELECTED, null);
			onSelectionChanged();
			onShapeChanged(shape); // shows its table, name and description
		} else {
			refreshTablePanel();
		}
		repaint();
	}

	/** How deep we are in {@link #recordTableEdits} listeners; only the outermost records. */
	private int tableEditDepth;

	/**
	 * Records edits the user makes in a node's table panel: a new value in a cell ("Edit
	 * Table") or a new state name in the first column ("Rename State").
	 * <p>
	 * The values are written into the node's table by listeners that the table factory put
	 * on {@code model}. To see the node just before and just after they run, whatever their
	 * order, those listeners are taken off the model and run from one listener that
	 * captures the node around them (the {@link JTable} itself stays registered as it was,
	 * so it repaints as before). Cell edits made while this model is shown coalesce into one
	 * "Edit Table" step: showing the table again (selecting a node) starts a new step.
	 *
	 * @param model the table model shown in the panel
	 * @param owner the node whose table it is
	 */
	public void recordTableEdits(TableModel model, final Node owner) {
		if (!(model instanceof AbstractTableModel) || owner == null) {
			return;
		}
		final AbstractTableModel tableModel = (AbstractTableModel) model;
		TableModelListener[] registered = tableModel.getTableModelListeners();
		final List<TableModelListener> wrapped = new ArrayList<TableModelListener>();
		// the model notifies the last listener added first; keep that order
		for (int i = registered.length - 1; i >= 0; i--) {
			if (!(registered[i] instanceof JTable)) {
				wrapped.add(registered[i]);
				tableModel.removeTableModelListener(registered[i]);
			}
		}
		tableModel.addTableModelListener(new TableModelListener() {
			public void tableChanged(TableModelEvent e) {
				// listeners may set a cell back (invalid number), firing again: record once
				NodeEdit.State before = tableEditDepth == 0 ? captureNodeForUndo(owner) : null;
				tableEditDepth++;
				try {
					for (TableModelListener listener : wrapped) {
						listener.tableChanged(e);
					}
				} finally {
					tableEditDepth--;
				}
				if (before != null) {
					boolean renamedStates = !before.getStates().equals(captureNodeForUndo(owner).getStates());
					recordNodeEdit(before, renamedStates ? "renameStateEdit" : "editTableEdit",
							renamedStates ? null : tableModel);
				}
			}
		});
	}

	/** How long after a keyboard shortcut the same command from the Edit menu is ignored. */
	static final long DUPLICATE_WINDOW_NANOS = 250L * 1000L * 1000L;

	private int lastKeyboardCommandKey = -1;
	private long lastKeyboardCommandNanos;

	/** Notes that the canvas ran the shortcut for {@code keyCode} at time {@code nanos}. */
	void recordKeyboardCommand(int keyCode, long nanos) {
		lastKeyboardCommandKey = keyCode;
		lastKeyboardCommandNanos = nanos;
	}

	/**
	 * True if the canvas itself ran the shortcut for {@code keyCode} within the last
	 * {@link #DUPLICATE_WINDOW_NANOS}. The Edit menu uses it to skip a duplicate run of the
	 * same key press (see {@link CopyPasteKeyManager}).
	 *
	 * @param keyCode   the shortcut's key, e.g. {@link KeyEvent#VK_V}
	 * @param nowNanos  the current {@link System#nanoTime()}
	 */
	public boolean wasJustHandledByKeyboard(int keyCode, long nowNanos) {
		return keyCode == lastKeyboardCommandKey
				&& nowNanos - lastKeyboardCommandNanos >= 0
				&& nowNanos - lastKeyboardCommandNanos < DUPLICATE_WINDOW_NANOS;
	}

	/** A paste names no more nodes than this that it left out; then it says how many more there are. */
	private static final int MOST_NODES_LEFT_OUT_BY_NAME = 8;

	/** Holds the paste logic, which lives in {@link CopyPasteKeyManager} for historical reasons. */
	private final CopyPasteKeyManager pasteSupport = new CopyPasteKeyManager();

	/**
	 * Canvas shortcuts for select all, cut, copy, paste, undo and redo. They use the platform's menu
	 * shortcut key (⌘ on macOS, Ctrl elsewhere; see {@link Shortcuts}) and react on key
	 * press, like menu accelerators do. The work itself is done by
	 * {@link GraphPane#selectAllNodes()}, {@link GraphPane#copySelection()},
	 * {@link GraphPane#cutSelection()} and {@link GraphPane#pasteFromClipboard()}, which the
	 * Edit menu calls too. Kept as a key listener so the shortcuts also work where the canvas
	 * is embedded without UnBBayes's Edit menu (e.g. in plug-in windows).
	 */
	public class CopyPasteKeyManager implements KeyListener {

		public void keyTyped(KeyEvent e) {
		}

		public void keyReleased(KeyEvent e) {
		}

		public void keyPressed(KeyEvent e) {
			if (!Shortcuts.isMenuShortcutDown(e)) {
				return; // plain typing on the canvas is not an edit command
			}
			boolean handled = true;
			switch (e.getKeyCode()) {
			case KeyEvent.VK_A:
				selectAllNodes();
				break;
			case KeyEvent.VK_X:
				cutSelection();
				break;
			case KeyEvent.VK_C:
				copySelection();
				break;
			case KeyEvent.VK_V:
				pasteFromClipboard();
				break;
			case KeyEvent.VK_Z:
				// ⌘Z undo, ⇧⌘Z redo (Ctrl on Windows/Linux), as in the Edit menu
				if (e.isShiftDown()) {
					redo();
				} else {
					undo();
				}
				break;
			default:
				handled = false;
			}
			if (handled) {
				// consume it so the Edit menu's accelerator for the same key does not
				// run the command a second time (e.g. paste twice)...
				e.consume();
				// ...and remember it, because with the macOS screen menu bar the native
				// menu may fire its key equivalent even for a consumed Java key event
				recordKeyboardCommand(e.getKeyCode(), System.nanoTime());
			}
		}

		/**
		 * Pastes {@code snapshot}: clones the nodes, recreates their arcs and copies their
		 * tables. See {@link GraphPane#pasteFromClipboard()} for the rules.
		 *
		 * @param pasted receives the new nodes, in paste order
		 * @return messages for the user (unlinked parents, skipped nodes); never null
		 */
		private List<String> pasteAndDrawNodes(SelectionSnapshot snapshot, List<Node> pasted,
				Map<ProbabilisticNode, NumericPart> numericParts, BinsFromCopy bins) {
			List<String> warnings = new ArrayList<String>();
			List<SelectionSnapshot.Entry> entries = withoutThoseThatCannotBePasted(snapshot.getEntries(), warnings, bins);
			if (entries.isEmpty()) {
				return warnings;
			}

			// Place the copies relative to the mouse: the first node's centre goes there.
			Node firstNode = entries.get(0).getNode();
			int xPixelsToCopy = (int) (mouseX - firstNode.getPosition().getX()
					- firstNode.getSize().getX() / 2);
			int yPixelsToCopy = (int) (mouseY - firstNode.getPosition().getY()
					- firstNode.getSize().getY() / 2);

			unselectAllNodes();

			// 1. Clone the nodes (attributes and states).
			// Keyed by the node object, not by name (Node.equals compares names): after a
			// delete and a rename between copy and paste, two copied nodes can share a name,
			// and a HashMap would map both to one copy (issue #37).
			Map<Node, Node> originalToClone = new IdentityHashMap<Node, Node>();
			for (SelectionSnapshot.Entry entry : entries) {
				Node clone = addClonedNode(entry.getNode(), xPixelsToCopy, yPixelsToCopy);
				if (clone == null) {
					warnings.add(java.text.MessageFormat.format(
							resource.getString("pasteUnsupportedNode"), entry.getNode().getName()));
				} else {
					originalToClone.put(entry.getNode(), clone);
					pasted.add(clone);
				}
			}

			// 2. Arcs, in the order the original table lists the parents, so each copy's
			// table gets the same variable order and the values can be copied as they are.
			List<Node> networkNodes = controller.getGraph().getNodes();
			for (SelectionSnapshot.Entry entry : entries) {
				Node clone = originalToClone.get(entry.getNode());
				if (clone == null) {
					continue;
				}
				List<Integer> missingParents = new ArrayList<Integer>();
				List<Node> linkedParents = new ArrayList<Node>();
				List<Node> parents = entry.getParents();
				for (int i = 0; i < parents.size(); i++) {
					Node originalParent = parents.get(i);
					Node parent = originalToClone.get(originalParent);
					if (parent == null && containsSameObject(networkNodes, originalParent)) {
						parent = originalParent; // not copied, but still here: keep the link
					}
					if (parent == null) {
						missingParents.add(i);
						warnings.add(java.text.MessageFormat.format(resource.getString("pasteMissingParents"),
								clone.getName(), originalParent.getName()));
					} else {
						addPastedArc(parent, clone);
					}
					linkedParents.add(parent);
				}
				if (entry.getNumericPart() != null && clone instanceof ProbabilisticNode) {
					numericParts.put((ProbabilisticNode) clone, NumericNodes.pasted(entry, clone, linkedParents));
				}
				// 3. The table, averaged over parents that could not be linked.
				copyTable(entry, clone, missingParents);
			}

			onSelectionChanged();
			return warnings;
		}

		/**
		 * Leaves out the nodes whose distribution uses a parent that the copy can't be linked to, because it is neither pasted nor in
		 * this network. That can leave out their children too, so it goes on until nothing changes. Also leaves out the nodes with a
		 * typed-in table below a number that has other bins than when they were copied, if it can't get those back.
		 * @param warnings gets a line for each node left out, and after eight of them how many more there are
		 * @param bins gives numbers in this network the bins from the copy back
		 */
		private List<SelectionSnapshot.Entry> withoutThoseThatCannotBePasted(List<SelectionSnapshot.Entry> entries,
				List<String> warnings, BinsFromCopy bins) {
			List<Node> networkNodes = controller.getGraph().getNodes();
			List<SelectionSnapshot.Entry> kept = new ArrayList<SelectionSnapshot.Entry>(entries);
			Map<Node, String> leftOut = new IdentityHashMap<Node, String>();
			for (int before = -1; before != kept.size();) {
				before = kept.size();
				List<Node> pastedOriginals = new ArrayList<Node>();
				for (SelectionSnapshot.Entry entry : kept) {
					pastedOriginals.add(entry.getNode());
				}
				for (java.util.Iterator<SelectionSnapshot.Entry> it = kept.iterator(); it.hasNext();) {
					SelectionSnapshot.Entry entry = it.next();
					if (entry.getNumericPart() == null) {
						List<Integer> staying = new ArrayList<Integer>();
						for (int i = 0; i < entry.getParents().size(); i++) {
							Node parent = entry.getParents().get(i);
							if (!containsSameObject(pastedOriginals, parent) && containsSameObject(networkNodes, parent)) {
								staying.add(i);
							}
						}
						Node number = bins.giveBack(entry, staying);
						if (number != null) {
							it.remove();
							String failed = bins.getTrouble() == null ? number.getName() : NotCalculated.nodeOf(bins.getTrouble(), networkNodes);
							leftOut.put(entry.getNode(), failed.equals(number.getName()) // it needs other steps for itself
									? text("pasteOtherSteps", entry.getNode().getName(), number.getName())
									: text("pasteStepsNotCalculated", entry.getNode().getName(), number.getName(), failed));
						}
						continue;
					}
					List<String> missing = new ArrayList<String>();
					for (ParentReference used : entry.getNumericPart().getDistribution().getParents()) {
						int i = entry.getParentNames().indexOf(used.getName());
						Node parent = i < 0 ? null : entry.getParents().get(i);
						if (parent == null || !containsSameObject(pastedOriginals, parent) && !containsSameObject(networkNodes, parent)) {
							missing.add(used.getName());
						}
					}
					if (!missing.isEmpty()) {
						it.remove();
						leftOut.put(entry.getNode(), java.text.MessageFormat.format(
								resource.getString(missing.size() == 1 ? "pasteNumericParent" : "pasteNumericParents"),
								entry.getNode().getName(), String.join(", ", missing)));
					}
				}
			}
			int lines = 0;
			for (SelectionSnapshot.Entry entry : entries) { // in the order of the selection
				if (leftOut.containsKey(entry.getNode()) && lines++ < MOST_NODES_LEFT_OUT_BY_NAME) {
					warnings.add(leftOut.get(entry.getNode()));
				}
			}
			if (lines > MOST_NODES_LEFT_OUT_BY_NAME) {
				warnings.add(java.text.MessageFormat.format(resource.getString("pasteMore"), lines - MOST_NODES_LEFT_OUT_BY_NAME));
			}
			return kept;
		}

		/**
		 * True if {@code nodes} holds this very node object. Not {@link List#contains}:
		 * {@link Node#equals} compares names, so a node with the same name in another
		 * network would match and the copy would be linked to a node that is not on this
		 * canvas.
		 */
		private boolean containsSameObject(List<Node> nodes, Node node) {
			for (Node candidate : nodes) {
				if (candidate == node) {
					return true;
				}
			}
			return false;
		}

		/** Adds an arc parent → child to the network and the canvas, as drawing one would. */
		private void addPastedArc(Node parent, Node child) {
			UShapeLine line = new UShapeLine(GraphPane.this, getNodeUShape(parent), getNodeUShape(child));
			Edge edge = new Edge(parent, child);
			line.setEdge(edge);
			line.setLearningLineSelection(false);
			addShape(line);
			insertEdge(edge);
			onDrawConnectLineReleased(line, 0, 0);
		}

		/**
		 * Copies the snapshot's table into the pasted node. Parents listed in
		 * {@code missingParents} (indexes into the entry's parents) were not linked, so they
		 * are averaged out first. If the result still does not fit the node's new table (which
		 * should not happen), the new node keeps its default table rather than getting values
		 * in the wrong cells.
		 */
		private void copyTable(SelectionSnapshot.Entry entry, Node clone, List<Integer> missingParents) {
			float[] values = entry.getTableValues();
			int[] sizes = entry.getTableSizes();
			if (values == null || !(clone instanceof IRandomVariable)) {
				return;
			}
			// remove from the highest index down, so the lower indexes stay valid
			for (int k = missingParents.size() - 1; k >= 0; k--) {
				int parentIndex = missingParents.get(k);
				int variable = parentIndex + 1; // table variable 0 is the node itself
				float[] weights = entry.getParentWeights(parentIndex);
				values = SelectionSnapshot.marginalizeOut(sizes, values, variable, weights);
				sizes = SelectionSnapshot.without(sizes, variable);
			}
			IProbabilityFunction function = ((IRandomVariable) clone).getProbabilityFunction();
			if (!(function instanceof PotentialTable)) {
				return;
			}
			PotentialTable table = (PotentialTable) function;
			if (table.tableSize() != values.length) {
				Debug.println(GraphPane.class, "Pasted table size mismatch for " + clone.getName()
						+ ": " + table.tableSize() + " != " + values.length);
				return;
			}
			for (int i = 0; i < values.length; i++) {
				table.setValue(i, values[i]);
			}
		}

	}
	

	/**
	 * Key Listener to search for nodes by pressing Ctrl + F. A pop-up with a
	 * list of nodes will be shown.
	 * 
	 * @author cardialfly
	 *
	 */
	public class SearchNodeKeyManager implements KeyListener {
		
		/**
		 * @author Nikita Patil (npatil4@c4i.gmu.edu)
		 */
		private static final String FILTER_NODE_TOOL_TIP_NAME= "filterNodeToolTip";
		
		private MSeparationUtility mSeparationUtility = MSeparationUtility.newInstance();

		@Override
		public void keyTyped(KeyEvent e) {
		}

		@Override
		public void keyReleased(KeyEvent e) {
		}

		@Override
		public void keyPressed(KeyEvent e) {
			// Capture ⌘F / Ctrl+F = Search nodes, ⌘L / Ctrl+L = Filter nodes
			if (Shortcuts.isMenuShortcutDown(e) && e.getKeyCode() == KeyEvent.VK_F) {
				if (finder != null && getPaneMode() != PANEMODE_COMPILE) {
					finder.run();
					e.consume();
				} else {
					showSearchPopup();
				}
			} else if (Shortcuts.isMenuShortcutDown(e) && e.getKeyCode() == KeyEvent.VK_L) {
				showFilterFromMenu();
			}
		}

		/** What the key for the filter does, for a menu too. */
		void showFilterFromMenu() {
			setFilterNodeButtonOn();
			showFilterNodePopup();
		}

		/**
		 * Actually shows the popup
		 * 
		 * @see #resetNodeTable()
		 */
		public void showSearchPopup() {
			if (Boolean.TRUE.equals(filterNodeFunctionality) && searchPopup != null) {
				disposeSearchPopup();
				update();
			}
			filterNodeFunctionality = false;
			searchFilterCommonFunctionality("searchNodeToolTip");
			
		}
		
		/**
		 * Actually shows the popup to filter nodes.
		 * 
		 * @see #resetNodeTable()
		 */
		public void showFilterNodePopup() {
			if (Boolean.FALSE.equals(filterNodeFunctionality) && searchPopup != null) {
				disposeSearchPopup();
			}
			filterNodeFunctionality = true;
			searchFilterCommonFunctionality(FILTER_NODE_TOOL_TIP_NAME);
		}
		
		
		/**
		 * Instantiates and sets up a table listing up node names and its
		 * descriptions
		 * 
		 * @see #showSearchPopup()
		 */
		public void resetNodeTable() {
			// reset search text if table is reset
			if (searchText != null) {
				searchText.setText("");
			}

			// init scroll pane
			if (tableScrollPane == null) {
				tableScrollPane = new JScrollPane();
				tableScrollPane.setPreferredSize(new Dimension(300, 200));
				mainPanel.add(tableScrollPane, BorderLayout.CENTER);
			}

			// reset scroll pane
			tableScrollPane.setViewport(null);

			// instantiate table with node name and description
			Graph net = getGraph();
			if (net != null) {
				// there are 3 columns: ID (name), label, description
				String[] columnNames = {resource.getString("nodeName"),
						resource.getString("labelLabel"),
						resource.getString("descriptionLabel")};
				// There's 1 row for each node
				List<Node> nodes = net.getNodes();
				// populate the data
				if (nodes != null) {
					String[][] data = new String[net.getNodeCount()][3];
					for (int nodeIndex = 0; nodeIndex < data.length; nodeIndex++) {
						// 1st column is ID (name)
						data[nodeIndex][0] = nodes.get(nodeIndex).getName();
						// 2nd column is description
						data[nodeIndex][1] = nodes.get(nodeIndex).getLabel();
						// 3rd column is description
						data[nodeIndex][2] = nodes.get(nodeIndex)
								.getDescription();
					}
					// create the table with node name and description
					DefaultTableModel model = new DefaultTableModel(data,
							columnNames) {
						private static final long serialVersionUID = 8601569998203626444L;

						@Override
						public boolean isCellEditable(int row, int column) {
							// do not allow cell to be edited
							return false;
						}
					};
					nodeTable = new JTable(model);
				} else {
					Debug.println(getClass(), "No node was found.");
					nodeTable = new JTable();
				}
			} else {
				Debug.println(getClass(), "Network was null.");
				// empty table
				nodeTable = new JTable();
			}
			
			if (Boolean.TRUE.equals(filterNodeFunctionality)) {
				addSearchPopUpListener();
				filterNodes();
				
			} else {
			// make sure only 1 element can be selected when clicked
				nodeTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
				nodeTable.addKeyListener(new KeyListener() {
					@Override
					public void keyTyped(KeyEvent keyEvent) {}
					@Override
					public void keyPressed(KeyEvent keyEvent) {}
					@Override
					public void keyReleased(KeyEvent keyEvent) {
						keyAndMouseEventsForSearchNodes(keyEvent.getSource());
					}
				});
				// add listener to select/show the node when row is clicked
				nodeTable.addMouseListener(new MouseAdapter() {
					public void mouseReleased(MouseEvent mouseEvent) {
						keyAndMouseEventsForSearchNodes(mouseEvent.getSource());
					}
				});
			}

			nodeTable.setFillsViewportHeight(true);
			nodeTable.setPreferredScrollableViewportSize(
					new Dimension(200, 100));

			// show table in the scroll pane
			tableScrollPane.setViewportView(nodeTable);

			// refresh scroll pane and main panel
			tableScrollPane.revalidate();
			tableScrollPane.updateUI();
			tableScrollPane.repaint();
			mainPanel.updateUI();
			mainPanel.repaint();
		}

		/**
		 * @param node
		 *            : the method will scroll the viewport to show this node.
		 *            The node will be also set as selected.
		 */
		public void scrollToNode(Node node) {
			if (node == null) {
				return;
			}

			try {
				// select the node in canvas
				unselectAllNodes();

				// extract the shape object
				UShape shape = getNodeUShape(node);

				Debug.println(getClass(),
						"Scrolling to node " + node + ", shape = " + shape);

				JScrollPane view = getController().getScreen().getJspGraph();

				// make sure the internal window is viewing the node
				// (the shape's position is in model coordinates: scale it to the zoom, #59)
				Point2D nodeInView = toView(new Point2D.Double(shape.getX(), shape.getY()));
				Point nodePosition = new Point((int) nodeInView.getX(), (int) nodeInView.getY());
				view.getViewport().setViewPosition(nodePosition);

				// also make sure the external frame is viewing the node
				Rectangle visible = view.getVisibleRect();
				double scrollX = (nodePosition.x - visible.getX());
				double scrollY = (nodePosition.y - visible.getY());
				visible.setRect(scrollX, scrollY, visible.getWidth(),
						visible.getHeight());
				view.scrollRectToVisible(visible);

				// ensure the node is selected
				selectNode(node);

				view.updateUI();
				view.repaint();
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}

		private void nameTheNetworkInTheTitle(String popupName) {
			String name = controller.getNetwork().getName();
			if (name != null && !name.trim().isEmpty()) {
				((JDialog) searchPopup).setTitle(resource.getString(popupName) + " \u2013 " + name);
			}
		}

		/**
		 * Common functionality of the search and filter pop up
		 * @param popupName indicates name of the window
		 */
		private void searchFilterCommonFunctionality(String popupName) {
			if (searchPopup != null) {
				// reset the table before showing it again.
				resetNodeTable();
				if (popupName.equals(FILTER_NODE_TOOL_TIP_NAME)) {
					nameTheNetworkInTheTitle(popupName); // it may have been renamed
				}
				searchPopup.setVisible(true);
			} else {
				// instantiate the pop-up
				if (popupName.equals(FILTER_NODE_TOOL_TIP_NAME)) {
					searchPopup = new JDialog((JFrame) null, resource.getString(popupName), false);
				} else {
					searchPopup = new JDialog((JFrame) null, resource.getString(popupName), true);
				}
				searchPopup.setLayout(new BorderLayout());
				if (popupName.equals(FILTER_NODE_TOOL_TIP_NAME)) {
					nameTheNetworkInTheTitle(popupName); // each network has its own filter, and two can be open
				}
			
				// the main panel
				mainPanel = new JPanel(new BorderLayout());
				mainPanel.setToolTipText(resource.getString(popupName));
				mainPanel.setBorder(BorderFactory.createTitledBorder(resource.getString("nodeName")));
				searchPopup.add(new JScrollPane(mainPanel),
						BorderLayout.CENTER);
				searchPopup.add(mainPanel, BorderLayout.CENTER);

				// toolbar to contain search text field
				searchToolBar = new JToolBar(JToolBar.HORIZONTAL);
				searchToolBar.setBorder(
						BorderFactory.createTitledBorder(resource.getString("regexSearch")));
				mainPanel.add(searchToolBar, BorderLayout.NORTH);
				searchPopup.add(searchToolBar, BorderLayout.NORTH);
				
				// the text field for the search
				searchText = new JTextField(50);
				searchToolBar.add(searchText);
				
				// add listener to filter text field
				searchText.getDocument()
						.addDocumentListener(new DocumentListener() {
							@Override
							public void removeUpdate(DocumentEvent e) {
								changedUpdate(e);
							}

							@Override
							public void insertUpdate(DocumentEvent e) {
								changedUpdate(e);
							}

							@Override
							public void changedUpdate(DocumentEvent docEvent) {
								try {
									// set up a row sorter that will filter
									// the table
									TableRowSorter<TableModel> sorter = new TableRowSorter<TableModel>(
											nodeTable.getModel());

									String filter = searchText.getText();
									if (filter == null
											|| filter.trim().isEmpty()) {
										// no filtering
										nodeTable.setRowSorter(null);
									} else {
										// regex filtering
										sorter.setRowFilter(
												RowFilter.regexFilter(
														// use (?i) for case
														// insensitive flag
														"(?i).*" + filter
																+ ".*"));
										nodeTable.setRowSorter(sorter);
									}

									nodeTable.updateUI();
									nodeTable.repaint();
								} catch (Exception e) {
									// print the exception to string
									ByteArrayOutputStream stream = new ByteArrayOutputStream();
									PrintStream ps = new PrintStream(stream);
									e.printStackTrace(ps);
									System.err.println(stream.toString());
									JOptionPane.showMessageDialog(searchPopup,
											stream.toString(), resource.getString("warningFound"),
											JOptionPane.WARNING_MESSAGE);
								}

							}
						});

				// set up table to list node name and description
				resetNodeTable();

				// show the pop-up
				Dimension dim = new Dimension(400, 300);
				searchPopup.setPreferredSize(dim);
				searchPopup.setBounds(100, 100, dim.width, dim.height);
				searchPopup.pack();
				searchPopup.setVisible(true);
			}
		}
		
		/**
		 * Update the graph according to the filtered nodes
		 */
		private void filterNodes() {
			nodeTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
			List<Component> addedComponent = new ArrayList<>();
			nodeTable.addKeyListener(new KeyListener() {
				@Override
				public void keyTyped(KeyEvent keyEvent) {}
				@Override
				public void keyPressed(KeyEvent keyEvent) {}
				@Override
				public void keyReleased(KeyEvent keyEvent) {
					keyAndMouseEventsForFilterNodes(keyEvent.getSource(), addedComponent);
				}
			});
			
			nodeTable.addMouseListener(new MouseAdapter() {
				@SuppressWarnings("deprecation")
				public void mouseReleased(MouseEvent mouseEvent) {
					keyAndMouseEventsForFilterNodes(mouseEvent.getSource(), addedComponent);
				}
			});
		}
		
		/**
		 * Handles key and mouse pressed events for the filter node functionality
		 * @param eventSource mousePressed or keyPressed event source
		 */
		public void keyAndMouseEventsForFilterNodes(Object eventSource, List<Component> addedComponent) {
			try {
				enableFilteredOutNodes();
				deleteAddedEdges(addedComponent);
				JTable table = (JTable) eventSource;
				int[] selectedRows = table.getSelectedRows();
				int rowCount = selectedRows.length;
				List<Node> shownNodes = null;

				if (rowCount > 0) {
				
					List<Node> filteredNodes = getFilteredNodes(table);
					shownNodes = filteredNodes;
					disableFilteredOutNodes(filteredNodes);
					
					for (int sourceNode = 0; sourceNode < rowCount; sourceNode++) {
						
						for (int destinationNode = 0; destinationNode < rowCount; destinationNode++) {
							
							if (sourceNode != destinationNode) {
								boolean isShortestPathPresent = checkShortestPath(filteredNodes.get(sourceNode), filteredNodes.get(destinationNode), filteredNodes, 
										mSeparationUtility, addedComponent);
								
								if (!isShortestPathPresent) {
									checkOtherPath(filteredNodes.get(sourceNode), filteredNodes.get(destinationNode), filteredNodes, 
											mSeparationUtility, addedComponent);
								}
							
							}
							
						}
						
					}
				}
				tellFiltered(shownNodes, addedComponent);
					
			} catch (Exception e) {
				handleCommonException(e);
			}
		}
		
		/**
		 * Handles key and mouse pressed events for the search node functionality
		 * @param eventSource mousePressed or keyPressed event source
		 */
		private void keyAndMouseEventsForSearchNodes(Object eventSource) {
			JTable table = (JTable) eventSource;
			int row = table.getSelectedRow();
			if (row != -1) {
				try {
					// extract the name of the selected node
					Object nodeName = table.getModel().getValueAt(
							// convert filtered row to original row
							table.convertRowIndexToModel(row),
							// name is in 1st column
							0);
					// get the selected node
					Node node = null;
					Graph graph = getGraph();
					if (graph instanceof Network) {
						node = ((Network) graph).getNode(nodeName.toString());
					} else {
						// just do a linear search
						for (Node n : graph.getNodes()) {
							if (nodeName.toString().equalsIgnoreCase(n.getName())) {
								node = n;
								break;
							}
						}
					}
					// move focus/view
					scrollToNode(node);
				} catch (Exception e) {
					handleCommonException(e);
				}
			}
		}
		
		/**
		 * Return list of selected nodes in the filter node functionality
		 * @param table indicates node search table
		 * @return
		 */
		public List<Node> getFilteredNodes(JTable table) {
			
			List<Node> filteredNodes = new ArrayList<>();
			int[] selectedRows = table.getSelectedRows();
			
			for (int rowIterator = 0; rowIterator < selectedRows.length; rowIterator++) {
				Object nodeName = table.getModel().getValueAt(
						table.convertRowIndexToModel(selectedRows[rowIterator]), 0);
				Node node = null;
				Graph graph = getGraph();
				if (graph instanceof Network) {
					node = ((Network) graph).getNode(nodeName.toString());
				} else {
					for (Node n : graph.getNodes()) {
						if (nodeName.toString().equalsIgnoreCase(n.getName())) {
							node = n;
							break;
						}
					}
				}
				filteredNodes.add(node);
			}
			
			return filteredNodes;
		}
		
		/**
		 * Check the shortest path between the source and the destination node
		 * If there is direct path between the source and the destination node then draw line between them and return true
		 * If intermediate node of shortest path is filtered out then return true otherwise return false
		 * true value indicates move to next filtered node, false value indicates check for other paths
		 * @param sourceNode filtered source node
		 * @param destinationNode  filtered destination node
		 * @param filteredNodes list of filtered nodes
		 * @param mSeparationUtility used to get path between the nodes
		 * @param addedComponent keeps track of added edges so we can remove them after use
		 * @return
		 */
		private boolean checkShortestPath (Node sourceNode, Node destinationNode, List<Node> filteredNodes, 
				MSeparationUtility mSeparationUtility, List<Component> addedComponent) {
			
			mSeparationUtility.setShortestPathOnly(true, null);
			try {
				Set<List<INode>> connectingNodes = mSeparationUtility.getRoutes(sourceNode, destinationNode);
				
				List<INode> connectionList=new ArrayList<>();
				java.util.Iterator<List<INode>> iterator = connectingNodes.iterator();
			
				if(iterator.hasNext())
					 connectionList = iterator.next();
				if (connectionList.isEmpty()) {
					return true;
				}
				if(connectionList.size() == 2) {
					return true;
				} 
					
				for (int connection = 1; connection < connectionList.size() - 1; connection++) {
					if (filteredNodes.contains(connectionList.get(connection))) {
						return true;	
					}
				}
			} catch (IllegalArgumentException e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
			return false;
		}
		
		/**
		 * Check all paths between source and destination node
		 * if intermediate nodes are not filtered then dotted line is added between the source and destination node
		 * @param sourceNode filtered source node
		 * @param destinationNode  filtered destination node
		 * @param filteredNodes list of filtered nodes
		 * @param mSeparationUtility used to get path between the nodes
		 * @param addedComponent keeps track of added edges so we can remove them after use
		 */
		private void checkOtherPath (Node sourceNode, Node destinationNode, List<Node> filteredNodes, 
				MSeparationUtility mSeparationUtility, List<Component> addedComponent) {
			mSeparationUtility.setShortestPathOnly(false, null);
			Set<List<INode>> connectingNodes = mSeparationUtility.getRoutes(sourceNode, destinationNode);
			
			boolean containsPathNode = false;
			java.util.Iterator<List<INode>> iterator = connectingNodes.iterator();
			List<INode> connectionList;
			while (iterator.hasNext()) {
				connectionList = iterator.next();
				if (connectionList.size() == 2) {
					return;
				}
				for (int connection = 1; connection < connectionList.size() - 1; connection++) {
					if (filteredNodes.contains(connectionList.get(connection))) {
						containsPathNode = true;
						break;		
					}
				}
				if (containsPathNode) {
					break;
				}
			}
		    if (!containsPathNode && !connectingNodes.isEmpty())
		    	addedComponent.add(addUShapeDashedLineBetweenFilteredNode(sourceNode, destinationNode));

		}
		/**
		 * Reset the graph when filter node pop up is closed
		 */
		public void addSearchPopUpListener() {
			getSearchPopup().addWindowListener(new WindowListener() {
				@Override
				public void windowClosed(WindowEvent e) {
					closeFilterNodeFunctionality();
				}

				@Override
				public void windowOpened(WindowEvent e) {}

				@Override
				public void windowClosing(WindowEvent e) {
					closeFilterNodeFunctionality();
				}

				@Override
				public void windowIconified(WindowEvent e) {}

				@Override
				public void windowDeiconified(WindowEvent e) {}

				@Override
				public void windowActivated(WindowEvent e) {}

				@Override
				public void windowDeactivated(WindowEvent e) {}
				
			});
		}
		
		/**
		 * common Exception Handler
		 * @param e
		 */
		private void handleCommonException(Exception e) {
			ByteArrayOutputStream stream = new ByteArrayOutputStream();
			PrintStream ps = new PrintStream(stream);
			e.printStackTrace(ps);
			System.err.println(stream.toString());
			JOptionPane.showMessageDialog(searchPopup,
					stream.toString(), resource.getString("warningFound"),
					JOptionPane.WARNING_MESSAGE);
		}
		
		/**
		 * This methods deselect filter node toggle button and Also sets filterNodeFunctionality to false
		 * Also updates original view 
		 */
		private void closeFilterNodeFunctionality() {
			if (Boolean.TRUE.equals(filterNodeFunctionality)) {
				setFilterNodeButtonOff();
				update();
				filterNodeFunctionality = false;
				searchPopup = null;
				tableScrollPane = null;
				tellFiltered(null, new ArrayList<Component>());
			}
		}
		
		private void disposeSearchPopup() {
			searchPopup.dispose();
			searchPopup = null;
			tableScrollPane = null;
		}
		
	}
	
	/**
	 * This methods sets filter node button off when any other edit functionality is called
	 */
	private void setFilterNodeButtonOff() {
		if (getController().getScreen() == null) {
			return; // a canvas in a window of another kind, which has no such button (#2959)
		}
		if (getController().getScreen().getNetWindowEdition() != null &&
				getController().getScreen().getNetWindowEdition().getBtnFilterNodes() != null)
			getController().getScreen().getNetWindowEdition().getBtnFilterNodes().setSelected(false);
		
		if (getController().getScreen().getNetWindowCompilation() != null && 
				getController().getScreen().getNetWindowCompilation().getBtnFilterNodes() != null)
			getController().getScreen().getNetWindowCompilation().getBtnFilterNodes().setSelected(false);
		
	}
	
	/**
	 * This method sets filter node button on when filter node functionality is accessed using keyboard
	 */
	private void setFilterNodeButtonOn() {
		if (getController().getScreen() == null) {
			return; // a canvas in a window of another kind, which has no such button (#2959)
		}
		if (getController().getScreen().getNetWindowEdition() != null &&
				getController().getScreen().getNetWindowEdition().getBtnFilterNodes() != null)
			getController().getScreen().getNetWindowEdition().getBtnFilterNodes().setSelected(true);
		
		if (getController().getScreen().getNetWindowCompilation() != null &&
				getController().getScreen().getNetWindowCompilation().getBtnFilterNodes() != null)
			getController().getScreen().getNetWindowCompilation().getBtnFilterNodes().setSelected(true);
	}
}
