package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.datatransfer.Transferable;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;
import unbbayes.draw.INodeHolderShape;
import unbbayes.draw.UShape;
import unbbayes.gui.EditorColumns;
import unbbayes.gui.GraphPane;
import unbbayes.gui.PartKeys;
import unbbayes.gui.SidePanel;
import unbbayes.gui.StatusLine;
import unbbayes.gui.TextTabs;
import unbbayes.gui.TitleLine;
import unbbayes.gui.WordTool;
import unbbayes.gui.WordToolBar;
import unbbayes.gui.mebn.FormulaQuestion;
import unbbayes.gui.mebn.MEBNGraphPane;
import unbbayes.gui.mebn.MTheoryViewPane;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.EditorTool;
import unbbayes.gui.mebn.plugin.InspectorPanel;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.util.ResourceController;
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

	private static final long serialVersionUID = 1L;

	/** How many of the side bar's tabs are the editor's own; the plug-ins' come after them. */
	private static final int OWN_TABS = 4;

	/** What the user wants with the text typed in the table windows. */
	enum Typed {
		APPLY, DISCARD, CANCEL
	}

	private static final String CANVAS = "canvas", EMPTY = "empty", MODEL = "model", MAP = "map";

	/** How many tables the question about them names; more would make it too high. */
	private static final int TABLES_NAMED = 5;

	/** Between a node that is added from the tree and the nodes above it. */
	private static final int NODE_GAP = 40;

	private final Words words;
	private final EditorController controller;
	private final Header header;
	private final TextTabs sideBar;
	private final ModelTree tree;
	private final transient Entities entities;
	private final EntityTree entityTree;
	private final transient Evidence evidence;
	private final EvidenceTree evidenceTree;
	private final transient KnowledgeBaseMenu knowledgeBase;
	/** What the inspector shows about the row of the <i>Entities</i> or <i>Evidence</i> tab; null when it is about the canvas's selection. */
	private TabPanel tabPanel;
	private final TitleLine title = new TitleLine();
	private final Canvas canvas;
	private final JScrollPane canvasScroll;
	private final JPanel canvasPage = new JPanel(new BorderLayout());
	private final CardLayout cards = new CardLayout();
	private final JPanel centre = new JPanel(cards);
	private final SidePanel inspector = new SidePanel();
	private final EditorColumns columns;
	private final StatusLine status = new StatusLine();
	/** The view that the header's switch chose: the columns, or the classic MTheory view. */
	private final CardLayout viewCards = new CardLayout();
	private final JPanel view = new JPanel(viewCards);
	private final JPanel map = new JPanel(new BorderLayout());
	private final ClassicViews classic;
	/** Asks a question that a yes or a no answers. */
	/** Answers the questions before something is lost; null asks the user. */
	private Predicate<String> confirm;
	/** Shows a dialog of a load until it is closed. */
	private transient Consumer<LoadDialog> showDialog = dialog -> dialog.setVisible(true);
	/** Shows what went wrong. */
	private Consumer<String> warn = text -> JOptionPane.showMessageDialog(this, Look.plain(text), null, JOptionPane.WARNING_MESSAGE);
	/** Asks what to do with the tables of these nodes, which have text that isn't in the model. */
	private transient Function<List<String>, Typed> askAboutTables = this::askAboutTables;
	private boolean closed;
	/** The whole editor without the plug-ins' tabs above it. */
	private final JPanel page = new JPanel(new BorderLayout());
	/** The lines about plug-ins that work only in the classic editor. */
	private final JPanel notices = new JPanel();
	private final JPanel toolPlace = new JPanel(new BorderLayout());
	private final transient Runnable openClassic;
	private final transient Supplier<EditorPlugins> loadPlugins;
	private final transient UnBBayesPluginContextHolder installed;
	/** Held here because the holder of the plug-ins has only a weak reference to it, so that a closed editor can be freed. */
	private final transient UnBBayesPluginContextHolder.OnReloadActionListener reloaded = e -> onInterfaceThread(this::showPlugins);
	private final transient PluginContext context;
	private transient EditorPlugins plugins;
	/** The tabs above the editor; null while no plug-in adds one. */
	private TextTabs topTabs;
	private final List<PluginPage> pluginPages = new ArrayList<PluginPage>();
	private WordTool select;
	/** The node whose panel comes from a plug-in, and that panel; null when the inspector shows something else. */
	private transient Node pluginNode;
	private InspectorContent pluginContent;
	private JComponent shownContent;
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

		classic = new ClassicViews(controller.getModelController(), () -> SwingUtilities.getWindowAncestor(this),
				() -> header.views.setSelectedIndex(0));

		controller.beforeDeleting(classic::closeTable);

		tree = new ModelTree(words, new TreeCommands());
		entities = new Entities(controller.getModelController(), words);
		entityTree = new EntityTree(words, entities, new EntityCommands());
		evidence = new Evidence(controller.getModelController(), entities, words);
		evidenceTree = new EvidenceTree(words, evidence, new EvidenceCommands());
		knowledgeBase = new KnowledgeBaseMenu(words, controller.getModelController(), entities, evidence, this, new KnowledgeBaseHost());
		sideBar = new TextTabs(words.get("sideBar"));
		addTab("tabModel", tree);
		addTab("tabVariables", new Later(words.get("variablesLater")));
		addTab("tabEntities", entityTree);
		addTab("tabEvidence", evidenceTree);
		sideBar.setToolTipTextAt(sideBar.getTabCount() - 1, words.get("findingHint"));

		JViewport viewport = new JViewport();
		canvas = new Canvas(controller, viewport);
		canvas.setName("mfragCanvas");
		canvasScroll = new JScrollPane();
		canvasScroll.setViewport(viewport);
		canvas.setTransferHandler(new Drops());
		JPanel above = new JPanel(new BorderLayout());
		above.setOpaque(false);
		above.add(toolPlace, BorderLayout.NORTH);
		above.add(title, BorderLayout.CENTER);
		canvasPage.add(above, BorderLayout.NORTH);
		canvasPage.add(canvasScroll, BorderLayout.CENTER);
		centre.add(canvasPage, CANVAS);
		centre.add(new EmptyModelPage(words, this::addMFrag, openExample), EMPTY);

		inspector.setName("inspector");
		status.setName("statusLine");
		columns = new EditorColumns(sideBar, centre, inspector);
		JPanel top = new JPanel(new BorderLayout());
		top.add(header, BorderLayout.NORTH);
		notices.setLayout(new BoxLayout(notices, BoxLayout.Y_AXIS));
		top.add(notices, BorderLayout.CENTER);
		page.add(top, BorderLayout.NORTH);
		view.add(columns, MODEL);
		view.add(map, MAP);
		page.add(view, BorderLayout.CENTER);
		header.views.addChangeListener(e -> showView());
		header.more.addActionListener(e -> moreMenu().show(header.more, 0, header.more.getHeight()));
		header.knowledgeBase.addActionListener(
				e -> knowledgeBaseMenu().show(header.knowledgeBase, 0, header.knowledgeBase.getHeight()));
		page.add(status, BorderLayout.SOUTH);
		add(page, BorderLayout.CENTER);
		header.list.addActionListener(e -> openList(header.list.isSelected()));
		header.details.addActionListener(e -> openInspector(header.details.isSelected()));
		columns.addChangeListener(e -> showColumnButtons());
		sideBar.addChangeListener(e -> followTab());
		backToSelectWithEsc();
		inspectWithEnter();
		PartKeys.install(this, header, sideBar, toolPlace, canvasScroll, inspector);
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
		if (!status.getText().equals(words.get("nodesMovedApart"))) {
			status.setText(words.get("opened", fileName, mfragCount()));
		}
	}

	private String mfragCount() {
		int mfrags = getModel().getDomainMFragList().size();
		return mfrags == 0 ? words.get("mfragsNone") : words.count("mfrags", mfrags);
	}

	private void addMFrag() {
		controller.insertDomainMFrag();
		modelChanged();
		status.setText(words.get("mfragAdded", controller.getCurrentMFrag().getName()));
		tree.getTree().requestFocusInWindow(); // the button that was pressed is gone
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

	/** Shows the buttons of what no longer fits beside the canvas. The map has the whole width, so it needs none. */
	private void showColumnButtons() {
		boolean model = header.views.getSelectedIndex() != 1;
		header.showList(model && columns.isListFolded(), columns.isListOpen());
		header.showDetails(model && columns.isPanelFolded() && controller.getCurrentMFrag() != null, columns.isPanelOpen());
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

	private void showView() {
		showColumnButtons();
		if (header.views.getSelectedIndex() == 1) {
			map.removeAll(); // the classic view reads the model again each time
			map.add(classic.mtheory(), BorderLayout.CENTER);
			viewCards.show(view, MAP);
		} else {
			viewCards.show(view, MODEL);
			redraw(); // the MTheory view moved nodes, if the user did
		}
	}

	/** @return the header's <i>More</i> menu */
	JPopupMenu moreMenu() {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("moreMenu");
		item(menu, "savePicture", () -> classic.savePicture(shownPicture())).setEnabled(controller.getCurrentMFrag() != null);
		item(menu, "options", this::showOptions);
		return menu;
	}

	private JMenuItem item(JPopupMenu menu, String key, Runnable action) {
		JMenuItem item = new JMenuItem(words.get(key));
		item.setName(key);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	private GraphPane shownPicture() {
		return header.views.getSelectedIndex() == 1 ? ((MTheoryViewPane) map.getComponent(0)).getGraphPane() : canvas;
	}

	private void showOptions() {
		try {
			classic.options(words, plugins).setVisible(true);
			readModel(); // another knowledge base may have been chosen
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

	/** Draws the MFrag again and leaves the selection and the focus as they are. */
	private void redraw() {
		Object selection = controller.getSelection();
		canvas.quietly(() -> {
			canvas.update();
			if (selection instanceof Node) {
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
					added = kind == Part.RESIDENT ? controller.insertResidentNode(x, y + NODE_GAP)
							: kind == Part.INPUT ? controller.insertInputNode(x, y + NODE_GAP)
									: controller.insertContextNode(x, y + NODE_GAP);
				} catch (MFragDoesNotExistException e) {
					throw new IllegalStateException(e); // it was just made the current one
				}
				canvas.update();
				selectOnCanvas(added);
				status.setText(words.get("nodeAdded", kind == Part.RESIDENT ? added.getName() : words.get(kind.key),
						mfrag.getName()));
			});
		}

		/** An MFrag that has nodes asks first: deleting it can't be undone, and it can hold hours of work. */
		@Override
		public void delete(Object element) {
			if (element instanceof MFrag) {
				MFrag mfrag = (MFrag) element;
				String question = words.get("deleteMFrag", mfrag.getName());
				String formulas = FormulaQuestion.about(Collections.singleton(mfrag));
				if (!mfrag.getNodes().isEmpty()
						&& !confirmed(formulas == null ? question : question + "\n" + formulas)) {
					return;
				}
				controller.deleteMFrag(mfrag);
				canvas.quietly(canvas::resetGraph);
				status.setText(words.get("deleted", mfrag.getName()));
			} else {
				Node node = (Node) element;
				String formulas = FormulaQuestion.about(Collections.singleton(node));
				if (formulas != null && !confirmed(formulas)) {
					return;
				}
				String name = Part.label(node, words);
				canvas.quietly(() -> {
					MEBNEditor.this.open(node);
					controller.deleteSelected(node);
					canvas.update();
					canvas.setShapeStateAll(UShape.STATE_NONE, null);
					controller.unselectAll();
				});
				status.setText(words.get("deleted", name));
			}
		}

		@Override
		public String rename(Object element, String name) {
			String problem = Names.problem(name, words);
			if (problem != null) {
				return problem;
			}
			String before = RenameField.nameOf(element);
			try {
				controller.rename(element, name);
			} catch (DuplicatedNameException e) {
				return words.get("nameTaken", name);
			} catch (ReservedWordException e) {
				return words.get("nameReserved", name);
			}
			if (element instanceof ResidentNode) {
				classic.renameTable((ResidentNode) element);
			}
			status.setText(words.get("renamed", before, RenameField.nameOf(element)));
			return null;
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
		pluginNode = null;
		pluginContent = null;
		tabPanel = element instanceof Entity ? new EntityPanel((Entity) element, words, entities, new EntityCommands())
				: new EvidencePanel((ResidentNode) element, words, evidence, new EvidenceCommands());
		shownContent = tabPanel;
		nameTabPanel(element);
		inspector.setContent(tabPanel);
		if (!columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
		showColumnButtons();
	}

	private void nameTabPanel(Object element) {
		inspector.setTitle(new PartIcon(Part.of(element)),
				element instanceof Entity ? words.get(Part.of(element).key) : Part.label((ResidentNode) element, words));
	}

	private void leaveTab() {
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
	private class EvidenceCommands implements EvidenceTree.Commands, EvidencePanel.Commands {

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
			String problem = evidence.add(node, arguments, value);
			if (problem == null) {
				controller.editedElsewhere();
				status.setText(evidence.say(node.getRandomVariableFindingList()
						.get(node.getRandomVariableFindingList().size() - 1), "uncertainAdded", "observationAdded"));
			}
			return problem;
		}

		@Override
		public void remove(RandomVariableFinding observation) {
			evidence.remove(observation);
			controller.editedElsewhere();
			status.setText(evidence.say(observation, "uncertainRemoved", "observationRemoved"));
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
			String problem = entities.addEntity(type, name);
			if (problem == null) {
				controller.editedElsewhere();
				status.setText(words.get("entityAdded", name, type.getName()));
			}
			return problem;
		}

		@Override
		public void setOrdered(ObjectEntity type, boolean ordered) {
			entities.setOrdered(type, ordered);
			controller.editedElsewhere();
			status.setText(words.get(ordered ? "orderedOn" : "orderedOff", type.getName()));
		}

		@Override
		public void move(ObjectEntityInstance entity, boolean up) {
			entities.move(entity, up);
			controller.editedElsewhere();
			List<ObjectEntityInstance> all = entities.entitiesOf(entity.getInstanceOf());
			status.setText(words.get("entityMoved", entity.getName(), all.indexOf(entity) + 1, all.size()));
		}

		/** What the model uses can't go: a variable without a type would leave a model that can't be asked. */
		@Override
		public void delete(Entity element) {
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

	/** Reads the whole model again: the side bar, the header's count and the canvas. */
	private void modelChanged() {
		readModel();
		canvas.resetGraph();
		selectionChanged();
	}

	private void readModel() {
		tree.setModel(getModel());
		entityTree.readModel();
		evidenceTree.readModel();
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
		if (edited) {
			readModel();
		}
		if (controller.takeRenamed()) {
			redraw();
		}
		MFrag mfrag = controller.getCurrentMFrag();
		cards.show(centre, mfrag == null ? EMPTY : CANVAS);
		if (mfrag != null) {
			title.setTitle(getModel().getName(), mfrag.getName(), summary(mfrag));
		}
		List<Node> nodes = controller.getSelectedNodes();
		Object selection = nodes.size() > 1 ? new ArrayList<Node>(nodes) : controller.getSelection();
		tree.select(nodes.size() > 1 ? mfrag : selection);
		boolean another = !same(selection, shownSelection) || mfrag != shownMFrag;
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
		if (another && !first && !columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
		if (mfrag == null) {
			columns.setPanelOpen(false); // an empty model has nothing to say
		}
		showColumnButtons();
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

	private void inspect(Object selection) {
		if (selection != null && selection == pluginNode) {
			// what the user is typing in the plug-in's panel stays
			pluginContent.setShownName(Part.label(pluginNode, words));
			return;
		}
		pluginNode = null;
		pluginContent = null;
		if (selection instanceof List) {
			inspector.setTitle(null, words.get("severalSelected", ((List<?>) selection).size()));
			shownContent = new InspectorContent(null, "", words.get("severalHint"));
			inspector.setContent(shownContent);
			return;
		}
		Part part = Part.of(selection);
		String name = part == Part.MODEL ? ((MultiEntityBayesianNetwork) selection).getName()
				: part == Part.MFRAG ? ((MFrag) selection).getName() : Part.label((Node) selection, words);
		inspector.setTitle(part == Part.MODEL ? null : new PartIcon(part), words.get(part.key));
		InspectorContent content = new InspectorContent(words.get(part == Part.CONTEXT ? "condition" : "name"), name,
				words.get("inspectorLater"));
		if (part == Part.RESIDENT) {
			JButton table = Look.button("editTable", words.get("editTable"), null);
			table.addActionListener(e -> classic.openTable((ResidentNode) selection));
			content.addButton(table);
		}
		ResidentNode home = selection instanceof Node ? MFragNodeShape.homeOf((Node) selection) : null;
		if (home != null) { // the keyboard's way to what a click on the node's second line does
			JButton go = Look.button("openHome", words.get("openHome", home.getMFrag().getName()), null);
			go.addActionListener(e -> open(home));
			content.addButton(go);
		}
		EditorPlugins.Added<InspectorPanel> plugin = selection instanceof Node ? plugins.inspectorPanelFor((Node) selection)
				: null;
		if (plugin != null) {
			try {
				content.setPanel(plugin.code.create(context, (Node) selection));
				pluginNode = (Node) selection;
				pluginContent = content;
			} catch (Exception | LinkageError e) {
				context.failed(e);
			}
		}
		shownContent = content;
		inspector.setContent(content);
	}

	// ---- the plug-ins ----

	/** Reads the plug-ins and shows what they add, in the place of what they added before. */
	private void showPlugins() {
		context.forgetPlugins();
		for (PluginPage old : pluginPages) {
			old.discard();
		}
		pluginPages.clear();
		boolean again = plugins != null;
		plugins = loadPlugins.get();

		while (sideBar.getTabCount() > OWN_TABS) {
			sideBar.removeTab(sideBar.getTabCount() - 1);
		}
		for (EditorPlugins.Added<EditorPanel> tab : plugins.sideBarTabs) {
			addPluginTab(sideBar, tab);
		}
		if (topTabs != null) {
			topTabs.removeTab(0); // the editor itself, which it may hide
			remove(topTabs);
			topTabs = null;
		} else {
			remove(page);
		}
		if (plugins.tabs.isEmpty()) {
			add(page, BorderLayout.CENTER);
		} else {
			topTabs = new TextTabs(words.get("topTabs"));
			topTabs.setName("topTabs");
			topTabs.addTab(words.get("tabMTheory"), page);
			topTabs.setNameAt(0, "tabMTheory");
			for (EditorPlugins.Added<EditorPanel> tab : plugins.tabs) {
				addPluginTab(topTabs, tab);
			}
			add(topTabs, BorderLayout.CENTER);
		}
		showTools();
		showNotices();
		if (again) {
			tellNodes(context); // their listeners were forgotten with the others
			pluginNode = null; // its panel is the old plug-in's
			readModel();
			if (tabPanel == null) {
				inspect(shownSelection);
			}
		}
		revalidate();
		repaint();
	}

	private void addPluginTab(TextTabs tabs, EditorPlugins.Added<EditorPanel> tab) {
		PluginPage content = new PluginPage(tab, context, words);
		pluginPages.add(content);
		tabs.addTab(tab.name, content);
		tabs.setNameAt(tabs.getTabCount() - 1, tab.id);
	}

	/** The plug-ins' tools, with <i>Select</i> to leave them. MEBN's own tools come with #2878; until then there is no bar without plug-ins. */
	private void showTools() {
		canvas.setTool(null);
		toolPlace.removeAll();
		select = null;
		if (plugins.tools.isEmpty()) {
			return;
		}
		WordToolBar bar = new WordToolBar(words.get("tools"));
		bar.setName("tools");
		ButtonGroup group = new ButtonGroup();
		select = addTool(bar, group, "toolSelect", WordTool.mode(new SelectIcon(), words.get("toolSelect")), null);
		select.setSelected(true);
		for (EditorPlugins.Added<EditorTool> tool : plugins.tools) {
			WordTool button = WordTool.mode(tool.icon == null ? new PartIcon(Part.OTHER) : tool.icon, tool.name);
			button.setToolTipText(tool.description);
			addTool(bar, group, tool.id, button, tool.code).setEnabled(!context.isEditingPaused());
		}
		toolPlace.add(bar, BorderLayout.CENTER);
	}

	private WordTool addTool(WordToolBar bar, ButtonGroup group, String name, WordTool button, EditorTool code) {
		button.setName(name);
		button.putClientProperty("html.disable", Boolean.TRUE);
		button.addActionListener(e -> canvas.setTool(code));
		group.add(button);
		return bar.addTool(button);
	}

	private void backToSelect() {
		if (select != null) {
			select.setSelected(true);
			canvas.setTool(null);
		}
	}

	private void backToSelectWithEsc() {
		canvasPage.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				"backToSelect");
		canvasPage.getActionMap().put("backToSelect", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			/** Only while a plug-in's tool is on: otherwise Esc is for whoever else wants it. */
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

	private void useTool(EditorTool tool, double x, double y) {
		if (context.isEditingPaused()) {
			status.setText(words.get("editingPaused"));
			return;
		}
		try {
			tool.use(context, x, y);
		} catch (Exception | LinkageError e) {
			context.failed(e);
		}
	}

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

	/** Pauses or resumes editing by the plug-ins. The rest of the editor pauses with the query panel (#2880). */
	void setEditingPaused(boolean paused) {
		context.setEditingPaused(paused);
		if (select != null) {
			if (paused) {
				backToSelect();
			}
			for (Component tool : select.getParent().getComponents()) {
				tool.setEnabled(!paused || tool == select);
			}
		}
	}

	/** The model goes to another editor: its nodes forget this one. Don't use this editor after it. */
	void leaveModel() {
		tellNodes(null);
	}

	/** @return whether a table window has text that isn't in the model yet */
	boolean hasTypedInTables() {
		return !classic.typedInTables().isEmpty();
	}

	/** Puts the text that is typed in the table windows in the model. The windows stay open. */
	void applyTables() {
		classic.typedInTables().forEach(classic::keepTable);
	}

	/**
	 * Asks what to do with the text typed in the table windows that isn't in the model yet, if there is any, and does it. It is
	 * for a model that moves to another window; when this one closes, the main window asks about all changes at once.
	 *
	 * @return whether the model may leave; if not, nothing has changed
	 */
	boolean mayLeave() {
		Map<ResidentNode, String> typed = classic.typedInTables();
		if (typed.isEmpty()) {
			return true;
		}
		List<String> names = new ArrayList<String>();
		for (ResidentNode node : typed.keySet()) {
			names.add(node.getName());
		}
		Collections.sort(names);
		Typed answer = askAboutTables.apply(names);
		if (answer == Typed.APPLY) {
			applyTables();
		}
		return answer != Typed.CANCEL;
	}

	private Typed askAboutTables(List<String> names) {
		JOptionPane pane = tablesQuestion(names);
		JDialog dialog = pane.createDialog(this, words.get("tablesTitle"));
		dialog.setName("tablesQuestion");
		dialog.setVisible(true); // until it is answered
		dialog.dispose();
		return words.get("tablesApply").equals(pane.getValue()) ? Typed.APPLY
				: words.get("tablesDiscard").equals(pane.getValue()) ? Typed.DISCARD : Typed.CANCEL; // also Esc
	}

	/** @return the question about the text in the table windows of these nodes */
	JOptionPane tablesQuestion(List<String> names) {
		String apply = words.get("tablesApply");
		List<JLabel> lines = new ArrayList<JLabel>();
		if (names.size() == 1) {
			lines.add(Look.plain(words.get("tableTyped", names.get(0))));
		} else {
			lines.add(Look.plain(words.get("tablesTyped")));
			for (String name : names.subList(0, Math.min(TABLES_NAMED, names.size()))) {
				lines.add(Look.plain(name));
			}
			if (names.size() > TABLES_NAMED) {
				lines.add(Look.plain(words.get("tablesMore", names.size() - TABLES_NAMED)));
			}
		}
		return new JOptionPane(lines.toArray(), JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_CANCEL_OPTION, null,
				new Object[] {apply, words.get("tablesDiscard"), words.get("cancel")}, apply);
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
		classic.close();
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
			canvas.quietly(() -> showMFrag(mfrag));
		}

		@Override
		public void select(Node node) {
			if (node != null) {
				canvas.quietly(() -> open(node));
			}
		}

		@Override
		public void changed(Node added) {
			controller.editedElsewhere();
			for (ResidentNode node : controller.residents()) {
				classic.renameTable(node);
			}
			if (added != null) {
				canvas.quietly(() -> {
					canvas.update();
					selectOnCanvas(added);
				});
			} // else the canvas is drawn again with the rest, after this event
		}

		@Override
		public void openTable(ResidentNode node) {
			classic.openTable(node);
		}

		@Override
		public void say(String text) {
			status.setText(text);
		}
	}

	/** What the nodes on the canvas ask for. */
	private final transient MFragNodeShape.Host nodeHost = new MFragNodeShape.Host() {

		@Override
		public void openHome(ResidentNode node) {
			open(node);
		}

		@Override
		public void nodeMoved() {
			canvas.keepPlaces();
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
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		canvasPage.setBackground(palette.canvas());
		canvasScroll.setBorder(BorderFactory.createEmptyBorder());
		canvasScroll.getViewport().setBackground(palette.canvas());
		title.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(14), UIScale.scale(20), UIScale.scale(8),
				UIScale.scale(20)));
	}

	// ---- for the tests ----

	EditorController getController() {
		return controller;
	}

	Canvas getCanvas() {
		return canvas;
	}

	EntityTree getEntityTree() {
		return entityTree;
	}

	ModelTree getModelTree() {
		return tree;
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

	void setAskAboutTables(Function<List<String>, Typed> ask) {
		askAboutTables = ask;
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
		private static final int LEAST_ROW = 600;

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
			super.update();
			MFrag mfrag = controller == null || shown == null ? null : MEBNEditor.this.controller.getCurrentMFrag();
			if (mfrag != null) {
				giveRoom(mfrag);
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
			settle(added);
			Set<Node> now = Collections.newSetFromMap(new IdentityHashMap<>());
			now.addAll(mfrag.getNodes());
			seen.put(mfrag, now);
			nodesPlaced();
			if (moved && known == null) {
				status.setText(words.get("nodesMovedApart"));
			}
		}

		/** An arc is only painted inside its bounds, which are still those between the nodes' old places. */
		private void nodesPlaced() {
			updateLines();
			fitCanvasSizeToAllUShapes();
			repaint();
		}

		/** More than half of the nodes have the same place as another one: nobody has placed them. */
		private boolean isUnplaced(List<MFragNodeShape> shapes) {
			Map<Object, Integer> at = new HashMap<>();
			for (MFragNodeShape shape : shapes) {
				at.merge(Arrays.asList(shape.getNode().getPosition().x, shape.getNode().getPosition().y), 1, Integer::sum);
			}
			int shared = 0;
			for (int nodes : at.values()) {
				shared += nodes > 1 ? nodes : 0;
			}
			return 2 * shared > shapes.size();
		}

		private List<Rectangle> rows(List<MFragNodeShape> shapes) {
			List<Dimension> sizes = new ArrayList<>();
			int[] kinds = new int[shapes.size()];
			Map<Node, Integer> index = new IdentityHashMap<>();
			for (MFragNodeShape shape : shapes) {
				Part part = Part.of(shape.getNode());
				kinds[sizes.size()] = part == Part.VARIABLE ? NodeRows.VARIABLES : part == Part.CONTEXT ? NodeRows.CONTEXT
						: part == Part.INPUT ? NodeRows.INPUTS : NodeRows.RESIDENTS;
				index.put(shape.getNode(), sizes.size());
				sizes.add(shape.getBody().getSize());
			}
			List<int[]> arcs = new ArrayList<>();
			for (MFragNodeShape shape : shapes) {
				for (Node child : shape.getNode().getChildren()) {
					if (index.containsKey(child)) {
						arcs.add(new int[] {index.get(shape.getNode()), index.get(child)});
					}
				}
			}
			return NodeRows.arrange(sizes, kinds, arcs, Math.max(LEAST_ROW, getParent() == null ? 0 : getParent().getWidth()));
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
			settle(moved);
			nodesPlaced();
		}

		/** Aligning or distributing nodes can put them on each other: then they move apart. */
		private void moveNodes(Runnable command) {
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
			keepPlaces();
			nodesPlaced();
		}

		@Override
		public void onAlignNodes(String how) {
			moveNodes(() -> super.onAlignNodes(how));
		}

		@Override
		public void redistributeUShapeProbabilisticNode() {
			moveNodes(super::redistributeUShapeProbabilisticNode);
		}

		@Override
		public void redistributeUShapeProbabilisticNodeVertically() {
			moveNodes(super::redistributeUShapeProbabilisticNodeVertically);
		}

		/** The plug-in's tool that is on; null for <i>Select</i>. */
		private transient EditorTool tool;

		@Override
		protected boolean confirmDeleting(String question) {
			return confirmed(question);
		}

		private void setTool(EditorTool tool) {
			this.tool = tool;
			setCursor(Cursor.getPredefinedCursor(tool == null ? Cursor.DEFAULT_CURSOR : Cursor.CROSSHAIR_CURSOR));
		}

		/** A click uses the plug-in's tool that is on; a right click leaves it, as it leaves the classic tools. */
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
