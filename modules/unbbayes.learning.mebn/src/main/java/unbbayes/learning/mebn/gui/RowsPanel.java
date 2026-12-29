package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

import unbbayes.learning.mebn.gui.ReviewModel.Row;
import unbbayes.learning.mebn.gui.ReviewModel.Table;
import unbbayes.learning.mebn.gui.ReviewModel.Way;

/** A learned column's whole table (<i>All 9 rows…</i>, #3022): a column for each parent and each value, and the cases. It can be sorted, searched and copied. */
final class RowsPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	final JTextField search = new JTextField(16);
	final JButton copy, close;
	final JTable table;
	private final JLabel said;
	private final ReviewWords say;
	private final TableRowSorter<Cells> sorter;

	/** A cell: what it says, and what it is sorted by. */
	private static final class Cell implements Comparable<Cell> {
		final String text;
		final double value;

		Cell(String text, double value) {
			this.text = text;
			this.value = value;
		}

		public int compareTo(Cell other) {
			return Double.compare(value, other.value);
		}

		@Override
		public String toString() {
			return text;
		}
	}

	private static final class Cells extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		final List<String> heads = new ArrayList<String>();
		final List<List<Cell>> rows = new ArrayList<List<Cell>>();

		public int getRowCount() {
			return rows.size();
		}

		public int getColumnCount() {
			return heads.size();
		}

		@Override
		public String getColumnName(int column) {
			return heads.get(column);
		}

		@Override
		public Class<?> getColumnClass(int column) {
			return Cell.class;
		}

		public Object getValueAt(int row, int column) {
			return rows.get(row).get(column);
		}
	}

	RowsPanel(final ReviewWords say, String column, final LearningWindow.Clip clip) {
		super(new BorderLayout(0, 10));
		this.say = say;
		setName("rowsPanel");
		setBackground(Ui.palette().canvas());
		Ui.pad(this, 14, 16, 12, 16);
		final Table all = say.model.tableOf(column);
		final Cells cells = new Cells();
		final int parents = all.parents.size(), values = say.model.states(column).names.size();
		List<List<String>> of = new ArrayList<List<String>>();
		for (Way w : all.parents) {
			cells.heads.add(w.atLeastOne ? say.join(say.parent(w), say.value(w.facts.parent, w.state)) : say.parent(w));
			of.add(say.values(w));
		}
		for (int i = 0; i < values; i++) {
			cells.heads.add(say.value(column, i));
		}
		cells.heads.add(say.say("cases"));
		for (Row r : all.rows) {
			List<Cell> row = new ArrayList<Cell>();
			for (int i = 0; i < parents; i++) {
				row.add(new Cell(of.get(i).get(r.of[i]), r.of[i]));
			}
			for (double p : r.parts) {
				row.add(new Cell(say.percent(p), p));
			}
			row.add(new Cell(say.cases(r), r.cases));
			cells.rows.add(row);
		}
		table = new Ui.RowTable(cells);
		table.setName("allRowsTable");
		table.getAccessibleContext().setAccessibleName(say.say("allRows.title", say.name(column), say.number(all.rows.size())));
		sorter = new TableRowSorter<Cells>(cells);
		table.setRowSorter(sorter);
		table.setRowHeight(28);
		table.setShowGrid(false);
		table.setIntercellSpacing(new Dimension(0, 0));
		table.setBackground(Ui.palette().nodeFill());
		table.setFillsViewportHeight(true);
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table.getTableHeader().setReorderingAllowed(false);
		table.getTableHeader().setDefaultRenderer(new Ui.HeadCell());
		table.setDefaultRenderer(Cell.class, new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE); // a value can look like a tag
				super.getTableCellRendererComponent(t, value, false, false, row, column);
				setFont(Ui.font(Font.PLAIN, Ui.BODY));
				setForeground(Ui.palette().text());
				setBackground(selected ? Ui.palette().selectionFill() : Ui.palette().nodeFill());
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.palette().divider()), BorderFactory.createEmptyBorder(0, 10, 0, 6)));
				setToolTipText(Ui.escaped(String.valueOf(value)));
				return this;
			}
		});
		int wide = 0;
		for (int i = 0; i < cells.heads.size(); i++) {
			int width = getFontMetrics(Ui.font(Font.BOLD, Ui.BODY)).stringWidth(cells.heads.get(i)) + 34; // with the sign of the sorted column
			for (int r = 0; i < parents && r < of.get(i).size(); r++) {
				width = Math.max(width, getFontMetrics(Ui.font(Font.PLAIN, Ui.BODY)).stringWidth(of.get(i).get(r)) + 22);
			}
			width = Math.max(64, Math.min(220, width));
			table.getColumnModel().getColumn(i).setPreferredWidth(width);
			wide += width;
		}
		JLabel title = Ui.flowing(PageWords.html(say.say("allRows.title", say.name(column), say.number(all.rows.size()))), Font.BOLD, Ui.SECTION, Ui.palette().text());
		JLabel label = Ui.text(say.say("allRows.search"), Font.PLAIN, Ui.BODY, Ui.palette().text());
		label.setLabelFor(search);
		search.setName("searchRows");
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				search();
			}

			public void removeUpdate(DocumentEvent e) {
				search();
			}

			public void changedUpdate(DocumentEvent e) {
				search();
			}
		});
		add(Ui.column(title, Ui.gap(8), Ui.row(8, label, search, Ui.push())), BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(table);
		scroll.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		scroll.getViewport().setBackground(Ui.palette().nodeFill());
		scroll.setPreferredSize(new Dimension(Math.max(420, Math.min(900, wide + 20)), Math.max(150, Math.min(460, all.rows.size() * 28 + 50))));
		add(scroll);
		said = Ui.text(" ", Font.PLAIN, 12.5f, Ui.palette().mutedText());
		said.setName("rowsShown");
		copy = Ui.button(say.say("allRows.copy"));
		copy.setName("copyRows");
		copy.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				String result;
				try {
					clip.put(copied());
					result = "allRows.copied";
				} catch (IllegalStateException inUse) {
					result = "allRows.notCopied";
				}
				said.setText(say.say(result));
			}
		});
		close = Ui.button(say.say("allRows.close"));
		close.setName("closeRows");
		add(Ui.row(8, said, Ui.push(), copy, close), BorderLayout.SOUTH);
		search();
	}

	/** Leaves the rows that have every searched word in some cell. */
	private void search() {
		final String[] wanted = search.getText().trim().toLowerCase(Locale.ROOT).split("\\s+");
		sorter.setRowFilter(new RowFilter<Cells, Integer>() {
			@Override
			public boolean include(Entry<? extends Cells, ? extends Integer> row) {
				for (String word : wanted) {
					boolean has = false;
					for (int i = 0; i < row.getValueCount() && !has; i++) {
						has = row.getStringValue(i).toLowerCase(Locale.ROOT).contains(word);
					}
					if (!has) {
						return false;
					}
				}
				return true;
			}
		});
		said.setText(say.say("allRows.shown", say.number(table.getRowCount()), say.number(table.getModel().getRowCount())));
	}

	/** @return the rows that are shown, in their order, with tabs between the cells, as a spreadsheet takes them */
	private String copied() {
		StringBuilder text = new StringBuilder();
		for (int r = -1; r < table.getRowCount(); r++) {
			for (int c = 0; c < table.getColumnCount(); c++) {
				String cell = r < 0 ? table.getColumnName(c) : table.getValueAt(r, c).toString();
				text.append(c == 0 ? "" : "\t").append(cell.replaceAll("[\\t\\r\\n]+", " "));
			}
			text.append('\n');
		}
		return text.toString();
	}
}
