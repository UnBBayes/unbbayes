import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.Border;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;

/**
 * The parts of the UnBBayes design system that the mockups in this folder share (#1768): colour roles that
 * {@link CanvasPalette} does not have yet, the type and spacing scales, and the window parts (mode switch, insert
 * bar, side bar tabs, inspector sections, status line, node shapes, belief cards). Never shipped: it draws pictures.
 */
final class DesignKit {

	static final double SCALE = 2;
	/** Spacing scale: 4, 8, 12, 16, 24. */
	static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, S5 = 24;
	/** Type scale: page title, section title, body, caption. */
	static final float TITLE = 18f, SECTION = 14f, BODY = 13f, CAPTION = 11.5f;

	static boolean pt;
	static CanvasPalette p;

	private DesignKit() {
	}

	static String t(String en, String ptText) {
		return pt ? ptText : en;
	}

	static void start() {
		pt = "pt".equals(Locale.getDefault().getLanguage());
		p = CanvasPalette.current();
		if (p.isDarkPalette()) { // the controls take the panel's blue-grey, not a neutral grey
			for (String s : new String[] { "Button.background", "ComboBox.background", "ComboBox.buttonBackground" }) {
				UIManager.put(s, new Color(0x2F3643));
			}
			UIManager.put("TextField.background", p.canvas());
			UIManager.put("CheckBox.icon[filled].background", p.canvas());
			UIManager.put("CheckBox.icon[filled].borderWidth", 1f); // the dark theme draws none
			UIManager.put("Button.borderColor", new Color(0x4A5364));
		}
		// what a user must find to use a control: 3:1 against what is around it (WCAG 1.4.11); placeholders 4.5:1
		for (String k : new String[] { "Component.borderColor", "TextField.borderColor", "ComboBox.borderColor", "Spinner.borderColor", "CheckBox.icon.borderColor", "CheckBox.icon[filled].borderColor", "RadioButton.icon.borderColor", "RadioButton.icon[filled].borderColor" }) {
			UIManager.put(k, outline());
		}
		for (String k : new String[] { "TextField.placeholderForeground", "PasswordField.placeholderForeground", "ComboBox.placeholderForeground", "InternalFrame.inactiveTitleForeground" }) {
			UIManager.put(k, p.mutedText());
		}
	}

	// ---- new colour roles (proposed for CanvasPalette) ----

	/** The kinds of element an MFrag holds; each has a line colour (3:1 on the canvas) and a tinted fill. */
	enum Kind {
		RESIDENT(0xB45309, 0xFFF6E5, 0xFBBF24, 0x2C2517), INPUT(0x5B6779, 0xEEF1F5, 0x94A3B8, 0x252B35),
		CONTEXT(0x15803D, 0xEAF7EE, 0x4ADE80, 0x18291F), VARIABLE(0x0E7490, 0xE6F5F8, 0x67D3E8, 0x15282D),
		DECISION(0x7C3AED, 0xF3EEFF, 0xA78BFA, 0x272238), UTILITY(0xDB2777, 0xFDEEF5, 0xF472B6, 0x321F2A),
		MFRAG(0x5B6779, 0xFFFFFF, 0x94A3B8, 0x1E2129), ENTITY(0x5B6779, 0xEEF1F5, 0x94A3B8, 0x252B35);

		final int line, fill, dLine, dFill;

		Kind(int line, int fill, int dLine, int dFill) {
			this.line = line;
			this.fill = fill;
			this.dLine = dLine;
			this.dFill = dFill;
		}

		Color line() {
			return new Color(p.isDarkPalette() ? dLine : line);
		}

		Color fill() {
			return new Color(p.isDarkPalette() ? dFill : fill);
		}
	}

	/** A border that must be seen (fields, cards on the canvas): 3:1, unlike today's nodeBorder(). */
	static Color outline() {
		return p.isDarkPalette() ? new Color(0x6B7686) : new Color(0x7F8896);
	}

	/** The background of window parts that are not the canvas. */
	static Color panel() {
		return p.nodeFill();
	}

