package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;

/**
 * Step 2 of <i>Learn a network</i> (#3134): one row for each column of the file, with a box, its states, their shares of
 * the rows and at most one thing worth knowing. It follows the data: after step 1 reads the file again, a choice the
 * person made stays with the column of the same name.
 */
public class VariablesStep implements LearningStep {

	/** A state with fewer rows than this is pointed out. */
	static final int RARE = 30;
	/** A column of numbers with more different values than this can't be learned yet. */
	static final int MOST_NUMBERS = 10;
	private static final int STATES_NAMED = 3, STATES_IN_PANEL = 12, PANEL_WIDTH = 280, NARROWEST_WITH_PANEL = 700;

	/** One column of the file, as the table shows it. */
	private static final class Column {
		String name;
		List<String> states;
		/** How many cases have each state; a missing value counts for none. */
		long[] cases;
		long total;
		/** The state with the most cases, and the one with the fewest. */
		int common, rarest;
		/** What the last column says, or null. */
		String worth;
		boolean tickedAtFirst = true, canBeTicked = true;
		/** Whether what is worth knowing is that a state is rare. */
		boolean rare;
	}

	private final ResourceBundle words;
	private final Supplier<LearningData> source;
	private final Supplier<LearningRequest.Builder> builder;
	/** The boxes the person ticked or unticked, by name. */
	private final Map<String, Boolean> choices = new HashMap<String, Boolean>();
	private List<Column> columns = new ArrayList<Column>();
	private LearningData shown;
	private Runnable changed = () -> {
	};

	private final JPanel panel = new JPanel(new BorderLayout(UIScale.scale(12), UIScale.scale(8))) {
		private static final long serialVersionUID = 1L;

		@Override
		public void updateUI() {
			super.updateUI();
			style(); // the theme changed
		}
	};
	private final JLabel title = new JLabel();
	private final JLabel subtitle = new JLabel();
	private final JButton all = new JButton(), none = new JButton();
	private final Rows rows;
	private final JTable table;
	private final LearnStep.Card side = new LearnStep.Card();

	public VariablesStep(ResourceBundle words, Supplier<LearningData> data, Supplier<LearningRequest.Builder> builder) {
		this.words = words;
		this.source = data;
		this.builder = builder;
		rows = new Rows();
		table = new JTable(rows); // after the words, which name its columns
		build();
		follow();
	}

