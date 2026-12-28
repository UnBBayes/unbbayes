package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EventObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.ChangeEvent;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.TableColumnModelEvent;
import javax.swing.event.TableColumnModelListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Mistake;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.actions.CaseTable;
import unbbayes.actions.LineCurves;
import unbbayes.actions.LineCurves.Curve;
import unbbayes.draw.CanvasPalette;
import unbbayes.gui.table.CptTableStyle;
import unbbayes.gui.util.Shortcuts;
import unbbayes.util.Debug;

/**
 * All cases of a number in a table, in a window of its own (issue #2804, docs/design/numeric-nodes.md): a row for each combination
 * of the states above, with its shape, its two numbers or formulas and its curve. It is another view of the same lines. A change in
 * the selected rows gives other lines, and its owner is told of them, as {@link DistributionPanel} does. The lists at the top show
 * a part of the cases; more than {@link #PAGE} come in pages. It knows no network.
 */
class CasesWindow extends JInternalFrame {

	private static final long serialVersionUID = 1L;

	/** So many cases are on one page. */
	static final int PAGE = 200;
	private static final int WIDTH = 1000;
	private static final int HEIGHT = 620;
	private static final int ROW = 30;
	private static final int POINTS = 120;

	/** Hears what the user does. */
	interface Listener {
		/** @param field what was typed in, or null for a shape or a paste */
		void changed(CaseLines lines, Field field);

		void undo();

		void redo();

		/** The user wants the lines, and not the table. */
		void join();

		/** The window of the network comes to the front. */
		void toNetwork();

		void pasteRefused(String message);
	}

