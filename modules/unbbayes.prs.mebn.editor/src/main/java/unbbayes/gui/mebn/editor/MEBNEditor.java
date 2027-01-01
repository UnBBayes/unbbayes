package unbbayes.gui.mebn.editor;

import unbbayes.prs.mebn.kb.ExplainedProblem;
import unbbayes.controller.mebn.KeptElements;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.NodeNumber;
import java.io.File;
import java.io.IOException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.datatransfer.Transferable;
import java.awt.event.ComponentAdapter;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.beans.PropertyVetoException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.ResourceBundle;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoableEdit;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.NetworkController;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;
import unbbayes.controller.mebn.ModelController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.CanvasZoom;
import unbbayes.draw.UCanvas;
import unbbayes.draw.INodeHolderShape;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.EditorColumns;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.util.Debug;
import unbbayes.gui.OpenedExample;
import unbbayes.gui.PartKeys;
import unbbayes.gui.SidePanel;
import unbbayes.gui.StatusLine;
import unbbayes.gui.TextTabs;
import unbbayes.gui.TitleLine;
import unbbayes.gui.mebn.FormulaQuestion;
import unbbayes.gui.mebn.MEBNGraphPane;
import unbbayes.gui.mebn.TablesLeft;
import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.EditorTool;
import unbbayes.gui.mebn.plugin.InspectorPanel;
import unbbayes.gui.mebn.plugin.ModelNote;
import unbbayes.gui.mebn.plugin.ModelNotes;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.mebn.MEBNStorageImplementorDecorator;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.FindingsCheck;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.util.IBridgeImplementor;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.clipboard.InternalClipboard;
import unbbayes.util.extension.dto.INodeClassDataTransferObject;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The new editor of an MTheory (MEBN 2.0, #2206; the page <code>docs/design/mebn-editor-2.md</code>): a header, a side bar with the
 * model, one MFrag on the canvas, an inspector for what is selected, and a status line. It needs no window of its own;
 * {@link MEBNEditorWindow} puts it in one.
 * <p>
 * The side bar and the canvas show one selection: selecting a node in either selects it in the other, and the inspector
 * says what it is. Use it on the interface thread, like every Swing component.
 * <p>
 * <b>Being built (#2877):</b> what isn't there yet is off or says so.
 */
public class MEBNEditor extends JPanel {

	private static final int LONGEST_LOSS = 8, NAMED_USERS = 5;
	private static final long serialVersionUID = 1L;

	/** How many of the side bar's tabs are the editor's own; the plug-ins' come after them. */
	private static final int OWN_TABS = 4;

	private static final String CANVAS = "canvas", EMPTY = "empty", MODEL = "model", MAP = "map", BELIEFS = "beliefs";

	/** Between a node that is added from the tree and the nodes above it. */
	private static final int NODE_GAP = 40;

	private final Words words;
	private final EditorController controller;
	private final Header header;
	private final TextTabs sideBar;
	private final transient TreeCommands treeCommands = new TreeCommands();
	private final ModelTree tree;
	private final transient Entities entities;
	private final transient NodeEdits nodeEdits;
	private final ModelTree variableTree;
	private final EntityTree entityTree;
	private final transient Evidence evidence;
	private final EvidenceTree evidenceTree;
	private final transient KnowledgeBaseMenu knowledgeBase;
	/** What the inspector shows about the row of the <i>Entities</i> or <i>Evidence</i> tab; null when it is about the canvas's selection. */
	private TabPanel tabPanel;
	private final TitleLine title = new TitleLine();
	/** Puts the nodes in rows; it is at the right of the title. */
	private final JButton arrange;
	private final JPanel arrangePlace = new JPanel(new GridBagLayout());
	private final Canvas canvas;
	private final JScrollPane canvasScroll;
	/** The canvas and the table that is open under it. */
	private final TableDock dock;
	private final JPanel canvasPage = new JPanel(new BorderLayout());
	private final CardLayout cards = new CardLayout();
	private final JPanel centre = new JPanel(cards);
	/** The model, with its canvas or its map, or the answer to a question. */
	private final CardLayout viewCards = new CardLayout();
	private final JPanel view = new JPanel(viewCards);
	private final SidePanel inspector = new SidePanel();
	private final EditorColumns columns;
	/** The node whose observation was asked for in the <i>Beliefs</i> view, so that the question is offered again after it. */
	private transient ResidentNode toAskAgain;
	/** The node whose uncertain evidence stopped a question and was then shown: a change to it offers the question again. */
	private transient ResidentNode changeAsksAgain;
	private final StatusLine status = new StatusLine() {

		private static final long serialVersionUID = 1L;

		/** The method with an offer calls the one without. */
		private boolean offering;

		@Override
		public void setText(String message) {
			if (offering) {
				super.setText(message);
			} else {
				setText(message, null, null);
			}
		}

		/** While a question runs and its panel is closed, <i>Show</i> is the way back to it, so it stays beside every message. */
		@Override
		public void setText(String message, String label, Runnable offer) {
			boolean away = run != null && !asking;
			offering = true;
			try {
				super.setText(message, away ? words.get("show") : label, away ? MEBNEditor.this::openAsk : offer);
			} finally {
				offering = false;
			}
		}
	};
	private final MapView map;
	/** Whether the inspector was open when the map came; it has room for more without it. */
	private boolean openBeforeMap;
	/** Whether nodes were moved apart in an MFrag that was first selected on the map. */
	private boolean movedBehindMap;
	private final ClassicViews classic;
	/** Asks a question that a yes or a no answers. */
	/** Answers the questions before something is lost; null asks the user. */
	private Predicate<String> confirm;
	/** Shows a dialog of a load until it is closed. */
	private transient Consumer<LoadDialog> showDialog = dialog -> dialog.setVisible(true);
	/** Shows what went wrong. */
	private Consumer<String> warn = text -> JOptionPane.showMessageDialog(this, Look.plain(text), null, JOptionPane.WARNING_MESSAGE);
	/** Asks what to do with a node's table, which has text that isn't in the model; the second text says why it can't be applied, or is null. */
	private transient BiFunction<String, String, TableDock.Typed> askAboutTable = (node, problem) -> askAboutTable(node, problem, true);
	/** The same before a question to the model, which needs the text or no question. */
	private transient Function<String, TableDock.Typed> askToApply = node -> askAboutTable(node, null, false);
	private boolean closed;
	/** The whole editor without the plug-ins' tabs above it. */
	private final JPanel page = new JPanel(new BorderLayout());
	/** The lines about plug-ins that work only in the classic editor. */
	private final JPanel notices = new JPanel();
	/** Where a plug-in's note goes; empty most of the time. */
	private final JPanel notePlace = new JPanel(new BorderLayout());
	private final JPanel toolsAndNote = new JPanel(new BorderLayout());
	/** What takes the canvas's place in a model without an MFrag. */
	private final EmptyModelPage emptyPage;
	private final JPanel toolPlace = new JPanel(new BorderLayout());
	private final transient Runnable openClassic;
	private final transient Supplier<EditorPlugins> loadPlugins;
	/** The plug-ins' tabs that were of use for the model when they were last made. */
	private transient List<EditorPlugins.Added<EditorPanel>> shownTabs;
	private final transient UnBBayesPluginContextHolder installed;
	/** Held here because the holder of the plug-ins has only a weak reference to it, so that a closed editor can be freed. */
	private final transient UnBBayesPluginContextHolder.OnReloadActionListener reloaded = e -> onInterfaceThread(this::showPlugins);
	private final transient PluginContext context;
	private transient EditorPlugins plugins;
	/** The tabs above the editor; null while no plug-in adds one. */
	private TextTabs topTabs;
	private final List<PluginPage> pluginPages = new ArrayList<PluginPage>();
	private InsertToolBar tools;
	/** The node whose panel comes from a plug-in, and that panel; null when the inspector shows something else. */
	private transient Node pluginNode;
	private InspectorContent pluginContent;
	private JComponent shownContent;
	/** The <i>Ask a question</i> panel, which keeps what was chosen; null until it is opened first. */
	private QueryPanel queryPanel;
	/** Whether that panel has the inspector's place, and whether the inspector was open before. */
	/** Whether the status line has said that the example comes with evidence. */
	private boolean saidExample;
	private boolean asking, openBeforeAsking;
	/**
	 * The node that the <i>Ask</i> panel has opened the table of, until {@link #inspect} hears that it is selected, which is after the
	 * click: the question isn't about that node. Else null.
	 */
	private ResidentNode openedFromAsk;
	/** The question that is being answered; null for none. The model must stay as it is until the engine ends. */
	private transient QueryRun run;
	/** Moves the panel's seconds on. */
	private final transient Timer seconds = new Timer(250, e -> queryPanel.showSeconds(run.getSeconds()));
	private transient LongSupplier clock = () -> System.nanoTime() / 1000000;
	/** What the other windows call this model; null for its name. */
	private String fileName;
	/** Puts the window with an answer in the main window; null if there is nowhere to put it. */
	private transient Consumer<NetworkWindow> openAnswer;
	/** The view with the last answer. */
	private final BeliefsView beliefs;
	/** What the last question was about, to ask it again. */
	private transient ResidentNode askedNode;
	private List<String> askedNames = Collections.emptyList();
	/** Whether the question being started is asked again at once, so that what the user added to its answer is kept. */
	private boolean keepsAdded;
	/** The question of the answer in <i>Beliefs</i>; it isn't the last one started after a question that gave no answer. */
	private transient ResidentNode answeredNode;
	private transient List<String> answeredNames;
	/** Whether the model or its evidence has changed since the answer. */
	private boolean beliefsStale;
	/** What the canvas and the inspector show, to see what changed. */
	private MFrag shownMFrag;
	private Object shownSelection;

	/**
	 * @param openExample shows the examples; null if there is nothing that can
	 * @param openClassic opens the model in the classic editor instead of this one; null if there is nothing that can
	 */
	public MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Runnable openClassic) {
		this(model, openExample, openClassic, new Words(), UnBBayesPluginContextHolder.newInstance(),
				ResourceController.newInstance().getDefaultLocale());
	}

	/** An editor in one language, for tests and pictures. */
	MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Locale locale) {
		this(model, openExample, null, locale, UnBBayesPluginContextHolder.newInstance());
	}

	/** An editor with its own plug-ins, for tests and pictures. */
	MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Runnable openClassic, Locale locale,
			UnBBayesPluginContextHolder installed) {
		this(model, openExample, openClassic, new Words(locale), installed, locale);
	}

	private MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Runnable openClassic, Words words,
			UnBBayesPluginContextHolder installed, Locale locale) {
		super(new BorderLayout());
		this.openClassic = openClassic;
		this.installed = installed;
		loadPlugins = () -> EditorPlugins.load(installed, locale);
		this.words = words;
		setName("mebnEditor");
		if (model.getCurrentMFrag() == null && !model.getDomainMFragList().isEmpty()) {
			model.setCurrentMFrag(model.getDomainMFragList().get(0));
		}
		controller = new EditorController(model, this::selectionChanged);
		context = new PluginContext(controller, words, new PluginHost());
		header = new Header(words);

		classic = new ClassicViews(controller.getModelController(), () -> SwingUtilities.getWindowAncestor(this));
		map = new MapView(model.getDomainMFragList(), words, new MapCommands());

		tree = new ModelTree(words, treeCommands);
		variableTree = new VariableTree(words, treeCommands);
		entities = new Entities(controller.getModelController(), words);
		nodeEdits = new NodeEdits(controller.getModelController(), entities, words);
		entityTree = new EntityTree(words, entities, new EntityCommands());
		evidence = new Evidence(controller.getModelController(), entities, words);
		evidenceTree = new EvidenceTree(words, evidence, evidenceCommands);
		knowledgeBase = new KnowledgeBaseMenu(words, controller.getModelController(), entities, evidence, this, new KnowledgeBaseHost());
		sideBar = new TextTabs(words.get("sideBar"));
		addTab("tabModel", tree);
		addTab("tabVariables", variableTree);
		addTab("tabEntities", entityTree);
		addTab("tabEvidence", evidenceTree);
		sideBar.setToolTipTextAt(sideBar.getTabCount() - 1, words.get("findingHint"));

		JViewport viewport = new JViewport();
		canvas = new Canvas(controller, viewport);
		canvas.setName("mfragCanvas");
		canvasScroll = new JScrollPane();
		canvasScroll.setViewport(viewport);
		canvasScroll.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				canvas.sized();
			}
		});
		viewport.addComponentListener(new ComponentAdapter() { // also when only a scroll bar comes
			@Override
			public void componentResized(ComponentEvent e) {
				showNodeOfTable();
			}
		});
		canvas.setTransferHandler(new Drops());
		JPanel above = new JPanel(new BorderLayout());
		above.setOpaque(false);
		notePlace.setOpaque(false);
		toolsAndNote.setOpaque(false);
		toolsAndNote.add(toolPlace, BorderLayout.NORTH);
		above.add(toolsAndNote, BorderLayout.NORTH);
		above.add(title, BorderLayout.CENTER);
		arrange = Look.button("arrange", words.get("arrange"), null);
		arrange.setToolTipText(words.get("arrangeHint"));
		Pause.stays(arrange); // setEditingPaused turns it off
		arrange.addActionListener(e -> canvas.arrange());
		arrangePlace.setOpaque(false);
		arrangePlace.add(arrange); // a grid bag centres it in the title's height
		above.add(arrangePlace, BorderLayout.EAST);
		canvasPage.add(above, BorderLayout.NORTH);
		dock = new TableDock(new CanvasCorner(canvasScroll, canvas, words), words, new TableHost());
		controller.beforeDeleting(this::closeTableOf);
		canvasPage.add(dock, BorderLayout.CENTER);
		centre.add(canvasPage, CANVAS);
		emptyPage = new EmptyModelPage(words, this::addMFrag, openExample);
		centre.add(emptyPage, EMPTY);
		centre.add(map, MAP);

		inspector.setName("inspector");
		status.setName("statusLine");
		columns = new EditorColumns(sideBar, centre, inspector);
		JPanel top = new JPanel(new BorderLayout());
		top.add(header, BorderLayout.NORTH);
		notices.setLayout(new BoxLayout(notices, BoxLayout.Y_AXIS));
		top.add(notices, BorderLayout.CENTER);
		page.add(top, BorderLayout.NORTH);
		view.add(columns, MODEL); // the canvas and the map
		beliefs = new BeliefsView(words, locale, new BeliefsHost());
		view.add(beliefs, BELIEFS);
		page.add(view, BorderLayout.CENTER);
		header.views.addChangeListener(e -> showView());
		for (UCanvas shown : new UCanvas[] { canvas, map.getCanvas(), map.getFullCanvas(), beliefs.getCanvas() }) {
			shown.addPropertyChangeListener(UCanvas.ZOOM_PROPERTY, e -> sayZoom());
		}
		header.ask.addActionListener(e -> openAsk());
		header.more.addActionListener(e -> moreMenu().show(header.more, 0, header.more.getHeight()));
		addHierarchyListener(e -> sayExampleHasEvidence()); // Core says which example it is after the editor is made
		addHierarchyListener(e -> offerExampleQuestion());
		header.knowledgeBase.addActionListener(
				e -> knowledgeBaseMenu().show(header.knowledgeBase, 0, header.knowledgeBase.getHeight()));
		page.add(status, BorderLayout.SOUTH);
		add(page, BorderLayout.CENTER);
		header.list.addActionListener(e -> {
			if (showsBeliefs()) {
				beliefs.openList(header.list.isSelected());
			} else {
				openList(header.list.isSelected());
			}
		});
		header.details.addActionListener(e -> {
			if (showsBeliefs()) {
				beliefs.openPanel(header.details.isSelected());
			} else {
				openInspector(header.details.isSelected());
			}
		});
		columns.addChangeListener(e -> showColumnButtons());
		sideBar.addChangeListener(e -> followTab());
		backToSelectWithEsc();
		inspectWithEnter();
		askWithEnter();
		inspector.addCloseListener(e -> leaveAsk(true));
		moveWithArrows();
		List<JComponent> parts = new ArrayList<JComponent>(Arrays.asList(header, sideBar, toolPlace, canvasScroll, dock.getPlace(), map, inspector));
		parts.addAll(Arrays.asList(beliefs.parts())); // those of the view that doesn't show are skipped
		PartKeys.install(this, parts.toArray(new JComponent[0]));
		status.setText(words.get("ready"));
		showPlugins();
		tellNodes(context);
		applyTheme();
		modelChanged();
		installed.addWeakListener(reloaded);
	}

	private static void onInterfaceThread(Runnable action) {
		if (SwingUtilities.isEventDispatchThread()) {
			action.run();
		} else {
			SwingUtilities.invokeLater(action);
		}
	}

	private void addTab(String key, JPanel content) {
		sideBar.addTab(words.get(key), content);
		sideBar.setNameAt(sideBar.getTabCount() - 1, key);
	}

	/** @return the model it edits */
	public MultiEntityBayesianNetwork getModel() {
		return controller.getModel();
	}

	/** Says in the status line that the model was read from a file, unless it says that nodes moved: the title has the file's name. */
	void sayOpened(String fileName) {
		if (!status.getText().startsWith(words.get("nodesMovedApart"))) {
			status.setText(words.get("opened", fileName, mfragCount()));
		}
	}

	/**
	 * Gives a model that was just read the knowledge base that a plug-in opens it with (#4794); else MEBN's own stays. Only
	 * then: what the user chooses in the options afterwards stays.
	 */
	void useKnowledgeBaseOfModel() {
		ModelController model = controller.getModelController();
		boolean failed = false;
		for (EditorPlugins.Added<KnowledgeBaseSection> section : plugins.knowledgeBaseSections) {
			KnowledgeBase before = model.getKnowledgeBaseInUse();
			try {
				KnowledgeBase own = section.code.getKnowledgeBaseFor(getModel());
				if (own != null) {
					try (EngineLock.Hold hold = model.holdForKnowledgeBase()) {
						model.setKnowledgeBase(own);
						AsOpened had = AsOpened.of(getModel());
						model.resetKnowledgeBase(); // fills it
						knowledgeBase.cameWithModel(had);
					}
					readModel();
					context.tell(EditorContextListener::modelChanged);
					return;
				}
			} catch (Exception | LinkageError e) {
				e.printStackTrace();
				model.setKnowledgeBase(before); // it couldn't be filled
				failed = true;
			}
		}
		if (failed) { // and no other plug-in gave one
			openingNotes.add(new ModelNote(words.get("baseNotUsedHeading"), words.get("baseNotUsedWhy")).asWarning());
			status.setText(words.get("baseNotUsed"));
		}
	}

	/** @return whether a note says that something of the file that was read is missing (#2223) */
	boolean hasMissingParts() {
		return modelNotes().stream().anyMatch(ModelNote::isMissing);
	}

	/** Shows the model's page when there are notes about the model: a model that was just read may have some (#4794). */
	void showModelNotes(String fileName) {
		if (!modelNotes().isEmpty()) {
			open(getModel());
			if (modelNotes().stream().anyMatch(ModelNote::isWarning)) {
				toSayOpenedInPart = fileName;
				if (columns.getWidth() > 0) {
					sayOpenedInPart();
				}
			}
		}
	}

	/** The file to say was opened in part, once it is known whether the window is so narrow that the panel is folded. */
	private String toSayOpenedInPart;

	@Override
	public void doLayout() {
		super.doLayout();
		if (toSayOpenedInPart != null && getWidth() > 0) {
			SwingUtilities.invokeLater(this::sayOpenedInPart);
		}
	}

	/** A folded panel hides the notes, and the editor doesn't open it over the canvas by itself. */
	private void sayOpenedInPart() {
		columns.validate(); // it folds while it is laid out
		if (toSayOpenedInPart != null && columns.isPanelFolded()) {
			status.setText(words.get("openedInPart", toSayOpenedInPart));
		}
		toSayOpenedInPart = null;
	}

	private String mfragCount() {
		int mfrags = getModel().getDomainMFragList().size();
		return mfrags == 0 ? words.get("mfragsNone") : words.count("mfrags", mfrags);
	}

	void addMFrag() {
		if (waits()) {
			return;
		}
		boolean forGood = controller.isEditedForGood();
		KeptModel before = KeptModel.of(controller.getModel());
		controller.insertDomainMFrag();
		controller.keepSteps(forGood); // a step takes it back
		KeptModel after = before.again();
		MFrag added = controller.getCurrentMFrag();
		String said = words.get("mfragAdded", added.getName());
		mfragStep(added, words.get("stepNewMFrag", added.getName()), said, before, after);
		modelChanged();
		status.setText(said);
		tree.getTree().requestFocusInWindow(); // the button that was pressed is gone
	}

	/** Deletes an MFrag with its nodes: a step of <i>Undo</i>, but for one that holds a plug-in's node. */
	private void deleteMFrag(MFrag mfrag) {
		List<Node> nodes = new ArrayList<>(mfrag.getNodes());
		Object plugin = nodes.stream().filter(one -> one instanceof IPluginNode).findFirst().orElse(null);
		String lost = lossOf(nodes, false);
		String formulas = FormulaQuestion.about(Collections.singleton(mfrag));
		if (formulas != null && plugin == null) {
			formulas = withUndo(formulas);
		}
		// with formulas, their part ends the question, and says that Undo brings everything back
		String end = plugin != null ? "\n" + words.get("cantUndoPlugin", Part.label((Node) plugin, words))
				: formulas == null ? "\n" + words.get("undoBringsBack") : "";
		if (!nodes.isEmpty() && !confirmed(words.get("deleteMFrag", mfrag.getName()) + (lost == null ? "" : "\n" + lost) + end
				+ (formulas == null ? "" : "\n\n" + formulas))) {
			return;
		}
		if (dock.hasTyped() && nodes.stream().anyMatch(one -> one == dock.getTable().getNode())) {
			dock.getTable().keep(); // so that Undo has what was typed
		}
		String said = withObservations(words.get("deleted", mfrag.getName()), observationsOf(nodes));
		boolean forGood = controller.isEditedForGood();
		KeptModel before = plugin == null ? KeptModel.of(controller.getModel()) : null;
		controller.deleteMFrag(mfrag);
		if (before != null) {
			controller.keepSteps(forGood);
			mfragStep(mfrag, words.get("stepDeletion", mfrag.getName()), said, before, before.again());
		}
		canvas.quietly(canvas::resetGraph);
		if (before != null) {
			canvas.offerUndo(said);
		} else {
			status.setText(said);
		}
	}

	/**
	 * The step that adds or deletes an MFrag (#5031). It shows the MFrag where the model has it, and another one where it has
	 * not.
	 *
	 * @param before the model before the change
	 * @param after  the model after it
	 */
	private void mfragStep(MFrag mfrag, String name, String said, KeptModel before, KeptModel after) {
		canvas.addStep(new ChangeStep(name, said, mfrag, () -> restoreMFrag(mfrag, before), () -> restoreMFrag(mfrag, after),
				(step, undone) -> {
					header.views.setSelectedIndex(0);
					MultiEntityBayesianNetwork model = controller.getModel();
					List<MFrag> mfrags = model.getDomainMFragList();
					canvas.quietly(() -> {
						if (mfrags.contains(mfrag)) {
							open(mfrag);
						} else if (!mfrags.contains(model.getCurrentMFrag())) {
							model.setCurrentMFrag(mfrags.isEmpty() ? null : mfrags.get(0));
						}
						canvas.resetGraph();
					});
					controller.editedByStep();
					if (undone) {
						status.setText(words.get("undone", step.getWholeName()));
					} else {
						canvas.offerUndo(step.getSaid());
					}
				}));
		controller.editedByStep();
	}

	private void restoreMFrag(MFrag mfrag, KeptModel state) {
		keepTyped(mfrag.getNodes());
		canvas.quietly(controller::unselectAll);
		restore(state::restore);
	}

	/** Shows an element the user selected in the side bar: the model, an MFrag, or a node in its MFrag. */
	private void open(Object element) {
		if (element instanceof MFrag) {
			showMFrag((MFrag) element);
		} else if (element instanceof Node) {
			MFrag home = mfragOf((Node) element);
			if (home != null) {
				if (home != controller.getCurrentMFrag()) {
					showMFrag(home);
				}
				selectOnCanvas((Node) element);
			}
		} else {
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
			controller.selectModel();
		}
	}

	/** Shows the buttons of what no longer fits beside the canvas or the map. */
	private void showColumnButtons() {
		boolean answer = showsBeliefs() && beliefs.getAnswer() != null;
		boolean model = !showsBeliefs();
		EditorColumns shown = answer ? beliefs.columns() : columns;
		header.showList((model || answer) && shown.isListFolded(), shown.isListOpen());
		header.showDetails((answer || model && controller.getCurrentMFrag() != null) && shown.isPanelFolded(), shown.isPanelOpen());
		// The columns fold in the middle of a layout, when the header has had its turn. Asked of the whole page: what holds the
		// header waits for a layout already, so a request of the header's would stop there.
		SwingUtilities.invokeLater(page::revalidate);
	}

	/** The focus goes into the side bar, so that Esc closes it and goes back to the button. */
	private void openList(boolean open) {
		columns.setListOpen(open);
		if (open) {
			focus(PartKeys.firstControl(sideBar));
		}
	}

	/** The focus goes into the inspector, so that Esc closes it and goes back to where the focus was. */
	private void openInspector(boolean open) {
		columns.setPanelOpen(open);
		if (open) {
			Component control = shownContent == null ? null : PartKeys.firstControl(shownContent);
			focus(control != null ? control : PartKeys.firstControl(inspector)); // then its close button
		}
	}

	/** What asks for the focus last; the tests' windows can't take it. */
	private Component focusAskedFor;

	private void focus(Component control) {
		focusAskedFor = control;
		if (control != null) {
			control.requestFocusInWindow();
		}
	}

	/** <b>Enter</b> on a node opens the inspector, also in a narrow window, and goes into it. */
	private void inspectWithEnter() {
		canvas.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "inspect");
		canvas.getActionMap().put("inspect", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return !controller.getSelectedNodes().isEmpty();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				openInspector(true);
			}
		});
	}

	/** The arrow keys go from node to node, so that the canvas works without a mouse. */
	private void moveWithArrows() {
		int[] keys = {KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN};
		int[][] ways = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
		for (int i = 0; i < keys.length; i++) {
			int[] way = ways[i];
			canvas.getInputMap().put(KeyStroke.getKeyStroke(keys[i], 0), "node" + i);
			canvas.getActionMap().put("node" + i, new AbstractAction() {

				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					Node next = canvas.nodeTowards(way[0], way[1]);
					if (next != null) {
						selectOnCanvas(next);
					}
				}
			});
		}
	}

	private void showView() {
		viewCards.show(view, showsBeliefs() ? BELIEFS : MODEL);
		if (showsBeliefs()) {
			if (beliefs.getAnswer() == null) {
				say(words.get("ready")); // not what the map said
			}
			sayBeliefs();
			showColumnButtons();
			sayZoom();
			return;
		}
		showCentre();
		if (isMap()) {
			map.open(getModel().getDomainMFragList());
			markOnMap();
			openBeforeMap |= columns.isPanelOpen(); // still true after the map, the answer and the map again
			columns.setPanelOpen(false); // what is selected, or Enter in the side bar, opens it again
			sayMap();
		} else {
			if (openBeforeMap && controller.getCurrentMFrag() != null) {
				columns.setPanelOpen(true);
			}
			openBeforeMap = false;
			say(words.get(movedBehindMap ? "nodesMovedApart" : "ready"));
			movedBehindMap = false;
		}
		showColumnButtons();
	}

	/** @return the canvas that is shown, or null on the page of an empty model */
	UCanvas getZoomCanvas() {
		if (showsBeliefs()) {
			return beliefs.getCanvas();
		}
		if (controller.getCurrentMFrag() == null) {
			return null;
		}
		return isMap() ? map.shownCanvas() : canvas;
	}

	/** The zoom of the shown canvas, on the right of the status line. */
	private void sayZoom() {
		UCanvas shown = getZoomCanvas();
		status.setValue(shown == null ? null : CanvasZoom.format(shown.getZoom()));
	}

	private boolean isMap() {
		return header.views.getSelectedIndex() == 1;
	}

	/** Shows the canvas or the map; an empty model has one page for both. */
	private void showCentre() {
		boolean empty = controller.getCurrentMFrag() == null;
		if (empty) {
			emptyPage.add(notePlace, BorderLayout.NORTH); // takes it from the canvas's page
		} else {
			toolsAndNote.add(notePlace, BorderLayout.CENTER);
		}
		cards.show(centre, empty ? EMPTY : isMap() ? MAP : CANVAS);
		sayZoom();
	}

	/** The map marks the MFrag that is selected, or the one with the selected nodes. */
	private void markOnMap() {
		Object selection = controller.getSelection();
		map.select(selection == getModel() ? null : controller.getCurrentMFrag());
	}

	private void sayMap() {
		if (map.isFull() && controller.getCurrentMFrag() != null) {
			say(map.inPrint());
			return;
		}
		int residents = getModel().getDomainMFragList().stream().mapToInt(mfrag -> mfrag.getResidentNodeList().size()).sum();
		int hidden = map.hiddenCount();
		say(controller.getCurrentMFrag() == null ? words.get("ready")
				: words.get("mapStatus", hidden == 0 ? mfragCount() : mfragCount() + " (" + words.count("mapHidden", hidden) + ")",
						words.count("mapResidents", residents)));
	}

	/** Not while a question is being answered: then the status line says how far it is. */
	private void say(String text) {
		if (!isPaused()) {
			status.setText(text);
		}
	}

	/** What the map asks for. */
	private class MapCommands implements MapView.Commands {

		@Override
		public void hiddenChanged() {
			if (isMap()) {
				sayMap();
			}
		}

		@Override
		public void select(MFrag mfrag) {
			canvas.quietly(() -> MEBNEditor.this.open(mfrag));
		}

		@Override
		public void open(MFrag mfrag) {
			select(mfrag);
			header.views.setSelectedIndex(0);
			canvas.requestFocusInWindow();
		}

		@Override
		public void open(MFrag mfrag, Node node) {
			open(mfrag);
			canvas.quietly(() -> selectOnCanvas(node));
		}

		@Override
		public void placed(FrameStep step) {
			// only the layout changes: no number can differ, so neither the answer nor the plug-ins are told
			Runnable show = () -> {
				if (isMap()) {
					map.read(getModel().getDomainMFragList());
					markOnMap();
					sayMap(); // also after Undo and Redo: a moved frame changes how large the names are in print
				}
			};
			if (context.isEditingPaused()) {
				step.takeBack();
				show.run();
				status.setText(words.get("editingPaused"));
				return;
			}
			step.setThen(show);
			canvas.addStep(step);
			sayMap();
			if (step.isArrange()) {
				canvas.offerUndo(words.get("framesArranged") + " " + map.inPrint()); // whether it made the names larger
			}
		}

		@Override
		public void kindChanged() {
			markOnMap();
			sayZoom();
			sayMap();
		}

		@Override
		public void savePicture() {
			MEBNEditor.this.savePicture();
		}
	}

	/** Saves the whole map, or all the nodes of the open MFrag. */
	private void savePicture() {
		if (isMap()) {
			beliefs.getFiles().savePicture(map.picture(), getModel().getName());
		} else {
			beliefs.getFiles().savePicture(AnswerFiles.pictureOf(canvas, UIScale.scale(24)), controller.getCurrentMFrag().getName());
		}
	}

	private boolean showsBeliefs() {
		return header.views.getSelectedIndex() == 2;
	}

	/** @return the header's <i>More</i> menu */
	JPopupMenu moreMenu() {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("moreMenu");
		if (showsBeliefs()) {
			boolean here = beliefs.getAnswer() != null; // and not in a window of its own
			item(menu, "savePicture", beliefs::savePicture).setEnabled(here);
			item(menu, "print", beliefs::print).setEnabled(here);
			JMenuItem log = item(menu, "showLog", beliefs::showLog);
			if (beliefs.log().isEmpty()) {
				log.setEnabled(false);
				log.setToolTipText(words.get("noLog"));
			}
		} else {
			item(menu, "savePicture", this::savePicture)
					.setEnabled(controller.getCurrentMFrag() != null && (isMap() ? map.hasPicture() : canvas.getContentBounds() != null));
		}
		JMenuItem options = item(menu, "options", this::showOptions);
		if (isPaused()) {
			options.setEnabled(false);
			options.setToolTipText(words.get("whenReady"));
		}
		return menu;
	}

	private JMenuItem item(JPopupMenu menu, String key, Runnable action) {
		JMenuItem item = new JMenuItem(words.get(key));
		item.setName(key);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	private void showOptions() {
		showOptions(null);
	}

	/** @param field the name of a field of the knowledge base's settings to go to, or null */
	private void showOptions(String field) {
		if (waits()) {
			return;
		}
		try {
			OptionsWindow window = classic.options(words, plugins);
			if (field != null) {
				window.goTo(field);
			}
			window.setVisible(true);
			readModel(); // another knowledge base may have been chosen
			context.tell(EditorContextListener::modelChanged); // a plug-in's settings may change what its tabs show
			controller.getModelController().setPolymorphismEnabled(classic.allowsAliases());
			if (parts != null) {
				parts.refresh(); // aliases may be allowed now, or no longer
			}
			forgetFailedAnswer(); // or another algorithm
			if (tabPanel != null) {
				tabPanel.refresh(); // uncertain evidence may be allowed now, or no longer
			}
		} catch (EngineBusyException e) {
			status.setText(e.getMessage()); // it says what is using the engine
		}
	}

	/** Asks before something is deleted. */
	private boolean confirmed(String question) {
		return confirm == null ? askUser(question, words.get("menuDelete")) : confirm.test(question);
	}

	private boolean askUser(String question, String action) {
		JOptionPane pane = question(question, action);
		JDialog dialog = pane.createDialog(this, action);
		dialog.setName("deleteQuestion");
		dialog.setVisible(true); // until it is answered
		dialog.dispose();
		return action.equals(pane.getValue()); // Esc and the close button are a no
	}

	/**
	 * @param question a line for each paragraph
	 * @return the question before something is lost for good. <i>Cancel</i> has the focus, so that Enter does nothing.
	 */
	JOptionPane question(String question, String action) {
		String cancel = words.get("cancel");
		JComponent message = Look.plain(question);
		if (question.indexOf('\n') >= 0) { // a label shows one line
			message = new JPanel(new GridLayout(0, 1));
			for (String line : question.split("\n")) {
				message.add(Look.plain(line));
			}
		}
		return new JOptionPane(message, JOptionPane.QUESTION_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null,
				new Object[] {action, cancel}, cancel);
	}

	private boolean askUser(Ask ask) {
		JOptionPane pane = question(ask);
		JDialog dialog = pane.createDialog(this, ask.goOn);
		dialog.setName("nodeQuestion");
		dialog.setVisible(true); // until it is answered
		dialog.dispose();
		return ask.goOn.equals(pane.getValue()); // Esc and the close button keep everything
	}

	/** @return the question before something goes away that <i>Undo</i> can bring back: the title and the last line are bold, and long lines wrap */
	JOptionPane question(Ask ask) {
		JPanel message = PartPanel.column();
		String[] lines = ask.text.split("\n");
		for (int i = 0; i < lines.length; i++) {
			JTextArea line = Look.wrapped(lines[i]);
			Look.theme(line, i == 0 || i == lines.length - 1 ? Font.BOLD : Font.PLAIN, i == 0 ? 1 : 0, false);
			int wide = Math.min(UIScale.scale(460), line.getFontMetrics(line.getFont()).stringWidth(lines[i]) + UIScale.scale(4));
			line.setSize(wide, Short.MAX_VALUE); // so that its height is known
			line.setPreferredSize(new Dimension(wide, line.getPreferredSize().height));
			line.setMaximumSize(line.getPreferredSize());
			PartPanel.addTo(message, i == 0 ? 0 : 8, line);
		}
		message.getAccessibleContext().setAccessibleName(ask.text.replace('\n', ' '));
		return new JOptionPane(message, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null, new Object[] {ask.goOn, ask.keep}, ask.keep);
	}

	/** Draws the MFrag again and leaves the selection and the focus as they are. */
	private void redraw() {
		Object selection = controller.getSelection();
		List<Node> several = new ArrayList<Node>(controller.getSelectedNodes());
		canvas.quietly(() -> {
			canvas.update();
			if (several.size() > 1) {
				selectOnCanvas(several);
			} else if (selection instanceof Node) {
				selectOnCanvas((Node) selection);
			} else {
				canvas.setShapeStateAll(UShape.STATE_NONE, null);
				if (selection instanceof MFrag) {
					controller.unselectAll();
				} else {
					controller.selectModel();
				}
			}
		});
	}

	/** What the side bar's tree asks for. */
	private class TreeCommands implements ModelTree.Commands {

		@Override
		public void open(Object element) {
			canvas.quietly(() -> MEBNEditor.this.open(element));
		}

		@Override
		public void inspect() {
			if (controller.getCurrentMFrag() != null) { // an empty model has nothing to say
				openInspector(true);
			}
		}

		@Override
		public void addMFrag() {
			MEBNEditor.this.addMFrag();
		}

		/** The node goes below the others, where it hides none. */
		@Override
		public void addNode(Part kind, MFrag mfrag) {
			if (waits()) {
				return;
			}
			canvas.quietly(() -> {
				if (mfrag != controller.getCurrentMFrag()) {
					showMFrag(mfrag);
				}
				double x = Double.MAX_VALUE, y = 0;
				for (Node node : mfrag.getNodes()) {
					x = Math.min(x, node.getPosition().getX());
					y = Math.max(y, node.getPosition().getY() + node.getHeight());
				}
				x = mfrag.getNodes().isEmpty() ? NODE_GAP : x;
				Node added;
				try {
					added = insert(kind, x, y + NODE_GAP);
				} catch (MFragDoesNotExistException e) {
					throw new IllegalStateException(e); // it was just made the current one
				}
				canvas.update();
				selectOnCanvas(added);
				sayAdded(kind, added);
			});
		}

		/** An MFrag that has nodes asks first: deleting it can't be undone, and it can hold hours of work. */
		@Override
		public void delete(Object element) {
			if (waits()) {
				return;
			}
			if (element instanceof MFrag) {
				MFrag mfrag = (MFrag) element;
				deleteMFrag(mfrag);
			} else {
				Node node = (Node) element;
				String question = deletionQuestion(words.get("deleteNodeQuestion", Part.label(node, words)),
						Collections.singleton(node), false);
				if (question != null && !confirmed(question)) {
					return;
				}
				String name = Part.label(node, words);
				String said = withObservations(words.get("deleted", name), observationsOf(Collections.singleton(node)));
				canvas.quietly(() -> {
					MEBNEditor.this.open(node);
					remove(Collections.singletonList(node), words.get("stepDeletion", shortName(node)), said);
				});
			}
		}

		@Override
		public String rename(Object element, String name) {
			if (isPaused()) {
				return words.get("editingPaused");
			}
			String problem = Names.problem(name, words);
			if (problem != null) {
				return problem;
			}
			flushDescription();
			String before = RenameField.nameOf(element);
			Map<ResidentNode, String> tablesBefore = scripts();
			String textBefore = element instanceof Node ? ((Node) element).getDescription() : null;
			Renamed renamed = renameTo(element, name, true);
			if (renamed.problem != null) {
				return renamed.problem;
			}
			String after = RenameField.nameOf(element);
			String said = words.get("renamed", before, after)
					+ (renamed.tables == 0 ? "" : " " + words.count("tablesChanged", renamed.tables));
			if (after.equals(before)) {
				status.setText(said);
				return null;
			}
			if (!after.equals(name) && controller.getModelController().isPolymorphismEnabled()) {
				canvas.forgetSteps(); // the name was taken, so the node is an alias of that one now, which no step takes back
				status.setText(said);
				return null;
			}
			Map<ResidentNode, String> tablesAfter = scripts();
			String textAfter = element instanceof Node ? ((Node) element).getDescription() : null;
			canvas.addStep(new ChangeStep(words.get("stepRename", before, after), said, element,
					() -> renameAgain(element, before, tablesBefore, textBefore),
					() -> renameAgain(element, after, tablesAfter, textAfter), MEBNEditor.this::restored));
			controller.editedByStep();
			canvas.offerUndo(said);
			return null;
		}

		/**
		 * A condition can stop fitting after a node or a variable that it names was changed. One that isn't written yet says so itself.
		 * The model, and a file, can also have a table with a problem.
		 */
		@Override
		public String problemOf(Node node) {
			if (Part.of(node) == Part.RESIDENT) {
				return ((ResidentNode) node).isNumberWithoutType() ? words.get("numberWithoutType")
						: TableCheck.isRefused((ResidentNode) node, words) ? words.get("problemInTable") : null;
			}
			return Part.of(node) == Part.CONTEXT ? nodeEdits.getConditions().problemOf((ContextNode) node) : null;
		}

		@Override
		public boolean isOnMap(MFrag mfrag) {
			return map.isShown(mfrag);
		}

		@Override
		public void showOnMap(MFrag mfrag, boolean shown) {
			map.setShown(mfrag, shown);
			markOnMap();
		}

		@Override
		public void say(String text) {
			status.setText(text == null ? words.get("ready") : text);
		}
	}

	// ---- the entities ----

	/** The inspector follows the side bar: on the <i>Entities</i> and <i>Evidence</i> tabs it is about the row that is selected there. */
	private void followTab() {
		Component tab = sideBar.getComponentAt(sideBar.getSelectedIndex());
		Object selected = tab == entityTree ? entityTree.getSelected() : tab == evidenceTree ? evidenceTree.getSelected() : null;
		if (asking) {
			return; // going to a tab isn't choosing something in it
		}
		if (selected != null) {
			showTabPanel(selected);
		} else if (tabPanel != null) {
			tabPanel = null; // the tab keeps its selection
			inspect(shownSelection);
		}
	}

	/** Shows an entity type, an entity or a node's evidence in the inspector. One that is gone gives its place to the canvas's selection. */
	private void showTabPanel(Object element) {
		if (!(element instanceof Entity ? entities.has(element) : evidence.has(element))) {
			leaveTab();
			inspect(shownSelection);
			return;
		}
		if (tabPanel != null && tabPanel.getElement() == element) {
			tabPanel.refresh();
			nameTabPanel(element);
			return;
		}
		if (asking && run != null) {
			return; // the row is selected; the inspector says what it is when the question's panel closes
		}
		asking = false; // the user has gone on to something else
		pluginNode = null;
		pluginContent = null;
		pluginAppearance = null;
		tabPanel = element instanceof Entity ? new EntityPanel((Entity) element, words, entities, new EntityCommands())
				: new EvidencePanel((ResidentNode) element, words, evidence, evidenceCommands);
		shownContent = tabPanel;
		nameTabPanel(element);
		inspector.setContent(tabPanel);
		pauseContent();
		tabPanel.setRefreshed(this::pauseContent);
		if (!columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
		showColumnButtons();
	}

	private void nameTabPanel(Object element) {
		inspector.setTitle(PartIcon.of(element),
				element instanceof Entity ? words.get(Part.of(element).key) : Part.label((ResidentNode) element, words));
	}

	private void leaveTab() {
		toAskAgain = null;
		changeAsksAgain = null;
		if (tabPanel != null) {
			tabPanel = null;
			entityTree.select(null);
			evidenceTree.select(null);
		}
	}

	/** Shows a node on the canvas and in the inspector, also when it was selected there already. */
	private void leaveTabFor(Node node) {
		canvas.quietly(() -> open(node));
		leaveTab();
		inspect(controller.getSelection());
	}

	/** What the <i>Evidence</i> tab and its inspector ask for. */
	class EvidenceCommands implements EvidenceTree.Commands, EvidencePanel.Commands {

		@Override
		public boolean loadsEvidence() {
			return knowledgeBase.loadsAndSaves();
		}

		@Override
		public boolean allowsUncertain() {
			return classic.allowsUncertainEvidence();
		}

		@Override
		public void open(ResidentNode node) {
			showTabPanel(node);
		}

		@Override
		public void inspect() {
			openInspector(true);
		}

		@Override
		public void showOnCanvas(ResidentNode node) {
			leaveTabFor(node);
		}

		@Override
		public String add(ResidentNode node, List<ObjectEntityInstance> arguments, Entity value) {
			if (isPaused()) {
				return words.get("editingPaused");
			}
			String[] problem = {null};
			Supplier<String> said = () -> problem[0] != null ? null : evidence.say(node.getRandomVariableFindingList()
					.get(node.getRandomVariableFindingList().size() - 1), "uncertainAdded", "observationAdded");
			changeNode(node, words.get("stepObservation", node.getName()), () -> problem[0] = evidence.add(node, arguments, value), said);
			if (problem[0] == null && (toAskAgain == node && NodeEdits.isNumber(node) || changeAsksAgain == node)) {
				offerToAskAgain(said.get()); // Edit > Undo takes it back
			}
			return problem[0];
		}

		@Override
		public void remove(RandomVariableFinding observation) {
			if (waits()) {
				return;
			}
			ResidentNode node = observation.getNode();
			String said = evidence.say(observation, "uncertainRemoved", "observationRemoved");
			changeNode(node, words.get("stepObservation", node.getName()), () -> evidence.remove(observation), () -> said);
			if (changeAsksAgain == node) {
				offerToAskAgain(said);
			}
			SwingUtilities.invokeLater(() -> {
				if (tabPanel != null) {
					focus(PartKeys.firstControl(tabPanel)); // the button that was pressed is gone
				}
			});
		}
	}

	/** What the <i>Knowledge base</i> menu needs. */
	private class KnowledgeBaseHost implements KnowledgeBaseMenu.Host {

		@Override
		public KnowledgeBaseSection section() {
			return knowledgeBaseSection();
		}

		@Override
		public Boolean saveModel() {
			return modelSaver == null ? null : modelSaver.get();
		}

		@Override
		public Collection<RandomVariableFinding> inModelFile(List<RandomVariableFinding> observations) {
			for (EditorPlugins.Added<KnowledgeBaseSection> section : plugins.knowledgeBaseSections) {
				try {
					Collection<RandomVariableFinding> stated = section.code.inModelFile(getModel(), observations);
					if (stated != null) {
						return stated;
					}
				} catch (RuntimeException | LinkageError e) {
					Debug.println(getClass(), "The plug-in couldn't say what was saved", e);
				}
			}
			return null;
		}

		@Override
		public void failed(Throwable error) {
			context.failed(error);
		}

		@Override
		public void say(String text) {
			status.setText(text);
		}

		@Override
		public void warn(String text) {
			warn.accept(text);
		}

		@Override
		public boolean confirm(String question, String action) {
			return confirm == null ? askUser(question, action) : confirm.test(question);
		}

		@Override
		public void say(String text, List<FindingsLoad.Problem> problems, String source) {
			status.setText(text, words.get("show"), () -> {
				say(text, problems, source); // the word goes when it is used, and the list can be wanted again
				LoadDialog list = LoadDialog.problems(window(), words, problems,
						source == null ? words.get("toCheckInBase") : words.get("toCheckIn", source), LoadDialog::copy);
				showDialog.accept(list);
				list.dispose();
			});
		}

		@Override
		public FindingsLoad.Choice choose(FindingsLoad load, String source) {
			String before = status.getText();
			if (source != null) {
				status.setText(words.get("loadingNow", source));
			}
			LoadDialog question = LoadDialog.question(window(), words, evidence, load, source);
			showDialog.accept(question); // until it is answered
			question.dispose();
			status.setText(before); // for Cancel; a load says more
			return question.getChoice();
		}

		private Window window() {
			return SwingUtilities.getWindowAncestor(MEBNEditor.this);
		}

		@Override
		public void modelChanged() {
			controller.editedElsewhere();
		}

		@Override
		public void showOptions() {
			MEBNEditor.this.showOptions();
		}

		@Override
		public String paused() {
			return isPaused() ? words.get("whenReady") : null;
		}
	}

	/** What the <i>Entities</i> tab and its inspector ask for. */
	private class EntityCommands implements EntityPanel.Commands {

		@Override
		public void open(Entity element) {
			showTabPanel(element);
		}

		@Override
		public void show(Entity element) {
			entityTree.select(element);
			showTabPanel(element);
			focus(PartKeys.firstControl(tabPanel)); // the button that was pressed is gone
		}

		@Override
		public void show(Node node) {
			leaveTabFor(node);
		}

		@Override
		public void inspect() {
			openInspector(true);
		}

		/** The new type has a name nobody asked for, so its row opens for the right one, after the editor has read the model. */
		@Override
		public void addType(ObjectEntity parent) {
			if (waits()) {
				return;
			}
			ObjectEntity type = entities.addType(parent);
			controller.editedElsewhere();
			status.setText(words.get("entityTypeAdded", type.getName()));
			SwingUtilities.invokeLater(() -> {
				if (entities.has(type)) {
					entityTree.select(type);
					showTabPanel(type);
					entityTree.rename(type);
				}
			});
		}

		@Override
		public void addEntity(ObjectEntity type) {
			if (waits()) {
				return;
			}
			if (tabPanel == null || tabPanel.getElement() != type) {
				entityTree.select(type);
				showTabPanel(type);
			}
			openInspector(true); // also in a narrow window
			((EntityPanel) tabPanel).askForEntity();
			focusAskedFor = ((EntityPanel) tabPanel).getNewEntity().getField();
		}

		@Override
		public String createEntity(ObjectEntity type, String name) {
			if (isPaused()) {
				return words.get("editingPaused");
			}
			String problem = entities.addEntity(type, name);
			if (problem == null) {
				controller.editedElsewhere();
				status.setText(words.get("entityAdded", name, type.getName()));
			}
			return problem;
		}

		@Override
		public void setOrdered(ObjectEntity type, boolean ordered) {
			if (waits()) {
				return;
			}
			entities.setOrdered(type, ordered);
			controller.editedElsewhere();
			status.setText(words.get(ordered ? "orderedOn" : "orderedOff", type.getName()));
		}

		@Override
		public void move(ObjectEntityInstance entity, boolean up) {
			if (waits()) {
				return;
			}
			entities.move(entity, up);
			controller.editedElsewhere();
			List<ObjectEntityInstance> all = entities.entitiesOf(entity.getInstanceOf());
			status.setText(words.get("entityMoved", entity.getName(), all.indexOf(entity) + 1, all.size()));
		}

		/** What the model uses can't go: a variable without a type would leave a model that can't be asked. */
		@Override
		public void delete(Entity element) {
			if (waits()) {
				return;
			}
			int users = entities.usersOf(element, true).size();
			if (users > 0) {
				status.setText(words.get("entityUsed", element.getName(), words.count("nodes", users)));
				return;
			}
			List<String> lost = new ArrayList<String>();
			if (element instanceof ObjectEntity) {
				MEBNEditor.this.add(lost, "types", entities.countWithin((ObjectEntity) element, true));
				MEBNEditor.this.add(lost, "entities", entities.countWithin((ObjectEntity) element, false));
			}
			MEBNEditor.this.add(lost, "observations", entities.observationsOf(element));
			if (!lost.isEmpty() && !confirmed(words.get("deleteEntity", element.getName(), String.join(", ", lost)))) {
				return;
			}
			entities.delete(element);
			controller.editedElsewhere();
			status.setText(words.get("deleted", element.getName()));
		}

		@Override
		public String rename(Entity element, String name) {
			if (isPaused()) {
				return words.get("editingPaused");
			}
			if (!entities.has(element)) {
				return null; // it was deleted while its name was being typed
			}
			String before = element.getName();
			String problem = entities.rename(element, name);
			if (problem == null) {
				controller.editedElsewhere();
				status.setText(words.get("renamed", before, name));
			}
			return problem;
		}

		@Override
		public void say(String text) {
			status.setText(text == null ? words.get("ready") : text);
		}
	}

	private MFrag mfragOf(Node node) {
		for (MFrag mfrag : getModel().getDomainMFragList()) {
			for (Node one : mfrag.getNodes()) {
				if (one == node) { // a node of another MFrag with the same name is equal to it
					return mfrag;
				}
			}
		}
		return null;
	}

	private void showMFrag(MFrag mfrag) {
		if (mfrag == controller.getCurrentMFrag()) {
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
			controller.unselectAll();
		} else {
			controller.setCurrentMFrag(mfrag);
			canvas.resetGraph();
		}
	}

	private void selectOnCanvas(Node node) {
		canvas.setShapeStateAll(UShape.STATE_NONE, null);
		controller.unselectAll();
		UShape shape = canvas.getNodeUShape(node);
		if (shape != null) {
			shape.setState(UShape.STATE_SELECTED, null);
			canvas.scrollRectToVisible(new Rectangle(shape.getBounds()));
		}
		controller.selectNode(node);
	}

	/** Selects several nodes, in this order. */
	private void selectOnCanvas(List<Node> nodes) {
		canvas.setShapeStateAll(UShape.STATE_NONE, null);
		controller.unselectAll();
		for (Node node : nodes) {
			UShape shape = canvas.getNodeUShape(node);
			if (shape != null) {
				shape.setState(UShape.STATE_SELECTED, null);
			}
			controller.selectNode(node);
		}
	}

	/** Reads the whole model again: the side bar, the header's count and the canvas. */
	private void modelChanged() {
		readModel();
		forgetFailedAnswer();
		canvas.resetGraph();
		selectionChanged();
	}

	private void forgetFailedAnswer() {
		if (queryPanel != null) {
			queryPanel.modelChanged();
		}
	}

	private void readModel() {
		tree.setModel(getModel());
		if (isMap()) {
			map.read(getModel().getDomainMFragList());
		}
		variableTree.setModel(getModel());
		dock.refresh();
		entityTree.readModel();
		evidenceTree.readModel();
		if (isPaused()) {
			return; // the button keeps its words: the knowledge base can't be asked now
		}
		header.setObservations(evidence.count());
		KnowledgeBaseSection section = knowledgeBaseSection();
		if (section != null) {
			try {
				header.setKnowledgeBase(section.getTitle(controller.getModelController().getKnowledgeBaseInUse()));
			} catch (RuntimeException | LinkageError e) {
				context.failed(e);
			}
		}
	}

	/** Brings the title, the side bar and the inspector in line with the canvas and the model. */
	private void selectionChanged() {
		boolean edited = controller.takeEdited();
		if (controller.takeEditedForGood()) {
			canvas.forgetSteps();
		}
		if (edited) {
			readModel();
			forgetFailedAnswer();
			beliefsStale = true;
			if (showsBeliefs()) {
				sayBeliefs();
			}
		}
		if (controller.takeRenamed()) {
			redraw();
		}
		MFrag mfrag = controller.getCurrentMFrag();
		showCentre();
		if (mfrag != null) {
			title.setTitle(getModel().getName(), mfrag.getName(), summary(mfrag));
		}
		List<Node> nodes = controller.getSelectedNodes();
		Object selection = nodes.size() > 1 ? new ArrayList<Node>(nodes) : controller.getSelection();
		tree.select(nodes.size() > 1 ? mfrag : selection);
		variableTree.select(nodes.size() > 1 ? mfrag : selection);
		dock.showSelection(selection);
		boolean another = !same(selection, shownSelection) || mfrag != shownMFrag;
		if (edited && asking && run == null) {
			queryPanel.refresh();
		}
		boolean first = shownSelection == null;
		if (another || tabPanel == null) {
			leaveTab();
			inspect(selection);
		} else {
			showTabPanel(tabPanel.getElement()); // the model may have changed
		}
		shownSelection = selection;
		shownMFrag = mfrag;
		// a closed inspector is back on the next selection, but it never covers the canvas by itself
		if (another && !first && !columns.isPanelFolded() && !isMap()) {
			columns.setPanelOpen(true);
		}
		if (mfrag == null) {
			backToSelect(); // there is no canvas to draw on
		}
		if (mfrag == null && !asking) {
			columns.setPanelOpen(false); // an empty model has nothing to say
		}
		showColumnButtons();
		if (isMap()) {
			markOnMap();
		}
		if (edited) {
			context.tell(EditorContextListener::modelChanged);
		}
		if (another) {
			context.tell(EditorContextListener::selectionChanged);
		}
	}

	/** Whether two selections are the same nodes, and not only nodes with the same names. */
	private static boolean same(Object one, Object other) {
		if (!(one instanceof List) || !(other instanceof List)) {
			return one == other;
		}
		List<?> a = (List<?>) one, b = (List<?>) other;
		boolean same = a.size() == b.size();
		for (int i = 0; same && i < a.size(); i++) {
			same = a.get(i) == b.get(i);
		}
		return same;
	}

	/** What the pages about a node or an MFrag ask for. */
	private class PartCommands implements PartHost {

		@Override
		public String rename(Object element, String name) {
			if (!isThere(element)) {
				return null; // it was deleted while its name was being typed
			}
			return treeCommands.rename(element, name);
		}

		private boolean isThere(Object element) {
			return element == getModel() || getModel().getDomainMFragList().stream()
					.anyMatch(mfrag -> mfrag == element || mfrag.getNodes().stream().anyMatch(node -> node == element));
		}

		@Override
		public void show(Node node) {
			canvas.quietly(() -> open(node));
			SwingUtilities.invokeLater(() -> openInspector(true)); // the button that was pressed is gone
		}

		@Override
		public void openTable(ResidentNode node) {
			MEBNEditor.this.openTable(node);
		}

		@Override
		public void addParent(Node parent, ResidentNode child) {
			addArc(parent, child);
		}

		@Override
		public boolean allowsAliases() {
			return classic.allowsAliases();
		}

		@Override
		public boolean edit(String question, String action, Runnable change, String said) {
			if (!mayEdit(question, action)) {
				return false;
			}
			change.run();
			controller.editedElsewhere();
			if (said != null) {
				status.setText(said);
			}
			return true;
		}

		@Override
		public boolean editKept(Node node, String step, Runnable change, String said) {
			return editKept(node, step, null, null, change, said);
		}

		@Override
		public boolean editKept(Node node, String step, String question, String action, Runnable change, String said) {
			if (question != null) {
				question = withUndo(question);
				if (!question.contains(words.get("undoBringsBack"))) {
					question += "\n" + words.get("undoBringsBack");
				}
			}
			if (!mayEdit(question, action)) {
				return false;
			}
			KeptModel before = KeptModel.of(controller.getModel());
			KeptModel after = kept(before, change);
			if (!after.isEmpty()) { // else nothing changed: no step, and Redo stays
				addKept(node, step, new KeptModel[] { before, after }, said);
			}
			return true;
		}

		@Override
		public boolean typeKept(Node node, String step, Runnable change, String said) {
			if (!mayEdit(null, null)) {
				return false;
			}
			boolean goesOn = typing == node;
			if (goesOn) {
				typedKept[0].restore(); // the change is made again from where the visit began
			}
			KeptModel before = KeptModel.of(controller.getModel());
			KeptModel after = kept(before, change);
			if (goesOn) {
				typedKept[0] = before;
				typedKept[1] = after;
				typedStep.setSaid(said);
				controller.editedByStep();
				if (after.isEmpty()) { // back to what was there
					typedStep.drop();
					typing = null;
					status.setText(words.get("ready"));
				} else {
					status.setText(said);
					canvas.offerUndo(said);
				}
			} else if (!after.isEmpty()) {
				KeptModel[] states = { before, after };
				typedStep = addKept(node, step, states, said);
				typedKept = states;
				typing = node;
			}
			return true;
		}

		@Override
		public void typedKept() {
			typing = null;
		}

		/** Makes a change. @param before the model before it @return what differs after it */
		private KeptModel kept(KeptModel before, Runnable change) {
			boolean forGood = controller.isEditedForGood();
			try {
				change.run();
			} catch (RuntimeException e) {
				controller.editedElsewhere(); // half changed: no older step fits it
				throw e;
			}
			controller.keepSteps(forGood); // a step takes it back
			return before.again();
		}

		/** @param states the model before the change and after it, which a visit to a field still replaces */
		private ChangeStep addKept(Node node, String step, KeptModel[] states, String said) {
			MFrag mfrag = mfragOf(node);
			// a context node's label is its condition, which this step changes: the step names the MFrag
			String name = words.get(step, node instanceof ContextNode ? mfrag.getName() : shortName(node));
			// the node stays, so what is typed in its table stays too
			ChangeStep added = elementStep(mfrag, Collections.singletonList(node), Collections.emptyList(), name, said, () -> states[0].restore(), () -> states[1].restore());
			status.setText(said);
			canvas.offerUndo(said);
			return added;
		}

		private boolean mayEdit(String question, String action) {
			if (context.isEditingPaused()) {
				status.setText(words.get("editingPaused"));
				return false;
			}
			return question == null || (confirm == null ? askUser(question, action) : confirm.test(question));
		}

		@Override
		public boolean editNode(ResidentNode node, String step, Ask question, Runnable change, String said) {
			if (!mayEdit(null, null) || question != null && !(confirm == null ? askUser(question) : confirm.test(question.text))) {
				return false;
			}
			changeNode(node, step, change, () -> said);
			return true;
		}

		@Override
		public boolean editStates(ResidentNode node, String question, String action, Runnable change, Supplier<String> said) {
			Ask ask = question == null ? null
					: new Ask(question + "\n" + words.get("undoBringsBack"), action, words.get("cancel"));
			if (!mayEdit(null, null) || ask != null && !(confirm == null ? askUser(ask) : confirm.test(ask.text))) {
				return false;
			}
			changeNode(node, words.get("stepValues", node.getName()), change, said);
			return true;
		}

		@Override
		public void describe(Object element, String text) {
			if (describing != element) {
				startDescription(element); // before the letter goes into the model
			}
			EditorController.setDescription(element, text);
		}

		@Override
		public void described() {
			flushDescription();
			controller.editedByStep();
		}

		@Override
		public void nameInspector(String title) {
			nameParts(title);
		}

		@Override
		public void filled() {
			pauseContent();
		}

		@Override
		public void setColour(List<Node> nodes, Color colour) {
			if (!mayEdit(null, null)) {
				return;
			}
			List<Node> changed = new ArrayList<>(nodes);
			List<Color> before = changed.stream().map(Node::getColor).collect(Collectors.toList());
			changed.forEach(node -> NodeLook.setOwnColour(node, colour));
			List<Color> after = changed.stream().map(Node::getColor).collect(Collectors.toList());
			String said = changed.size() == 1 ? words.get("colourChanged", Part.label(changed.get(0), words))
					: words.get("coloursChanged", changed.size());
			if (after.equals(before)) {
				status.setText(said);
				return;
			}
			String step = changed.size() == 1 ? words.get("stepColour", shortName(changed.get(0)))
					: words.get("stepColours", changed.size());
			canvas.addStep(new ChangeStep(step, said, changed, () -> paint(changed, before), () -> paint(changed, after), MEBNEditor.this::restored));
			controller.editedByStep();
			canvas.offerUndo(said);
		}

		@Override
		public void chooseColour(List<Node> nodes) {
			Color colour = colourChooser.apply(nodes.get(0).getColor());
			if (colour != null) {
				setColour(nodes, colour);
			}
		}
	}

	/** Asks for a colour; null when the user takes it back. */
	private transient UnaryOperator<Color> colourChooser = this::askForColour;

	private Color askForColour(Color now) {
		return JColorChooser.showDialog(this, words.get("colourTitle"), now);
	}

	void setColourChooser(UnaryOperator<Color> chooser) {
		colourChooser = chooser;
	}

	private final transient PartHost partHost = new PartCommands();
	private final transient EvidenceCommands evidenceCommands = new EvidenceCommands();

	/** @return the changes of a node that the inspector's pages make */
	NodeEdits getNodeEdits() {
		return nodeEdits;
	}

	PartHost getPartHost() {
		return partHost;
	}

	EvidenceCommands getEvidenceCommands() {
		return evidenceCommands;
	}

	/** Changes a resident node as one step of <i>Undo</i>. @param toSay gives what the status line says, after the change; or null for nothing */
	private void changeNode(ResidentNode node, String step, Runnable change, Supplier<String> toSay) {
		NodeState before = new NodeState(node);
		String typed = nodeSteps.typedIn(node);
		change.run();
		NodeState after = new NodeState(node);
		String said = toSay.get();
		if (!after.isSameAs(before)) {
			TablePanel table = dock.getTable();
			String still = nodeSteps.typedIn(node);
			// a starting distribution that follows new limits leaves what is typed; Apply made it the model's, so there it isn't lost
			boolean tableGone = !after.hasTableOf(before) && !after.isNumberAs(before) && still != null;
			boolean replaces = !after.hasTableOf(before) && (!after.isNumberAs(before) || typed != null && still == null);
			if (tableGone) {
				table.showAnother(null);
			}
			canvas.addStep(new NodeStep(node, before, after, step, said, replaces, tableGone ? typed : null, nodeSteps));
			controller.editedByStep();
		}
		if (said != null && after.isSameAs(before)) {
			status.setText(said);
		} else if (said != null) {
			canvas.offerUndo(said);
		}
	}

	private static void paint(List<Node> nodes, List<Color> colours) {
		for (int i = 0; i < nodes.size(); i++) {
			nodes.get(i).setColor(colours.get(i));
		}
	}

	/** The node whose condition is being typed, while the step of this visit to the field is the last one; null else. */
	private transient Node typing;
	/** That step, and the model before and after it. */
	private transient ChangeStep typedStep;
	private transient KeptModel[] typedKept;

	/** The element whose description is being typed; null else. */
	private transient Object describing;
	/** The step of that visit to the field, and the description before it: as the model had it, and as the field showed it. */
	private transient ChangeStep description;
	private transient String describedBefore, shownBefore;
	/** What the model had when the visit ended, for <i>Redo</i>. */
	private transient String[] describedAfter;

	/** @return the description as the model has it, which may be the name */
	private static String descriptionOf(Object element) {
		return element instanceof MFrag ? ((MFrag) element).getDescription()
				: element instanceof Node ? ((Node) element).getDescription()
						: ((MultiEntityBayesianNetwork) element).getDescription();
	}

	/**
	 * Adds the step of a visit to a description field with its first letter, so that <i>Undo</i> names it while it's typed, and no
	 * offer of an older step stays in the status line.
	 */
	private void startDescription(Object element) {
		flushDescription();
		String before = descriptionOf(element);
		String[] after = new String[1];
		String name = element instanceof Node ? shortName((Node) element) : RenameField.nameOf(element);
		ChangeStep step = new ChangeStep(words.get("stepDescription", name), null, element,
				() -> EditorController.setDescription(element, before), () -> EditorController.setDescription(element, after[0]),
				this::restored);
		canvas.addStep(step);
		describing = element;
		description = step;
		describedBefore = before;
		shownBefore = EditorController.getDescription(element);
		describedAfter = after;
	}

	/** The visit to the description field ends: the step keeps what was typed, or goes when that is what was there before. */
	private void flushDescription() {
		Object element = describing;
		if (element == null) {
			return;
		}
		describing = null;
		if (EditorController.getDescription(element).equals(shownBefore)) {
			EditorController.setDescription(element, describedBefore);
			description.drop();
		} else {
			describedAfter[0] = descriptionOf(element);
		}
	}

	/** Shows what <i>Undo</i> or <i>Redo</i> changed of a name, a description or a colour. */
	private void restored(ChangeStep step, boolean undone) {
		header.views.setSelectedIndex(0);
		canvas.quietly(() -> show(step.getShown()));
		controller.editedByStep();
		if (undone) {
			status.setText(words.get("undone", step.getWholeName()));
		} else if (step.getSaid() != null) {
			canvas.offerUndo(step.getSaid());
		} else {
			status.setText(words.get("ready"));
		}
	}

	/** Opens the MFrag of what changed and selects it. */
	private void show(Object element) {
		if (element instanceof List) {
			@SuppressWarnings("unchecked")
			List<Node> nodes = (List<Node>) element;
			open(nodes.get(0));
			if (nodes.size() > 1) {
				selectOnCanvas(nodes);
			}
		} else {
			open(element);
		}
	}

	/** @return the table of every resident node, as it is written */
	private Map<ResidentNode, String> scripts() {
		Map<ResidentNode, String> scripts = new IdentityHashMap<>();
		controller.residents().forEach(node -> scripts.put(node, node.getTableFunction()));
		return scripts;
	}

	/** What a rename did: why it didn't happen, or how many tables have the new name too. */
	private static class Renamed {
		private final String problem;
		private final int tables;

		Renamed(String problem, int tables) {
			this.problem = problem;
			this.tables = tables;
		}
	}

	/** Gives an element another name, with its tables and the text of an open one. The steps of <i>Undo</i> stay. */
	private Renamed renameTo(Object element, String name, boolean tell) {
		String before = RenameField.nameOf(element);
		Node node = element instanceof ResidentNode || element instanceof OrdinaryVariable ? (Node) element : null;
		OpenTables open = node == null ? null : dock.tableWith(node, name);
		boolean forGood = controller.isEditedForGood();
		LpdRename tables;
		try {
			tables = controller.rename(element, name);
		} catch (DuplicatedNameException e) {
			return new Renamed(words.get("nameTaken", name), 0);
		} catch (ReservedWordException e) {
			return new Renamed(words.get("nameReserved", name), 0);
		}
		controller.keepSteps(forGood);
		if (node != null) {
			if (open != null) {
				open.apply();
				dock.getTable().getScript().forgetHistory(); // it has the old name
			}
			dock.refresh(); // at once: until it reads the new script, the old one would look typed
			// after Undo or Redo the model's tables are given back as they were, but not what is typed in an open one
			String message = TablesLeft.message(before, node, tell ? tables.getLeft() : Collections.<ResidentNode>emptyList(),
					open == null ? Collections.<ResidentNode>emptyList() : open.getLeft());
			if (message != null) {
				SwingUtilities.invokeLater(() -> warn.accept(message)); // the name's field is still closing
			}
		}
		return new Renamed(null, tables == null ? 0 : tables.getChanged().size());
	}

	/** Gives back a name that the element had, with the tables and the text as they were written then. */
	private void renameAgain(Object element, String name, Map<ResidentNode, String> tables, String text) {
		if (!name.equals(RenameField.nameOf(element))) {
			// a file can have a name that nobody may give: one used twice, or a reserved word
			boolean alias = element instanceof ResidentNode && controller.getModelController().isPolymorphismEnabled()
					&& controller.getModel().getDomainResidentNode(name) != null;
			String problem = alias ? words.get("nameTaken", name) : renameTo(element, name, false).problem;
			if (problem != null) {
				// later, over what the step says. The older steps have the old name in their tables, so they go too
				SwingUtilities.invokeLater(() -> {
					canvas.forgetSteps();
					String reason = problem.equals(words.get("nameReserved", name)) ? "oldNameReserved" : "oldNameTaken";
					status.setText(words.get(reason, RenameField.nameOf(element), name));
				});
				return;
			}
		}
		tables.forEach((node, script) -> node.setTableFunction(script));
		if (element instanceof Node) {
			((Node) element).setDescription(text);
		}
		dock.refresh();
	}

	/** Shows a node that <i>Undo</i> or <i>Redo</i> changed. */
	private final transient NodeStep.Host nodeSteps = new NodeStep.Host() {

		@Override
		public String typedIn(ResidentNode node) {
			TablePanel table = dock.getTable();
			return table == null || table.getNode() != node ? null : table.getTyped();
		}

		@Override
		public boolean restored(NodeStep step, boolean undone, boolean tableChanged, String typed) {
			ResidentNode node = step.getNode();
			if (step.isAboutObservations() && tabPanel instanceof EvidencePanel) {
				evidenceTree.select(node); // the canvas doesn't show observations; this tab does
				showTabPanel(node);
			} else if (node.getMFrag() != controller.getCurrentMFrag()) {
				canvas.quietly(() -> open(node)); // else nobody would see what changed
			}
			boolean open = tableChanged && (typed == null ? dock.getTable() != null && dock.getTable().getNode() == node : dock.open(node));
			if (open) {
				dock.getTable().showAnother(typed);
			}
			controller.editedByStep();
			if (undone) {
				status.setText(words.get("undone", step.getPresentationName()));
			} else if (step.getSaid() != null) {
				canvas.offerUndo(step.getSaid());
			}
			return open || !tableChanged || typed == null;
		}
	};
	/** What the inspector shows about the selected node, MFrag or model; null when it shows something else. */
	private PartPages parts;
	/** What it shows about several nodes; else null. */
	private SeveralPanel several;

	/** The title above the pages: the page's own, or the element's kind. */
	private void nameParts(String title) {
		Part part = Part.of(parts.getElement());
		inspector.setTitle(part == Part.MODEL ? null : PartIcon.of(parts.getElement()), title == null ? words.get(part.key) : title);
	}

	/** Opens the colours of the selected nodes in the inspector, also in a narrow window. */
	private void openAppearance() {
		if (waits()) {
			return;
		}
		leaveAsk(false); // the colours are in the inspector's own pages
		openInspector(true);
		if (several != null) {
			several.getAppearance().setOpen(true);
			focus(several.getAppearance().getFirst());
		} else if (parts != null) {
			parts.openAppearance();
		} else if (pluginAppearance != null) {
			pluginAppearance.setOpen(true);
			focus(pluginAppearance.getFirst());
		}
	}

	/** The colour of the plug-in's node that is shown; else null. */
	private Appearance pluginAppearance;
	/** The description field in the inspector of a plug-in node; null when another node or none is shown. */
	private Description pluginDescription;

	private void inspect(Object selection) {
		if (asking) {
			// every edit comes here too, with the selection as it was: that isn't a choice of another node
			if (selection instanceof ResidentNode && !same(selection, shownSelection)) {
				if (selection != openedFromAsk) {
					queryPanel.setNode((ResidentNode) selection);
				}
				openedFromAsk = null;
			}
			return;
		}
		if (parts != null && parts.getElement() == selection && shownContent == parts) {
			parts.refresh(); // what the user is typing stays
			nameParts(parts.getTitle()); // a number has another sign
			pauseContent();
			return;
		}
		if (several != null && same(several.getElement(), selection) && shownContent == several) {
			several.refresh();
			pauseContent();
			return;
		}
		parts = null;
		several = null;
		if (selection != null && selection == pluginNode) {
			// what the user is typing in the plug-in's panel stays
			pluginContent.setShownName(Part.label(pluginNode, words));
			pluginAppearance.refresh();
			pluginDescription.refresh(EditorController.getDescription(pluginNode));
			return;
		}
		pluginNode = null;
		pluginContent = null;
		pluginAppearance = null;
		pluginDescription = null;
		if (selection instanceof List) {
			inspector.setTitle(null, words.get("severalSelected", ((List<?>) selection).size()));
			@SuppressWarnings("unchecked")
			List<Node> nodes = (List<Node>) selection;
			several = new SeveralPanel(nodes, words, partHost);
			shownContent = several;
			inspector.setContent(several);
			pauseContent();
			return;
		}
		Part part = Part.of(selection);
		if (part != Part.OTHER && !(selection instanceof IMEBNPluginNode)) { // MEBN's own Identity is one, and a resident node too
			inspectPart(selection);
			return;
		}
		Node node = (Node) selection;
		inspector.setTitle(new PartIcon(part), words.get(part.key));
		InspectorContent content = new InspectorContent(words.get("name"), Part.label(node, words), words.get("inspectorLater"));
		JComponent panel = pluginPanelFor(node);
		if (panel != null) {
			content.setPanel(panel);
		}
		if (node instanceof ResidentNode) {
			JButton table = Look.button("editTable", words.get("editTable"), null);
			table.addActionListener(e -> openTable((ResidentNode) node));
			content.addPart(table);
		}
		pluginNode = node;
		pluginContent = content;
		pluginAppearance = new Appearance(Collections.singletonList(node), words, partHost);
		content.addPart(pluginAppearance);
		content.addPart(PartPanel.title(words.get("description"), null));
		pluginDescription = new Description(words.get("description"), words.get("descriptionNode"),
				text -> partHost.describe(node, text), partHost::described);
		pluginDescription.refresh(EditorController.getDescription(node));
		content.addPart(pluginDescription);
		shownContent = content;
		inspector.setContent(content);
		pauseContent();
	}

	// ---- asking a question ----

	private void askWithEnter() {
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
				KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, Shortcuts.menuMask()), "ask");
		getActionMap().put("ask", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (asking && run == null && columns.isPanelOpen()) {
					queryPanel.askNow();
				} else {
					openAsk();
				}
			}
		});
	}

	/** Opens the <i>Ask a question</i> panel in the inspector's place, about the resident node that is selected, if one is. */
	void openAsk() {
		if (header.views.getSelectedIndex() != 0) {
			header.views.setSelectedIndex(0); // a question is about a node, which is on the canvas
		}
		if (queryPanel == null) {
			queryPanel = new QueryPanel(words, evidence, entities, new QueryCommands());
			suggestQuestion();
		}
		if (!asking) {
			Object selected = tabPanel instanceof EvidencePanel ? tabPanel.getElement() : controller.getSelection();
			openBeforeAsking = columns.isPanelOpen() && !columns.isPanelFolded();
			asking = true;
			tabPanel = null; // its row stays selected
			pluginNode = null;
			pluginContent = null;
			pluginAppearance = null;
			parts = null;
			several = null;
			if (run == null) {
				queryPanel.refresh();
				if (selected instanceof ResidentNode) {
					queryPanel.setNode((ResidentNode) selected);
				}
			}
			shownContent = queryPanel;
			inspector.setTitle(null, words.get("askTitle"));
			inspector.setContent(queryPanel);
		}
		columns.setPanelOpen(true);
		showColumnButtons();
		focus(run == null ? queryPanel.firstToChoose() : PartKeys.firstControl(queryPanel));
	}

	/**
	 * Puts back what the inspector showed. A question that is being answered goes on, and the status line has a way back to it.
	 *
	 * @param close whether the inspector closes too if it was closed before
	 */
	private void leaveAsk(boolean close) {
		if (!asking) {
			return;
		}
		asking = false;
		if (run != null) {
			sayRunning();
		}
		inspect(shownSelection);
		followTab();
		if (close) {
			boolean back = openBeforeAsking && !columns.isPanelFolded() && controller.getCurrentMFrag() != null;
			columns.setPanelOpen(false); // the focus goes back to where it was
			if (back) {
				SwingUtilities.invokeLater(() -> { // the columns close the panel too, after this
					openInspector(true); // with the focus in it, so that another Esc closes it
				});
			}
		}
		showColumnButtons();
	}

	/** Without the seconds, so that a screen reader isn't told every second. */
	private void sayRunning() {
		status.setText(words.get("askBuildingStatus")); // with Show
	}

	/** What the panel asks for. */
	private class QueryCommands implements QueryPanel.Commands {

		@Override
		public List<KnowledgeBaseMenu.Group> ownEvidence() {
			return knowledgeBase.ownGroups("askInFolder", "askUsedLast");
		}

		@Override
		public void addEvidence(File file) {
			knowledgeBase.add(file);
			queryPanel.refresh();
		}

		@Override
		public List<KnowledgeBaseMenu.ExampleSet> exampleSets() {
			return knowledgeBase.exampleSets();
		}

		@Override
		public void loadExample(KnowledgeBaseMenu.ExampleSet set) {
			knowledgeBase.loadSet(set);
			queryPanel.refresh(); // the cards go, and the entity fields fill
		}

		@Override
		public void ask(ResidentNode node, List<String> names) {
			exampleQuestion = null; // there has been an answer's worth of work with it
			MEBNEditor.this.ask(node, names);
		}

		@Override
		public void stop() {
			stopRun();
		}

		@Override
		public void showEvidence(String name, List<String> entities) {
			ResidentNode node = getModel().getDomainResidentNode(name);
			if (node == null) {
				status.setText(words.get("beliefsNodeGone", name));
				return;
			}
			showOnEvidenceTab(node);
			changeAsksAgain = node;
			JComponent remover = tabPanel instanceof EvidencePanel ? ((EvidencePanel) tabPanel).removerOf(entities) : null;
			focus(remover != null ? remover : PartKeys.firstControl(tabPanel)); // the button that was pressed is gone
		}

		@Override
		public void showOptions() {
			MEBNEditor.this.showOptions();
		}

		@Override
		public void showOptionsAt(String field) {
			MEBNEditor.this.showOptions(field);
		}

		@Override
		public void showCondition(ContextNode condition) {
			leaveTabFor(condition);
		}

		@Override
		public void useFewerSteps(ResidentNode node, int steps) {
			if (useSteps(node, steps)) {
				askAgain(true); // the question that was refused
			}
		}

		@Override
		public void addObservation(ResidentNode node, List<String> entities) {
			observe(node, entities);
		}

		@Override
		public boolean loadsEvidence() {
			return knowledgeBase.loadsAndSaves();
		}

		@Override
		public void loadEvidence() {
			knowledgeBase.load();
		}

		/** In the MFrag on the canvas; a model without one gets one. */
		@Override
		public void addResident() {
			if (waits()) {
				return;
			}
			if (controller.getCurrentMFrag() == null) {
				addMFrag();
			}
			tree.getCommands().addNode(Part.RESIDENT, controller.getCurrentMFrag());
		}

		@Override
		public void showOnCanvas(ResidentNode node) {
			canvas.quietly(() -> open(node));
		}

		@Override
		public void openTable(ResidentNode node) {
			openedFromAsk = node;
			MEBNEditor.this.openTable(node);
			if (controller.getSelection() != node || same(node, shownSelection)) {
				openedFromAsk = null; // another table stayed open, or the node was selected before
			}
		}

		@Override
		public String busy() {
			QueryRun other = QueryRun.getCurrent();
			if (other != null) {
				return other == run ? null : words.get("askBusy", other.getAsker());
			}
			String holder = EngineLock.getInstance().getHolder();
			return holder == null ? null : new EngineBusyException(holder).getMessage();
		}

		@Override
		public void showDetails(String log) {
			MEBNEditor.this.showDetails(log);
		}
	}

	/** @param names an entity for each argument of the node */
	private void ask(ResidentNode node, List<String> names) {
		boolean keeps = keepsAdded && node == answeredNode && names.equals(answeredNames);
		keepsAdded = false;
		List<String> entities = new ArrayList<String>(names);
		if (run != null || !typedInModel()) {
			return;
		}
		ModelController model = controller.getModelController();
		Query query = new MEBNQueryService().createQuery(getModel(), node.getName(), names.toArray(new String[0]));
		knowledgeBase.remember();
		String question = node.getName() + (names.isEmpty() ? "" : "(" + String.join(", ", names) + ")");
		int observations = evidence.count();
		MultiEntityBayesianNetwork askedOf = getModel();
		Answer[] shown = new Answer[1];
		QueryRun asked = new QueryRun(fileName == null ? getModel().getName() : fileName, model, query,
				// its numbers need a second calculation, which must not freeze the window (the model can't change meanwhile)
				result -> shown[0] = Answer.of(result, query, askedOf), result -> {
					// read now, not at the press: the old answer can be clicked while the question runs
					Map<String, String> added = keeps && beliefs.getAnswer() != null ? beliefs.getAnswer().addedByName() : null;
					answered(question, query, observations, result, shown[0]);
					if (shown[0] != null && beliefs.getAnswer() == shown[0]) {
						answeredNode = node;
						answeredNames = entities;
						if (added != null) {
							addAgain(added);
						}
					}
					beliefs.shown(); // a question that failed leaves the old answer, and its steps may be others by now
				}, clock);
		if (!asked.start()) {
			queryPanel.showState(); // it says who asks
			return;
		}
		run = asked;
		askedNode = node;
		askedNames = new ArrayList<String>(names);
		setEditingPaused(true);
		queryPanel.showRunning(run.isCancellable(), savesNow());
		status.setText(words.get("askBuildingStatus"));
		seconds.start();
		focus(PartKeys.firstControl(queryPanel)); // the button that was pressed is gone
	}

	/**
	 * The answer comes from the model, so text that is only in the table's editor must go into it first. Tables in the model aren't checked
	 * here: only the engine knows which ones the question needs, and {@link QueryProblem#reason} names the one it stops at (#3819).
	 */
	private boolean typedInModel() {
		if (!dock.hasTyped()) {
			return true;
		}
		String node = dock.getTable().getNode().getName();
		if (dock.getTable().getProblem() != null) {
			warn.accept(words.get("tableFirst", node));
			return false;
		}
		return askToApply.apply(node) == TableDock.Typed.APPLY && dock.getTable().apply();
	}

	/** <i>Cancel</i> or <i>Stop waiting</i>. */
	private void stopRun() {
		if (run != null) {
			seconds.stop();
			if (run.isCancellable()) {
				run.cancel();
				status.setText(words.get("askStopping"));
			} else {
				run.abandon();
				status.setText(words.get("askFinishing"));
			}
			queryPanel.showStopping(run.isCancellable());
			focus(PartKeys.firstControl(inspector)); // the button that was pressed is off
		}
	}

	/** Opens the form of an observation of this node and these entities, where <i>Ask again</i> is offered after it. */
	private void observe(ResidentNode node, List<String> entities) {
		if (mfragOf(node) == null) {
			status.setText(words.get("beliefsNodeGone", node.getName()));
			return;
		}
		String gone = goneFrom(node, entities); // deleted or renamed since the question
		if (gone != null) {
			status.setText(words.get("beliefsEntityGone", gone), words.get("askAgainOpens"), () -> MEBNEditor.this.askAgain(false));
			return;
		}
		showOnEvidenceTab(node);
		if (tabPanel instanceof EvidencePanel) {
			toAskAgain = node;
			((EvidencePanel) tabPanel).choose(entities);
		}
	}

	private void offerToAskAgain(String said) {
		status.setText(said, words.get("askAgain"), () -> askAgain(true));
	}

	/** Shows a node on the <i>Evidence</i> tab, with its observations in the inspector. */
	private void showOnEvidenceTab(ResidentNode node) {
		header.views.setSelectedIndex(0);
		leaveAsk(false);
		canvas.quietly(() -> open(node));
		selectionChanged(); // the canvas and its title are about the node: a later edit is then no new choice that closes the form
		evidenceTree.select(node); // observations are on this tab
		for (int tab = 0; tab < sideBar.getTabCount(); tab++) {
			if (sideBar.getComponentAt(tab) == evidenceTree) {
				sideBar.setSelectedIndex(tab);
			}
		}
		showTabPanel(node);
		openInspector(true);
	}

	/** @return whether the number has these steps now, as one step of <i>Undo</i>; false with the reason in the status line */
	private boolean useSteps(ResidentNode node, int steps) {
		NodeNumber number = mfragOf(node) == null ? null : node.getNumber();
		if (number == null) {
			status.setText(words.get("beliefsNodeGone", node.getName()));
			return false;
		}
		NodeNumber more = new NodeNumber(number.getType(), steps, number.getOwnEdges());
		return partHost.editNode(node, words.get("stepSteps", node.getName()), null, () -> nodeEdits.getNumbers().change(node, more),
				words.get("stepsNow", node.getName(), steps));
	}

	/** The engine has ended, so the model can change again. */
	private void answered(String question, Query query, int observations, QueryRun.Result result, Answer answer) {
		seconds.stop();
		run = null;
		setEditingPaused(false);
		queryPanel.showEnded();
		String title = null, text = "", log = null;
		ResidentNode table = null;
		Throwable helped = null;
		if (result.stopped) {
			status.setText(words.get("askStopped"));
		} else if (result.problem != null) {
			MFrag where = QueryProblem.mfragOf(result.problem, getModel());
			title = where == null ? words.get("askFailed") : words.get("askFailedIn", where.getName());
			text = QueryProblem.reason(result.problem, getModel(), words);
			log = QueryProblem.log(result.problem);
			table = QueryProblem.tableOf(result.problem, getModel(), words);
			helped = QueryProblem.helpFor(result.problem);
			if (helped instanceof ExplainedProblem) { // its knowledge base says it in parts (#5024)
				title = ((ExplainedProblem) helped).getHeadline();
				text = ((ExplainedProblem) helped).getExplanation();
				table = null;
			}
		} else if (result.outcome != FindingsCheck.Outcome.ANSWERED) {
			title = words.get("askNoAnswer");
			text = words.get(result.outcome == FindingsCheck.Outcome.IMPOSSIBLE ? "askImpossible" : "askImprobable");
		} else {
			showAnswer(question, observations, result.answer, answer);
		}
		if (title != null) {
			queryPanel.showFailure(title, text, log, table, helped);
			String said = title + " " + text;
			if (asking) {
				status.setText(said);
				focus(PartKeys.firstControl(queryPanel));
			} else {
				status.setText(title, words.get("show"), this::openAsk);
			}
		} else if (showsBeliefs() && beliefs.getAnswer() != null) {
			focus(beliefs.getCanvas());
		} else if (asking) {
			focus(queryPanel.firstToChoose()); // the button that stops is gone
		}
	}

	/** Shows the network in the <i>Beliefs</i> view. What the view can't show, a network with decisions, gets a window of its own. */
	private void showAnswer(String question, int observations, SSBN result, Answer answer) {
		if (answer == null) {
			openInWindow(question, result);
			return;
		}
		beliefsStale = false;
		beliefs.setAnswer(answer, observations);
		showBeliefs();
	}

	private void showBeliefs() {
		header.views.setEnabledAt(2, true, null);
		if (showsBeliefs()) {
			showView();
		} else {
			header.views.setSelectedIndex(2);
		}
	}

	/** Says in the status line what the <i>Beliefs</i> view shows, or that the model isn't the one that was asked any more. */
	private void sayBeliefs() {
		if (beliefs.getAnswer() == null) {
			return; // the page says where the answer is
		}
		beliefs.shown(); // the steps of a number may be others now, after Undo too
		if (beliefsStale) {
			status.setText(words.get("beliefsStale"), words.get("askAgain"), () -> askAgain(true));
		} else {
			status.setText(beliefs.summary());
		}
	}

	/**
	 * Opens the last question again.
	 *
	 * @param now whether it is asked at once, if it still can be; if not, the panel says why
	 */
	private void askAgain(boolean now) {
		openAsk();
		if (askedNode != null && getModel().getDomainResidentNode(askedNode.getName()) == askedNode) {
			queryPanel.setQuestion(askedNode, askedNames);
			if (now) {
				keepsAdded = true;
				queryPanel.askNow();
				keepsAdded = false; // nothing was asked
			}
		}
	}

	/** Puts what the user had added to the last answer on the new one, and says what it can't take. */
	private void addAgain(Map<String, String> added) {
		if (added.isEmpty()) {
			return;
		}
		List<String> left = beliefs.addAgain(added);
		if (!left.isEmpty()) {
			status.setText(words.get("beliefsNotKept", String.join(", ", left)));
		}
	}

	/** @return the first of these entities that the form of an observation of the node can't offer any more; null if it has all */
	private String goneFrom(ResidentNode node, List<String> names) {
		List<OrdinaryVariable> arguments = node.getOrdinaryVariableList();
		for (int i = 0; i < names.size(); i++) {
			String name = names.get(i);
			if (i >= arguments.size()
					|| evidence.entitiesFor(arguments.get(i)).stream().noneMatch(entity -> entity.getName().equalsIgnoreCase(name))) {
				return name;
			}
		}
		return null;
	}

	/** What the <i>Beliefs</i> view asks for. */
	private class BeliefsHost implements BeliefsView.Host {

		@Override
		public void askAgain() {
			MEBNEditor.this.askAgain(false);
		}

		@Override
		public void openMFrag(ResidentNode node) {
			if (mfragOf(node) == null) {
				status.setText(words.get("beliefsNodeGone", node.getName()));
				return;
			}
			header.views.setSelectedIndex(0);
			leaveAsk(false); // the inspector shows the node
			canvas.quietly(() -> open(node));
		}

		@Override
		public void openAccuracy(ResidentNode node) {
			if (mfragOf(node) == null) {
				status.setText(words.get("beliefsNodeGone", node.getName()));
				return;
			}
			header.views.setSelectedIndex(0);
			leaveAsk(false);
			canvas.quietly(() -> open(node));
			selectionChanged();
			openInspector(true);
			parts.open(AccuracyPage::new, node);
		}

		@Override
		public void useSteps(ResidentNode node, int steps) {
			if (MEBNEditor.this.useSteps(node, steps)) {
				// the question of the answer that shows, not one asked since that was cancelled or failed
				askedNode = answeredNode;
				askedNames = answeredNames;
				MEBNEditor.this.askAgain(true);
			}
		}

		@Override
		public void addObservation(ResidentNode node, List<String> entities) {
			observe(node, entities);
		}

		@Override
		public void columnsChanged() {
			showColumnButtons();
		}

		@Override
		public void say(String text) {
			status.setText(text);
		}

		@Override
		public void warn(String text) {
			warn.accept(text);
		}

		@Override
		public boolean confirm(String question, String action) {
			return confirm == null ? askUser(question, action) : confirm.test(question);
		}
	}

	/** Opens the network in a window of its own, with the algorithm that compiled it. */
	private void openInWindow(String question, SSBN answer) {
		if (openAnswer == null) {
			status.setText(words.get("askAnswered", question));
			return;
		}
		NetworkWindow window = new NetworkWindow(answer.getNetwork());
		window.setTitle(question);
		IInferenceAlgorithm algorithm = answer.getAlgorithm();
		window.getController().setInferenceAlgorithm(algorithm);
		NetworkController controller = window.getController();
		JunctionTreeAlgorithmGUIListener.install(algorithm, () -> controller); // a junction tree updates the window
		window.getEvidenceTree().resetTree();
		window.changeToPNCompilationPane();
		openAnswer.accept(window);
		WeakReference<NetworkWindow> opened = new WeakReference<NetworkWindow>(window); // the user can close it
		beliefs.setElsewhere(question, () -> showWindow(question, opened));
		showBeliefs();
		sayAnswered(question, opened);
	}

	private void sayAnswered(String question, WeakReference<NetworkWindow> answer) {
		status.setText(words.get("askInWindow", question), words.get("showIt"), () -> showWindow(question, answer));
	}

	/** @return whether it could, because the user may have closed the window */
	private boolean showWindow(String question, WeakReference<NetworkWindow> answer) {
		NetworkWindow window = answer.get();
		if (window == null || window.isClosed()) {
			status.setText(words.get("askWindowClosed"));
			return false;
		}
		sayAnswered(question, answer); // the word goes when it is used
		try {
			window.setIcon(false);
			window.setVisible(true);
			window.setSelected(true);
		} catch (PropertyVetoException e) {
			e.printStackTrace(); // it stays as it is
		}
		window.toFront();
		return true;
	}

	private void showDetails(String log) {
		JTextArea text = new JTextArea(log, 24, 90);
		text.setName("queryLog");
		text.setEditable(false);
		text.setCaretPosition(0);
		JOptionPane.showMessageDialog(this, new JScrollPane(text), words.get("askDetails"), JOptionPane.PLAIN_MESSAGE);
	}

	/** @return whether a question is being answered, so that nothing may change the model */
	boolean isPaused() {
		return context.isEditingPaused();
	}

	/** For a command that would change the model. @return whether it has to wait; then the status line says why */
	private boolean waits() {
		if (isPaused()) {
			status.setText(words.get("editingPaused"));
		}
		return isPaused();
	}

	/**
	 * @return whether the model can be saved now: one in an ontology (PR-OWL 2) can't be written while the engine reads the ontology.
	 *         A <code>.ubf</code> file has an ontology of its own (PR-OWL 1), which no knowledge base reads
	 */
	boolean savesNow() {
		IBridgeImplementor storage = getModel().getStorageImplementor();
		return !isPaused() || storage == null || storage instanceof MEBNStorageImplementorDecorator;
	}

	/** Turns off what edits in the inspector, also after the panel has filled itself again. */
	private void pauseContent() {
		if (isPaused() && shownContent != null && shownContent != queryPanel) {
			Pause.apply(shownContent, words.get("whenReady"));
		}
	}

	/** @param name what the other windows call this model while it is asked, such as its file's name */
	void setFileName(String name) {
		fileName = name;
	}

	/** @param openAnswer puts the window with an answer in the main window */
	void setOpenAnswer(Consumer<NetworkWindow> openAnswer) {
		this.openAnswer = openAnswer;
	}

	/** Shows the pages about the model, an MFrag or one of MEBN's own nodes. */
	private void inspectPart(Object selection) {
		JComponent added = selection instanceof Node ? pluginPanelFor((Node) selection)
				: selection == getModel() && !(plugins.modelNotes.isEmpty() && openingNotes.isEmpty())
						? new ModelNotesBox(this::modelNotes, words, partHost::show, this::runNoteAction) : null;
		parts = new PartPages(selection, words, nodeEdits, partHost, added);
		nameParts(null);
		shownContent = parts;
		inspector.setContent(parts);
		pauseContent();
	}

	/** @return the panel that a plug-in has for a node; null without one, or when it fails, which is told */
	private JComponent pluginPanelFor(Node node) {
		for (EditorPlugins.Added<InspectorPanel> plugin : plugins.inspectorPanelsFor(node)) {
			try {
				JComponent panel = plugin.code.create(context, node);
				if (panel != null) {
					return panel;
				}
			} catch (Exception | LinkageError e) {
				context.failed(e);
			}
		}
		return null;
	}

	/** The editor's own notes about how the model was opened. */
	private final transient List<ModelNote> openingNotes = new ArrayList<ModelNote>();
	/** The plug-ins whose notes failed, which were told. */
	private final Set<ModelNotes> failedNotes = Collections.newSetFromMap(new IdentityHashMap<ModelNotes, Boolean>());

	/** @return every plug-in's notes about the model; a plug-in that fails is told, and the others are still asked */
	private List<ModelNote> modelNotes() {
		List<ModelNote> found = new ArrayList<ModelNote>(openingNotes);
		for (EditorPlugins.Added<ModelNotes> plugin : plugins.modelNotes) {
			try {
				found.addAll(plugin.code.notes(context));
			} catch (Exception | LinkageError e) {
				if (failedNotes.add(plugin.code)) { // once: the notes are asked again at each change of the model
					context.failed(e);
				}
			}
		}
		return found;
	}

	private void runNoteAction(Runnable action) {
		try {
			action.run();
		} catch (Exception | LinkageError e) {
			context.failed(e);
		}
	}

	// ---- the plug-ins ----

	/** Reads the plug-ins and shows what they add, in the place of what they added before. */
	private void showPlugins() {
		context.forgetPlugins();
		showNote(null, null); // it was the old plug-in's
		for (PluginPage old : pluginPages) {
			old.discard();
		}
		pluginPages.clear();
		boolean again = plugins != null;
		plugins = loadPlugins.get();

		while (sideBar.getTabCount() > OWN_TABS) {
			sideBar.removeTab(sideBar.getTabCount() - 1);
		}
		shownTabs = tabsForThisModel();
		for (EditorPlugins.Added<EditorPanel> tab : forThisModel(plugins.sideBarTabs)) {
			addPluginTab(sideBar, tab);
		}
		if (topTabs != null) {
			topTabs.removeTab(0); // the editor itself, which it may hide
			remove(topTabs);
			topTabs = null;
		} else {
			remove(page);
		}
		List<EditorPlugins.Added<EditorPanel>> above = forThisModel(plugins.tabs);
		if (above.isEmpty()) {
			add(page, BorderLayout.CENTER);
		} else {
			topTabs = new TextTabs(words.get("topTabs"));
			topTabs.setName("topTabs");
			topTabs.addTab(words.get("tabMTheory"), page);
			topTabs.setNameAt(0, "tabMTheory");
			for (EditorPlugins.Added<EditorPanel> tab : above) {
				addPluginTab(topTabs, tab);
			}
			add(topTabs, BorderLayout.CENTER);
		}
		showTools();
		showNotices();
		if (again) {
			tellNodes(context); // their listeners were forgotten with the others
			pluginNode = null; // its panel is the old plug-in's
			parts = null;
			readModel();
			if (tabPanel == null) {
				inspect(shownSelection);
			}
		}
		revalidate();
		repaint();
	}

	/** @return whether the observations can be written at all */
	boolean canSaveEvidence() {
		return knowledgeBase.canSaveEvidence();
	}

	boolean hasUnsavedEvidence() {
		return knowledgeBase.hasUnsavedEvidence();
	}

	boolean saveEvidence() {
		return knowledgeBase.save();
	}

	/**
	 * A model may become of another kind when it is saved: PR-OWL 2's format puts a new model in an ontology. The plug-ins' tabs are
	 * then other ones too, and only then are they made again.
	 */
	private Supplier<Boolean> modelSaver;

	/** @param saver saves the model as <i>File &rsaquo; Save</i> does; it returns null where it can't */
	void setModelSaver(Supplier<Boolean> saver) {
		modelSaver = saver;
	}

	void modelSaved() {
		if (!tabsForThisModel().equals(shownTabs)) {
			showPlugins();
		}
		String left = knowledgeBase.notInSavedModel();
		if (left != null) {
			say(left);
		}
	}

	private List<EditorPlugins.Added<EditorPanel>> tabsForThisModel() {
		List<EditorPlugins.Added<EditorPanel>> all = forThisModel(plugins.sideBarTabs);
		all.addAll(forThisModel(plugins.tabs));
		return all;
	}

	/** @return the tabs that are of use for the model, in the same order; one that can't say isn't among them */
	private List<EditorPlugins.Added<EditorPanel>> forThisModel(List<EditorPlugins.Added<EditorPanel>> tabs) {
		List<EditorPlugins.Added<EditorPanel>> found = new ArrayList<EditorPlugins.Added<EditorPanel>>();
		for (EditorPlugins.Added<EditorPanel> tab : tabs) {
			try {
				if (tab.code.isFor(getModel())) {
					found.add(tab);
				}
			} catch (RuntimeException | LinkageError e) {
				e.printStackTrace(); // the others may still be for it
			}
		}
		return found;
	}

	private void addPluginTab(TextTabs tabs, EditorPlugins.Added<EditorPanel> tab) {
		PluginPage content = new PluginPage(tab, context, words);
		pluginPages.add(content);
		tabs.addTab(tab.name, content);
		tabs.setNameAt(tabs.getTabCount() - 1, tab.id);
	}

	/** Makes the bar again, with the tools that the plug-ins have now. */
	private void showTools() {
		canvas.setTool(null);
		toolPlace.removeAll();
		tools = new InsertToolBar(words, new ToolHost(), () -> controller.getPluginNodeManager().getAllLoadedPluginNodes(),
				plugins.tools);
		Pause.stays(tools); // it pauses by itself: Select goes on working
		tools.setPaused(context.isEditingPaused());
		toolPlace.add(tools, BorderLayout.CENTER);
	}

	private void backToSelect() {
		tools.select();
		canvas.setTool(null);
	}

	/** What the tool bar asks for. */
	private class ToolHost implements InsertToolBar.Host {

		@Override
		public void choose(InsertToolBar.Use use, String hint) {
			canvas.setTool(use);
			status.setText(hint == null ? words.get("ready") : hint);
		}

		@Override
		public void addMFrag() {
			MEBNEditor.this.addMFrag();
		}

		/** The middle of the node goes where the user clicked, or to the nearest place with room. */
		@Override
		public void addNode(Part kind, double x, double y) throws MFragDoesNotExistException {
			Node added = insert(kind, x, y);
			canvas.centre(added, x, y);
			selectOnCanvas(added);
			sayAdded(kind, added);
		}

		@Override
		public void addPluginNode(INodeClassDataTransferObject type, double x, double y) throws Exception {
			Node added = type.getNodeBuilder().buildNode();
			context.addNode(added, x, y);
			status.setText(words.get("nodeAdded", added.getName(), controller.getCurrentMFrag().getName()));
		}

		@Override
		public void use(EditorTool tool, double x, double y) throws MEBNException {
			tool.use(context, x, y);
		}

		@Override
		public void deleteSelected() {
			canvas.DeleteSelectedShape();
			canvas.requestFocus(); // so that the arrows and the shortcuts go on working on the nodes
		}
	}

	/** @return a node's name without arguments; a context node has only an internal one, so its text on the canvas */
	private String shortName(Node node) {
		Part part = Part.of(node);
		String label = Part.label(node, words);
		int arguments = label.indexOf('(');
		return part == Part.RESIDENT || part == Part.INPUT ? arguments < 0 ? label : label.substring(0, arguments)
				: part == Part.VARIABLE ? node.getName() : label;
	}

	/** Adds a node, which is one step of <i>Undo</i>. */
	private Node insert(Part kind, double x, double y) throws MFragDoesNotExistException {
		boolean forGood = controller.isEditedForGood();
		Node added = create(kind, x, y);
		String name = kind == Part.INPUT ? words.get("stepNewInput")
				: kind == Part.CONTEXT ? words.get("stepNewContext") : words.get("stepNewNode", shortName(added));
		addedStep(Collections.singletonList(added), name, addedText(kind, added), forGood);
		return added;
	}

	private Node create(Part kind, double x, double y) throws MFragDoesNotExistException {
		switch (kind) {
		case RESIDENT:
			return controller.insertResidentNode(x, y);
		case INPUT:
			return controller.insertInputNode(x, y);
		case CONTEXT:
			return controller.insertContextNode(x, y);
		case VARIABLE:
			return controller.insertOrdinaryVariable(x, y);
		default:
			throw new IllegalArgumentException(kind.name());
		}
	}

	/** Only a resident node and a variable have a name yet; the others are named by what they say. */
	private void sayAdded(Part kind, Node added) {
		canvas.offerUndo(addedText(kind, added));
	}

	private String addedText(Part kind, Node added) {
		return words.get("nodeAdded",
				kind == Part.RESIDENT || kind == Part.VARIABLE ? Part.label(added, words) : words.get(kind.key),
				controller.getCurrentMFrag().getName());
	}

	/** Makes a step of what was just added to the current MFrag. */
	private void addedStep(List<?> elements, String name, String said, boolean forGood) {
		MFrag mfrag = controller.getCurrentMFrag();
		KeptElements kept = KeptElements.added(controller.getModel(), elements);
		if (kept.isRestorable()) {
			controller.keepSteps(forGood);
			elementStep(mfrag, elements, name, said, kept::delete, kept::restore);
		}
	}

	/**
	 * Takes nodes and arcs out of the current MFrag: a step of <i>Undo</i>, but for those that hold a plug-in's node.
	 *
	 * @return whether it is a step, and the status line offers to take it back
	 */
	private boolean remove(List<?> elements, String name, String said) {
		MFrag mfrag = controller.getCurrentMFrag();
		if (dock.hasTyped() && elements.stream().anyMatch(one -> one == dock.getTable().getNode())) {
			dock.getTable().keep(); // so that Undo has what was typed
		}
		KeptElements kept = KeptElements.keep(controller.getModel(), elements);
		boolean step = kept.isRestorable();
		if (step) {
			boolean forGood = controller.isEditedForGood();
			controller.editElsewhere(kept::delete);
			controller.keepSteps(forGood);
		} else {
			elements.forEach(controller::deleteSelected);
		}
		canvas.update();
		canvas.setShapeStateAll(UShape.STATE_NONE, null);
		controller.unselectAll();
		if (step) {
			elementStep(mfrag, elements, name, said, kept::restore, kept::delete);
			canvas.offerUndo(said);
		} else {
			status.setText(said);
		}
		return step;
	}

	/** A step that puts nodes and arcs back, or takes them out: it opens their MFrag and selects the nodes that are there. */
	ChangeStep elementStep(MFrag mfrag, List<?> elements, String name, String said, Runnable back, Runnable forth) {
		return elementStep(mfrag, elements, elements, name, said, back, forth);
	}

	/** @param goes those of the elements that the change takes out or puts back */
	private ChangeStep elementStep(MFrag mfrag, List<?> elements, List<?> goes, String name, String said, Runnable back,
			Runnable forth) {
		ChangeStep added = new ChangeStep(name, said, mfrag, () -> redrawn(mfrag, goes, back), () -> redrawn(mfrag, goes, forth), (step, undone) -> {
			restored(step, undone);
			List<Node> there = mfrag.getNodes().stream().filter(node -> elements.stream().anyMatch(one -> one == node))
					.collect(Collectors.toList());
			canvas.quietly(() -> {
				canvas.resetGraph();
				if (!there.isEmpty()) {
					selectOnCanvas(there);
				}
			});
		});
		canvas.addStep(added);
		controller.editedByStep();
		return added;
	}

	/** @param elements what the change takes out or puts back */
	private void redrawn(MFrag mfrag, List<?> elements, Runnable change) {
		keepTyped(elements);
		canvas.quietly(() -> {
			open(mfrag); // an arc is taken from the current MFrag
			controller.unselectAll();
		});
		restore(change);
	}

	/**
	 * The table of a node that a step takes out is closed: the node takes the typed text with it, and has it when it comes back.
	 * This adds no step, as it runs inside <i>Undo</i> and <i>Redo</i>.
	 */
	private void keepTyped(Collection<?> elements) {
		if (dock.hasTyped() && elements.stream().anyMatch(one -> one == dock.getTable().getNode())) {
			dock.getTable().getNode().setTableFunction(dock.getTable().getTyped());
		}
	}

	/** Runs a step's change of the model. */
	private void restore(Runnable change) {
		try {
			controller.editElsewhere(change);
		} catch (RuntimeException e) {
			// the model is half changed: no other step can be trusted with it
			SwingUtilities.invokeLater(() -> {
				canvas.forgetSteps();
				status.setText(words.get("undoFailed"));
			});
			context.failed(e);
		}
	}

	private void backToSelectWithEsc() {
		canvasPage.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				"backToSelect");
		canvasPage.getActionMap().put("backToSelect", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			/** Only while a tool is on: otherwise Esc is for whoever else wants it. */
			@Override
			public boolean isEnabled() {
				return canvas.tool != null;
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				backToSelect();
			}
		});
	}

	private void useTool(InsertToolBar.Use tool, double x, double y) {
		if (context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return;
		}
		try {
			tool.at(x, y);
		} catch (Exception | LinkageError e) {
			context.failed(e);
		}
	}

	/** Adds an arc, or says why it can't be there. */
	private void addArc(Node from, Node to) {
		if (context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return;
		}
		String problem = Arcs.problem(from, to, controller.getCurrentMFrag(), words);
		if (problem != null) {
			status.setText(problem);
			return;
		}
		boolean forGood = controller.isEditedForGood();
		Edge arc = new Edge(from, to);
		try {
			controller.insertEdge(arc);
		} catch (Exception e) {
			context.failed(e);
			return;
		}
		canvas.update();
		String said = words.get("arcAdded", Part.label(from, words), Part.label(to, words));
		addedStep(Collections.singletonList(arc), words.get("stepArc", shortName(from), shortName(to)), said, forGood);
		selectOnCanvas(to); // the arc changes the child: its table has another parent
		canvas.offerUndo(said);
	}

	/** @param cut whether the nodes go to the clipboard, which keeps their tables */
	private boolean deleteFromCanvas(List<UShape> shapes, boolean cut, String cutName, String cutSaid) {
		if (context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return false;
		}
		if (shapes.isEmpty()) {
			status.setText(words.get("nothingToDelete"));
			return false;
		}
		List<Object> elements = new ArrayList<Object>();
		String name = null;
		for (UShape shape : shapes) {
			if (shape instanceof UShapeLine) {
				Edge arc = ((UShapeLine) shape).getEdge();
				elements.add(0, arc); // before the nodes, which take their arcs with them
				name = words.get("arcName", Part.label(arc.getOriginNode(), words), Part.label(arc.getDestinationNode(), words));
			} else {
				elements.add(shape.getNode());
				name = Part.label(shape.getNode(), words);
			}
		}
		// one question for all of them
		String question = deletionQuestion(elements.size() == 1 ? words.get("deleteNodeQuestion", name)
				: words.get("deleteManyQuestion", elements.size()), elements, cut);
		if (question != null && !confirmed(question)) {
			return false;
		}
		String step = cut ? cutName
				: elements.size() > 1 ? words.get("stepDeletionMany", elements.size())
						: elements.get(0) instanceof Edge ? words.get("stepDeletionArc",
								shortName(((Edge) elements.get(0)).getOriginNode()),
								shortName(((Edge) elements.get(0)).getDestinationNode()))
								: words.get("stepDeletion", shortName((Node) elements.get(0)));
		String said = cut ? cutSaid
				: elements.size() == 1 ? words.get("deleted", name) : words.get("deletedMany", elements.size());
		remove(elements, step, withObservations(said, observationsOf(elements)));
		return true;
	}

	/**
	 * @return the question before these are deleted; null when nothing that somebody wrote or observed is lost, and no formula or
	 *         input node that stays uses them
	 */
	private String deletionQuestion(String opening, Collection<?> elements, boolean cut) {
		String lost = lossOf(elements, cut);
		String formulas = FormulaQuestion.about(elements); // arcs aren't in formulas
		// a plug-in's node always asks: it can't be put back, and the list of steps goes with it
		Object plugin = elements.stream().filter(one -> one instanceof IPluginNode).findFirst().orElse(null);
		if (plugin == null && formulas != null) {
			formulas = withUndo(formulas);
		}
		if (lost == null && plugin == null && formulas == null) {
			return null;
		}
		// with formulas, their part ends the question, and says that Undo brings everything back
		String end = plugin != null ? "\n" + words.get("cantUndoPlugin", Part.label((Node) plugin, words))
				: formulas == null ? "\n" + words.get("undoBringsBack") : "";
		return opening + (lost == null ? "" : "\n" + lost) + end + (formulas == null ? "" : "\n\n" + formulas);
	}

	/** @return the question about formulas and arguments, ending in what is true here: <i>Undo</i> brings everything back */
	private String withUndo(String question) {
		ResourceBundle shared = ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());
		return question.replace(shared.getString("deleteAndShorten"), words.get("undoBringsBack"))
				.replace(shared.getString("deleteAndRepair"), words.get("repairUndo"));
	}

	/**
	 * A deletion can't be undone (#4769).
	 *
	 * @param cut whether the tables of these nodes are kept, to be pasted back
	 * @return in lines, the tables that somebody wrote and the observations that go with these nodes, and the tables of the nodes
	 *         that stay and name one of them; null when there are none
	 */
	private String lossOf(Collection<?> elements, boolean cut) {
		Set<Object> gone = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()); // nodes with one name are equal
		gone.addAll(elements);
		List<String> own = new ArrayList<String>();
		Set<String> users = new LinkedHashSet<String>(); // of all of them: each is named once
		for (Object element : elements) {
			if (!(element instanceof ResidentNode)) {
				continue;
			}
			ResidentNode node = (ResidentNode) element;
			String table = node.getTableFunction();
			// text that isn't applied yet is in no clipboard, so a cut loses it too
			boolean typed = dock.hasTyped() && dock.getTable().getNode() == node;
			boolean written = typed || !cut && table != null && !table.trim().isEmpty()
					&& !nodeEdits.getNumbers().hasStartingDistribution(node);
			int found = evidence.of(node).size();
			if (written || found > 0) {
				String observations = found == 0 ? null : words.count("lostObservations", found);
				String key = NodeEdits.isNumber(node) ? "lostDistribution" : "lostTable";
				own.add(!written ? words.get("lostObserved", Part.label(node, words), observations)
						: found == 0 ? words.get(key, Part.label(node, words))
								: words.get(key + "AndObserved", Part.label(node, words), observations));
			}
			nodeEdits.getNumbers().tablesNaming(node).stream().filter(child -> !gone.contains(child))
					.forEach(child -> users.add(child.getName()));
		}
		if (own.isEmpty() && users.isEmpty()) {
			return null;
		}
		List<String> lines = new ArrayList<String>(own);
		if (lines.size() > LONGEST_LOSS) { // a dialog doesn't scroll
			int more = lines.size() - LONGEST_LOSS + 1;
			lines.subList(LONGEST_LOSS - 1, lines.size()).clear();
			lines.add(words.get("andMoreLost", more));
		}
		if (!lines.isEmpty()) {
			lines.add(0, words.get("youLose"));
		}
		if (!users.isEmpty()) { // after the cut to size, so that it is never left out
			List<String> names = new ArrayList<String>(users);
			lines.add(words.get("tablesUse", names.size() <= NAMED_USERS ? String.join(", ", names)
					: words.get("someAndMore", String.join(", ", names.subList(0, NAMED_USERS)), names.size() - NAMED_USERS)));
		}
		return String.join("\n", lines);
	}

	/** @return how many observations go when these elements are deleted */
	private int observationsOf(Collection<?> elements) {
		int found = 0;
		for (Object element : elements) {
			found += element instanceof ResidentNode ? evidence.of((ResidentNode) element).size() : 0;
		}
		return found;
	}

	/** Says how many observations went with what was deleted or cut: a paste doesn't bring them back. */
	private String withObservations(String text, int observations) {
		return observations == 0 ? text : text + " " + words.count("observationsGone", observations);
	}

	/**
	 * Copies the selected nodes, and with a cut deletes them. A plug-in's node can't be copied: a copy leaves it out, and a cut
	 * does nothing, because the node would be lost.
	 */
	private void copyNodes(boolean cut) {
		if (cut && context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return;
		}
		List<Node> nodes = new ArrayList<>();
		List<UShape> shapes = new ArrayList<>();
		String plugins = null;
		for (UShape shape : canvas.getSelectedShapes()) {
			if (shape instanceof UShapeLine || shape.getNode() == null) {
				continue;
			}
			if (NodeClipboard.canCopy(shape.getNode())) {
				nodes.add(shape.getNode());
				shapes.add(shape);
			} else {
				String name = Part.label(shape.getNode(), words);
				plugins = plugins == null ? name : plugins + ", " + name;
			}
		}
		if (plugins != null && (cut || nodes.isEmpty())) {
			status.setText(words.get(cut ? "cantCut" : "cantCopy", plugins));
			return;
		}
		if (nodes.isEmpty()) {
			status.setText(words.get("nothingToCopy"));
			return;
		}
		String name = Part.label(nodes.get(0), words);
		NodeClipboard copied = new NodeClipboard(controller.getCurrentMFrag(), nodes, canvas::centreOf);
		String said = nodes.size() == 1 ? words.get(cut ? "cut" : "copied", name)
				: words.get(cut ? "cutMany" : "copiedMany", nodes.size());
		String step = nodes.size() == 1 ? words.get("stepCut", shortName(nodes.get(0))) : words.get("stepCutMany", nodes.size());
		if (cut && !deleteFromCanvas(shapes, true, step, said)) {
			return; // the user said no: the clipboard keeps what it had
		}
		InternalClipboard.getInstance().putToClipboard(copied);
		if (!cut) {
			status.setText(plugins == null ? said : said + " " + words.get("cantCopy", plugins));
		}
	}

	/** Pastes at the pointer, or a little beside the originals when it isn't over the canvas; then each node finds a free place. */
	private void pasteNodes() {
		MFrag mfrag = controller.getCurrentMFrag();
		Object held = InternalClipboard.getInstance().getFromClipboard();
		if (context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return;
		}
		if (!(held instanceof NodeClipboard) || mfrag == null) {
			status.setText(words.get("nothingToPaste"));
			return;
		}
		NodeClipboard copied = (NodeClipboard) held;
		if (!copied.isFrom(controller.getModel())) {
			status.setText(words.get("pasteOtherModel"));
			return;
		}
		String missing = copied.parentsMissingIn(mfrag).stream().map(node -> Part.label(node, words)).collect(Collectors.joining(", "));
		Point pointer = canvas.getMousePosition(), corner = copied.corner();
		Map<Node, Point> pasted;
		boolean forGood = controller.isEditedForGood();
		try {
			pasted = pointer == null ? copied.paste(controller, BESIDE, BESIDE)
					: copied.paste(controller, pointer.x - corner.x, pointer.y - corner.y);
		} catch (Exception e) {
			context.failed(e);
			canvas.update(); // it shows what is in the model now
			return;
		}
		canvas.centre(pasted);
		canvas.setShapeStateAll(UShape.STATE_NONE, null);
		controller.unselectAll();
		Rectangle all = null;
		for (Node node : pasted.keySet()) {
			UShape shape = canvas.getNodeUShape(node);
			shape.setState(UShape.STATE_SELECTED, null);
			controller.selectNode(node);
			all = all == null ? new Rectangle(shape.getBounds()) : all.union(shape.getBounds());
		}
		canvas.scrollRectToVisible(all);
		String said = pasted.size() == 1 ? words.get("pasted", Part.label(pasted.keySet().iterator().next(), words))
				: words.get("pastedMany", pasted.size(), mfrag.getName());
		String whole = missing.isEmpty() ? said : said + " " + words.get("parentsMissing", missing); // their tables may name them
		addedStep(copied.getAdded(), pasted.size() == 1 ? words.get("stepPaste", shortName(pasted.keySet().iterator().next()))
				: words.get("stepPasteMany", pasted.size()), whole, forGood);
		canvas.offerUndo(whole);
	}

	private static final int BESIDE = 24;

	private void showNotices() {
		notices.removeAll();
		for (Map.Entry<String, EditorPlugins.ClassicOnly> plugin : plugins.classicOnly.entrySet()) {
			if (!ClassicOnlyNotice.isDismissed(plugin.getKey())) {
				ClassicOnlyNotice[] line = new ClassicOnlyNotice[1];
				line[0] = new ClassicOnlyNotice(words, plugin.getKey(), plugin.getValue(),
						openClassic == null ? null : this::openInClassic, () -> takeOut(line[0]));
				notices.add(line[0]);
			}
		}
	}

	private void takeOut(ClassicOnlyNotice line) {
		notices.remove(line);
		notices.revalidate();
		notices.repaint();
		tree.getTree().requestFocusInWindow(); // the button that was pressed is gone
	}

	private void openInClassic() {
		if (waits()) {
			return;
		}
		try {
			openClassic.run();
		} catch (EngineBusyException e) {
			status.setText(e.getMessage()); // it says what is using the engine
		}
	}

	/** @return the plug-in's section for the knowledge base in use, or null */
	private KnowledgeBaseSection knowledgeBaseSection() {
		KnowledgeBase used = controller.getModelController().getKnowledgeBaseInUse();
		if (used != null) {
			for (EditorPlugins.Added<KnowledgeBaseSection> section : plugins.knowledgeBaseSections) {
				try {
					if (section.code.isFor(used)) {
						return section.code;
					}
				} catch (RuntimeException | LinkageError e) {
					e.printStackTrace(); // the next one may be for it
				}
			}
		}
		return null;
	}

	/** Says once, when the window of an example with evidence shows, that it has some; <i>Show</i> opens the menu. */
	private void sayExampleHasEvidence() {
		if (!saidExample && isShowing() && !knowledgeBase.exampleSets().isEmpty()) {
			saidExample = true;
			SwingUtilities.invokeLater(() -> {
				String moved = words.get("nodesMovedApart"); // still true: saving writes the new places
				String said = words.get("exampleHasEvidence");
				status.setText(status.getText().equals(moved) ? moved + " " + said : said, words.get("show"),
						() -> header.knowledgeBase.doClick());
			});
		}
	}

	/** The question to try of the example that was opened, until it is asked; null without one. */
	private transient ExampleQuestion exampleQuestion;
	private boolean lookedForQuestion;
	/** Whether a click has filled the form with it, so that its entities are there to be looked for. */
	private boolean usedQuestion;

	/**
	 * Offers the question that the example comes with (#4747): the MFrag of its node opens, and <i>Ask</i> beside it where
	 * there is room.
	 */
	private void offerExampleQuestion() {
		if (lookedForQuestion || !isShowing()) {
			return;
		}
		OpenedExample example;
		try {
			example = OpenedExample.of(this);
		} catch (LinkageError olderCore) { // a Core that doesn't say which example it opened
			return;
		}
		if (example == null) {
			return;
		}
		lookedForQuestion = true;
		ExampleQuestion question = ExampleQuestion.of(example.getFile(), words.getLocale());
		SwingUtilities.invokeLater(() -> {
			ResidentNode node = question == null ? null : residentNode(question.node);
			if (node == null) {
				return;
			}
			exampleQuestion = question;
			showMFrag(node.getMFrag());
			if (queryPanel != null) {
				suggestQuestion();
			}
			if (getWidth() >= UIScale.scale(1000)) {
				openAsk(); // the keys go to the question
			}
			SwingUtilities.invokeLater(canvas::zoomToFit); // all of the MFrag, in what the panel left of the canvas
		});
	}

	private ResidentNode residentNode(String name) {
		for (ResidentNode node : evidence.nodes()) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		return null;
	}

	/** Puts the example's question above the form of <i>Ask</i>. */
	private void suggestQuestion() {
		ExampleQuestion question = exampleQuestion;
		if (question == null) {
			return;
		}
		KnowledgeBaseMenu.ExampleSet set = setOf(question.evidence);
		queryPanel.suggest(question.text, set == null ? "" : words.get("askLoads", set.name()),
				() -> stands(question), () -> useQuestion(question));
	}

	/**
	 * Whether the question can be taken up: its node is there, its evidence can be loaded (not after <i>Save as</i>, when the
	 * model is the user's), and after a click no entity of it was renamed or deleted. With no entity left, as after
	 * <i>Clear</i>, a click brings them back.
	 */
	private boolean stands(ExampleQuestion question) {
		return residentNode(question.node) != null && (question.evidence == null || setOf(question.evidence) != null)
				&& (!usedQuestion || entities.count() == 0 || hasEntities(question));
	}

	private boolean hasEntities(ExampleQuestion question) {
		return question.arguments.stream().allMatch(name -> entities.find(name) != null);
	}

	private KnowledgeBaseMenu.ExampleSet setOf(File file) {
		for (KnowledgeBaseMenu.ExampleSet set : knowledgeBase.exampleSets()) {
			try {
				if (file != null && set.file().getCanonicalFile().equals(file)) {
					return set;
				}
			} catch (IOException e) {
				Debug.println(getClass(), "Could not find " + set.file(), e);
			}
		}
		return null;
	}

	/** Loads the question's evidence and fills the form in. It doesn't ask, so that people see what a question is made of. */
	private void useQuestion(ExampleQuestion question) {
		if (question.evidence != null) {
			KnowledgeBaseMenu.ExampleSet set = setOf(question.evidence);
			if (set != null) {
				knowledgeBase.loadSet(set);
			}
			queryPanel.refresh();
			// the form is filled only with the evidence loaded: not if the user kept theirs or the file couldn't be read
			if (set == null || !knowledgeBase.holds(set.file())) {
				return;
			}
		}
		ResidentNode node = residentNode(question.node);
		if (node != null && hasEntities(question)) {
			queryPanel.setQuestion(node, question.arguments);
			usedQuestion = true;
			queryPanel.focusAsk();
		}
	}

	/** @return the menu of the header's <i>Knowledge base</i> button */
	JPopupMenu knowledgeBaseMenu() {
		readModel(); // the button says the same as the menu
		return knowledgeBase.menu();
	}

	/** Loads, saves and clears evidence, for tests. */
	KnowledgeBaseMenu getKnowledgeBase() {
		return knowledgeBase;
	}

	EvidenceTree getEvidenceTree() {
		return evidenceTree;
	}

	/** Shows what went wrong instead of a dialog, for tests. */
	void setWarn(Consumer<String> warn) {
		this.warn = warn;
	}

	/** Shows a warning when what runs now, such as saving a file, is done. */
	void warnLater(String text) {
		SwingUtilities.invokeLater(() -> warn.accept(text));
	}

	/** Turns everything off that would change the model, here and in the plug-ins, or turns it on again (#2880). */
	void setEditingPaused(boolean paused) {
		context.setEditingPaused(paused);
		String why = paused ? words.get("whenReady") : null;
		tree.setPaused(why);
		variableTree.setPaused(why);
		entityTree.setPaused(why);
		evidenceTree.getTree().setPaused(why);
		dock.setPaused(why);
		header.setPaused(why);
		Pause.apply(notices, why);
		Pause.apply(centre, why); // the page of an empty model; the canvas has no controls
		if (shownContent != null && shownContent != queryPanel) {
			Pause.apply(shownContent, why);
			if (!paused && tabPanel != null) {
				tabPanel.refresh();
			}
		}
		if (!paused) {
			readModel();
			if (parts != null && shownContent == parts) {
				parts.refresh(); // a condition that became right meanwhile goes into the model now
			}
		}
		if (paused) {
			backToSelect();
			status.setText(words.get("editingPaused"));
		} else if (words.get("editingPaused").equals(status.getText())) { // nothing newer is said
			status.setText(words.get("ready"));
		}
		tools.setPaused(paused);
		arrange.setEnabled(!paused);
		arrange.setToolTipText(words.get(paused ? "whenReady" : "arrangeHint"));
	}

	/** @return the canvas that the program's <i>Edit</i> menu works on now; null while another view shows, or when there is no MFrag */
	GraphPane getEditableCanvas() {
		return header.views.getSelectedIndex() == 0 && controller.getCurrentMFrag() != null ? canvas : null;
	}

	/** The model goes to another editor: its nodes forget this one. Don't use this editor after it. */
	void leaveModel() {
		tellNodes(null);
	}

	// ---- the probability table ----

	/** Opens a resident node's table under the canvas, with its MFrag above it. */
	void openTable(ResidentNode node) {
		if (!dock.open(node)) {
			return;
		}
		if (isMap()) {
			header.views.setSelectedIndex(0); // the table is under the canvas
		}
		if (node.getMFrag() != controller.getCurrentMFrag() || controller.getSelection() != node) {
			canvas.quietly(() -> open(node));
		}
		dock.showSelection(controller.getSelection());
		focus(dock.getTable().getScript());
		SwingUtilities.invokeLater(this::showNodeOfTable);
	}

	/** Keeps the node above its table: the canvas gets lower when the table opens, the border is dragged or the window gets smaller. */
	private void showNodeOfTable() {
		TablePanel table = dock.getTable();
		UShape shape = table == null || controller.getSelection() != table.getNode() ? null : canvas.getNodeUShape(table.getNode());
		if (shape != null) {
			canvas.scrollRectToVisible(new Rectangle(shape.getBounds()));
		}
	}

	/** The node is gone, and its table with it. */
	private void closeTableOf(ResidentNode node) {
		if (dock.getTable() != null && dock.getTable().getNode() == node) {
			dock.closeNow();
		}
	}

	/** What the table asks for. */
	private class TableHost implements TableDock.Host {

		@Override
		public boolean edit(Runnable change, String said) {
			ResidentNode node = dock.getTable().getNode();
			String step = words.get(NodeEdits.isNumber(node) ? "stepDistribution" : "stepTable", node.getName());
			return partHost.editNode(node, step, null, change, said);
		}

		@Override
		public void say(String text) {
			MEBNEditor.this.say(text);
		}

		@Override
		public void go(ResidentNode node) {
			canvas.quietly(() -> open(node));
			focus(canvas); // the link is gone
		}

		@Override
		public TableDock.Typed ask(String node, String problem) {
			return askAboutTable.apply(node, problem);
		}

		@Override
		public void closed() {
			focus(canvas);
		}
	}

	/** @return whether the table has text that isn't in the model yet */
	boolean hasTypedInTables() {
		return dock.hasTyped();
	}

	/**
	 * Puts the text that is typed in the table in the model, which is about to be saved. Text with a problem goes too: the file can hold it,
	 * and leaving it out would lose it.
	 */
	void applyTables() {
		if (dock.hasTyped() && dock.getTable().keep()) {
			String node = dock.getTable().getNode().getName();
			SwingUtilities.invokeLater(() -> say(words.get("tableKept", node))); // after what the saving says
		}
	}

	/**
	 * Asks what to do with the text typed in the table that isn't in the model yet, if there is any, and does it. It is
	 * for a model that moves to another window; when this one closes, the main window asks about all changes at once.
	 *
	 * @return whether the model may leave; if not, nothing has changed
	 */
	boolean mayLeave() {
		return dock.leave();
	}

	/** @param problem why it can't be applied, or null. @param canDiscard whether what was typed can be left out: the table would still show it */
	private TableDock.Typed askAboutTable(String node, String problem, boolean canDiscard) {
		JOptionPane pane = tableQuestion(node, problem, canDiscard);
		JDialog dialog = pane.createDialog(this, words.get("tablesTitle"));
		dialog.setName("tablesQuestion");
		dialog.setVisible(true); // until it is answered
		dialog.dispose();
		return words.get("tablesApply").equals(pane.getValue()) ? TableDock.Typed.APPLY
				: words.get("tablesDiscard").equals(pane.getValue()) ? TableDock.Typed.DISCARD : TableDock.Typed.CANCEL; // also Esc
	}

	/** @return the question about the text in a node's table */
	JOptionPane tableQuestion(String node, String problem, boolean canDiscard) {
		List<Object> lines = new ArrayList<Object>();
		lines.add(Look.plain(words.get("tableTyped", node)));
		List<Object> answers = new ArrayList<Object>();
		if (problem == null) {
			answers.add(words.get("tablesApply"));
		} else {
			lines.add(Look.plain(words.get("tableCantApply")));
			JTextArea reason = Look.wrapped(problem);
			reason.setColumns(40);
			reason.setSize(reason.getPreferredSize()); // it is as high as its lines at this width
			lines.add(reason);
		}
		if (canDiscard) {
			answers.add(words.get("tablesDiscard"));
		}
		answers.add(words.get("cancel"));
		return new JOptionPane(lines.toArray(), JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null, answers.toArray(),
				problem == null ? answers.get(0) : words.get("cancel"));
	}

	/**
	 * Closes the windows it opened and lets go of what would keep it in memory. The text in the table windows
	 * is lost: see {@link #hasTypedInTables}. Don't use the editor after it.
	 */
	void close() {
		if (closed) {
			return;
		}
		closed = true;
		seconds.stop();
		if (run != null) {
			run.forget(); // the engine goes on until it can stop, and no other question starts before that
		}
		classic.close();
		beliefs.forget();
		installed.removeListener(reloaded);
		context.forgetPlugins();
		for (PluginPage page : pluginPages) {
			page.discard();
		}
		pluginPages.clear();
		leaveModel();
	}

	private void tellNodes(EditorContext context) {
		for (MFrag mfrag : getModel().getDomainMFragList()) {
			for (Node node : mfrag.getNodes()) {
				PluginContext.setContext(node, context);
			}
		}
	}

	/** What the plug-ins ask for through their context. */
	private class PluginHost implements PluginContext.Host {

		@Override
		public void show(MFrag mfrag) {
			toCanvas();
			canvas.quietly(() -> showMFrag(mfrag));
		}

		/** A plug-in's tab above the editor, the map or an answer may be in front. */
		private void toCanvas() {
			if (topTabs != null) {
				topTabs.setSelectedIndex(0);
			}
			header.views.setSelectedIndex(0);
		}

		@Override
		public void select(Node node) {
			if (node != null && mfragOf(node) != null) {
				toCanvas();
				canvas.quietly(() -> open(node));
			}
		}

		@Override
		public void changed(Node added) {
			controller.editedElsewhere();
			if (added != null) {
				toCanvas(); // or the new node would be selected behind the map
				canvas.quietly(() -> {
					canvas.update();
					selectOnCanvas(added);
				});
			} // else the canvas is drawn again with the rest, after this event
		}

		@Override
		public void openTable(ResidentNode node) {
			if (!waits()) {
				MEBNEditor.this.openTable(node);
			}
		}

		@Override
		public void say(String text) {
			status.setText(text);
		}

		@Override
		public void showEntities() {
			for (int tab = 0; tab < sideBar.getTabCount(); tab++) {
				if (sideBar.getComponentAt(tab) == entityTree) {
					sideBar.setSelectedIndex(tab);
				}
			}
			focus(entityTree); // the button that was pressed may be gone
		}

		@Override
		public Point middle() {
			Rectangle shown = canvas.getVisibleRect();
			return UCanvas.toModelHitPoint(canvas, (int) shown.getCenterX(), (int) shown.getCenterY());
		}

		@Override
		public void note(String lead, String text) {
			if (lead != null) {
				toCanvas(); // the note is there, and it must not be missed
			}
			showNote(lead, text);
		}
	}

	/** Shows a plug-in's note between the tools and the MFrag's name, in the place of the one before it; none if lead is null. */
	private void showNote(String lead, String text) {
		notePlace.removeAll();
		if (lead != null) {
			notePlace.add(new Note(words, lead, text, () -> {
				showNote(null, null);
				canvas.requestFocusInWindow(); // the button that was pressed is gone
			}), BorderLayout.CENTER);
		}
		notePlace.revalidate();
		notePlace.repaint();
	}

	/** What the nodes on the canvas ask for. */
	private final transient MFragNodeShape.Host nodeHost = new MFragNodeShape.Host() {

		@Override
		public void openHome(ResidentNode node) {
			open(node);
		}

		@Override
		public boolean canMove() {
			return !isPaused();
		}

		@Override
		public void nodeMoved() {
			canvas.forgetOffer();
			canvas.keepPlaces();
		}

		@Override
		public void nodePressed() {
			canvas.pressed = canvas.spots();
		}

		@Override
		public void nodeReleased() {
			canvas.released();
		}

		@Override
		public void nodeDropped(MFragNodeShape shape) {
			canvas.dropped(shape);
		}

		/** The new name is typed in the tree, so the tree must be there. */
		@Override
		public void fillMenu(JPopupMenu menu, Node node) {
			tree.fillMenu(menu, node);
			for (Component item : menu.getComponents()) {
				if ("menuRename".equals(item.getName())) {
					JMenuItem rename = (JMenuItem) item;
					for (ActionListener inTree : rename.getActionListeners()) {
						rename.removeActionListener(inTree);
					}
					rename.addActionListener(e -> renameInTree(node));
				}
			}
			JMenuItem colour = new JMenuItem(words.get("colour"));
			colour.setName("menuColour");
			colour.addActionListener(e -> openAppearance());
			menu.insert(colour, menu.getComponentCount() > 1 ? 1 : 0); // after the name, away from Delete
			if (menu.getComponentCount() == 2) { // a node that has no name to change
				menu.insert(new JPopupMenu.Separator(), 1);
			}
		}
	};

	/**
	 * A file gets the nodes where the user sees them, in every MFrag that was shown.
	 *
	 * @return puts the model back as it was, for a save that failed
	 */
	Runnable writeShownPlaces() {
		return canvas.shown.writeToModel();
	}

	private void renameInTree(Node node) {
		sideBar.setSelectedIndex(0);
		openList(true);
		tree.rename(node);
	}

	/** Gives what is dropped on the canvas to the plug-ins. */
	private class Drops extends TransferHandler {

		private static final long serialVersionUID = 1L;

		@Override
		public boolean canImport(TransferSupport support) {
			return support.isDrop() && context.canDrop(support.getDataFlavors());
		}

		@Override
		public boolean importData(TransferSupport support) {
			if (!canImport(support)) {
				return false;
			}
			return drop(support.getTransferable(), support.getDropLocation().getDropPoint());
		}
	}

	/** @param where as Swing gives it, which is unlike a mouse event's place on a canvas that is zoomed */
	boolean drop(Transferable data, Point where) {
		Point place = UCanvas.toModelHitPoint(canvas, where.x, where.y);
		return context.drop(data, place.getX(), place.getY());
	}

	/** What an MFrag has: "1 resident · 2 inputs · 2 context nodes · 3 variables". */
	private String summary(MFrag mfrag) {
		int variables = mfrag.getOrdinaryVariableList().size();
		int residents = mfrag.getResidentNodeList().size();
		int inputs = mfrag.getInputNodeList().size();
		int contexts = mfrag.getContextNodeList().size();
		List<String> parts = new ArrayList<String>();
		add(parts, "residents", residents);
		add(parts, "inputs", inputs);
		add(parts, "contexts", contexts);
		add(parts, "variables", variables);
		add(parts, "others", ModelTree.nodesOf(mfrag).size() - residents - inputs - contexts);
		return parts.isEmpty() ? words.get("mfragEmpty") : String.join(" \u00b7 ", parts);
	}

	private void add(List<String> parts, String key, int n) {
		if (n > 0) {
			parts.add(words.count(key, n));
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (columns != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
		if (queryPanel != null && queryPanel.getParent() == null) { // Ask is closed, and no change of the theme reaches it (#4819)
			SwingUtilities.updateComponentTreeUI(queryPanel);
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		canvasPage.setBackground(palette.canvas());
		canvasScroll.setBorder(BorderFactory.createEmptyBorder());
		canvasScroll.getViewport().setBackground(palette.canvas());
		title.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(14), UIScale.scale(20), UIScale.scale(8),
				UIScale.scale(20)));
		arrangePlace.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), 0, 0, UIScale.scale(18)));
	}

	// ---- for the tests ----

	EditorController getController() {
		return controller;
	}

	Canvas getCanvas() {
		return canvas;
	}

	/** @return the <i>Variables</i> tab, for tests */
	ModelTree getVariableTree() {
		return variableTree;
	}

	EntityTree getEntityTree() {
		return entityTree;
	}

	ModelTree getModelTree() {
		return tree;
	}

	BeliefsView getBeliefs() {
		return beliefs;
	}

	EditorColumns getColumns() {
		return columns;
	}

	SidePanel getInspector() {
		return inspector;
	}

	PluginContext getContext() {
		return context;
	}

	TextTabs getSideBar() {
		return sideBar;
	}

	TextTabs getTopTabs() {
		return topTabs;
	}

	/** @return the map, also while another view shows */
	MapView getMap() {
		return map;
	}

	ClassicViews getClassicViews() {
		return classic;
	}

	/** @return what the plug-ins add; other objects after a reload */
	EditorPlugins getPlugins() {
		return plugins;
	}

	/** Answers a dialog of a load instead of the user, for tests. */
	void setShowDialog(Consumer<LoadDialog> showDialog) {
		this.showDialog = showDialog;
	}

	void setConfirm(Predicate<String> confirm) {
		this.confirm = confirm;
	}

	/** @param ask is given the node's name, and why its table can't be applied or null */
	void setAskAboutTable(BiFunction<String, String, TableDock.Typed> ask) {
		askAboutTable = ask;
	}

	/** @return the canvas and the table under it, for tests */
	TableDock getDock() {
		return dock;
	}

	void setAskToApply(Function<String, TableDock.Typed> ask) {
		askToApply = ask;
	}

	/** Counts the milliseconds of a question, for tests. */
	void setClock(LongSupplier clock) {
		this.clock = clock;
	}

	/** @return the <i>Ask a question</i> panel; null before it is opened first */
	QueryPanel getQueryPanel() {
		return queryPanel;
	}

	/** @return whether that panel is in the inspector's place */
	boolean isAsking() {
		return asking;
	}

	Header getHeader() {
		return header;
	}

	/** @return what the editor gave the focus to last, or tried to */
	Component getFocusAskedFor() {
		return focusAskedFor;
	}

	StatusLine getStatus() {
		return status;
	}

	/**
	 * The canvas. It asks for the keyboard's focus when it is drawn again and when a shape is selected. While the user is in
	 * the side bar the focus must stay there.
	 */
	class Canvas extends MEBNGraphPane {

		private static final long serialVersionUID = 1L;

		/** A row of nodes goes on in another one when it is wider than the canvas, but never when it is narrower than this. */
		/** The space between the outermost nodes and the edge of the canvas when an MFrag is opened. */
		private static final int BESIDE_NODES = NodeRows.MARGIN - UShape.GAP;

		private boolean quiet;
		/** How often the focus was asked for, for the tests: they can't take it. */
		int focusRequests;

		Canvas(EditorController controller, JViewport viewport) {
			super(controller, viewport, controller);
		}

		/** MEBN's own kinds have the new shapes; a plug-in's node brings its own. */
		@Override
		public void createNode(Node node) {
			Part part = Part.of(node);
			if (part.colours == null || node instanceof IMEBNPluginNode) {
				super.createNode(node);
				return;
			}
			MFragNodeShape shape = new MFragNodeShape(this, node, words, nodeHost);
			addShape(shape);
			shape.setState(UShape.STATE_SELECTED, null);
		}

		/** Where nodes are shown that had too little room; null while the constructor above this one runs. */
		private final transient ShownPlaces shown = new ShownPlaces();
		/** The nodes of each MFrag that was shown, by the MFrags and nodes themselves: equal ones can be others. */
		private final transient Map<MFrag, Set<Node>> seen = new IdentityHashMap<>();

		/** Draws the model again, with no node over another. */
		@Override
		public void update() {
			placing = true;
			try {
				super.update();
			} finally {
				placing = false;
			}
			MFrag mfrag = controller == null || shown == null ? null : MEBNEditor.this.controller.getCurrentMFrag();
			if (mfrag != null) {
				giveRoom(mfrag);
				readyForTool();
			}
			if (mfrag != opened) {
				opened = mfrag;
				forgetOffer(); // it was about the other one; the steps know their MFrag
				showNodes();
			}
		}

		/** On while the new shapes are at the model's places, where they may not stay. */
		private boolean placing;

		/** The canvas grows for the places the nodes get, and not for those they had before. */
		@Override
		public void fitCanvasSizeToAllUShapes() {
			if (!placing) {
				super.fitCanvasSizeToAllUShapes();
			}
		}

		/** Core asks for more room than a node needs, and also after the program moved it. The canvas ends after the last node here. */
		@Override
		public void onPositionChanged(UShape shape) {
			if (shown != null && shape instanceof INodeHolderShape) {
				fitCanvasSizeToAllUShapes();
			}
		}

		/** The MFrag that {@link #showNodes()} was for. */
		private transient MFrag opened;
		/** On until the window has a size, so that the nodes are shown then. */
		private boolean showNodesLater;

		/**
		 * An MFrag was opened: scrolls to all its nodes, or to their top left corner when they don't fit. The canvas ends after the
		 * last node, so that there is a scroll bar only when there is something to scroll to.
		 */
		private void showNodes() {
			showNodesLater = canvasScroll == null || canvasScroll.getWidth() == 0;
			if (showNodesLater) {
				return;
			}
			JViewport viewport = canvasScroll.getViewport();
			Rectangle nodes = getContentBounds();
			Dimension size = nodes == null ? new Dimension(1, 1)
					: new Dimension(nodes.x + nodes.width + BESIDE_NODES, nodes.y + nodes.height + BESIDE_NODES);
			setModelPreferredSize(size, size);
			Dimension room = viewport.getExtentSize(), view = toViewSize(size);
			setSize(Math.max(room.width, view.width), Math.max(room.height, view.height));
			canvasScroll.doLayout(); // now, because the bars come and go with it, and change the room
			canvasScroll.revalidate();
			room = viewport.getExtentSize();
			viewport.setViewPosition(nodes == null ? new Point() : new Point(
					scrollTo(nodes.x, view.width, room.width), scrollTo(nodes.y, view.height, room.height)));
		}

		private int scrollTo(int first, int length, int room) {
			return Math.max(0, Math.min((int) ((first - BESIDE_NODES) * getZoom()), length - room));
		}

		/** The window has its first size. */
		void sized() {
			if (showNodesLater) {
				showNodes();
			}
		}

		/**
		 * Gives the nodes places where none covers another. The model keeps its own places until the user moves a node or saves,
		 * so that looking at a model never changes it.
		 */
		private void giveRoom(MFrag mfrag) {
			Set<Node> known = seen.get(mfrag);
			List<MFragNodeShape> shapes = new ArrayList<>(), added = new ArrayList<>();
			for (MFragNodeShape shape : nodeShapes()) {
				(known == null || known.contains(shape.getNode()) ? shapes : added).add(shape);
				Point before = shown.get(shape.getNode());
				if (before != null) {
					shape.setLocation(before);
				}
			}
			List<Rectangle> places = known == null && isUnplaced(shapes) ? rows(shapes) : bodies(shapes);
			places = NodeSpread.separate(places, fixedBodies());
			boolean moved = false;
			for (int i = 0; i < shapes.size(); i++) {
				MFragNodeShape shape = shapes.get(i);
				moved |= !places.get(i).equals(shape.getBody());
				shape.place(places.get(i));
				if (shape.isWhereTheModelSays()) {
					shown.remove(shape.getNode());
				} else {
					shown.put(shape.getNode(), shape.getLocation());
				}
			}
			for (MFragNodeShape shape : added) {
				Point centredAt = centred.get(shape.getNode());
				if (centredAt != null) {
					Dimension size = shape.getBody().getSize();
					shape.place(new Rectangle(Math.max(NodeSpread.ROOM, centredAt.x - size.width / 2),
							Math.max(NodeSpread.ROOM, centredAt.y - size.height / 2), size.width, size.height));
					shape.keepPlace();
				}
			}
			settle(added);
			Set<Node> now = Collections.newSetFromMap(new IdentityHashMap<>());
			now.addAll(mfrag.getNodes());
			seen.put(mfrag, now);
			nodesPlaced();
			if (moved && known == null) {
				if (isMap()) {
					movedBehindMap = true; // it is about what the canvas shows, so it is said there
				} else {
					status.setText(words.get("nodesMovedApart"));
				}
			}
		}

		/** An arc is only painted inside its bounds, which are still those between the nodes' old places. */
		private void nodesPlaced() {
			updateLines();
			fitCanvasSizeToAllUShapes();
			repaint();
		}

		private boolean isUnplaced(List<MFragNodeShape> shapes) {
			return NodeRows.isUnplaced(shapes.stream().map(MFragNodeShape::getNode).collect(Collectors.toList()));
		}

		private List<Rectangle> rows(List<? extends UShape> shapes) {
			List<Node> nodes = new ArrayList<>();
			List<Dimension> sizes = new ArrayList<>();
			for (UShape shape : shapes) {
				nodes.add(shape.getNode());
				sizes.add(shape instanceof MFragNodeShape ? ((MFragNodeShape) shape).getBody().getSize() : shape.getSize());
			}
			return NodeRows.of(nodes, sizes, canvasScroll == null ? 0
					: canvasScroll.getWidth()); // not the viewport's, which changes when a bar comes
		}

		private List<MFragNodeShape> nodeShapes() {
			List<MFragNodeShape> shapes = new ArrayList<>();
			for (Component shape : getComponents()) {
				if (shape instanceof MFragNodeShape) {
					shapes.add((MFragNodeShape) shape);
				}
			}
			return shapes;
		}

		private List<Rectangle> bodies(List<MFragNodeShape> shapes) {
			List<Rectangle> bodies = new ArrayList<>();
			for (MFragNodeShape shape : shapes) {
				bodies.add(shape.getBody());
			}
			return bodies;
		}

		/** A plug-in's shapes tell the model whenever they move, so they stay and the others give way. */
		private List<Rectangle> fixedBodies() {
			List<Rectangle> bodies = new ArrayList<>();
			for (Component shape : getComponents()) {
				if (shape instanceof INodeHolderShape && !(shape instanceof MFragNodeShape)) {
					bodies.add(shape.getBounds());
				}
			}
			return bodies;
		}

		/** Nodes that the user added or dropped go to the nearest place with room. The others stay. */
		private void settle(List<MFragNodeShape> placed) {
			List<MFragNodeShape> others = nodeShapes();
			others.removeAll(placed);
			List<Rectangle> taken = bodies(others);
			taken.addAll(fixedBodies());
			for (MFragNodeShape shape : placed) {
				Rectangle place = NodeSpread.nearestFree(shape.getBody(), taken);
				if (!place.equals(shape.getBody())) {
					shape.place(place);
					shape.keepPlace();
				}
				taken.add(place);
			}
		}

		/** The user arranges the nodes: the places on the canvas become the model's, so that a file has what the user sees. */
		void keepPlaces() {
			for (MFragNodeShape shape : nodeShapes()) {
				shape.keepPlace();
				shown.remove(shape.getNode());
			}
		}

		/** The user let go of a node, and of the others that are selected with it. */
		void dropped(MFragNodeShape shape) {
			keepPlaces();
			List<MFragNodeShape> moved = nodeShapes();
			moved.removeIf(one -> one != shape && !UShape.STATE_SELECTED.equals(one.getState()));
			dragName = moveName(moved); // those the user moved, not those that make room
			settle(moved);
			nodesPlaced();
		}

		/** This canvas records its own step for what moves nodes ({@link #moveNodes}), so the core canvas records none. */
		@Override
		protected void asOneMove(Runnable command) {
			command.run();
		}

		/** Aligning or distributing nodes can put them on each other: then they move apart. */
		private void moveNodes(Runnable command, String name) {
			if (waits()) {
				return;
			}
			Map<Node, Spot> was = spots();
			int chosen = selectedShapes().size();
			List<Rectangle> before = bodies(nodeShapes());
			command.run();
			List<MFragNodeShape> shapes = nodeShapes();
			if (before.equals(bodies(shapes))) {
				return;
			}
			List<Rectangle> places = NodeSpread.separate(bodies(shapes), fixedBodies());
			for (int i = 0; i < shapes.size(); i++) {
				shapes.get(i).place(places.get(i));
			}
			forgetOffer();
			keepPlaces();
			nodesPlaced();
			addMove(was, words.get(name, chosen));
		}

		private List<MFragNodeShape> selectedShapes() {
			List<MFragNodeShape> selected = nodeShapes();
			selected.removeIf(one -> !UShape.STATE_SELECTED.equals(one.getState()));
			return selected;
		}

		/** @return what <i>Edit</i> calls the drag of these nodes: with the name of a single one, else with how many */
		private String moveName(List<MFragNodeShape> moved) {
			if (moved.size() != 1) {
				return words.get("moveMany", moved.size());
			}
			String name = shortName(moved.get(0).getNode());
			// at most 40 letters come after Undo
			int most = 40 - words.get("moveOne", "").length();
			return words.get("moveOne", name.length() <= most ? name : name.substring(0, most - 1) + "\u2026");
		}


		/** @return where every node of the MFrag is, on the canvas and in the model */
		private Map<Node, Spot> spots() {
			Map<Node, Spot> spots = new IdentityHashMap<>();
			for (Component shape : getComponents()) {
				if (shape instanceof INodeHolderShape && ((UShape) shape).getNode() != null) {
					Node node = ((UShape) shape).getNode();
					spots.put(node, new Spot(shape.getLocation(), node.getPosition().x, node.getPosition().y, node.getWidth(),
							node.getHeight()));
				}
			}
			return spots;
		}

		/** An IdentityHashMap compares its values by reference too, so its equals doesn't say this. */
		private boolean same(Map<Node, Spot> one, Map<Node, Spot> other) {
			return one.size() == other.size() && one.entrySet().stream().allMatch(spot -> spot.getValue().equals(other.get(spot.getKey())));
		}

		/** Where the nodes were when the mouse was pressed on one of them; null else. */
		private transient Map<Node, Spot> pressed;
		/** What the drag is called, once the node was let go somewhere else. */
		private transient String dragName;

		/** The end of a drag, or of a click. */
		private void released() {
			if (pressed != null) {
				addMove(pressed, dragName != null ? dragName : moveName(selectedShapes()));
				pressed = null;
				dragName = null;
			}
		}

		/**
		 * Makes one step of <i>Undo</i> of what moved since <code>before</code>. If every node ends where it was, there is no
		 * step, and the model gets its places back.
		 */
		private void addMove(Map<Node, Spot> before, String name) {
			boolean moved = false;
			for (Map.Entry<Node, Spot> one : before.entrySet()) {
				UShape shape = getNodeUShape(one.getKey());
				if (shape != null && !shape.getLocation().equals(one.getValue().shown)) {
					shape.copyBoundsToNode(); // the shape's own event, which tells the model, comes later
					moved = true;
				}
			}
			Map<Node, Spot> after = spots();
			MFrag mfrag = MEBNEditor.this.controller.getCurrentMFrag();
			if (moved) {
				addStep(new Placing(mfrag, before, after, name, false));
			} else if (!same(before, after)) {
				place(before); // not move(): the view stays where the user has it
			}
		}

		/** Puts the MFrag's nodes in rows by their kind. It is one step for <i>Undo</i>. */
		void arrange() {
			if (context.isEditingPaused()) {
				status.setText(words.get("editingPaused"));
				return;
			}
			List<UShape> shapes = new ArrayList<>();
			for (Component shape : getComponents()) {
				if (shape instanceof INodeHolderShape && ((UShape) shape).getNode() != null) {
					shapes.add((UShape) shape);
				}
			}
			List<Rectangle> places = rows(shapes);
			Map<Node, Spot> before = new IdentityHashMap<>(), after = new IdentityHashMap<>();
			boolean moves = false;
			for (int i = 0; i < shapes.size(); i++) {
				UShape shape = shapes.get(i);
				Point to = places.get(i).getLocation();
				if (shape instanceof MFragNodeShape) {
					to.translate(-UShape.GAP, -UShape.GAP); // the margin around what is drawn
				}
				Node node = shape.getNode();
				before.put(node, new Spot(shape.getLocation(), node.getPosition().x, node.getPosition().y, node.getWidth(),
						node.getHeight()));
				after.put(node, new Spot(to, to.x, to.y, node.getWidth(), node.getHeight()));
				moves |= !to.equals(shape.getLocation());
			}
			if (!moves) {
				status.setText(words.get("alreadyArranged"));
				return;
			}
			MFrag mfrag = MEBNEditor.this.controller.getCurrentMFrag();
			addStep(new Placing(mfrag, before, after, words.get("arrange"), true));
			move(mfrag, after);
			sayArranged();
		}

		private void sayArranged() {
			status.setText(words.get("nodesArranged"), words.get("undo"), this::undo);
		}

		/** Puts an MFrag's nodes in their places, on the canvas and in the model, and shows that MFrag. */
		private void move(MFrag mfrag, Map<Node, Spot> spots) {
			if (mfrag != MEBNEditor.this.controller.getCurrentMFrag()) {
				quietly(() -> open(mfrag)); // else nobody would see what changed
			}
			place(spots);
			showNodes();
		}

		/** Puts nodes of the shown MFrag in their places, without scrolling to them. */
		private void place(Map<Node, Spot> spots) {
			spots.forEach((node, spot) -> {
				UShape shape = getNodeUShape(node);
				if (shape == null) {
					return;
				}
				node.setPosition(spot.x, spot.y);
				if (node.getWidth() != spot.width || node.getHeight() != spot.height) {
					node.setSize(spot.width, spot.height);
				}
				shown.remove(node);
				if (shape instanceof MFragNodeShape) {
					((MFragNodeShape) shape).placeAt(spot.shown);
					if (!((MFragNodeShape) shape).isWhereTheModelSays()) {
						shown.put(node, spot.shown);
					}
				} else {
					shape.setLocation(spot.shown);
				}
			});
			nodesPlaced();
		}

		/** Something changed that isn't a step: the steps before it would bring back a model that never was. */
		private void forgetSteps() {
			forgetOffer();
			describing = null; // it began before this change
			typing = null;
			// without asking first: with a dropped step at the end, canUndoOrRedo() only asks whether something can be redone
			getUndoManager().discardAllEdits();
			if (status.getText().equals(stepSaid)) {
				status.setText(stepSaid); // without the offer
			}
		}

		/** The status line no longer offers to take back an <i>Arrange</i>. */
		private void forgetOffer() {
			if (words != null && status.getText().equals(words.get("nodesArranged"))) { // null in the constructor above
				status.setText(words.get("ready"));
			}
		}

		/** What the status line said with the last offer to undo the change of a node. */
		private String stepSaid;

		/** Adds a step. An offer in the status line goes: its <i>Undo</i> would take back this step, not what it names. */
		void addStep(UndoableEdit step) {
			flushDescription(); // it was typed first
			typing = null; // another step: what is typed next is one of its own
			getUndoManager().addEdit(step);
			forgetOffer();
			if (status.getText().equals(stepSaid)) {
				status.setText(stepSaid); // without the offer
			}
		}

		void offerUndo(String said) {
			stepSaid = said;
			status.setText(said, words.get("undo"), this::undo);
		}

		@Override
		public void undo() {
			flushDescription();
			typing = null;
			super.undo();
		}

		@Override
		public void redo() {
			flushDescription();
			typing = null;
			super.redo();
		}

		@Override
		public boolean canUndo() {
			return !context.isEditingPaused() && super.canUndo();
		}

		@Override
		public boolean canRedo() {
			return !context.isEditingPaused() && super.canRedo();
		}

		/** Where a node is shown, and where the model says it is: until the user arranges nodes, the two can differ. */
		private class Spot {
			private final Point shown;
			private final double x, y, width, height;

			Spot(Point shown, double x, double y, double width, double height) {
				this.shown = shown;
				this.x = x;
				this.y = y;
				this.width = width;
				this.height = height;
			}

			@Override
			public boolean equals(Object other) {
				if (!(other instanceof Spot)) {
					return false;
				}
				Spot spot = (Spot) other;
				return shown.equals(spot.shown) && x == spot.x && y == spot.y && width == spot.width && height == spot.height;
			}

			@Override
			public int hashCode() {
				return shown.hashCode();
			}
		}

		/** A drag, <i>Align</i>, <i>Distribute</i> or <i>Arrange</i>: one step of <i>Undo</i>. */
		private class Placing extends AbstractUndoableEdit {

			private static final long serialVersionUID = 1L;

			private final transient MFrag mfrag;
			private final transient Map<Node, Spot> before, after;
			private final String name;
			private final boolean arranged;

			Placing(MFrag mfrag, Map<Node, Spot> before, Map<Node, Spot> after, String name, boolean arranged) {
				this.mfrag = mfrag;
				this.before = before;
				this.after = after;
				this.name = name;
				this.arranged = arranged;
			}

			@Override
			public String getPresentationName() {
				return name;
			}

			@Override
			public void undo() {
				super.undo();
				move(mfrag, before);
				status.setText(words.get("undone", name));
			}

			@Override
			public void redo() {
				super.redo();
				move(mfrag, after);
				if (arranged) {
					sayArranged();
				} else {
					status.setText(words.get("ready"));
				}
			}
		}

		/** The menu of an empty place. A node has its own, and with a tool on a right click leaves the tool. */
		JPopupMenu menuOfEmptyPlace() {
			JPopupMenu menu = new JPopupMenu();
			menu.setName("canvasMenu");
			item(menu, "arrangeNodes", this::arrange).setEnabled(!context.isEditingPaused());
			return menu;
		}

		private void popUp(MouseEvent e) {
			if (e.isPopupTrigger() && tool == null && MEBNEditor.this.controller.getCurrentMFrag() != null) {
				showPopup(menuOfEmptyPlace(), this, e.getX(), e.getY());
			}
		}

		@Override
		public void mousePressed(MouseEvent e) {
			super.mousePressed(e);
			popUp(e);
		}

		@Override
		public void mouseReleased(MouseEvent e) {
			super.mouseReleased(e);
			popUp(e); // Windows asks for the menu here
		}

		@Override
		public void onAlignNodes(String how) {
			moveNodes(() -> super.onAlignNodes(how), "alignMany");
		}

		@Override
		public void redistributeUShapeProbabilisticNode() {
			moveNodes(super::redistributeUShapeProbabilisticNode, "spacingMany");
		}

		@Override
		public void redistributeUShapeProbabilisticNodeVertically() {
			moveNodes(super::redistributeUShapeProbabilisticNodeVertically, "spacingMany");
		}

		/** Nothing is deleted, cut, pasted, undone or redone while a question is being answered. */
		@Override
		public boolean isStructureEditable() {
			return !isPaused() && super.isStructureEditable();
		}

		@Override
		public void deleteSelection() {
			if (!waits()) { // which says why nothing happens
				super.deleteSelection();
			}
		}

		@Override
		public boolean insertEdge(Edge edge) {
			return !waits() && super.insertEdge(edge);
		}

		/** What edits in a node's menu is off meanwhile, whoever added it. */
		@Override
		public void showPopup(JPopupMenu popup, Component invoker, int x, int y) {
			if (isPaused()) {
				Pause.apply(popup, words.get("whenReady")); // a menu is made again each time
			}
			super.showPopup(popup, invoker, x, y);
		}

		/** What the tool that is on does; null for <i>Select</i>. */
		private transient InsertToolBar.Use tool;

		@Override
		protected boolean confirmDeleting(String question) {
			return confirmed(question);
		}

		private void setTool(InsertToolBar.Use tool) {
			this.tool = tool;
			dragPoint.setLocation(0, 0); // no half-drawn arc is left
			readyForTool();
			repaint();
		}

		/** The pointer, and what a drag from a node does. Core forgets it when a key is let go, and new shapes don't know it. */
		private void readyForTool() {
			setState(tool == InsertToolBar.ARC ? STATE_CONNECT_COMP : STATE_NONE);
			Cursor pointer = Cursor.getPredefinedCursor(tool == null ? Cursor.DEFAULT_CURSOR : Cursor.CROSSHAIR_CURSOR);
			setCursor(pointer);
			for (Component shape : getComponents()) {
				if (shape instanceof INodeHolderShape) {
					shape.setCursor(tool == InsertToolBar.ARC ? pointer : null); // null: the canvas' own
				}
			}
		}

		@Override
		public void keyReleased(KeyEvent e) {
			super.keyReleased(e);
			if (tool == InsertToolBar.ARC) {
				readyForTool();
			}
		}

		/** A click uses the tool that is on; a right click leaves it, as it leaves the classic tools. */
		@Override
		public void mouseClicked(MouseEvent e) {
			if (tool == null) {
				super.mouseClicked(e);
			} else if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() > 1) {
				return; // the first click of a double click has used the tool
			} else if (SwingUtilities.isLeftMouseButton(e)) {
				useTool(tool, e.getX(), e.getY());
			} else if (SwingUtilities.isRightMouseButton(e)) {
				backToSelect();
			}
		}

		/** Draws a node that was just added, with its middle at a place, or at the nearest one with room. */
		void centre(Node added, double x, double y) {
			centre(Collections.singletonMap(added, new Point((int) Math.round(x), (int) Math.round(y))));
		}

		/** Draws nodes that were just added, each with its middle at a place, or at the nearest one with room. */
		void centre(Map<Node, Point> added) {
			centred = added;
			try {
				update();
			} finally {
				centred = Collections.emptyMap();
			}
		}

		private transient Map<Node, Point> centred = Collections.emptyMap();

		/** @return where the middle of a node is now */
		private Point centreOf(Node node) {
			Rectangle body = ((MFragNodeShape) getNodeUShape(node)).getBody();
			return new Point((int) body.getCenterX(), (int) body.getCenterY());
		}

		// Core's key listener and Edit menu call these three; its own versions share data between a node and its copy

		@Override
		public void copySelection() {
			copyNodes(false);
		}

		@Override
		public void cutSelection() {
			copyNodes(true);
		}

		@Override
		public void pasteFromClipboard() {
			pasteNodes();
		}

		/** The user dragged an arc from one node to another. Core would add one that is there already, and says nothing when it can't. */
		@Override
		public UShapeLine onDrawConnectLineReleased(UShape from, int x, int y) {
			if (!STATE_CONNECT_COMP.equals(getState())) {
				return null;
			}
			dragPoint.setLocation(0, 0);
			repaint();
			UShape to = null;
			for (Component shape : getComponents()) {
				if (shape instanceof INodeHolderShape && ((UShape) shape).contain(x, y)) {
					to = (UShape) shape;
				}
			}
			if (from.getNode() == null || to == null || to == from) { // it ended nowhere
				status.setText(words.get("arcHint"));
				return null;
			}
			addArc(from.getNode(), to.getNode());
			return null; // the canvas was drawn again, with the arc
		}

		/**
		 * @return the nearest node on that side of the one that is selected; the first one, from the top, when none or several are;
		 *         null when there is none on that side
		 */
		Node nodeTowards(int right, int down) {
			UShape from = MEBNEditor.this.controller.getSelectedNodes().size() == 1
					? getNodeUShape(MEBNEditor.this.controller.getSelectedNode()) : null;
			Node nearest = null;
			double least = Double.MAX_VALUE;
			for (Component component : getComponents()) {
				if (!(component instanceof INodeHolderShape) || component == from) {
					continue;
				}
				double x = component.getBounds().getCenterX(), y = component.getBounds().getCenterY(), far;
				if (from == null) {
					far = y * 10000 + x; // the top row first, and its left end
				} else {
					x -= from.getBounds().getCenterX();
					y -= from.getBounds().getCenterY();
					double ahead = x * right + y * down, aside = Math.abs(x * down) + Math.abs(y * right);
					if (ahead <= 0) {
						continue;
					}
					far = ahead + 2 * aside; // one that is straight ahead comes before a closer one that is off to a side
				}
				if (far < least) {
					least = far;
					nearest = ((UShape) component).getNode();
				}
			}
			return nearest;
		}

		/** Deletes the selected nodes and arcs: the <i>Delete</i> key and the tool come here. */
		@Override
		public void DeleteSelectedShape() {
			deleteFromCanvas(new ArrayList<UShape>(getSelectedShapes()), false, null, null);
		}

		/** Does something with the canvas and leaves the focus where it is, so that the arrows go on moving through the tree. */
		void quietly(Runnable change) {
			quiet = true;
			try {
				change.run();
			} finally {
				quiet = false;
			}
		}

		/** The shape of this very node: the default also takes one of a node with the same name. */
		@Override
		public UShape getNodeUShape(Node node) {
			for (Component shape : getComponents()) {
				if (shape instanceof UShape && ((UShape) shape).getNode() == node && node != null) {
					return (UShape) shape;
				}
			}
			UShape inside = super.getNodeUShape(node); // it also looks in shapes that hold others
			return inside != null && inside.getNode() == node ? inside : null;
		}

		/** The canvas moves when it scrolls. The selection stays then; the classic canvas forgets it. */
		@Override
		public void componentMoved(ComponentEvent e) {
			// nothing to do
		}

		@Override
		public void requestFocus() {
			if (!quiet) {
				focusRequests++;
				if (tabPanel != null) { // the user went back to the canvas, maybe to the node that was selected all along
					leaveTab();
					inspect(shownSelection);
				}
				super.requestFocus();
			}
		}
	}
}
