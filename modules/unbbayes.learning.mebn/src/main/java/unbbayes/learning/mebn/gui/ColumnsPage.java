package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

import org.json.JSONObject;

import unbbayes.draw.CanvasPalette;

/**
 * The page <i>Columns</i> (#3019, docs/design/mebn-learning-0.3.md): what is learned, how each column is treated, and their order, which is the user's
 * decision. It works nothing out: what a column becomes is what the program says.
 */
final class ColumnsPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the page asks of the window. */
	interface Actions {
		void openSettings();

		void use(LearnSettings settings);
	}

	private static final int SIDE = 292, LINE = 36, NOTE = 17;
	private static final int ORDER = 0, COLUMN = 1, TABLE = 2, KIND = 3, STATES = 4, MISSING = 5, LEARN = 6;
	private static final String[] TREATMENTS = { TablesCheck.CATEGORY, TablesCheck.NUMBER, TablesCheck.DATE, TablesCheck.LEAVE_OUT };

	private final DataWords say;
	private final ColumnWords words;
	private final TablesCheck tables;
	private final TimeCheck time;
	private final Actions actions;
	private final JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
	private final JScrollPane scroll = new JScrollPane(sheet);
	private List<JSONObject> rows = Collections.emptyList();
	private String selected;
	/** The column that the program refused to treat as asked, and why. */
	private String refusedColumn, refusal;
	private Table table;
	private JPanel arcs, dates, side, limits;
	/** Several columns have dates, so choosing one comes before the list. */
	private boolean datesFirst;

	ColumnsPage(DataWords say, ColumnWords words, TablesCheck tables, TimeCheck time, Actions actions) {
		super(new BorderLayout());
		this.say = say;
		this.words = words;
		this.tables = tables;
		this.time = time;
		this.actions = actions;
		setOpaque(false);
		setName("columnsPage");
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		build();
	}

	/** The theme changed: the page is built again in its colours. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (sheet != null) { // null while JPanel's constructor calls this
			sheet.setBackground(Ui.palette().canvas());
			scroll.setBorder(BorderFactory.createEmptyBorder());
			build();
		}
	}

	/** Shows what the program found, or what it is looking at. The list stays the same component, so the keyboard stays in it. */
	void refresh() {
		if (tables.getReading() == null || table == null || datesFirst != severalDates()) {
			build();
			return;
		}
		fill();
		about();
		inspect();
	}

	/** @return whether learning can start with what is chosen */
	boolean canLearn() {
		return problem() == null && !tables.isBusy() && !tables.isTrying() && tables.getReading() != null && tables.getReading().isReady();
	}

	/** @return what the user still has to do, or null */
	private String problem() {
		return tables.getReading() == null ? null : learned() < 2 ? say.get("tickTwo") : mustChooseDate() ? say.get("dateMissing") : null;
	}

	private int learned() {
		int n = 0;
		for (JSONObject c : rows) {
			n += tables.learns(c) ? 1 : 0;
		}
		return n;
	}

	private boolean severalDates() {
		return tables.getReading().list("dates").size() > 1;
	}

	private boolean mustChooseDate() {
		return severalDates() && tables.getSettings().getDate() == null;
	}

	/** @return what the status line says */
	String status() {
		if (tables.isBusy() || tables.isTrying()) {
			return say.get("readingTables");
		}
		if (tables.getReading() == null) {
			return say.get("checkFailed");
		}
		String problem = problem();
		if (problem != null) {
			return problem;
		}
		String[] moved = tables.getMoved();
		if (moved != null) {
			return say.format("part.moved", (Object[]) moved);
		}
		List<String> from = new ArrayList<String>();
		for (JSONObject c : tables.getReading().learned()) {
			if (!from.contains(c.getString("table"))) {
				from.add(c.getString("table"));
			}
		}
		return say.format("columnsStatus", learned(), say.format("tablesOf", from.size())) + " " + words.takes(time, tables.getSettings().getParents());
	}

	private void build() {
		CanvasPalette p = Ui.palette();
		boolean focused = table != null && table.isFocusOwner();
		String beside = side == null ? null : Ui.focusedIn(side);
		sheet.removeAll();
		sheet.add(Ui.column(Ui.text(say.get("columnsTitle"), Font.BOLD, Ui.TITLE, p.text()), Ui.gap(3), Ui.text(say.get("columnsLine"), Font.PLAIN, Ui.BODY, p.mutedText())), BorderLayout.NORTH);
		table = null;
		if (tables.getReading() != null) {
			JLabel order = Ui.flowing(say.get("orderNote"), Font.PLAIN, Ui.BODY, p.text());
			order.setName("orderNote");
			table = new Table();
			JPanel list = Ui.panel(new BorderLayout());
			list.add(table.getTableHeader(), BorderLayout.NORTH);
			list.add(table);
			list.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
			dates = Ui.panel(new BorderLayout());
			limits = Ui.panel(new BorderLayout());
			arcs = Ui.panel(new BorderLayout());
			JPanel left = Ui.panel(new BorderLayout());
			// with a date to choose, nothing starts before it: that comes first
			datesFirst = severalDates();
			left.add(datesFirst ? Ui.column(dates, Ui.gap(12), Ui.note(order), Ui.gap(12), list, arcs, Ui.gap(12), limits) : Ui.column(Ui.note(order), Ui.gap(12), list, arcs, dates, Ui.gap(12), limits), BorderLayout.NORTH);
			side = new JPanel(new BorderLayout()) {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getPreferredSize() {
					return new Dimension(SIDE, super.getPreferredSize().height);
				}
			};
			side.setOpaque(false);
			JPanel body = Ui.panel(new BorderLayout(14, 0));
			body.add(left);
			body.add(side, BorderLayout.EAST);
			sheet.add(body);
			fill();
			about();
			inspect();
			if (focused) {
				table.requestFocusInWindow();
			}
			refocus(side, beside);
		}
		sheet.revalidate();
		sheet.repaint();
	}

	/** Puts the columns in the list. */
	private void fill() {
		rows = tables.getReading().columns();
		int at = Math.max(0, rowOf(selected));
		((AbstractTableModel) table.getModel()).fireTableDataChanged();
		for (int i = 0; i < rows.size(); i++) {
			table.setRowHeight(i, note(rows.get(i)) == null ? LINE : LINE + NOTE);
		}
		selected = rows.isEmpty() ? null : TablesCheck.nameOf(rows.get(at));
		if (!rows.isEmpty()) {
			table.setRowSelectionInterval(at, at);
		}
		table.revalidate();
	}

	private int rowOf(String name) {
		for (int i = 0; i < rows.size(); i++) {
			if (TablesCheck.nameOf(rows.get(i)).equals(name)) {
				return i;
			}
		}
		return -1;
	}

	private static JButton act(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}

	// ---- what the user does

	private final class Refusal implements TablesCheck.Refused {
		private final String column;

		Refusal(JSONObject column) {
			this.column = TablesCheck.nameOf(column);
			refusal = null;
		}

		public void because(String why) {
			String named = ColumnWords.refusedColumn(why);
			refusedColumn = named == null ? column : named;
			refusal = words.refused(why);
			if (rowOf(refusedColumn) >= 0) {
				selected = refusedColumn;
			}
		}
	}

	private String note(JSONObject c) {
		return words.note(c, tables.learnedInstead(c));
	}

	/** @return whether a column can be learned at all */
	private static boolean canTick(JSONObject c) {
		String why = TablesCheck.isPart(c) && !c.optBoolean("learn") ? c.getJSONObject("part").optString("why") : c.optString("reason");
		return !Arrays.asList("one-value", "all-empty", "date").contains(why) && !TablesCheck.DATE.equals(c.optString("treat"));
	}

	private void toggle(int row) {
		if (row < 0 || row >= rows.size() || tables.isBusy()) {
			return;
		}
		JSONObject c = rows.get(row);
		if (tables.learns(c)) {
			tables.treat(c, TablesCheck.LEAVE_OUT, new Refusal(c));
		} else if (canTick(c)) {
			tables.learn(c, new Refusal(c));
		}
	}

	private void moveRow(int from, int to) {
		if (from < 0 || to < 0 || from == to || to >= rows.size() || tables.isBusy()) {
			return;
		}
		List<String> names = new ArrayList<String>();
		for (JSONObject c : rows) {
			names.add(TablesCheck.nameOf(c));
		}
		names.add(to, names.remove(from));
		selected = names.get(to);
		tables.order(names, new Refusal(rows.get(from)));
		table.scrollRectToVisible(table.getCellRect(to, 0, true));
	}

	// ---- the list

	private final class Table extends Ui.RowTable {
		private static final long serialVersionUID = 1L;

		/** Where the row that is being dragged would go, or -1. */
		private int drop = -1;

		Table() {
			super(new AbstractTableModel() {
				private static final long serialVersionUID = 1L;

				public int getRowCount() {
					return rows.size();
				}

				public int getColumnCount() {
					return 7;
				}

				@Override
				public String getColumnName(int column) {
					return say.get(new String[] { "headOrder", "headColumn", "columnTable", "headKind", "headStates", "headMissing", "headLearn" }[column]);
				}

				public Object getValueAt(int row, int column) {
					return value(row, column);
				}
			});
			style("columns", say.get("columnsTitle"), LINE, 60, 150, 140, 86, 62, 72, 74);
			setDefaultRenderer(Object.class, new Cell());
			getColumnModel().getColumn(LEARN).setCellRenderer(new Tick());
			on(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "tick", new Runnable() {
				public void run() {
					toggle(getSelectedRow());
				}
			});
			on(KeyStroke.getKeyStroke(KeyEvent.VK_UP, InputEvent.ALT_MASK), "up", new Runnable() {
				public void run() {
					moveRow(getSelectedRow(), getSelectedRow() - 1);
				}
			});
			on(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_MASK), "down", new Runnable() {
				public void run() {
					moveRow(getSelectedRow(), getSelectedRow() + 1);
				}
			});
			getSelectionModel().addListSelectionListener(new ListSelectionListener() {
				public void valueChanged(ListSelectionEvent e) {
					int row = getSelectedRow();
					if (row >= 0 && row < rows.size() && !TablesCheck.nameOf(rows.get(row)).equals(selected)) {
						selected = TablesCheck.nameOf(rows.get(row));
						inspect();
					}
				}
			});
			MouseAdapter mouse = new MouseAdapter() {
				private int from = -1;

				@Override
				public void mousePressed(MouseEvent e) {
					from = e.getButton() == MouseEvent.BUTTON1 && columnAtPoint(e.getPoint()) != LEARN ? rowAtPoint(e.getPoint()) : -1;
				}

				@Override
				public void mouseDragged(MouseEvent e) {
					if (from >= 0) {
						int to = e.getY() < 0 ? 0 : rowAtPoint(new java.awt.Point(1, e.getY()));
						drop = to < 0 ? getRowCount() - 1 : to;
						setRowSelectionInterval(from, from); // a drag would choose the rows it goes over
						repaint();
					}
				}

				@Override
				public void mouseReleased(MouseEvent e) {
					int to = drop, row = from;
					drop = from = -1;
					repaint();
					if (to >= 0) {
						moveRow(row, to);
					}
				}

				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getButton() == MouseEvent.BUTTON1 && columnAtPoint(e.getPoint()) == LEARN) {
						toggle(rowAtPoint(e.getPoint()));
					}
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
		}

		private void on(KeyStroke key, String name, final Runnable what) {
			getInputMap(WHEN_FOCUSED).put(key, name);
			getActionMap().put(name, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				public void actionPerformed(ActionEvent e) {
					what.run();
				}
			});
		}

		@Override
		public String getToolTipText(MouseEvent e) {
			int row = rowAtPoint(e.getPoint());
			String note = row < 0 ? null : note(rows.get(row)), merged = row < 0 ? null : words.merged(rows.get(row));
			return note == null ? super.getToolTipText(e) : "<html><body style='width:320px'>" + Ui.escape(merged == null ? note : merged) + "</body></html>";
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			Graphics2D g = Ui.smooth(g0);
			g.setFont(Ui.font(Font.PLAIN, Ui.CAPTION));
			g.setColor(Ui.palette().mutedText());
			FontMetrics m = g.getFontMetrics();
			for (int i = 0; i < rows.size(); i++) {
				String note = note(rows.get(i));
				if (note != null) {
					Rectangle r = getCellRect(i, COLUMN, true);
					g.drawString(cut(note, m, getWidth() - r.x - 18), r.x + 10, r.y + LINE + 7);
				}
			}
			if (drop >= 0 && drop != getSelectedRow()) {
				Rectangle r = getCellRect(drop, 0, true);
				int y = drop < getSelectedRow() ? r.y + 1 : r.y + r.height - 2;
				g.setColor(Ui.palette().accent());
				g.setStroke(new BasicStroke(3f));
				g.draw(new Line2D.Double(2, y, getWidth() - 3, y));
			}
			g.dispose();
		}

		private String cut(String s, FontMetrics m, int width) {
			if (m.stringWidth(s) <= width) {
				return s;
			}
			int n = s.length();
			while (n > 0 && m.stringWidth(s.substring(0, n) + "\u2026") > width) {
				n--;
			}
			return s.substring(0, n).trim() + "\u2026";
		}
	}

	private Object value(int row, int column) {
		JSONObject c = rows.get(row);
		switch (column) {
		case ORDER:
			int n = 0;
			for (int i = 0; i <= row; i++) {
				n += tables.learns(rows.get(i)) ? 1 : 0;
			}
			return tables.learns(c) ? say.number(n) : "\u2013";
		case COLUMN:
			return c.getString("column");
		case TABLE:
			return c.getString("table");
		case KIND:
			return words.kind(c);
		case STATES:
			return c.has("states") ? say.number(c.getJSONArray("states").length()) : "\u2013";
		case MISSING:
			return say.number(c.getInt("empty"));
		default:
			return tables.learns(c);
		}
	}

	/** Leaves room under the text for what the row has to say. */
	private static void look(JComponent cell, JTable t, int row, int left) {
		boolean on = t.isRowSelected(row); // a table that is painted for a picture says that no row is
		cell.setOpaque(true);
		cell.setBackground(on ? Ui.palette().selectionFill() : Ui.palette().nodeFill());
		cell.setBorder(BorderFactory.createEmptyBorder(0, left, t.getRowHeight(row) - LINE, 6));
	}

	private final class Cell extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;
		private boolean handle;

		@Override
		public Component getTableCellRendererComponent(JTable t, Object value, boolean on, boolean focus, int row, int column) {
			putClientProperty("html.disable", Boolean.TRUE); // a column can be named like a tag
			super.getTableCellRendererComponent(t, value, false, false, row, column);
			handle = column == ORDER;
			look(this, t, row, handle ? 30 : 10);
			setFont(Ui.font(column == COLUMN ? Font.BOLD : Font.PLAIN, Ui.BODY));
			setForeground(tables.learns(rows.get(row)) ? Ui.palette().text() : Ui.palette().mutedText());
			String text = String.valueOf(value), note = column == COLUMN ? note(rows.get(row)) : null;
			setToolTipText(getPreferredSize().width > t.getColumnModel().getColumn(column).getWidth() ? Ui.escaped(text) : null);
			getAccessibleContext().setAccessibleName(note == null ? text : text + ". " + note);
			return this;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			if (handle) {
				Graphics2D g = Ui.smooth(g0);
				g.setColor(Ui.palette().mutedText());
				for (int i = 0; i < 6; i++) {
					g.fill(new Ellipse2D.Double(11 + i % 2 * 5, LINE / 2 - 6.2 + i / 2 * 5, 2.4, 2.4));
				}
				g.dispose();
			}
		}
	}

	private final class Tick extends JCheckBox implements TableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable t, Object value, boolean on, boolean focus, int row, int column) {
			look(this, t, row, 12);
			setOpaque(false); // as the other cells: the lines between the rows are under them
			setContentAreaFilled(false);
			setSelected((Boolean) value);
			setEnabled((Boolean) value || canTick(rows.get(row)));
			getAccessibleContext().setAccessibleName(say.get("headLearn") + " " + rows.get(row).getString("column"));
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (!getBackground().equals(Ui.palette().nodeFill())) {
				g.setColor(getBackground());
				g.fillRect(0, 0, getWidth(), getHeight());
			}
			super.paintComponent(g);
		}
	}

	// ---- under the list

	private void about() {
		changedArcs();
		String focused = Ui.focusedIn(dates);
		dates.removeAll();
		final List<JSONObject> all = tables.getReading().list("dates");
		if (!all.isEmpty()) {
			DefaultComboBoxModel<String> items = new DefaultComboBoxModel<String>();
			final List<String> names = new ArrayList<String>();
			final LearnSettings settings = tables.getSettings();
			if (mustChooseDate()) {
				names.add(null);
				items.addElement(say.get("dateChoose"));
			}
			for (JSONObject d : all) {
				names.add(TablesCheck.nameOf(d));
				items.addElement(d.isNull("first") ? TablesCheck.nameOf(d) : say.format("dateRange", TablesCheck.nameOf(d), d.getString("first"), d.getString("last")));
			}
			names.add(LearnSettings.RANDOM_ROWS);
			items.addElement(say.get("dateNone"));
			JComboBox<String> which = combo(new JComboBox<String>(items), "date", say.get("dateOrder"));
			which.setSelectedIndex(settings.getDate() == null ? 0 : names.indexOf(settings.getDate()));
			which.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					String name = names.get(((JComboBox<?>) e.getSource()).getSelectedIndex());
					boolean only = all.size() == 1 && !LearnSettings.RANDOM_ROWS.equals(name); // the program takes it by itself
					String before = settings.getDate() == null && all.size() == 1 ? names.get(0) : settings.getDate();
					if (name != null && !name.equals(before)) {
						actions.use(settings.withDate(only ? null : name));
					}
				}
			});
			JLabel title = Ui.text(say.get("dateTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text());
			if (mustChooseDate()) {
				title.setIcon(Ui.warning());
				title.setIconTextGap(8);
			}
			if (!datesFirst) {
				dates.add(Ui.gap(12), BorderLayout.NORTH);
			}
			dates.add(Ui.card(mustChooseDate(), title, Ui.gap(4), Ui.flowing(Ui.escape(say.get(LearnSettings.RANDOM_ROWS.equals(settings.getDate()) ? "dateTextRandom" : "dateText")), Font.PLAIN, Ui.BODY, Ui.palette().text()), Ui.gap(8), Ui.row(10, Ui.body(say.get("dateOrder")), which, Ui.push())));
		}
		limits.removeAll();
		JPanel two = Ui.panel(new GridLayout(1, 2, 24, 0));
		String parents = tables.getSettings().getParents() == LearnSettings.FEWEST_PARENTS ? "limitParents2" : "limitParents3";
		List<String> left = new ArrayList<String>(Arrays.asList(parents, "limitLinks"));
		if (!tables.getSettings().isMostCommon()) {
			left.add("limitNoMost");
		}
		if (LearnSettings.CELL1.equals(tables.getSettings().getPrior())) {
			left.add("limitCell1");
		}
		two.add(limit(left.toArray(new String[0])));
		two.add(limit("limitSelf", "limitSupport"));
		limits.add(Ui.card(false, Ui.text(say.get("limitsTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text()), Ui.gap(8), two));
		dates.revalidate();
		limits.revalidate();
		refocus(dates, focused);
	}

	/** What the user changed on the page Review for the next run, each with a way back. */
	private void changedArcs() {
		String focused = Ui.focusedIn(arcs);
		arcs.removeAll();
		if (!tables.arcs().isEmpty()) {
			List<JComponent> parts = new ArrayList<JComponent>();
			parts.add(Ui.text(say.get("arcsTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text()));
			parts.add(Ui.gap(2));
			JLabel from = Ui.flowing(Ui.escape(say.get("arcsLine")), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
			from.setName("arcsLine");
			parts.add(from);
			int i = 0;
			for (final JSONObject arc : tables.arcs()) {
				String text = words.arc(arc, rows), waits = words.hindered(arc, tables);
				JLabel line = Ui.flowing(Ui.escape(text), Font.PLAIN, Ui.BODY, waits == null ? Ui.palette().text() : Ui.palette().mutedText());
				line.setName("arc" + i);
				JButton undo = act(Ui.link(say.get("arcUndo")), "undoArc" + i++, new Runnable() {
					public void run() {
						tables.forget(arc);
					}
				});
				undo.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4)); // in line with the text beside it
				undo.setEnabled(!tables.isBusy());
				undo.getAccessibleContext().setAccessibleName(say.get("arcUndo") + ": " + text);
				JPanel right = Ui.panel(new BorderLayout()), row = Ui.panel(new BorderLayout(10, 0));
				right.add(undo, BorderLayout.NORTH);
				row.add(line);
				row.add(right, BorderLayout.EAST);
				parts.add(Ui.gap(6));
				parts.add(row);
				if (waits != null) {
					JLabel why = Ui.flowing(Ui.escape(say.format("arcWaits", waits)), Font.PLAIN, Ui.SMALL, Ui.palette().warning());
					why.setName("arcWaits" + (i - 1));
					parts.add(Ui.gap(2));
					parts.add(why);
				}
			}
			arcs.add(Ui.gap(12), BorderLayout.NORTH);
			arcs.add(Ui.card(false, parts.toArray(new JComponent[0])));
		}
		arcs.revalidate();
		refocus(arcs, focused);
	}

	private JPanel limit(String... keys) {
		JPanel p = Ui.panel(new BorderLayout());
		List<JComponent> all = new ArrayList<JComponent>();
		for (String key : keys) {
			JLabel l = Ui.flowing("\u2022 " + Ui.escape(say.get(key)), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
			l.setName(key);
			all.add(l);
			all.add(Ui.gap(3));
		}
		p.add(Ui.column(all.toArray(new JComponent[0])), BorderLayout.NORTH);
		return p;
	}

	private static JComboBox<String> combo(JComboBox<String> c, String name, String spoken) {
		c.setName(name);
		c.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		c.getAccessibleContext().setAccessibleName(spoken);
		c.setMaximumSize(new Dimension(c.getPreferredSize().width + 10, c.getPreferredSize().height));
		c.setAlignmentX(0);
		return c;
	}

	/** The keyboard was on something that was built again. */
	private static void refocus(JPanel part, String name) {
		Component again = name == null || name.isEmpty() ? null : Ui.named(part, name);
		if (again != null) {
			again.requestFocusInWindow();
		}
	}

	// ---- the selected column

	private void inspect() {
		CanvasPalette p = Ui.palette();
		String focused = Ui.focusedIn(side);
		side.removeAll();
		List<JComponent> parts = new ArrayList<JComponent>();
		int row = rowOf(selected);
		if (row >= 0) {
			final JSONObject c = rows.get(row);
			JLabel title = Ui.text(c.getString("column"), Font.BOLD, Ui.SECTION, p.text());
			title.setName("inspected");
			parts.addAll(Arrays.<JComponent>asList(title, Ui.gap(2), caption(c), Ui.gap(8)));
			if (c.has("states")) {
				parts.add(bars(c));
				parts.add(Ui.gap(6));
			}
			String note = note(c), merged = words.merged(c), category = words.staysCategory(c);
			if (ColumnWords.isNumberInModel(c)) { // the bars above have its groups, and the list says them too
				JLabel any = Ui.text(say.get("anyNumberTitle"), Font.BOLD, Ui.BODY, p.text());
				any.setName("anyNumber");
				parts.addAll(Arrays.<JComponent>asList(Ui.gap(8), any, Ui.gap(3), text("anyNumberText", Ui.escape(say.get("anyNumberText")), p.mutedText()), Ui.gap(10)));
			} else if (category != null) {
				parts.add(text("staysCategory", Ui.escape(category), p.mutedText()));
				parts.add(Ui.gap(8));
			} else if (note != null) {
				parts.add(text("note", Ui.escape(note), p.mutedText()));
				parts.add(Ui.gap(8));
			}
			String explains = words.explains(c);
			if (explains != null) {
				parts.add(text("explains", Ui.escape(explains), p.mutedText()));
				parts.add(Ui.gap(8));
			}
			if (merged != null) {
				parts.add(text("merged", Ui.escape(merged), p.mutedText()));
				parts.add(Ui.gap(8));
			}
			parts.addAll(Arrays.<JComponent>asList(Ui.text(say.get("treatAs"), Font.BOLD, Ui.BODY, p.text()), Ui.gap(5), treatment(c)));
			if (refusal != null && TablesCheck.nameOf(c).equals(refusedColumn)) {
				parts.add(Ui.gap(6));
				parts.add(text("refused", Ui.escape(refusal), p.warning()));
			}
			parts.add(Ui.gap(14));
			if (tables.learns(c) && c.has("can_depend_on")) {
				parts.addAll(Arrays.<JComponent>asList(Ui.text(say.get("canDependOn"), Font.BOLD, Ui.BODY, p.text()), Ui.gap(3), text("canDependOn", Ui.escape(above(c, row)), p.mutedText()), Ui.gap(14)));
			}
		}
		parts.add(Ui.note(Ui.flowing(say.get("leaveOutNote"), Font.PLAIN, Ui.SMALL, p.text())));
		parts.add(Ui.gap(12));
		parts.add(act(Ui.button(say.get("learningSettings")), "learningSettings", new Runnable() {
			public void run() {
				actions.openSettings();
			}
		}));
		side.add(Ui.pad(Ui.card(false, parts.toArray(new JComponent[0])), 14, 14, 14, 14));
		side.revalidate();
		side.repaint();
		refocus(side, focused);
	}

	/** The table, its rows and, of a number, the smallest and the largest. */
	private JLabel caption(JSONObject c) {
		String range = words.range(c), text = c.getString("table") + " \u00b7 " + say.rows(c.getInt("rows"));
		return text("inspectedLine", Ui.escape(range == null ? text : text + " \u00b7 " + range), Ui.palette().mutedText());
	}

	private static JLabel text(String name, String html, java.awt.Color color) {
		JLabel l = Ui.flowing(html, Font.PLAIN, Ui.SMALL, color);
		l.setName(name);
		return l;
	}

	/** Of the columns that are close enough, says the program, those that are above it now. */
	private String above(JSONObject c, int row) {
		List<String> near = TablesCheck.strings(c.getJSONArray("can_depend_on")), names = new ArrayList<String>();
		boolean first = true;
		for (JSONObject other : rows.subList(0, row)) {
			first &= !tables.learns(other);
			if (tables.learns(other) && near.contains(TablesCheck.nameOf(other))) {
				names.add(ColumnWords.name(TablesCheck.nameOf(other), rows));
			}
		}
		return names.isEmpty() ? say.get(first ? "dependsOnNoneFirst" : "dependsOnNone") : DataWords.join(names, ", ");
	}

	private JComboBox<String> treatment(final JSONObject c) {
		DefaultComboBoxModel<String> items = new DefaultComboBoxModel<String>();
		for (String t : TREATMENTS) {
			items.addElement(say.get("treat." + t));
		}
		String wanted = tables.isTrying() ? tables.wanted(c) : null;
		final String now = wanted == null ? c.getString("treat") : wanted;
		JComboBox<String> as = combo(new JComboBox<String>(items), "treatAs", say.get("treatAs"));
		as.setSelectedIndex(Arrays.asList(TREATMENTS).indexOf(now));
		as.setMaximumSize(new Dimension(Integer.MAX_VALUE, as.getPreferredSize().height));
		as.setEnabled(!tables.isBusy());
		as.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				String treat = TREATMENTS[((JComboBox<?>) e.getSource()).getSelectedIndex()];
				if (!treat.equals(now)) {
					tables.treat(c, treat, new Refusal(c));
				}
			}
		});
		return as;
	}

	/** How often each state comes, with the most frequent one in the accent colour. */
	private JComponent bars(JSONObject c) {
		List<String> names = words.states(c);
		List<JSONObject> states = TablesCheck.objects(c.getJSONArray("states"));
		int most = 0, of = 0;
		for (JSONObject s : states) {
			of += s.getInt("rows");
			most = Math.max(most, s.getInt("rows"));
		}
		int wide = 98; // a longer name takes some of the bars' room
		for (String name : names) {
			wide = Math.max(wide, Math.min(136, Ui.text(name, Font.BOLD, Ui.SMALL, Ui.palette().text()).getPreferredSize().width + 2));
		}
		JPanel all = Ui.panel(new GridLayout(0, 1, 0, 0));
		boolean first = true;
		for (int i = 0; i < states.size(); i++) {
			int n = states.get(i).getInt("rows");
			boolean largest = n == most && first;
			first &= !largest;
			JLabel name = Ui.text(names.get(i), largest ? Font.BOLD : Font.PLAIN, Ui.SMALL, Ui.palette().text()), share = Ui.text(words.share(n, of), largest ? Font.BOLD : Font.PLAIN, Ui.SMALL, Ui.palette().text());
			name.setName("state" + i);
			name.setToolTipText(name.getPreferredSize().width > wide ? Ui.escaped(names.get(i)) : null);
			share.setHorizontalAlignment(JLabel.RIGHT);
			share.setToolTipText(say.rows(n));
			JPanel line = Ui.row(8, sized(name, wide), sized(share, 46), new Bar(of == 0 ? 0 : n / (double) of, largest));
			line.setPreferredSize(new Dimension(200, 23));
			all.add(line);
		}
		all.setMaximumSize(new Dimension(Integer.MAX_VALUE, all.getPreferredSize().height));
		return all;
	}

	private static JLabel sized(JLabel l, int width) {
		Dimension d = new Dimension(width, 20);
		l.setPreferredSize(d);
		l.setMinimumSize(d);
		l.setMaximumSize(d);
		return l;
	}

	private static final class Bar extends JComponent {
		private static final long serialVersionUID = 1L;
		private final double share;
		private final boolean largest;

		Bar(double share, boolean largest) {
			this.share = share;
			this.largest = largest;
			setPreferredSize(new Dimension(80, 9));
			setMinimumSize(new Dimension(20, 9));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, 9));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = Ui.smooth(g0);
			g.setColor(Ui.palette().divider());
			g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 9, 9));
			g.setColor(largest ? Ui.palette().accent() : Ui.palette().mutedText());
			if (share > 0) {
				g.fill(new RoundRectangle2D.Double(0, 0, Math.max(4, share * getWidth()), getHeight(), 9, 9));
			}
			g.dispose();
		}
	}
}
