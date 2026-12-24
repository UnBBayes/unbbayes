package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

import unbbayes.draw.CanvasPalette;

/**
 * The small parts the MEBN Learning window is made of (#3017): the text sizes, cards and buttons of its design
 * (docs/design/mebn-learning-0.3.md), in the colours of UnBBayes' current theme.
 */
final class Ui {

	static final float HEADLINE = 22f, TITLE = 18f, SECTION = 14f, BODY = 13f, SMALL = 12f, CAPTION = 11.5f;

	private Ui() {
	}

	static CanvasPalette palette() {
		return CanvasPalette.current();
	}

	static Font font(int style, float size) {
		return UIManager.getFont("Label.font").deriveFont(style, size);
	}

	static Graphics2D smooth(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		return g;
	}

	// ---- layout

	static JPanel panel(LayoutManager layout) {
		JPanel p = new JPanel(layout);
		p.setOpaque(false);
		return p;
	}

	static JPanel filled(LayoutManager layout, Color color) {
		JPanel p = new Outliner(layout);
		p.setBackground(color);
		return p;
	}

	private static final String OUTLINED = "unbbayes.outlined";

	/** For a control whose own look doesn't show the keyboard's focus: the card or bar it is on draws an outline around it. */
	static <T extends JComponent> T outlined(final T control) {
		control.putClientProperty(OUTLINED, Boolean.TRUE);
		control.addFocusListener(repainter(control));
		return control;
	}

	/** Repaints what is around a control when it gets or loses the keyboard. */
	static FocusListener repainter(final JComponent control) {
		return new FocusListener() {
			public void focusGained(FocusEvent e) {
				repaint();
			}

			public void focusLost(FocusEvent e) {
				repaint();
			}

			private void repaint() {
				Component around = SwingUtilities.getAncestorOfClass(Outliner.class, control);
				(around == null ? control : around).repaint();
			}
		};
	}

	/** Draws the outline of the {@link #outlined} control on it that has the keyboard: 2 px wide, 3 px outside the control. */
	private static class Outliner extends JPanel {
		private static final long serialVersionUID = 1L;

		Outliner(LayoutManager layout) {
			super(layout);
		}

		@Override
		protected void paintChildren(Graphics g0) {
			super.paintChildren(g0);
			Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			if (owner instanceof JComponent && ((JComponent) owner).getClientProperty(OUTLINED) != null && SwingUtilities.isDescendingFrom(owner, this)) {
				Rectangle r = SwingUtilities.convertRectangle(owner.getParent(), owner.getBounds(), this);
				Graphics2D g = smooth(g0);
				g.setColor(palette().text());
				g.setStroke(new BasicStroke(2f));
				g.draw(new RoundRectangle2D.Double(r.x - 4, r.y - 4, r.width + 8, r.height + 8, 12, 12));
				g.dispose();
			}
		}
	}

	static JPanel column(JComponent... parts) {
		JPanel p = panel(null);
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		for (JComponent c : parts) {
			c.setAlignmentX(0);
			p.add(c);
		}
		return p;
	}

	static JPanel row(int gap, JComponent... parts) {
		JPanel p = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		p.setOpaque(false);
		p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
		for (int i = 0; i < parts.length; i++) {
			if (i > 0) {
				p.add(Box.createHorizontalStrut(gap));
			}
			parts[i].setAlignmentY(.5f);
			p.add(parts[i]);
		}
		p.setAlignmentX(0);
		return p;
	}

	static JComponent push() {
		return (JComponent) Box.createHorizontalGlue();
	}

	static JComponent gap(int height) {
		return (JComponent) Box.createRigidArea(new Dimension(1, height));
	}

	static <T extends JComponent> T pad(T c, int top, int left, int bottom, int right) {
		c.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
		return c;
	}