	private final transient Supplier<String> owner;
	private final transient Listener listener;
	private final JLabel title = new JLabel();
	private final JLabel state = new JLabel();
	private final JButton goThere = new JButton(DistributionPanel.word("statusShow"));
	private final JButton correct = new JButton();
	private final JLabel noTable = new JLabel();
	private final JTextArea hint = new JTextArea();
	private final JLabel page = new JLabel();
	private final JPanel pages = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(4), 0));
	private final JButton before = pageButton("casesBefore", "\u2039", "casesPrevious", -1);
	private final JButton after = pageButton("casesAfter", "\u203a", "casesNext", 1);
	private final CardLayout cards = new CardLayout();
	private final JPanel content = new JPanel(cards);
	private final Model model = new Model();
	private final Cases table = new Cases();
	private final Filters filters = new Filters();
	/** what is shown, or null if there is no table now */
	private transient CaseTable cases;
	/** the lines that the network uses, which are others while something is wrong */
	private transient CaseTable used;
	private transient LineCurves curves;
	private transient Map<Integer, Curve> curveOf = Collections.emptyMap();
	private transient Map<Integer, List<Mistake>> mistakes = Collections.emptyMap();
	/** what is wrong first, or null */
	private transient Mistake mistake;
	/** why the network doesn't take the lines, or null */
	private transient String refusal;
	/** the cases that the lists let through */
	private int[] shown = new int[0];
	private int first;

	/** @param owner gives the name of the node, which can change */
	CasesWindow(Supplier<String> owner, Listener listener) {
		super("", true, true, true, false);
		this.owner = owner;
		this.listener = listener;
		setName("casesWindow");
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		addInternalFrameListener(new InternalFrameAdapter() {
			@Override
			public void internalFrameClosing(InternalFrameEvent e) {
				commit(); // the user closes it: what is typed counts
			}
		});
		title.setName("casesTitle");
		title.putClientProperty("FlatLaf.style", "font: bold +2");
		state.setName("casesState");
		noTable.setName("casesNone");
		noTable.setHorizontalAlignment(JLabel.CENTER);
		hint.setName("casesHint");
		hint.setEditable(false);
		hint.setFocusable(false);
		hint.setOpaque(false);
		hint.setLineWrap(true);
		hint.setWrapStyleWord(true);
		hint.setBorder(null);
		hint.setFont(state.getFont());
		hint.addComponentListener(new ComponentAdapter() {
			private int width;

			@Override
			public void componentResized(ComponentEvent e) {
				if (hint.getWidth() != width) { // it may need another line now
					width = hint.getWidth();
					hint.revalidate();
				}
			}
		});
		page.setName("casesPage");
		JButton join = new JButton(DistributionPanel.word("casesJoin"));
		join.setName("casesJoin");
		join.addActionListener(e -> {
			commit();
			listener.join();
		});
		int space = UIScale.scale(12);
		JPanel names = new Wrapping(space);
		names.add(title);
		names.add(state);
		names.add(goThere);
		names.add(correct);
		goThere.setName("casesGoThere");
		goThere.addActionListener(e -> goToMistake());
		correct.setName("casesCorrect");
		correct.addActionListener(e -> correct());
		JPanel top = new JPanel(new BorderLayout());
		top.add(names, BorderLayout.CENTER);
		JPanel end = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, UIScale.scale(4)));
		end.add(join);
		top.add(end, BorderLayout.LINE_END);
		top.setBorder(BorderFactory.createEmptyBorder(space / 6, 0, space / 6, space));
		pages.add(before);
		pages.add(page);
		pages.add(after);
		JPanel bottom = new JPanel(new BorderLayout(space, 0));
		bottom.add(hint, BorderLayout.CENTER);
		bottom.add(pages, BorderLayout.LINE_END);
		bottom.setBorder(BorderFactory.createEmptyBorder(space / 2, space, space / 2, space));
		JPanel all = new JPanel(new BorderLayout());
		JScrollPane scroll = new JScrollPane(table);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		table.configureEnclosingScrollPane();
		all.add(scroll, BorderLayout.CENTER);
		all.add(bottom, BorderLayout.PAGE_END);
		content.add(all, "table");
		content.add(noTable, "none");
		add(top, BorderLayout.PAGE_START);
		add(content, BorderLayout.CENTER);
	}

	/** A row that goes on in the next one where the window is narrow, so that no button is cut off. */
	private static final class Wrapping extends JPanel {
		private static final long serialVersionUID = 1L;

		private int width;

		Wrapping(int space) {
			super(new FlowLayout(FlowLayout.LEADING, space, UIScale.scale(4)));
			addComponentListener(new ComponentAdapter() {
				@Override
				public void componentResized(ComponentEvent e) {
					if (getWidth() != width) { // it may need another row now
						width = getWidth();
						revalidate();
					}
				}
			});
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			if (getWidth() == 0 || size.width <= getWidth()) {
				return size;
			}
			FlowLayout flow = (FlowLayout) getLayout();
			int x = flow.getHgap();
			int row = 0;
			int height = flow.getVgap();
			for (Component each : getComponents()) {
				if (each.isVisible()) {
					Dimension one = each.getPreferredSize();
					if (x > flow.getHgap() && x + one.width + flow.getHgap() > getWidth()) {
						height += row + flow.getVgap();
						x = flow.getHgap();
						row = 0;
					}
					x += one.width + flow.getHgap();
					row = Math.max(row, one.height);
				}
			}
			return new Dimension(getWidth(), height + row + flow.getVgap());
		}
	}

	private JButton pageButton(String name, String sign, String key, int by) {
		JButton button = new JButton(sign);
		button.setName(name);
		button.setToolTipText(DistributionPanel.word(key));
		button.getAccessibleContext().setAccessibleName(DistributionPanel.word(key));
		button.addActionListener(e -> {
			commit();
			first += by * PAGE;
			showRows();
		});
		return button;
	}

	/** Gives the window a size that fits its rows and the desktop. */
	void place(Dimension desktop) {
		int edge = UIScale.scale(24);
		int height = UIScale.scale(200) + model.getRowCount() * table.getRowHeight();
		setBounds(Math.min(edge, desktop.width / 10), Math.min(edge, desktop.height / 10),
				Math.max(UIScale.scale(300), Math.min(UIScale.scale(WIDTH), desktop.width - 2 * edge)),
				Math.max(UIScale.scale(200), Math.min(Math.min(UIScale.scale(HEIGHT), height), desktop.height - 2 * edge)));
	}

	/**
	 * Shows these lines.
	 * @param lines what the user sees of the node
	 * @param network the lines that the network has
	 * @param found their curves, or null
	 * @param refusal why the network doesn't take these lines although nothing in them is wrong, or null
	 * @param file the name of the network, for the title
	 */
	void show(CaseLines lines, CaseLines network, LineCurves found, String refusal, String file) {
		CaseTable old = cases;
		cases = CaseTable.of(lines);
		used = CaseTable.of(network);
		curves = found == null ? null : found.everyLine();
		curveOf = new HashMap<Integer, Curve>();
		if (curves != null) {
			curves.getCurves().forEach(each -> curveOf.put(each.getLine(), each));
		}
		List<Mistake> all = lines.getMistakes();
		mistakes = new HashMap<Integer, List<Mistake>>();
		all.forEach(each -> mistakes.computeIfAbsent(each.getLine(), line -> new ArrayList<Mistake>()).add(each));
		setTitle(owner.get() + " [" + file + "]");
		title.setText(GraphPane.text("casesTitle", owner.get()));
		table.getAccessibleContext().setAccessibleName(title.getText());
		mistake = all.isEmpty() ? null : all.get(0);
		this.refusal = refusal;
		cards.show(content, cases == null ? "none" : "table");
		if (cases == null) {
			noTable.setText(whyNot(lines));
			table.cancel(); // no hidden rows stay without their cases
			shown = new int[0];
			first = 0;
			filters.build();
			model.fireTableStructureChanged();
			showState();
			return;
		}
		if (old == null || !signature(old).equals(signature(cases))) {
			table.cancel();
			first = 0;
			filters.build();
			model.fireTableStructureChanged();
			table.fitColumns();
			showRows();
		} else {
			table.nameColumns();
			model.fireTableRowsUpdated(0, Math.max(0, model.getRowCount() - 1)); // keeps the selection
			showState();
		}
	}

	/** The sentence beside the title and the one at the bottom, with the buttons that help with a mistake. */
	private void showState() {
		String wrong = mistake == null ? refusal : DistributionPanel.text(mistake);
		state.setForeground(wrong == null ? null : CanvasPalette.current().warning());
		state.setText(wrong != null ? "! " + wrong : cases == null ? "" : shown.length < cases.getCaseCount()
				? GraphPane.text("casesPart", shown.length, cases.getCaseCount()) : GraphPane.text("casesCount", cases.getCaseCount()));
		String use = cases == null || mistake == null ? null : mistake.getUse();
		correct.setVisible(use != null);
		correct.setText(use == null ? "" : GraphPane.text("distributionUse", use));
		int there = caseOfMistake();
		boolean onPage = false;
		for (int row = 0; row < model.getRowCount() && there >= 0; row++) {
			onPage |= cases.getLine(shown[first + row]) == mistake.getLine();
		}
		goThere.setVisible(there >= 0 && !onPage);
		if (cases == null) {
			return;
		}
		CaseLines lines = cases.getLines();
		String names = mistake == null ? null : DistributionPanel.aboutNames(lines, owner.get(), mistake);
		String unit = lines.getText(Field.UNIT).isEmpty() ? "" : "\u00a0" + lines.getText(Field.UNIT); // on one line with its number
		hint.setText(names != null ? names : wrong != null ? DistributionPanel.word("distributionUnused")
				: DistributionPanel.word("casesHint") + (curves == null ? "" : " "
						+ GraphPane.text("casesCurves", lines.write(curves.getLow()), lines.write(curves.getHigh()) + unit)));
	}

	/** @return the first case that has the mistake; -1 if there is none, as with a mistake in the scale */
	private int caseOfMistake() {
		for (int i = 0; cases != null && mistake != null && i < cases.getCaseCount(); i++) {
			if (cases.getLine(i) == mistake.getLine() && columnOf(mistake.getField()) >= 0) {
				return i;
			}
		}
		return -1;
	}

	/** Puts in what the button says, unless what was typed last has corrected it. */
	private void correct() {
		commit();
		if (cases != null && mistake != null && mistake.getCorrected() != null) {
			listener.changed(cases.getLines().with(mistake.getLine(), mistake.getField(), mistake.getCorrected()), mistake.getField());
		}
	}

	/** Brings the cell with the mistake into view, whatever the lists hide. */
	private void goToMistake() {
		commit();
		int which = caseOfMistake();
		if (which < 0) {
			return; // what was typed last has corrected it
		}
		filters.showAll();
		first = which / PAGE * PAGE;
		showRows();
		int column = columnOf(mistake.getField());
		table.setRowSelectionInterval(which - first, which - first);
		table.setColumnSelectionInterval(column, column);
		table.scrollRectToVisible(table.getCellRect(which - first, column, true));
		table.requestFocusInWindow();
	}

	/** Applies what is typed, and brings the window of the network to the front. */
	void toNetwork() {
		commit();
		listener.toNetwork();
	}

	/** @return why these lines have no table, for the user; null if they have one */
	static String whyNot(CaseLines lines) {
		CaseTable.Obstacle why = CaseTable.obstacle(lines);
		if (why == null) {
			return null;
		}
		switch (why) {
		case CONDITION_ON_NUMBER:
			return DistributionPanel.word("casesOnNumber");
		case TOO_MANY:
			return GraphPane.text("casesTooMany", CaseTable.MOST_CASES);
		default:
			return DistributionPanel.word(lines.getMistakes().isEmpty() ? "casesNoLines" : "distributionAsNeedsRight");
		}
	}

	/** Two tables with the same one have the same columns and rows. */
	private static List<Object> signature(CaseTable table) {
		List<Object> all = new ArrayList<Object>();
		for (Parent each : table.getParents()) {
			all.add(each.getName());
			all.add(each.getStates());
		}
		return all;
	}

	/** Applies what is typed in a cell. */
	void commit() {
		if (table.isEditing() && !table.getCellEditor().stopCellEditing()) {
			table.cancel();
		}
	}

	/** Text in a cell goes away with the window: its number may be gone. {@link #commit()} comes before where it counts. */
	@Override
	public void dispose() {
		table.cancel();
		super.dispose();
	}

	/** Finds the cases that the lists let through, and shows their page. */
	private void showRows() {
		int[] some = new int[cases.getCaseCount()];
		int count = 0;
		for (int i = 0; i < some.length; i++) {
			if (filters.lets(i)) {
				some[count++] = i;
			}
		}
		shown = Arrays.copyOf(some, count);
		first = Math.max(0, Math.min(first, (count - 1) / PAGE * PAGE));
		pages.setVisible(count > PAGE);
		NumberFormat format = NumberFormat.getInstance();
		page.setText(GraphPane.text("casesPage", format.format(first + 1), format.format(first + model.getRowCount()), format.format(count)));
		before.setEnabled(first > 0);
		after.setEnabled(first + PAGE < count);
		model.fireTableDataChanged();
		table.scrollRectToVisible(new Rectangle());
		showState();
	}

	private int parents() {
		return cases == null ? 0 : cases.getParents().size();
	}

	/** @return the text of a cell, as it is copied; the last column has a picture and no text */
	private String cell(int row, int column) {
		int which = shown[first + row];
		int line = cases.getLine(which);
		CaseLines lines = cases.getLines();
		switch (column - parents()) {
		case 0:
			return nameOf(lines.getShape(line));
		case 1:
			return lines.getText(line, Field.FIRST);
		case 2:
			return lines.getText(line, Field.SECOND);
		default:
			return column < parents() ? cases.getState(which, column) : "";
		}
	}

	private static String nameOf(Shape shape) {
		return DistributionPanel.word(shape == Shape.UNIFORM ? "shapeUniform" : "shapeNormal");
	}

	private Field fieldOf(int column) {
		return column == parents() + 1 ? Field.FIRST : column == parents() + 2 ? Field.SECOND : null;
	}

	/** @return the column of a field, or -1 */
	private int columnOf(Field field) {
		return field == Field.FIRST ? parents() + 1 : field == Field.SECOND ? parents() + 2 : -1;
	}

	private boolean isInput(int column) {
		return column >= parents() && column < parents() + 3;
	}

	/** The rows are the cases of the page. */
	private final class Model extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return Math.max(0, Math.min(PAGE, shown.length - first));
		}

		@Override
		public int getColumnCount() {
			return cases == null ? 0 : parents() + 4;
		}

		@Override
		public String getColumnName(int column) {
			CaseLines lines = cases.getLines();
			boolean normal = false;
			boolean uniform = false;
			for (int i = 0; i < lines.getLineCount(); i++) {
				normal |= lines.getShape(i) == Shape.NORMAL;
				uniform |= lines.getShape(i) == Shape.UNIFORM;
			}
			Field field = fieldOf(column);
			if (field != null) {
				return normal && uniform ? DistributionPanel.header(field, true) + " / " + DistributionPanel.header(field, false)
						: DistributionPanel.header(field, normal);
			}
			return column < parents() ? cases.getParents().get(column).getName()
					: column == parents() ? DistributionPanel.word("distributionShape")
							: curves == null || curves.getValues().isEmpty() ? DistributionPanel.word("casesCurve")
									: GraphPane.text("casesWhen", DistributionPanel.values(used.getLines(), curves.getValues()));
		}

		@Override
		public Object getValueAt(int row, int column) {
			return cell(row, column);
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return isInput(column);
		}
	}

	private final class Cases extends JTable {
		private static final long serialVersionUID = 1L;

		private final JComboBox<String> shapes = new JComboBox<String>();
		private final JTextField typed = new JTextField();
		private final DefaultCellEditor chooser = new DefaultCellEditor(shapes);
		private final DefaultCellEditor writer = new DefaultCellEditor(typed);
		/** whether the user chose or typed something in the open cell, and didn't only look at it */
		private boolean touched;

		Cases() {
			super(model);
			setName("cases");
			setCellSelectionEnabled(true);
			setAutoResizeMode(AUTO_RESIZE_LAST_COLUMN);
			getTableHeader().setReorderingAllowed(false);
			setShowGrid(false);
			setIntercellSpacing(new Dimension(0, 0));
			setRowHeight(UIScale.scale(ROW));
			setSurrendersFocusOnKeystroke(true);
			setFillsViewportHeight(true);
			putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
			setDefaultRenderer(Object.class, new CellRenderer());
			typed.setName("caseText");
			shapes.setName("caseShape");
			writer.setClickCountToStart(2);
			shapes.addActionListener(e -> touched = true); // hears it before the editor does, which was added first
			typed.getDocument().addDocumentListener(new DocumentListener() {
				@Override
				public void insertUpdate(DocumentEvent e) {
					touched = true;
				}

				@Override
				public void removeUpdate(DocumentEvent e) {
					touched = true;
				}

				@Override
				public void changedUpdate(DocumentEvent e) {
					// looks only
				}
			});
			NamesList.offer(typed, (text, caret) -> cases == null || !isEditing() ? Collections.<CaseLines.Name>emptyList()
					: cases.getLines().getNames(Field.FIRST, text, caret));
			bind(KeyEvent.VK_C, 0, "copyCases", this::copy);
			bind(KeyEvent.VK_V, 0, "pasteCases", this::pasteFromClipboard);
			bind(KeyEvent.VK_Z, 0, "undoCases", this::undo);
			bind(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK, "redoCases", this::redo);
			getColumnModel().addColumnModelListener(new TableColumnModelListener() {
				@Override
				public void columnMarginChanged(ChangeEvent e) {
					if (filters != null) {
						filters.revalidate();
					}
				}

				@Override
				public void columnAdded(TableColumnModelEvent e) {
					columnMarginChanged(null);
				}

				@Override
				public void columnRemoved(TableColumnModelEvent e) {
					columnMarginChanged(null);
				}

				@Override
				public void columnMoved(TableColumnModelEvent e) {
					// they can't be moved
				}

				@Override
				public void columnSelectionChanged(ListSelectionEvent e) {
					// it changes no width
				}
			});
		}

		/** The Edit menu finds these keys here too, so its commands work on the table. */
		private void bind(int key, int modifiers, String name, Runnable action) {
			getInputMap().put(modifiers == 0 ? Shortcuts.menuKey(key) : Shortcuts.menuKey(key, modifiers), name);
			getActionMap().put(name, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					action.run();
				}
			});
		}

		/** The lists stand between the names of the columns and the first row, and stay there. */
		@Override
		protected void configureEnclosingScrollPane() {
			super.configureEnclosingScrollPane();
			Component scroll = getParent() == null ? null : getParent().getParent();
			if (scroll instanceof JScrollPane) {
				JPanel head = new JPanel(new BorderLayout());
				head.add(getTableHeader(), BorderLayout.CENTER);
				head.add(filters, BorderLayout.PAGE_END);
				((JScrollPane) scroll).setColumnHeaderView(head);
			}
		}

		/** The part below the last row looks as the rows do. */
		@Override
		public Color getBackground() {
			return CptTableStyle.cellBackground(CanvasPalette.current(), false, false, false, false, false);
		}

		/** Fills a wide window, and scrolls in a narrow one. */
		@Override
		public boolean getScrollableTracksViewportWidth() {
			return getParent() == null || getPreferredSize().width <= getParent().getWidth();
		}

		void fitColumns() {
			for (int i = 0; i < getColumnCount(); i++) {
				// what a narrow window needs; a wide one gives each column more, in the same proportions
				int wide = i < parents() ? 80 : i == parents() ? 95 : i == parents() + 1 ? 140 : i == parents() + 2 ? 80 : 170;
				if (i < parents()) {
					int names = getFontMetrics(getFont()).stringWidth(cases.getParents().get(i).getName());
					for (String each : cases.getParents().get(i).getStates()) {
						names = Math.max(names, getFontMetrics(getFont()).stringWidth(each));
					}
					wide = Math.max(wide, Math.min(300, UIScale.unscale(names) + 30));
				}
				getColumnModel().getColumn(i).setPreferredWidth(UIScale.scale(wide));
			}
		}

		void nameColumns() {
			for (int i = 0; i < getColumnCount(); i++) {
				getColumnModel().getColumn(i).setHeaderValue(model.getColumnName(i));
			}
			getTableHeader().repaint();
		}

		void cancel() {
			if (isEditing()) {
				getCellEditor().cancelCellEditing();
			}
		}

		/** A click on a state selects the row, and a click into selected rows keeps them, so that they can be changed together. */
		@Override
		public void changeSelection(int row, int column, boolean toggle, boolean extend) {
			AWTEvent now = EventQueue.getCurrentEvent();
			boolean mouse = now instanceof MouseEvent;
			if (mouse && !toggle && !extend && getSelectedRowCount() > 1 && isInput(column) && isCellSelected(row, column)) {
				return;
			}
			super.changeSelection(row, column, toggle, extend);
			if (mouse && column < parents()) {
				getColumnModel().getSelectionModel().setSelectionInterval(getColumnCount() - 2, 0);
				getColumnModel().getSelectionModel().addSelectionInterval(0, getColumnCount() - 2);
				getColumnModel().getSelectionModel().addSelectionInterval(parents() + 1, parents() + 1); // typing goes there
			}
		}

		/** Typing replaces the text of a cell; F2 or a double click changes it. A shortcut isn't typing. */
		@Override
		public boolean editCellAt(int row, int column, EventObject e) {
			boolean key = e instanceof KeyEvent;
			if (key) {
				char typedKey = ((KeyEvent) e).getKeyChar();
				if (((KeyEvent) e).isControlDown() || ((KeyEvent) e).isMetaDown() || typedKey == KeyEvent.CHAR_UNDEFINED
						|| typedKey < ' ' && typedKey != '\b') {
					return false;
				}
			}
			if (!super.editCellAt(row, column, e)) {
				return false;
			}
			touched = false; // until now the cell filled its editor
			if (key && getEditorComponent() == typed) {
				typed.setText("");
			}
			return true;
		}

		@Override
		public javax.swing.table.TableCellEditor getCellEditor(int row, int column) {
			if (column != parents()) {
				return writer;
			}
			shapes.removeAllItems();
			for (Shape each : Shape.values()) {
				if (each != Shape.NORMAL || !cases.getLines().isWhole()) { // it gives numbers with decimals
					shapes.addItem(nameOf(each));
				}
			}
			return chooser;
		}

		/** What is typed in one of several selected rows goes into all of them. */
		@Override
		public void setValueAt(Object value, int row, int column) {
			String text = value == null ? "" : value.toString().trim();
			if (!touched && text.equals(cell(row, column))) {
				return; // looked at, and left
			}
			touched = false;
			fill(isCellSelected(row, column) ? getSelectedRows() : new int[] { row }, column, text);
		}

		private void fill(int[] rows, int column, String text) {
			List<Integer> some = new ArrayList<Integer>();
			for (int row : rows) {
				some.add(shown[first + row]);
			}
			Field field = fieldOf(column);
			tell(field != null ? cases.with(some, field, text) : cases.withShape(some, shape(text)), field);
		}

		private void undo() {
			listener.undo();
		}

		private void redo() {
			listener.redo();
		}

		private void copy() {
			String text = copied();
			if (!text.isEmpty()) {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
			}
		}

		private void pasteFromClipboard() {
			try {
				Object text = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
				paste(text.toString());
			} catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
				Debug.println(CasesWindow.class, "The clipboard has no text now", e);
			}
		}
	}

	private void tell(CaseLines now, Field field) {
		if (now != cases.getLines()) {
			listener.changed(now, field);
		}
	}

	/** @return the shape with this name, or null */
	private Shape shape(String name) {
		for (Shape each : Shape.values()) {
			if (nameOf(each).equalsIgnoreCase(name) && (each != Shape.NORMAL || !cases.getLines().isWhole())) {
				return each;
			}
		}
		return null;
	}

	/** @return the selected cells as a spreadsheet reads them, without the pictures */
	String copied() {
		StringBuilder text = new StringBuilder();
		for (int row : table.getSelectedRows()) {
			List<String> cells = new ArrayList<String>();
			for (int column : table.getSelectedColumns()) {
				if (column < parents() + 3) {
					cells.add(cell(row, column));
				}
			}
			text.append(String.join("\t", cells)).append(cells.isEmpty() ? "" : "\n");
		}
		return text.toString();
	}

	/**
	 * Puts in cells from a spreadsheet, from the first selected one on, as one step; a single one goes into all selected cells.
	 * Everything has to fit, also the states, so that no number gets to another case.
	 */
	void paste(String text) {
		int[] rows = table.getSelectedRows();
		int[] columns = table.getSelectedColumns();
		if (rows.length == 0 || columns.length == 0 || cases == null) {
			return;
		}
		// a program ends the copied cells with one line end; any other one is an empty cell
		String[] lines = text.replaceFirst("(\r\n|\r|\n)\\z", "").split("\r\n|\n|\r", -1);
		boolean single = lines.length == 1 && lines[0].indexOf('\t') < 0;
		Map<Integer, Map<Field, String>> cells = new HashMap<Integer, Map<Field, String>>();
		Map<Integer, Shape> shapes = new HashMap<Integer, Shape>();
		String refused = null;
		if (single) {
			boolean input = Arrays.stream(columns).anyMatch(this::isInput);
			for (int row : rows) {
				for (int column : columns) {
					if (refused == null && (!input || isInput(column))) { // selected states don't matter beside other cells
						refused = put(row, column, 0, lines[0], cells, shapes);
					}
				}
			}
		} else {
			int rest = shown.length - first - rows[0]; // it goes on over the pages
			boolean wide = Arrays.stream(lines).anyMatch(each -> each.split("\t", -1).length > parents() + 3 - columns[0]);
			refused = lines.length > rest ? GraphPane.text("casesPasteRows", lines.length, rest)
					: wide ? DistributionPanel.word("casesPasteColumns") : null;
			for (int i = 0; i < lines.length && refused == null; i++) {
				String[] parts = lines[i].split("\t", -1);
				for (int j = 0; j < parts.length && refused == null; j++) {
					refused = put(rows[0] + i, columns[0] + j, i, parts[j], cells, shapes);
				}
			}
		}
		if (refused == null) {
			tell(cases.with(cells, shapes), null);
		} else {
			listener.pasteRefused(refused);
		}
	}

	/** @return what doesn't fit, for the user, or null if it does */
	private String put(int row, int column, int copied, String typed, Map<Integer, Map<Field, String>> cells, Map<Integer, Shape> shapes) {
		int which = shown[first + row];
		String text = typed.trim();
		if (column < parents()) {
			String state = cases.getState(which, column);
			return state.equals(text) ? null : GraphPane.text("casesPasteState", copied + 1, text, state);
		}
		if (column == parents()) {
			Shape shape = shape(text);
			shapes.put(which, shape);
			return shape != null ? null
					: cases.getLines().isWhole() ? GraphPane.text("casesPasteWhole", copied + 1, text, nameOf(Shape.UNIFORM))
							: GraphPane.text("casesPasteShape", copied + 1, text, nameOf(Shape.NORMAL), nameOf(Shape.UNIFORM));
		}
		if (!isInput(column)) {
			return DistributionPanel.word("casesPasteColumns");
		}
		cells.computeIfAbsent(which, each -> new EnumMap<Field, String>(Field.class)).put(fieldOf(column), text);
		return null;
	}

	/** A list above the column of each node, with all its states and <i>All</i>. */
	private final class Filters extends JPanel {
		private static final long serialVersionUID = 1L;

		private final transient List<JComboBox<String>> lists = new ArrayList<JComboBox<String>>();
		private boolean quiet;

		Filters() {
			super(null);
		}

		void build() {
			removeAll();
			lists.clear();
			for (int i = 0; i < parents(); i++) {
				Parent parent = cases.getParents().get(i);
				JComboBox<String> list = new JComboBox<String>();
				list.addItem(DistributionPanel.word("casesAll"));
				parent.getStates().forEach(list::addItem);
				list.setName("casesFilter" + i);
				list.getAccessibleContext().setAccessibleName(parent.getName());
				list.addActionListener(e -> {
					if (quiet) {
						return;
					}
					commit();
					first = 0;
					showRows();
				});
				lists.add(list);
				add(list);
			}
			revalidate();
		}

		/** Lets all cases through; the caller shows them. */
		void showAll() {
			quiet = true;
			lists.forEach(each -> each.setSelectedIndex(0));
			quiet = false;
		}

		boolean lets(int which) {
			for (int i = 0; i < lists.size(); i++) {
				int chosen = lists.get(i).getSelectedIndex();
				if (chosen > 0 && !cases.getParents().get(i).getStates().get(chosen - 1).equals(cases.getState(which, i))) {
					return false;
				}
			}
			return true;
		}

		@Override
		public Dimension getPreferredSize() {
			int high = lists.isEmpty() ? 0 : lists.get(0).getPreferredSize().height + UIScale.scale(8);
			return new Dimension(table.getColumnModel().getTotalColumnWidth(), high);
		}

		@Override
		public void doLayout() {
			int space = UIScale.scale(4);
			for (int i = 0; i < lists.size() && i < table.getColumnCount(); i++) {
				Rectangle column = table.getTableHeader().getHeaderRect(i);
				lists.get(i).setBounds(column.x + space, space, column.width - 2 * space, getHeight() - 2 * space);
			}
		}
	}

	/** Draws a cell: a state that is the same as above is quiet, what is wrong has an outline, and the last column has the curve. */
	private final class CellRenderer extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		private int row;
		private int column;
		private boolean focused;
		private boolean wrong;

		@Override
		public Component getTableCellRendererComponent(JTable of, Object value, boolean selected, boolean focus, int row, int column) {
			super.getTableCellRendererComponent(of, value, selected, focus, row, column);
			this.row = row;
			this.column = column;
			this.focused = focus && selected;
			CanvasPalette palette = CanvasPalette.current();
			Mistake mistake = mistake();
			wrong = mistake != null;
			putClientProperty("html.disable", Boolean.TRUE); // a name is no page
			setText(value.toString());
			setBackground(CptTableStyle.cellBackground(palette, column < parents(), wrong, selected, false, false));
			setForeground(column < parents() && isAsAbove() ? palette.mutedText() : palette.text());
			setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(10), 0, UIScale.scale(column == parents() ? 20 : 6)));
			Curve curve = column == parents() + 3 ? curve() : null;
			setToolTipText(wrong ? DistributionPanel.text(mistake)
					: curve != null ? GraphPane.text("curveAverage", average(curve)) : value.toString().isEmpty() ? null : value.toString());
			getAccessibleContext().setAccessibleName(curve == null ? value.toString() : getToolTipText());
			return this;
		}

		private Mistake mistake() {
			Field field = fieldOf(column);
			return field == null ? null : mistakes.getOrDefault(cases.getLine(shown[first + row]), Collections.<Mistake>emptyList()).stream()
					.filter(each -> each.getField() == field || column == parents() + 1
							&& each.getField() == Field.SECOND && each.getProblem() == Problem.UNIFORM_ORDER).findFirst().orElse(null);
		}

		private boolean isAsAbove() {
			if (row == 0) {
				return false;
			}
			for (int i = 0; i <= column; i++) {
				if (!cell(row, i).equals(cell(row - 1, i))) {
					return false;
				}
			}
			return true;
		}

		private Curve curve() {
			int which = shown[first + row];
			return used == null || used.getCaseCount() != cases.getCaseCount() ? null : curveOf.get(used.getLine(which));
		}

		/** Three digits are as much as the small picture shows. */
		private String average(Curve curve) {
			return used.getLines().write(new java.math.BigDecimal(curve.getAverage()).round(new java.math.MathContext(3)).doubleValue());
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			CanvasPalette palette = CanvasPalette.current();
			g.setColor(palette.divider());
			g.fillRect(0, getHeight() - 1, getWidth(), 1);
			if (row > 0 && parents() > 1 && !cell(row, 0).equals(cell(row - 1, 0))) { // the cases of the next state
				g.setColor(palette.nodeBorder());
				g.fillRect(0, 0, getWidth(), 1);
			}
			if (column < parents() && column == parents() - 1) {
				g.setColor(palette.nodeBorder());
				g.fillRect(getWidth() - 1, 0, 1, getHeight());
			}
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			Curve curve = column == parents() + 3 ? curve() : null;
			if (curve != null) {
				paint(g2, curve, palette);
			} else if (column == parents()) {
				DistributionPanel.paintArrow(g2, this);
			}
			if (wrong || focused) {
				Color colour = wrong ? palette.warning() : palette.accent();
				g2.setColor(colour);
				g2.setStroke(new BasicStroke(UIScale.scale(1.5f)));
				g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 4, UIScale.scale(4), UIScale.scale(4));
			}
			g2.dispose();
		}

		private void paint(Graphics2D g2, Curve curve, CanvasPalette palette) {
			double[][] at = curves.getPoints(curve, POINTS);
			int side = UIScale.scale(10);
			double size = curves.getHigh() - curves.getLow();
			double wide = getWidth() - 2 * side;
			int bottom = getHeight() - UIScale.scale(5);
			int high = bottom - UIScale.scale(4);
			Path2D.Double path = new Path2D.Double();
			path.moveTo(side, bottom);
			for (int i = 0; i < at[0].length; i++) {
				path.lineTo(side + (size > 0 ? (at[0][i] - curves.getLow()) / size : 0.5) * wide, bottom - at[1][i] * high);
			}
			path.lineTo(side + wide, bottom);
			g2.setColor(palette.accent());
			g2.setComposite(AlphaComposite.SrcOver.derive(0.18f));
			g2.fill(path);
			g2.setComposite(AlphaComposite.SrcOver);
			g2.setStroke(new BasicStroke(UIScale.scale(1.5f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
			g2.draw(path);
		}
	}
}
