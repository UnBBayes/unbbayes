package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import com.formdev.flatlaf.ui.FlatLineBorder;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;
import unbbayes.gui.ViewSwitch;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;

/**
 * The <i>Map</i>: the whole MTheory with a card for each MFrag, beside the side bar (#2882). Above the {@link MapCanvas} a line says
 * what an arrow means, and <b>Show</b> adds what isn't there at first; the zoom is in the corner. Where the cards are isn't saved.
 */
class MapView extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The size of a name at 100%, and from how many points on it is easy to read in print. */
	private static final int NAME_SIZE = 13, EASY_TO_READ = 6;

	/** What the map asks the editor for. */
	interface Commands {

		/** An MFrag was selected on the map. */
		void select(MFrag mfrag);

		/** Goes to an MFrag in the <i>Model</i> view. */
		void open(MFrag mfrag);

		/** The user hid MFrags, shows them again or changed what the frames hold. */
		void hiddenChanged();

		/** Opens an MFrag in <i>Model</i> with one of its nodes selected. */
		void open(MFrag mfrag, Node node);

		/** Frames of the full MTheory were moved or arranged, and have saved places now. */
		void placed(FrameStep step);

		/** The other drawing of the two shows now. */
		void kindChanged();

		/** Saves the whole map as a picture. */
		void savePicture();
	}

	/** Names stay readable when a big map opens; the rest of it is a scroll away. */
	private static final double LEAST_ZOOM = 0.6;

	private final Words words;
	private final Commands commands;
	private final Set<MapCanvas.Extra> extras = EnumSet.noneOf(MapCanvas.Extra.class);
	/** By identity: an MFrag's name can change. They stay hidden for as long as the editor is open. */
	private final Set<MFrag> hidden = Collections.newSetFromMap(new IdentityHashMap<MFrag, Boolean>());
	private final MapCanvas canvas;
	private final FullCanvas full;
	/** <i>Cards</i> or <i>Full MTheory</i>; the choice stays until the window closes. */
	private final ViewSwitch kind;
	private final JScrollPane scroll;
	private final JTextArea meaning = Look.wrapped("");
	private final JTextArea allHidden;
	private final JPanel above = new JPanel(new BorderLayout());
	private final JButton show, arrange, zoomOut, zoomIn, fit;
	private final JPanel zoom = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
	private List<MFrag> mfrags;
	private final Stage stage;
	/** Whether the map has to be fitted in the next layout, when its room is known. */
	private boolean opening;

	/** @param mfrags the model's own list, so that one can be hidden before the map is opened */
	MapView(List<MFrag> mfrags, Words words, Commands commands) {
		super(new BorderLayout());
		this.mfrags = mfrags;
		this.words = words;
		this.commands = commands;
		setName("map");
		canvas = new MapCanvas(words, extras, new CanvasListener());
		full = new FullCanvas(words, new CanvasListener());
		scroll = new JScrollPane(canvas);
		kind = new ViewSwitch(words.get("mapKind"), words.get("mapCards"), words.get("mapFull"));
		kind.setName("mapKind");
		kind.setNameAt(0, "mapCards");
		kind.setNameAt(1, "mapFull");
		kind.addChangeListener(e -> {
			scroll.setViewportView(shownCanvas());
			meaning.setVisible(!isFull());
			MapView.this.arrange.setVisible(isFull());
			open(this.mfrags);
			commands.kindChanged();
		});
		show = Look.button("mapShow", words.get("mapShow"), null);
		Look.opensMenu(show);
		show.addActionListener(e -> showMenu().show(show, 0, show.getHeight()));
		JButton picture = Look.button("mapSavePicture", words.get("savePicture"), null);
		picture.addActionListener(e -> commands.savePicture());
		zoomOut = zoomButton("mapZoomOut", "\u2212", "mapZoomOutHint", () -> shownCanvas().zoomOut());
		zoomIn = zoomButton("mapZoomIn", "+", "mapZoomInHint", () -> shownCanvas().zoomIn());
		fit = zoomButton("mapFit", words.get("mapFit"), "mapFitHint", this::fit);
		meaning.setName("mapMeaning");
		allHidden = Look.wrapped(words.get("mapAllHidden"));
		allHidden.setName("mapAllHidden");

		stage = new Stage();
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		buttons.setOpaque(false);
		arrange = Look.button("mapArrange", words.get("arrange"), null);
		Look.opensMenu(arrange);
		arrange.addActionListener(e -> arrangeMenu().show(arrange, 0, arrange.getHeight()));
		arrange.setVisible(false); // the cards have their own order
		buttons.add(show);
		buttons.add(arrange);
		buttons.add(picture);
		// the switch is at the left end, where it stays when the buttons of the other side come and go
		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		left.setOpaque(false);
		left.add(kind);
		left.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(16)));
		above.add(left, BorderLayout.WEST);
		above.add(meaning, BorderLayout.CENTER);
		above.add(buttons, BorderLayout.EAST);
		add(above, BorderLayout.NORTH);
		add(stage, BorderLayout.CENTER);
		Pause.stays(this); // it only looks around
		say();
		applyTheme();
	}

	private JButton zoomButton(String name, String word, String hint, Runnable action) {
		JButton button = Look.button(name, word, null);
		button.setToolTipText(words.get(hint));
		button.getAccessibleContext().setAccessibleName(words.get(hint));
		button.putClientProperty("JButton.buttonType", "toolBarButton");
		button.addActionListener(e -> action.run());
		zoom.add(button);
		return button;
	}

	/** The map with the zoom in its corner, which the map goes on under. */
	private class Stage extends JPanel {

		private static final long serialVersionUID = 1L;

		Stage() {
			super(null);
			setOpaque(false); // beside the zoom's round corners is the colour of what is behind this
			add(zoom);
			add(allHidden);
			add(scroll);
		}

		@Override
		public boolean isOptimizedDrawingEnabled() {
			return false; // they overlap
		}

		@Override
		public void doLayout() {
			scroll.setBounds(0, 0, getWidth(), getHeight());
			scroll.doLayout();
			if (opening && scroll.getViewport().getWidth() > 0) {
				opening = false;
				if (isFull()) {
					full.fit();
				} else {
					canvas.fit(LEAST_ZOOM);
				}
			}
			int apart = UIScale.scale(16);
			Dimension size = zoom.getPreferredSize();
			Rectangle seen = scroll.getViewport().getBounds();
			zoom.setBounds(seen.x + seen.width - size.width - apart, seen.y + seen.height - size.height - apart, size.width, size.height);
			allHidden.setBounds(UIScale.scale(24), UIScale.scale(24), Math.max(0, getWidth() - UIScale.scale(48)), UIScale.scale(60));
		}
	}

	private class CanvasListener implements MapCanvas.Listener {

		@Override
		public void select(MFrag mfrag) {
			commands.select(mfrag);
		}

		@Override
		public void open(MFrag mfrag) {
			commands.open(mfrag);
		}

		@Override
		public void open(MFrag mfrag, Node node) {
			commands.open(mfrag, node);
		}

		@Override
		public void placed(FrameStep step) {
			commands.placed(step);
		}

		@Override
		public void showMenu(MFrag mfrag, int x, int y) {
			shownCanvas().showPopup(mfrag == null ? MapView.this.showMenu() : menuOf(mfrag), shownCanvas(), x, y);
		}
	}

	/** Places the MFrags of a model anew, and shows all of them if they fit. */
	void open(List<MFrag> mfrags) {
		read(mfrags);
		opening = true;
		stage.revalidate();
	}

	/** Shows the MFrags as they are now. */
	void read(List<MFrag> mfrags) {
		this.mfrags = mfrags;
		hidden.removeIf(one -> mfrags.stream().noneMatch(mfrag -> mfrag == one)); // it was deleted
		if (isFull()) { // only the drawing that shows is made
			full.show(mfrags, hidden);
		} else {
			canvas.show(new MTheoryMap(mfrags), hidden);
		}
		allHidden.setVisible(!mfrags.isEmpty() && hidden.size() == mfrags.size());
		say();
	}

	private void say() {
		meaning.setText(words.get("mapMeaning") + (extras.contains(MapCanvas.Extra.LINKS) ? " " + words.get("mapMeaningLinks") : ""));
	}

	/** Marks an MFrag. @param mfrag null for none */
	void select(MFrag mfrag) {
		canvas.select(mfrag);
		full.select(mfrag);
	}

	boolean isFull() {
		return kind.getSelectedIndex() == 1;
	}

	/** @return the canvas of the drawing that shows */
	UCanvas shownCanvas() {
		return isFull() ? full : canvas;
	}

	private void fit() {
		if (isFull()) {
			full.fit();
		} else {
			canvas.fit(0);
		}
	}

	/**
	 * What the status line says about the full MTheory before anyone saves it: how many of the model's MFrags are drawn,
	 * and how high the names are when the drawing fills the width of a page. With one frame only the first is said.
	 */
	String inPrint() {
		int all = mfrags.size(), shown = all - hidden.size();
		String counted = hidden.isEmpty() ? words.count("mfrags", all) : words.get("mapShownOf", shown, all);
		Rectangle drawn = full.getContentBounds();
		if (shown < 2 || drawn == null) {
			return counted + ".";
		}
		double points = Math.round(10 * UIScale.scale(NAME_SIZE) * FramePacking.Shape.TALL.scaleOf(drawn.getSize())) / 10.0;
		return counted + ". " + words.get("mapPrintPoints", words.decimal(points))
				+ (points < EASY_TO_READ ? " " + words.get("mapPrintSmall") : "");
	}

	boolean isShown(MFrag mfrag) {
		return !hidden.contains(mfrag);
	}

	int hiddenCount() {
		return hidden.size();
	}

	/** Takes an MFrag off the map or puts it back; the model stays as it is. */
	void setShown(MFrag mfrag, boolean shown) {
		if (shown ? hidden.remove(mfrag) : hidden.add(mfrag)) {
			read(mfrags);
			commands.hiddenChanged();
		}
	}

	/** @return the menu of the <i>Show</i> button */
	JPopupMenu showMenu() {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("mapShowMenu");
		for (MapCanvas.Extra extra : isFull() ? new MapCanvas.Extra[0] : MapCanvas.Extra.values()) {
			JCheckBoxMenuItem item = new JCheckBoxMenuItem(words.get(extra.key), extras.contains(extra));
			item.setName(extra.key);
			item.addActionListener(e -> {
				if (item.isSelected() ? extras.add(extra) : extras.remove(extra)) {
					open(mfrags); // the cards are elsewhere now
				}
			});
			menu.add(item);
		}
		if (isFull()) {
			addBox(menu, "fullVariables", full.showsVariables(), on -> full.setContent(on, full.showsStates()));
			addBox(menu, "fullStates", full.showsStates(), on -> full.setContent(full.showsVariables(), on));
		}
		if (menu.getComponentCount() > 0) {
			menu.addSeparator();
		}
		addShowAll(menu);
		return menu;
	}

	/** @return what can be done with an MFrag on the map */
	JPopupMenu menuOf(MFrag mfrag) {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("mapMenu");
		item(menu, "mapOpen", () -> commands.open(mfrag));
		item(menu, "mapHide", () -> setShown(mfrag, false));
		menu.addSeparator();
		addShowAll(menu);
		return menu;
	}

	/** @return the two shapes of <i>Arrange</i>; choosing one places every frame anew and brings all of them into the window */
	JPopupMenu arrangeMenu() {
		JPopupMenu menu = new JPopupMenu();
		for (FramePacking.Shape shape : FramePacking.Shape.values()) {
			String key = shape == FramePacking.Shape.WIDE ? "mapWide" : "mapTall";
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(words.get(key), full.getShape() == shape);
			item.setName(key);
			item.addActionListener(e -> {
				arrangeFrames(shape);
			});
			menu.add(item);
		}
		return menu;
	}

	/** Places every frame anew, saves the places and brings all of them into the window. */
	private void arrangeFrames(FramePacking.Shape shape) {
		Map<MFrag, Point2D> before = FrameStep.placesOf(mfrags);
		before.keySet().forEach(mfrag -> mfrag.setMapPosition(null)); // a hidden one takes a free place when it is back
		FramePacking.Shape was = full.getShape();
		full.setShape(shape);
		open(mfrags);
		full.savePlaces();
		full.fit();
		commands.placed(new FrameStep(before, FrameStep.placesOf(mfrags), true, words.get("arrange"))
				.shaped(() -> full.setShape(was), () -> full.setShape(shape)));
	}

	/** A box of the full MTheory: the menu stays open, so that the drawing shows at once what the box does. */
	private void addBox(JPopupMenu menu, String key, boolean ticked, Consumer<Boolean> action) {
		String name = words.get(key), says = words.get(key + "Says");
		// under the name, in the muted colour, what the box does
		JCheckBoxMenuItem item = new JCheckBoxMenuItem(
				KnowledgeBaseMenu.twoLines(name, says, false), ticked);
		item.setName(key);
		item.getAccessibleContext().setAccessibleName(name);
		item.getAccessibleContext().setAccessibleDescription(says);
		item.putClientProperty("CheckBoxMenuItem.doNotCloseOnMouseClick", Boolean.TRUE);
		item.addActionListener(e -> {
			action.accept(item.isSelected());
			open(mfrags);
			commands.hiddenChanged();
		});
		menu.add(item);
	}

	private void addShowAll(JPopupMenu menu) {
		item(menu, "mapShowAll", () -> {
			hidden.clear();
			read(mfrags);
			commands.hiddenChanged();
		}).setEnabled(!hidden.isEmpty());
	}

	private JMenuItem item(JPopupMenu menu, String key, Runnable action) {
		JMenuItem item = new JMenuItem(words.get(key));
		item.setName(key);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	/** @return what paints the whole map at 100%, without the dots behind it and the selection, as large as the picture is */
	JComponent picture() {
		return AnswerFiles.pictureOf(shownCanvas(), isFull() ? FramePacking.MARGIN : UIScale.scale(24));
	}

	/** @return whether there is something to save as a picture */
	boolean hasPicture() {
		return shownCanvas().getContentBounds() != null;
	}

	FullCanvas getFullCanvas() {
		return full;
	}

	/** @return the canvas of the cards, for tests */
	MapCanvas getCanvas() {
		return canvas;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (allHidden != null) { // null while JPanel's constructor calls this
			applyTheme();
			read(mfrags); // the font may be another one
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.canvas());
		above.setBackground(palette.nodeFill());
		above.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(9), UIScale.scale(20), UIScale.scale(9), UIScale.scale(8)));
		meaning.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(5), 0, 0, 0));
		Look.theme(meaning, Font.PLAIN, 0, false);
		Look.theme(allHidden, Font.PLAIN, 0, true);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(palette.canvas());
		zoom.setBackground(palette.nodeFill());
		zoom.putClientProperty("FlatLaf.style", "arc: 14");
		zoom.setBorder(new FlatLineBorder(new Insets(3, 5, 3, 5), palette.outline(), 1, 14));
	}
}