	static void contrast() {
		Object[][] q = { { "text on panel", p.text(), panel(), 4.5 }, { "muted on panel", p.mutedText(), panel(), 4.5 },
				{ "muted on canvas", p.mutedText(), p.canvas(), 4.5 }, { "accent on panel", p.accent(), panel(), 4.5 },
				{ "outline on canvas", outline(), p.canvas(), 3.0 }, { "outline on panel", outline(), panel(), 3.0 },
				{ "arc on canvas", p.arc(), p.canvas(), 3.0 }, { "warning on panel", p.warning(), panel(), 4.5 },
				{ "text on warning", p.text(), p.warningFill(), 4.5 } };
		for (Object[] r : q) {
			line((String) r[0], (Color) r[1], (Color) r[2], (Double) r[3]);
		}
		for (Kind k : Kind.values()) {
			line(k + " line on canvas", k.line(), p.canvas(), 3.0);
			line(k + " line on its fill", k.line(), k.fill(), 3.0);
			line(k + " text on its fill", p.text(), k.fill(), 4.5);
			line(k + " muted on its fill", p.mutedText(), k.fill(), 4.5);
		}
	}

	private static void line(String name, Color a, Color b, double need) {
		double c = CanvasPalette.contrast(a, b);
		System.out.printf(Locale.US, "%-28s %5.2f needs %.1f %s%n", name, c, need, c >= need ? "ok" : "LOW");
	}

	// ---- painting ----

	/** Lays a component out in a window that is never shown and paints it with printAll. */
	static void paint(JComponent c, int w, int h, File file) {
		JFrame f = new JFrame();
		f.setUndecorated(true);
		f.setContentPane(c);
		c.setPreferredSize(new Dimension(w, h));
		f.pack();
		f.validate();
		BufferedImage img = new BufferedImage((int) (w * SCALE), (int) (h * SCALE), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.scale(SCALE, SCALE);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		f.getRootPane().printAll(g);
		g.dispose();
		try {
			file.getParentFile().mkdirs();
			ImageIO.write(img, "png", file);
			System.out.println("wrote " + file);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		f.dispose();
	}

	static Graphics2D aa(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		return g;
	}

	static Font font(int style, float size) {
		return UIManager.getFont("Label.font").deriveFont(style, size);
	}

	static Font mono(float size) {
		return new Font("Menlo", Font.PLAIN, 12).deriveFont(size);
	}

	static Color alpha(Color c, int a) {
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
	}

	/** The outline of a node kind: the shapes of the MEBN literature. */
	static Shape shape(Kind k, double x, double y, double w, double h) {
		Path2D s = new Path2D.Double();
		double roof = Math.min(11, h * .28), slant = Math.min(12, w * .16);
		switch (k) {
		case CONTEXT:
			s.moveTo(x, y + roof);
			s.lineTo(x + w / 2, y);
			s.lineTo(x + w, y + roof);
			s.lineTo(x + w, y + h);
			s.lineTo(x, y + h);
			s.closePath();
			return s;
		case INPUT:
			s.moveTo(x, y);
			s.lineTo(x + w, y);
			s.lineTo(x + w - slant, y + h);
			s.lineTo(x + slant, y + h);
			s.closePath();
			return s;
		case VARIABLE:
		case ENTITY:
			return new RoundRectangle2D.Double(x, y, w, h, h, h);
		case UTILITY:
			s.moveTo(x, y + h / 2);
			s.lineTo(x + w / 2, y);
			s.lineTo(x + w, y + h / 2);
			s.lineTo(x + w / 2, y + h);
			s.closePath();
			return s;
		case DECISION:
			return new RoundRectangle2D.Double(x, y, w, h, 3, 3);
		case MFRAG:
			return new RoundRectangle2D.Double(x, y, w, h, Math.min(8, h * .4), Math.min(8, h * .4));
		default:
			return new RoundRectangle2D.Double(x, y, w, h, Math.min(20, h * .75), Math.min(20, h * .75));
		}
	}

	/** The small picture of a node kind, for tools, trees and the legend: the canvas shape itself, never a letter. */
	static Icon glyph(Kind k) {
		return icon(18, 14, g -> {
			double h = k == Kind.VARIABLE || k == Kind.ENTITY ? 8 : 12, y = (14 - h) / 2;
			Shape s = shape(k, 1, y, 16, h);
			g.setColor(k.fill());
			g.fill(s);
			g.setColor(k.line());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(s);
			if (k == Kind.MFRAG) {
				g.draw(new Line2D.Double(1, 5.5, 17, 5.5));
			}
		});
	}

	interface Draw {
		void on(Graphics2D g);
	}

	static Icon icon(int w, int h, Draw d) {
		return new Icon() {
			@Override
			public void paintIcon(Component c, Graphics g0, int x, int y) {
				Graphics2D g = aa(g0);
				g.translate(x, y);
				d.on(g);
				g.dispose();
			}

			@Override
			public int getIconWidth() {
				return w;
			}

			@Override
			public int getIconHeight() {
				return h;
			}
		};
	}

	static Icon stroke(Draw d) {
		return icon(16, 16, g -> {
			g.setColor(p.text());
			g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			d.on(g);
		});
	}

	static Icon arrowIcon() {
		return stroke(g -> {
			Path2D a = new Path2D.Double();
			a.moveTo(3, 2);
			a.lineTo(13, 7);
			a.lineTo(8.5, 8.8);
			a.lineTo(6.5, 13.5);
			a.closePath();
			g.draw(a);
		});
	}

	static Icon edgeIcon() {
		return stroke(g -> {
			g.draw(new Line2D.Double(3, 13, 12.5, 3.5));
			g.draw(new Line2D.Double(7.5, 3, 13, 3));
			g.draw(new Line2D.Double(13, 3, 13, 8.5));
		});
	}

	static Icon chevron() {
		return icon(10, 10, g -> {
			g.setColor(p.mutedText());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(1.5, 3.5, 5, 7));
			g.draw(new Line2D.Double(5, 7, 8.5, 3.5));
		});
	}

	static Icon trashIcon() {
		return stroke(g -> {
			g.draw(new Line2D.Double(2.5, 4, 13.5, 4));
			g.draw(new Line2D.Double(6, 4, 6.5, 2));
			g.draw(new Line2D.Double(6.5, 2, 9.5, 2));
			g.draw(new Line2D.Double(9.5, 2, 10, 4));
			g.draw(new RoundRectangle2D.Double(4, 4, 8, 10, 2, 2));
		});
	}

	static Icon searchIcon() {
		return icon(16, 16, g -> {
			g.setColor(p.mutedText());
			g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Ellipse2D.Double(2.5, 2.5, 8, 8));
			g.draw(new Line2D.Double(9.5, 9.5, 13.5, 13.5));
		});
	}

