package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.UCanvas;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;

/**
 * The full MTheory (#4745): every MFrag as a {@link FullFrame} with all its nodes, placed by {@link FramePacking}. It is for
 * looking: a click selects an MFrag and a double-click opens it.
 */
class FullCanvas extends UCanvas {

	private static final long serialVersionUID = 1L;
	/** How far <b>Alt</b> with an arrow moves a frame. */
	private static final int STEP = 10;

	private final transient MapCanvas.Listener listener;
	private final Words words;
	/** The frames that are shown, and where each one is. */
	private transient List<FullFrame> frames = new ArrayList<FullFrame>();
	private transient List<Rectangle> places = new ArrayList<Rectangle>();
	private MFrag selected;
	/** The MFrag whose frame the pointer pressed: it is under the pointer, so selecting it scrolls nothing. */
	private MFrag pointed;
	/** The frame that the pointer drags, or -1, and where in it the pointer is. */
	private int dragged = -1;
	private Point grip;
	/** Where the dragged frame was when it was pressed. */
	private Point start;
	private boolean moved;
	/** What <i>Show</i> has ticked. */
	private boolean variables = true, states = true;
	/** What <i>Arrange</i> has chosen. */
	private FramePacking.Shape shape = FramePacking.Shape.WIDE;

	FullCanvas(Words words, MapCanvas.Listener listener) {
		this.words = words;
		this.listener = listener;
		setName("fullCanvas");
		getAccessibleContext().setAccessibleName(words.get("mapFull"));
	}

	/** Draws a model's MFrags, placed anew. @param hidden the MFrags that the user took off the map */
	void show(List<MFrag> mfrags, Set<MFrag> hidden) {
		frames = new ArrayList<FullFrame>();
		List<Dimension> sizes = new ArrayList<Dimension>();
		for (MFrag mfrag : mfrags) {
			if (!hidden.contains(mfrag)) {
				FullFrame frame = new FullFrame(mfrag, words, variables, states);
				frames.add(frame);
				sizes.add(frame.getSize());
			}
		}
		places = FramePacking.arrange(sizes, shape);
		for (Rectangle place : places) {
			place.translate(FramePacking.MARGIN, FramePacking.MARGIN);
		}
		if (frames.stream().anyMatch(frame -> frame.getMFrag().getMapPosition() != null)) {
			placeAsSaved();
		}
		resize();
		describe();
		revalidate();
		repaint();
	}

	/** The frames go where they were saved; one that is new takes a free place, and one that grew pushes others. */
	private void placeAsSaved() {
		List<Rectangle> taken = new ArrayList<Rectangle>();
		List<Integer> unknown = new ArrayList<Integer>();
		for (int i = 0; i < frames.size(); i++) {
			Point2D at = frames.get(i).getMFrag().getMapPosition();
			if (at == null) {
				unknown.add(i);
			} else {
				places.get(i).setLocation((int) Math.round(at.getX()), (int) Math.round(at.getY()));
				taken.add(places.get(i));
			}
		}
		for (int i : unknown) {
			Rectangle first = new Rectangle(new Point(FramePacking.MARGIN, FramePacking.MARGIN), places.get(i).getSize());
			places.get(i).setLocation(FramePacking.nearestFree(first, taken));
			taken.add(places.get(i));
		}
		FramePacking.makeRoom(places);
	}

	private void resize() {
		Rectangle all = getContentBounds();
		Dimension size = all == null ? new Dimension() : new Dimension(all.x + all.width + FramePacking.MARGIN,
				all.y + all.height + FramePacking.MARGIN);
		setModelPreferredSize(size, size);
	}

	/**
	 * Puts a frame at a place that is free, and from now on every frame has a saved place. A frame that ends where it was
	 * changes nothing.
	 */
	private void put(int at, Point from, Point place) {
		if (place.equals(from)) {
			places.get(at).setLocation(from);
			repaint();
			return;
		}
		List<MFrag> shown = shownMFrags();
		Map<MFrag, Point2D> before = FrameStep.placesOf(shown);
		places.get(at).setLocation(place);
		for (int i = 0; i < frames.size(); i++) {
			// one that only made room for a larger frame keeps the place that the user chose
			if (i == at || shown.get(i).getMapPosition() == null) {
				shown.get(i).setMapPosition(places.get(i).getLocation());
			}
		}
		resize();
		revalidate();
		scrollRectToVisible(places.get(at));
		repaint();
		listener.placed(new FrameStep(before, FrameStep.placesOf(shown), false, words.get("moveFrame")));
	}

