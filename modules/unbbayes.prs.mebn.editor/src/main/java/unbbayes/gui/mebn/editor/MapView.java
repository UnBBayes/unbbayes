package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import com.formdev.flatlaf.ui.FlatLineBorder;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.MFrag;

/**
 * The <i>Map</i>: the whole MTheory with a card for each MFrag, beside the side bar (#2882). Above the {@link MapCanvas} a line says
 * what an arrow means, and <b>Show</b> adds what isn't there at first; the zoom is in the corner. Where the cards are isn't saved.
 */
class MapView extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the map asks the editor for. */
	interface Commands {

		/** An MFrag was selected on the map. */
		void select(MFrag mfrag);

		/** Goes to an MFrag in the <i>Model</i> view. */
		void open(MFrag mfrag);

		/** The user hid MFrags or shows them again. */
		void hiddenChanged();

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
	private final JScrollPane scroll;
	private final JTextArea meaning = Look.wrapped("");
	private final JTextArea allHidden;
	private final JPanel above = new JPanel(new BorderLayout());
	private final JButton show, zoomOut, zoomIn, fit;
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
		scroll = new JScrollPane(canvas);
		show = Look.button("mapShow", words.get("mapShow"), null);
		Look.opensMenu(show);
		show.addActionListener(e -> showMenu().show(show, 0, show.getHeight()));
		JButton picture = Look.button("mapSavePicture", words.get("savePicture"), null);
		picture.addActionListener(e -> commands.savePicture());
		zoomOut = zoomButton("mapZoomOut", "\u2212", "mapZoomOutHint", canvas::zoomOut);
		zoomIn = zoomButton("mapZoomIn", "+", "mapZoomInHint", canvas::zoomIn);
		fit = zoomButton("mapFit", words.get("mapFit"), "mapFitHint", () -> canvas.fit(0));
		meaning.setName("mapMeaning");
		allHidden = Look.wrapped(words.get("mapAllHidden"));
		allHidden.setName("mapAllHidden");

		stage = new Stage();
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		buttons.setOpaque(false);
		buttons.add(show);
		buttons.add(picture);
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
				canvas.fit(LEAST_ZOOM);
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
		public void showMenu(MFrag mfrag, int x, int y) {
			canvas.showPopup(mfrag == null ? MapView.this.showMenu() : menuOf(mfrag), canvas, x, y);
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
		canvas.show(new MTheoryMap(mfrags), hidden);
		allHidden.setVisible(!mfrags.isEmpty() && hidden.size() == mfrags.size());
		say();
	}

	private void say() {
		meaning.setText(words.get("mapMeaning") + (extras.contains(MapCanvas.Extra.LINKS) ? " " + words.get("mapMeaningLinks") : ""));
	}

	/** Marks an MFrag. @param mfrag null for none */
	void select(MFrag mfrag) {
		canvas.select(mfrag);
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
		for (MapCanvas.Extra extra : MapCanvas.Extra.values()) {
			JCheckBoxMenuItem item = new JCheckBoxMenuItem(words.get(extra.key), extras.contains(extra));
			item.setName(extra.key);
			item.addActionListener(e -> {
				if (item.isSelected() ? extras.add(extra) : extras.remove(extra)) {
					open(mfrags); // the cards are elsewhere now
				}
			});
			menu.add(item);
		}
		menu.addSeparator();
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
		Rectangle all = canvas.getContentBounds();
		int margin = UIScale.scale(24);
		JComponent picture = new JComponent() {

			private static final long serialVersionUID = 1L;

			@Override
			public void paint(Graphics g) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setColor(CanvasPalette.current().canvas());
				g2.fillRect(0, 0, getWidth(), getHeight());
				g2.translate(margin - all.x, margin - all.y);
				g2.setClip(all.x - margin, all.y - margin, getWidth(), getHeight());
				canvas.setGridSuppressed(true);
				try {
					canvas.paintUnmarked(g2);
				} finally {
					canvas.setGridSuppressed(false);
					g2.dispose();
				}
			}
		};
		picture.setSize(all.width + 2 * margin, all.height + 2 * margin);
		return picture;
	}

	/** @return whether there is something to save as a picture */
	boolean hasPicture() {
		return canvas.getContentBounds() != null;
	}

	/** @return the canvas, for the focus and for tests */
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