	/** A line on some sides, and room inside it. */
	static <T extends JComponent> T edge(T c, int top, int left, int bottom, int right, int padY, int padX) {
		c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(top, left, bottom, right, palette().divider()),
				BorderFactory.createEmptyBorder(padY, padX, padY, padX)));
		return c;
	}

	/** A rounded card: white, or in the warning colours. */
	static JPanel card(boolean warning, JComponent... parts) {
		final Color fill = warning ? palette().warningFill() : palette().nodeFill();
		final Color line = warning ? palette().warning() : palette().nodeBorder();
		JPanel p = new Outliner(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = smooth(g0);
				RoundRectangle2D r = new RoundRectangle2D.Double(.5, .5, getWidth() - 1, getHeight() - 1, 20, 20);
				g.setColor(fill);
				g.fill(r);
				g.setColor(line);
				g.draw(r);
				g.dispose();
			}
		};
		p.setOpaque(false);
		p.add(column(parts), BorderLayout.NORTH);
		return pad(p, 14, 16, 14, 16);
	}

	// ---- text

	/** Shows the text as it is, also one that starts like HTML: it can be the name of a file. */
	static JLabel text(String s, int style, float size, Color color) {
		JLabel l = label(style, size, color);
		l.putClientProperty("html.disable", Boolean.TRUE);
		l.setText(s);
		return l;
	}

	private static JLabel label(int style, float size, Color color) {
		JLabel l = new JLabel() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return getPreferredSize();
			}
		};
		l.setFont(font(style, size));
		l.setForeground(color);
		return l;
	}

	static JLabel body(String s) {
		return text(s, Font.PLAIN, BODY, palette().text());
	}

	static JLabel caption(String s) {
		return text(s, Font.PLAIN, CAPTION, palette().mutedText());
	}

	/** Text that wraps at a width in Swing's HTML pixels. */
	static JLabel wrapped(String s, int width, float size, Color color) {
		JLabel l = label(Font.PLAIN, size, color);
		l.setText("<html><body style='width:" + width + "px'>" + escape(s) + "</body></html>");
		return l;
	}

	/** Text that wraps at whatever width its place has, and is as high as it then needs. The width it asks for is always small, so that a page can get narrower again. {@code html} is the inside of a page, with names {@link #escape}d. */
	static JLabel flowing(String html, int style, float size, Color color) {
		JLabel l = new JLabel() {
			private static final long serialVersionUID = 1L;

			@Override
			public void setBounds(int x, int y, int width, int height) {
				boolean other = width != getWidth();
				super.setBounds(x, y, width, height);
				if (other) { // the height depends on it, so the page is laid out once more
					revalidate();
				}
			}

			@Override
			public Dimension getPreferredSize() {
				View text = (View) getClientProperty(BasicHTML.propertyKey);
				int width = getWidth() > 0 ? getWidth() : 200;
				if (text == null) {
					return new Dimension(200, super.getPreferredSize().height);
				}
				text.setSize(width, 0);
				return new Dimension(200, (int) Math.ceil(text.getPreferredSpan(View.Y_AXIS)));
			}

			@Override
			public Dimension getMinimumSize() {
				return new Dimension(80, getPreferredSize().height);
			}

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		l.setFont(font(style, size));
		l.setForeground(color);
		l.setVerticalAlignment(JLabel.TOP);
		flow(l, html);
		return l;
	}

	/** Changes a {@link #flowing} text. */
	static void flow(JLabel flowing, String html) {
		flowing.setText("<html><body>" + html + "</body></html>");
		flowing.getAccessibleContext().setAccessibleName(html.replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&"));
		flowing.revalidate();
	}

	/** A name of the user's own (a file, a table) can hold what HTML reads as a tag. */
	static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	// ---- buttons

	static JButton button(String s) {
		JButton b = new JButton(s);
		b.setFont(font(Font.PLAIN, BODY));
		return b;
	}

	/** The page's main button. */
	static JButton primary(String s) {
		JButton b = button(s);
		b.setFont(font(Font.BOLD, BODY));
		b.setBackground(palette().isDarkPalette() ? new Color(0x2563EB) : palette().accent()); // white on it has 4.5:1 in both themes
		b.setForeground(Color.WHITE);
		b.setBorderPainted(false);
		return outlined(b);
	}

	/** A button that looks like a link. It takes the focus and the keyboard like any other. */
	static JButton link(String s) {
		JButton b = button(s);
		b.setForeground(palette().accent());
		b.setContentAreaFilled(false);
		b.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return outlined(b);
	}

	/** A list to choose from. @param spoken what a screen reader calls it */
	static JComboBox<String> combo(String name, String spoken) {
		JComboBox<String> box = new JComboBox<String>() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(260, getPreferredSize().height);
			}

			@Override
			public Dimension getMinimumSize() { // a long value must not make the page wider
				return new Dimension(80, getPreferredSize().height);
			}
		};
		box.setName(name);
		box.setFont(font(Font.PLAIN, Ui.BODY));
		box.getAccessibleContext().setAccessibleName(spoken);
		box.setRenderer(new javax.swing.DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean selected, boolean focus) {
				putClientProperty("html.disable", Boolean.TRUE);
				return super.getListCellRendererComponent(list, value, index, selected, focus);
			}
		});
		return box;
	}

	// ---- drawing

	static void arrow(Graphics2D g, double x1, double y1, double x2, double y2, Color color, Stroke stroke) {
		double a = Math.atan2(y2 - y1, x2 - x1);
		g.setColor(color);
		g.setStroke(stroke);
		g.draw(new Line2D.Double(x1, y1, x2 - 7 * Math.cos(a), y2 - 7 * Math.sin(a)));
		Path2D head = new Path2D.Double();
		head.moveTo(x2, y2);
		head.lineTo(x2 - 10 * Math.cos(a - .38), y2 - 10 * Math.sin(a - .38));
		head.lineTo(x2 - 10 * Math.cos(a + .38), y2 - 10 * Math.sin(a + .38));
		head.closePath();
		g.fill(head);
	}

	static Stroke line(float width) {
		return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	}

	/** @return the name of the component that has the keyboard, "" for one with no name, or null when it isn't in this part of the window */
	static String focusedIn(Component part) {
		Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return owner == null || !SwingUtilities.isDescendingFrom(owner, part) ? null : owner.getName() == null ? "" : owner.getName();
	}

	/** @return the component with this name, or null */
	static Component named(java.awt.Container root, String name) {
		for (Component c : root.getComponents()) {
			Component found = name.equals(c.getName()) ? c : c instanceof java.awt.Container ? named((java.awt.Container) c, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
