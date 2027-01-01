package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JRadioButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.ClueScores;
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
	/** A column of numbers with more different values than this starts unticked: each number would be a state. */
	static final int MOST_NUMBERS = 10;
	private static final int STATES_NAMED = 3, STATES_IN_PANEL = 12, PANEL_WIDTH = 280, STATES_IN_TOOLTIP = 30, NARROWEST_WITH_PANEL = 700, WIDEST_WORTH = 220, WIDEST_NAME = 140;

	/** One column of the file, as the table shows it. */
	private static final class Column {
		String name;
		List<String> states;
		/** Found once when the data are read, as this is asked for every cell that is drawn; for a classifier only. */
		boolean looksLikeScores;
		/** Whether it can be a clue read as a score; found once, as {@link #looksLikeScores} is. */
		boolean holdsScores;
		/** Whether every row that has a value has one of its own, as with an id or a name; found once too. */
		boolean isId;
		/** The lowest and highest of a column that looks like scores, as the file writes them. */
		String range;
		/** How many cases have each state; a missing value counts for none. */
		long[] cases;
		long total;
		/** The state with the most cases, and the one with the fewest. */
		int common, rarest;
		/** What the last column says, or null. */
		String worth;
		boolean tickedAtFirst = true, canBeTicked = true;
		/** What the panel says below the states, and what it says after that; null for neither. */
		String note, next;
		/** The texts of the states and of their shares, made when first needed. */
		String statesText, sharesText;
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
	/** The panel's sentence, under the table where the panel doesn't fit. */
	private final LearnStep.Text under = new LearnStep.Text();

	/** How the clues of a classifier may depend on each other, or that they are scores, which can't. */
	enum Clues {
		TREE, AS_DATA, SCORES
	}

	/** Step 2 of <i>Learn a classifier</i>, which asks what to predict; false for <i>Learn a network</i>. */
	private final boolean classifier;
	private final JComboBox<String> predict = new JComboBox<String>();
	private final JRadioButton tree = new JRadioButton(), asData = new JRadioButton();
	private final LearnStep.Text scoresSaid = new LearnStep.Text();
	private final JButton showThem = new JButton();
	private final JPanel badCells = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
	private final JLabel badCellsSaid = new JLabel();
	private ClueScores clueScores;
	private final ShapePicture picture = new ShapePicture();
	private final LearnStep.Text shapeSaid = new LearnStep.Text();
	private JPanel shape;
	private final JPanel kinds = new JPanel(new GridBagLayout());
	/** What the person chose to predict, or null for the last column that can be. */
	private String chosen;
	/** The answer of {@link #predicted()} until the data or the choice change; it is asked for every column. */
	private String answer;
	private boolean answered;
	private boolean scores, filling;
	/** Whether only clues that are scores can be learned; until TAN and BAN are on the page. */
	/** Whether the file is one of scores, by itself: what the person ticks doesn't change it. */
	private boolean fileScores;
	private final LearnStep.Text notScores = new LearnStep.Text();

	public VariablesStep(ResourceBundle words, Supplier<LearningData> data, Supplier<LearningRequest.Builder> builder) {
		this(words, data, builder, false);
	}

	public VariablesStep(ResourceBundle words, Supplier<LearningData> data, Supplier<LearningRequest.Builder> builder,
			boolean classifier) {
		this.classifier = classifier;
		this.words = words;
		this.source = data;
		this.builder = builder;
		rows = new Rows();
		table = new JTable(rows); // after the words, which name its columns
		build();
		follow();
	}

	/** Names the ticked clues to untick, when others are scores; else says that none is. */
	private String notScoresSentence() {
		List<String> others = new ArrayList<String>();
		boolean any = false;
		for (Column column : columns) {
			if (!column.name.equals(predicted()) && isTicked(column)) {
				any |= column.looksLikeScores;
				if (!column.holdsScores) {
					others.add(column.name);
				}
			}
		}
		if (!any || others.isEmpty()) {
			return words.getString("notScoresText");
		}
		if (others.size() > 3) {
			String more = MessageFormat.format(words.getString("andMore"), others.size() - 3);
			others = new ArrayList<String>(others.subList(0, 3));
			others.add(more);
		}
		return MessageFormat.format(words.getString("untickNotScores"), String.join(", ", others));
	}

	/** @return whether the clues are scores, which can't depend on each other */
	boolean areScores() {
		return scores;
	}

	/** @return whether <i>As the data say</i> is what will be learned */
	boolean isAsData() {
		return !scores && !fileScores && asData.isSelected();
	}

	/** @return whether <i>Each on at most one other</i> is what will be learned */
	boolean isTree() {
		return !scores && !fileScores && tree.isSelected();
	}

	/** @return in how many rows what is predicted has no value */
	int rowsWithoutPredicted() {
		return predicted() == null ? 0 : source.get().getMissingCount(predicted());
	}

	private void build() {
		title.setText(words.getString(classifier ? "predictTitle" : "variablesTitle"));
		title.setName("variablesTitle");
		subtitle.setText(words.getString(classifier ? "predictHint" : "variablesHint"));
		link(all, "selectAll", true);
		link(none, "selectNone", false);

		table.setName("variableRows");
		table.getAccessibleContext().setAccessibleName(words.getString("variablesStep"));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(UIScale.scale(32));
		table.setShowVerticalLines(false);
		table.setDefaultRenderer(Object.class, new Cells());
		table.getColumnModel().getColumn(0).setCellRenderer(new Box());
		// the columns are named at the left, over their texts, and in full in a tooltip
		table.setTableHeader(new JTableHeader(table.getColumnModel()) {
			private static final long serialVersionUID = 1L;

			@Override
			public String getToolTipText(MouseEvent e) {
				int column = columnAtPoint(e.getPoint());
				return column <= 0 ? null : rows.getColumnName(table.convertColumnIndexToModel(column));
			}
		});
		table.getTableHeader().setReorderingAllowed(false);
		table.getColumnModel().getColumn(3).setHeaderValue(words.getString("share"));
		// wide enough for its name in a narrow window too
		table.getColumnModel().getColumn(3).setMinWidth(
				table.getTableHeader().getFontMetrics(table.getTableHeader().getFont()).stringWidth(words.getString("share"))
						+ UIScale.scale(16));
		int[] widths = { 36, 115, 225, 110, 200 };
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
				if (row >= 0 && columns.get(row).canBeTicked && !isPredicted(columns.get(row))) {
					rows.setValueAt(!isTicked(columns.get(row)), row, 0);
				}
			}
		});
		table.getSelectionModel().addListSelectionListener(e -> showSelected());

		JPanel heading = new JPanel(new java.awt.GridLayout(0, 1, 0, UIScale.scale(4)));
		heading.setOpaque(false);
		heading.add(title);
		heading.add(subtitle);
		if (classifier) {
			heading.add(predictRow());
		}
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
		JPanel middle = new JPanel(new BorderLayout(0, UIScale.scale(8)));
		middle.setOpaque(false);
		middle.add(new JScrollPane(table), BorderLayout.CENTER);
		under.setName("variableUnder");
		under.setVisible(false);
		JPanel below = new JPanel(new BorderLayout(0, UIScale.scale(8)));
		below.setOpaque(false);
		below.add(under, BorderLayout.NORTH);
		if (classifier) {
			below.add(kindsPanel(), BorderLayout.SOUTH);
			table.removeColumn(table.getColumnModel().getColumn(3)); // the shares give their room to "Used as"
		}
		middle.add(below, BorderLayout.SOUTH);
		panel.add(middle, BorderLayout.CENTER);
		JComponent right = classifier ? shapePanel() : sideScroll;
		panel.add(right, BorderLayout.EAST);
		// in a narrow window the table needs the room; the tooltips still have the shares
		panel.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				boolean wide = panel.getWidth() >= UIScale.scale(NARROWEST_WITH_PANEL)
						&& !(classifier && predicted() == null && !columns.isEmpty());
				if (wide != right.isVisible()) {
					right.setVisible(wide);
					showSelected();
					panel.revalidate();
				}
			}
		});
		// the keyboard starts in the table, where Space ticks the selected row
		table.addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && table.isShowing()) {
				SwingUtilities.invokeLater(table::requestFocusInWindow);
			}
		});
		style();
	}

	private JPanel predictRow() {
		JLabel question = new JLabel(words.getString("predictTitle"));
		question.setLabelFor(predict);
		predict.setName("predict");
		DefaultListCellRenderer names = new DefaultListCellRenderer();
		names.putClientProperty("html.disable", Boolean.TRUE); // a column's name comes from a file
		predict.setRenderer(names);
		predict.addActionListener(e -> {
			if (!filling && predict.getSelectedItem() != null) {
				chosen = (String) predict.getSelectedItem();
				answered = false;
				readKind();
				showSelected(); // the sentence under the table depends on whether the clues are scores
				rows.fireTableRowsUpdated(0, Math.max(0, columns.size() - 1));
				changed.run();
			}
		});
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		row.setOpaque(false);
		question.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(8)));
		row.add(question);
		row.add(predict);
		return row;
	}

	/** <i>The shape it will have</i>: an arc from what is predicted to each clue. */
	private JPanel shapePanel() {
		shape = new JPanel(new BorderLayout(0, UIScale.scale(4)));
		shape.setName("shape");
		shape.setOpaque(false);
		shape.setPreferredSize(new Dimension(UIScale.scale(PANEL_WIDTH - 20), 0)); // as wide as its picture
		JLabel heading = new JLabel(words.getString("shapeTitle"));
		heading.putClientProperty("FlatLaf.styleClass", "h4");
		picture.setName("shapePicture");
		picture.getAccessibleContext().setAccessibleName(words.getString("shapeTitle"));
		shape.add(heading, BorderLayout.NORTH);
		shape.add(picture, BorderLayout.CENTER);
		shape.add(shapeSaid, BorderLayout.SOUTH);
		rows.addTableModelListener(e -> drawShape());
		return shape;
	}

	private void drawShape() {
		readKind(); // a tick may change whether the clues are scores
		readBadCells();
		String predicted = predicted();
		// with nothing to predict there is no shape, and nothing to choose in
		boolean none = predicted == null && !columns.isEmpty();
		shape.setVisible(!none && roomForShape());
		predict.setEnabled(!none);
		all.setEnabled(!none);
		this.none.setEnabled(!none);
		shapeSaid.setName("shapeSaid");
		shapeSaid.setText(words.getString(scores ? "shapeScores" : "shapeText"));
		shapeSaid.setVisible(scores || !fileScores); // a file of scores has no arcs between the clues
		List<String> clues = new ArrayList<String>(predicted == null ? new ArrayList<String>() : getVariables());
		clues.remove(predicted);
		if (clues.size() > ShapePicture.MOST_CLUES) {
			int named = ShapePicture.MOST_CLUES - 1;
			String more = MessageFormat.format(words.getString("andMore"), clues.size() - named);
			clues = new ArrayList<String>(clues.subList(0, named));
			clues.add(more);
		}
		picture.show(predicted == null ? "" : predicted, clues);
	}

	private boolean roomForShape() {
		return panel.getWidth() == 0 || panel.getWidth() >= UIScale.scale(NARROWEST_WITH_PANEL);
	}

	private JPanel kindsPanel() {
		kinds.setOpaque(false);
		JLabel question = new JLabel(words.getString("cluesQuestion"));
		question.putClientProperty("FlatLaf.styleClass", "h4");
		GridBagConstraints row = new GridBagConstraints(); // each as high as it is
		row.gridwidth = GridBagConstraints.REMAINDER;
		row.fill = GridBagConstraints.HORIZONTAL;
		row.weightx = 1;
		row.insets = new Insets(0, 0, UIScale.scale(2), 0);
		kinds.add(question, row);
		ButtonGroup group = new ButtonGroup();
		for (JRadioButton kind : new JRadioButton[] { tree, asData }) {
			String key = kind == tree ? "tree" : "data";
			kind.setName(key);
			kind.setText(words.getString(key + "Title"));
			kind.setOpaque(false);
			kind.addActionListener(e -> {
				kinds.repaint();
				changed.run();
			});
			group.add(kind);
			kinds.add(new KindRow(kind, words.getString(key + "Text")), row);
		}
		tree.setSelected(true);
		scoresSaid.setName("scoresSaid");
		scoresSaid.setText(words.getString("scoresText"));
		JPanel both = new JPanel(new BorderLayout());
		both.setOpaque(false);
		notScores.setName("notScores");
		notScores.setVisible(false);
		JPanel said = new JPanel(new BorderLayout());
		said.setOpaque(false);
		said.add(scoresSaid, BorderLayout.NORTH);
		said.add(notScores, BorderLayout.SOUTH);
		both.add(said, BorderLayout.NORTH);
		both.add(badCellsRow(), BorderLayout.CENTER);
		both.add(kinds, BorderLayout.SOUTH);
		return both;
	}

	/** One of the two kinds, as a method in step Learn: its name, a line about it, and the fill when chosen. */
	private static final class KindRow extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JRadioButton button;
		private final LearnStep.Text about = new LearnStep.Text();

		KindRow(JRadioButton button, String text) {
			super(new BorderLayout());
			this.button = button;
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(8), UIScale.scale(6),
					UIScale.scale(8)));
			about.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(24), 0, 0));
			about.setText(text);
			button.getAccessibleContext().setAccessibleDescription(text);
			add(button, BorderLayout.NORTH);
			add(about, BorderLayout.CENTER);
			// not while painting: a new font each time would ask to be painted again, for ever
			button.addItemListener(e -> style());
			style();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (button != null) {
				style(); // the theme changed
			}
		}

		private void style() {
			button.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD));
			CanvasPalette palette = CanvasPalette.current();
			// on the fill of the chosen card in dark, the muted colour is hard to read
			about.setForeground(button.isSelected() && FlatLaf.isLafDark() ? palette.text() : palette.mutedText());
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (button.isSelected()) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(CanvasPalette.current().selectionFill());
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), UIScale.scale(12), UIScale.scale(12));
				g2.dispose();
			}
		}
	}

	/** Whether the clues are scores, which is asked of the file and not of the person. */
	private void readKind() {
		String predicted = predicted();
		fileScores = classifier && predicted != null && isFileOfScores(predicted);
		// only the clues that are, or as scores would be, ticked are judged; not an id or an empty column
		List<String> clues = new ArrayList<String>();
		for (Column column : columns) {
			if (predicted != null && !column.name.equals(predicted) && column.canBeTicked
					&& choices.getOrDefault(column.name, tickedAsScore(column))) {
				clues.add(column.name);
			}
		}
		// as ClueScores.areScores says, from what was found when the file was read: this runs at every tick
		boolean all = !clues.isEmpty(), between = false;
		for (Column column : columns) {
			if (clues.contains(column.name)) {
				all &= column.holdsScores;
				between |= column.looksLikeScores;
			}
		}
		scores = classifier && all && between;
		scoresSaid.setVisible(scores);
		kinds.setVisible(!scores && predicted != null && !fileScores);
		notScores.setVisible(fileScores && !scores && predicted != null && getVariables().size() > 1);
		notScores.setText(notScores.isVisible() ? notScoresSentence() : "");
	}

	/**
	 * @return the column to predict: the one chosen, or the last that <i>Learn a network</i> would tick at first,
	 *         as scores are not what is predicted; null if none can be, or for <i>Learn a network</i> */
	String predicted() {
		follow();
		if (!answered) {
			String last = null, likely = null, asked = null;
			for (Column column : columns) {
				if (classifier && column.states.size() > 1) {
					asked = column.name.equals(chosen) ? chosen : asked;
					last = column.name;
					likely = column.tickedAtFirst && !column.looksLikeScores ? column.name : likely;
				}
			}
			answer = asked != null ? asked : likely != null ? likely : last;
			answered = true;
		}
		return answer;
	}

	/** @return how the clues may depend on each other */
	Clues clues() {
		follow();
		return scores ? Clues.SCORES : asData.isSelected() ? Clues.AS_DATA : Clues.TREE;
	}

	/** <i>3 cells aren't numbers from 0 to 1 and will be left out</i>, with <b>Show them</b>. */
	private JPanel badCellsRow() {
		badCells.setName("badCells");
		badCells.setOpaque(false);
		badCells.setVisible(false);
		badCellsSaid.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(8)));
		JButton show = showThem;
		show.setText(words.getString("showThem"));
		show.setName("showThem");
		show.putClientProperty("JButton.buttonType", "borderless");
		show.setForeground(CanvasPalette.current().accent());
		show.addActionListener(
				e -> badCellsWindow().createDialog(panel, words.getString("badCellsTitle")).setVisible(true));
		badCells.add(badCellsSaid);
		badCells.add(show);
		return badCells;
	}

	/** Reads the ticked clues of a file of scores for cells that will be left out. */
	private void readBadCells() {
		String predicted = predicted();
		clueScores = scores && predicted != null ? ClueScores.of(shown, predicted, getVariables()) : null;
		long bad = clueScores == null ? 0 : clueScores.getBadCellCount();
		badCellsSaid.setText(bad == 0 ? ""
				: bad == 1 ? words.getString("badCell") : MessageFormat.format(words.getString("badCells"), bad));
		showThem.getAccessibleContext().setAccessibleDescription(badCellsSaid.getText());
		badCells.setVisible(bad > 0);
	}

	/** What <b>Show them</b> opens: how many cells, how the rows are counted, and the cells. */
	JOptionPane badCellsWindow() {
		LearnStep.Text said = new LearnStep.Text();
		said.setText(badCellsSaid.getText() + "\n" + words.getString("badCellsRows"));
		JTextArea list = new JTextArea(badCellLines(), 12, 40);
		list.setName("badCellsList");
		list.setEditable(false);
		list.getAccessibleContext().setAccessibleName(words.getString("badCellsTitle"));
		list.setCaretPosition(0);
		JPanel content = new JPanel(new BorderLayout(0, UIScale.scale(8)));
		content.add(said, BorderLayout.NORTH);
		content.add(new JScrollPane(list), BorderLayout.CENTER);
		String close = words.getString("reviewClose");
		return new JOptionPane(content, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
				new Object[] { close }, close);
	}

	/**
	 * @return the scores of the ticked clues, whose number of cells the page says: what is trained, so that what is left
	 *         out is what the page said; null if the clues aren't scores
	 */
	ClueScores clueScores() {
		return clueScores;
	}

	/** @return a line for each cell that will be left out, as far as they are kept */
	String badCellLines() {
		StringBuilder lines = new StringBuilder();
		if (clueScores == null) {
			return "";
		}
		for (ClueScores.Cell cell : clueScores.getBadCells()) {
			lines.append(MessageFormat.format(words.getString("badCellLine"), Integer.toString(cell.getRow() + 1),
					cell.getClue(), cell.getText().isEmpty() ? words.getString("missingCell") : cell.getText()))
					.append('\n');
		}
		long more = clueScores.getBadCellCount() - clueScores.getBadCells().size();
		if (more > 0) {
			lines.append(MessageFormat.format(words.getString("andMore"), more)).append('\n');
		}
		return lines.toString();
	}

	private boolean isPredicted(Column column) {
		return classifier && column.name.equals(predicted());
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
		answered = false;
		// another file without that column to predict: the choice is gone, and nothing to lose
		if (columns.stream().noneMatch(column -> column.states.size() > 1 && column.name.equals(chosen))) {
			chosen = null;
		}
		if (classifier) {
			filling = true;
			predict.removeAllItems();
			for (Column column : columns) {
				if (column.states.size() > 1) {
					predict.addItem(column.name);
				}
			}
			predict.setSelectedItem(predicted());
			filling = false;
			readKind();
		}
		rows.fireTableDataChanged();
		// what is worth knowing is read in full; the states make room, naming fewer
		FontMetrics metrics = table.getFontMetrics(table.getFont());
		FontMetrics bold = table.getFontMetrics(table.getFont().deriveFont(Font.BOLD));
		int widest = 0, longest = bold.stringWidth(words.getString("variable"));
		for (Column column : columns) {
			longest = Math.max(longest, bold.stringWidth(column.name));
			widest = column.worth == null ? widest : Math.max(widest, metrics.stringWidth(column.worth));
		}
		table.getColumnModel().getColumn(1).setMinWidth(Math.min(UIScale.scale(WIDEST_NAME), longest + UIScale.scale(12)));
		table.getColumnModel().getColumn(classifier ? 3 : 4).setMinWidth(Math.min(UIScale.scale(WIDEST_WORTH), widest + UIScale.scale(32)));
		if (classifier) {
			// the states get the room: a range or "and 29 more" is longer than "Clue"
			table.getColumnModel().getColumn(2).setPreferredWidth(UIScale.scale(3 * WIDEST_NAME));
		}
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
			read.add(column);
		}
		for (Column column : read) {
			column.cases = data.getStateCounts(column.name);
			for (long cases : column.cases) {
				column.total += cases;
			}
			for (int s = 1; s < column.cases.length; s++) {
				column.common = column.cases[s] > column.cases[column.common] ? s : column.common;
				column.rarest = column.cases[s] < column.cases[column.rarest] ? s : column.rarest;
			}
			judge(column, data.getCaseCount());
			column.holdsScores = classifier && ClueScores.holdsScores(data, column.name);
			column.isId = data.getStates(column.name).size() == data.getRowCount() - data.getMissingCount(column.name);
			column.looksLikeScores = column.holdsScores && ClueScores.isScoreColumn(data, column.name);
			column.range = column.looksLikeScores ? range(column.states) : null;
		}
		return read;
	}

	/** @return the lowest and the highest number from 0 to 1 among the states */
	private String range(List<String> states) {
		String lowest = null, highest = null;
		double low = 2, high = -1;
		for (String state : states) {
			double number;
			try {
				number = Float.parseFloat(state);
			} catch (NumberFormatException e) {
				continue; // a bad cell, which isn't a score
			}
			if (number >= 0 && number <= 1) {
				lowest = number < low ? state : lowest;
				low = Math.min(low, number);
				highest = number > high ? state : highest;
				high = Math.max(high, number);
			}
		}
		char decimal = DecimalFormatSymbols.getInstance().getDecimalSeparator(); // as the shares are written
		return MessageFormat.format(words.getString("range"), String.valueOf(lowest).replace('.', decimal),
				String.valueOf(highest).replace('.', decimal));
	}

	/** The one thing worth knowing about a column, the first that applies. */
	private void judge(Column column, long cases) {
		int states = column.states.size();
		if (states == 0) {
			column.worth = words.getString("noValues");
			column.note = words.getString("noValuesNote");
			column.tickedAtFirst = false;
			column.canBeTicked = false;
		} else if (states == 1) {
			column.worth = words.getString("oneState");
			column.note = words.getString("oneStateNote");
			column.tickedAtFirst = false;
		} else if (states > MOST_NUMBERS && column.states.stream().allMatch(s -> s.matches("-?\\d+([._]\\d+)?"))) {
			column.worth = MessageFormat.format(words.getString("manyNumbers"), states);
			column.note = MessageFormat.format(words.getString("manyNumbersNote"), states);
			column.tickedAtFirst = false;
		} else if (states > MOST_NUMBERS && states == column.total) { // cases, not lines: a file may count them
			column.worth = words.getString("allDifferent");
			column.note = words.getString("allDifferentNote");
			column.tickedAtFirst = false;
		} else if (column.cases[column.rarest] < RARE) {
			column.worth = MessageFormat.format(words.getString("onlyRows"), column.cases[column.rarest],
					column.states.get(column.rarest));
			if (classifier) { // the advice is about arcs that can be missed and added, which a classifier has not
				return;
			}
			column.note = MessageFormat.format(words.getString(column.total < cases ? "rareStateWithGaps" : "rareState"),
					column.cases[column.rarest], column.total, column.states.get(column.rarest));
			column.next = words.getString("addInNext");
		}
	}

	/** The columns that were ticked when a network was opened; null until then. */
	private Set<String> keptTicks;
	/** What a classifier was to predict, and how its clues could depend, at that time. */
	private String keptPredicted;
	private boolean keptAsData;

	private boolean isTicked(Column column) {
		Boolean choice = choices.get(column.name);
		return isPredicted(column) || column.canBeTicked && (choice == null ? tickedAtFirst(column) : choice);
	}

	/** Scores are all different numbers, which in a network would leave a column out. */
	private boolean tickedAtFirst(Column column) {
		// in a file of scores it depends on the file alone: a tick never unticks another box
		return fileScores ? column.canBeTicked && tickedAsScore(column) : column.tickedAtFirst;
	}

	/**
	 * Whether a column is shown with its range rather than its states. In a file of scores it is the
	 * column's own, so that a tick doesn't change what is said of the others.
	 */
	private boolean readAsScores(Column column) {
		return fileScores ? column.looksLikeScores : scores;
	}

	/**
	 * Most of its clues are scores, leaving ids out of the count: a column of states among them doesn't make it a
	 * file of states.
	 */
	private boolean isFileOfScores(String predicted) {
		int numbers = 0, others = 0;
		boolean between = false;
		for (Column column : columns) {
			if (!column.name.equals(predicted) && column.canBeTicked) {
				between |= column.looksLikeScores;
				if (column.holdsScores) {
					numbers++;
				} else if (!column.isId) {
					others++;
				}
			}
		}
		return between && numbers > others;
	}

	private static boolean tickedAsScore(Column column) {
		return column.looksLikeScores || column.tickedAtFirst;
	}

	/** Ticks these columns and no others, as a settings file that was opened says. */
	public void choose(List<String> variables) {
		follow();
		for (Column column : columns) {
			choices.put(column.name, variables.contains(column.name));
		}
		rows.fireTableDataChanged();
		showSelected();
		changed.run();
	}

	/** @return the names of the columns whose box is ticked */
	public List<String> getVariables() {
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
		if ((classifier || ticked == 0) && problem() != null) {
			return problem();
		}
		if (classifier) {
			return MessageFormat.format(words.getString("cluesStatus"), ticked - 1);
		}
		return MessageFormat.format(words.getString("willBeLearned"), ticked, columns.size());
	}

	@Override
	public String problem() {
		if (classifier && !columns.isEmpty() && predicted() == null) {
			return words.getString("nonePredictable");
		}
		if (fileScores && predicted() != null && !scores && getVariables().size() > 1) {
			return notScoresSentence();
		}
		if (getVariables().size() > (classifier && predicted() != null ? 1 : 0)) {
			return null;
		}
		if (classifier && predicted() != null) {
			return words.getString("tickClue");
		}
		boolean any = columns.isEmpty() || columns.stream().anyMatch(column -> column.canBeTicked);
		return words.getString(any ? "tickOne" : "noneCanBeLearned");
	}

	@Override
	public void kept() {
		follow();
		keptTicks = columns.stream().filter(this::isTicked).map(column -> column.name).collect(Collectors.toSet());
		keptPredicted = predicted();
		keptAsData = asData.isSelected();
	}

	@Override
	public void lost() {
		keptTicks = null;
	}

	@Override
	public boolean hasChanges() {
		follow();
		for (Column column : columns) {
			boolean kept = keptTicks == null ? column.canBeTicked && tickedAtFirst(column) : keptTicks.contains(column.name);
			if (!isPredicted(column) && isTicked(column) != kept) {
				return true;
			}
		}
		// choosing what to predict and how the clues depend is work too
		if (!classifier) {
			return false;
		}
		return keptTicks == null ? chosen != null || asData.isSelected()
				: !Objects.equals(predicted(), keptPredicted) || asData.isSelected() != keptAsData;
	}

	@Override
	public void onChange(Runnable listener) {
		changed = listener;
	}

	/** @return the share as a percentage with one digit, never 0 or 100 unless it is exactly so */
	static String share(long cases, long total) {
		return share(percent(), cases, total);
	}

	private static NumberFormat percent() {
		NumberFormat percent = NumberFormat.getPercentInstance();
		percent.setMinimumFractionDigits(1);
		percent.setMaximumFractionDigits(1);
		return percent;
	}

	private static String share(NumberFormat percent, long cases, long total) {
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

	/** @return every state with its share, up to a number that a tooltip can show */
	private String sharesText(Column column) {
		if (column.sharesText == null) {
			NumberFormat percent = percent();
			StringBuilder text = new StringBuilder();
			for (int s = 0; s < Math.min(STATES_IN_TOOLTIP, column.states.size()); s++) {
				text.append(s == 0 ? "" : ", ").append(column.states.get(s)).append(' ')
						.append(share(percent, column.cases[s], column.total));
			}
			if (column.states.size() > STATES_IN_TOOLTIP) {
				text.append(' ').append(
						MessageFormat.format(words.getString("andMore"), column.states.size() - STATES_IN_TOOLTIP));
			}
			column.sharesText = text.toString();
		}
		return column.sharesText;
	}

	/** Fills the panel at the right with the selected column. */
	private void showSelected() {
		side.removeAll();
		int row = table.getSelectedRow();
		boolean wide = panel.getWidth() == 0 || panel.getWidth() >= UIScale.scale(NARROWEST_WITH_PANEL);
		side.setVisible(row >= 0 && row < columns.size());
		if (side.isVisible()) {
			Column column = columns.get(row);
			Font base = UIManager.getFont("Label.font");
			JLabel name = new JLabel(column.name);
			name.putClientProperty("html.disable", Boolean.TRUE);
			name.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 2f));
			side.add(name);
			// with more states than the panel lists, the sentence below them would be out of view
			boolean above = column.states.size() > STATES_IN_PANEL;
			if (above) {
				addSentence(column);
			}
			for (int s = 0; s < Math.min(STATES_IN_PANEL, column.states.size()); s++) {
				side.add(new StateLine(column, s));
			}
			if (column.states.size() > STATES_IN_PANEL) {
				side.add(new JLabel(MessageFormat.format(words.getString("andMore"), column.states.size() - STATES_IN_PANEL)));
			}
			if (!above) {
				addSentence(column);
			}
		}
		Column selected = row >= 0 && row < columns.size() ? columns.get(row) : null;
		String said = selected == null || readAsScores(selected) ? null
				: selected.note != null ? selected.note + (selected.next == null ? "" : " " + selected.next)
						: classifier ? selected.worth : null;
		under.setText(said == null ? "" : said);
		under.setVisible((classifier || !wide) && said != null);
		under.getParent().setVisible(classifier || under.isVisible()); // or its gap stays above it
		side.revalidate();
		side.repaint();
	}

	/** The column's sentence in the panel, and what to do about it. */
	private void addSentence(Column column) {
		if (column.note != null && !readAsScores(column)) { // what is said of a column is said of states
			LearnStep.Text note = new LearnStep.Text();
			note.setName("variableNote");
			note.setText(column.note);
			side.add(note);
		}
		if (column.next != null && !readAsScores(column)) {
			LearnStep.Text next = new LearnStep.Text();
			next.setText(column.next);
			next.setForeground(CanvasPalette.current().mutedText());
			side.add(next);
		}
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
		showThem.setForeground(p.accent());
		// pale, so that the most common state's square and bar stay visible on the selected row
		Color back = UIManager.getColor("Table.background"), fill = p.selectionFill();
		if (back != null) {
			int a = fill.getAlpha();
			table.setSelectionBackground(new Color((fill.getRed() * a + back.getRed() * (255 - a)) / 255,
					(fill.getGreen() * a + back.getGreen() * (255 - a)) / 255,
					(fill.getBlue() * a + back.getBlue() * (255 - a)) / 255));
			table.setSelectionForeground(p.text());
		}
		TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
		if (header instanceof DefaultTableCellRenderer) {
			((DefaultTableCellRenderer) header).setHorizontalAlignment(SwingConstants.LEFT);
		}
		showSelected();
	}

	/**
	 * @return how many of the states, up to three, fit in {@code room} pixels together with the words for the others; 0
	 *         when not even the first one does
	 */
	int statesThatFit(List<String> states, FontMetrics metrics, int room) {
		for (int named = Math.min(STATES_NAMED, states.size()); named > 0; named--) {
			int width = 0;
			for (int s = 0; s < named; s++) {
				width += UIScale.scale(13) + metrics.stringWidth(states.get(s)) + (s == 0 ? 0 : UIScale.scale(12));
			}
			if (states.size() > named) {
				width += UIScale.scale(12)
						+ metrics.stringWidth(MessageFormat.format(words.getString("andMore"), states.size() - named));
			}
			if (width <= room) {
				return named;
			}
		}
		return 0;
	}

	/**
	 * The parts of the bar of shares, as {@code {from, width, 1 for the most common state}}, painted in this order. Up to
	 * three states narrower than {@code least} are widened to it, and the widest one gives up that width. With more than
	 * three, every state goes from its true start to its true end, with no spaces; the most common one keeps a pixel.
	 */
	static List<int[]> bar(long[] cases, int common, long total, int wide, int gap, int least) {
		List<int[]> parts = new ArrayList<int[]>();
		// with more states than could all be wide enough, there is no need to count the narrow ones
		boolean many = cases.length > wide / (least + gap) + 3;
		double[] widths = many ? null : new double[cases.length];
		if (!many) {
			int narrow = 0, widest = 0;
			double added = 0;
			for (int s = 0; s < cases.length; s++) {
				widths[s] = (double) wide * cases[s] / total;
				widest = widths[s] > widths[widest] ? s : widest;
			}
			for (int s = 0; s < cases.length; s++) {
				if (widths[s] - gap < least) {
					narrow++;
					added += least + gap - widths[s];
					widths[s] = least + gap;
				}
			}
			many = narrow > 3;
			widths[widest] -= added;
		}
		if (many) {
			long before = 0;
			for (int s = 0; s < common; s++) {
				before += cases[s];
			}
			int from = (int) Math.round((double) wide * before / total);
			int width = Math.max(1, (int) Math.round((double) wide * (before + cases[common]) / total) - from);
			parts.add(new int[] { 0, wide, 0 });
			parts.add(new int[] { Math.min(from, wide - width), width, 1 });
			return parts;
		}
		double before = 0;
		for (int s = 0; s < cases.length; s++) {
			int from = (int) Math.round(before);
			before += widths[s];
			parts.add(new int[] { from, Math.max(1, (int) Math.round(before) - from - gap), s == common ? 1 : 0 });
		}
		return parts;
	}

	/** @return {@code text}, or as much of it as fits in {@code room} pixels, ending in an ellipsis */
	private static String cut(String text, FontMetrics metrics, int room) {
		if (metrics.stringWidth(text) <= room) {
			return text;
		}
		int end = text.length();
		while (end > 0 && metrics.stringWidth(text.substring(0, end) + "\u2026") > room) {
			end--;
		}
		return text.substring(0, end) + "\u2026";
	}

	/** The box of a column, off where the column can't be ticked, with the reason. */
	private final class Box extends JCheckBox implements TableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focus, int row,
				int col) {
			Column column = columns.get(row);
			setSelected(Boolean.TRUE.equals(value));
			boolean locked = isPredicted(column);
			setEnabled(column.canBeTicked && !locked);
			// a greyed box with a dash, as the theme's own disabled box looks much like an empty one
			Icon icon = column.canBeTicked ? null : new Off();
			setIcon(icon);
			setDisabledIcon(icon);
			setHorizontalAlignment(SwingConstants.CENTER);
			setOpaque(true);
			setBackground(selected ? in.getSelectionBackground() : in.getBackground());
			String why = locked ? words.getString("keepPredicted") : column.canBeTicked ? null : column.note;
			setToolTipText(why);
			getAccessibleContext().setAccessibleName(column.name);
			getAccessibleContext().setAccessibleDescription(why);
			return this;
		}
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

	/** A box that can't be ticked. */
	private static final class Off implements Icon {
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			CanvasPalette p = CanvasPalette.current();
			int size = getIconWidth(), arc = UIScale.scale(4);
			g.setColor(p.divider());
			g.fillRoundRect(x, y, size, size, arc, arc);
			g.setColor(p.mutedText());
			g.fillRect(x + size / 4, y + size / 2 - 1, size - 2 * (size / 4), UIScale.scale(2));
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(14);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(14);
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
			if (classifier && column == 4) {
				return words.getString("usedAs");
			}
			return column == 0 ? ""
					: words.getString(new String[] { "variable", "states", "shareOfRows", "worthKnowing" }[column - 1]);
		}

		@Override
		public Class<?> getColumnClass(int column) {
			return column == 0 ? Boolean.class : Object.class;
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return column == 0 && columns.get(row).canBeTicked && !isPredicted(columns.get(row));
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
				if (classifier && isTicked(c)) {
					return words.getString(isPredicted(c) ? "toPredict" : "clue");
				}
				return c.worth == null || readAsScores(c) ? "" : c.worth;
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
			boolean strong = at == 1 || classifier && at == 4 && isPredicted(column); // its name, and "To predict"
			setFont(strong ? in.getFont().deriveFont(Font.BOLD) : in.getFont());
			boolean warned = at == 4 && column.worth != null && !readAsScores(column);
			boolean ranged = at == 2 && readAsScores(column) && !isPredicted(column) && column.range != null;
			setIcon(warned ? new Sign() : null);
			setIconTextGap(UIScale.scale(8));
			// beside "Clue" the sign stands for what is worth knowing, which the tooltip then says
			String said = warned && classifier && isTicked(column) ? value + ". " + column.worth : value.toString();
			setToolTipText(said.isEmpty() ? null : ranged ? column.range : at == 2 || at == 3 ? sharesText(column) : said);
			getAccessibleContext().setAccessibleName(ranged ? column.range : said);
			if (ranged) {
				setText(column.range);
			} else if (at == 2 || at == 3) {
				setText(""); // painted
			}
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			CanvasPalette p = CanvasPalette.current();
			int x = UIScale.scale(4), box = UIScale.scale(9), middle = getHeight() / 2;
			if (at == 2 && getText().isEmpty()) {
				FontMetrics metrics = g.getFontMetrics(getFont());
				int baseline = middle + (metrics.getAscent() - metrics.getDescent()) / 2;
				int room = getWidth() - UIScale.scale(8);
				int fit = statesThatFit(column.states, metrics, room), named = Math.max(fit, 1);
				String more = column.states.size() > named
						? MessageFormat.format(words.getString("andMore"), column.states.size() - named)
						: "";
				g.setFont(getFont());
				for (int s = 0; s < Math.min(named, column.states.size()); s++) {
					g.setColor(s == column.common ? p.accent() : p.mutedText());
					g.fillRect(x, middle - box / 2, box, box);
					x += box + UIScale.scale(4);
					String state = column.states.get(s);
					if (fit == 0) {
						state = cut(state, metrics, room - x - metrics.stringWidth(more) - UIScale.scale(12));
					}
					g.setColor(getForeground());
					g.drawString(state, x, baseline);
					x += metrics.stringWidth(state) + UIScale.scale(12);
				}
				g.setColor(getForeground());
				g.drawString(more, x, baseline);
			} else if (at == 3 && column.total > 0) {
				int wide = getWidth() - UIScale.scale(16), gap = UIScale.scale(2), height = UIScale.scale(7);
				for (int[] part : bar(column.cases, column.common, column.total, wide, gap, UIScale.scale(3))) {
					g.setColor(part[2] != 0 ? p.accent() : p.mutedText());
					g.fillRect(x + part[0], middle - height / 2, part[1], height);
				}
			}
		}
	}
}
