package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.geom.RoundRectangle2D;
import java.util.concurrent.CancellationException;

import javax.swing.BorderFactory;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.NumericNodes;
import unbbayes.controller.AddedSteps;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The small window about a number of a compiled network in Core 4.x (#4031, docs/design/numeric-nodes.md, <i>Beliefs</i>): it holds a
 * {@link KnownPanel} over the canvas, in the first corner where it doesn't cover the card of its number. It stays open and goes to the
 * number that is selected.
 */
final class NumberWindow {

	private static final int GAP = 12;
	private static final int ROUND = 12;

	private final NetworkWindow window;
	private KnownPanel panel;
	private JPanel frame;
	private boolean follows;

	NumberWindow(NetworkWindow window) {
		this.window = window;
	}

	/** @return the open panel, or null */
	KnownPanel getPanel() {
		return panel;
	}

	/** @return whether the node is a number of the compiled network, so that the window is open now */
	boolean open(Node node) {
		if (!window.isCompiled() || !NumericNodes.isNumber(node)) {
			return false;
		}
		if (panel == null) {
			panel = new KnownPanel(window.getController().getSENController(), number -> addSteps(window, panel, number), this::closeAndReturn, this::place);
			frame = new Frame(panel);
			window.getLayeredPane().add(frame, JLayeredPane.PALETTE_LAYER);
			listen();
		}
		leaveAndShow(node);
		panel.focusFirst();
		return true;
	}

	/** Goes to another number. Another kind of node changes nothing. */
	void follow(Node node) {
		if (panel != null && node != panel.getNode() && NumericNodes.isNumber(node)) {
			leaveAndShow(node);
		}
	}

	/** A click on another number comes before the field loses the focus, and what was typed there counts. */
	private void leaveAndShow(Node node) {
		panel.leave();
		panel.show((ProbabilisticNode) node);
		place();
	}

	/** @return null, or why no steps were added */
	static String addSteps(NetworkWindow window, KnownPanel panel, ProbabilisticNode number) {
		AddedSteps[] added = { null };
		try {
			String refused = window.getGraphPane().recordNumberChange(refresh -> added[0] = window.getController().getSENController()
					.addStepsThere(number, DistributionPanel.word("knownAddSteps"), refresh));
			if (added[0] != null && added[0].isCanceled()) {
				panel.saySomeSteps();
			}
			return refused;
		} catch (CancellationException e) {
			return e.getMessage();
		}
	}

	/** The answer has changed. */
	void refresh() {
		if (panel == null) {
			return;
		}
		if (NumericNodes.isNumber(panel.getNode()) && window.getController().getSingleEntityNetwork().getNodes().contains(panel.getNode())) {
			panel.refresh();
			place();
		} else {
			close();
		}
	}

	void close() {
		if (panel != null) {
			panel.close(); // removing the field that has the focus takes it away, and that must not observe anything
			window.getLayeredPane().remove(frame);
			window.getLayeredPane().repaint(frame.getBounds());
			panel = null;
			frame = null;
		}
	}

	private void closeAndReturn() {
		close();
		window.getGraphPane().requestFocusInWindow();
	}

	private void listen() {
		if (follows) {
			return;
		}
		follows = true;
		ComponentAdapter again = new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				place();
			}

			@Override
			public void componentMoved(ComponentEvent e) {
				place();
			}
		};
		window.getJspGraph().addComponentListener(again);
		window.getLayeredPane().addComponentListener(again);
	}

	/** Puts the window where it doesn't cover its number. If no corner is free, it moves the canvas. */
	void place() {
		if (panel == null) {
			return;
		}
		JLayeredPane layers = window.getLayeredPane();
		JViewport viewport = window.getJspGraph().getViewport();
		Rectangle canvas = SwingUtilities.convertRectangle(viewport.getParent(), viewport.getBounds(), layers);
		int gap = UIScale.scale(GAP);
		Dimension wanted = frame.getPreferredSize();
		int height = Math.min(wanted.height, canvas.height - 2 * gap);
		if (canvas.width <= 0 || height <= 0) {
			return; // it isn't laid out yet; the listener calls again
		}
		int right = Math.max(canvas.x, canvas.x + canvas.width - wanted.width - gap);
		int left = canvas.x + gap;
		int top = canvas.y + gap;
		int bottom = canvas.y + canvas.height - height - gap;
		Rectangle card = cardOf(panel.getNode(), layers);
		Rectangle best = null;
		int least = Integer.MAX_VALUE;
		for (Point corner : new Point[] { new Point(right, top), new Point(left, top), new Point(right, bottom), new Point(left, bottom) }) {
			Rectangle there = new Rectangle(corner.x, corner.y, wanted.width, height);
			Rectangle covered = card == null ? new Rectangle() : there.intersection(card);
			int size = covered.isEmpty() ? 0 : covered.width * covered.height;
			if (size < least) {
				least = size;
				best = there;
			}
		}
		if (!best.equals(frame.getBounds())) {
			frame.setBounds(best);
			frame.validate();
		}
		if (least > 0) {
			moveAway(card, best, viewport, gap);
		}
	}

	private Rectangle cardOf(Node node, Component above) {
		GraphPane canvas = window.getGraphPane();
		UShape card = canvas.getNodeUShape(node);
		if (card == null) {
			return null;
		}
		double zoom = canvas.getZoom();
		Rectangle at = card.getBounds();
		at.setRect(at.x * zoom, at.y * zoom, at.width * zoom, at.height * zoom);
		return SwingUtilities.convertRectangle(canvas, at, above);
	}

	/** Scrolls, as far as the canvas goes, until the card is beside the window. */
	private void moveAway(Rectangle card, Rectangle there, JViewport viewport, int gap) {
		Point now = viewport.getViewPosition();
		int most = Math.max(0, viewport.getViewSize().width - viewport.getExtentSize().width);
		boolean atRight = there.x + there.width / 2 > viewport.getWidth() / 2 + SwingUtilities.convertPoint(viewport, 0, 0, window.getLayeredPane()).x;
		int by = atRight ? card.x + card.width + gap - there.x : card.x - gap - there.x - there.width;
		int next = Math.max(0, Math.min(most, now.x + by));
		if (next != now.x) {
			viewport.setViewPosition(new Point(next, now.y));
		}
	}

	/** A round border in the colours of the canvas. */
	private static final class Frame extends JPanel {

		private static final long serialVersionUID = 1L;

		Frame(KnownPanel panel) {
			super(new BorderLayout());
			setName("numberWindow");
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), UIScale.scale(2), UIScale.scale(2), UIScale.scale(2)));
			JScrollPane scroll = new JScrollPane(panel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(BorderFactory.createEmptyBorder());
			scroll.setOpaque(false);
			scroll.getViewport().setOpaque(false);
			scroll.getVerticalScrollBar().setUnitIncrement(16);
			add(scroll);
			addMouseListener(new MouseAdapter() { // a click beside the fields mustn't reach the canvas behind them
			});
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int round = UIScale.scale(ROUND);
			RoundRectangle2D.Double shape = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, round, round);
			g2.setColor(getBackground());
			g2.fill(shape);
			g2.setColor(CanvasPalette.current().outline());
			g2.setStroke(new BasicStroke(1));
			g2.draw(shape);
			g2.dispose();
		}
	}
}
