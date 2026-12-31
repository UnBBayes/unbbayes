package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The learned arcs drawn, each with its share of resamples. A click selects an arc; with the keyboard, the arrow keys go
 * from one to the next. {@link KnownLayout} decides where things go.
 */
class ReviewPicture extends JComponent {

	private static final long serialVersionUID = 1L;

	private final Runnable selection;
	private List<String> names = new ArrayList<String>();
	private List<String[]> arcs = new ArrayList<String[]>();
	private List<String> said = new ArrayList<String>();
	private List<Boolean> open = new ArrayList<Boolean>();
	private KnownLayout layout;
	private int placedFor;
	/** The index of the selected arc, -1 for none */
	int selected = -1;

	/** @param selection to run when another arc is selected */
	ReviewPicture(Runnable selection) {
		this.selection = selection;
		setName("reviewPicture");
		setFont(UIManager.getFont("Label.font"));
		setFocusable(true);
		addPropertyChangeListener("font", e -> layout = null);
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				revalidate();
			}
		});
		addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				repaint();
			}

			@Override
			public void focusLost(FocusEvent e) {
				repaint();
			}
		});
		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				requestFocusInWindow();
				select(arcAt(e.getX() - margin(), e.getY()));
			}
		});
		for (String key : new String[] { "LEFT", "UP", "RIGHT", "DOWN" }) {
			int by = key.equals("LEFT") || key.equals("UP") ? -1 : 1;
			getInputMap().put(KeyStroke.getKeyStroke(key), key);
			getActionMap().put(key, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					int count = ReviewPicture.this.arcs.size();
					if (count > 0) {
						select(selected < 0 ? 0 : (selected + by + count) % count);
					}
				}
			});
		}
	}

	/**
	 * @param variables the names of the variables
	 * @param pairs     the two ends of each arc
	 * @param words     what is written on each arc
	 * @param dashed    for each arc, whether its direction is open
	 */
	void show(List<String> variables, List<String[]> pairs, List<String> words, List<Boolean> dashed) {
		names = variables;
		arcs = pairs;
		said = words;
		open = dashed;
		selected = -1;
		layout = null;
		revalidate();
		repaint();
	}

	void select(int arc) {
		selected = arc;
		selection.run();
		repaint();
	}

	private int arcAt(double x, double y) {
		List<KnownLayout.Arrow> arrows = placed().arrows;
		for (int i = 0; i < arrows.size(); i++) {
			KnownLayout.Arrow arrow = arrows.get(i);
			if (arrow.label != null && arrow.label.contains(x, y)) {
				return i;
			}
		}
		for (int i = 0; i < arrows.size(); i++) {
			List<Point2D> path = arrows.get(i).path;
			for (int leg = 1; leg < path.size(); leg++) {
				if (new Line2D.Double(path.get(leg - 1), path.get(leg)).ptSegDist(x, y) < UIScale.scale(5)) {
					return i;
				}
			}
		}
		return -1;
	}

	private static int margin() {
		return UIScale.scale(16);
	}

	KnownLayout placed() {
		int width = (getWidth() > 0 ? getWidth() : UIScale.scale(600)) - 2 * margin();
		if (layout == null || width != placedFor) {
			FontMetrics metrics = getFontMetrics(getFont().deriveFont(Font.BOLD));
			layout = new KnownLayout(names, arcs, said, text -> metrics.stringWidth(KnownPicture.shortened(text)), width);
			placedFor = width;
		}
		return layout;
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.CANVAS;
				}
			};
		}
		return accessibleContext;
	}

	@Override
	public Dimension getPreferredSize() {
		double bottom = placed().height;
		for (KnownLayout.Arrow arrow : placed().arrows) {
			for (Point2D point : arrow.path) {
				bottom = Math.max(bottom, point.getY());
			}
		}
		return new Dimension(UIScale.scale(200), (int) bottom + UIScale.scale(24));
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		CanvasPalette palette = CanvasPalette.current();
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(palette.canvas());
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setColor(isFocusOwner() ? palette.accent() : palette.divider());
		g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
		g.translate(margin(), 0);
		List<KnownLayout.Arrow> arrows = placed().arrows;
		for (int i = 0; i < arrows.size(); i++) {
			List<Point2D> path = arrows.get(i).path;
			g.setColor(i == selected ? palette.accent() : palette.mutedText());
			float thick = UIScale.scale(i == selected ? 2.2f : 1.3f);
			g.setStroke(open.get(i)
					? new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10,
							new float[] { UIScale.scale(6f), UIScale.scale(4f) }, 0)
					: new BasicStroke(thick));
			Path2D way = new Path2D.Double();
			way.moveTo(path.get(0).getX(), path.get(0).getY());
			for (Point2D point : path) {
				way.lineTo(point.getX(), point.getY());
			}
			g.draw(way);
			Point2D end = path.get(path.size() - 1), before = path.get(path.size() - 2);
			double length = Math.max(1, end.distance(before));
			KnownPicture.head(g, end.getX(), end.getY(), (end.getX() - before.getX()) / length,
					(end.getY() - before.getY()) / length);
		}
		Font font = getFont();
		g.setFont(font.deriveFont(Font.BOLD));
		g.setStroke(new BasicStroke(UIScale.scale(1.3f)));
		int round = UIScale.scale(14);
		for (KnownLayout.Box box : placed().boxes) {
			Rectangle at = box.at;
			g.setColor(palette.nodeFill());
			g.fillRoundRect(at.x, at.y, at.width, at.height, round, round);
			g.setColor(palette.outline());
			g.drawRoundRect(at.x, at.y, at.width, at.height, round, round);
			g.setColor(palette.text());
			KnownPicture.text(g, KnownPicture.fit(KnownPicture.shortened(box.text), g.getFontMetrics(),
					at.width - UIScale.scale(12)), at.getCenterX(), at.getCenterY());
		}
		g.setFont(font.deriveFont(Font.BOLD, font.getSize2D() - 1));
		for (int i = 0; i < arrows.size(); i++) {
			Rectangle at = arrows.get(i).label;
			if (at != null) {
				g.setColor(palette.nodeFill());
				g.fillRoundRect(at.x, at.y, at.width, at.height, at.height, at.height);
				g.setColor(i == selected ? palette.accent() : palette.mutedText());
				g.drawRoundRect(at.x, at.y, at.width, at.height, at.height, at.height);
				g.setColor(palette.text());
				KnownPicture.text(g, arrows.get(i).text, at.getCenterX(), at.getCenterY());
			}
		}
		g.dispose();
	}
}
