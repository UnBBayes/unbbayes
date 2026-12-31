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
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * The rows above say the same, for the keyboard and a screen reader.
 */
class KnownPicture extends JComponent {

	private static final long serialVersionUID = 1L;

	/** With more variables than this a picture can't be read, so there is none. */
	static final int MOST_VARIABLES = 60;

	private final ResourceBundle words;
	private final KnownLines known;
	private List<String> names = new ArrayList<String>();
	private Set<KnownLines.Line> wrong = new HashSet<KnownLines.Line>();
	private final Map<String, Rectangle> boxes = new LinkedHashMap<String, Rectangle>();

	KnownPicture(ResourceBundle words, KnownLines known) {
		this.words = words;
		this.known = known;
		setName("knownPicture");
		setFont(UIManager.getFont("Label.font"));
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
		setVisible(names.size() > 1 && names.size() <= MOST_VARIABLES);
		StringBuilder said = new StringBuilder();
		for (Arrow arrow : arrows()) {
			said.append(arrow.from).append(' ').append(label(arrow)).append(' ').append(arrow.to).append(". ");
		}
		getAccessibleContext().setAccessibleName(words.getString("knownPicture"));
		getAccessibleContext().setAccessibleDescription(said.toString());
		revalidate();
		repaint();
	}

	/** One arrow of the picture, with everything the lines say about its pair in that direction. */
	static final class Arrow {
		final String from, to;
		final Set<KnownLines.Kind> kinds = new java.util.LinkedHashSet<KnownLines.Kind>();
		boolean wrong;

		Arrow(String from, String to) {
			this.from = from;
			this.to = to;
		}
	}

	List<Arrow> arrows() {
		Map<List<String>, Arrow> arrows = new LinkedHashMap<List<String>, Arrow>();
		if (names.size() > MOST_VARIABLES) {
			return new ArrayList<Arrow>();
		}
		for (KnownLines.Line line : known.lines) {
			for (String[] pair : line.pairs(names)) {
				if (names.contains(pair[0]) && names.contains(pair[1])) {
					Arrow arrow = arrows.computeIfAbsent(java.util.Arrays.asList(pair), p -> new Arrow(pair[0], pair[1]));
					arrow.kinds.add(line.kind);
					arrow.wrong |= wrong.contains(line);
				}
			}
		}
		return new ArrayList<Arrow>(arrows.values());
	}

	private String label(Arrow arrow) {
		StringBuilder label = new StringBuilder();
		for (KnownLines.Kind kind : arrow.kinds) {
			label.append(label.length() == 0 ? "" : ", ").append(words.getString("arc." + kind.name()));
		}
		return label.toString();
	}

	/**
	 * Puts the variables that lines join in rows, each below those that point to it, and the others below them.
	 */
	void place(int width) {
		boxes.clear();
		FontMetrics metrics = getFontMetrics(getFont().deriveFont(Font.BOLD));
		List<Arrow> arrows = arrows();
		Map<String, Integer> depths = new LinkedHashMap<String, Integer>();
		Set<String> joined = new HashSet<String>();
		for (Arrow arrow : arrows) {
			joined.add(arrow.from);
			joined.add(arrow.to);
		}
		Map<Integer, List<String>> rows = new java.util.TreeMap<Integer, List<String>>();
		for (String name : names) {
			int depth = joined.contains(name) ? depth(name, arrows, depths, new HashSet<String>()) : names.size();
			rows.computeIfAbsent(depth, d -> new ArrayList<String>()).add(name);
		}
		int gap = UIScale.scale(48), height = UIScale.scale(36), y = UIScale.scale(16);
		for (List<String> row : rows.values()) {
			List<Rectangle> line = new ArrayList<Rectangle>();
			int used = 0;
			for (String name : row) {
				int wide = Math.min(UIScale.scale(180), Math.max(UIScale.scale(90), metrics.stringWidth(name) + UIScale.scale(24)));
				if (!line.isEmpty() && used + gap + wide > width) {
					centre(line, width - used);
					line.clear();
					used = 0;
					y += height + gap;
				}
				int x = line.isEmpty() ? 0 : used + gap;
				Rectangle box = new Rectangle(x, y, wide, height);
				boxes.put(name, box);
				line.add(box);
				used = x + wide;
			}
			centre(line, width - used);
			y += height + gap + UIScale.scale(24);
		}
	}

	private static void centre(List<Rectangle> line, int spare) {
		for (Rectangle box : line) {
			box.x += Math.max(0, spare / 2);
		}
	}

	/** The longest way down to the variable; an arrow that closes a circle doesn't count. */
	private static int depth(String name, List<Arrow> arrows, Map<String, Integer> depths, Set<String> above) {
		Integer known = depths.get(name);
		if (known != null) {
			return known;
		}
		above.add(name);
		int depth = 0;
		for (Arrow arrow : arrows) {
			if (arrow.to.equals(name) && !above.contains(arrow.from)) {
				depth = Math.max(depth, 1 + depth(arrow.from, arrows, depths, above));
			}
		}
		above.remove(name);
		depths.put(name, depth);
		return depth;
	}