	// ---- layout helpers ----

	static JPanel panel(LayoutManager m) {
		JPanel x = new JPanel(m);
		x.setOpaque(false);
		return x;
	}

	static JPanel filled(LayoutManager m, Color c) {
		JPanel x = new JPanel(m);
		x.setBackground(c);
		return x;
	}

	static JPanel column(JComponent... parts) {
		JPanel x = panel((LayoutManager) null);
		x.setLayout(new BoxLayout(x, BoxLayout.Y_AXIS));
		for (JComponent c : parts) {
			c.setAlignmentX(0);
			x.add(c);
		}
		return x;
	}

	/** A row that keeps its height when a column has room to spare. */
	static JPanel row(int gap, JComponent... parts) {
		JPanel x = new JPanel() {
			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		x.setOpaque(false);
		x.setLayout(new BoxLayout(x, BoxLayout.X_AXIS));
		for (int i = 0; i < parts.length; i++) {
			if (i > 0) {
				x.add(Box.createHorizontalStrut(gap));
			}
			parts[i].setAlignmentY(.5f);
			x.add(parts[i]);
		}
		x.setAlignmentX(0);
		return x;
	}

	static JComponent push() {
		JComponent g = (JComponent) Box.createHorizontalGlue();
		return g;
	}

	static JComponent gap(int h) {
		return (JComponent) Box.createRigidArea(new Dimension(1, h));
	}

	static <T extends JComponent> T pad(T c, int top, int left, int bottom, int right) {
		Border b = BorderFactory.createEmptyBorder(top, left, bottom, right);
		c.setBorder(c.getBorder() == null || c.getBorder() instanceof javax.swing.border.EmptyBorder ? b
				: BorderFactory.createCompoundBorder(c.getBorder(), b));
		return c;
	}

	static <T extends JComponent> T edge(T c, int top, int left, int bottom, int right) {
		c.setBorder(BorderFactory.createMatteBorder(top, left, bottom, right, p.divider()));
		return c;
	}

	static <T extends JComponent> T width(T c, int w) {
		c.setPreferredSize(new Dimension(w, c.getPreferredSize().height));
		return c;
	}

	static <T extends JComponent> T pref(T c, int w, int h) {
		c.setPreferredSize(new Dimension(w, h));
		return c;
	}

	static <T extends JComponent> T fixed(T c, int w) {
		Dimension d = new Dimension(w, c.getPreferredSize().height);
		c.setPreferredSize(d);
		c.setMinimumSize(d);
		c.setMaximumSize(d);
		return c;
	}

	/** Fills the width of a column and keeps its own height. */
	static <T extends JComponent> T wide(T c) {
		c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
		return c;
	}

	// ---- text ----

	static JLabel text(String s, int style, float size, Color c) {
		JLabel l = new JLabel(s) {
			@Override
			public Dimension getPreferredSize() {
				Dimension d = super.getPreferredSize();
				return isPreferredSizeSet() ? d : new Dimension(d.width + 3, d.height); // printAll at 2x needs a little more room
			}

			@Override
			public Dimension getMaximumSize() {
				return getPreferredSize();
			}
		};
		l.setFont(font(style, size));
		l.setForeground(c);
		return l;
	}

	static JLabel body(String s) {
		return text(s, Font.PLAIN, BODY, p.text());
	}

	static JLabel strong(String s) {
		return text(s, Font.BOLD, BODY, p.text());
	}

	static JLabel section(String s) {
		return text(s, Font.BOLD, SECTION, p.text());
	}

	static JLabel caption(String s) {
		return text(s, Font.PLAIN, CAPTION, p.mutedText());
	}

	static JLabel link(String s) {
		return text(s, Font.PLAIN, BODY, p.accent());
	}

	static JLabel wrapped(String html, int w, float size, Color c) {
		return text("<html><body style='width:" + w + "px'>" + html + "</body></html>", Font.PLAIN, size, c);
	}

	// ---- controls ----

	static JButton button(String s) {
		JButton b = new JButton(s);
		b.setFont(font(Font.PLAIN, BODY));
		b.setFocusable(false);
		return b;
	}

	static JButton primary(String s) {
		JButton b = button(s);
		b.setFont(font(Font.BOLD, BODY));
		b.setBackground(p.isDarkPalette() ? new Color(0x2563EB) : p.accent());
		b.setForeground(Color.WHITE);
		b.putClientProperty("JButton.buttonType", "default");
		b.setBorderPainted(false);
		return b;
	}

	static JButton menu(String s) {
		JButton b = button(s);
		b.setIcon(chevron());
		b.setHorizontalTextPosition(SwingConstants.LEADING);
		b.setIconTextGap(6);
		return b;
	}

	static JTextField field(String value, String hint) {
		JTextField f = new JTextField(value);
		f.setFont(font(Font.PLAIN, BODY));
		f.putClientProperty("JTextField.placeholderText", hint);
		f.setFocusable(false);
		return wide(f);
	}

	static JTextField search(String hint) {
		JTextField f = field("", hint);
		f.putClientProperty("JTextField.leadingIcon", searchIcon());
		return f;
	}

	static JComboBox<String> combo(String... items) {
		JComboBox<String> c = new JComboBox<>(items);
		c.setFont(font(Font.PLAIN, BODY));
		c.setFocusable(false);
		return wide(c);
	}

	/** One tool of the insert bar: the element's own shape and a word. */
	static JComponent tool(Icon i, String word, boolean on) {
		JLabel l = body(word);
		l.setFont(font(on ? Font.BOLD : Font.PLAIN, 12.5f));
		l.setIcon(i);
		l.setIconTextGap(6);
		JPanel x = new Rounded(on ? p.selectionFill() : null, on ? p.accent() : null, 8);
		x.setLayout(new BorderLayout());
		x.add(l);
		pad(x, 5, 7, 5, 7);
		x.setMaximumSize(x.getPreferredSize());
		x.setMinimumSize(x.getPreferredSize());
		return x;
	}

	static JComponent bar() {
		JComponent x = new JComponent() {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(p.divider());
				g.fillRect(4, 0, 1, getHeight());
			}
		};
		x.setPreferredSize(new Dimension(9, 20));
		x.setMaximumSize(new Dimension(9, 20));
		return x;
	}