	private List<MFrag> shownMFrags() {
		List<MFrag> shown = new ArrayList<MFrag>();
		for (FullFrame frame : frames) {
			shown.add(frame.getMFrag());
		}
		return shown;
	}

	/** Saves the place where each frame is now. */
	void savePlaces() {
		for (int i = 0; i < frames.size(); i++) {
			frames.get(i).getMFrag().setMapPosition(places.get(i).getLocation());
		}
	}

	/** @return every place but that of one frame */
	private List<Rectangle> others(int at) {
		List<Rectangle> others = new ArrayList<Rectangle>(places);
		others.remove(at); // by its index: two places may be equal
		return others;
	}

	boolean showsVariables() {
		return variables;
	}

	boolean showsStates() {
		return states;
	}

	/** What the frames have from the next {@link #show} on. */
	void setContent(boolean withVariables, boolean withStates) {
		variables = withVariables;
		states = withStates;
	}

	FramePacking.Shape getShape() {
		return shape;
	}

	/** How frames without a saved place are placed from the next {@link #show} on. */
	void setShape(FramePacking.Shape chosen) {
		shape = chosen;
	}

	/** Marks an MFrag's frame. @param mfrag null for none */
	void select(MFrag mfrag) {
		selected = mfrag;
		int at = indexOf(mfrag);
		describe();
		if (mfrag != pointed) {
			pointed = null;
			if (at >= 0) {
				scrollRectToVisible(places.get(at));
			}
		}
		repaint();
	}

	/** @return where an MFrag's frame is, at 100%; null if it isn't shown */
	Rectangle placeOf(MFrag mfrag) {
		int at = indexOf(mfrag);
		return at < 0 ? null : new Rectangle(places.get(at));
	}

	private int indexOf(MFrag mfrag) {
		for (int i = 0; i < frames.size(); i++) {
			if (frames.get(i).getMFrag() == mfrag) {
				return i;
			}
		}
		return -1;
	}

	/** Says for a screen reader what the marked frame has. */
	private void describe() {
		int at = indexOf(selected);
		String said = null;
		if (at >= 0) {
			MFrag mfrag = frames.get(at).getMFrag();
			said = String.join(", ", mfrag.getName(), words.count("mapResidents", mfrag.getResidentNodeList().size()),
					words.count("fullInputs", mfrag.getInputNodeList().size()),
					words.count("fullContexts", mfrag.getContextNodeList().size()),
					words.count("fullVariables", mfrag.getOrdinaryVariableList().size()));
		}
		getAccessibleContext().setAccessibleDescription(said);
	}

	/** All of it in the window, and never larger than it is. */
	void fit() {
		zoomToFit();
		setZoom(Math.min(1, getZoom()));
		Dimension size = getModelPreferredSize();
		setModelPreferredSize(size, size);
		revalidate();
	}

	@Override
	public Rectangle getContentBounds() {
		if (places == null || places.isEmpty()) { // null while Core's constructor asks
			return null;
		}
		Rectangle all = new Rectangle(places.get(0));
		for (Rectangle place : places) {
			all.add(place);
		}
		return all;
	}

	@Override
	public void paintComponent(Graphics g) {
		super.paintComponent(g);
		paintFrames((Graphics2D) g, selected);
	}

	/** Paints the frames without a selection, for a picture. */
	void paintUnmarked(Graphics2D g) {
		paintFrames(g, null);
	}

	private void paintFrames(Graphics2D g, MFrag marked) {
		for (int i = 0; i < frames.size(); i++) {
			Graphics2D own = (Graphics2D) g.create();
			own.translate(places.get(i).x, places.get(i).y);
			frames.get(i).paint(own, frames.get(i).getMFrag() == marked);
			own.dispose();
		}
	}

