package unbbayes.controller.mebn;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EventObject;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.JToolBar;

import unbbayes.controller.FileHistoryController;
import unbbayes.controller.NetworkController;
import unbbayes.controller.SENController;
import unbbayes.controller.exception.InconsistentArgumentException;
import unbbayes.controller.exception.InvalidOperationException;
import unbbayes.draw.UShape;
import unbbayes.gui.FileIcon;
import unbbayes.gui.GraphAction;
import unbbayes.gui.GraphPane;
import unbbayes.gui.SaveFileChooser;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.gui.mebn.DescriptionPane;
import unbbayes.gui.mebn.MEBNEditionPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.OVariableEditionPane;
import unbbayes.gui.mebn.TablesLeft;
import unbbayes.gui.mebn.WarningPanel;
import unbbayes.gui.mebn.cpt.CPTFrame;
import unbbayes.gui.mebn.cpt.CPTFrameFactory;
import unbbayes.gui.mebn.cpt.ICPTFrameFactory;
import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.gui.resources.GuiResources;
import unbbayes.io.BaseIO;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.io.log.ILogManager;
import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.ObjectEntityHasInstancesException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.CycleFoundException;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MEBNConstructionException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.prs.mebn.exception.OVariableAlreadyExistsInArgumentList;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.FindingsCheck;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.OVInstanceFaultException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;
import unbbayes.util.mebn.extension.manager.MEBNPluginNodeManager;

/**
 * Controller of the MEBN structure.
 * 
 * All the methods of the gui classes that change the model (MEBN classes) make
 * call a method of this controller (MVC model).
 *
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @version 1.5 11/15/07
 * 
 * @author Shou Matsumoto
 * @version 02/13/2010 - Migrated part of NetworkController's routines to here
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 2.0 06/18/2011 - (feature:3317031) Added turnToMTheoryMode
 */

public class MEBNController extends NetworkController implements IMEBNMediator, MFragCommands {

	/**
	 * If true, {@link #openCPTDialog(ResidentNode)} will always re-instantiate a
	 * new LPD dialog.
	 */
	private boolean enableLPDEditorCache = false;

	/**
	 * if set to true, this will log every nodes of SSBN and its probability values
	 */
	private boolean toLogNodesAndProbabilities = true;

	/*-------------------------------------------------------------------------*/
	/*                                                      */
	/*-------------------------------------------------------------------------*/

	/** The model's findings, knowledge base and algorithm: what this controller does without its window. */
	private final ModelController modelController;

	/*-------------------------------------------------------------------------*/
	/* Atributes */
	/*-------------------------------------------------------------------------*/

//	private MEBNNetworkWindow screen;
	private MEBNEditionPane mebnEditionPane;
	private MultiEntityBayesianNetwork multiEntityBayesianNetwork;
//	private ProbabilisticNetwork specificSituationBayesianNetwork; 
	private IInferenceAlgorithm ssbnAlgorithm;

	/* the attribute below is a singleton, but we should instantiate it ASAP */
	// private KnowledgeBase knowledgeBase = PowerLoomKB.getInstanceKB();

	/*-------------------------------------------------------------------------*/
	/* Control of the nodes actives */
	/*-------------------------------------------------------------------------*/

	private ResidentNode residentNodeActive;
	private InputNode inputNodeActive;
	private ContextNode contextNodeActive;
//	private OrdinaryVariable ovNodeActive;
	private MFrag mFragActive;

	private TypeElementSelected typeElementSelected;
	private Node nodeActive;

	/*-------------------------------------------------------------------------*/
	/* Painels under controll */
	/*-------------------------------------------------------------------------*/
	private JDialog warningDialog;

	/*-------------------------------------------------------------------------*/
	/* Control of Graph Active */
	/*-------------------------------------------------------------------------*/

	private boolean showSSBNGraph = false;
	/** for the network of the last question, if it has a number (#2595) */
	private NumbersInWindow numbersInWindow;
	private Dimension dimensionSSBNGraph = new Dimension(1500, 1500);

	/*-------------------------------------------------------------------------*/
	/* Control of state of the kb */
	/*-------------------------------------------------------------------------*/

//	private boolean baseCreated = false;
//	private boolean findingCreated = false;
//	private boolean generativeCreated = false;

	/*-------------------------------------------------------------------------*/
	/* Pools of frames */
	/*-------------------------------------------------------------------------*/
	// by identity: a node's hash code is its name's, so a node that is renamed would lose its window (#2877)
	private Map<ResidentNode, JFrame> mapCpt = new IdentityHashMap<ResidentNode, JFrame>();

	private Consumer<String> warn = text -> JOptionPane.showMessageDialog(
			mebnEditionPane == null ? null : mebnEditionPane.getNetworkWindow(), text, null, JOptionPane.WARNING_MESSAGE);

	/**
	 * Reads the plug-ins' file formats again. It is a field because the holder of the plug-ins, which is never freed, has
	 * only a weak reference to it: so the controller of a closed window, and its model, can be freed (#2877).
	 */
	private final UnBBayesPluginContextHolder.OnReloadActionListener reloadIO = new UnBBayesPluginContextHolder.OnReloadActionListener() {
		public void onReload(EventObject event) {
			setBaseIO(setUpPluginIO());
		}
	};

	/*-------------------------------------------------------------------------*/
	/* Constants */
	/*-------------------------------------------------------------------------*/

	/**
	 * This is the default instance to be returned by {@link #getLPDFrameFactory()}
	 */
	public static final ICPTFrameFactory DEFAULT_CPT_FRAME_FACTORY = new CPTFrameFactory();