	/** A panel with a rounded fill and line. */
	static class Rounded extends JPanel {
		final Color fill, line;
		final int radius;

		Rounded(Color fill, Color line, int radius) {
			this.fill = fill;
			this.line = line;
			this.radius = radius;
			setOpaque(false);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = aa(g0);
			RoundRectangle2D r = new RoundRectangle2D.Double(.5, .5, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
			if (fill != null) {
				g.setColor(fill);
				g.fill(r);
			}
			if (line != null) {
				g.setColor(line);
				g.draw(r);
			}
			g.dispose();
		}
	}

	/** The mode switch: a few exclusive views of one document. */
	static JComponent segments(int on, String... names) {
		JPanel x = new Rounded(p.canvas(), p.nodeBorder(), 9);
		x.setLayout(new BoxLayout(x, BoxLayout.X_AXIS));
		pad(x, 3, 3, 3, 3);
		for (int i = 0; i < names.length; i++) {
			boolean sel = i == on;
			JPanel s = new Rounded(sel ? panel() : null, sel ? outline() : null, 7);
			s.setLayout(new BorderLayout());
			s.add(text(names[i], sel ? Font.BOLD : Font.PLAIN, BODY, sel ? p.text() : p.mutedText()));
			pad(s, 4, 14, 4, 14);
			x.add(s);
		}
		x.setMaximumSize(x.getPreferredSize());
		return x;
	}

