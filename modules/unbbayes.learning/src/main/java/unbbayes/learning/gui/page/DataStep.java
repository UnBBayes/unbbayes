package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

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

	private static final char[] SEPARATORS = { ',', ';', '\t', ' ' };

	private final ResourceBundle words;
	private final File file;
	private final JPanel panel = new JPanel(new BorderLayout(UIScale.scale(12), 0)) {
		private static final long serialVersionUID = 1L;

		@Override
		public void updateUI() {
			super.updateUI();
			colourError(); // the theme changed
		}
	};
	private final JComboBox<String> separator = new JComboBox<String>();
	private final JCheckBox names = new JCheckBox();
	private final JTextField missing = new JTextField(10);
	private final JCheckBox counts = new JCheckBox();
	private final JComboBox<String> countColumn = new JComboBox<String>();
	private final JLabel gaps = new JLabel();
	private final JLabel error = new JLabel();
	private final Rows rows = new Rows();
	private final JTable table = new JTable(rows);

	private LearningData data;
	private String problem;
	private Runnable changed = () -> {
	};
	/** True while the controls are set from what was read, so that doesn't read the file again. */
	private boolean showing;

	public DataStep(ResourceBundle words, File file) {
		this.words = words;
		this.file = file;
		for (String key : new String[] { "comma", "semicolon", "tab", "blanks" }) {
			separator.addItem(words.getString(key));
		}
		separator.setName("separator");
		names.setName("firstRowHasNames");
		names.setText(words.getString("firstRowHasNames"));
		names.setSelected(true);
		missing.setName("missingCodes");
		counts.setName("countsRows");
		counts.setText(words.getString("countsRows"));
		countColumn.setName("countColumn");
		countColumn.getAccessibleContext().setAccessibleName(words.getString("countsRows"));
		gaps.setName("gaps");
		error.setName("dataError");
		table.setName("dataRows");
		table.getAccessibleContext().setAccessibleName(words.getString("dataStep"));
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table.setDefaultRenderer(Object.class, new Cells());
		table.getTableHeader().setReorderingAllowed(false);

		JPanel how = new JPanel();
		how.setLayout(new BoxLayout(how, BoxLayout.Y_AXIS));
		how.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), 0, UIScale.scale(8), UIScale.scale(8)));
		JLabel title = new JLabel(words.getString("howRead"));
		title.putClientProperty("FlatLaf.styleClass", "h4");
		add(how, title);
		add(how, labelled("separatorLabel", separator));
		add(how, names);
		add(how, labelled("missingLabel", missing));
		add(how, counts);
		countColumn.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, countColumn.getPreferredSize().height));
		add(how, countColumn);
		add(how, gaps);

		panel.setOpaque(false);
		panel.add(error, BorderLayout.NORTH);
		panel.add(new JScrollPane(table), BorderLayout.CENTER);
		panel.add(how, BorderLayout.EAST);

		separator.addActionListener(e -> readAgain());
		names.addActionListener(e -> readAgain());
		missing.addActionListener(e -> readAgain());
		missing.addFocusListener(new java.awt.event.FocusAdapter() {
			@Override
			public void focusLost(java.awt.event.FocusEvent e) {
				if (!missing.getText().equals(missingRead)) {
					readAgain();
				}
			}
		});
		counts.addActionListener(e -> readAgain());
		countColumn.addActionListener(e -> readAgain());
		read(LearningData.from(file), true);
	}

	private String missingRead = "";

	private static void add(JPanel how, JComponent part) {
		part.setAlignmentX(Component.LEFT_ALIGNMENT);
		how.add(part);
		how.add(Box.createVerticalStrut(UIScale.scale(8)));
	}

	private JPanel labelled(String key, JComponent field) {
		JPanel row = new JPanel(new BorderLayout(0, UIScale.scale(2)));
		JLabel label = new JLabel(words.getString(key));
		label.setLabelFor(field);
		row.add(label, BorderLayout.NORTH);
		row.add(field, BorderLayout.CENTER);
		row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
		return row;
	}

	/** Reads the file as the controls say. */
	private void readAgain() {
		if (showing) {
			return;
		}
		LearningDataReader reader = LearningData.from(file).separator(SEPARATORS[Math.max(0, separator.getSelectedIndex())])
				.firstRowHasNames(names.isSelected());
		String codes = missing.getText().trim();
		if (!codes.isEmpty()) {
			reader = reader.missing(codes.split("\\s*,\\s*"));
		}
		if (counts.isSelected() && countColumn.getSelectedItem() != null) {
			reader = reader.countColumn((String) countColumn.getSelectedItem());
		}
		read(reader, false);
		changed.run();
	}

	private void read(LearningDataReader reader, boolean first) {
		missingRead = missing.getText();
		try {
			LearningData read = reader.read();
			// a last column named as counts are is taken to be one, the first time
			Optional<String> suggested = read.getSuggestedCountColumn();
			if (first && suggested.isPresent()) {
				reader = reader.countColumn(suggested.get());
				read = reader.read();
			}
			data = read;
			problem = null;
		} catch (LearningDataException e) {
			data = null;
			problem = reason(e);
		} catch (IOException e) {
			data = null;
			problem = MessageFormat.format(words.getString("cannotRead"), file.getName(), e.getClass().getSimpleName());
		}
		show(reader);
	}

	private String reason(LearningDataException e) {
		return MessageFormat.format(words.getString("error." + e.getKind().name()), e.getLine(), e.getFound(),
				e.getExpected(), e.getText());
	}

	private void show(LearningDataReader reader) {
		showing = true;
		try {
			char used = data != null ? data.getSeparator().orElse(',')
					: reader.getSeparator().orElse(SEPARATORS[Math.max(0, separator.getSelectedIndex())]);
			for (int i = 0; i < SEPARATORS.length; i++) {
				if (SEPARATORS[i] == used) {
					separator.setSelectedIndex(i);
				}
			}
			Optional<String> chosen = reader.getCountColumn();
			counts.setSelected(chosen.isPresent() || counts.isSelected());
			if (data != null) {
				countColumn.removeAllItems();
				// the column that counts isn't one of the variables, so it is added
				for (String name : data.getNames()) {
					countColumn.addItem(name);
				}
				if (chosen.isPresent()) {
					countColumn.addItem(chosen.get());
				}
				countColumn.setSelectedIndex(countColumn.getItemCount() - 1);
			}
			countColumn.setVisible(counts.isSelected());
			error.setText(problem);
			error.setVisible(problem != null);
			gaps.setText(gapsText());
			gaps.setVisible(gaps.getText() != null);
			rows.fireTableStructureChanged();
			colourError();
		} finally {
			showing = false;
		}
	}

	private void colourError() {
		if (error == null) {
			return; // not while the panel is being made
		}
		CanvasPalette p = CanvasPalette.current();
		error.setForeground(p.text());
		error.setOpaque(true);
		error.setBackground(p.warningFill());
		error.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), UIScale.scale(8), UIScale.scale(6),
				UIScale.scale(8)));
	}

	/** @return how many values are missing in each column that has gaps, or null when none has */
	private String gapsText() {
		if (data == null) {
			return null;
		}
		StringBuilder text = new StringBuilder();
		for (String name : data.getNames()) {
			int count = data.getMissingCount(name);
			if (count > 0) {
				text.append("<br>").append(MessageFormat.format(words.getString("gapsColumn"), escape(name), count));
			}
		}
		return text.length() == 0 ? null
				: "<html><div style='width:" + UIScale.scale(180) + "px'><b>" + words.getString("gaps") + "</b>" + text
						+ "<br><br>" + words.getString("gapsNote") + "</div></html>";
	}

	private static String escape(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;");
	}

	/** @return what was read, or null after an error */
	LearningData data() {
		return data;
	}

	/** @return a new request for the data as read now, or null after an error */
	public LearningRequest.Builder request() {
		return data == null ? null : LearningRequest.of(data);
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
	public String problem() {
		return problem;
	}

	@Override
	public void onChange(Runnable listener) {
		changed = listener;
	}

	/** The first rows of what was read. */
	private final class Rows extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		private List<String> columns() {
			return data == null ? new ArrayList<String>() : data.getNames();
		}

		@Override
		public int getRowCount() {
			return data == null ? 0 : Math.min(data.getRowCount(), ROWS_SHOWN);
		}

		@Override
		public int getColumnCount() {
			return columns().size();
		}

		@Override
		public String getColumnName(int column) {
			return columns().get(column);
		}

		@Override
		public Object getValueAt(int row, int column) {
			return data.getValue(row, columns().get(column)).orElse(null);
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
			return this;
		}
	}
}