	Rectangle box(String name) {
		return boxes.get(name);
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
		int width = getWidth() > 0 ? getWidth() : UIScale.scale(600);
		place(width);
		int bottom = 0;
		for (Rectangle box : boxes.values()) {
			bottom = Math.max(bottom, box.y + box.height);
		}
		return new Dimension(UIScale.scale(200), bottom + UIScale.scale(68));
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
		place(getWidth());
		List<Arrow> arrows = arrows();
		Set<List<String>> directions = new HashSet<List<String>>();
		for (Arrow arrow : arrows) {
			directions.add(java.util.Arrays.asList(arrow.from, arrow.to));
		}
		List<Object[]> labels = new ArrayList<Object[]>();
		for (Arrow arrow : arrows) {
			Rectangle a = boxes.get(arrow.from), b = boxes.get(arrow.to);
			double x1 = a.getCenterX(), y1 = a.getCenterY(), x2 = b.getCenterX(), y2 = b.getCenterY();
			double length = Math.max(1, Math.hypot(x2 - x1, y2 - y1)), dx = (x2 - x1) / length, dy = (y2 - y1) / length;
			// two arrows between the same pair go side by side
			if (directions.contains(java.util.Arrays.asList(arrow.to, arrow.from))) {
				double side = UIScale.scale(9);
				x1 -= dy * side;
				x2 -= dy * side;
				y1 += dx * side;
				y2 += dx * side;
			}
			double start = edge(a, dx, dy), end = edge(b, dx, dy);
			x1 += dx * start;
			y1 += dy * start;
			x2 -= dx * end;
			y2 -= dy * end;
			boolean must = arrow.kinds.contains(KnownLines.Kind.MUST);
			Color color = arrow.wrong ? palette.warning() : must ? palette.accent() : palette.mutedText();
			g.setColor(color);
			KnownLines.Kind drawn = must ? KnownLines.Kind.MUST
					: arrow.kinds.contains(KnownLines.Kind.BEFORE) ? KnownLines.Kind.BEFORE : KnownLines.Kind.CANT;
			g.setStroke(stroke(drawn, arrow.wrong));
			g.draw(new java.awt.geom.Line2D.Double(x1, y1, x2, y2));
			head(g, x2, y2, dx, dy);
			// nearer the start where there is an arrow back, so that the two labels don't cover each other
			double along = directions.contains(java.util.Arrays.asList(arrow.to, arrow.from)) ? 0.3 : 0.45;
			labels.add(new Object[] { label(arrow), color, x1 + (x2 - x1) * along, y1 + (y2 - y1) * along });
		}
		Font font = getFont();
		g.setFont(font.deriveFont(Font.BOLD));
		for (Map.Entry<String, Rectangle> node : boxes.entrySet()) {
			Rectangle box = node.getValue();
			g.setColor(palette.nodeFill());
			g.fillRoundRect(box.x, box.y, box.width, box.height, UIScale.scale(14), UIScale.scale(14));
			g.setColor(palette.outline());
			g.setStroke(new BasicStroke(UIScale.scale(1.3f)));
			g.drawRoundRect(box.x, box.y, box.width, box.height, UIScale.scale(14), UIScale.scale(14));
			g.setColor(palette.text());
			String name = fit(node.getKey(), g.getFontMetrics(), box.width - UIScale.scale(12));
			text(g, name, box.getCenterX(), box.getCenterY());
		}
		g.setFont(font.deriveFont(Font.BOLD, font.getSize2D() - 1));
		for (Object[] label : labels) {
			int wide = g.getFontMetrics().stringWidth((String) label[0]) + UIScale.scale(14), high = UIScale.scale(18);
			int x = (int) ((Double) label[2] - wide / 2.0), y = (int) ((Double) label[3] - high / 2.0);
			g.setColor(palette.nodeFill());
			g.fillRoundRect(x, y, wide, high, high, high);
			g.setColor((Color) label[1]);
			g.setStroke(new BasicStroke(UIScale.scale(1f)));
			g.drawRoundRect(x, y, wide, high, high, high);
			g.setColor(palette.text());
			text(g, (String) label[0], (Double) label[2], (Double) label[3]);
		}
		legend(g, palette, font);
		g.dispose();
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

	/** What each way of drawing means, on as many lines as the width takes. */
	private void legend(Graphics2D g, CanvasPalette palette, Font font) {
		g.setFont(font.deriveFont(font.getSize2D() - 1));
		int left = UIScale.scale(12), x = left, y = getHeight() - UIScale.scale(36), arrow = UIScale.scale(28);
		for (KnownLines.Kind kind : new KnownLines.Kind[] { KnownLines.Kind.MUST, KnownLines.Kind.BEFORE,
				KnownLines.Kind.CANT }) {
			String said = words.getString("legend." + kind.name());
			int wide = arrow + UIScale.scale(8) + g.getFontMetrics().stringWidth(said);
			if (x > left && x + wide > getWidth() - left) {
				x = left;
				y += UIScale.scale(20);
			}
			g.setColor(kind == KnownLines.Kind.MUST ? palette.accent() : palette.mutedText());
			g.setStroke(stroke(kind, false));
			g.drawLine(x, y, x + arrow, y);
			head(g, x + arrow, y, 1, 0);
			g.setColor(palette.mutedText());
			g.drawString(said, x + arrow + UIScale.scale(8), y + g.getFontMetrics().getAscent() / 2 - 1);
			x += wide + UIScale.scale(24);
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

	/** How far from the middle of the box its border is, going this way. */
	private static double edge(Rectangle box, double dx, double dy) {
		return Math.min(dx == 0 ? Double.MAX_VALUE : box.width / 2.0 / Math.abs(dx),
				dy == 0 ? Double.MAX_VALUE : box.height / 2.0 / Math.abs(dy));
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