	/** Text tabs with an underline; a caption count after a name is muted, never coloured. */
	static JComponent tabs(int on, String... names) {
		JPanel x = panel((LayoutManager) null);
		x.setLayout(new BoxLayout(x, BoxLayout.X_AXIS));
		for (int i = 0; i < names.length; i++) {
			boolean sel = i == on;
			JPanel s = new JPanel(new BorderLayout()) {
				@Override
				protected void paintComponent(Graphics g) {
					if (sel) {
						g.setColor(p.accent());
						g.fillRect(6, getHeight() - 3, getWidth() - 12, 3);
					}
				}
			};
			s.setOpaque(false);
			s.add(text(names[i], sel ? Font.BOLD : Font.PLAIN, BODY, sel ? p.text() : p.mutedText()));
			pad(s, 9, pt ? 6 : 8, 9, pt ? 6 : 8);
			s.setMaximumSize(s.getPreferredSize());
			x.add(s);
		}
		x.add(push());
		return edge(x, 0, 0, 1, 0);
	}

	static JComponent chip(String s) {
		JPanel x = new Rounded(p.canvas(), p.nodeBorder(), 11);
		x.setLayout(new BorderLayout());
		x.add(text(s, Font.PLAIN, 12f, p.text()));
		pad(x, 3, 9, 3, 9);
		x.setMaximumSize(x.getPreferredSize());
		return x;
	}

	static JComponent note(String html, int w, boolean warning) {
		Rounded x = new Rounded(warning ? p.warningFill() : p.canvas(), warning ? p.warning() : p.nodeBorder(), 8);
		x.setLayout(new BorderLayout());
		x.add(wrapped(html, w, 12.5f, p.text()));
		pad(x, 9, 11, 9, 11);
		return wide(x);
	}

	/** One line of a tree or list. */
	static JComponent item(int indent, Icon glyph, String name, String count, boolean sel) {
		JLabel l = text(name, sel ? Font.BOLD : Font.PLAIN, BODY, p.text());
		l.setIcon(glyph);
		l.setIconTextGap(8);
		JPanel x = new Rounded(sel ? p.selectionFill() : null, null, 6);
		x.setLayout(new BorderLayout());
		x.add(l);
		if (count != null) {
			x.add(caption(count), BorderLayout.EAST);
		}
		pad(x, 4, 8 + indent, 4, 8);
		return wide(x);
	}

	static JComponent status(String s, String right) {
		JPanel x = filled(new BorderLayout(), panel());
		x.add(text(s, Font.PLAIN, 12f, p.mutedText()));
		if (right != null) {
			x.add(text(right, Font.PLAIN, 12f, p.mutedText()), BorderLayout.EAST);
		}
		edge(x, 1, 0, 0, 0);
		return pad(x, 5, 12, 6, 12);
	}

	// ---- canvas ----

	static void grid(Graphics2D g, int w, int h) {
		g.setColor(p.canvas());
		g.fillRect(0, 0, w, h);
		g.setColor(p.grid());
		for (int x = 20; x < w; x += 24) {
			for (int y = 20; y < h; y += 24) {
				g.fill(new Ellipse2D.Double(x, y, 1.4, 1.4));
			}
		}
	}

	static void arrow(Graphics2D g, double x1, double y1, double x2, double y2, Color c, Stroke s) {
		double a = Math.atan2(y2 - y1, x2 - x1);
		Stroke old = g.getStroke();
		g.setColor(c);
		g.setStroke(s);
		g.draw(new Line2D.Double(x1, y1, x2 - 7 * Math.cos(a), y2 - 7 * Math.sin(a)));
		g.setStroke(old);
		head(g, x2, y2, a, c);
	}

	static void head(Graphics2D g, double x, double y, double a, Color c) {
		Path2D h = new Path2D.Double();
		h.moveTo(x, y);
		h.lineTo(x - 10 * Math.cos(a - .4), y - 10 * Math.sin(a - .4));
		h.lineTo(x - 10 * Math.cos(a + .4), y - 10 * Math.sin(a + .4));
		h.closePath();
		g.setColor(c);
		g.fill(h);
	}

