package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.gui.EditorColumns;
import unbbayes.gui.GraphPane;
import unbbayes.gui.SidePanel;
import unbbayes.gui.StatusLine;
import unbbayes.gui.TextTabs;
import unbbayes.gui.TitleLine;
import unbbayes.gui.mebn.MEBNGraphPane;
import unbbayes.gui.mebn.MTheoryViewPane;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.ReservedWordException;
import unbbayes.prs.mebn.ssbn.EngineBusyException;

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

	private static final String CANVAS = "canvas", EMPTY = "empty", MODEL = "model", MAP = "map";

	/** The letters the classic editor allows in a name. It also allows a digit at the start, which {@link #startsWithDigit} refuses. */
	private static final Pattern NAME = Pattern.compile("[a-zA-Z_0-9]+");

	/** Between a node that is added from the tree and the nodes above it. */
	private static final int NODE_GAP = 40;

	private final Words words;
	private final EditorController controller;
	private final Header header;
	private final TextTabs sideBar;
	private final ModelTree tree;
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
	private Predicate<String> confirm = this::askUser;
	/** What the canvas and the inspector show, to see what changed. */
	private MFrag shownMFrag;
	private Object shownSelection;

	/** @param openExample shows the examples; null if there is nothing that can */
	public MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample) {
		this(model, openExample, new Words());
	}

	/** An editor in one language, for tests and pictures. */
	MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Locale locale) {
		this(model, openExample, new Words(locale));
	}

	private MEBNEditor(MultiEntityBayesianNetwork model, Runnable openExample, Words words) {
		super(new BorderLayout());
		this.words = words;
		setName("mebnEditor");
		if (model.getCurrentMFrag() == null && !model.getDomainMFragList().isEmpty()) {
			model.setCurrentMFrag(model.getDomainMFragList().get(0));
		}
		controller = new EditorController(model, this::selectionChanged);
		header = new Header(words);

		classic = new ClassicViews(controller.getModelController(), () -> SwingUtilities.getWindowAncestor(this),
				() -> header.views.setSelectedIndex(0));

		controller.beforeDeleting(classic::closeTable);

		tree = new ModelTree(words, new TreeCommands());
		sideBar = new TextTabs(words.get("sideBar"));
		addTab("tabModel", tree);
		addTab("tabVariables", new Later(words.get("variablesLater")));
		addTab("tabEntities", new Later(words.get("entitiesLater")));
		addTab("tabEvidence", new Later(words.get("evidenceLater")));

		JViewport viewport = new JViewport();
		canvas = new Canvas(controller, viewport);
		canvas.setName("mfragCanvas");
		canvasScroll = new JScrollPane();
		canvasScroll.setViewport(viewport);
		canvasPage.add(title, BorderLayout.NORTH);
		canvasPage.add(canvasScroll, BorderLayout.CENTER);
		centre.add(canvasPage, CANVAS);
		centre.add(new EmptyModelPage(words, this::addMFrag, openExample), EMPTY);

		inspector.setName("inspector");
		status.setName("statusLine");
		columns = new EditorColumns(sideBar, centre, inspector);
		add(header, BorderLayout.NORTH);
		view.add(columns, MODEL);
		view.add(map, MAP);
		add(view, BorderLayout.CENTER);
		header.views.addChangeListener(e -> showView());
		header.more.addActionListener(e -> moreMenu().show(header.more, 0, header.more.getHeight()));
		add(status, BorderLayout.SOUTH);
		status.setText(words.get("ready"));
		applyTheme();
		modelChanged();
	}

	private void addTab(String key, JPanel content) {
		sideBar.addTab(words.get(key), content);
		sideBar.setNameAt(sideBar.getTabCount() - 1, key);
	}

	/** @return the model it edits */
	public MultiEntityBayesianNetwork getModel() {
		return controller.getModel();
	}

	/** Says in the status line that the model was read from a file. */
	void sayOpened(String fileName) {
		status.setText(words.get("opened", fileName, mfragCount()));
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

	private void showView() {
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
			classic.options().setVisible(true);
		} catch (EngineBusyException e) {
			status.setText(e.getMessage()); // it says what is using the engine
		}
	}

	private boolean askUser(String question) {
		JOptionPane pane = deleteQuestion(question);
		JDialog dialog = pane.createDialog(this, words.get("menuDelete"));
		dialog.setName("deleteQuestion");
		dialog.setVisible(true); // until it is answered
		dialog.dispose();
		return words.get("menuDelete").equals(pane.getValue()); // Esc and the close button are a no
	}

	/** @return the question before something is deleted for good. <i>Cancel</i> has the focus, so that Enter deletes nothing. */
	JOptionPane deleteQuestion(String question) {
		String delete = words.get("menuDelete"), cancel = words.get("cancel");
		return new JOptionPane(Look.plain(question), JOptionPane.QUESTION_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null,
				new Object[] {delete, cancel}, cancel);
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
				if (!mfrag.getNodes().isEmpty() && !confirm.test(words.get("deleteMFrag", mfrag.getName()))) {
					return;
				}
				controller.deleteMFrag(mfrag);
				canvas.quietly(canvas::resetGraph);
				status.setText(words.get("deleted", mfrag.getName()));
			} else {
				Node node = (Node) element;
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
			if (name.isEmpty()) {
				return words.get("nameEmpty");
			}
			if (!NAME.matcher(name).matches()) {
				return words.get("nameLetters");
			}
			if (startsWithDigit(name)) {
				return words.get("nameDigit");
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

	/** With such a node or MFrag a model is saved without an error, and its file can't be opened again; the model's own name is changed. */
	private static boolean startsWithDigit(String name) {
		return name.charAt(0) >= '0' && name.charAt(0) <= '9';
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
		header.setObservations(observations());
	}

	private int observations() {
		int found = 0;
		for (MFrag mfrag : getModel().getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				found += node.getRandomVariableFindingList().size();
			}
		}
		return found;
	}

	/** Brings the title, the side bar and the inspector in line with the canvas and the model. */
	private void selectionChanged() {
		if (controller.takeEdited()) {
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
		inspect(selection);
		boolean another = !same(selection, shownSelection) || mfrag != shownMFrag;
		boolean first = shownSelection == null;
		shownSelection = selection;
		shownMFrag = mfrag;
		// a closed inspector is back on the next selection, but it never covers the canvas by itself
		if (another && !first && !columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
		if (mfrag == null) {
			columns.setPanelOpen(false); // an empty model has nothing to say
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
		if (selection instanceof List) {
			inspector.setTitle(null, words.get("severalSelected", ((List<?>) selection).size()));
			inspector.setContent(new InspectorContent(null, "", words.get("severalHint")));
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
		inspector.setContent(content);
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

	ModelTree getModelTree() {
		return tree;
	}

	EditorColumns getColumns() {
		return columns;
	}

	SidePanel getInspector() {
		return inspector;
	}

	ClassicViews getClassicViews() {
		return classic;
	}

	void setConfirm(Predicate<String> confirm) {
		this.confirm = confirm;
	}

	StatusLine getStatus() {
		return status;
	}

	/**
	 * The canvas. It asks for the keyboard's focus when it is drawn again and when a shape is selected. While the user is in
	 * the side bar the focus must stay there.
	 */
	static class Canvas extends MEBNGraphPane {

		private static final long serialVersionUID = 1L;

		private boolean quiet;
		/** How often the focus was asked for, for the tests: they can't take it. */
		int focusRequests;

		Canvas(EditorController controller, JViewport viewport) {
			super(controller, viewport, controller);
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
				super.requestFocus();
			}
		}
	}

	/** A side bar tab that a later piece fills. */
	private static class Later extends JPanel {

		private static final long serialVersionUID = 1L;

		private final JTextArea text;

		Later(String words) {
			super(new BorderLayout());
			text = Look.wrapped(words);
			add(text, BorderLayout.NORTH);
			applyTheme();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (text != null) { // null while JPanel's constructor calls this
				applyTheme();
			}
		}

		private void applyTheme() {
			setBackground(CanvasPalette.current().nodeFill());
			int margin = UIScale.scale(12);
			setBorder(BorderFactory.createEmptyBorder(margin, margin, margin, margin));
			Look.theme(text, java.awt.Font.PLAIN, 0, true);
		}
	}
}
