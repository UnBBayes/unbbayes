package unbbayes.gui;

import java.awt.FlowLayout;
import javax.swing.JViewport;
import javax.swing.JTabbedPane;
import unbbayes.draw.UCanvas;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl;
import javax.accessibility.AccessibleContext;
import unbbayes.gui.table.CptTableModel;
import unbbayes.gui.table.TableKeys;
import java.awt.KeyEventDispatcher;
import unbbayes.gui.table.CptTableListener;
import javax.swing.UIManager;
import javax.swing.BoxLayout;
import javax.swing.Box;
import java.awt.event.FocusEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import unbbayes.prs.extension.IPluginNode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import unbbayes.gui.table.TableFill;
import javax.swing.SwingConstants;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import java.util.function.BiConsumer;
import java.awt.Color;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.TableModelListener;
import javax.swing.table.TableModel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NamesPreference;
import unbbayes.gui.table.ColumnTotals;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * The middle of <i>Model</i> in the window of Core 5.0 (#2987): the canvas, and under it the table of the node that is selected.
 * The table is closed until it is opened. It then stays open for the next node, until it is closed with its ×, with Esc, or
 * because its node is deleted. The line above it can be dragged.
 * <p>
 * It opens as high as its content needs, up to half of the height, and grows if the next node needs more. A height that the user
 * dragged stays as long as the window is open; the line can't be dragged lower than the table can be used with.
 * <p>
 * In a low window half may not be enough to use the table: to see its title line, the names of the parents and two rows. It then
 * gets just that, if the canvas keeps {@value #CANVAS_LEAST} px, and else all of the place until it is closed (#2994).
 */
class ModelTableDock extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Lower than this, in pixels at 100%, a canvas with its tools is of no use beside a table. */
	private static final int CANVAS_LEAST = 160;

	/** What is left of the canvas with its tools, however far up the line is dragged. */
	private static final int TOOLS_LEAST = 80;

	private final Component canvas;
	/** What goes away while the table has all of the place. */
	private Component[] network;
	/** Whether the table has all of the place now. */
	private boolean alone;
	/** The width of the line to drag, while it is away. */
	private int divider;
	private final JPanel place = new JPanel(new BorderLayout());
	/** the only part of the title line that gives way in a narrow window, ending in "…" */
	private final JLabel title = new JLabel() {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(0, super.getMinimumSize().height);
		}
	};
	/** what is wrong with the table, on the title line */
	private final JLabel problem = new JLabel();
	/** repairs the columns that can be repaired */
	private final JButton repair = new JButton();
	/** the menu that changes the whole table, at the end of the title line */
	private final JButton fill;
	/** the cells of the table that <i>Fill</i> changes; null when no table of probabilities is here */
	private JTable filled;
	private BiConsumer<Node, TableFill> filling = (node, entry) -> {
	};
	/** the table of a chance node that is shown, or null */
	private PotentialTable numbers;
	/** what the title line has for this table before <i>Fill</i>: the buttons of its tabs, and its pages */
	private final JPanel extras = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
	/** the title line, and the line under it that the pages take when what is wrong needs their room */
	private final JPanel head;
	private final JPanel second = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
	private Consumer<List<TableCheck.Column>> repairing = columns -> { };
	private final TableModelListener changed = e -> SwingUtilities.invokeLater(() -> {
		hideRefusal(); // the line speaks of the table as it was
		check();
	});
	/** why the network didn't compile, above the canvas; hidden while there is nothing to say */
	private final UpdateLine refusal;
	/** what the button of that line does */
	private Runnable wayOut;
	/** the node whose table offers the same way out as the line, or null */
	private Node onlyWrong;
	/** told when the line comes and goes */
	private Consumer<Boolean> whenRefused = shown -> { };
	/** whether the network is still as the line found it; null while there is no line */
	private BooleanSupplier stillSo;
	/** looks while the line shows: an edit can come from Undo, the canvas or a plug-in, which don't pass here */
	private final Timer watch = new Timer(300, e -> lookAtRefusal());
	/** the node whose table is here, or null */
	private Node owned;
	/** whether the numbers here were learned for a node without states, which can't be typed over */
	private boolean fromData;
	/** what {@link #say} shows, or null */
	private String said;
	private final KeyEventDispatcher nextKey = e -> {
		if (e.getID() == KeyEvent.KEY_PRESSED) {
			unsay();
		}
		return false; // the key still does what it does
	};
	/** the models that {@link #changed} listens to */
	private final List<TableModel> listened = new ArrayList<TableModel>();
	private final ResourceBundle words;
	private final JSplitPane split;
	/** Whether the focus was last on the table, not on the drawing of the network. */
	private boolean onTable;
	private Component content;
	private boolean open;
	/** The height that the user dragged, or -1 while the table takes what its content needs. */
	private int chosen = -1;
	/** The height that this class gave the table last: another one was dragged. */
	private int given = -1;
	/** The height of the whole when the table was given its own, to tell a drag from a window that changed. */
	private int of = -1;
	/** What had the focus before the table opened, which gets it back. */
	private Component before;
	private transient Runnable whenChecked = () -> { };
	/** Where the focus goes when the table closes. */
	private Runnable whenClosed = () -> { };

	/** @param canvas what stands above the table: the canvas with its tools */
	ModelTableDock(Component canvas, ResourceBundle words) {
		super(new BorderLayout());
		this.canvas = canvas;
		this.network = new Component[] {canvas};
		this.words = words;
		refusal = UpdateLine.closable(words, () -> {
			endEditing();
			Runnable out = wayOut;
			hideRefusal();
			out.run();
		}, this::hideRefusal);
		refusal.setNames("modelRefusal");
		split = new JSplitPane(JSplitPane.VERTICAL_SPLIT) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				if (open) {
					noticeDrag();
					place();
				}
				super.doLayout();
			}
		};
		split.setName("modelTableHeight");
		split.getAccessibleContext().setAccessibleName(words.getString("modelTableHeight"));
		split.setContinuousLayout(true);
		split.setResizeWeight(1); // a taller window gives its room to the canvas
		split.addHierarchyListener(e -> { // back from another view, such as Beliefs or the compiled one
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && split.isShowing()) {
				SwingUtilities.invokeLater(this::focusAgain);
			}
		});
		split.setBorder(null);

		title.setName("modelTableTitle");
		title.setFont(title.getFont().deriveFont(Font.BOLD));
		JButton close = new JButton("\u00d7");
		close.setName("modelTableClose");
		close.setToolTipText(words.getString("modelTableClose"));
		close.getAccessibleContext().setAccessibleName(words.getString("modelTableClose"));
		close.putClientProperty("JButton.buttonType", "toolBarButton");
		close.addActionListener(e -> close());
		head = new JPanel(new BorderLayout(UIScale.scale(8), 0)) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				placePages();
				super.doLayout();
			}
		};
		head.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(12), UIScale.scale(4), UIScale.scale(8)));
		problem.setName("modelTableProblem");
		problem.addPropertyChangeListener("text", e -> problem.setToolTipText(problem.getText())); // whole, when it is cut
		problem.setVisible(false);
		repair.setName("modelTableRepair");
		repair.putClientProperty("JButton.buttonType", "borderless");
		repair.setVisible(false);
		repair.addActionListener(e -> {
			endEditing(); // a number that is being typed counts first
			repairing.accept(TableCheck.wrongColumnsOf(numbers));
		});
		problem.setFont(problem.getFont().deriveFont(Font.BOLD));
		fill = new JButton(words.getString("modelTableFill"), new ModelHeader.MenuArrow());
		fill.setName("modelTableFill");
		fill.setHorizontalTextPosition(SwingConstants.LEADING);
		fill.setIconTextGap(UIScale.scale(8));
		fill.setVisible(false);
		MenuClicks.open(fill, () -> {
			endEditing(); // a number that is being typed counts first, and the menu speaks of the table with it
			JPopupMenu menu = fillMenu();
			menu.addPopupMenuListener(new ModelHeader.Outline(fill));
			Dimension size = menu.getPreferredSize();
			menu.show(fill, fill.getWidth() - size.width, -size.height); // right above its button
			return menu;
		});
		JPanel end = new JPanel();
		end.setLayout(new BoxLayout(end, BoxLayout.LINE_AXIS));
		end.add(extras);
		end.add(fill);
		end.add(Box.createHorizontalStrut(UIScale.scale(8)));
		end.add(close);
		JPanel line = new JPanel(); // one line: a FlowLayout would move the button to a second one, out of sight
		line.setLayout(new BoxLayout(line, BoxLayout.LINE_AXIS));
		line.add(title);
		line.add(Box.createHorizontalStrut(UIScale.scale(12)));
		line.add(problem);
		line.add(Box.createHorizontalStrut(UIScale.scale(12)));
		line.add(repair);
		head.add(line, BorderLayout.CENTER);
		head.add(end, BorderLayout.EAST);
		head.add(second, BorderLayout.SOUTH);
		place.add(head, BorderLayout.NORTH);
		place.setMinimumSize(new Dimension(0, UIScale.scale(90)));
		canvas.setMinimumSize(new Dimension(0, UIScale.scale(TOOLS_LEAST)));

		// Esc closes the table from the canvas and from the table; a cell that is edited, and a tool of the canvas, take Esc first
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeTable");
		getActionMap().put("closeTable", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return open || stillSo != null; // else Esc is for whoever else wants it
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				// only Esc takes a typed number back, also in a table whose cell field doesn't have the focus while typing
				if (e != null && e.getSource() instanceof JTable && ((JTable) e.getSource()).isEditing()) {
					((JTable) e.getSource()).getCellEditor().cancelCellEditing();
				} else if (stillSo != null) {
					hideRefusal(); // Esc takes the line away first
				} else {
					close();
				}
			}
		});
		add(canvas, BorderLayout.CENTER);
	}

	/**
	 * @param parts what goes away while the table has all of the place; where this isn't said, the whole canvas. A line that
	 * stays above the table is left out of them.
	 */
	void setNetworkParts(Component... parts) {
		network = parts;
	}

	/** @param action what to do after the table was closed, for example to give the canvas the focus */
	void setWhenClosed(Runnable action) {
		whenClosed = action;
	}

	/** @param action what the button that repairs the columns does with those that are wrong */
	void setRepair(Consumer<List<TableCheck.Column>> action) {
		repairing = action;
	}

	/** @param action what an entry of the menu <i>Fill</i> does with the node whose table is shown */
	void setFill(BiConsumer<Node, TableFill> action) {
		filling = action;
	}

	/** @return a new menu <i>Fill</i> for the table that is shown */
	JPopupMenu fillMenu() {
		JPopupMenu menu = new JPopupMenu();
		JLabel whole = new JLabel(words.getString("modelTableFillWhole"));
		whole.setForeground(CanvasPalette.current().mutedText());
		// as wide as the menu, so that its words start at the left, over those of the entries
		whole.setAlignmentX(CENTER_ALIGNMENT);
		whole.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		whole.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(28), UIScale.scale(4), UIScale.scale(8)));
		menu.add(whole);
		PotentialTable table = numbers;
		Node node = (Node) table.getVariableAt(0);
		for (TableFill entry : TableFill.values()) {
			String off = entry.offReason(table, words);
			String does = off != null ? off : entry.describe(table, words);
			String name = words.getString(entry.key());
			Color grey = CanvasPalette.current().mutedText();
			Color named = off == null ? null : UIManager.getColor("MenuItem.disabledForeground");
			JMenuItem item = new Entry("<html>" + (named == null ? name : coloured(named, name)) + "<br>" + coloured(grey, does));
			item.setName(entry.key());
			item.getAccessibleContext().setAccessibleName(name + ". " + does);
			item.setEnabled(off == null);
			item.addActionListener(e -> fillAndComeBack(node, entry));
			menu.add(item);
		}
		return menu;
	}

	/** Does an entry of <i>Fill</i>, and gives the keyboard back to the table, on the cell that was selected. */
	private void fillAndComeBack(Node node, TableFill entry) {
		int row = filled == null ? -1 : filled.getSelectedRow();
		int column = filled == null ? -1 : filled.getSelectedColumn();
		filling.accept(node, entry);
		SwingUtilities.invokeLater(() -> { // once the table was drawn again, and the menu gave the focus away
			if (filled != null) {
				if (row >= 0 && column >= 0 && row < filled.getRowCount() && column < filled.getColumnCount()) {
					filled.changeSelection(row, column, false, false);
				}
				filled.requestFocusInWindow();
			}
		});
	}

	/**
	 * An entry of <i>Fill</i>. The look and feel draws all the words of an entry that is off in one faint grey; here the reason
	 * stays as easy to read as the first line of the menu, so it is painted with the colours that its words give.
	 */
	private static final class Entry extends JMenuItem {
		private static final long serialVersionUID = 1L;
		private boolean painting;

		Entry(String text) {
			super(text);
		}

		@Override
		public boolean isEnabled() {
			return painting || super.isEnabled();
		}

		@Override
		protected void paintComponent(Graphics g) {
			painting = true;
			try {
				super.paintComponent(g);
			} finally {
				painting = false;
			}
		}
	}

	private static String coloured(Color color, String text) {
		return String.format("<font color=\"#%06x\">%s</font>", color.getRGB() & 0xffffff, text);
	}

	/** @return why the table that is shown can't be changed, or null if it can */
	private String calculated() {
		if (fromData) {
			return words.getString("modelTableFromData");
		}
		return numbers == null || numbers.getVariablesSize() == 0 ? null
				: CptTableModel.tableRefusal((Node) numbers.getVariableAt(0));
	}

	/** Puts a sentence about what was just typed or pasted on the title line, in the place of what is wrong with the table. */
	private void say(String why) {
		if (said == null) {
			KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(nextKey);
		}
		said = why;
		check();
		// read out by a screen reader, as the dialog that this replaces was
		problem.getAccessibleContext().firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, null, why);
	}

	/** Takes the sentence of {@link #say} away. */
	private void unsay() {
		if (said != null) {
			said = null;
			KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(nextKey);
			check();
		}
	}

	/** Says on the title line what is wrong with the table, and offers the repair if every wrong column can be repaired. */
	private void check() {
		whenChecked.run();
		lookAtRefusal();
		if (said != null) { // why the last thing that was typed or pasted changed nothing: until the next key
			problem.setText("! " + said);
			problem.getAccessibleContext().setAccessibleName(said); // a screen reader gets the sentence without the sign
			problem.setForeground(CanvasPalette.current().warning());
			problem.setVisible(true);
			repair.setVisible(false);
			place.repaint();
			return;
		}
		problem.getAccessibleContext().setAccessibleName(null); // the other sentences are read as they stand
		String calculated = calculated();
		if (calculated != null) { // nothing to repair: the numbers can only be read and copied
			problem.setText(calculated);
			problem.setForeground(CanvasPalette.current().tableHeaderText());
			problem.setVisible(true);
			repair.setVisible(false);
			place.repaint();
			return;
		}
		List<TableCheck.Column> wrong = numbers == null ? Collections.emptyList() : TableCheck.wrongColumnsOf(numbers);
		problem.setVisible(!wrong.isEmpty());
		repair.setVisible(!wrong.isEmpty() && wrong.stream().allMatch(column -> column.getKind().canBeScaled()) && !(stillSo != null && owned == onlyWrong));
		if (!wrong.isEmpty()) {
			problem.setText("! " + problemText(wrong));
			problem.setForeground(CanvasPalette.current().warning());
			repair.setForeground(CanvasPalette.current().accent()); // it reads as a link
			repair.setText(words.getString(wrong.size() == 1 ? "modelTableRepairOne" : "modelTableRepairMany"));
		}
		place.repaint();
	}

	private String problemText(List<TableCheck.Column> wrong) {
		return problemText(words, wrong);
	}

	/** @return what is wrong with these columns of one table, as the line above the table and the node's panel say it */
	static String problemText(ResourceBundle words, List<TableCheck.Column> wrong) {
		TableCheck.Column first = wrong.get(0);
		if (wrong.size() > 1) {
			boolean sums = wrong.stream().allMatch(column -> column.getKind().canBeScaled());
			return MessageFormat.format(words.getString(sums ? "modelTableWrongSums" : "modelTableWrongMany"), wrong.size());
		}
		String key = first.getKind() == TableCheck.Kind.NEGATIVE ? "modelTableNegative"
				: first.getKind() == TableCheck.Kind.NOT_A_NUMBER ? "modelTableNoNumber" : "modelTableSum";
		NumberFormat format = NumberFormat.getInstance();
		format.setMaximumFractionDigits(4);
		return MessageFormat.format(words.getString(key), first.getIndex() + 1, format.format(first.getSum()));
	}

	/** @param checked run whenever the numbers of the table were looked at, also after each change of a cell */
	void setWhenChecked(Runnable checked) {
		whenChecked = checked;
	}

	/** Listens to the tables in there, and puts the row of totals under the one that has columns of probabilities. */
	private void follow(Component in) {
		if (in instanceof JScrollPane && ((JScrollPane) in).getViewport().getView() instanceof JTable) {
			JTable table = (JTable) ((JScrollPane) in).getViewport().getView();
			table.getModel().addTableModelListener(changed);
			listened.add(table.getModel());
			if (fromData) {
				table.setDefaultEditor(Object.class, null); // a typed number wouldn't be kept; selecting and copying stay
			}
			table.putClientProperty(CptTableListener.SAY, (Consumer<String>) this::say);
			TableKeys.install(table);
			followNextPage(table);
			followPages(table);
			table.addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					onTable = true;
				}

				@Override
				public void focusLost(FocusEvent e) {
					Component to = e.getOppositeComponent();
					onTable = !(to instanceof UCanvas);
				}
			});
			JScrollPane numbersPane = (JScrollPane) in;
			paintUnderNames(numbersPane);
			numbersPane.getViewport().addPropertyChangeListener("background", e -> paintUnderNames(numbersPane));
			// Fill, the totals and the line about pasting are about Core's table: what a plug-in's cells mean isn't known here
			if (numbers != null && !(numbers.getVariableAt(0) instanceof IPluginNode)) {
				fill.setVisible(true);
				filled = table;
				fill.setEnabled(calculated() == null);
				fill.setToolTipText(calculated());
				ColumnTotals totals = new ColumnTotals(table, (JScrollPane) in, words.getString("modelTableTotal"));
				JPanel under = new JPanel(new BorderLayout());
				under.add(totals, BorderLayout.NORTH);
				String paste = words.getString("modelTablePasteWorks");
				JLabel hint = hintOf(numbers.getVariableAt(0).getStatesSize() == 2
						? words.getString("modelTableTypeFills") + " " + paste : paste);
				if (calculated() == null) {
					under.add(hint, BorderLayout.SOUTH);
				}
				place.add(under, BorderLayout.SOUTH);
				table.addHierarchyListener(e -> { // not under another tab, such as a plug-in's
					if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && filled == table) {
						under.setVisible(table.isShowing());
						fill.setVisible(table.isShowing());
					}
				});
			}
		} else if (in instanceof JTabbedPane && ((JTabbedPane) in).getTabCount() > 0) {
			// the first tab has the table; a table that a plug-in's tab has of its own gets no totals, and no Fill
			follow(((JTabbedPane) in).getComponentAt(0));
		} else if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				follow(child);
			}
		}
	}

	/** Puts the pages of a table in pages on the title line. */
	private void followPages(JTable table) {
		Object pages = table.getClientProperty(PagedGUIPotentialTableFactoryImpl.PAGES);
		if (!(pages instanceof PagedGUIPotentialTableImpl)) {
			return;
		}
		PagedGUIPotentialTableImpl paged = (PagedGUIPotentialTableImpl) pages;
		CasePager pager = new CasePager(paged, words, this, this::takeTyped, () -> SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
			JTable now = paged.getTable(); // once the new page is followed
			if (now.getRowCount() > 0 && now.getColumnCount() > 1) {
				now.changeSelection(0, 1, false, false);
				now.requestFocusInWindow();
			}
		})));
		paged.hideBar(); // a plug-in's tab, which this doesn't reach, keeps its own
		extras.add(pager, 0);
		boolean more = paged.getCurrentPageCell() + paged.getPageSize() < paged.getPotentialTable().tableSize();
		table.putClientProperty(TableKeys.NEXT_PAGE, more ? (Runnable) () -> pager.turn(1) : null);
		table.addHierarchyListener(e -> { // not under another tab
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
				pager.setVisible(table.isShowing());
			}
		});
	}

	/**
	 * Gives the pages a line of their own when what is wrong and its button don't fit whole beside them, with room for
	 * the title, and brings them back when they do.
	 */
	private void placePages() {
		Component pages = pagesIn(extras);
		boolean below = pages == null;
		if (below) {
			pages = pagesIn(second);
		}
		if (pages == null || head.getWidth() == 0) {
			return;
		}
		int beside = UIScale.scale(120) + pages.getPreferredSize().width + fill.getPreferredSize().width;
		for (Component said : new Component[] {problem, repair}) {
			beside += said.isVisible() ? UIScale.scale(12) + said.getPreferredSize().width : 0;
		}
		for (Component other : extras.getComponents()) {
			beside += other != pages && other.isVisible() ? UIScale.scale(8) + other.getPreferredSize().width : 0;
		}
		beside += UIScale.scale(80); // the x, and the room around and between
		if (below == head.getWidth() < beside) {
			return;
		}
		Component moved = pages;
		JPanel to = below ? extras : second;
		SwingUtilities.invokeLater(() -> { // not while the line is laid out
			if (moved.getParent() == (to == extras ? second : extras)) {
				to.add(moved, 0);
				head.revalidate();
				split.revalidate();
				place.repaint();
			}
		});
	}

	private static Component pagesIn(JPanel line) {
		for (Component each : line.getComponents()) {
			if (each instanceof CasePager) {
				return each;
			}
		}
		return null;
	}

	/** Takes away the pages; the buttons of the tabs stay with their content. */
	private void forgetPages() {
		for (JPanel line : new JPanel[] {extras, second}) {
			Component pages = pagesIn(line);
			if (pages != null) {
				line.remove(pages);
			}
		}
		for (String name : new String[] {"previousCases", "nextCases"}) {
			getActionMap().remove(name);
		}
	}

	/** Puts the buttons of the content's tabs on the title line. */
	private void showTabs(Component in) {
		if (in instanceof JTabbedPane) {
			extras.add(new TabButtons((JTabbedPane) in, words.getString("modelTableViews"), () -> {
				split.revalidate();
				place.repaint();
			}));
		} else if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				showTabs(child);
			}
		}
	}

	/** Says under a table that has no probabilities what its cells are, for a utility and for a decision. */
	private void explain(Node owner) {
		String key = owner instanceof UtilityNode ? "modelTableValuesMean"
				: owner instanceof DecisionNode ? "modelTableDecisionMean" : null;
		if (key == null) {
			return;
		}
		JLabel hint = hintOf(words.getString(key));
		place.add(hint, BorderLayout.SOUTH);
	}

	private static JLabel hintOf(String text) {
		JLabel hint = new JLabel(text);
		hint.setName("modelTableHint");
		hint.setToolTipText(text); // whole, also when the window cuts it
		hint.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(12), UIScale.scale(4), UIScale.scale(8)));
		hint.setForeground(CanvasPalette.current().mutedText());
		return hint;
	}

	/** A paged table builds a new table for each page: when this one leaves the area, the one that took its place is followed. */
	private void followNextPage(JTable table) {
		Component area = content;
		table.addHierarchyListener(new HierarchyListener() {
			@Override
			public void hierarchyChanged(HierarchyEvent e) {
				if (content != area) {
					table.removeHierarchyListener(this); // another node's table is here
				} else if (!SwingUtilities.isDescendingFrom(table, area)) {
					table.removeHierarchyListener(this);
					SwingUtilities.invokeLater(() -> { // once the new page is in place
						if (content == area) {
							forgetTables();
							askForItsRows(area);
							follow(area);
							explain(owned);
							check();
							place.revalidate();
						}
					});
				}
			}
		});
	}

	/** Takes away the row of totals, and stops listening to the tables that had it. */
	private void forgetTables() {
		fill.setVisible(false);
		filled = null;
		forgetPages();
		Component totals = ((BorderLayout) place.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
		if (totals != null) {
			place.remove(totals);
		}
		listened.forEach(model -> model.removeTableModelListener(changed));
		listened.clear();
	}

	/** @return whether the table shows */
	boolean isOpen() {
		return open;
	}

	/**
	 * Puts a node's table here, in the place of the one that was here. It doesn't open a closed table.
	 *
	 * @param table the table, or the panel of a plug-in; null for none, which also closes
	 * @param owner the node whose table it is; null for none
	 */
	void show(Component table, Node owner) {
		if (content != null) {
			endEditing(content);
			place.remove(content);
		}
		forgetTables();
		extras.removeAll();
		unsay();
		content = table;
		boolean chance = owner != null && owner.getType() == Node.PROBABILISTIC_NODE_TYPE && owner instanceof ProbabilisticNode;
		// an average and a deviation for each class, such as of Naive Bayes; a plug-in's node without states has its own panel
		fromData = chance && owner.getStatesSize() == 0 && !(owner instanceof IPluginNode);
		numbers = chance && owner.getStatesSize() > 0 ? ((ProbabilisticNode) owner).getProbabilityFunction() : null;
		if (content != null) {
			askForItsRows(content);
			place.add(content, BorderLayout.CENTER);
			showTabs(content);
			follow(content);
		}
		owned = owner;
		if (content != null) {
			explain(owned);
		}
		check();
		title.setText(owner == null ? "" : titleOf(owner));
		title.setToolTipText(owner == null ? null : title.getText()); // whole, also when the line cuts it
		if (content == null || owner == null) {
			close();
		} else {
			split.revalidate();
			place.revalidate();
			place.repaint();
		}
	}

	/** A table asks for 400 pixels of height unless it is told otherwise. Here it asks for what its rows need. */
	private void askForItsRows(Component in) {
		if (in instanceof JTable) {
			JTable table = (JTable) in;
			table.setPreferredScrollableViewportSize(new Dimension(table.getPreferredScrollableViewportSize().width,
					table.getPreferredSize().height));
			// a table takes a key that it has no use for as the start of typing, Esc too: here Esc closes it
			table.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeTable");
			table.getActionMap().put("closeTable", getActionMap().get("closeTable"));
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				askForItsRows(child);
			}
		}
	}

	private String titleOf(Node owner) {
		if (owner instanceof IPluginNode) { // what is below need not be a table
			return NamesPreference.fullNameOf(owner);
		}
		String key = owner.getType() == Node.UTILITY_NODE_TYPE ? "modelTableOfValues"
				: owner.getType() == Node.DECISION_NODE_TYPE ? "modelTableOfOptions" : "modelTableOf";
		return MessageFormat.format(words.getString(key), NamesPreference.fullNameOf(owner));
	}

	/**
	 * Says above the canvas why the network didn't compile (#4250). The line goes away with the next change to the network, with
	 * its &times; or with Esc.
	 *
	 * @param button the words of the way out, or null when only the user can correct the tables
	 * @param does what the way out does, for its tooltip; null with no button
	 * @param only the one node whose table is wrong, or null when there are more
	 * @param unchanged whether the network is still as it was when the compilation was refused
	 */
	void showRefusal(String text, String button, String does, Node only, Runnable out, BooleanSupplier unchanged) {
		refusal.setSentence(text, button, does);
		wayOut = out;
		onlyWrong = button == null ? null : only;
		stillSo = unchanged;
		watch.start();
		setRefusalShown(true);
	}

	/** @return the line that says why the network didn't compile, which whoever holds the canvas puts above it */
	UpdateLine getRefusalLine() {
		return refusal;
	}

	/** @param action told whether the line shows, each time that changes */
	void setWhenRefused(Consumer<Boolean> action) {
		whenRefused = action;
	}

	private void setRefusalShown(boolean shown) {
		refusal.setVisible(shown);
		whenRefused.accept(shown);
		if (refusal.getParent() != null) {
			refusal.getParent().revalidate();
			refusal.getParent().repaint();
		}
		check(); // the title's line leaves out its button while the line has the same one
	}

	private void lookAtRefusal() {
		if (stillSo != null && !stillSo.getAsBoolean()) {
			hideRefusal();
		}
	}

	private void hideRefusal() {
		if (stillSo != null) {
			stillSo = null;
			watch.stop();
			setRefusalShown(false);
		}
	}

	@Override
	public void addNotify() {
		super.addNotify();
		if (stillSo != null) {
			watch.start(); // the line was on screen before, and may be out of date by now
		}
	}

	@Override
	public void removeNotify() {
		watch.stop(); // nothing looks for a window that is gone
		super.removeNotify();
	}

	/** Opens the table. @return false if there is no table to open */
	boolean open() {
		if (content == null || title.getText().isEmpty()) {
			return false;
		}
		if (!open) {
			open = true;
			given = -1;
			Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			remove(canvas);
			split.setTopComponent(canvas);
			split.setBottomComponent(place);
			add(split, BorderLayout.CENTER);
			revalidate();
			repaint();
			before = focused;
		} else {
			Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			if (focused != null && !SwingUtilities.isDescendingFrom(focused, place)) {
				before = focused;
			}
		}
		// whoever opens a table wants to type; later, because a double-click on a node still gives the canvas the focus
		SwingUtilities.invokeLater(() -> {
			if (open) {
				focusFirstNumber(content);
			}
		});
		return true;
	}

	/** Closes the table. */
	void close() {
		if (!open) {
			return;
		}
		endEditing(content); // a number that was typed counts: it must not stay in an editor that nobody sees
		noticeDrag();
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		// the canvas moves out of the split, and would lose the focus on the way
		Component back = focused != null && SwingUtilities.isDescendingFrom(focused, canvas) ? focused : before;
		open = false;
		setAlone(false); // the network comes back, before it gets the focus
		remove(split);
		split.setTopComponent(null);
		split.setBottomComponent(null);
		add(canvas, BorderLayout.CENTER);
		revalidate();
		repaint();
		if (back == null || !back.isShowing() || !back.requestFocusInWindow()) {
			whenClosed.run();
		}
	}

	/** Ends the editing of a cell of the table that is here, as Enter would; what can't be taken is dropped. */
	void endEditing() {
		if (content != null) {
			endEditing(content);
		}
	}

	/**
	 * Takes the number that is being typed in a table, before another one takes its place.
	 *
	 * @return false when the number was refused, and the title line says why
	 */
	private boolean takeTyped(JTable table) {
		if (!table.isEditing()) {
			return true;
		}
		unsay();
		check();
		endEditing();
		return said == null;
	}

	/** Ends the editing of a cell of the table that is here, without what was typed. */
	void dropEditing() {
		if (content != null) {
			dropEditing(content);
		}
	}

	private static void dropEditing(Component in) {
		if (in instanceof JTable && ((JTable) in).isEditing()) {
			((JTable) in).getCellEditor().cancelCellEditing();
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				dropEditing(child);
			}
		}
	}

	/** Ends the editing of a cell in there, as Enter would; what can't be taken is dropped. */
	private static void endEditing(Component in) {
		if (in instanceof JTable && ((JTable) in).isEditing() && !((JTable) in).getCellEditor().stopCellEditing()) {
			((JTable) in).getCellEditor().cancelCellEditing();
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				endEditing(child);
			}
		}
	}

	/** Puts the focus on the first number of the table in there. @return whether there is a table */
	private static boolean focusFirstNumber(Component in) {
		if (in instanceof JTable) {
			JTable table = (JTable) in;
			if (table.getRowCount() > 0 && table.getColumnCount() > 0) {
				if (table.getSelectedRow() < 0 || table.getSelectedColumn() < 1) { // else a column is being shown
					table.changeSelection(0, table.getColumnCount() > 1 ? 1 : 0, false, false);
				}
				table.requestFocusInWindow();
				return true;
			}
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				if (focusFirstNumber(child)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Gives the focus back where it was, the table or the network, if nothing has it. An open table that has all of the
	 * place takes it in any case.
	 */
	private void focusAgain() {
		boolean nowhere = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() == null;
		if (alone || nowhere && open && onTable) {
			focusFirstNumber(content); // else it goes to the List button
		} else if (nowhere) {
			UCanvas drawing = drawingIn((Component) canvas);
			if (drawing != null) {
				drawing.requestFocusInWindow();
			}
		}
	}

	private static UCanvas drawingIn(Component in) {
		if (in instanceof UCanvas) {
			return (UCanvas) in;
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				UCanvas found = drawingIn(child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** The column of names ends with its last row; below it stands the colour of the empty place beside it. */
	private static void paintUnderNames(JScrollPane scroll) {
		JViewport names = scroll.getRowHeader();
		if (names != null) {
			Color empty = scroll.getViewport().getBackground();
			names.setBackground(empty);
			if (names.getView() instanceof JViewport) {
				names.getView().setBackground(empty);
			}
		}
	}

	/** Takes a line that isn't where this class put it for one that the user dragged. */
	private void noticeDrag() {
		// after the height of the whole changed, the split has not moved its line yet, and it is no drag
		if (!alone && given >= 0 && split.getHeight() == of && place.getHeight() > 0) {
			int now = split.getHeight() - split.getDividerLocation() - split.getDividerSize();
			if (now != given) {
				chosen = now;
				given = now;
			}
		}
	}

	private void place() {
		int height = split.getHeight();
		if (height <= 0) {
			return;
		}
		Dimension all = place.getPreferredSize();
		// a table that is wider than its place gets a scrollbar along the bottom, which must not hide a row (#2986)
		int bar = all.width > split.getWidth() ? UIManager.getInt("ScrollBar.width") : 0;
		int usable = usableHeight(bar);
		int between = alone ? divider : split.getDividerSize();
		// a height that the user dragged counts, as long as the table can be used with it; below that the line stops
		boolean held = Math.min(chosen, height - between - UIScale.scale(TOOLS_LEAST)) >= usable; // and the window is high enough for it
		int wanted = held ? chosen : chosen >= 0 ? usable : Math.min(height / 2, all.height + bar);
		boolean whole = false;
		if (!held && usable > height / 2) {
			whole = height - between - usable < UIScale.scale(CANVAS_LEAST);
			wanted = usable;
		}
		setAlone(whole);
		if (whole) {
			int above = canvas.isVisible() ? canvas.getPreferredSize().height : 0; // the line that says why it didn't compile
			split.setDividerLocation(above);
			given = -1;
		} else {
			wanted = Math.max(place.getMinimumSize().height, Math.min(wanted, height - split.getDividerSize()));
			split.setDividerLocation(height - split.getDividerSize() - wanted);
			given = wanted;
		}
		of = height;
	}

	/**
	 * @param bar the height of the scroll bar along the bottom, or 0
	 * @return how high the table has to be to use it: its title line, the names of the parents and two rows of numbers
	 */
	private int usableHeight(int bar) {
		JTable table = firstTable(content);
		if (table == null) {
			return place.getMinimumSize().height;
		}
		int more = Math.max(0, table.getRowCount() - 2) * table.getRowHeight();
		// all of the place, so that the line with the totals under the table is counted too, less the other rows
		return place.getPreferredSize().height - more + bar;
	}

	private static JTable firstTable(Component in) {
		if (in instanceof JTable) {
			return (JTable) in;
		}
		if (in instanceof JTabbedPane) { // the first tab has the table
			return ((JTabbedPane) in).getTabCount() > 0 ? firstTable(((JTabbedPane) in).getComponentAt(0)) : null;
		}
		if (in instanceof JScrollPane) {
			return firstTable(((JScrollPane) in).getViewport().getView());
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				JTable found = firstTable(child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Takes the network away and gives the table its place, or brings it back. */
	private void setAlone(boolean whole) {
		if (whole == alone) {
			return;
		}
		alone = whole;
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		boolean onNetwork = false;
		for (Component part : network) {
			onNetwork |= focused != null && SwingUtilities.isDescendingFrom(focused, part);
			part.setVisible(!whole);
		}
		canvas.setMinimumSize(new Dimension(0, whole ? 0 : UIScale.scale(TOOLS_LEAST)));
		if (whole && onNetwork) {
			focusFirstNumber(content); // else it goes to a control where Esc doesn't close the table
		}
		if (whole) {
			divider = split.getDividerSize();
		}
		split.setDividerSize(whole ? 0 : divider);
	}

	/** @return the parts that F6 goes through here: the canvas with its tools while it shows, and the table while it is open */
	List<JComponent> getParts() {
		JComponent above = (JComponent) canvas;
		if (!open) {
			return Arrays.asList(above);
		}
		return alone ? Arrays.asList((JComponent) place) : Arrays.asList(above, place);
	}

	/** @return where the table and its title line are, for tests */
	JComponent getPlace() {
		return place;
	}
}