	/** Where the segment from the centre of r to (x, y) leaves r. */
	static double[] leave(Rectangle2D r, double x, double y) {
		double cx = r.getCenterX(), cy = r.getCenterY(), dx = x - cx, dy = y - cy;
		double k = Math.min(dx == 0 ? 1e9 : r.getWidth() / 2 / Math.abs(dx), dy == 0 ? 1e9 : r.getHeight() / 2 / Math.abs(dy));
		return new double[] { cx + dx * k, cy + dy * k };
	}

	/** A probability bar: neutral, with the accent only for the most likely state. Never a good/bad colour. */
	static Color bar(boolean mostLikely) {
		return mostLikely ? p.accent() : outline();
	}

	static double largest(Object[][] rows) {
		double m = 0;
		for (Object[] r : rows) {
			m = Math.max(m, (Double) r[1]);
		}
		return m;
	}

	/** A compiled node: Core's belief card, with the new bar colours. */
	static void beliefCard(Graphics2D g, double x, double y, double w, String name, Object[][] rows, boolean query) {
		beliefCard(g, x, y, w, name, rows, query, true);
	}

	/** @param dot whether the dot says the kind of the node; not where every node is of one kind, as in the MEBN editor's Beliefs */
	static void beliefCard(Graphics2D g, double x, double y, double w, String name, Object[][] rows, boolean query, boolean dot) {
		double h = 32 + rows.length * 19 + 6;
		g.setColor(p.shadow());
		g.fill(new RoundRectangle2D.Double(x + 1, y + 3, w, h, 16, 16));
		RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, 16, 16);
		g.setColor(panel());
		g.fill(r);
		g.setColor(query ? p.accent() : outline());
		g.setStroke(new BasicStroke(query ? 2.4f : 1.2f));
		g.draw(r);
		if (dot) {
			g.setColor(p.badge(NodeStyle.Kind.CHANCE));
			g.fill(new Ellipse2D.Double(x + 11, y + 12, 7, 7));
		}
		g.setColor(p.text());
		g.setFont(font(Font.BOLD, 12.5f));
		g.drawString(name, (float) x + (dot ? 25 : 12), (float) y + 20);
		g.setColor(p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 30, w - 2, 1));
		g.setFont(font(Font.PLAIN, 12f));
		double bw = Math.min(w * .34, w - 136), top = largest(rows);
		for (int i = 0; i < rows.length; i++) {
			double by = y + 34 + i * 19, v = (Double) rows[i][1];
			// a possible "absurd" means that the model contradicts its evidence
			g.setColor(v > 0 && "absurd".equalsIgnoreCase((String) rows[i][0]) ? p.warning() : p.text());
			g.drawString((String) rows[i][0], (float) x + 11, (float) by + 13);
			String n = percent(v);
			g.drawString(n, (float) (x + w - bw - 20 - g.getFontMetrics().stringWidth(n)), (float) by + 13);
			g.setColor(p.divider());
			g.fill(new RoundRectangle2D.Double(x + w - bw - 11, by + 6, bw, 6, 6, 6));
			g.setColor(bar(v == top));
			if (v > 0.0005) {
				g.fill(new RoundRectangle2D.Double(x + w - bw - 11, by + 6, Math.max(3, bw * v), 6, 6, 6));
			}
		}
	}

	/** The other state of a two-state node. The mockups keep only one number; the engine has a 0 of its own for the other. */
	static double rest(double v) {
		return v >= 1 - 1e-6 ? 0 : 1 - v;
	}

	/** One decimal; never "0.0%" for something possible, nor "100.0%" for something uncertain. */
	static String percent(double v) {
		// only an exact zero is 0.0%; near 1 the engine counts in floats, so 0.9999999 is still exactly 1
		if (v > 0 && v < .0005) {
			return t("<0.1%", "<0,1%");
		}
		if (v >= .9995 && v < 1 - 1e-6) {
			return t(">99.9%", ">99,9%");
		}
		return String.format(pt ? new Locale("pt", "BR") : Locale.US, "%.1f%%", v * 100);
	}

	static int width(Font f, String s) {
		return new Canvas().getFontMetrics(f).stringWidth(s);
	}

	static JComponent all(List<JComponent> parts) {
		return column(parts.toArray(new JComponent[0]));
	}
}