	private void build() {
		title.setText(words.getString("variablesTitle"));
		title.setName("variablesTitle");
		subtitle.setText(words.getString("variablesHint"));
		link(all, "selectAll", true);
		link(none, "selectNone", false);

		table.setName("variableRows");
		table.getAccessibleContext().setAccessibleName(words.getString("variablesStep"));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.getTableHeader().setReorderingAllowed(false);
		table.setRowHeight(UIScale.scale(32));
		table.setShowVerticalLines(false);
		table.setDefaultRenderer(Object.class, new Cells());
		int[] widths = { 36, 130, 190, 110, 230 };
		for (int c = 0; c < widths.length; c++) {
			table.getColumnModel().getColumn(c).setPreferredWidth(UIScale.scale(widths[c]));
		}
		table.getColumnModel().getColumn(0).setMaxWidth(UIScale.scale(widths[0]));
		DataStep.tabLeaves(table);
		// Space ticks the box of the selected row, from any column
		table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "tick");
		table.getActionMap().put("tick", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				int row = table.getSelectedRow();
				if (row >= 0 && columns.get(row).canBeTicked) {
					rows.setValueAt(!isTicked(columns.get(row)), row, 0);
				}
			}
		});
		table.getSelectionModel().addListSelectionListener(e -> showSelected());

		JPanel heading = new JPanel(new java.awt.GridLayout(0, 1, 0, UIScale.scale(4)));
		heading.setOpaque(false);
		heading.add(title);
		heading.add(subtitle);
		JPanel links = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		links.setOpaque(false);
		links.add(all);
		links.add(none);
		heading.add(links);

		side.setName("variableDetails");
		JScrollPane sideScroll = new JScrollPane(new DataStep.Fitted(side), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		sideScroll.setBorder(null);
		sideScroll.setOpaque(false);
		sideScroll.getViewport().setOpaque(false);
		sideScroll.getVerticalScrollBar().setUnitIncrement(UIScale.scale(16));
		sideScroll.setPreferredSize(new Dimension(UIScale.scale(PANEL_WIDTH), 0));

		panel.setOpaque(false);
		panel.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(20), UIScale.scale(12),
				UIScale.scale(20)));
		panel.add(heading, BorderLayout.NORTH);
		panel.add(new JScrollPane(table), BorderLayout.CENTER);
		panel.add(sideScroll, BorderLayout.EAST);
		// in a narrow window the table needs the room; the tooltips still have the shares
		panel.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				boolean wide = panel.getWidth() >= UIScale.scale(NARROWEST_WITH_PANEL);
				if (wide != sideScroll.isVisible()) {
					sideScroll.setVisible(wide);
					panel.revalidate();
				}
			}
		});
		style();
	}

	private void link(JButton button, String key, boolean ticked) {
		button.setName(key);
		button.setText(words.getString(key));
		button.putClientProperty("JButton.buttonType", "borderless");
		button.addActionListener(e -> {
			follow();
			for (Column column : columns) {
				if (column.canBeTicked) {
					choices.put(column.name, ticked);
				}
			}
			rows.fireTableRowsUpdated(0, Math.max(0, columns.size() - 1));
			changed.run();
		});
	}

	/** Reads the columns again when step 1 has new data. */
	private void follow() {
		LearningData data = source.get();
		if (data == shown) {
			return;
		}
		int selected = table.getSelectedRow();
		String name = selected < 0 || selected >= columns.size() ? null : columns.get(selected).name;
		shown = data;
		columns = data == null ? new ArrayList<Column>() : read(data);
		rows.fireTableDataChanged();
		if (!columns.isEmpty()) {
			int row = 0;
			for (int i = 0; i < columns.size(); i++) {
				if (columns.get(i).name.equals(name)) {
					row = i;
				}
			}
			table.setRowSelectionInterval(row, row);
		}
		showSelected();
	}

	private List<Column> read(LearningData data) {
		List<Column> read = new ArrayList<Column>();
		for (String name : data.getNames()) {
			Column column = new Column();
			column.name = name;
			column.states = data.getStates(name);
			column.cases = new long[column.states.size()];
			read.add(column);
		}
		for (int c = 0; c < read.size(); c++) {
			Column column = read.get(c);
			Map<String, Integer> at = new HashMap<String, Integer>();
			for (int s = 0; s < column.states.size(); s++) {
				at.put(column.states.get(s), s);
			}
			for (int r = 0; r < data.getRowCount(); r++) {
				String value = data.getValue(r, column.name).orElse(null);
				if (value != null) {
					column.cases[at.get(value)] += data.getCount(r);
					column.total += data.getCount(r);
				}
			}
			for (int s = 1; s < column.cases.length; s++) {
				column.common = column.cases[s] > column.cases[column.common] ? s : column.common;
				column.rarest = column.cases[s] < column.cases[column.rarest] ? s : column.rarest;
			}
			judge(column, data.getRowCount() - data.getMissingCount(column.name));
		}
		return read;
	}

	/** The one thing worth knowing about a column, the first that applies. */
	private void judge(Column column, int values) {
		int states = column.states.size();
		if (states == 0) {
			column.worth = words.getString("noValues");
			column.tickedAtFirst = false;
		} else if (states == 1) {
			column.worth = words.getString("oneState");
			column.tickedAtFirst = false;
		} else if (states > MOST_NUMBERS && column.states.stream().allMatch(s -> s.matches("-?\\d+([._]\\d+)?"))) {
			column.worth = MessageFormat.format(words.getString("manyNumbers"), states);
			column.tickedAtFirst = false;
			column.canBeTicked = false;
		} else if (states > MOST_NUMBERS && states == values) {
			column.worth = words.getString("allDifferent");
			column.tickedAtFirst = false;
		} else if (column.cases[column.rarest] < RARE) {
			column.rare = true;
			column.worth = MessageFormat.format(words.getString("onlyRows"), column.cases[column.rarest],
					column.states.get(column.rarest));
		}
	}

	private boolean isTicked(Column column) {
		Boolean choice = choices.get(column.name);
		return column.canBeTicked && (choice == null ? column.tickedAtFirst : choice);
	}

	/** @return the names of the columns whose box is ticked */
	List<String> getVariables() {
		follow();
		List<String> ticked = new ArrayList<String>();
		for (Column column : columns) {
			if (isTicked(column)) {
				ticked.add(column.name);
			}
		}
		return ticked;
	}

	/** @return a new request for the ticked columns, or null while there is a {@link #problem()} */
	public LearningRequest.Builder request() {
		if (problem() != null) {
			return null;
		}
		LearningRequest.Builder request = builder.get();
		return request == null ? null : request.variables(getVariables());
	}

	@Override
	public String name() {
		return words.getString("variablesStep");
	}

	@Override
	public JComponent component() {
		follow();
		return panel;
	}

	@Override
	public String line() {
		int ticked = getVariables().size();
		if (shown == null) {
			return null;
		}
		return MessageFormat.format(words.getString(ticked == columns.size() ? "allVariables" : "someVariables"), ticked,
				columns.size());
	}

	@Override
	public String status() {
		int ticked = getVariables().size();
		return MessageFormat.format(words.getString("willBeLearned"), ticked, columns.size());
	}

	@Override
	public String problem() {
		return getVariables().isEmpty() ? words.getString("tickOne") : null;
	}

	@Override
	public boolean hasChanges() {
		follow();
		for (Column column : columns) {
			if (isTicked(column) != column.tickedAtFirst) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void onChange(Runnable listener) {
		changed = listener;
	}

	/** @return the share as a percentage with one digit, never 0 or 100 unless it is exactly so */
	static String share(long cases, long total) {
		NumberFormat percent = NumberFormat.getPercentInstance();
		percent.setMinimumFractionDigits(1);
		percent.setMaximumFractionDigits(1);
		double share = total == 0 ? 0 : (double) cases / total;
		if (cases > 0 && share < 0.0005) {
			return "<" + percent.format(0.001);
		}
		if (cases < total && share >= 0.9995) {
			return ">" + percent.format(0.999);
		}
		return percent.format(share);
	}

	private String statesText(Column column) {
		StringBuilder text = new StringBuilder();
		for (int s = 0; s < Math.min(STATES_NAMED, column.states.size()); s++) {
			text.append(s == 0 ? "" : ", ").append(column.states.get(s));
		}
		if (column.states.size() > STATES_NAMED) {
			text.append(' ').append(MessageFormat.format(words.getString("andMore"), column.states.size() - STATES_NAMED));
		}
		return text.toString();
	}

	private String sharesText(Column column) {
		StringBuilder text = new StringBuilder();
		for (int s = 0; s < column.states.size(); s++) {
			text.append(s == 0 ? "" : ", ").append(column.states.get(s)).append(' ')
					.append(share(column.cases[s], column.total));
		}
		return text.toString();
	}

	/** Fills the panel at the right with the selected column. */
	private void showSelected() {
		side.removeAll();
		int row = table.getSelectedRow();
		side.setVisible(row >= 0 && row < columns.size());
		if (side.isVisible()) {
			Column column = columns.get(row);
			Font base = UIManager.getFont("Label.font");
			JLabel name = new JLabel(column.name);
			name.putClientProperty("html.disable", Boolean.TRUE);
			name.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 2f));
			side.add(name);
			for (int s = 0; s < Math.min(STATES_IN_PANEL, column.states.size()); s++) {
				side.add(new StateLine(column, s));
			}
			if (column.states.size() > STATES_IN_PANEL) {
				side.add(new JLabel(MessageFormat.format(words.getString("andMore"), column.states.size() - STATES_IN_PANEL)));
			}
			if (column.rare) {
				LearnStep.Text rare = new LearnStep.Text();
				rare.setText(MessageFormat.format(words.getString("rareState"), column.cases[column.rarest], column.total,
						column.states.get(column.rarest)));
				side.add(rare);
				LearnStep.Text next = new LearnStep.Text();
				next.setText(words.getString("addInNext"));
				next.setForeground(CanvasPalette.current().mutedText());
				side.add(next);
			}
		}
		side.revalidate();
		side.repaint();
	}

	private void style() {
		if (subtitle == null || side == null) {
			return; // not while the panel is being made
		}
		CanvasPalette p = CanvasPalette.current();
		Font base = UIManager.getFont("Label.font");
		if (base != null) {
			title.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 6f));
		}
		title.setForeground(p.text());
		subtitle.setForeground(p.mutedText());
		all.setForeground(p.accent());
		none.setForeground(p.accent());
		showSelected();
	}

	/** A state in the panel: its name, its share and a bar of that length. */
	private static final class StateLine extends JPanel {
		private static final long serialVersionUID = 1L;
		private final double share;
		private final boolean common;

		StateLine(Column column, int state) {
			super(new BorderLayout(UIScale.scale(8), 0));
			setOpaque(false);
			share = column.total == 0 ? 0 : (double) column.cases[state] / column.total;
			common = state == column.common;
			JLabel name = new JLabel(column.states.get(state));
			name.putClientProperty("html.disable", Boolean.TRUE);
			name.setToolTipText(column.states.get(state));
			if (common) {
				name.setFont(name.getFont().deriveFont(Font.BOLD));
			}
			add(name, BorderLayout.CENTER);
			add(new JLabel(share(column.cases[state], column.total)), BorderLayout.EAST);
			setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(8), 0));
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette p = CanvasPalette.current();
			int height = UIScale.scale(5), y = getHeight() - height;
			g.setColor(p.divider());
			g.fillRect(0, y, getWidth(), height);
			g.setColor(common ? p.accent() : p.mutedText());
			g.fillRect(0, y, share > 0 ? Math.max(UIScale.scale(2), (int) Math.round(getWidth() * share)) : 0, height);
		}
	}

	/** The warning sign: a triangle with a mark in it. */
	private static final class Sign implements Icon {
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(CanvasPalette.current().warning());
			int w = getIconWidth(), h = getIconHeight();
			g2.drawPolygon(new int[] { x + w / 2, x + w - 1, x }, new int[] { y, y + h - 1, y + h - 1 }, 3);
			g2.fillRect(x + w / 2, y + h / 3, 1, h / 3);
			g2.fillRect(x + w / 2, y + h * 3 / 4, 1, 2);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(14);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(13);
		}
	}

	private final class Rows extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return columns.size();
		}

		@Override
		public int getColumnCount() {
			return 5;
		}

		@Override
		public String getColumnName(int column) {
			return column == 0 ? ""
					: words.getString(new String[] { "variable", "states", "shareOfRows", "worthKnowing" }[column - 1]);
		}

		@Override
		public Class<?> getColumnClass(int column) {
			return column == 0 ? Boolean.class : Object.class;
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return column == 0 && columns.get(row).canBeTicked;
		}

		@Override
		public Object getValueAt(int row, int column) {
			Column c = columns.get(row);
			switch (column) {
			case 0:
				return isTicked(c);
			case 1:
				return c.name;
			case 2:
				return statesText(c);
			case 3:
				return sharesText(c);
			default:
				return c.worth == null ? "" : c.worth;
			}
		}

		@Override
		public void setValueAt(Object value, int row, int column) {
			choices.put(columns.get(row).name, (Boolean) value);
			fireTableCellUpdated(row, column);
			changed.run();
		}
	}

	/** The text cells: the name in bold, the states with a square each, the bar of their shares, the warning sign. */
	private final class Cells extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;
		private Column column;
		private int at;

		@Override
		public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focus, int row,
				int col) {
			super.getTableCellRendererComponent(in, value, selected, focus, row, col);
			column = columns.get(row);
			at = in.convertColumnIndexToModel(col);
			putClientProperty("html.disable", Boolean.TRUE);
			setFont(at == 1 ? in.getFont().deriveFont(Font.BOLD) : in.getFont());
			setIcon(at == 4 && column.worth != null ? new Sign() : null);
			setIconTextGap(UIScale.scale(8));
			setToolTipText(value.toString().isEmpty() ? null : at == 2 || at == 3 ? sharesText(column) : value.toString());
			getAccessibleContext().setAccessibleName(value.toString());
			if (at == 2 || at == 3) {
				setText(""); // painted
			}
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			CanvasPalette p = CanvasPalette.current();
			int x = UIScale.scale(4), box = UIScale.scale(9), middle = getHeight() / 2;
			if (at == 2) {
				java.awt.FontMetrics metrics = g.getFontMetrics(getFont());
				int baseline = middle + (metrics.getAscent() - metrics.getDescent()) / 2;
				for (int s = 0; s < Math.min(STATES_NAMED, column.states.size()); s++) {
					g.setColor(s == column.common ? p.accent() : p.mutedText());
					g.fillRect(x, middle - box / 2, box, box);
					x += box + UIScale.scale(4);
					g.setColor(getForeground());
					g.setFont(getFont());
					g.drawString(column.states.get(s), x, baseline);
					x += metrics.stringWidth(column.states.get(s)) + UIScale.scale(12);
				}
				if (column.states.size() > STATES_NAMED) {
					g.drawString(MessageFormat.format(words.getString("andMore"), column.states.size() - STATES_NAMED), x,
							baseline);
				}
			} else if (at == 3 && column.total > 0) {
				int wide = getWidth() - UIScale.scale(16), gap = UIScale.scale(2), height = UIScale.scale(7);
				long before = 0;
				for (int s = 0; s < column.cases.length; s++) {
					int from = x + (int) (wide * before / column.total);
					before += column.cases[s];
					int to = x + (int) (wide * before / column.total);
					g.setColor(s == column.common ? p.accent() : p.mutedText());
					g.fillRect(from, middle - height / 2, Math.max(1, to - from - gap), height);
				}
			}
		}
	}
}
