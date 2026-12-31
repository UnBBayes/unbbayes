package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The lines of <i>What you already know</i> drawn: the variables, and an arrow for each pair that a line is about.
 * {@link KnownLayout} decides where things go. The rows above say the same, for the keyboard and a screen reader.
 */
class KnownPicture extends JComponent {

	private static final long serialVersionUID = 1L;

	/** With more variables than this a picture can't be read, so there is none. */
	static final int MOST_VARIABLES = 60;

	private final ResourceBundle words;
	private final KnownLines known;
	private List<String> names = new ArrayList<String>();
	private Set<KnownLines.Line> wrong = new HashSet<KnownLines.Line>();
	private KnownLayout layout;
	private int placedFor;

	KnownPicture(ResourceBundle words, KnownLines known) {
		this.words = words;
		this.known = known;
		setName("knownPicture");
		setFont(UIManager.getFont("Label.font"));
		setToolTipText(""); // registers it; the text is decided when it is asked for
		addPropertyChangeListener("font", e -> layout = null);
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				revalidate(); // the rows wrap at the width
			}
		});
	}

	/** Shows the variables, with these lines marked as ones that can't hold. */
	void show(List<String> variables, Set<KnownLines.Line> cannotHold) {
		names = variables;
		wrong = cannotHold;
		setVisible(names.size() > 1);
		layout = null;
		getAccessibleContext().setAccessibleName(words.getString("knownPicture"));
		getAccessibleContext().setAccessibleDescription(tooMany() ? tooManySaid() : said());
		revalidate();
		repaint();
	}

	private boolean tooMany() {
		return names.size() > MOST_VARIABLES;
	}

	private String tooManySaid() {
		return MessageFormat.format(words.getString("knownTooMany"), MOST_VARIABLES);
	}

	/** The arrows in the words of the rows, for a screen reader. */
	private String said() {
		StringBuilder said = new StringBuilder();
		for (KnownLayout.Arrow arrow : placed().arrows) {
			said.append(said(arrow)).append(". ");
		}
		return said.toString();
	}

	/** What one arrow says, and that it can't hold where it can't: the colour alone would not tell everybody. */
	private String said(KnownLayout.Arrow arrow) {
		StringBuilder said = new StringBuilder();
		for (KnownLines.Kind kind : arrow.kinds) {
			said.append(said.length() == 0 ? "" : ", ").append(arrow.from.text).append(' ')
					.append(words.getString("line." + kind.name())).append(' ').append(arrow.to.text);
		}
		if (arrow.wrong) {
			said.append(" (").append(words.getString("knownCannotHold")).append(')');
		}
		return said.toString();
	}

	/** Room around the layout, for the arrows that bend past the outermost boxes. */
	private static int margin() {
		return UIScale.scale(16);
	}

	/** Where things go at the present width; made again only when the lines, the width or the font change. */
	KnownLayout placed() {
		int width = (getWidth() > 0 ? getWidth() : UIScale.scale(600)) - 2 * margin();
		if (layout == null || width != placedFor) {
			FontMetrics metrics = getFontMetrics(getFont().deriveFont(Font.BOLD));
			List<String> variables = tooMany() ? new ArrayList<String>() : names;
			layout = new KnownLayout(words, variables, known.lines, wrong, metrics::stringWidth, width);
			placedFor = width;
		}
		return layout;
	}

	@Override
	public String getToolTipText(MouseEvent e) {
		double x = e.getX() - margin(), y = e.getY();
		FontMetrics metrics = getFontMetrics(getFont().deriveFont(Font.BOLD));
		for (KnownLayout.Box box : placed().boxes) {
			if (box.at.contains(x, y)) {
				return metrics.stringWidth(box.text) > box.at.width - UIScale.scale(12) ? box.text : null;
			}
		}
		for (KnownLayout.Arrow arrow : placed().arrows) {
			if (arrow.label != null && arrow.label.contains(x, y)) {
				return said(arrow);
			}
			for (int i = 1; i < arrow.path.size(); i++) {
				if (new Line2D.Double(arrow.path.get(i - 1), arrow.path.get(i)).ptSegDist(x, y) < UIScale.scale(5)) {
					return said(arrow);
				}
			}
		}
		return null;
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

	/** How far down the boxes and the arrows reach. */
	private int bottom() {
		double bottom = placed().height;
		for (KnownLayout.Arrow arrow : placed().arrows) {
			for (Point2D point : arrow.path) {
				bottom = Math.max(bottom, point.getY());
			}
		}
		return (int) bottom;
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getWidth() > 0 ? getWidth() : UIScale.scale(600);
		int height = tooMany() ? UIScale.scale(40)
				: bottom() + UIScale.scale(24) + legendRows(getFontMetrics(getFont()), width).size() * UIScale.scale(20);
		return new Dimension(UIScale.scale(200), height);
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		CanvasPalette palette = CanvasPalette.current();
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(palette.canvas());
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setColor(palette.divider());
		g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
		if (tooMany()) {
			g.setFont(getFont());
			g.setColor(palette.mutedText());
			text(g, tooManySaid(), getWidth() / 2.0, getHeight() / 2.0);
			g.dispose();
			return;
		}
		g.translate(margin(), 0);
		KnownLayout placed = placed();
		for (KnownLayout.Arrow arrow : placed.arrows) {
			g.setColor(color(palette, arrow));
			g.setStroke(stroke(drawnAs(arrow), arrow.wrong));
			Path2D way = new Path2D.Double();
			way.moveTo(arrow.path.get(0).getX(), arrow.path.get(0).getY());
			for (Point2D point : arrow.path) {
				way.lineTo(point.getX(), point.getY());
			}
			g.draw(way);
			Point2D end = arrow.path.get(arrow.path.size() - 1), before = arrow.path.get(arrow.path.size() - 2);
			double length = Math.max(1, end.distance(before));
			head(g, end.getX(), end.getY(), (end.getX() - before.getX()) / length, (end.getY() - before.getY()) / length);
		}
		Font font = getFont();
		g.setFont(font.deriveFont(Font.BOLD));
		int round = UIScale.scale(14);
		for (KnownLayout.Box box : placed.boxes) {
			Rectangle at = box.at;
			g.setColor(box.others ? palette.canvas() : palette.nodeFill());
			g.fillRoundRect(at.x, at.y, at.width, at.height, round, round);
			g.setColor(palette.outline());
			g.setStroke(box.others ? stroke(KnownLines.Kind.BEFORE, false) : new BasicStroke(UIScale.scale(1.3f)));
			g.drawRoundRect(at.x, at.y, at.width, at.height, round, round);
			g.setColor(palette.text());
			text(g, fit(box.text, g.getFontMetrics(), at.width - UIScale.scale(12)), at.getCenterX(), at.getCenterY());
		}
		g.setFont(font.deriveFont(Font.BOLD, font.getSize2D() - 1));
		for (KnownLayout.Arrow arrow : placed.arrows) {
			Rectangle at = arrow.label;
			if (at != null) {
				g.setColor(palette.nodeFill());
				g.fillRoundRect(at.x, at.y, at.width, at.height, at.height, at.height);
				g.setColor(color(palette, arrow));
				g.setStroke(new BasicStroke(UIScale.scale(1f)));
				g.drawRoundRect(at.x, at.y, at.width, at.height, at.height, at.height);
				g.setColor(palette.text());
				text(g, placed.said(arrow), at.getCenterX(), at.getCenterY());
			}
		}
		g.translate(-margin(), 0);
		legend(g, palette, font);
		g.dispose();
	}

	private static KnownLines.Kind drawnAs(KnownLayout.Arrow arrow) {
		return arrow.kinds.contains(KnownLines.Kind.MUST) ? KnownLines.Kind.MUST
				: arrow.kinds.contains(KnownLines.Kind.BEFORE) ? KnownLines.Kind.BEFORE : KnownLines.Kind.CANT;
	}

	private static Color color(CanvasPalette palette, KnownLayout.Arrow arrow) {
		return arrow.wrong ? palette.warning()
				: drawnAs(arrow) == KnownLines.Kind.MUST ? palette.accent() : palette.mutedText();
	}

	/** Solid for an arc that will be there, long dashes for an order, dots for an arc that can't be there. */
	private static BasicStroke stroke(KnownLines.Kind kind, boolean wrong) {
		float thick = UIScale.scale(kind == KnownLines.Kind.MUST || wrong ? 2f : 1.3f);
		if (kind == KnownLines.Kind.MUST) {
			return new BasicStroke(thick);
		}
		float[] dashes = kind == KnownLines.Kind.BEFORE ? new float[] { UIScale.scale(6f), UIScale.scale(4f) }
				: new float[] { UIScale.scale(2f), UIScale.scale(3f) };
		return new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, dashes, 0);
	}

	/** The entries of the legend, on as many lines as the width takes. */
	private List<List<KnownLines.Kind>> legendRows(FontMetrics metrics, int width) {
		List<List<KnownLines.Kind>> rows = new ArrayList<List<KnownLines.Kind>>();
		int x = 0;
		for (KnownLines.Kind kind : new KnownLines.Kind[] { KnownLines.Kind.MUST, KnownLines.Kind.BEFORE,
				KnownLines.Kind.CANT }) {
			int wide = legendWidth(metrics, kind);
			if (rows.isEmpty() || x + wide > width - UIScale.scale(24)) {
				rows.add(new ArrayList<KnownLines.Kind>());
				x = 0;
			}
			rows.get(rows.size() - 1).add(kind);
			x += wide + UIScale.scale(24);
		}
		return rows;
	}

	private int legendWidth(FontMetrics metrics, KnownLines.Kind kind) {
		return UIScale.scale(36) + metrics.stringWidth(words.getString("legend." + kind.name()));
	}

	private void legend(Graphics2D g, CanvasPalette palette, Font font) {
		g.setFont(font);
		List<List<KnownLines.Kind>> rows = legendRows(g.getFontMetrics(), getWidth());
		int y = getHeight() - rows.size() * UIScale.scale(20) + UIScale.scale(4), arrow = UIScale.scale(28);
		for (List<KnownLines.Kind> row : rows) {
			int x = UIScale.scale(12);
			for (KnownLines.Kind kind : row) {
				g.setColor(kind == KnownLines.Kind.MUST ? palette.accent() : palette.mutedText());
				g.setStroke(stroke(kind, false));
				g.drawLine(x, y, x + arrow, y);
				head(g, x + arrow, y, 1, 0);
				g.setColor(palette.mutedText());
				g.drawString(words.getString("legend." + kind.name()), x + UIScale.scale(36),
						y + g.getFontMetrics().getAscent() / 2 - 1);
				x += legendWidth(g.getFontMetrics(), kind) + UIScale.scale(24);
			}
			y += UIScale.scale(20);
		}
	}

	private static void head(Graphics2D g, double x, double y, double dx, double dy) {
		double size = UIScale.scale(9f);
		Path2D head = new Path2D.Double();
		head.moveTo(x, y);
		head.lineTo(x - dx * size - dy * size / 2, y - dy * size + dx * size / 2);
		head.lineTo(x - dx * size + dy * size / 2, y - dy * size - dx * size / 2);
		head.closePath();
		g.fill(head);
	}

	private static String fit(String name, FontMetrics metrics, int width) {
		String shown = name;
		while (shown.length() > 1 && metrics.stringWidth(shown) > width) {
			shown = shown.substring(0, shown.length() - (shown.endsWith("\u2026") ? 2 : 1)) + "\u2026";
		}
		return shown;
	}

	private static void text(Graphics2D g, String said, double x, double y) {
		FontMetrics metrics = g.getFontMetrics();
		g.drawString(said, (float) (x - metrics.stringWidth(said) / 2.0),
				(float) (y + (metrics.getAscent() - metrics.getDescent()) / 2.0));
	}
}
