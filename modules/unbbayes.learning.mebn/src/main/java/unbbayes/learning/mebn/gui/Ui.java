package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.event.ListSelectionEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableModel;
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

	/** A {@link #row} that goes on in another line below when it doesn't fit the width, as buttons do with a wider font. */
	static JPanel wrapping(final int gap, final JComponent... parts) {
		final JPanel p = new JPanel(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void setBounds(int x, int y, int width, int height) {
				boolean other = width != getWidth();
				super.setBounds(x, y, width, height);
				if (other) { // as a flowing text: the height depends on it
					revalidate();
					SwingUtilities.invokeLater(this::revalidate);
				}
			}

			@Override
			public Dimension getMinimumSize() {
				int widest = 0;
				for (JComponent c : parts) {
					widest = Math.max(widest, c.getPreferredSize().width);
				}
				return new Dimension(widest, getPreferredSize().height);
			}

			@Override
			public Dimension getPreferredSize() {
				int line = -gap;
				for (JComponent c : parts) {
					line += gap + c.getPreferredSize().width;
				}
				return new Dimension(line, flow(getWidth() > 0 ? getWidth() : line, false, gap, parts));
			}

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}

			@Override
			public void doLayout() {
				flow(getWidth(), true, gap, parts);
			}
		};
		p.setOpaque(false);
		for (JComponent c : parts) {
			p.add(c);
		}
		p.setAlignmentX(0);
		return p;
	}

	/** @return the height of the parts in lines of that width, each in the middle of its line */
	private static int flow(int width, boolean place, int gap, JComponent[] parts) {
		int y = 0;
		for (int from = 0, to; from < parts.length; from = to) {
			int across = parts[from].getPreferredSize().width, high = parts[from].getPreferredSize().height;
			for (to = from + 1; to < parts.length && across + gap + parts[to].getPreferredSize().width <= width; to++) {
				across += gap + parts[to].getPreferredSize().width;
				high = Math.max(high, parts[to].getPreferredSize().height);
			}
			for (int i = from, x = 0; place && i < to; i++) {
				Dimension size = parts[i].getPreferredSize();
				parts[i].setBounds(x, y + (high - size.height) / 2, size.width, size.height);
				x += size.width + gap;
			}
			y += high + (to < parts.length ? 6 : 0);
		}
		return y;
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
		return card(warning ? palette().warningFill() : palette().nodeFill(), warning ? palette().warning() : palette().nodeBorder(), parts);
	}

	/** Something to know, inside a card. */
	static JPanel note(JComponent... parts) {
		return pad(card(palette().canvas(), palette().nodeBorder(), parts), 10, 12, 10, 12);
	}

	private static JPanel card(final Color fill, final Color line, JComponent... parts) {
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

	/** The line left of a page's buttons. Where there is little room, it is shortened and its tooltip has the whole text: it must not push a button out of the window (#3994). */
	static JLabel status() {
		JLabel l = new JLabel(" ") {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMinimumSize() {
				return new Dimension(0, getPreferredSize().height);
			}

			@Override
			public Dimension getMaximumSize() {
				return getPreferredSize();
			}

			@Override
			public String getToolTipText() {
				return getWidth() < getPreferredSize().width ? escaped(getText()) : null;
			}
		};
		l.putClientProperty("html.disable", Boolean.TRUE);
		l.setFont(font(Font.PLAIN, 12.5f));
		l.setForeground(palette().mutedText());
		ToolTipManager.sharedInstance().registerComponent(l);
		return l;
	}

	/** Text that wraps at a width in Swing's HTML pixels. */
	static JLabel wrapped(String s, int width, float size, Color color) {
		JLabel l = label(Font.PLAIN, size, color);
		l.setText("<html><body style='width:" + width + "px'>" + escape(s) + "</body></html>");
		return l;
	}

	/** As {@link #wrapped}, of text that is HTML already: every name in it went through {@link #escape}. */
	static JLabel html(String s, int width, float size, Color color) {
		JLabel l = label(Font.PLAIN, size, color);
		l.setText("<html><body style='width:" + width + "px'>" + s + "</body></html>");
		return l;
	}

	/** Shows a path in a {@link #flowing} label. A line ends after a folder: Swing's pages break only at spaces and hyphens, so a long path would be cut. */
	static void path(JLabel flowing, String path) {
		flowing.putClientProperty(PATH, path);
		flowPath(flowing);
	}

	private static void flowPath(JLabel l) {
		String path = (String) l.getClientProperty(PATH);
		flow(l, lines(l, path));
		l.getAccessibleContext().setAccessibleName(path);
	}

	private static final String PATH = "unbbayes.path";

	private static String lines(JLabel l, String path) {
		FontMetrics m = l.getFontMetrics(l.getFont());
		int room = l.getWidth() > 0 ? l.getWidth() - 2 : Integer.MAX_VALUE;
		StringBuilder all = new StringBuilder();
		String line = "";
		for (String folder : path.split("(?<=[/\\\\])(?=[^/\\\\])")) {
			if (!line.isEmpty() && m.stringWidth(line + folder) > room) {
				all.append(line(line));
				line = "";
			}
			line += folder;
			while (line.length() > 1 && m.stringWidth(line) > room) { // one name that is longer than a line
				int fits = 1;
				while (m.stringWidth(line.substring(0, fits + 1)) <= room) {
					fits++;
				}
				all.append(line(line.substring(0, fits)));
				line = line.substring(fits);
			}
		}
		return all.append(line(line)).toString();
	}

	private static String line(String s) {
		return "<div>" + escape(s) + "</div>";
	}

	/** Text that wraps at whatever width its place has, and is as high as it then needs. The width it asks for is always small, so that a page can get narrower again. {@code html} is the inside of a page, with names {@link #escape}d. */
	static JLabel flowing(String html, int style, float size, Color color) {
		JLabel l = new JLabel() {
			private static final long serialVersionUID = 1L;

			@Override
			public void setBounds(int x, int y, int width, int height) {
				boolean other = width != getWidth();
				super.setBounds(x, y, width, height);
				if (other && getClientProperty(PATH) != null) {
					flowPath(this);
				}
				if (other) { // the height depends on it, so the page is laid out once more, after the layout that is going on
					revalidate();
					javax.swing.SwingUtilities.invokeLater(this::revalidate);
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

	// ---- tables

	/** The column names start where the cells' text does. */
	static final class HeadCell extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
			super.getTableCellRendererComponent(table, value, false, false, row, column);
			setFont(font(Font.BOLD, SMALL));
			setForeground(palette().text());
			setBackground(palette().tableHeader());
			setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, palette().divider()),
					BorderFactory.createEmptyBorder(6, 10, 6, 6)));
			return this;
		}
	}

	/** A table whose rows can be chosen, not edited. The arrow keys move between them, Tab leaves the table, and the row that has the keyboard is outlined. */
	static class RowTable extends JTable {
		private static final long serialVersionUID = 1L;

		RowTable(TableModel rows) {
			super(rows);
			addFocusListener(repainter(this));
			leave(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "leave", false);
			leave(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK), "leaveBack", true);
		}

		private void leave(KeyStroke stroke, String name, final boolean back) {
			getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(stroke, name);
			getActionMap().put(name, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				public void actionPerformed(ActionEvent e) {
					if (back) {
						transferFocusBackward();
					} else {
						transferFocus();
					}
				}
			});
		}

		/** The colours and sizes of a list on a page. */
		void style(String name, String spoken, int rowHeight, int... widths) {
			CanvasPalette p = palette();
			setName(name);
			getAccessibleContext().setAccessibleName(spoken);
			setRowHeight(rowHeight);
			setShowVerticalLines(false);
			setShowHorizontalLines(true);
			setGridColor(p.divider());
			setBackground(p.nodeFill());
			setForeground(p.text());
			setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
			setSelectionBackground(p.selectionFill());
			setSelectionForeground(p.text());
			getTableHeader().setReorderingAllowed(false);
			getTableHeader().setDefaultRenderer(new HeadCell());
			for (int i = 0; i < widths.length; i++) {
				getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
			}
		}

		int outlinedRow() {
			return Math.max(0, getSelectedRow());
		}

		@Override
		public void valueChanged(ListSelectionEvent e) {
			super.valueChanged(e);
			repaint(); // the outline may leave a row whose selection didn't change
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			if (isFocusOwner() && getRowCount() > 0) {
				Graphics2D g = smooth(g0);
				g.setColor(palette().text());
				g.setStroke(new BasicStroke(2f));
				int row = Math.min(outlinedRow(), getRowCount() - 1);
				g.draw(new Rectangle2D.Double(1, getCellRect(row, 0, true).y + 1, getWidth() - 2, getRowHeight(row) - 3));
				g.dispose();
			}
		}
	}

	/**
	 * A small table of labels and controls, in the colours of a big one.
	 *
	 * @param widths each column's width; the last one takes the rest
	 * @param rows the cells: a String or a component. A row of one component is about the row above it, and has the whole width
	 */
	static JPanel grid(int[] widths, int rowHeight, Object[] head, List<Object[]> rows) {
		JPanel all = panel(null);
		all.setLayout(new BoxLayout(all, BoxLayout.Y_AXIS));
		all.setAlignmentX(0);
		all.add(line(widths, rowHeight, head, true, !rows.isEmpty()));
		for (int i = 0; i < rows.size(); i++) {
			Object[] row = rows.get(i);
			boolean last = i + 1 == rows.size();
			if (row.length == 1) {
				JPanel under = filled(new BorderLayout(), palette().nodeFill());
				under.setAlignmentX(0);
				under.add((JComponent) row[0]);
				under.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, last ? 0 : 1, 0, palette().divider()), BorderFactory.createEmptyBorder(0, 10, 10, 10)));
				all.add(under);
			} else {
				all.add(line(widths, rowHeight, row, false, !last && rows.get(i + 1).length > 1));
			}
		}
		all.setBorder(BorderFactory.createLineBorder(palette().nodeBorder()));
		return all;
	}

	private static JPanel line(int[] widths, int height, Object[] cells, boolean head, boolean lined) {
		JPanel line = filled(null, head ? palette().tableHeader() : palette().nodeFill());
		line.setLayout(new BoxLayout(line, BoxLayout.X_AXIS));
		line.setAlignmentX(0);
		int total = 10;
		for (int i = 0; i < cells.length; i++) {
			JComponent c = cells[i] instanceof JComponent ? (JComponent) cells[i]
					: text(String.valueOf(cells[i]), head ? Font.BOLD : Font.PLAIN, head ? SMALL : BODY, palette().text());
			if (c instanceof JLabel) {
				((JLabel) c).setToolTipText(((JLabel) c).getPreferredSize().width > widths[i] - 8 ? escaped(((JLabel) c).getText()) : null);
			}
			Dimension d = new Dimension(widths[i] - 8, Math.min(height - 2, Math.max(c.getPreferredSize().height, 16)));
			c.setPreferredSize(d);
			c.setMinimumSize(d);
			c.setMaximumSize(i == cells.length - 1 && !(c instanceof JButton) ? new Dimension(Integer.MAX_VALUE, d.height) : d);
			c.setAlignmentY(.5f);
			line.add(c);
			line.add(Box.createHorizontalStrut(8));
			total += widths[i];
		}
		line.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, lined ? 1 : 0, 0, palette().divider()), BorderFactory.createEmptyBorder(0, 10, 0, 0)));
		line.setPreferredSize(new Dimension(total, height));
		line.setMinimumSize(new Dimension(10, height));
		line.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
		return line;
	}

	/** A tooltip that shows a name of the user's as it is: one that starts like HTML would be read as HTML. */
	static String escaped(String s) {
		return "<html>" + escape(s) + "</html>";
	}

	// ---- drawing

	/** The sign beside something that needs a decision. */
	static Icon warning() {
		return new Icon() {
			public int getIconWidth() {
				return 18;
			}

			public int getIconHeight() {
				return 16;
			}

			public void paintIcon(Component c, Graphics g0, int x, int y) {
				Graphics2D g = smooth(g0);
				g.translate(x, y);
				Path2D sign = new Path2D.Double();
				sign.moveTo(9, 1.5);
				sign.lineTo(17, 15);
				sign.lineTo(1, 15);
				sign.closePath();
				g.setColor(palette().warning());
				g.setStroke(line(1.6f));
				g.draw(sign);
				g.draw(new Line2D.Double(9, 6, 9, 10));
				g.fill(new Ellipse2D.Double(8.1, 11.7, 1.8, 1.8));
				g.dispose();
			}
		};
	}

	/** The sign beside something that is good to know and needs nothing. */
	static Icon info() {
		return new Icon() {
			public int getIconWidth() {
				return 16;
			}

			public int getIconHeight() {
				return 16;
			}

			public void paintIcon(Component c, Graphics g0, int x, int y) {
				Graphics2D g = smooth(g0);
				g.translate(x, y);
				g.setColor(palette().accent());
				g.setStroke(line(1.4f));
				g.draw(new Ellipse2D.Double(1, 1, 14, 14));
				g.draw(new Line2D.Double(8, 7.4, 8, 11.4));
				g.fill(new Ellipse2D.Double(7, 3.9, 2, 2));
				g.dispose();
			}
		};
	}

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