	private int frameAt(Point place) {
		for (int i = places.size() - 1; i >= 0; i--) {
			if (places.get(i).contains(place)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public void mousePressed(MouseEvent e) {
		requestFocusInWindow();
		int at = frameAt(e.getPoint());
		pointed = at < 0 ? null : frames.get(at).getMFrag();
		if (at >= 0 && frames.get(at).getMFrag() != selected) {
			listener.select(frames.get(at).getMFrag());
		}
		if (at >= 0 && SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger()) {
			Point in = new Point(e.getX() - places.get(at).x, e.getY() - places.get(at).y);
			if (frames.get(at).nodeAt(in) == null) { // a frame is moved by its name or a free place in it
				dragged = at;
				grip = in;
				start = places.get(at).getLocation();
				moved = false;
			}
		}
		menu(e);
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		if (dragged >= 0 && moved) {
			put(dragged, start, FramePacking.nearestFree(places.get(dragged), others(dragged)));
		}
		dragged = -1;
		menu(e);
	}

	private void menu(MouseEvent e) {
		if (e.isPopupTrigger()) {
			int at = frameAt(e.getPoint());
			listener.showMenu(at < 0 ? null : frames.get(at).getMFrag(), e.getX(), e.getY());
		}
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		int at = frameAt(e.getPoint());
		if (at >= 0 && SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
			Point corner = places.get(at).getLocation();
			Node node = frames.get(at).nodeAt(new Point(e.getX() - corner.x, e.getY() - corner.y));
			if (node == null) {
				listener.open(frames.get(at).getMFrag());
			} else {
				listener.open(frames.get(at).getMFrag(), node);
			}
		}
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		// Core moves the canvas with Space or the middle button before this
		if (dragged >= 0) {
			Point to = new Point(e.getX() - grip.x, e.getY() - grip.y);
			if (moved || to.distance(places.get(dragged).getLocation()) > 3) { // a click that shakes moves nothing
				moved = true;
				places.get(dragged).setLocation(to);
				repaint();
			}
		}
	}

	@Override
	public void keyPressed(KeyEvent e) {
		pointed = null; // from the keyboard on, the selected frame is brought into view
		int from = indexOf(selected);
		if (e.getModifiersEx() == InputEvent.ALT_DOWN_MASK && from >= 0) {
			int right = e.getKeyCode() == KeyEvent.VK_LEFT ? -1 : e.getKeyCode() == KeyEvent.VK_RIGHT ? 1 : 0;
			int down = e.getKeyCode() == KeyEvent.VK_UP ? -1 : e.getKeyCode() == KeyEvent.VK_DOWN ? 1 : 0;
			if (right != 0 || down != 0) {
				e.consume();
				put(from, places.get(from).getLocation(), FramePacking.step(places.get(from), right, down, STEP, others(from)));
			}
			return;
		}
		if (e.getModifiersEx() != 0 && e.getKeyCode() != KeyEvent.VK_F10 || frames.isEmpty()) {
			return;
		}
		switch (e.getKeyCode()) {
		case KeyEvent.VK_LEFT:
			go(from, -1, 0, e);
			break;
		case KeyEvent.VK_RIGHT:
			go(from, 1, 0, e);
			break;
		case KeyEvent.VK_UP:
			go(from, 0, -1, e);
			break;
		case KeyEvent.VK_DOWN:
			go(from, 0, 1, e);
			break;
		case KeyEvent.VK_ENTER:
			if (from >= 0) {
				e.consume();
				listener.open(selected);
			}
			break;
		case KeyEvent.VK_F10:
			if (!e.isShiftDown()) {
				break;
			}
			// falls through: Shift+F10 is the menu key of keyboards without one
		case KeyEvent.VK_CONTEXT_MENU:
			e.consume();
			int in = UIScale.scale(20);
			Point at = from < 0 ? new Point() : new Point(places.get(from).x + in, places.get(from).y + in);
			listener.showMenu(from < 0 ? null : selected, at.x, at.y);
			break;
		default:
		}
	}

	@Override
	public void keyReleased(KeyEvent e) {
		// Core's canvas has states here
	}

	/** Goes to the nearest frame that way; a frame straight ahead is nearer than one that is off to the side. */
	private void go(int from, int right, int down, KeyEvent e) {
		e.consume(); // or the scroll pane would move too
		int nearest = from < 0 ? 0 : -1;
		double least = Double.MAX_VALUE;
		for (int i = 0; from >= 0 && i < places.size(); i++) {
			double x = places.get(i).getCenterX() - places.get(from).getCenterX();
			double y = places.get(i).getCenterY() - places.get(from).getCenterY();
			double ahead = x * right + y * down, aside = Math.abs(x * down) + Math.abs(y * right);
			if (ahead > 0 && ahead + 2 * aside < least) {
				least = ahead + 2 * aside;
				nearest = i;
			}
		}
		if (nearest >= 0) {
			listener.select(frames.get(nearest).getMFrag());
		}
	}
}
