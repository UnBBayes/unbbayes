package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

import java.awt.AWTKeyStroke;
import java.awt.Cursor;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningDataException;
import unbbayes.learning.api.LearningDataReader;
import unbbayes.learning.api.LearningRequest;

/**
 * Step 1 of <i>Learn a network</i> (#3134): the first rows of the data file, and how it was read. A change there reads the
 * file again. An error stays on the page, with its line and reason.
 */
public class DataStep implements LearningStep {

	/** How many rows the table shows. */
	static final int ROWS_SHOWN = 100;
	/** How many columns with gaps the panel names. */
	private static final int GAPS_SHOWN = 5;
	private static final int PANEL_WIDTH = 280, WIDEST_COLUMN = 240;
	/** The width of wrapped text in the panel; Swing draws an HTML pixel as 1.3. */
	private static final int HTML_WIDTH = 160;

	private static final char[] SEPARATORS = { ',', ';', '\t', ' ' };

	/** What was changed, which says what is looked for again. */
	private enum Change {
		/** The separator or the names: the column that counts is looked for again. */
		SHAPE,
		/** The missing codes, or the column that counts. */
		OTHER,
		/** The box was ticked: the column that counts is looked for. */
		TICKED
	}

	private final ResourceBundle words;
	private final File file;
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
	private final JLabel fileName = new JLabel(), fileCounts = new JLabel() {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			// when they don't fit, the counts are left out rather than cut; the line below the table has the rows
			if (getWidth() >= getPreferredSize().width) {
				super.paintComponent(g);
			}
		}
	}, shown = new JLabel();
	private final JButton another = new JButton();
	private final JComboBox<String> separator = new JComboBox<String>();
	private final JCheckBox names = new JCheckBox();
	private final JTextField missing = new JTextField(10);
	private final JCheckBox counts = new JCheckBox();
	private final JComboBox<String> countColumn = new JComboBox<String>();
	private final JLabel gaps = new JLabel();
	private final LearnStep.Warning error = new LearnStep.Warning();
	private final Rows rows = new Rows();
	private final JTable table = new JTable(rows);
	private final JScrollPane tableScroll = new JScrollPane(table);

	private LearningData data;
	/** Every column of the file in its order, the one that counts too. */
	private List<String> columns = new ArrayList<String>();
	/** Why nothing was read. */
	private String problem;
	/** Why the last change couldn't be used, while the table stays as it was. */
	private String refused;
	private boolean changedByPerson;
	/** The settings at the last reading, to tell a change from a control that was only used. */
	private String settingsRead = "";
	private Runnable changed = () -> {
	};
	/** True while the controls are set from what was read, so that doesn't read the file again. */
	private boolean showing;
	private boolean classifier;

	public DataStep(ResourceBundle words, File file, Runnable chooseAnother) {
		this.words = words;
		this.file = file;
		build(chooseAnother);
		read(LearningData.from(file), Change.SHAPE);
	}

	/** A classifier has no recommended method and no check of its arcs, so the note about them is left out. */
	public void forClassifier() {
		classifier = true;
		String text = gapsText();
		if (text != null) {
			gaps.setText(text);
		}
	}

	private void build(Runnable chooseAnother) {
		for (String key : new String[] { "comma", "semicolon", "tab", "blanks" }) {
			separator.addItem(words.getString(key));
		}
		separator.setName("separator");
		names.setName("firstRowHasNames");
		names.setText(words.getString("firstRowHasNames"));
		names.setSelected(true);
		missing.setName("missingCodes");
		counts.setName("countsRows");
		counts.setText("<html><div style='width:" + UIScale.scale(HTML_WIDTH) + "px'>" + words.getString("countsRows") + "</div></html>");
		countColumn.setName("countColumn");
		countColumn.getAccessibleContext().setAccessibleName(words.getString("countsRows"));
		gaps.setName("gaps");
		error.setName("dataError");
		error.title.setVisible(false);
		title.setText(words.getString("yourData"));
		title.setName("dataTitle");
		subtitle.setName("dataSubtitle");
		another.setName("chooseAnother");
		another.setText(words.getString("chooseOther"));
		another.addActionListener(e -> chooseAnother.run());
		fileName.setText(file.getName());
		shown.setName("rowsShown");
		setUpTable();

		JPanel heading = column();
		add(heading, title);
		add(heading, subtitle);
		add(heading, error);

		JPanel fileLine = new JPanel(new BorderLayout(UIScale.scale(8), 0));
		fileLine.setOpaque(false);
		fileLine.add(fileName, BorderLayout.WEST);
		fileLine.add(fileCounts, BorderLayout.CENTER);
		fileLine.add(another, BorderLayout.EAST);

		CardBox card = new CardBox(new BorderLayout(0, UIScale.scale(8)));
		card.add(fileLine, BorderLayout.NORTH);
		card.add(tableScroll, BorderLayout.CENTER);
		card.add(shown, BorderLayout.SOUTH);

		JPanel how = column();
		JLabel howTitle = new JLabel(words.getString("howRead"));
		howTitle.putClientProperty("FlatLaf.styleClass", "h4");
		add(how, howTitle);
		add(how, labelled("separatorLabel", separator, null));
		add(how, names);
		add(how, labelled("missingLabel", missing, "missingHint"));
		add(how, counts);
		countColumn.setMaximumSize(new Dimension(Integer.MAX_VALUE, countColumn.getPreferredSize().height));
		add(how, countColumn);
		add(how, gaps);
		CardBox howCard = new CardBox(new BorderLayout());
		howCard.add(how, BorderLayout.NORTH);
		JScrollPane side = new JScrollPane(new Fitted(howCard), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		side.setBorder(null);
		side.setOpaque(false);
		side.getViewport().setOpaque(false);
		side.getVerticalScrollBar().setUnitIncrement(UIScale.scale(16));
		side.setPreferredSize(new Dimension(UIScale.scale(PANEL_WIDTH), 0));

		panel.setOpaque(false);
		panel.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(20), UIScale.scale(12),
				UIScale.scale(20)));
		panel.add(heading, BorderLayout.NORTH);
		panel.add(card, BorderLayout.CENTER);
		panel.add(side, BorderLayout.EAST);

		separator.addActionListener(e -> readAgain(Change.SHAPE));
		names.addActionListener(e -> readAgain(Change.SHAPE));
		missing.addActionListener(e -> readAgain(Change.OTHER));
		missing.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				readAgain(Change.OTHER);
			}
		});
		counts.addActionListener(e -> readAgain(counts.isSelected() ? Change.TICKED : Change.OTHER));
		countColumn.addActionListener(e -> readAgain(Change.OTHER));
		style();
	}

	private void setUpTable() {
		table.setName("dataRows");
		table.getAccessibleContext().setAccessibleName(words.getString("yourData"));
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table.setDefaultRenderer(Object.class, new Cells());
		table.getTableHeader().setReorderingAllowed(false);
		tabLeaves(table);
	}

	/** Tab leaves the table; the arrow keys move in it. */
	static void tabLeaves(JTable table) {
		table.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS,
				Collections.singleton(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, 0)));
		table.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, Collections
				.singleton(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, java.awt.event.InputEvent.SHIFT_DOWN_MASK)));
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setOpaque(false);
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		return column;
	}

	private static void add(JPanel column, JComponent part) {
		part.setAlignmentX(Component.LEFT_ALIGNMENT);
		column.add(part);
		column.add(javax.swing.Box.createVerticalStrut(UIScale.scale(8)));
	}

	private JPanel labelled(String key, JComponent field, String hintKey) {
		JPanel row = new JPanel(new BorderLayout(0, UIScale.scale(2)));
		row.setOpaque(false);
		JLabel label = new JLabel("<html><div style='width:" + UIScale.scale(HTML_WIDTH) + "px'>" + words.getString(key) + "</div></html>");
		label.setLabelFor(field);
		field.getAccessibleContext().setAccessibleName(words.getString(key));
		row.add(label, BorderLayout.NORTH);
		row.add(field, BorderLayout.CENTER);
		if (hintKey != null) {
			LearnStep.Text hint = new LearnStep.Text();
			hint.setText(words.getString(hintKey));
			field.getAccessibleContext().setAccessibleDescription(words.getString(hintKey));
			row.add(hint, BorderLayout.SOUTH);
		}
		return row;
	}

	/** Reads the file as a settings file that was opened says. */
	public void use(LearningDataReader reader) {
		showing = true; // the controls follow the reader, and read nothing by themselves
		names.setSelected(reader.hasNamesInFirstRow());
		missing.setText(String.join(", ", reader.getMissing()));
		counts.setSelected(reader.getCountColumn().isPresent());
		showing = false;
		data = null;
		read(reader, Change.OTHER);
		changed.run();
	}

	private void readAgain(Change change) {
		if (showing || settings().equals(settingsRead)) {
			return;
		}
		changedByPerson = true;
		LearningDataReader reader = LearningData.from(file).separator(SEPARATORS[Math.max(0, separator.getSelectedIndex())])
				.firstRowHasNames(names.isSelected());
		String codes = missing.getText().trim();
		if (!codes.isEmpty()) {
			reader = reader.missing(codes.split("\\s*,\\s*"));
		}
		if (change == Change.OTHER && counts.isSelected() && countColumn.getSelectedItem() != null) {
			reader = reader.countColumn((String) countColumn.getSelectedItem());
		}
		LearningDataReader chosen = reader;
		waiting(component(), () -> read(chosen, change));
		changed.run();
	}

	/** Runs what reads a file, which takes a second or more for a large one, with the wait cursor over its window. */
	public static void waiting(Component on, Runnable work) {
		Window window = on instanceof Window ? (Window) on : SwingUtilities.getWindowAncestor(on);
		if (window != null) {
			window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		}
		try {
			work.run();
		} finally {
			if (window != null) {
				window.setCursor(null);
			}
		}
	}

	/** Reads the file, and finds the column that counts rows when the change asks for it. */
	private void read(LearningDataReader reader, Change change) {
		refused = null;
		try {
			LearningData plain = reader.countColumn(null).read();
			LearningData read = plain;
			Optional<String> count = reader.getCountColumn();
			if (change == Change.SHAPE) {
				count = plain.getSuggestedCountColumn();
				counts.setSelected(count.isPresent());
			} else if (change == Change.TICKED) {
				count = Optional.of(lastOfWholeNumbers(plain));
			}
			columns = plain.getNames();
			problem = null;
			if (count.isPresent()) {
				reader = reader.countColumn(count.get());
				data = data == null ? plain : data; // what stays in the table if the column is refused
				read = reader.read();
			}
			data = read;
		} catch (LearningDataException e) {
			String why = reason(e);
			if (e.getKind() == LearningDataException.Kind.NOT_A_COUNT && data != null) {
				refused = why;
			} else {
				data = null;
				problem = why;
			}
		} catch (IOException e) {
			data = null;
			problem = MessageFormat.format(words.getString("cannotRead"), file.getName());
		}
		show(reader);
	}

	/** @return the last column that has only whole numbers, or the last column, whose error says why it can't count */
	private static String lastOfWholeNumbers(LearningData data) {
		List<String> names = data.getNames();
		for (int i = names.size() - 1; i >= 0; i--) {
			String name = names.get(i);
			if (data.getMissingCount(name) == 0 && !data.getStates(name).isEmpty()
					&& data.getStates(name).stream().allMatch(state -> state.matches("\\d{1,18}"))) {
				return name;
			}
		}
		return names.get(names.size() - 1);
	}

	private String reason(LearningDataException e) {
		return MessageFormat.format(words.getString("error." + e.getKind().name()), e.getLine(), e.getFound(),
				e.getExpected(), e.getText());
	}

	private void show(LearningDataReader reader) {
		showing = true;
		try {
			char used = data != null && refused == null ? data.getSeparator().orElse(',') : separatorOf(reader);
			for (int i = 0; i < SEPARATORS.length; i++) {
				if (SEPARATORS[i] == used) {
					separator.setSelectedIndex(i);
				}
			}
			Optional<String> chosen = reader.getCountColumn();
			if (data != null) {
				countColumn.removeAllItems();
				for (String name : columns) {
					countColumn.addItem(name);
				}
				countColumn.setSelectedItem(chosen.orElse(columns.get(columns.size() - 1)));
			}
			countColumn.setVisible(counts.isSelected());
			String message = problem != null ? problem : refused;
			error.text.setText(message);
			error.setVisible(message != null);
			error.getAccessibleContext().setAccessibleName(message);
			tableScroll.setVisible(data != null);
			shown.setVisible(data != null);
			gaps.setText(gapsText());
			gaps.setVisible(gaps.getText() != null && !gaps.getText().isEmpty());
			rows.fireTableStructureChanged();
			fitColumns();
			describe();
			settingsRead = settings();
		} finally {
			showing = false;
		}
	}

	/** @return what the file was separated by, also when nothing could be read from it */
	private char separatorOf(LearningDataReader reader) {
		try {
			return reader.findSeparator();
		} catch (IOException e) {
			return SEPARATORS[Math.max(0, separator.getSelectedIndex())];
		}
	}

	private String settings() {
		return separator.getSelectedIndex() + "|" + names.isSelected() + "|" + missing.getText().trim() + "|"
				+ counts.isSelected() + "|" + countColumn.getSelectedItem();
	}

	/** Says what was read: under the title, at the file's name and below the table. */
	private void describe() {
		String line = "checkColumns";
		boolean warn = false;
		if (data != null && data.getNames().size() == 1) {
			line = "oneColumn";
			warn = true;
		} else if (data != null && missingValues() > 0) {
			line = "checkMissing";
		}
		subtitle.setText(data == null ? "" : words.getString(line));
		subtitle.putClientProperty("warn", warn);
		if (data == null) {
			fileCounts.setText("");
		} else {
			fileCounts.setText(MessageFormat.format(words.getString("fileCounts"), data.getRowCount(),
					data.getNames().size() + (data.hasCounts() ? 1 : 0)));
			int visible = Math.min(data.getRowCount(), ROWS_SHOWN);
			if (data.hasCounts()) {
				shown.setText(MessageFormat.format(words.getString("shownCounted"), data.getRowCount(), data.getCaseCount()));
			} else if (visible < data.getRowCount()) {
				shown.setText(MessageFormat.format(words.getString("shownSome"), visible, data.getRowCount()));
			} else {
				shown.setText(MessageFormat.format(words.getString("shownAll"), visible));
			}
		}
		style();
		panel.revalidate();
		panel.repaint();
	}

	private long missingValues() {
		long total = 0;
		for (String name : data.getNames()) {
			total += data.getMissingCount(name);
		}
		return total;
	}

	private void style() {
		if (subtitle == null || error == null) {
			return; // not while the panel is being made
		}
		CanvasPalette p = CanvasPalette.current();
		Font base = UIManager.getFont("Label.font");
		if (base != null) {
			title.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 6f));
			fileName.setFont(base.deriveFont(Font.BOLD));
		}
		title.setForeground(p.text());
		subtitle.setForeground(Boolean.TRUE.equals(subtitle.getClientProperty("warn")) ? p.warning() : p.mutedText());
		fileCounts.setForeground(p.mutedText());
		shown.setForeground(p.mutedText());
		error.text.setForeground(p.text());
	}

	/** Each column as wide as its name and the values shown, up to 240 px. */
	private void fitColumns() {
		for (int c = 0; c < table.getColumnCount(); c++) {
			TableColumn column = table.getColumnModel().getColumn(c);
			DefaultTableCellRenderer header = new DefaultTableCellRenderer();
			header.setFont(table.getFont().deriveFont(Font.BOLD));
			header.setText(table.getColumnName(c));
			int width = header.getPreferredSize().width;
			for (int r = 0; r < table.getRowCount(); r++) {
				width = Math.max(width, table.prepareRenderer(table.getCellRenderer(r, c), r, c).getPreferredSize().width);
			}
			column.setPreferredWidth(Math.min(width + UIScale.scale(16), UIScale.scale(WIDEST_COLUMN)));
			column.setHeaderRenderer((in, value, selected, focus, row, col) -> {
				DefaultTableCellRenderer cell = new DefaultTableCellRenderer();
				cell.getTableCellRendererComponent(in, value, false, false, row, col);
				cell.setFont(in.getFont().deriveFont(Font.BOLD));
				cell.setBorder(UIManager.getBorder("TableHeader.cellBorder"));
				cell.setOpaque(true);
				cell.setBackground(UIManager.getColor("TableHeader.background"));
				cell.setForeground(UIManager.getColor("TableHeader.foreground"));
				cell.setToolTipText(String.valueOf(value));
				return cell;
			});
		}
	}

	/** @return the five columns with the most gaps, or null when none has any */
	private String gapsText() {
		if (data == null) {
			return null;
		}
		List<String> with = new ArrayList<String>();
		for (String name : data.getNames()) {
			if (data.getMissingCount(name) > 0) {
				with.add(name);
			}
		}
		if (with.isEmpty()) {
			return null;
		}
		with.sort((a, b) -> data.getMissingCount(b) - data.getMissingCount(a));
		StringBuilder text = new StringBuilder("<html><div style='width:").append(UIScale.scale(HTML_WIDTH)).append("px'><b>")
				.append(words.getString("gaps")).append("</b>");
		for (String name : with.subList(0, Math.min(GAPS_SHOWN, with.size()))) {
			text.append("<br>").append(MessageFormat.format(words.getString("gapsColumn"), escape(name), data.getMissingCount(name)));
		}
		if (with.size() > GAPS_SHOWN) {
			text.append("<br>").append(MessageFormat.format(words.getString("andMore"), with.size() - GAPS_SHOWN));
		}
		if (!classifier) {
			text.append("<br><br>").append(words.getString("gapsNote"));
		}
		return text.append("</div></html>").toString();
	}

	private static String escape(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;");
	}

	/** @return what was read, or null after an error */
	public LearningData data() {
		return data;
	}

	/** @return a new request for the data as read now, or null while there is a {@link #problem()} */
	public LearningRequest.Builder request() {
		return data == null || refused != null ? null : LearningRequest.of(data);
	}

	@Override
	public String name() {
		return words.getString("dataStep");
	}

	@Override
	public JComponent component() {
		return panel;
	}

	@Override
	public String line() {
		if (data == null) {
			return words.getString("notRead");
		}
		return MessageFormat.format(words.getString("dataLine"), data.getCaseCount(), data.getNames().size());
	}

	@Override
	public String status() {
		if (data == null) {
			return null;
		}
		if (data.getNames().size() == 1) {
			return words.getString("oneColumn");
		}
		long gapsCount = missingValues();
		if (gapsCount == 0) {
			return MessageFormat.format(words.getString("nothingToFix"), data.getCaseCount(), data.getNames().size());
		}
		int with = 0;
		for (String name : data.getNames()) {
			with += data.getMissingCount(name) > 0 ? 1 : 0;
		}
		return MessageFormat.format(words.getString("statusMissing"), gapsCount, with);
	}

	@Override
	public boolean hasChanges() {
		return changedByPerson;
	}

	@Override
	public void kept() {
		keptChange |= changedByPerson;
		changedByPerson = false;
	}

	@Override
	public void lost() {
		changedByPerson |= keptChange;
		keptChange = false;
	}

	/** Whether an opened network holds a change of the person's. */
	private boolean keptChange;

	@Override
	public String problem() {
		return problem != null ? problem : refused;
	}

	@Override
	public void onChange(Runnable listener) {
		changed = listener;
	}

	/** As wide as the panel, so that only its height scrolls. */
	static final class Fitted extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Fitted(JComponent content) {
			super(new BorderLayout());
			setOpaque(false);
			add(content, BorderLayout.NORTH);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(16);
		}

		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/** A card, drawn as the ones of the step <i>Learn</i>. */
	private static final class CardBox extends JPanel {
		private static final long serialVersionUID = 1L;

		CardBox(BorderLayout layout) {
			super(layout);
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(16), UIScale.scale(12),
					UIScale.scale(16)));
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette p = CanvasPalette.current();
			LearnStep.paintBox(this, g, p.nodeFill(), p.divider());
		}
	}

	/** The first rows of what was read. */
	private final class Rows extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		private List<String> names() {
			return data == null ? new ArrayList<String>() : data.getNames();
		}

		@Override
		public int getRowCount() {
			return data == null ? 0 : Math.min(data.getRowCount(), ROWS_SHOWN);
		}

		@Override
		public int getColumnCount() {
			return names().size();
		}

		@Override
		public String getColumnName(int column) {
			return names().get(column);
		}

		@Override
		public Object getValueAt(int row, int column) {
			return data.getValue(row, names().get(column)).orElse(null);
		}
	}

	/** Marks a missing value. */
	private final class Cells extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focus, int row,
				int column) {
			super.getTableCellRendererComponent(in, value == null ? words.getString("missingCell") : value, selected,
					focus, row, column);
			setFont(value == null ? in.getFont().deriveFont(Font.ITALIC) : in.getFont());
			if (!selected) {
				setBackground(value == null ? CanvasPalette.current().warningFill() : in.getBackground());
			}
			int width = in.getColumnModel().getColumn(column).getWidth();
			setToolTipText(value != null && in.getFontMetrics(getFont()).stringWidth(value.toString()) > width
					? value.toString()
					: null);
			return this;
		}
	}
}
