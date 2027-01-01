package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyVetoException;
import java.beans.VetoableChangeListener;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.Timer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.IconController;
import unbbayes.controller.NetworkController;
import unbbayes.draw.UCanvas;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.extension.IProbabilityFunctionPanelBuilder;
import unbbayes.io.BaseIO;
import unbbayes.io.FileEvidence;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.LearnedFromFileIO;
import unbbayes.io.LoadWarning;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TablesRefusedException;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Class responsible for representing the network window.
 * 
 * @author Michael
 * @author Rommel
 * @author Laecio Lima dos Santos
 * @author Shou Matsumoto
 * 
 * @version 02/13/2010 - MEBN code was moved to unbbayes.gui.mebn.MEBNNetworkWindow
 * 
 */
public class NetworkWindow extends UnBBayesModule implements EditableCanvasWindow {
	
	// since this implements IPersistenceAwareWindow, let's store them
//	private static final String[] SUPPORTED_FILE_EXTENSIONS = { "net", "xml"};
//	private static final String[] SUPPORTED_FILE_EXTENSIONS_LOAD = { "net", "xml", "dne"};
	
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private JViewport graphViewport = null;

	private  GraphPane graphPane = null;

	private  NetworkController controller = null;

	private  Network net = null; 
	
	private String fileName = null; 
	/** The network as opened, created or last saved, to tell unsaved changes (#2908); null if it could not be taken. */
	private NetworkContent savedContent = null;

	/** What the last save could not write of the user's changes; see {@link NetworkContent#lost}. */
	private Set<String> notKept = Collections.emptySet();

	/** Whether this is a copy that was never saved (#2991): it counts as unsaved, also without a change. */
	private boolean unsavedCopy;

	/** The network when its compilation started, or null while it does not compile or if it could not be taken. */
	private NetworkContent contentBeforeCompiling = null;

	/** The file the network was opened from or last saved to, or null (#2589: the bounds display reads its side file). */
	private java.io.File file = null;

	/** Non-fatal problems found while loading the file of this window (issue #116). */
	private List<LoadWarning> loadWarnings = new ArrayList<LoadWarning>();
	
	private JScrollPane jspGraph = null;

	private JLabel status = null;

	private boolean bCompiled = false;

	/**
	 * Divider location of the edit pane's split pane (CPT editor above, canvas below)
	 * when the canvas was last moved out of it, or -1. Restored when the canvas comes
	 * back, see {@link #rememberEditDividerLocation()}.
	 */
	private int editDividerLocation = -1;

	private CardLayout card;

	private PNEditionPane pnEditionPane = null;

	private PNCompilationPane pnCompilationPane = null;


	private HierarchicDefinitionPane hierarchyPanel = null;

	private EditNet editNet = null;


	public static final Integer PN_MODE = 0;

	private Integer mode = null;

	public static final String PN_PANE_PN_EDITION_PANE = "pnEditionPane";

	public static final String PN_PANE_PN_EDIT_NET = "editNet";

	public static final String PN_PANE_PN_COMPILATION_PANE = "pnCompilationPane";

	public static final String PN_PANE_HIERARCHY_PANE = "hierarchy";
	
	public static final String PN_PANE_EVALUATION_PANE = "pnEvaluation";

	
	