	/*-------------------------------------------------------------------------*/
	/* Others (resources, utils, etc */
	/*-------------------------------------------------------------------------*/

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());

	/** The endings of the pictures that can be saved. */
	private static final String[] PICTURE_ENDINGS = { "PNG", "JPG", "GIF", "BMP" };

	private NumberFormat df;

	/*-------------------------------------------------------------------------*/
	/* Private enumerations */
	/*-------------------------------------------------------------------------*/

	private enum TypeElementSelected {
		NODE, MFRAG, MTHEORY
	}

	/*-------------------------------------------------------------------------*/
	/* SSBN Mode */
	/*-------------------------------------------------------------------------*/

	private SSBN ssbn = null;

	/*-------------------------------------------------------------------------*/
	/* Extensions */
	/*-------------------------------------------------------------------------*/

	private String mebnIOExtensionPointID = "MEBNIO";
	private String mebnModulePluginID = "unbbayes.prs.mebn";

	/*-------------------------------------------------------------------------*/
	/* Data transfer objects */
	/*-------------------------------------------------------------------------*/

	/**
	 * This map is used by {@link IMEBNMediator#getProperty(String)} and
	 * {@link IMEBNMediator#getProperty(String)#setPropertyMap(Map)}
	 */
	private Map<String, Object> propertyMap = new HashMap<String, Object>();

	// This object manages plugin-loaded nodes.
	private MEBNPluginNodeManager pluginNodeManager = MEBNPluginNodeManager.newInstance();

	private boolean isToTurnToSSBNMode = true;

	private boolean isToIncludeSoftEvidences = false;

	/*-------------------------------------------------------------------------*/
	/* Constructors */
	/*-------------------------------------------------------------------------*/

	/**
	 * Constructor Create also the MEBNEditionPane.
	 * 
	 * @param multiEntityBayesianNetwork
	 * @param screen
	 */
	public MEBNController(MultiEntityBayesianNetwork multiEntityBayesianNetwork, MEBNNetworkWindow screen) {

		this.modelController = new ModelController(multiEntityBayesianNetwork) {
			@Override
			protected MEBNQueryService newQueryService() {
				return MEBNController.this.newQueryService(); // which a subclass may change
			}
		};
		if (multiEntityBayesianNetwork != null) { // later: the file is still being saved
			multiEntityBayesianNetwork.setSaveNotices(text -> SwingUtilities.invokeLater(() -> warn.accept(text)));
		}
		open(multiEntityBayesianNetwork, screen);
	}

	/**
	 * A controller for the classic views of a model that another editor has open (#2877). It uses that editor's model
	 * controller, so both have one knowledge base, one algorithm and the same options.
	 *
	 * @param modelController the other editor's
	 * @param screen          the classic window that holds the views
	 */
	public MEBNController(ModelController modelController, MEBNNetworkWindow screen) {
		this.modelController = modelController;
		open(modelController.getModel(), screen);
	}

	/** What both constructors do once there is a model controller. */
	private void open(MultiEntityBayesianNetwork multiEntityBayesianNetwork, MEBNNetworkWindow screen) {
		this.multiEntityBayesianNetwork = multiEntityBayesianNetwork;

		// initialize plugin-aware IO with some attribute customization
		this.setBaseIO(this.setUpPluginIO());

		// reload IO if plugin reload action is triggered
		UnBBayesPluginContextHolder.newInstance().addWeakListener(reloadIO);

		this.setScreen(screen);
		this.mebnEditionPane = new MEBNEditionPane(screen, this);

		df = NumberFormat.getInstance(Locale.getDefault());
		df.setMaximumFractionDigits(4);

		enableMTheoryEdition();

		try {
			// TODO stop using UnBBayes' global application.properties and start using
			// plugin-specific config
			this.setToLogNodesAndProbabilities(Boolean.valueOf(ApplicationPropertyHolder.getProperty()
					.get(this.getClass().getCanonicalName() + ".toLogNodesAndProbabilities").toString()));
		} catch (Exception e) {
			e.printStackTrace();
		}

		// update mediator of plugin nodes
		if (this.multiEntityBayesianNetwork != null) {
			try {
				for (MFrag mfrag : multiEntityBayesianNetwork.getMFragList()) {
					try {
						for (Node node : mfrag.getNodes()) {
							try {
								if (node instanceof IMEBNPluginNode) {
									IMEBNPluginNode pluginNode = (IMEBNPluginNode) node;
									pluginNode.setMediator(this);
								}
							} catch (Exception e) {
								e.printStackTrace();
							}
						}
					} catch (Exception e) {
						e.printStackTrace();
					}
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}

	}

	/**
	 * This method uses {@link #getMebnIOExtensionPointID()} and
	 * {@link #getMebnModulePluginID()} in order to set up a new instance of
	 * {@link PluginAwareFileExtensionIODelegator} as MEBN's default IO component.
	 * 
	 * @return : the generated new IO component.
	 */
	protected BaseIO setUpPluginIO() {
		// instantiate the new IO
		PluginAwareFileExtensionIODelegator ioDelegator = PluginAwareFileExtensionIODelegator.newInstance(false);

		// customize the attributes
		ioDelegator.setCorePluginID(this.getMebnModulePluginID());
		ioDelegator.setExtensionPointID(this.getMebnIOExtensionPointID());

		// reload plugins
		ioDelegator.reloadPlugins();

		// If no plugin was loaded, add a default IO
		if (ioDelegator.getDelegators().isEmpty()) {
			ioDelegator.getDelegators().add(UbfIO.getInstance());
		}

		return ioDelegator;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#openPanel(unbbayes.prs.mebn.
	 * ResidentNode)
	 */
	public void openPanel(ResidentNode node) {
		setCurrentMFrag(node.getMFrag());
		selectNode(node);
		setResidentNodeActive(node);
	}

	/*-------------------------------------------------------------------------*/
	/*                                                                         */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setResetButtonActive()
	 */
	public void setResetButtonActive() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnResetCursor();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getResidentNodeActive()
	 */
	public ResidentNode getResidentNodeActive() {
		return residentNodeActive;
	}

	public IResidentNode getActiveResidentNode() {
		return residentNodeActive;
	}

	public void setActiveResidentNode(IResidentNode activeNode) {
		this.residentNodeActive = (ResidentNode) activeNode;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getInputNodeActive()
	 */
	public InputNode getInputNodeActive() {
		return inputNodeActive;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getContextNodeActive()
	 */
	public ContextNode getContextNodeActive() {
		return contextNodeActive;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getNodeActive()
	 */
	public Node getNodeActive() {
		return nodeActive;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#enableMTheoryEdition()
	 */
	public void enableMTheoryEdition() {

		mebnEditionPane.setMTheoryBarActive();
		mebnEditionPane.setNameMTheory(this.multiEntityBayesianNetwork.getName());
		mebnEditionPane.setMTheoryTreeActive();

		typeElementSelected = TypeElementSelected.MTHEORY;
		mebnEditionPane.setDescriptionText(multiEntityBayesianNetwork.getDescription(),
				DescriptionPane.DESCRIPTION_PANE_MTHEORY);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#renameMTheory(java.lang.String)
	 */
	public void renameMTheory(String name) throws DuplicatedNameException, ReservedWordException {
		modelController.renameMTheory(name);
		mebnEditionPane.setNameMTheory(name);
		mebnEditionPane.getMTheoryTree().renameMTheory(name);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setDescriptionTextForSelectedObject(
	 * java.lang.String)
	 */
	public void setDescriptionTextForSelectedObject(String text) {
		saveDescriptionTextOfPreviousElement(text);
	}

	/*-------------------------------------------------------------------------*/
	/* Edge */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertEdge(unbbayes.prs.Edge)
	 */

	public boolean insertEdge(Edge edge) throws MEBNConstructionException, CycleFoundException {
		return modelController.insertEdge(edge);
	}

	/*-------------------------------------------------------------------------*/
	/* MFrag */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertDomainMFrag()
	 */
	public void insertDomainMFrag() {
		MFrag mFrag = modelController.insertMFrag();

		mebnEditionPane.getMTheoryTree().addMFrag(mFrag);
		showGraphMFrag(mFrag);

		mebnEditionPane.setMFragBarActive();
		mebnEditionPane.setTxtNameMFrag(mFrag.getName());
		mebnEditionPane.setMTheoryTreeActive();

		typeElementSelected = TypeElementSelected.MFRAG;
		mebnEditionPane.setDescriptionText(mFrag.getDescription(), DescriptionPane.DESCRIPTION_PANE_MFRAG);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removeDomainMFrag(unbbayes.prs.mebn.
	 * MFrag)
	 */
	public void removeDomainMFrag(MFrag domainMFrag) {
		modelController.removeMFrag(domainMFrag);
		mebnEditionPane.getMTheoryTree().removeMFrag(domainMFrag);
		if (mFragActive != domainMFrag) {
			// If the removed MFrag is not the active one, go back to the active
			multiEntityBayesianNetwork.setCurrentMFrag(mFragActive);
			getScreen().getGraphPane().update(); // its input nodes may have lost their node
		} else if (multiEntityBayesianNetwork.getCurrentMFrag() != null) {
			// If the removed MFrag is the active one, show the one that took its place
			showGraphMFrag(multiEntityBayesianNetwork.getCurrentMFrag());
		} else {
			showGraphMFrag();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setCurrentMFrag(unbbayes.prs.mebn.
	 * MFrag)
	 */
	public void setCurrentMFrag(MFrag mFrag) {

		showGraphMFrag(mFrag);

		mebnEditionPane.setMFragBarActive();
		mebnEditionPane.setTxtNameMFrag(mFrag.getName());
		mebnEditionPane.setMTheoryTreeActive();
		mebnEditionPane.showTitleGraph(mFrag.getName());

		typeElementSelected = TypeElementSelected.MFRAG;
		mebnEditionPane.setDescriptionText(mFrag.getDescription(), DescriptionPane.DESCRIPTION_PANE_MFRAG);

		setActionGraphNone();
	}

	/**
	 * Show the graph of the MFrag and select it how active MFrag.
	 *
	 * @param mFrag
	 */
	private void showGraphMFrag(MFrag mFrag) {

		multiEntityBayesianNetwork.setCurrentMFrag(mFrag);
		this.getScreen().getGraphPane().resetGraph();
		mebnEditionPane.showTitleGraph(mFrag.getName());
		mFragActive = mFrag;

	}

	/**
	 * Show a empty MFrag graph. Use when no MFrag is in a MTheory.
	 *
	 */
	private void showGraphMFrag() {

		multiEntityBayesianNetwork.setCurrentMFrag(null);
		mebnEditionPane.hideTopComponent();
		mebnEditionPane.setEmptyBarActive();
		mFragActive = null;

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameMFrag(unbbayes.prs.mebn.MFrag,
	 * java.lang.String)
	 */
	public void renameMFrag(MFrag mFrag, String name) throws DuplicatedNameException, ReservedWordException {
		modelController.renameMFrag(mFrag, name);
		if (this.getCurrentMFrag() == mFrag) {
			mebnEditionPane.showTitleGraph(name);
		}
		mebnEditionPane.getMTheoryTree().renameMFrag(mFrag);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getCurrentMFrag()
	 */
	public MFrag getCurrentMFrag() {
		return multiEntityBayesianNetwork.getCurrentMFrag();
	}

	@Override
	public Node insertNode(Node newNode) {
		MFrag currentMFrag = multiEntityBayesianNetwork.getCurrentMFrag();

		if (currentMFrag == null) {
			return null;
		}

//		MFrag domainMFrag = (MFrag) currentMFrag;
		return newNode;
	}
	/*-------------------------------------------------------------------------*/
	/* Resident Node */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertDomainResidentNode(double,
	 * double)
	 */
	public ResidentNode insertDomainResidentNode(double x, double y) throws MFragDoesNotExistException {
		ResidentNode node = modelController.insertResidentNode(x, y);

		// Updating panels
		typeElementSelected = TypeElementSelected.NODE;
		residentNodeActive = node;
		nodeActive = node;

		mebnEditionPane.setEditArgumentsTabActive(node);
		mebnEditionPane.setResidentNodeTabActive(node);
		mebnEditionPane.setArgumentTabActive();
		mebnEditionPane.setResidentBarActive();
		mebnEditionPane.setTxtNameResident(node.getName());
		mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_RESIDENT);
		mebnEditionPane.getMTheoryTree().addNode(node.getMFrag(), node);

		return node;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameDomainResidentNode(unbbayes.prs.
	 * mebn.ResidentNode, java.lang.String)
	 */
	public void renameDomainResidentNode(ResidentNode resident, String newName)
			throws DuplicatedNameException, ReservedWordException {
		String oldName = resident.getName();
		OpenTables windows = openTables(resident, newName);
		LpdRename tables = modelController.renameResidentNodeAndTables(resident, newName);
		windows.apply();

		mebnEditionPane.repaint();
		mebnEditionPane.getNetworkWindow().getGraphPane().update();

		tellTablesLeft(oldName, resident, tables, windows);
	}

	private void tellTablesLeft(String oldName, Node renamed, LpdRename tables, OpenTables windows) {
		String message = TablesLeft.message(oldName, renamed, tables.getLeft(), windows.getLeft());
		if (message != null) {
			warn.accept(message);
		}
	}

	/**
	 * Works out what the new name of a resident node or variable changes in the open table windows. The new editor
	 * renames without this controller, but has its table windows.
	 */
	public OpenTables openTables(Node renamed, String newName) {
		return new OpenTables(mapCpt, renamed, newName);
	}

	/** Changes how a warning is shown. A test has no dialog. */
	public void setWarn(Consumer<String> warn) {
		this.warn = warn;
	}

	/*-------------------------------------------------------------------------*/
	/* Resident Node: Possible values */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#addPossibleValue(unbbayes.prs.mebn.
	 * ResidentNode, java.lang.String)
	 */
	public StateLink addPossibleValue(ResidentNode resident, String nameValue)
			throws DuplicatedNameException, ReservedWordException {
		return modelController.addPossibleValue(resident, nameValue);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#addPossibleValue(unbbayes.prs.mebn.
	 * ResidentNode, unbbayes.prs.mebn.entity.CategoricalStateEntity)
	 */
	public StateLink addPossibleValue(ResidentNode resident, CategoricalStateEntity state) {
		return modelController.addPossibleValue(resident, state);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#addObjectEntityAsPossibleValue(
	 * unbbayes.prs.mebn.ResidentNode, unbbayes.prs.mebn.entity.ObjectEntity)
	 */
	public StateLink addObjectEntityAsPossibleValue(ResidentNode resident, ObjectEntity state) {
		return modelController.addPossibleValue(resident, state);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#existPossibleValue(java.lang.String)
	 */
	public boolean existPossibleValue(String name) {
		return modelController.existsPossibleValue(name);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setGloballyExclusiveProperty(unbbayes.
	 * prs.mebn.entity.StateLink, boolean)
	 */
	public void setGloballyExclusiveProperty(StateLink state, boolean value) {
		state.setGloballyExclusive(value);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#addBooleanAsPossibleValue(unbbayes.prs
	 * .mebn.ResidentNode)
	 */
	public void addBooleanAsPossibleValue(IResidentNode resident) {
		modelController.addBooleanAsPossibleValue(resident);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removePossibleValue(unbbayes.prs.mebn.
	 * ResidentNode, java.lang.String)
	 */
	public void removePossibleValue(IResidentNode resident, String nameValue) {
		resident.removePossibleValueByName(nameValue);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removeAllPossibleValues(unbbayes.prs.
	 * mebn.ResidentNode)
	 */
	public void removeAllPossibleValues(IResidentNode resident) {
		resident.removeAllPossibleValues();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#existsPossibleValue(unbbayes.prs.mebn.
	 * ResidentNode, java.lang.String)
	 */
	public boolean existsPossibleValue(IResidentNode resident, String nameValue) {
		return resident.existsPossibleValueByName(nameValue);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setEnableTableEditionView()
	 */
	public void setEnableTableEditionView() {

		mebnEditionPane.showTableEditionPane((ResidentNode) this.getResidentNodeActive());

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setUnableTableEditionView()
	 */
	public void setUnableTableEditionView() {

		mebnEditionPane.hideTopComponent();

	}

	/*-------------------------------------------------------------------------*/
	/* Input Node */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertGenerativeInputNode(double,
	 * double)
	 */
	public InputNode insertGenerativeInputNode(double x, double y) throws MFragDoesNotExistException {
		InputNode node = modelController.insertInputNode(x, y);

		// Updating panels
		inputNodeActive = node;
		nodeActive = node;

		mebnEditionPane.setInputBarActive();
		mebnEditionPane.setTxtNameInput(node.getName());
		mebnEditionPane.setInputNodeActive(node);
		mebnEditionPane.setTxtInputOf("");
		mebnEditionPane.getMTheoryTree().addNode(node.getMFrag(), node);

		mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_INPUT);
		typeElementSelected = TypeElementSelected.NODE;

		return node;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setInputInstanceOf(unbbayes.prs.mebn.
	 * InputNode, unbbayes.prs.mebn.ResidentNode)
	 */
	public void setInputInstanceOf(InputNode input, ResidentNode resident)
			throws CycleFoundException, OVDontIsOfTypeExpected, ArgumentNodeAlreadySetException {

		input.setInputInstanceOf((ResidentNode) resident);
		mebnEditionPane.getInputNodePane().updateArgumentPane();
		mebnEditionPane.setTxtInputOf(resident.getName());
		mebnEditionPane.getNetworkWindow().getGraphPane().update();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#updateArgumentsOfObject(java.lang.
	 * Object)
	 */
	public void updateArgumentsOfObject(Object node) {

		if (node instanceof InputNode) {
			((InputNode) node).updateLabel();
		} else {
			if (node instanceof ContextNode) {
				((ContextNode) node).updateLabel();
			}
		}

		// by Young
		mebnEditionPane.getNetworkWindow().getGraphPane().update();

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#updateInputInstanceOf(unbbayes.prs.
	 * mebn.InputNode)
	 */
	public void updateInputInstanceOf(InputNode input) {

		Object target = input.getInputInstanceOf();

		if (target == null) {
			mebnEditionPane.setTxtInputOf("");
		} else {
			if (target instanceof IResidentNode) {
				mebnEditionPane.setTxtInputOf(((ResidentNode) target).getName());
			}
		}

		// by young
		// mebnEditionPane.getNetworkWindow().getGraphPane().update();

	}

	/*-------------------------------------------------------------------------*/
	/* Context Node */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertContextNode(double, double)
	 */
	public ContextNode insertContextNode(double x, double y) throws MFragDoesNotExistException {
		ContextNode node = modelController.insertContextNode(x, y);

		// Updating panels
		typeElementSelected = TypeElementSelected.NODE;
		contextNodeActive = node;
		setContextNodeActive(node);
		mebnEditionPane.getMTheoryTree().addNode(node.getMFrag(), node);

		mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_CONTEXT);

		return node;
	}

	/*-------------------------------------------------------------------------*/
	/* Graph */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setActionGraphNone()
	 */
	public void setActionGraphNone() {
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.NONE);
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnResetCursor();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setActionGraphCreateEdge()
	 */
	public void setActionGraphCreateEdge() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnAddEdge();
		}
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.CREATE_EDGE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setActionGraphCreateContextNode()
	 */
	public void setActionGraphCreateContextNode() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnAddContextNode();
		}
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.CREATE_CONTEXT_NODE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setActionGraphCreateInputNode()
	 */
	public void setActionGraphCreateInputNode() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnAddInputNode();
		}
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.CREATE_INPUT_NODE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setActionGraphCreateResidentNode()
	 */
	public void setActionGraphCreateResidentNode() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnAddResidentNode();
		}
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.CREATE_RESIDENT_NODE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#
	 * setActionGraphCreateOrdinaryVariableNode()
	 */
	public void setActionGraphCreateOrdinaryVariableNode() {
		if (mebnEditionPane.getJtbEdition() != null) {
			mebnEditionPane.getJtbEdition().selectBtnAddOrdinaryVariable();
		}
		mebnEditionPane.getNetworkWindow().getGraphPane().setAction(GraphAction.CREATE_ORDINARYVARIABLE_NODE);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#deleteSelectedItem()
	 */
	public void deleteSelectedItem() {

		Object selected = mebnEditionPane.getNetworkWindow().getGraphPane().getSelected();
		if (selected != null) {
			deleteSelected(selected);
		}

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#deleteSelected(java.lang.Object)
	 */
	public void deleteSelected(Object selected) {
		modelController.delete(selected);

		if (selected instanceof ContextNode || selected instanceof IResidentNode || selected instanceof InputNode) {
			mebnEditionPane.getMTheoryTree().removeNode((Node) selected);
			mebnEditionPane.setMTheoryTreeActive();
			if (selected instanceof IResidentNode) {
				this.setUnableTableEditionView();
			}
		} else if (selected instanceof OrdinaryVariable) {
			this.getScreen().getGraphPane().update();
			mebnEditionPane.setMTheoryTreeActive();
		}
	}

	/**
	 * This method extends the superclass by specifically handling MEBN nodes (it
	 * uses instanceof to detect MEBN specific nodes). In order to handle plugin
	 * nodes, it expects that {@link #getPluginNodeManager()} and
	 * {@link MEBNPluginNodeManager#getPluginNodeInformation(Class)} with
	 * node.getClass() as its parameter can retrieve a valid instance of
	 * {@link INodeClassDataTransferObject} containing a valid value of
	 * {@link INodeClassDataTransferObject#getProbabilityFunctionPanelBuilder()} for
	 * the node (that is, it expects that {@link #getPluginNodeManager()} can
	 * retrieve a correct builder for a panel to edit the currently selected node).
	 * 
	 * @param node.
	 * @see unbbayes.controller.NetworkController#selectNode(unbbayes.prs.Node)
	 * @see unbbayes.controller.mebn.IMEBNMediator#selectNode(unbbayes.prs.Node)
	 */
	public void selectNode(Node node) {

		// Before select the new node, save the description of the previous

		saveDescriptionTextOfPreviousElement(mebnEditionPane.getDescriptionText());

		typeElementSelected = TypeElementSelected.NODE;

		// TODO stop using if-then-else and use polymorphism instead
		if (node != null) {
			if (node instanceof IPluginNode) {
				this.getScreen().showProbabilityDistributionPanel(this.getPluginNodeManager()
						.getPluginNodeInformation(node.getClass()).getProbabilityFunctionPanelBuilder());
				mebnEditionPane.setDescriptionText(node.getDescription(), null); // null means default icon
				this.nodeActive = node;
			} else if (node instanceof IResidentNode) {
				residentNodeActive = (ResidentNode) node;
				setResidentNodeActive(residentNodeActive);
				mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_RESIDENT);
			} else if (node instanceof InputNode) {
				inputNodeActive = (InputNode) node;
				setInputNodeActive(inputNodeActive);
				mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_INPUT);
			} else if (node instanceof ContextNode) {
				contextNodeActive = (ContextNode) node;
				setContextNodeActive(contextNodeActive);
				mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_CONTEXT);
			} else if (node instanceof OrdinaryVariable) {
//				ovNodeActive = (OrdinaryVariable) node;
				setOrdVariableNodeActive((OrdinaryVariable) node);
				mebnEditionPane.setDescriptionText(node.getDescription(), DescriptionPane.DESCRIPTION_PANE_OVARIABLE);
			} else {
				// unknown node
				Debug.println(this.getClass(), "Unknown type of node: " + node);
				mebnEditionPane.setDescriptionText(node.getDescription(), null); // null means default icon
				this.nodeActive = node;
				if (showSSBNGraph && numbersShown() != null) {
					numbersInWindow.selected(node);
				}
			}
		}

		mebnEditionPane.showTitleGraph(multiEntityBayesianNetwork.getCurrentMFrag().getName());
	}

	private void saveDescriptionTextOfPreviousElement(String text) {
		if (typeElementSelected != null) {
			switch (typeElementSelected) {
			case MFRAG:
				mFragActive.setDescription(text);
				break;
			case MTHEORY:
				multiEntityBayesianNetwork.setDescription(text);
				break;
			case NODE:
				if (nodeActive != null) {
					nodeActive.setDescription(text);
				}
				break;
			}
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getSelectedNode()
	 */
	public Node getSelectedNode() {
		return nodeActive;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#unselectNodes()
	 */
	public void unselectNodes() {
		if (multiEntityBayesianNetwork.getCurrentMFrag() != null) {
			mebnEditionPane.setMFragBarActive();
			mebnEditionPane.setTxtNameMFrag(multiEntityBayesianNetwork.getCurrentMFrag().getName());
			mebnEditionPane.setMTheoryTreeActive();
		} else {
			// The program still is in the MTheory screen edition
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#updateFormulaActiveContextNode()
	 */
	public void updateFormulaActiveContextNode() {
		String formula = contextNodeActive.updateLabel();
		mebnEditionPane.setFormula(formula);
		mebnEditionPane.getNetworkWindow().getGraphPane().update();
	}

	private void setResidentNodeActive(ResidentNode residentNodeActive) {
		nodeActive = residentNodeActive;
		mebnEditionPane.setResidentBarActive();
		mebnEditionPane.setEditArgumentsTabActive(residentNodeActive);
		mebnEditionPane.setResidentNodeTabActive((ResidentNode) residentNodeActive);
		mebnEditionPane.setTxtNameResident((residentNodeActive).getName());
		mebnEditionPane.setArgumentTabActive();

		if (mebnEditionPane.isTableEditionPaneShow()) {
			mebnEditionPane.showTableEditionPane((ResidentNode) residentNodeActive);
		}
	}

	private void setInputNodeActive(InputNode inputNodeActive) {
		nodeActive = inputNodeActive;
		mebnEditionPane.setInputBarActive();
		mebnEditionPane.setTxtNameInput((inputNodeActive).getName());
		mebnEditionPane.setInputNodeActive((InputNode) inputNodeActive);
		updateInputInstanceOf((InputNode) inputNodeActive);
		this.setUnableTableEditionView();
	}

	private void setContextNodeActive(ContextNode contextNodeActive) {
		nodeActive = contextNodeActive;
		mebnEditionPane.setContextBarActive();
		mebnEditionPane.setFormulaEdtionActive(contextNodeActive);
		mebnEditionPane.setTxtNameContext((contextNodeActive).getName());
		this.setUnableTableEditionView();
	}

	private void setOrdVariableNodeActive(OrdinaryVariable ov) {
		nodeActive = ov;
		mebnEditionPane.setOrdVariableBarActive(ov);
		mebnEditionPane.setEditOVariableTabActive();
	}

	/*-------------------------------------------------------------------------*/
	/* Ordinary Variable */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertOrdinaryVariable(double,
	 * double)
	 */
	public OrdinaryVariable insertOrdinaryVariable(double x, double y) throws MFragDoesNotExistException {
		OrdinaryVariable ov = modelController.insertOrdinaryVariable(x, y);

		// Updating panels
		setOrdVariableNodeActive(ov);
		mebnEditionPane.setEditOVariableTabActive();

		mebnEditionPane.setDescriptionText(ov.getDescription(), DescriptionPane.DESCRIPTION_PANE_OVARIABLE);
		typeElementSelected = TypeElementSelected.NODE;

		mebnEditionPane.getEditOVariableTab().update();

		return ov;
	}

	/**
	 * @return this method will return a type which may be considered as the initial
	 *         type when entities are created. This method will basically return the
	 *         first type which is not {@link TypeContainer#typeBoolean},
	 *         {@link TypeContainer#typeCategoryLabel},
	 *         {@link TypeContainer#typeLabel}, or the root type.
	 * @see TypeContainer#getDefaultType()
	 * @see #insertOrdinaryVariable(double, double)
	 */
	public Type getInitialType() {
		return modelController.getInitialType();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameOrdinaryVariable(unbbayes.prs.
	 * mebn.OrdinaryVariable, java.lang.String)
	 */
	public void renameOrdinaryVariable(OrdinaryVariable ov, String name)
			throws DuplicatedNameException, ReservedWordException {
		String oldName = ov.getName();
		OpenTables windows = openTables(ov, name);
		LpdRename tables = modelController.renameOrdinaryVariableAndTables(ov, name);
		windows.apply();
		mebnEditionPane.getNetworkWindow().getGraphPane().update();
		mebnEditionPane.getEditOVariableTab().update();
		tellTablesLeft(oldName, ov, tables, windows);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setOrdinaryVariableType(unbbayes.prs.
	 * mebn.OrdinaryVariable, unbbayes.prs.mebn.entity.Type)
	 */
	public void setOrdinaryVariableType(OrdinaryVariable ov, Type type) {
		modelController.setOrdinaryVariableType(ov, type);
		mebnEditionPane.getNetworkWindow().getGraphPane().update();
		mebnEditionPane.getEditOVariableTab().update();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#addNewOrdinaryVariableInMFrag()
	 */

	public OrdinaryVariable addNewOrdinaryVariableInMFrag() {
		OrdinaryVariable ov = modelController.addOrdinaryVariable();
		mebnEditionPane.getEditOVariableTab().update();
		return ov;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#addNewOrdinaryVariableInResident()
	 */
	public OrdinaryVariable addNewOrdinaryVariableInResident()
			throws OVariableAlreadyExistsInArgumentList, ArgumentNodeAlreadySetException {

		OrdinaryVariable ov;
		ov = addNewOrdinaryVariableInMFrag();
		addOrdinaryVariableInResident(ov);

		return ov;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removeOrdinaryVariableOfMFrag(unbbayes
	 * .prs.mebn.OrdinaryVariable)
	 */
	public void removeOrdinaryVariableOfMFrag(OrdinaryVariable ov) {

		MFrag currentMFrag = multiEntityBayesianNetwork.getCurrentMFrag();
		currentMFrag.removeOrdinaryVariable(ov);

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#addOrdinaryVariableInResident(unbbayes
	 * .prs.mebn.OrdinaryVariable)
	 */
	public void addOrdinaryVariableInResident(OrdinaryVariable ordinaryVariable)
			throws ArgumentNodeAlreadySetException, OVariableAlreadyExistsInArgumentList {

		residentNodeActive.addArgument(ordinaryVariable, true);
		mebnEditionPane.getEditArgumentsTab().update();
		mebnEditionPane.getNetworkWindow().getGraphPane().update();

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#removeOrdinaryVariableInResident(
	 * unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public void removeOrdinaryVariableInResident(OrdinaryVariable ordinaryVariable) {

		removeOrdinaryVariableInResident((ResidentNode) this.getScreen().getGraphPane().getSelected(), ordinaryVariable);

	}

	/**
	 * Takes an argument off a resident node, and off every formula and input node that uses the node. It doesn't ask.
	 *
	 * @param resident the node that a panel shows, which may not be the one selected on the canvas
	 */
	public void removeOrdinaryVariableInResident(ResidentNode resident, OrdinaryVariable ordinaryVariable) {

		resident.removeArgument(ordinaryVariable);
		ordinaryVariable.removeIsOVariableOfList(resident);

		mebnEditionPane.getEditArgumentsTab().update();
		mebnEditionPane.getNetworkWindow().getGraphPane().update();

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setOVariableSelectedInResidentTree(
	 * unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public void setOVariableSelectedInResidentTree(OrdinaryVariable oVariableSelected) {
		mebnEditionPane.getEditArgumentsTab().setTxtName(oVariableSelected.getName());
		mebnEditionPane.getEditArgumentsTab().setTreeResidentActive();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setOVariableSelectedInMFragTree(
	 * unbbayes.prs.mebn.OrdinaryVariable)
	 */
	public void setOVariableSelectedInMFragTree(OrdinaryVariable oVariableSelected) {
		mebnEditionPane.getEditArgumentsTab().setTxtName(oVariableSelected.getName());
		mebnEditionPane.getEditArgumentsTab().setTreeMFragActive();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameOVariableOfResidentTree(java.
	 * lang.String)
	 */
	@Deprecated
	public void renameOVariableOfResidentTree(String name) throws DuplicatedNameException, ReservedWordException {

		OrdinaryVariable ov = mebnEditionPane.getEditArgumentsTab().getResidentOVariableTree().getOVariableSelected();
		
		this.renameOrdinaryVariable(ov, name);
		
		mebnEditionPane.getEditArgumentsTab().setTxtName(ov.getName());
		mebnEditionPane.getEditArgumentsTab().update();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameOVariableOfMFragTree(java.lang.
	 * String)
	 */
	@Deprecated
	public void renameOVariableOfMFragTree(String name) throws DuplicatedNameException, ReservedWordException {
		OrdinaryVariable ov = mebnEditionPane.getEditArgumentsTab().getMFragOVariableTree().getOVariableSelected();
		
		this.renameOrdinaryVariable(ov, name);
		
		mebnEditionPane.getEditArgumentsTab().setTxtName(ov.getName());
		mebnEditionPane.getEditArgumentsTab().update();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameOVariableInArgumentEditionPane(
	 * java.lang.String)
	 */
	@Deprecated
	public void renameOVariableInArgumentEditionPane(String name)
			throws DuplicatedNameException, ReservedWordException {
		if (mebnEditionPane.getEditArgumentsTab().isTreeResidentActive()) {
			renameOVariableOfResidentTree(name);
		} else {
			renameOVariableOfMFragTree(name);
		}
	}

	/*---------------------------- Formulas ----------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#selectOVariableInEdit(unbbayes.prs.
	 * mebn.OrdinaryVariable)
	 */
	public void selectOVariableInEdit(OrdinaryVariable ov) {
		OVariableEditionPane editionPane = mebnEditionPane.getEditOVariableTab();
		editionPane.setNameOVariableSelected(ov.getName());
		// editionPane.setTypeOVariableSelected(ov.getType());

	}

	/*-------------------------------------------------------------------------*/
	/* Object Entities */
	/*-------------------------------------------------------------------------*/

	/**
	 * Using List implementation in ObjectEntityContainer
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#createObjectEntity()
	 */
	public ObjectEntity createObjectEntity() throws TypeException {
		return createObjectEntity(null);
	}

	/**
	 * Using Tree implementation in {@link ObjectEntityContainer}
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#createObjectEntity(unbbayes.prs.mebn.entity.ObjectEntity)
	 */
	public ObjectEntity createObjectEntity(ObjectEntity parentObjectEntity) throws TypeException {
		ObjectEntity objectEntity = modelController.createObjectEntity(parentObjectEntity);
		mebnEditionPane.getToolBarOVariable().updateListOfTypes();
		return objectEntity;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameObjectEntity(unbbayes.prs.mebn.
	 * entity.ObjectEntity, java.lang.String)
	 */
	public void renameObjectEntity(ObjectEntity entity, String name)
			throws TypeAlreadyExistsException, ReservedWordException {
		if (modelController.renameObjectEntity(entity, name)) {
			mebnEditionPane.getToolBarOVariable().updateListOfTypes();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removeObjectEntity(unbbayes.prs.mebn.
	 * entity.ObjectEntity)
	 */
	public void removeObjectEntity(ObjectEntity entity) throws Exception {
		modelController.removeObjectEntity(entity);
		mebnEditionPane.getToolBarOVariable().updateListOfTypes();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setIsOrdereableObjectEntityProperty(
	 * unbbayes.prs.mebn.entity.ObjectEntity, boolean)
	 */
	public void setIsOrdereableObjectEntityProperty(ObjectEntity entity, boolean isOrdereable)
			throws ObjectEntityHasInstancesException {
		entity.setOrdereable(isOrdereable);
	}

	/*-------------------------------------------------------------------------*/
	/* Object Entities Instances */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#createEntityIntance(unbbayes.prs.mebn.
	 * entity.ObjectEntity, java.lang.String)
	 */
	public void createEntityIntance(ObjectEntity entity, String nameInstance)
			throws EntityInstanceAlreadyExistsException, InvalidOperationException, DuplicatedNameException,
			ReservedWordException {
		modelController.createEntityInstance(entity, nameInstance);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#createEntityIntanceOrdereable(unbbayes
	 * .prs.mebn.entity.ObjectEntity, java.lang.String,
	 * unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable)
	 */
	public void createEntityIntanceOrdereable(ObjectEntity entity, String nameInstance,
			ObjectEntityInstanceOrdereable previous) throws EntityInstanceAlreadyExistsException,
			InvalidOperationException, DuplicatedNameException, ReservedWordException {
		modelController.createOrderableEntityInstance(entity, nameInstance, previous);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#renameEntityIntance(unbbayes.prs.mebn.
	 * entity.ObjectEntityInstance, java.lang.String)
	 */
	public void renameEntityIntance(ObjectEntityInstance entity, String newName)
			throws EntityInstanceAlreadyExistsException, DuplicatedNameException, ReservedWordException {
		modelController.renameEntityInstance(entity, newName);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#removeEntityInstance(unbbayes.prs.mebn
	 * .entity.ObjectEntityInstance)
	 */
	public void removeEntityInstance(ObjectEntityInstance entity) {
		modelController.removeEntityInstance(entity);
	}

	/** @see ModelController#removeFinding(RandomVariableFinding) */
	public void removeFinding(RandomVariableFinding finding) {
		modelController.removeFinding(finding);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#removeEntityInstanceOrdereable(
	 * unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable)
	 */
	public void removeEntityInstanceOrdereable(ObjectEntityInstanceOrdereable entity) {
		modelController.removeOrderableEntityInstance(entity);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#upEntityInstance(unbbayes.prs.mebn.
	 * entity.ObjectEntityInstanceOrdereable)
	 */
	public void upEntityInstance(ObjectEntityInstanceOrdereable entity) {
		ObjectEntityInstanceOrdereable.upEntityInstance(entity);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#downEntityInstance(unbbayes.prs.mebn.
	 * entity.ObjectEntityInstanceOrdereable)
	 */
	public void downEntityInstance(ObjectEntityInstanceOrdereable entity) {
		ObjectEntityInstanceOrdereable.downEntityInstance(entity);
	}

	/*-------------------------------------------------------------------------*/
	/* Findings */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#createRandomVariableFinding(unbbayes.
	 * prs.mebn.ResidentNode, unbbayes.prs.mebn.entity.ObjectEntityInstance[],
	 * unbbayes.prs.mebn.entity.Entity)
	 */
	public void createRandomVariableFinding(ResidentNode residentNode, ObjectEntityInstance[] arguments, Entity state) {
		modelController.addFinding(residentNode, arguments, state);
	}

	/*-------------------------------------------------------------------------*/
	/* Edition of CPT's */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#saveCPT(unbbayes.prs.mebn.
	 * ResidentNode, java.lang.String)
	 */
	public void saveCPT(IResidentNode residentNode, String cpt) {
		residentNode.setTableFunction(cpt);
	}

	/**
	 * This method will use {@link #getLPDFrameFactory()} to instantiate a JFrame
	 * for editing the LPD script.
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#openCPTDialog(unbbayes.prs.mebn.ResidentNode)
	 */
	public void openCPTDialog(ResidentNode residentNode) {

		JFrame cptEditionPane = mapCpt.get(residentNode);

		if (!isEnableLPDEditorCache() && cptEditionPane != null) {
			// dispose cache, so that it can be reloaded
			closeCPTDialog(residentNode);
			cptEditionPane = null;
		}

		if (cptEditionPane == null) {
//			cptEditionPane = new CPTFrame(this, residentNode);
			cptEditionPane = getLPDFrameFactory().buildCPTFrame(this, residentNode);
			mapCpt.put(residentNode, cptEditionPane);
			cptEditionPane.setVisible(true);
		} else {
			cptEditionPane.setVisible(true);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#closeCPTDialog(unbbayes.prs.mebn.
	 * ResidentNode)
	 */
	public void closeCPTDialog(ResidentNode residentNode) {
		JFrame cptEditionPane = mapCpt.get(residentNode);
		if (cptEditionPane != null) {
			cptEditionPane.dispose();
			mapCpt.remove(residentNode);
		}
	}

	/**
	 * Closes all dialogs related to LPD editors. This is equivalent to calling
	 * {@link #closeCPTDialog(ResidentNode)} for all resident nodes that were
	 * handled by {@link #openCPTDialog(ResidentNode)}.
	 */
	public void closeAllCPTDialogs() {
		if (mapCpt != null) {
			// a copy, because closing one takes it out of the map
			for (ResidentNode residentNode : new ArrayList<ResidentNode>(mapCpt.keySet())) {
				closeCPTDialog(residentNode);
			}
		}
	}

	/**
	 * Returns a CPTFrame to edit CPT. If no instance of CPTFrame is known, it
	 * returns null.
	 * 
	 * @deprecated use {@link #getCPTEditionFrame(ResidentNode)} instead
	 */
	public CPTFrame getCPTDialog(ResidentNode residentNode) {
		JFrame frame = this.getCPTEditionFrame(residentNode);
		if (frame instanceof CPTFrame) {
			return (CPTFrame) frame;
		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#getCPTEditionFrame(unbbayes.prs.mebn.
	 * ResidentNode)
	 */
	public JFrame getCPTEditionFrame(ResidentNode residentNode) {
		return mapCpt.get(residentNode);
	}

	/*-------------------------------------------------------------------------*/
	/* Knowledge Base */
	/*-------------------------------------------------------------------------*/

	/**
	 * @return the part of this controller that needs no window: the model's findings, knowledge base and algorithm
	 */
	public ModelController getModelController() {
		return modelController;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getKnowledgeBase()
	 */
	public KnowledgeBase getKnowledgeBase() {
		return modelController.getKnowledgeBase();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#clearFindingsIntoGUI()
	 */
	public void clearFindingsIntoGUI() {
		modelController.clearFindings();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#clearKnowledgeBase()
	 */
	public void clearKnowledgeBase() {
		modelController.clearKnowledgeBase();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#saveGenerativeMTheory(java.io.File)
	 */
	public void saveGenerativeMTheory(File file) {
		modelController.saveGenerativeMTheory(file);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#saveFindingsFile(java.io.File)
	 */
	public void saveFindingsFile(File file) {
		// the engine first: when it is busy, the status and the cursor stay as they are
		try (EngineLock.Hold hold = modelController.holdForKnowledgeBase()) {
			mebnEditionPane.setStatus(resource.getString("statusSavingKB"));
			this.getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
			try {
				modelController.saveFindings(file);
			} finally { // also when the file can't be written
				mebnEditionPane.setStatus(resource.getString("statusReady"));
				this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#loadFindingsFile(java.io.File)
	 */
	public void loadFindingsFile(File file) throws UBIOException, MEBNException {
		boolean allRead;
		// the engine first: when it is busy, the status stays as it is
		try (EngineLock.Hold hold = modelController.holdForKnowledgeBase()) {
			mebnEditionPane.setStatus(resource.getString("statusLoadingKB"));
			try {
				allRead = modelController.loadFindings(file);
			} finally {
				mebnEditionPane.setStatus(resource.getString("statusReady")); // also after a file that can't be read
			}
		}
		if (!allRead) {
			// PowerLoom gives a stack trace as its message, so the user gets a plain one
			throw new MEBNException(resourcePN.getString("loadHasError"));
		}
		String problems = modelController.describeLoadProblems(resourcePN.getString("loadedButLeftOut")); // the rest is loaded
		if (!problems.isEmpty()) {
			throw new MEBNException(problems);
		}
	}

	/**
	 * @return a {@link MEBNQueryService} configured with this controller's polymorphism and soft
	 *         evidence settings. It runs the GUI-free part of {@link #executeQuery(List)}.
	 */
	protected MEBNQueryService newQueryService() {
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(this.isPolymorphismEnabled());
		service.setUseSimpleSoftEvidenceInKB(this.isToUseSimpleSoftEvidenceInKB());
		return service;
	}

//	/**
//	 * Execute a query. 
//	 * 
//	 * @param residentNode
//	 * @param arguments
//	 * @return
//	 * @throws InconsistentArgumentException
//	 * @throws ImplementationRestrictionException 
//	 * @throws SSBNNodeGeneralException 
//	 * @throws OVInstanceFaultException 
//	 * @throws InvalidParentException 
//	 */
//	public ProbabilisticNetwork executeQuery(ResidentNode residentNode, 
//			ObjectEntityInstance[] arguments)
//	                           throws InconsistentArgumentException, 
//	                                  SSBNNodeGeneralException, 
//	                                  ImplementationRestrictionException, 
//	                                  MEBNException, 
//	                                  OVInstanceFaultException, InvalidParentException {
//		
//		mebnEditionPane.setStatus(resource.getString("statusGeneratingSSBN")); 
//		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
//		
//		ProbabilisticNetwork probabilisticNetwork = null; 
//		
//		SSBNNode queryNode = SSBNNode.getInstance(null,residentNode); 
//		
//		List<Argument> arglist = residentNode.getArgumentList();
//		
//		if (arglist.size() != arguments.length) {
//			throw new InconsistentArgumentException();
//		}
//		
//		for (int i = 1; i <= arguments.length; i++) {
//			try {
//				//TODO It has to get in the right order. For some reason in argList, 
//				// sometimes the second argument comes first
//				for (Argument argument : arglist) {
//					if (argument.getArgNumber() == i) {
//						queryNode.addArgument(argument.getOVariable(), arguments[i-1].getName());
//						break;
//					}
//				}
//				
//			} catch (SSBNNodeGeneralException e) {
//				
//				mebnEditionPane.setStatus(resource.getString("statusReady")); 
//				screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
//				
//				throw new InconsistentArgumentException(e);
//			}
//		}
//		
//	    createKnowledgeBase(); 	
//
//		Query query = new Query(getKnowledgeBase(), queryNode, multiEntityBayesianNetwork);
//		
//		ISSBNGenerator ssbngenerator = new ExplosiveSSBNGenerator();
//
//		List<Query> listQueries = new ArrayList<Query>(); 
//		listQueries.add(query); 
//		
//		ssbn = ssbngenerator.generateSSBN(listQueries, getKnowledgeBase()); 
//		
//		probabilisticNetwork = ssbn.getProbabilisticNetwork();
//
//		if(!query.getQueryNode().isFinding()){
//
//				showSSBNGraph = true; 
//				specificSituationBayesianNetwork = probabilisticNetwork;
//
//				try {
//					
//					ssbn.compileAndInitializeSSBN();
//					
//					if (ssbn.getWarningList().size() > 0){
//						openWarningDialog(); 	
//					}
//					
//					this.getMebnEditionPane().getNetworkWindow().changeToSSBNCompilationPane(specificSituationBayesianNetwork);
//
//					Dimension sizeOfGraph = PositionAdjustmentUtils.adjustPositionProbabilisticNetwork(specificSituationBayesianNetwork); 
//					Dimension originalDimension = this.getMebnEditionPane().getNetworkWindow().getGraphPane().getGraphDimension(); 
//					if((originalDimension.getHeight() < sizeOfGraph.getHeight()) || 
//							(originalDimension.getWidth() < sizeOfGraph.getWidth())){
//						dimensionSSBNGraph = sizeOfGraph; 
//						this.getMebnEditionPane().getNetworkWindow().getGraphPane().setGraphDimension(sizeOfGraph); 
//						this.getMebnEditionPane().getNetworkWindow().getGraphPane().update(); 
//					}
//					
//				} catch (Exception e) {
//					e.printStackTrace(); 
//					screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
//					JOptionPane.showMessageDialog(getScreen(), 
//							e.getMessage());
//				} 
//
//
//			
//		}else{
//			JOptionPane.showMessageDialog(getScreen(), 
//					query.getQueryNode().getName() + " = " + query.getQueryNode().getValue());
//	
//		}
//
//		mebnEditionPane.setStatus(resource.getString("statusReady")); 
//		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
//		
//		return specificSituationBayesianNetwork ;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     
//	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#executeQuery(java.util.List)
	 */
	public Network executeQuery(List<Query> listQueries) throws InconsistentArgumentException, SSBNNodeGeneralException,
			ImplementationRestrictionException, MEBNException, OVInstanceFaultException, InvalidParentException {

		Network ret = null;

		mebnEditionPane.setStatus(resource.getString("statusGeneratingSSBN"));
		this.getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {

			// the lock is released when the engine ends, before the answer is shown
			try (EngineLock.Hold hold = modelController.holdForQuery()) {
				// use the public method instead
				modelController.takeOutRemovedFindings();
				this.resetKnowledgeBase();

				logUsedMemory();
				ssbn = modelController.generateSSBN(listQueries, this);
			}
			logUsedMemory();

			numbersInWindow = NumbersInWindow.of(ssbn, getScreen());

			// before the network is shown, so that its zeros never are
			String noAnswer = ssbn != null && ssbn.getNetwork() instanceof ProbabilisticNetwork
					? noAnswerText(ssbn.getAlgorithm(), (ProbabilisticNetwork) ssbn.getNetwork(), null) : null;
			if (noAnswer == null && ssbn != null && ssbn.isFindingsImpossible()) {
				noAnswer = resourcePN.getString("impossibleFindings"); // findings that the network doesn't have (#4652)
			}
			clearNoAnswerStatus();

			// show on display
			showSSBN(ssbn);
			if (numbersInWindow != null) {
				getScreen().setStatus(resource.getString("statusReady")); // not what the question before left there
				numbersInWindow.show(noAnswer == null);
				getScreen().getEvidenceTree().updateTree(false);
				numbersInWindow.listen();
			}
			if (noAnswer != null) {
				showNoAnswer(noAnswer);
			}

			if (ssbn != null) {
				ret = ssbn.getNetwork();
				if (ret != null && (ret instanceof ProbabilisticNetwork)) {
					// TODO remove the need to use the same panel for edition and compilation -> use
					// different JInternalFrames for compiled network
					setSpecificSituationBayesianNetwork((ProbabilisticNetwork) ret);
				}

				try {

					if (noAnswer == null) { // otherwise the numbers are the ones without findings
						warnAboutMissedNumbers(ssbn);
					}
					if (ssbn.getWarningList().size() > 0) {
						openWarningDialog();
					}

					// logging probabilities of the nodes
					this.logNodesAndItsProbabilities(ssbn);

				} catch (Exception e) {
					e.printStackTrace();
					this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
					JOptionPane.showMessageDialog(getScreen(), e.getMessage());
				}
			}
		} finally {
			// also when the generation fails, so the status and the cursor do not stay "busy"
			mebnEditionPane.setStatus(resource.getString("statusReady"));
			this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}

		return ret;
	}

	/** Adds a warning for each node that didn't end on the probabilities that the user gave it (#3482). */
	static void warnAboutMissedNumbers(SSBN ssbn) {
		List<SSBNWarning> warnings = SSBNWarning.missedNumbers(ssbn.getMissedNumbers());
		if (!warnings.isEmpty()) {
			if (ssbn.getWarningList() == null) {
				ssbn.setWarningList(new ArrayList<SSBNWarning>());
			}
			ssbn.getWarningList().addAll(warnings);
		}
	}

	/**
	 * Looks at a network that was just propagated (#3185). If it has no answer for its findings, its zeros are replaced
	 * with the probabilities without findings; the findings stay.
	 *
	 * @param negative the nodes with a finding "not this state", or null
	 * @return what to tell the user, or null when the network shows an answer
	 */
	private static String noAnswerText(IInferenceAlgorithm algorithm, ProbabilisticNetwork net, Set<Node> negative) {
		switch (FindingsCheck.check(algorithm, net, negative)) {
		case IMPOSSIBLE:
			return resourcePN.getString("impossibleFindings") + "\n" + resourcePN.getString("numbersWithoutFindings");
		case TOO_IMPROBABLE:
			return resourcePN.getString("tooImprobableFindings") + "\n" + resourcePN.getString("numbersWithoutFindings");
		default:
			return null;
		}
	}

	/**
	 * Tells the user that there is no answer for the findings: in a message, and in the status line, where it stays
	 * until the next propagation, reset or query.
	 *
	 * @param text what {@link #noAnswerText} gave
	 */
	private void showNoAnswer(String text) {
		getScreen().setStatus(resourcePN.getString("statusWithoutFindings"));
		getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		JOptionPane.showMessageDialog(getScreen(), text, resourcePN.getString("statusError"), JOptionPane.ERROR_MESSAGE);
	}

	/** Takes back the status text of {@link #showNoAnswer(String)}, and no other text. */
	private void clearNoAnswerStatus() {
		if (resourcePN.getString("statusWithoutFindings").equals(getScreen().getStatus().getText())) {
			getScreen().setStatus(resourcePN.getString("statusReady"));
		}
	}

	/** Prints the used heap before and after a garbage collection, in debug mode only. */
	private void logUsedMemory() {
		if (Debug.isDebugMode()) {
			Runtime runtime = Runtime.getRuntime();
			long memory = runtime.totalMemory() - runtime.freeMemory();
			System.out.println("Used memory in bytes: " + memory);
			runtime.gc();
			memory = runtime.totalMemory() - runtime.freeMemory();
			System.out.println("Used memory in bytes: " + memory);
		}
	}

	/**
	 * Uses mediator to display the SSBN
	 * 
	 * @param mediator : MEBNController
	 * @param ssbn     : the ssbn to show
	 */
	protected void showSSBN(SSBN ssbn) {

//		NetworkWindow window = new NetworkWindow(ssbn.getNetwork());
//		this.getMediator().getScreen().getUnbbayesFrame().addWindow(window);
//		window.setVisible(true);
		// use the above code to show compiled network in a separate internal frame

		Network net = ssbn.getNetwork();
		if (net == null) {
			throw new NullPointerException("ssbn.getNetwork() == null");
		}
		if (net instanceof ProbabilisticNetwork) {
			setSpecificSituationBayesianNetwork((ProbabilisticNetwork)net);
		} else {
			Debug.println(getClass(), "SSBN != ProbabilisticNetwork");
		}

		// the following line was commented out because the controller must not
		// overwrite the configuration (value of the attribute) provided by the invoker.
		// If this attribute must be true, then the invoker should explicitly set it
		// from outside, not here.
//		setToTurnToSSBNMode(true);	// if this is false, ((IMEBNMediator)this.getMediator()).turnToSSBNMode() will not work

		turnToSSBNMode();

		// the following line was migrated to turnToSSBNMode, because this is sensitive
		// to how turnToSSBNMode is implemented
//		getScreen().getEvidenceTree().updateTree(true);

	}

	/**
	 * @see unbbayes.controller.mebn.IMEBNMediator#executeQueryLaskeyAlgorithm(java.util.List)
	 * @deprecated use {@link #executeQuery(List)} instead
	 */
	public ProbabilisticNetwork executeQueryLaskeyAlgorithm(List<Query> listQueries)
			throws InconsistentArgumentException, SSBNNodeGeneralException, ImplementationRestrictionException,
			MEBNException, OVInstanceFaultException, InvalidParentException {

		ProbabilisticNetwork probabilisticNetwork = null;

		// the engine first: when it is busy, the status and the cursor stay as they are
		EngineLock.Hold hold = modelController.holdForQuery();
		try {
			mebnEditionPane.setStatus(resource.getString("statusGeneratingSSBN"));
			this.getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
			modelController.takeOutRemovedFindings();
			modelController.resetKnowledgeBase();
		} catch (RuntimeException | Error e) {
			hold.close();
			throw e;
		}

		// closed before a catch below runs, so no dialog keeps the engine
		try (EngineLock.Hold closing = hold) {
			ssbn = this.getSSBNGenerator().generateSSBN(listQueries, getKnowledgeBase());
		} catch (ImplementationRestrictionException e) {
			throw e;
		} catch (InvalidParentException e2) {
			throw e2;
		} catch (MEBNException e3) {
			throw e3;
		} catch (OVInstanceFaultException e4) {
			throw e4;
		} catch (SSBNNodeGeneralException e5) {
			throw e5;
		} catch (Exception e6) {
			e6.printStackTrace();
			this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			JOptionPane.showMessageDialog(getScreen(), e6.getMessage());
		}

//		String fileName = "SSBN_Test.log"; 
//		try {
//			ssbn.getLogManager().writeToDisk(fileName, true);
//		} catch (IOException e1) {
//			e1.printStackTrace();
//		} 

		probabilisticNetwork = ssbn.getProbabilisticNetwork();

		showSSBNGraph = true;
		setSpecificSituationBayesianNetwork(probabilisticNetwork);

		try {

			ssbn.compileAndInitializeSSBN();

			if (ssbn.getWarningList().size() > 0) {
				openWarningDialog();
			}

			// logging probabilities of the nodes
			this.logNodesAndItsProbabilities(ssbn);

			this.getMebnEditionPane().getNetworkWindow()
					.changeToSSBNCompilationPane(getSpecificSituationBayesianNetwork());

		} catch (Exception e) {
			e.printStackTrace();
			this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			JOptionPane.showMessageDialog(getScreen(), e.getMessage());
		}

		// TODO - SHOU and ROMMEL - Find a better way to show MSBN instead of BN -
		// plugin of plugin?
//		openMsbnNetwork();

		mebnEditionPane.setStatus(resource.getString("statusReady"));
		this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));

		return getSpecificSituationBayesianNetwork();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getSSBNGenerator()
	 */
	public ISSBNGenerator getSSBNGenerator() {
		return modelController.getSSBNGenerator();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setSSBNGenerator(unbbayes.prs.mebn.
	 * ssbn.ISSBNGenerator)
	 */
	public void setSSBNGenerator(ISSBNGenerator ssbnGenerator) {
		modelController.setSSBNGenerator(ssbnGenerator);
	}

// TODO - SHOU and ROMMEL - Find a better way to show MSBN instead of BN - plugin of plugin?
//	private void openMsbnNetwork() {
//		AbstractMSBN msbn = ssbn.getMsbnNetwork();
//		MSBNController controller = new MSBNController((SingleAgentMSBN)msbn);
//		try {
////			controller.compile();
//		} catch (Exception e) {
//			JOptionPane.showMessageDialog(this.getScreen(), e.getMessage(), "MSBN compilation error", JOptionPane.ERROR_MESSAGE);
//			e.printStackTrace();
//		}
//		this.getScreen().getDesktopPane().add(controller.getPanel());
//		controller.getPanel().setSize(controller.getPanel().getPreferredSize());
//		controller.getPanel().setVisible(true);
//	}

	/**
	 * Prints nodes and its states
	 * 
	 * @param ssbn
	 */
	private void logNodesAndItsProbabilities(SSBN ssbn) {
		if (!this.isToLogNodesAndProbabilities()) {
			return;
		}
		ILogManager logManager = ssbn.getLogManager();
		Network network = ssbn.getNetwork();
		if (logManager != null && network != null && network.getNodes() != null) {
			logManager.appendSpecialTitle("Result Query: " + ssbn.getQueryList());
			for (Node node : network.getNodes()) {
				if (!(node instanceof ProbabilisticNode)) {
					continue;
				}
				ProbabilisticNode prob = (ProbabilisticNode) node;
				logManager.appendSectionTitle(prob.toString());
				for (int i = 0; i < prob.getStatesSize(); i++) {
					logManager.append(prob.getStateAt(i));
					logManager.append(" = ");
					logManager.append(Float.toString(prob.getMarginalAt(i)));
					logManager.append(", ");
				}
				logManager.appendln(" ");
			}
			logManager.appendln(" ");
			logManager.appendSeparator();
		}

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#openWarningDialog()
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#openWarningDialog()
	 */
	public void openWarningDialog() {
		if (ssbn != null) {

			if (warningDialog != null) {
				warningDialog.setVisible(false);
				warningDialog.dispose();
			}

			List<SSBNWarning> listWarnings = ssbn.getWarningList();

			warningDialog = new JDialog();
			warningDialog.setTitle(resource.getString("ResultDialog"));
			WarningPanel warningPanel = new WarningPanel(this);
			warningPanel.setListWarningAndUpdateText(listWarnings);
			warningDialog.setContentPane(warningPanel);
//			warningDialog.setMinimumSize(new Dimension(600, 400));
			warningDialog.setMinimumSize(new Dimension(100, 100));
			warningDialog.setPreferredSize(new Dimension(600, 400));
//			warningDialog.setMaximumSize(new Dimension(600, 400));
			warningDialog.pack();
			warningDialog.setLocationRelativeTo(this.getMebnEditionPane().getNetworkWindow());
			warningDialog.setVisible(true);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#closeWarningDialog()
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#closeWarningDialog()
	 */
	public void closeWarningDialog() {
		if (warningDialog != null) {
			warningDialog.dispose();
			warningDialog = null;
		}
	}

	/*--------------------------------------------------------------------------
	 * ATENÇÃO: ESTES MÉTODOS SÃO CÓPIAS DOS MÉTODOS PRESENTES EM SENCONTROLLER...
	 * DEVIDO A FALTA DE TEMPO, AO INVÉS DE FAZER UM REFACTORY PARA COLOCÁ-LOS NO
	 * NETWORKCONTROLLER, DEIXANDO ACESSIVEL AO SENCONTROLLER E AO MEBNCONTROLLER, 
	 * VOU APENAS ADAPTÁ-LOS AQUI PARA O USO NO MEBNCONTROLLER... MAS DEPOIS ISTO
	 * NECESSITARÁ DE UM REFACTORY PARA MANTER AS BOAS PRÁTICAS DA PROGRAMAÇÃO 
	 * E PARA FACILITAR A MANUTENÇÃO. (laecio santos)
	 *--------------------------------------------------------------------------/
	
		/** Load resource file from this package */
	private static ResourceBundle resourcePN = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());

	private ICPTFrameFactory lpdFrameFactory = DEFAULT_CPT_FRAME_FACTORY;

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#compileNetwork(unbbayes.prs.bn.
	 * ProbabilisticNetwork)
	 */
	public boolean compileNetwork(ProbabilisticNetwork network) {
//		long ini = System.currentTimeMillis();
		this.getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {
			// following substitutes network.compile()
			IInferenceAlgorithm algorithm = getBNAlgorithm();
			algorithm.setNetwork(network);
			algorithm.run();
		} catch (Exception e) {
			e.printStackTrace();
			JOptionPane.showMessageDialog(null, e.getMessage(), resourcePN.getString("statusError"),
					JOptionPane.ERROR_MESSAGE);
			this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			return false;
		}

		// this was moved to changeToSSBNCompilationPane */
//		screen.getEvidenceTree().updateTree();  hehe... ainda nï¾ƒï½£o temos uma evidence tree... sorry!

		this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));

		// TODO controle of status for the mebn edition pane
//		screen.setStatus(resource.getString("statusTotalTime")
//				+ df.format(((System.currentTimeMillis() - ini)) / 1000.0)
//				+ resource.getString("statusSeconds"));
		return true;

	}

	/** @return null if the network of the last question has no number, or another network took its place */
	private NumbersInWindow numbersShown() {
		return numbersInWindow != null && numbersInWindow.isAbout(getSpecificSituationBayesianNetwork()) ? numbersInWindow : null;
	}

	/**
	 * Saves the network of a question as an ordinary network.
	 * @return what the user has to know about the file, or null for nothing (#4212)
	 */
	public String saveNetworkOfQuestion(BaseIO io, File file, Graph network) throws IOException {
		if (numbersShown() != null) {
			return numbersInWindow.save(io, file, network);
		}
		io.save(file, network);
		return null;
	}

	/** @return the core's controller of the network of a question, while it is shown and if it has a number (#2595); otherwise null, as before */
	@Override
	public SENController getSENController() {
		return showSSBNGraph && numbersShown() != null ? numbersInWindow.getController() : super.getSENController();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#initialize()
	 */
	public void initialize() {
		try {
			ssbn.reinitializeSSBN();
			// the findings of the knowledge base are entered again, and they alone may be impossible
			String noAnswer = noAnswerText(ssbn.getAlgorithm(), ssbn.getProbabilisticNetwork(), null);
			clearNoAnswerStatus();
			if (numbersShown() != null) {
				numbersInWindow.show(noAnswer == null);
				if (noAnswer == null && numbersInWindow.whatStays() != null) {
					this.getScreen().setStatus(numbersInWindow.whatStays());
				}
			}
			// by young2
			this.getScreen().getEvidenceTree().updateTree(true);
			if (noAnswer != null) {
				showNoAnswer(noAnswer);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#propagate()
	 */
	public void propagate() {
		this.getScreen().setCursor(new Cursor(Cursor.WAIT_CURSOR));
		boolean temLikeliHood = false;
		String noAnswer = null;
		String kept = numbersShown() == null ? null : numbersInWindow.keepObserved();
		try {
			// following substitutes getSpecificSituationBayesianNetwork().updateEvidences()
			IInferenceAlgorithm algorithm = getBNAlgorithm();
			ProbabilisticNetwork netToPropagate = getSpecificSituationBayesianNetwork();
			if (!algorithm.getNetwork().equals(netToPropagate)) {
				// initialize algorithm if it was not initialized with this network
				Debug.println(getClass(), "Propagate called with net " + netToPropagate + " without starting algorithm " + algorithm);
				algorithm.setNetwork(netToPropagate);
				algorithm.run();
			}
			Set<Node> negative = FindingsCheck.negativeFindings(netToPropagate);
			algorithm.propagate();
			noAnswer = noAnswerText(algorithm, netToPropagate, negative);
			
			if (numbersShown() != null && numbersInWindow.isAnyObserved()) {
				this.getScreen().setStatus(resource.getString("statusReady"));
			} else if (!temLikeliHood) {
				this.getScreen().setStatus(resourcePN.getString("statusEvidenceProbabilistic")
						+ df.format(getSpecificSituationBayesianNetwork().PET() * 100.0));
			}
			if (numbersShown() != null) {
				numbersInWindow.show(noAnswer == null); // after the status, because it adds what the signs mean
			}
		} catch (Exception e) {
			e.printStackTrace();
			try {
				ssbn.reinitializeSSBN();
			} catch (Exception e1) {
				e1.printStackTrace();
			}
			JOptionPane.showMessageDialog(this.getScreen(), e.getMessage(), resourcePN.getString("statusError"),
					JOptionPane.ERROR_MESSAGE);
		}
		// by young2
		this.getScreen().getEvidenceTree().updateTree(false);
		this.getScreen().setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		if (noAnswer != null) {
			showNoAnswer(noAnswer); // last, when the tree and the graph show what the message says
		} else if (kept != null) {
			this.getScreen().setStatus(kept);
		}
	}

	/*--------------------------------------------------------------------------
	 * FIM DOS Mï¾ƒæ¬�ODOS Cï¾ƒæ’¤IA
	 *-------------------------------------------------------------------------/
	
	
	/* (non-Javadoc)
	 * @see unbbayes.controller.INetworkMediator#saveNetImage()
	 */
	public void saveNetImage(GraphPane pane) {
		saveImage(pane.getGraphViewport(), new Dimension((int) pane.getBiggestPoint().x, (int) pane.getBiggestPoint().y));
	}

	/**
	 * Asks for a file and saves in it what a component paints. Asks before a file is replaced.
	 *
	 * @param comp the component, which doesn't have to be on the screen
	 * @param size how large the picture is
	 */
	public void saveImage(Component comp, Dimension size) {
		JFileChooser chooser = newPictureChooser(FileHistoryController.getInstance().getCurrentDirectory());
		chooser.setMultiSelectionEnabled(false);

		chooser.setFileView(new FileIcon(getScreen()));
		chooser.addChoosableFileFilter(new SimpleFileFilter(PICTURE_ENDINGS, resource.getString("imageFileFilter")));

		int opcao = chooser.showSaveDialog(getScreen());
		if (opcao == JFileChooser.APPROVE_OPTION) {
			File file = new File(chooser.getSelectedFile().getPath());

			boolean imageSaved = saveComponentAsImage(comp, size.width, size.height, file);

			if (imageSaved) {
				FileHistoryController.getInstance().setCurrentDirectory(chooser.getCurrentDirectory());
				JOptionPane.showMessageDialog(getScreen(), resource.getString("saveSucess"));
			}

		}
	}

	/** @return the file window of a picture, which asks before a file is replaced, naming the file that is written (#4587) */
	static JFileChooser newPictureChooser(File folder) {
		return new SaveFileChooser(folder, unbbayes.util.ResourceController.newInstance().getBundle(GuiResources.class.getName()),
				chosen -> {
					// the name that saveComponentAsImage of Core writes: without a dot it gets .png
					File file = chosen.getName().contains(".") ? chosen : new File(chosen.getAbsolutePath() + ".png");
					String name = file.getName().toUpperCase(Locale.ROOT);
					// with another ending nothing is written, so there is nothing to ask
					return file.isFile() && Arrays.stream(PICTURE_ENDINGS).anyMatch(name::endsWith) ? Collections.singletonList(file)
							: Collections.emptyList();
				});
	}

	/**
	 * @return false if don't have one ssbn pre-generated. True if the mode is
	 *         change.
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#turnToSSBNMode()
	 */
	public boolean turnToSSBNMode() {
		if (isToTurnToSSBNMode) {
			ProbabilisticNetwork specificSituationBayesianNetwork = getSpecificSituationBayesianNetwork();
			if (specificSituationBayesianNetwork != null) {
				showSSBNGraph = true;
				this.getMebnEditionPane().getNetworkWindow()
						.changeToSSBNCompilationPane(specificSituationBayesianNetwork);
				this.getMebnEditionPane().getNetworkWindow().getGraphPane().setGraphDimension(dimensionSSBNGraph);
				this.getMebnEditionPane().getNetworkWindow().getGraphPane().update();

				// the following line was migrated from showSSBN to here, because evidence tree
				// should be updated only if we are actually turning the card layout to ssbn
				// mode
				getScreen().getEvidenceTree().updateTree(true);

				return true;
			} else {
				return false;
			}
		}
		return false;
	}

	/**
	 * Changes to MTheory view.
	 * 
	 * @return false if there is no MTheory to show, and true if the mode is
	 *         successfuly changed.
	 */
	public boolean turnToMTheoryMode() {
		if (multiEntityBayesianNetwork != null) {
//			showSSBNGraph = true; 
			this.getMebnEditionPane().getNetworkWindow().changeToMTheoryPane();
			this.getMebnEditionPane().getNetworkWindow().getGraphPane().setGraphDimension(dimensionSSBNGraph);
			this.getMebnEditionPane().getNetworkWindow().getGraphPane().update();
			return true;
		} else {
			return false;
		}
	}

	/*-------------------------------------------------------------------------*/
	/* Get's e Set's */
	/*-------------------------------------------------------------------------*/

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getMultiEntityBayesianNetwork()
	 */
	public MultiEntityBayesianNetwork getMultiEntityBayesianNetwork() {
		return multiEntityBayesianNetwork;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setMultiEntityBayesianNetwork(unbbayes
	 * .prs.mebn.MultiEntityBayesianNetwork)
	 */
	public void setMultiEntityBayesianNetwork(MultiEntityBayesianNetwork multiEntityBayesianNetwork) {
		this.multiEntityBayesianNetwork = multiEntityBayesianNetwork;
		modelController.setModel(multiEntityBayesianNetwork);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getMebnEditionPane()
	 */
	public MEBNEditionPane getMebnEditionPane() {
		return mebnEditionPane;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setMebnEditionPane(unbbayes.gui.mebn.
	 * MEBNEditionPane)
	 */
	public void setMebnEditionPane(MEBNEditionPane mebnEditionPane) {
		this.mebnEditionPane = mebnEditionPane;
	}

	public void setKnowledgeBaseToolBar(JToolBar toolbar) {
		this.getMebnEditionPane().setKnowledgeBaseToolBar(toolbar);
	}

	public void setDefaultKnowledgeBaseToolBar() {
		this.getMebnEditionPane().setDefaultKnowledgeBaseToolBar();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#getSpecificSituationBayesianNetwork()
	 */
	public ProbabilisticNetwork getSpecificSituationBayesianNetwork() {
		IInferenceAlgorithm algorithm = getBNAlgorithm();
		if (algorithm != null) {
			return (ProbabilisticNetwork) algorithm.getNetwork();
		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getSSBN()
	 */
	public SSBN getSSBN() {
		return ssbn;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setSpecificSituationBayesianNetwork(
	 * unbbayes.prs.bn.ProbabilisticNetwork)
	 */
	public void setSpecificSituationBayesianNetwork(ProbabilisticNetwork specificSituationBayesianNetwork) {
		IInferenceAlgorithm algorithm = getBNAlgorithm();
		if (algorithm != null) {
			algorithm.setNetwork(specificSituationBayesianNetwork);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#isShowSSBNGraph()
	 */
	public boolean isShowSSBNGraph() {
		return showSSBNGraph;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setShowSSBNGraph(boolean)
	 */
	public void setShowSSBNGraph(boolean showSSBNGraph) {
		this.showSSBNGraph = showSSBNGraph;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setEditionMode()
	 */
	public void setEditionMode() {
		showSSBNGraph = false;
	}

//	private void printArgumentsOfResidentNode(ResidentNode resident) {
//		Debug.println("Resident: " + resident);
//		for (Argument arg : resident.getArgumentList()) {
//			Debug.println(" [" + arg.getArgNumber() + "]:" + arg.getOVariable());
//		}
//	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#isToLogNodesAndProbabilities()
	 */
	public boolean isToLogNodesAndProbabilities() {
		return toLogNodesAndProbabilities;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setToLogNodesAndProbabilities(boolean)
	 */
	public void setToLogNodesAndProbabilities(boolean toLogNodesAndProbabilities) {
		this.toLogNodesAndProbabilities = toLogNodesAndProbabilities;
	}

	// Methods for backward-compatibilities

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertResidentNode(double,
	 * double)
	 */

	public Node insertResidentNode(double x, double y) throws MFragDoesNotExistException {
		return this.insertDomainResidentNode(x, y);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#insertInputNode(double, double)
	 */
	public Node insertInputNode(double x, double y) throws MFragDoesNotExistException {
		return this.insertGenerativeInputNode(x, y);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#getNetwork()
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getNetwork()
	 */
	public Network getNetwork() {
		return multiEntityBayesianNetwork;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#getGraph()
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getGraph()
	 */
	public Graph getGraph() {
		if (!this.isShowSSBNGraph()) {
			if (multiEntityBayesianNetwork.getCurrentMFrag() != null) {
				return multiEntityBayesianNetwork.getCurrentMFrag();
			} else {
				return multiEntityBayesianNetwork;
			}
		} else {
			return this.getSpecificSituationBayesianNetwork();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#getLogContent()
	 */
	protected String getLogContent() {
		// this method was overwritten in order to retrieve the log content from the
		// SSBN log manager
		try {
			return this.getSSBN().getLogManager().getLog();
		} catch (NullPointerException e) {
			e.printStackTrace();
		}

		return "";
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.NetworkController#unselectAll()
	 */
	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#unselectAll()
	 */
	public void unselectAll() {
		// as you see, it only unselects nodes
		if (multiEntityBayesianNetwork != null) {
			this.unselectNodes();
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getMebnIOExtensionPointID()
	 */
	public String getMebnIOExtensionPointID() {
		return mebnIOExtensionPointID;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setMebnIOExtensionPointID(java.lang.
	 * String)
	 */
	public void setMebnIOExtensionPointID(String mebnIOExtensionPointID) {
		this.mebnIOExtensionPointID = mebnIOExtensionPointID;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getMebnModulePluginID()
	 */
	public String getMebnModulePluginID() {
		return mebnModulePluginID;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setMebnModulePluginID(java.lang.
	 * String)
	 */
	public void setMebnModulePluginID(String mebnModulePluginID) {
		this.mebnModulePluginID = mebnModulePluginID;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setKnowledgeBase(unbbayes.prs.mebn.kb.
	 * KnowledgeBase)
	 */
	public void setKnowledgeBase(KnowledgeBase kb) {
		// the engine first: when it is busy, the knowledge base stays the one it was
		try (EngineLock.Hold hold = modelController.holdForKnowledgeBase()) {
			modelController.setKnowledgeBase(kb);
			this.resetKnowledgeBase();
		}
	}

	public void setKnowledgeBaseTypeName(String type) {
		mebnEditionPane.setKBName(type);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#resetKnowledgeBase()
	 */
	public void resetKnowledgeBase() {
		modelController.resetKnowledgeBase();
	}

	/**
	 * This map is used by {@link IMEBNMediator#getProperty(String)} and
	 * {@link IMEBNMediator#getProperty(String)#setPropertyMap(Map)}
	 * 
	 * @return the propertyMap
	 */
	public Map<String, Object> getPropertyMap() {
		return propertyMap;
	}

	/**
	 * This map is used by {@link IMEBNMediator#getProperty(String)} and
	 * {@link IMEBNMediator#getProperty(String)#setPropertyMap(Map)}
	 * 
	 * @param propertyMap the propertyMap to set
	 */
	public void setPropertyMap(Map<String, Object> propertyMap) {
		this.propertyMap = propertyMap;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getProperty(java.lang.String)
	 */
	public Object getProperty(String key) {
		return this.getPropertyMap().get(key);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#setProperty(java.lang.String,
	 * java.lang.Object)
	 */
	public void setProperty(String key, Object obj) {
		this.getPropertyMap().put(key, obj);
	}

	/**
	 * @return the pluginNodeManager
	 */
	public MEBNPluginNodeManager getPluginNodeManager() {
		return pluginNodeManager;
	}

	/**
	 * @param pluginNodeManager the pluginNodeManager to set
	 */
	public void setPluginNodeManager(MEBNPluginNodeManager pluginNodeManager) {
		this.pluginNodeManager = pluginNodeManager;
	}

	/**
	 * If this is false, {@link #turnToSSBNMode()} will return always false.
	 * 
	 * @return the isToTurnToSSBNMode
	 */
	public boolean isToTurnToSSBNMode() {
		return isToTurnToSSBNMode;
	}

	/**
	 * If this is false, {@link #turnToSSBNMode()} will return always false.
	 * 
	 * @param isToTurnToSSBNMode the isToTurnToSSBNMode to set
	 */
	public void setToTurnToSSBNMode(boolean isToTurnToSSBNMode) {
		this.isToTurnToSSBNMode = isToTurnToSSBNMode;
	}

	/**
	 * @return the ssbnAlgorithm
	 */
	public IInferenceAlgorithm getBNAlgorithm() {
		if (ssbnAlgorithm == null) {
			ssbnAlgorithm = new JunctionTreeAlgorithm();
		}
		return ssbnAlgorithm;
	}

	/**
	 * @param ssbnAlgorithm the ssbnAlgorithm to set
	 */
	public void setBNAlgorithm(IInferenceAlgorithm ssbnAlgorithm) {
		this.ssbnAlgorithm = ssbnAlgorithm;
	}

	/**
	 * @return the isToUseSimpleSoftEvidenceInKB
	 */
	public boolean isToUseSimpleSoftEvidenceInKB() {
		return modelController.isUseSimpleSoftEvidenceInKB();
	}

	/**
	 * @param isToUseSimpleSoftEvidenceInKB the isToUseSimpleSoftEvidenceInKB to set
	 */
	public void setToUseSimpleSoftEvidenceInKB(boolean isToUseSimpleSoftEvidenceInKB) {
		modelController.setUseSimpleSoftEvidenceInKB(isToUseSimpleSoftEvidenceInKB);
	}

	/**
	 * @return the isToIncludeSoftEvidences : set this to true in order to activate
	 *         the simple soft/likelihood evidence feature (the feature to add
	 *         soft/likelihood evidences in a propositional manner from MEBN GUI but
	 *         without using the Finding MFrags).
	 * @see unbbayes.gui.mebn.finding.FindingArgumentPane
	 */
	public boolean isToIncludeSoftEvidences() {
		return isToIncludeSoftEvidences;
	}

	/**
	 * @param isToIncludeSoftEvidences the isToIncludeSoftEvidences to set: set this
	 *                                 to true in order to activate the simple
	 *                                 soft/likelihood evidence feature (the feature
	 *                                 to add soft/likelihood evidences in a
	 *                                 propositional manner from MEBN GUI but
	 *                                 without using the Finding MFrags).
	 * @see unbbayes.gui.mebn.finding.FindingArgumentPane
	 */
	public void setToIncludeSoftEvidences(boolean isToIncludeSoftEvidences) {
		this.isToIncludeSoftEvidences = isToIncludeSoftEvidences;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.controller.mebn.IMEBNMediator#getLPDFrameFactory()
	 */
	public ICPTFrameFactory getLPDFrameFactory() {
		if (lpdFrameFactory == null) {
			lpdFrameFactory = DEFAULT_CPT_FRAME_FACTORY;
		}
		return lpdFrameFactory;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.controller.mebn.IMEBNMediator#setLPDFrameFactory(unbbayes.gui.mebn.
	 * cpt.ICPTFrameFactory)
	 */
	public void setLPDFrameFactory(ICPTFrameFactory lpdFrameFactory) {
		if (this.lpdFrameFactory != lpdFrameFactory) {
			// dispose all the dialogs that are currently open if factory is being changed
			try {
				this.closeAllCPTDialogs();
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		this.lpdFrameFactory = lpdFrameFactory;
	}

	/**
	 * @return If true, {@link #openCPTDialog(ResidentNode)} will always
	 *         re-instantiate a new LPD dialog.
	 */
	public boolean isEnableLPDEditorCache() {
		return enableLPDEditorCache;
	}

	/**
	 * @param enableLPDEditorCache : If true, {@link #openCPTDialog(ResidentNode)}
	 *                             will always re-instantiate a new LPD dialog.
	 */
	public void setEnableLPDEditorCache(boolean enableLPDEditorCache) {
		this.enableLPDEditorCache = enableLPDEditorCache;
	}

	public void addEquivalentResidentNode(IResidentNode resident, IResidentNode alias) {
		resident.addEquivalentNode(alias);
	}

	public void removeEquivalentResidentNode(IResidentNode resident, IResidentNode alias) {
		resident.removeEquivalentNode(alias);
	}

	/**
	 * @return the isPolymorphismEnabled
	 */
	public boolean isPolymorphismEnabled() {
		return modelController.isPolymorphismEnabled();
	}

	/**
	 * @param isPolymorphismEnabled the isPolymorphismEnabled to set
	 */
	public void setPolymorphismEnabled(boolean isPolymorphismEnabled) {
		modelController.setPolymorphismEnabled(isPolymorphismEnabled);
		
		// if polymorphism was activated, 
		// auto populate aliases of nodes with same labels
		if (isPolymorphismEnabled) {
			// iterate on all pairs of resident nodes
			List<ResidentNode> residentNodes = getMultiEntityBayesianNetwork().getDomainResidentNodes();
			for (int i = 0; i < residentNodes.size() - 1; i++) {
				ResidentNode resident1 = residentNodes.get(i);
				// extract name with no parent and namespace
				String name1 = resident1.getName().replaceFirst(resident1.getMFrag().getName() + "\\" + SaverPrOwlIO.SCOPE_SEPARATOR, "");
				for (int j = i + 1; j < residentNodes.size(); j++) {
					ResidentNode resident2 = residentNodes.get(j);
					// extract name with no parent and namespace
					String name2 = resident2.getName().replaceFirst(resident2.getMFrag().getName() + "\\" + SaverPrOwlIO.SCOPE_SEPARATOR, "");
					if (name1.equalsIgnoreCase(name2)) {
						// auto-add alias
						Debug.println(getClass(), "Auto-inserting alias: " + resident1 + " = " + resident2);
						resident1.addEquivalentNode(resident2);
					}
				}
			}
		}
	}
	

	/**
	 * This method will automatically adjust the position of nodes
	 * in all mfrags.
	 * 
	 * @param maxY : maximum position in Y axis. Nodes will be distributed
	 * evenly within this limit. Set to maxY <= 0 to use a default value.
	 */
	public void organizeAllNodes(int maxY) {
		MultiEntityBayesianNetwork mebn = getMultiEntityBayesianNetwork();
		
		if (maxY <= 0) {
			// the default size of Y axis
			maxY = 300;
		}
		
		// distribute OVs, context, input, and resident nodes 
		// equally on Y axis
		int ovY = 0;
		int contextY = (int)(maxY / 3f);
		int inputY = (int)(2f * maxY / 3f);
		int residentY = maxY;
		
		// reuse GUI methods
		MEBNController controller = this;
//		NetworkWindow window = controller.getScreen();
//		window.setVisible(false);
		
		// organize position of nodes in each mfrag
		for (MFrag mfrag : mebn.getMFragList()) {
			// move to canvas of this mfrag
			controller.setCurrentMFrag(mfrag);
			// resize all nodes in current canvas
			controller.getScreen().getGraphPane().resizeAllToFitText();
			// move nodes in mfrag
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				// reset position
				node.setPosition(0, residentY);
				UShape shape = controller.getScreen().getGraphPane().getNodeUShape(node);
				Rectangle bounds = shape.getBounds();
				shape.setBounds((int) node.getPosition().getX(), (int)node.getPosition().getY(), (int)bounds.getWidth(), (int)bounds.getHeight());
				// select the node
				controller.getScreen().getGraphPane().selectNode(node);
			}
			if (!controller.getScreen().getGraphPane().getSelectedShapes().isEmpty()) {
				// automatically distribute on x axis
				controller.getScreen().getGraphPane().redistributeUShapeProbabilisticNode();
				// unselect nodes, so that they are not referenced in next call
				for (UShape shape : controller.getScreen().getGraphPane().getSelectedShapes()) {
					shape.getNode().setSelected(false);
					shape.setState(UShape.STATE_NONE, null);
				}
			}
			for (OrdinaryVariable node : mfrag.getOrdinaryVariableList()) {
				// reset position
				node.setPosition(0, ovY);
				UShape shape = controller.getScreen().getGraphPane().getNodeUShape(node);
				Rectangle bounds = shape.getBounds();
				shape.setBounds((int) node.getPosition().getX(), (int)node.getPosition().getY(), (int)bounds.getWidth(), (int)bounds.getHeight());
				// select the node
				controller.getScreen().getGraphPane().selectNode(node);
			}
			if (!controller.getScreen().getGraphPane().getSelectedShapes().isEmpty()) {
				// automatically distribute on x axis
				controller.getScreen().getGraphPane().redistributeUShapeProbabilisticNode();
				// unselect nodes, so that they are not referenced in next call
				for (UShape shape : controller.getScreen().getGraphPane().getSelectedShapes()) {
					shape.getNode().setSelected(false);
					shape.setState(UShape.STATE_NONE, null);
				}
			}
			for (InputNode node : mfrag.getInputNodeList()) {
				// reset position
				node.setPosition(0, inputY);
				UShape shape = controller.getScreen().getGraphPane().getNodeUShape(node);
				Rectangle bounds = shape.getBounds();
				shape.setBounds((int) node.getPosition().getX(), (int)node.getPosition().getY(), (int)bounds.getWidth(), (int)bounds.getHeight());
				// select the node
				controller.getScreen().getGraphPane().selectNode(node);
			}
			if (!controller.getScreen().getGraphPane().getSelectedShapes().isEmpty()) {
				// automatically distribute on x axis
				controller.getScreen().getGraphPane().redistributeUShapeProbabilisticNode();
				// unselect nodes, so that they are not referenced in next call
				for (UShape shape : controller.getScreen().getGraphPane().getSelectedShapes()) {
					shape.getNode().setSelected(false);
					shape.setState(UShape.STATE_NONE, null);
				}
			}
			for (ContextNode node : mfrag.getContextNodeList()) {
				// reset position
				node.setPosition(0, contextY);
				UShape shape = controller.getScreen().getGraphPane().getNodeUShape(node);
				Rectangle bounds = shape.getBounds();
				shape.setBounds((int) node.getPosition().getX(), (int)node.getPosition().getY(), (int)bounds.getWidth(), (int)bounds.getHeight());
				// select the node
				controller.getScreen().getGraphPane().selectNode(node);
			}
			if (!controller.getScreen().getGraphPane().getSelectedShapes().isEmpty()) {
				// automatically distribute on x axis
				controller.getScreen().getGraphPane().redistributeUShapeProbabilisticNode();
				// unselect nodes, so that they are not referenced in next call
				for (UShape shape : controller.getScreen().getGraphPane().getSelectedShapes()) {
					shape.getNode().setSelected(false);
					shape.setState(UShape.STATE_NONE, null);
				}
			}
		}
		
	}

}
