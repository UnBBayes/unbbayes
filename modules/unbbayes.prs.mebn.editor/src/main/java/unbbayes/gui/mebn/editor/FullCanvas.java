package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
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

	private final transient MapCanvas.Listener listener;
	private final Words words;
	/** The frames that are shown, and where each one is. */
	private transient List<FullFrame> frames = new ArrayList<FullFrame>();
	private transient List<Rectangle> places = new ArrayList<Rectangle>();
	private MFrag selected;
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
		Rectangle all = getContentBounds();
		Dimension size = all == null ? new Dimension() : new Dimension(all.x + all.width + FramePacking.MARGIN,
				all.y + all.height + FramePacking.MARGIN);
		setModelPreferredSize(size, size);
		describe();
		revalidate();
		repaint();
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

	/** How the frames are placed from the next {@link #show} on. */
	void setShape(FramePacking.Shape chosen) {
		shape = chosen;
	}

	/** Marks an MFrag's frame. @param mfrag null for none */
	void select(MFrag mfrag) {
		selected = mfrag;
		int at = indexOf(mfrag);
		describe();
		if (at >= 0) {
			scrollRectToVisible(places.get(at));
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
		if (at >= 0 && frames.get(at).getMFrag() != selected) {
			listener.select(frames.get(at).getMFrag());
		}
		menu(e);
	}

	@Override
	public void mouseReleased(MouseEvent e) {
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
	}

	@Override
	public void keyPressed(KeyEvent e) {
		int from = indexOf(selected);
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