	// variables that identifies a module 
	private String moduleName;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.gui.resources.GuiResources.class.getName());

	
	/**
	 * Default constructor useful for extended classes
	 */
	protected NetworkWindow() {
//		super("", true, true, true, true);
		super("");		
		this.setModuleName(this.resource.getString("PNModuleName"));
		status = new JLabel(resource.getString("statusReadyLabel"));
	}
	
	public NetworkWindow(Network net) {
//		super(net.getName(), true, true, true, true);
		super(net.getName());
				
		this.net = net; 
		fileName = null; 
		
		Container contentPane = getContentPane();
		card = new CardLayout();
		contentPane.setLayout(card);
		setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
		addInternalFrameListener(new InternalFrameAdapter() {
			@Override
			public void internalFrameClosed(InternalFrameEvent e) {
				if (graphPane != null) {
					graphPane.closeFilter(); // a window of its own would stay (#4580)
				}
			}
		});

		// instancia variaveis de instancia
		graphViewport = new JViewport();
		if (net instanceof SingleEntityNetwork) {
			controller = new NetworkController((SingleEntityNetwork) net, this);
			this.setModuleName(this.resource.getString("PNModuleName"));
		} else {
			throw new IllegalArgumentException("net != SingleEntityNetwork");
		}

		graphPane = new GraphPane(controller, graphViewport);
		graphPane.setSelectedArcsShown(WindowStyle.current() == WindowStyle.NEW);
		graphPane.setHandlesUnderMouseOnly(WindowStyle.current() == WindowStyle.NEW);
		graphPane.setSecondLines(WindowStyle.current() == WindowStyle.NEW ? ModelNodeLines::of : null);
		graphPane.setNamesPreferred(WindowStyle.current() == WindowStyle.NEW);

		jspGraph = WindowStyle.current() == WindowStyle.NEW ? new CanvasScrollPane(graphViewport, new ZoomBox(graphPane))
				: new JScrollPane(graphViewport);
		if (WindowStyle.current() == WindowStyle.NEW) {
			fitWhenOpened();
		}
		status = new JLabel(resource.getString("statusReadyLabel"));
		bCompiled = false;
		

		 // TODO I think the following code must be migrated to GraphPane, including changes on graphViewport (since both are visible to GraphPane)
		
		//by young
		long width = (long)Node.getDefaultSize().getX();
		long height = (long)Node.getDefaultSize().getY();
		graphPane.getGraphViewport().reshape(0, 0,
				(int) (graphPane.getBiggestPoint().getX() + width),
				(int) (graphPane.getBiggestPoint().getY() + height));
		graphPane.getGraphViewport().setViewSize(
				new Dimension(
						(int) (graphPane.getBiggestPoint().getX() + width),
						(int) (graphPane.getBiggestPoint().getY() + height)));

		// setar o conteudo e o tamanho do graphViewport
		graphViewport.setView(graphPane);
		graphViewport.setSize(800, 600);


		// setar defaults para jspGraph
		jspGraph.setHorizontalScrollBar(jspGraph.createHorizontalScrollBar());
		jspGraph.setVerticalScrollBar(jspGraph.createVerticalScrollBar());
		graphPane.setFitWithoutScrollBars(WindowStyle.current() == WindowStyle.NEW);
		boolean always = WindowStyle.current() != WindowStyle.NEW; // a scroll bar says that there is more to see (#2985)
		jspGraph.setHorizontalScrollBarPolicy(
				always ? JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS : JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		jspGraph.setVerticalScrollBarPolicy(
				always ? JScrollPane.VERTICAL_SCROLLBAR_ALWAYS : JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		// the wheel and two-finger scrolling move the network by 16 pixels a step, not 1 (#59)
		jspGraph.getHorizontalScrollBar().setUnitIncrement(16);
		jspGraph.getVerticalScrollBar().setUnitIncrement(16);

		if (net instanceof SingleEntityNetwork) {
			mode = NetworkWindow.PN_MODE;
			pnEditionPane = new PNEditionPane(this, controller);
			editNet = new EditNet(this, controller);
			pnCompilationPane = new PNCompilationPane(this, controller);
			hierarchyPanel = new HierarchicDefinitionPane(
					(SingleEntityNetwork) net, this);

			contentPane.add(pnEditionPane, PN_PANE_PN_EDITION_PANE);
			contentPane.add(editNet, PN_PANE_PN_EDIT_NET);
			contentPane.add(pnCompilationPane, PN_PANE_PN_COMPILATION_PANE);
			contentPane.add(hierarchyPanel, PN_PANE_HIERARCHY_PANE);

			// the toolbar buttons show only an icon: a screen reader reads their tooltip (#1853)
			unbbayes.gui.util.AccessibleNames.fromToolTips(contentPane);
			markUnchanged(); // also for a window that a plug-in adds without UnBBayesFrame.addWindow

			// inicia com a tela de edicao de rede(PNEditionPane)
			pnEditionPane.showCanvas(jspGraph);
			card.show(getContentPane(), PN_PANE_PN_EDITION_PANE);
			if (jspGraph instanceof CanvasScrollPane) {
				sayHowToStart((CanvasScrollPane) jspGraph);
			}
		} else {
			throw new IllegalArgumentException("net != SingleEntityNetwork");
		}

		setVisible(true);
		
		// do not call update from main thread if we are adding listeners that calls update
		// technically, we don't need to call update here, because graphpane is empty anyway...
//		graphPane.update();
		
		// adjustment listeners must be added *AFTER* calling graphPane.update(). 
		// in order to avoid race condition caused by recursive/async calls of graphPane.update() by the AWT thread
		jspGraph.getHorizontalScrollBar().addAdjustmentListener(
				new AdjustmentListener() {
					public void adjustmentValueChanged(AdjustmentEvent e) {
						// Do not Update view when filter functionality is on during scrolling,
						// nor while the canvas zooms or pans itself (#59): rebuilding the
						// shapes mid-drag would cut the pan short
						if (Boolean.FALSE.equals(graphPane.isFilterNodeFunctionality())
								&& !graphPane.isNavigating()) {
							graphPane.updateKeepingSelection(); // #64
							numberWindow.place();
						}
					}
				});

		jspGraph.getVerticalScrollBar().addAdjustmentListener(
				new AdjustmentListener() {
					public void adjustmentValueChanged(AdjustmentEvent e) {
						// Do not Update view when filter functionality is on during scrolling,
						// nor while the canvas zooms or pans itself (#59): rebuilding the
						// shapes mid-drag would cut the pan short
						if (Boolean.FALSE.equals(graphPane.isFilterNodeFunctionality())
								&& !graphPane.isNavigating()) {
							graphPane.updateKeepingSelection(); // #64
							numberWindow.place();
						}
					}
				});
	}

	public void updateTitle(){
		Object example = getClientProperty(UnBBayesFrame.EXAMPLE_TITLE);
		if (file == null && example != null) {
			super.setTitle((String) example); // an example is a copy: it has no file until it is saved (#2905)
			return;
		}
		// no file yet, for example after saving to the first one failed
		super.setTitle(fileName == null ? net.getName() : net.getName() + " " + "[" + fileName + "]");
	}
	
	/**
	 * Retorna o grafo responsavel pela representacao grafica da rede.
	 * 
	 * @return retorna o (<code>GraphPane</code>)
	 * @see GraphPane
	 */
	public GraphPane getGraphPane() {
		return this.graphPane;
	}

	/** @return the canvas while the network is being edited; null while it is compiled, because its structure is fixed then */
	@Override
	public GraphPane getEditableCanvas() {
		return isCompiled() ? null : getGraphPane();
	}

	/**
	 * Retorna a arvore de evidencias.
	 * 
	 * @return retorna o evidenceTree (<code>JTree</code>)
	 * @see JTree
	 */
	public EvidenceTree getEvidenceTree() {
		if (pnCompilationPane != null) {
			return pnCompilationPane.getEvidenceTree();
		} 
		return null;
	}

	/**
	 * Retorna o container, graphViewport (<code>JViewport</code>), que
	 * contem o grafo responsavel pela representacao grafica da rede.
	 * 
	 * @return retorna o graphViewport(<code>JViewport</code>)
	 * @see JViewport
	 */
	public JViewport getGraphViewport() {
		return this.graphViewport;
	}

	/**
	 * Returns the CPT <code>JTable</code>.
	 * 
	 * @return the CPT <code>JTable</code>.
	 * @see JTable
	 */
	public IGUIPotentialTable getTable() {
		return pnEditionPane.getTable();
	}

	/**
	 * Returns the <code>JTextField</code> that has the node's description.
	 * 
	 * @return the <code>JTextField</code> that has the node's description.
	 * @see JTextField
	 */
	public JTextField getTxtDescription() {
		if (pnEditionPane == null) {
			return null;
		}
		return pnEditionPane.getTxtDescription();
	}

	/**
	 * Returns the <code>JTextField</code> that has the node's name.
	 * 
	 * @return the <code>JTextField</code> that has the node's name.
	 * @see JTextField
	 */
	public JTextField getTxtName() {
		if (pnEditionPane == null) {
			return null;
		}
		return pnEditionPane.getTxtName();
	}
	
	public void setDistributionPane(JPanel distributionPane) {
		pnEditionPane.setDistributionPane(distributionPane);
		// moved from SENController#createContinuousDistribution to here because every JPanel-based distribution was needing this
		setAddRemoveStateButtonVisible(false);
	}

	/**
	 * Delegates to {@link #getPnEditionPane()#setTable(JTable, Node)}
	 * @param table
	 * @param tableOwner
	 * @see PNEditionPane#setTable(JTable, Node)
	 */
	public void setTable(IGUIPotentialTable table, Node tableOwner) {
		pnEditionPane.setTable(table,tableOwner);
	}

	/**
	 * Retorna o painel do draw.
	 * 
	 * @return retorna o jspDraw (<code>JScrollPane</code>)
	 * @see JScrollPane
	 */
	public JScrollPane getJspGraph() {
		return this.jspGraph;
	}

	/**
	 * Retorna o painel da arvore.
	 * 
	 * @return retorna o jspTree (<code>JScrollPane</code>)
	 * @see JScrollPane
	 */
	public JScrollPane getJspTree() {
		return pnCompilationPane.getJspTree();
	}

	public Node getTableOwner() {
		return pnEditionPane.getTableOwner();
	}

	/**
	 * Empties the table panel and the name and description fields, e.g. after undo removed
	 * the node they showed (issue #12). Delegates to {@link PNEditionPane#clearTable()}.
	 */
	public void clearTable() {
		if (pnEditionPane != null) {
			pnEditionPane.clearTable();
		}
	}

	/** Applies text that was typed in a field of the node that is shown, as when the field is left (issue #2804). */
	void applyTypedText() {
		if (getNetWindowEdition() != null) { // an OOBN class's editor keeps its pane to itself
			getNetWindowEdition().commitRow(); // the name and description in the row above the canvas (#5054)
		}
		if (pnEditionPane != null) {
			pnEditionPane.getNumbers().applyTypedText();
			if (pnEditionPane.getModelColumns() != null) {
				pnEditionPane.getModelColumns().getNodeFields().applyTypedText(); // the names in the node's panel (#2986)
			}
		}
	}

	/** @return why a name typed in the node's panel can't be taken, or null; first {@link #applyTypedText()} */
	String getRefusedName() {
		return pnEditionPane == null || pnEditionPane.getModelColumns() == null ? null
				: pnEditionPane.getModelColumns().getNodeFields().getRefused();
	}

	/**
	 * @return what to say when {@link #getRefusedName()} stops Save, with the focus put back in the field; a short name gets a
	 *         sentence before the reason that names the node
	 */
	String explainRefusedName(boolean quitting) {
		NodePanel fields = pnEditionPane.getModelColumns().getNodeFields();
		fields.focusRefused();
		String about = fields.getRefusedShortName(quitting);
		return about != null ? about : fields.getRefused();
	}

	/** @return what still needs correcting, which no file gets; first {@link #applyTypedText()} */
	/**
	 * @return whether observations were added, changed or removed and no file has that, as saving the model doesn't
	 *         write them (#5022)
	 */
	public boolean hasUnsavedEvidence() {
		return false;
	}

	/** Saves the observations, asking what it needs to. @return whether they were written */
	public boolean saveEvidence() {
		return false;
	}

	List<MarkedLines> getMarkedLines() {
		return pnEditionPane == null ? Collections.<MarkedLines>emptyList() : pnEditionPane.getNumbers().getMarkedLines();
	}

	/** Shows the first place that needs correcting. */
	void showMarkedLines() {
		pnEditionPane.getNumbers().showsUnfinished();
	}

	public void setTableOwner(Node node) {
		pnEditionPane.setTableOwner(node);
	}

	/**
	 * Retorna a rede probabil_stica <code>(ProbabilisticNetwork)</code>
	 * 
	 * @return a rede probabil_stica
	 * @see ProbabilisticNetwork
	 */
	public SingleEntityNetwork getSingleEntityNetwork() {
		return (SingleEntityNetwork) controller.getNetwork();
	}


	/**
	 * Seta o status exibido na barra de status.
	 * 
	 * @param status
	 *            mensagem de status.
	 */
	public void setStatus(String status) {
		if (pnCompilationPane != null) {
			pnCompilationPane.setStatus(status);
		}
		if (pnEditionPane != null) {
			pnEditionPane.setStatus(status);
		}
		this.status.setText(status);
		this.status.setToolTipText(null); // the explanation of the text before
	}

	/**
	 * Shows a text in the status line, with an explanation. The text goes through {@link #setStatus(String)}, because some
	 * windows, as that of an MTheory, override it to write to a line of their own.
	 *
	 * @param explanation what the tooltip says about the text, until the next text; null for nothing
	 */
	public void setStatus(String status, String explanation) {
		setStatus(status);
		if (explanation == null) {
			return;
		}
		if (pnCompilationPane != null) {
			pnCompilationPane.explainStatus(explanation);
		}
		if (pnEditionPane != null) {
			pnEditionPane.explainStatus(explanation);
		}
		this.status.setToolTipText(explanation); // the other pane gets it when it is shown
	}

	/**
	 * M_todo respons_vel por fazer as altera__es necess_rias para a mudar da
	 * tela de edi__o para a de compila__o.
	 */
	public void changeToPNCompilationPane() {

		if (mode == NetworkWindow.PN_MODE) {
			graphPane.setAction(GraphAction.NONE);
			pnEditionPane.getNumbers().closeTables(); // a compiled network isn't changed
			graphPane.removeKeyListener(controller);

			rememberEditDividerLocation();
			if (getBeliefs() == null || !getBeliefs().fits()) {
				pnCompilationPane.getCenterPanel().setRightComponent(jspGraph);
			}
			pnCompilationPane.setStatus(status.getText());
			pnCompilationPane.explainStatus(status.getToolTipText());
			pnCompilationPane.getEvidenceTree().setRootVisible(true);
			pnCompilationPane.getEvidenceTree().expandRow(0);
			pnCompilationPane.getEvidenceTree().setRootVisible(false);

			bCompiled = true;
			controller.getSingleEntityNetwork().setFirstInitialization(true);

			card.show(getContentPane(), PN_PANE_PN_COMPILATION_PANE);
			
			//by young2
			pnCompilationPane.getEvidenceTree().updateTree(false);
			
			pnCompilationPane.updateToPreferredSize();
			controller.getSENController().enterFileEvidence();
			showCompiledNetwork(false);
		}

	}
	
	/** What a plug-in adds to the right panel; null for nothing. */
	private transient PanelSection panelSection;

	/**
	 * Adds a titled section to the right panel of this network (#3133), or takes it away. Call it on the interface thread.
	 * Call it again with the same section when what it shows has changed: the content is built again, so the keyboard
	 * focus is lost if it was inside. Only the new window has that panel; today's
	 * window keeps the section and shows nothing.
	 * <p>
	 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
	 *
	 * @param section the section, which replaces the one before; null for none
	 */
	public void setPanelSection(PanelSection section) {
		panelSection = section;
		if (pnEditionPane != null && pnEditionPane.getModelColumns() != null) {
			pnEditionPane.getModelColumns().setSection(section);
		}
		if (getBeliefs() != null) {
			getBeliefs().panelSectionChanged();
		}
	}

	/** @return the section that {@link #setPanelSection} added; null if there is none */
	public PanelSection getPanelSection() {
		return panelSection;
	}

	/** @return the cards of <i>Beliefs</i> in Core 5.0 (#2989); null if this window has none */
	NetworkBeliefs getBeliefs() {
		return pnCompilationPane == null ? null : pnCompilationPane.getBeliefs();
	}

	/** @return the canvas that shows now: the cards of <i>Beliefs</i>, or the network's own */
	UCanvas getShownCanvas() {
		return getBeliefs() != null && getBeliefs().isOpen() ? getBeliefs().getCanvas() : graphPane;
	}

	/**
	 * Shows the compiled network with the cards of Core 5.0 if they can show it, else as today. Without the new window, it does nothing.
	 * @param fromNodes whether only the evidence in the nodes counts, see {@link NetworkBeliefs#open(boolean)}
	 */
	void showCompiledNetwork(boolean fromNodes) {
		NetworkBeliefs beliefs = getBeliefs();
		if (beliefs == null) {
			return;
		}
		boolean cards = beliefs.fits();
		pnCompilationPane.showCards(cards);
		if (!cards) {
			rememberEditDividerLocation();
			pnCompilationPane.showCanvas(jspGraph);
			beliefs.close();
		} else if (compiling) {
			afterCompiling = () -> { // an update can't close the window to input while the compilation still does
				if (isCompiled()) {
					beliefs.open(fromNodes);
				}
			};
		} else {
			beliefs.open(fromNodes);
		}
	}

	/** Call it when evidence was entered into a node without an update. <i>Beliefs</i> of Core 5.0 counts it at once, if it may. */
	void evidenceEntered() {
		if (getBeliefs() != null) {
			getBeliefs().lookLater();
		}
	}

	/** The small window about a number of the compiled network (#4031). */
	private final NumberWindow numberWindow = new NumberWindow(this);

	/**
	 * Opens the small window about a number, where it can be observed.
	 * @return false if the network isn't compiled or the node isn't a number: then nothing opens
	 */
	boolean openNumber(Node node) {
		return numberWindow.open(node);
	}

	/**
	 * Opens the table of a node under the canvas of Core 5.0 (#2987), while the network is edited.
	 *
	 * @return false if nothing opened: in today's window, in a compiled network, and without a node
	 */
	boolean openTable(Node node) {
		if (node == null || isCompiled() || pnEditionPane == null || pnEditionPane.getTableDock() == null) {
			return false;
		}
		if (getTableOwner() != node && !graphPane.showPanelOf(node)) {
			return false;
		}
		return pnEditionPane.openTable();
	}

	/**
	 * Ends the editing of a cell of the table under the canvas, so that what was typed goes into the table that shows. In today's
	 * window it does nothing.
	 */
	public void endTableEditing() {
		if (pnEditionPane != null && pnEditionPane.getTableDock() != null) {
			pnEditionPane.getTableDock().endEditing();
		}
	}

	/** Ends the editing of a cell of the table under the canvas without what was typed, as before an <i>Undo</i>. */
	void dropTableEditing() {
		if (pnEditionPane != null && pnEditionPane.getTableDock() != null) {
			pnEditionPane.getTableDock().dropEditing();
		}
	}

	/** If the small window is open and this is a number, the window shows this one. */
	void followNumber(Node node) {
		numberWindow.follow(node);
	}

	/** the steps of a number were changed in the compiled window, and the panel above the canvas doesn't show it yet */
	private boolean isTableOld;

	/** Call it if the steps of a number changed while the network is compiled: edit mode then shows the new ones. */
	public void stepsChanged() {
		isTableOld = true;
	}

	/** Call it when the answer about the numbers has changed. */
	public void refreshNumber() {
		numberWindow.refresh();
		if (getBeliefs() != null) {
			getBeliefs().numbersChanged();
		}
	}

	/** @return the small window about a number */
	NumberWindow getNumberWindow() {
		return numberWindow;
	}

	public void changeToPNEvaluationPane(JPanel evaluationPane) {

		if (mode == NetworkWindow.PN_MODE) {
			numberWindow.close();
			graphPane.setAction(GraphAction.NONE);
			pnEditionPane.getNumbers().closeTables(); // a compiled network isn't changed
			graphPane.removeKeyListener(controller);
			
			rememberEditDividerLocation();
			
			// FIXME THINK MORE IN WHERE TO PUT THIS... DOES NOT LOOK GOOD...
			JPanel leftPane = new JPanel(new BorderLayout());
			JToolBar toolBar = new JToolBar();
			
			JButton editMode = new JButton(IconController.getInstance().getEditIcon());
			editMode.setToolTipText(resource.getString("editToolTip"));
				
			// Go back to editing mode 
	        editMode.addActionListener(new ActionListener() {
	            public void actionPerformed(ActionEvent ae) {
	                changeToPNEditionPane();
	            }
	        });
			toolBar.add(editMode);
			
			leftPane.add(toolBar, BorderLayout.NORTH);
			leftPane.add(evaluationPane, BorderLayout.CENTER);
			
			JSplitPane mainPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPane, jspGraph);
			
			mainPane.setDividerLocation(500);
			
			getContentPane().add(mainPane, PN_PANE_EVALUATION_PANE);
			unbbayes.gui.util.AccessibleNames.fromToolTips(mainPane);

			card.show(getContentPane(), PN_PANE_EVALUATION_PANE);
		}

	}

	

	

	/**
	 * M_todo respons_vel por fazer as altera__es necess_rias para a mudar da
	 * tela de compila__o para a de edi__o.
	 */
	public void changeToPNEditionPane() {

		if (mode == NetworkWindow.PN_MODE) {
			numberWindow.close();
			if (getBeliefs() != null) {
				getBeliefs().close();
			}
			if (controller.getSENController() != null) {
				controller.getSENController().moveEvidenceToItsNodes(); // edit mode has only the user's nodes (#3972)
				if (bCompiled) {
					controller.getSENController().returnToEditing(); // before the editing shows (#54)
				}
			}
			graphPane.addKeyListener(controller);

			pnEditionPane.showCanvas(jspGraph);
			restoreEditDividerLocation();
			pnEditionPane.setStatus(status.getText());
			pnEditionPane.explainStatus(status.getToolTipText());

			bCompiled = false;

			controller.getSingleEntityNetwork().setFirstInitialization(true);
//			controller.getSingleEntityNetwork().setJunctionTree(null);	// discard junction tree now	

			//by young
			graphPane.update();
			graphPane.resizeAllToFitText();
			bringPanelUpToDate();
			
			card.show(getContentPane(), "pnEditionPane");
		}
	}

	/**
	 * Makes the name, the description, <i>Values</i> and the table belong to one node again. While the network was compiled, a click
	 * on another node changed only the name and the description (#4084). It is the selected node, or without one the node whose table
	 * is there. If that is still the same, nothing is built again, so its panel stays as the user left it.
	 */
	private void bringPanelUpToDate() {
		Node shown = getTableOwner();
		Node selected = controller.getSelectedNode();
		boolean isNew = selected != null && selected != shown && graphPane.showPanelOf(selected);
		if (!isNew && shown == null) {
			clearTable();
		} else if (!isNew && (isTableOld || !shown.getName().equals(getTxtName().getText()))) {
			graphPane.refreshTablePanel(); // another node was clicked for a while, and a click in the evidence tree gives no name
		}
		isTableOld = false;
	}

	/**
	 * Remembers where the edit pane's divider is, before the canvas is moved to the
	 * compiled or evaluation pane. While the canvas is away the edit split pane has no
	 * bottom component, so its look and feel moves the divider to the bottom; a theme
	 * switch in that state (which installs a new split pane UI) even makes that bottom
	 * position stick. Restoring the remembered location when the canvas comes back keeps
	 * the CPT editor and the canvas as the user left them (issue #100).
	 */
	private void rememberEditDividerLocation() {
		JSplitPane split = pnEditionPane.getCenterPanel();
		if (pnEditionPane.hasCanvas(jspGraph)) {
			editDividerLocation = split.getDividerLocation();
		}
	}

	/**
	 * Puts the edit pane's divider back where {@link #rememberEditDividerLocation()} found
	 * it. Call after the canvas is back in the edit split pane.
	 */
	private void restoreEditDividerLocation() {
		if (editDividerLocation >= 0) {
			JSplitPane split = pnEditionPane.getCenterPanel();
			split.setDividerLocation(editDividerLocation);
			split.setLastDividerLocation(editDividerLocation);
		}
	}

	/**
	 * M_todo respons_vel por fazer as altera__es necess_rias para a mudar da
	 * tela de edi__o para a tela de defini__o da hierarquia.
	 */
	public void changeToHierarchy() {

		hierarchyPanel.updateExplanationTree();
		card.show(getContentPane(), "hierarchy");

	}

	public void changeToEditNet() {
		card.show(getContentPane(), "editNet");
	}

	/**
	 * Retorna se a janela que esta aparecendo esta em modo de edicao(false) ou
	 * se ela esta em modo de compila__o(true).
	 * 
	 * @return true se estiver em modo de compila__o, e false caso contr_rio.
	 */
	/** True while a compilation started by the compile button runs (issue #121). */
	private boolean compiling = false;

	/** True while the beliefs are updated on a background thread (#2988). */
	private boolean updating = false;

	/** Transparent layer over the window that takes its input while it compiles. */
	private JComponent inputBlocker = null;

	/** What this window shows while it is closed to input; null without the new window of Core 5.0. */
	private transient WindowWait wait;

	/** @param wait what to show about an update of the beliefs that runs */
	void showWait(unbbayes.controller.BeliefUpdates.Wait wait) {
		if (this.wait != null) {
			this.wait.show(wait);
		}
	}

	/** @return what this window shows while it is closed to input; null before the first time, and without the new window */
	WindowWait getWait() {
		return wait;
	}

	/** @param text what the status line says, with a bar, until it is called with null */
	void setStatusWait(String text) {
		if (pnCompilationPane != null) {
			pnCompilationPane.setStatusWait(text);
		}
		if (pnEditionPane != null) {
			pnEditionPane.setStatusWait(text);
		}
	}

	/** What had the focus in this window when the compilation started. */
	private Component focusBeforeCompiling = null;

	/**
	 * @return true while a compilation, or an update of the beliefs, runs on a background thread
	 * @see #setCompiling(boolean)
	 * @see #setUpdating(boolean)
	 */
	public boolean isCompiling() {
		return compiling || updating;
	}

	/**
	 * Closes this window to input while the beliefs are updated on a background thread, and opens it again. As while it
	 * compiles, it can't be closed or compiled meanwhile. The network doesn't change by it. For the new window of Core 5.0
	 * (#2988). Call on the event dispatch thread.
	 */
	void setUpdating(boolean updating) {
		if (this.updating == updating) {
			return;
		}
		if (compiling) {
			throw new IllegalStateException("The network is being compiled");
		}
		this.updating = updating;
		closeToInput(updating);
	}

	/**
	 * Marks the start ({@code true}) and the end ({@code false}, whether it worked or not)
	 * of a compilation on a background thread. Call on the event dispatch thread.
	 * <p>
	 * While it runs the network can be neither compiled again nor edited (issue #121): the
	 * edit pane's tool bars are disabled ({@link PNEditionPane#setEditingEnabled(boolean)})
	 * and a transparent layer over the window takes the mouse and the keyboard, so the
	 * canvas, its shapes and the table get no input.
	 */
	public void setCompiling(boolean compiling) {
		if (this.compiling == compiling) {
			return;
		}
		if (updating) {
			throw new IllegalStateException("The beliefs are being updated");
		}
		// compiling scales the columns of a table that do not add up to 1 exactly; that is not a change of the user, but
		// whatever else is different at the end is: a large network can be edited while it compiles
		if (compiling) {
			contentBeforeCompiling = content();
		} else {
			NetworkContent now = content();
			if (now != null && savedContent != null && contentBeforeCompiling != null) {
				savedContent = savedContent.withScaledTablesOf(contentBeforeCompiling, now);
			}
			contentBeforeCompiling = null;
		}
		this.compiling = compiling;
		closeToInput(compiling);
		if (!compiling && afterCompiling != null) {
			SwingUtilities.invokeLater(afterCompiling);
			afterCompiling = null;
		} else if (!compiling && isCompiled()) {
			evidenceEntered(); // another algorithm has compiled it: Beliefs couldn't open meanwhile
		}
		if (!compiling && onceCompiled != null) {
			SwingUtilities.invokeLater(onceCompiled); // after Beliefs has opened
			onceCompiled = null;
		}
	}

	/** Runs that once, when the compilation that goes on has ended and Beliefs is open; after what was asked for before. */
	void onceCompiled(Runnable then) {
		if (compiling) {
			Runnable first = onceCompiled;
			onceCompiled = first == null ? then : () -> {
				first.run();
				then.run();
			};
		} else {
			SwingUtilities.invokeLater(then);
		}
	}

	private transient Runnable onceCompiled;

	/** what to do when the compilation has ended, or null */
	private transient Runnable afterCompiling;

	/**
	 * Tells the user which table keeps the network from being compiled, and offers to make its columns add up to 1 (#4250). It
	 * comes when the window is open to input again. Call on the event dispatch thread.
	 */
	public void tablesRefused(TablesRefusedException refused) {
		Runnable ask = () -> refusedTables.ask(refused);
		if (compiling) {
			afterCompiling = ask;
		} else {
			SwingUtilities.invokeLater(ask);
		}
	}

	private transient RefusedTables refusedTables = new RefusedTables(this);

	/** @return what the user is told when a table is refused */
	RefusedTables getRefusedTables() {
		return refusedTables;
	}

	/** Takes the mouse and the keyboard away from this window and refuses to close it, or ends that. */
	private void closeToInput(boolean closed) {
		if (closed && !vetoesCloseWhileCompiling) {
			addVetoableChangeListener(new VetoableChangeListener() {
				public void vetoableChange(PropertyChangeEvent evt) throws PropertyVetoException {
					vetoCloseWhileCompiling(evt);
				}
			});
			vetoesCloseWhileCompiling = true;
		}
		if (pnEditionPane != null) {
			pnEditionPane.setEditingEnabled(!closed);
		}
		JLayeredPane layers = getLayeredPane();
		if (closed) {
			if (inputBlocker == null) {
				inputBlocker = createInputBlocker(layers);
				if (WindowStyle.current() == WindowStyle.NEW && graphPane != null) {
					wait = new WindowWait(this, resource);
				}
			}
			Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			focusBeforeCompiling = focused != null && isAncestorOf(focused) ? focused : null;
			inputBlocker.setBounds(0, 0, layers.getWidth(), layers.getHeight());
			layers.add(inputBlocker, JLayeredPane.MODAL_LAYER);
			if (wait != null) {
				wait.begin(inputBlocker, updating);
			}
			inputBlocker.requestFocusInWindow();
		} else {
			if (wait != null) {
				wait.end();
			}
			layers.remove(inputBlocker);
			layers.repaint();
			if (focusBeforeCompiling != null && focusBeforeCompiling.isShowing()) {
				focusBeforeCompiling.requestFocusInWindow();
			}
			focusBeforeCompiling = null;
		}
	}

	/** True once {@link #closeToInput(boolean)} added the listener that calls {@link #vetoCloseWhileCompiling(PropertyChangeEvent)}. */
	private boolean vetoesCloseWhileCompiling = false;

	/** Shows a card on the canvas while the network has no nodes; until then there are no beliefs to see either (#2985). */
	private void sayHowToStart(CanvasScrollPane pane) {
		EmptyNetworkCard start = new EmptyNetworkCard(graphPane, resource,
				() -> {
					pnEditionPane.getTbEdition().getBtnAddProbabilisticNode().doClick();
					graphPane.requestFocusInWindow(); // so that Enter adds the node, for who has no mouse
				}, () -> {
					java.awt.Window frame = javax.swing.SwingUtilities.getWindowAncestor(this);
					if (frame instanceof UnBBayesFrame) {
						((UnBBayesFrame) frame).showExamples();
					}
				});
		Runnable look = () -> {
			boolean empty = controller.getNetwork().getNodeCount() == 0;
			if (empty && pane.getMiddle() == null) {
				graphPane.zoomToFit(1); // forgets the room of the nodes that were there, so no scroll bar comes for it
			}
			pane.setMiddle(empty ? start : null);
			if (!isCompiling()) { // meanwhile it is off, and comes back with the end
				pnEditionPane.getBtnCompile().setEnabled(!empty);
			}
		};
		look.run();
		// the canvas takes all shapes off and puts them back to draw a network again, so look when it is done
		graphPane.addContainerListener(new java.awt.event.ContainerListener() {
			private boolean waiting;

			@Override
			public void componentAdded(java.awt.event.ContainerEvent e) {
				lookLater();
			}

			@Override
			public void componentRemoved(java.awt.event.ContainerEvent e) {
				lookLater();
			}

			private void lookLater() {
				if (!waiting) {
					waiting = true;
					javax.swing.SwingUtilities.invokeLater(() -> {
						waiting = false;
						look.run();
					});
				}
			}
		});
	}

	/**
	 * Shows the whole network once the canvas has its size, never above 100% (#2985), or in a small window part of it at 100%
	 * (#2994). A window gets its size in several steps
	 * while it opens, so it fits at each of them, until the size has stayed the same for a moment or somebody zooms.
	 */
	private void fitWhenOpened() {
		final double[] fitted = { graphPane.getZoom() };
		final ComponentAdapter fit = new ComponentAdapter() {
			private final Timer end = new Timer(FITS_FOR, e -> jspGraph.removeComponentListener(this));

			@Override
			public void componentResized(ComponentEvent e) {
				if (graphPane.getZoom() != fitted[0]) {
					jspGraph.removeComponentListener(this);
					return;
				}
				if (jspGraph.isShowing()) {
					graphPane.zoomToOpen(() -> null); // nothing is selected yet
					fitted[0] = graphPane.getZoom();
				}
				end.setRepeats(false);
				end.restart();
			}
		};
		jspGraph.addComponentListener(fit);
	}

	/** For how long after its last change of size a window that opens still fits its network. In milliseconds. */
	private static final int FITS_FOR = 300;

	/** Makes this window count as unsaved until it is saved: it is a copy of another one (#2991). */
	void markUnsavedCopy() {
		unsavedCopy = true;
	}

	/** Takes the network as it is now as the one without unsaved changes: it was just opened or created. */
	void markUnchanged() {
		savedContent = content();
		notKept = Collections.emptySet();
	}

	/**
	 * Call after the network was saved. If the user changed something, it reads the file again, because a format may not
	 * hold everything: what the file did not keep still counts as an unsaved change. So do the notes that the format drops,
	 * also when nothing was changed, so that closing asks (#5079).
	 * @param io the reader of the format that was written
	 * @param written the file
	 */
	void markSaved(BaseIO io, File written) {
		unsavedCopy = false;
		NetworkContent now = content();
		Set<String> notes = now != null && notesLeftOut(written) ? now.noteParts() : Collections.<String>emptySet();
		if (now == null || savedContent == null || now.equals(savedContent)) {
			savedContent = now == null ? null : now.without(notes);
			notKept = notes;
			return;
		}
		try {
			NetworkContent reopened = NetworkContent.of((SingleEntityNetwork) io.load(written),
					Collections.<INode>emptyList());
			Set<String> lost = new java.util.TreeSet<String>(now.lost(savedContent, reopened));
			savedContent = now.withPartsOf(savedContent, lost).without(notes);
			lost.addAll(notes);
			notKept = lost;
		} catch (Exception e) {
			// not known to be saved, so the old content stays and closing asks
			Debug.println(getClass(), "Could not check what " + written + " kept", e);
			notKept = Collections.emptySet();
		}
	}

	/** @return whether the network has notes and the file is of a format that drops them: any but .net */
	boolean notesLeftOut(File written) {
		NetworkContent now = content();
		return now != null && now.hasNotes() && !written.getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.net(\\.gz)?");
	}

	/**
	 * @return the parts of the network that the last save could not write, if there is no other unsaved change; else empty
	 */
	Set<String> getOnlyNotKept() {
		NetworkContent now = content();
		if (now == null || savedContent == null || !notKept.containsAll(now.differences(savedContent))) {
			return Collections.emptySet();
		}
		return now.differences(savedContent);
	}

	/**
	 * {@inheritDoc} It compares the network with how it was when it was opened, created or last saved. A plug-in's window
	 * that extends this one without giving it a network, as the MEBN editor does, has to answer for itself.
	 */
	@Override
	public boolean hasUnsavedChanges() {
		if (controller == null || !(net instanceof SingleEntityNetwork)) {
			return false;
		}
		NetworkContent now = content();
		return unsavedCopy || now == null || !now.equals(savedContent); // not known: ask, never lose something silently
	}

	/** @return what the network holds now, or null if that cannot be told */
	private NetworkContent content() {
		try {
			return NetworkContent.of((SingleEntityNetwork) net, helpers(getController().getInferenceAlgorithm()));
		} catch (RuntimeException e) {
			Debug.println(getClass(), "Could not read the network to tell its changes", e);
			return null;
		}
	}

	/** @return the nodes that the algorithm added to the network for likelihood evidence: the user doesn't have them */
	static Collection<? extends INode> helpers(IInferenceAlgorithm algorithm) {
		return algorithm instanceof JunctionTreeAlgorithm
				? ((JunctionTreeAlgorithm) algorithm).getVirtualNodesToCliquesAndSeparatorsMap().keySet()
				: Collections.<INode>emptyList();
	}

	/**
	 * Refuses to close this window while it compiles (issue #125): the compilation cannot
	 * be stopped half way, and would go on and then update the closed window. Covers the
	 * close button and {@link #setClosed(boolean)}; tells the user why, once the veto is done.
	 */
	private void vetoCloseWhileCompiling(PropertyChangeEvent evt) throws PropertyVetoException {
		if (!isCompiling() || !IS_CLOSED_PROPERTY.equals(evt.getPropertyName())
				|| !Boolean.TRUE.equals(evt.getNewValue())) {
			return;
		}
		Debug.println(getClass(), "Refused to close " + getTitle() + " while it compiles");
		if (updating) {
			SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, resource.getString("closeWhileUpdatingMessage"),
					resource.getString("closeWhileUpdatingTitle"), JOptionPane.WARNING_MESSAGE));
			throw new PropertyVetoException(resource.getString("closeWhileUpdatingMessage"), evt);
		}
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				showCloseWhileCompilingMessage(NetworkWindow.this,
						resource.getString("closeWhileCompilingMessage"));
			}
		});
		throw new PropertyVetoException(resource.getString("closeWhileCompilingMessage"), evt);
	}

	/**
	 * Tells the user that a window cannot be closed while a network compiles. Call on the
	 * event dispatch thread.
	 * @param parent where to show the message
	 * @param message what to say
	 */
	public static void showCloseWhileCompilingMessage(Component parent, String message) {
		JOptionPane.showMessageDialog(parent, message,
				resource.getString("closeWhileCompilingTitle"), JOptionPane.WARNING_MESSAGE);
	}

	/** A transparent component that swallows mouse and key events and follows the size of {@code layers}. */
	private JComponent createInputBlocker(final JLayeredPane layers) {
		final JPanel blocker = new JPanel(null) { // the box in the middle has its own place
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(java.awt.Graphics g) {
				super.paintComponent(g);
				if (wait != null) {
					wait.paintVeil(g);
				}
			}

			@Override
			public void doLayout() {
				if (wait != null) {
					wait.layOut();
				}
			}
		};
		blocker.setOpaque(false);
		blocker.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		MouseAdapter swallowMouse = new MouseAdapter() {
		};
		blocker.addMouseListener(swallowMouse);
		blocker.addMouseMotionListener(swallowMouse);
		blocker.addMouseWheelListener(swallowMouse);
		blocker.setFocusable(true);
		blocker.setFocusTraversalKeysEnabled(false);
		blocker.addKeyListener(new KeyAdapter() {
			public void keyPressed(KeyEvent e) {
				e.consume();
			}

			public void keyReleased(KeyEvent e) {
				e.consume();
			}

			public void keyTyped(KeyEvent e) {
				e.consume();
			}
		});
		layers.addComponentListener(new ComponentAdapter() {
			public void componentResized(ComponentEvent e) {
				blocker.setBounds(0, 0, layers.getWidth(), layers.getHeight());
			}
		});
		return blocker;
	}

	public boolean isCompiled() {
		return this.bCompiled;
	}

	/**
	 * Retorna a tela de edi__o (<code>PNEditionPane</code>).
	 * 
	 * @return a tela de edi__o
	 * @see PNEditionPane
	 */
	public PNEditionPane getNetWindowEdition() {
		return this.pnEditionPane;
	}

	

	/**
	 * Retorna a tela de compila__o (<code>PNCompilationPane</code>).
	 * 
	 * @return a tela de compila__o
	 * @see PNCompilationPane
	 */
	public PNCompilationPane getNetWindowCompilation() {
		return this.pnCompilationPane;
	}

	public HierarchicDefinitionPane getHierarchicDefinitionPanel() {
		return this.hierarchyPanel;
	}

	public NetworkController getNetworkController() {
		return controller;
	}

	public EditNet getEditNet() {
		return editNet;
	}

	public String getFileName() {
		return fileName;
	}

	/**
	 * @return the file the network was opened from or last saved to, or null for a network never saved; the
	 *         bounds display reads the ranges saved next to it ({@code <file>.provenance.json}, #2589)
	 */
	public java.io.File getFile() {
		return file;
	}

	/**
	 * @param file the file the network was opened from or saved to; also sets the {@linkplain #setFileName file
	 *             name} shown in the title
	 */
	public void setFile(java.io.File file) {
		this.file = file;
		setFileName(file == null ? null : file.getName()); // as on disk, not lower-cased (#622)
	}

	public void setFileName(String fileName) {
		this.fileName = fileName;
		this.updateTitle(); 
	}
	
	public void setAddRemoveStateButtonVisible(boolean visible) {
		// the steps of a number that is edited here aren't states to add or remove (issue #2804)
		boolean shown = visible && !pnEditionPane.getNumbers().isEditableNumber(pnEditionPane.getTableOwner());
		pnEditionPane.getBtnAddState().setVisible(shown);
		pnEditionPane.getBtnRemoveState().setVisible(shown);
	}

	/**
	 * @return the mode
	 */
	public Integer getMode() {
		return mode;
	}

	/**
	 * @param mode the mode to set
	 */
	public void setMode(Integer mode) {
		this.mode = mode;
	}


	
	/* (non-Javadoc)
	 * @see unbbayes.gui.IPersistenceAwareWindow#getSavingMessage()
	 */
	public String getSavingMessage() {
		return resource.getString("saveTitle");
	}


	/**
	 * @return the controller
	 */
	public NetworkController getController() {
		return controller;
	}

	/**
	 * @param controller the controller to set
	 */
	public void setController(NetworkController controller) {
		this.controller = controller;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.gui.IPersistenceAwareWindow#getInternalFrame()
	 */
	public JInternalFrame getInternalFrame() {
		return this;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.gui.IPersistenceAwareWindow#getIO()
	 */
	public BaseIO getIO() {
		// a subclass made with the empty constructor has no controller, and nothing to save with
		return this.getController() == null ? null : this.getController().getBaseIO();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.gui.IPersistenceAwareWindow#getPersistingGraph()
	 */
	public Graph getPersistingGraph() {
		return this.getController().getNetwork();
	}


	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.UnBBayesModule#getModuleName()
	 */
	@Override
	public String getModuleName() {
		return this.moduleName;
	}

	/**
	 * @param moduleName the moduleName to set
	 */
	public void setModuleName(String moduleName) {
		this.moduleName = moduleName;
	}
	
	
	
	/**
	 * Opens a new desktop window into currently used java desktop
	 * @see unbbayes.util.extension.UnBBayesModule#openFile(java.io.File)
	 */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		
		
		Graph g = null;
		// the reader whose warnings are shown after opening the file (issue #116)
		BaseIO usedIO = null;
		// the reader that was picked among several, which the status line names
		BaseIO picked = null;
		
		// a IO that delegates to correct I/O depending on the file extension (NET, DNE and XMLBIF by default)
		FileExtensionIODelegator ioDelegator = PluginAwareFileExtensionIODelegator.newInstance();
//		ioDelegator.getDelegators().add(UbfIO.getInstance());	// adding UBF compatibility into delegator
		
		try {
			usedIO = ioDelegator;
			g = ioDelegator.load(file);
			picked = ioDelegator.getContentPick();
		} catch (FileExtensionIODelegator.MoreThanOneCompatibleIOException e) {
			// OBS. FileExtensionIODelegator.MoreThanOneCompatibleIOException is managed
			// differently by load and save. This is because load is done by the module and the
			// save is done by IO (on load, we are not sure what module to use, but on save we
			// are sure that we should use the currently active module/window).
			// Thats why MoreThanOneCompatibleIOException must be treated by modules on load,
			// but treated by UnBBayesFrame on save.
			
			// More than one I/O was found to be compatible. Ask user to select one.
			OpenAs.Read read = OpenAs.read(this, file, e);
			if (read == null) {
				// user appears to have cancelled
				this.dispose();
				return null;
			}
			usedIO = read.io;
			g = read.graph;
			picked = read.io;
		}
		
		NetworkWindow window = null;
		
		try {
			ConfigurationsController.getInstance().addFileToListRecentFiles(file); 
			LearnedFromFileIO.loadBeside(file, usedIO, g);
			window = new NetworkWindow((Network)g);	
			((NetworkWindow)window).setFile(file); // the name as on disk, not lower-cased (#622)
		} catch (Exception e) {
			throw new RuntimeException(this.resource.getString("unsupportedGraphFormat"),e);
		}
		// this window enters the evidence of the file, so the message says so (#4119)
		window.loadWarnings = FileEvidence.whenEntered(usedIO.getLoadWarnings());
		if (window.controller.getSENController() != null) {
			window.controller.getSENController().setFileEvidence(usedIO.getEvidence());
		}
		
		if (picked != null) {
			window.setStatus(OpenAs.text("openAsStatus", OpenAs.displayName(picked)));
		}
		
		this.dispose();
		
		return window;
	}
	
	
	

	/**
	 * This method builds a customized probability distribution panel (e.g. a panel to
	 * edit a node's probability function, using plugin support).
	 * Other methods usually calls a method within controller to show a table, but in order
	 * to avoid dependency inversion at MVC model, I'm implementing this method at view layer.
	 * @param builder: a panel builder handling a panel and its associated node. The probability
	 * function panel's owner must be the currently selected node.
	 */
	public void showProbabilityDistributionPanel(
			IProbabilityFunctionPanelBuilder builder) {
		
		// the owner first: the window titles the panel with its node
		this.setTableOwner(builder.getProbabilityFunctionOwner());
		
		// building the panel using associated node
		this.setDistributionPane(builder.buildProbabilityFunctionEditionPanel());
		
		// update the name/description text fields at tool box
		this.getTxtDescription().setText(builder.getProbabilityFunctionOwner().getDescription());
		this.getTxtName().setText(builder.getProbabilityFunctionOwner().getName());
	}

	/**
	 * @return the non-fatal problems found while loading the file of this window (issue #116);
	 * empty if the window was not opened from a file.
	 */
	@Override
	public List<LoadWarning> getLoadWarnings() {
		return Collections.unmodifiableList(this.loadWarnings);
	}

	/**
	 * @return the net
	 */
	public Network getNet() {
		return net;
	}

	/**
	 * @param net the net to set
	 */
	public void setNet(Network net) {
		this.net = net;
	}

	/**
	 * @return the card
	 */
	public CardLayout getCardLayout() {
		return card;
	}

	/**
	 * @param card the card to set
	 */
	public void setCardLayout(CardLayout card) {
		this.card = card;
	}

	/**
	 * @param graphViewport the graphViewport to set
	 */
	public void setGraphViewport(JViewport graphViewport) {
		this.graphViewport = graphViewport;
	}

	/**
	 * @param graphPane the graphPane to set
	 */
	public void setGraphPane(GraphPane graphPane) {
		this.graphPane = graphPane;
	}

	/**
	 * @param jspGraph the jspGraph to set
	 */
	public void setJspGraph(JScrollPane jspGraph) {
		this.jspGraph = jspGraph;
	}

	/**
	 * @return the bCompiled
	 */
	public boolean isBCompiled() {
		return bCompiled;
	}

	/**
	 * @param compiled the bCompiled to set
	 */
	public void setBCompiled(boolean compiled) {
		bCompiled = compiled;
	}

	/**
	 * @return the status
	 */
	public JLabel getStatus() {
		return status;
	}

	/**
	 * @param status the status to set
	 */
	public void setStatus(JLabel status) {
		this.status = status;
	}

	/** What this window keeps for {@link OptionsDialog}; null until it is asked for. */
	private transient NetworkOptions options;

	NetworkOptions getOptions() {
		if (options == null) {
			options = new NetworkOptions(getController()); // OOBN's window has its own
		}
		return options;
	}

	/**
	 * @return the algorithm of this class that this window's options offer, or null. Its option panel has the window and
	 *         listens to it, so it can show what it has to say (#54)
	 */
	public IInferenceAlgorithm getOfferedAlgorithm(Class<? extends IInferenceAlgorithm> type) {
		for (NetworkOptions.Algorithm each : getOptions().getAlgorithms()) {
			IInferenceAlgorithm offered = each.panel.getInferenceAlgorithm();
			if (offered != null && offered.getClass() == type) {
				return offered;
			}
		}
		return null;
	}

	/**
	 * Opens the options of Core 5.0 (#3000) and waits until they are closed. It does nothing while the window calculates, see
	 * {@link OptionsDialog#canOpen(Component)}.
	 */
	void showOptions() {
		if (OptionsDialog.canOpen(this)) {
			// a plug-in such as MSBN shows only the content of this window, in a window of its own
			new OptionsDialog(SwingUtilities.getWindowAncestor(getContentPane()), this, getOptions()).setVisible(true);
		}
	}

	/** The property that changes when the user chooses other decimals, see {@link #getPercentText()}. */
	static final String PERCENT_TEXT = "percentText";

	/** @return how this window writes percentages, with the decimals of <i>Options &rsaquo; Nodes and names</i> (#3000) */
	PercentText getPercentText() {
		return options == null ? new PercentText() : options.getPercentText();
	}

	int getDecimals() {
		return getOptions().getDecimals();
	}

	/** Chooses the decimals, from 0 to 4, and tells the listeners of {@link #PERCENT_TEXT}. */
	void setDecimals(int decimals) {
		PercentText old = getPercentText();
		if (decimals != getOptions().getDecimals()) {
			getOptions().setDecimals(decimals);
			firePropertyChange(PERCENT_TEXT, old, getPercentText());
		}
	}
}
