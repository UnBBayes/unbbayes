package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Rectangle;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.gui.EditorColumns;
import unbbayes.gui.SidePanel;
import unbbayes.gui.StatusLine;
import unbbayes.gui.TextTabs;
import unbbayes.gui.TitleLine;
import unbbayes.gui.mebn.MEBNGraphPane;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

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

	private static final String CANVAS = "canvas", EMPTY = "empty";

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

		tree = new ModelTree(words, element -> getCanvas().quietly(() -> open(element)));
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
		add(columns, BorderLayout.CENTER);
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

	private MFrag mfragOf(Node node) {
		for (MFrag mfrag : getModel().getDomainMFragList()) {
			if (mfrag.getNodes().contains(node)) {
				return mfrag;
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
		MFrag mfrag = controller.getCurrentMFrag();
		cards.show(centre, mfrag == null ? EMPTY : CANVAS);
		if (mfrag != null) {
			title.setTitle(getModel().getName(), mfrag.getName(), summary(mfrag));
		}
		List<Node> nodes = controller.getSelectedNodes();
		Object selection = nodes.size() > 1 ? new ArrayList<Node>(nodes) : controller.getSelection();
		tree.select(nodes.size() > 1 ? mfrag : selection);
		inspect(selection);
		boolean another = !selection.equals(shownSelection) || mfrag != shownMFrag;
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
		inspector.setContent(new InspectorContent(words.get(part == Part.CONTEXT ? "condition" : "name"), name,
				words.get("inspectorLater")));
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
