package unbbayes.gui;

import javax.swing.JToolBar;
import com.formdev.flatlaf.util.UIScale;
import unbbayes.gui.table.TableFill;
import unbbayes.gui.table.CasesPerPage;
import javax.swing.JTabbedPane;
import javax.swing.JPanel;
import javax.swing.JButton;
import java.util.prefs.Preferences;
import java.util.Arrays;
import java.awt.Dimension;
import java.awt.BorderLayout;
import java.awt.event.InputEvent;
import javax.swing.Action;
import javax.swing.JViewport;
import javax.swing.JScrollPane;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.util.ArrayList;
import java.util.List;
import javax.accessibility.AccessibleContext;
import unbbayes.actions.NumericNodes;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import javax.swing.KeyStroke;
import javax.swing.JComponent;
import javax.swing.table.JTableHeader;
import java.awt.FontMetrics;
import java.awt.Font;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.DecimalFormatSymbols;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import javax.swing.ScrollPaneConstants;
import unbbayes.prs.Edge;
import javax.swing.JList;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.UShape;
import unbbayes.gui.table.ColumnTotals;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The table under the canvas in the new window of Core 5.0 (#2987). */
public class ModelTableDockTest {

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		close();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private void open(String style, FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	/** A utility has values, not probabilities: one row, what the numbers mean, and in its panel how far they go (#2987). */
	@Test
	public void aUtilityShowsItsValuesAndWhatTheyMean() throws Throwable {
		open("new", new FlatLightLaf(), drilling());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Payoff"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertEquals("Value", table.getValueAt(table.getRowCount() - 1, 0));
			assertFalse("a label, not the state's name", table.isCellEditable(table.getRowCount() - 1, 0));
			String state = node("Payoff").getStateAt(0);
			table.getModel().setValueAt("-250", table.getRowCount() - 1, 0); // as a paste does
			assertEquals(state, node("Payoff").getStateAt(0));
			assertEquals("Value", table.getValueAt(table.getRowCount() - 1, 0));
			assertFalse("nothing to fill", named(dock(), "modelTableFill").isVisible());
			assertEquals("Any number. More is better, so a cost is a number below zero.",
					((JLabel) named(dock(), "modelTableHint")).getText());
			window.getGraphPane().selectNode(node("Payoff"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("6 cases, from \u221270 to 200",
				((JTextArea) named(window.getNetWindowEdition().getModelColumns().getNodeFields(), "tableSize"))
						.getText()));
		EdtTestSupport.runOnEdt(() -> assertEquals("one part says Values, not two", 1,
				shownWith(window.getNetWindowEdition().getModelColumns().getNodeFields(), "Values")));
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.setValueAt("-90", table.getRowCount() - 1, 1);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("6 cases, from \u221290 to 200",
				((JTextArea) named(window.getNetWindowEdition().getModelColumns().getNodeFields(), "tableSize"))
						.getText()));
	}

	/** A decision has options and no numbers, and the line under them says so. */
	@Test
	public void aDecisionShowsItsOptionsAndSaysThatItHasNoProbabilities() throws Throwable {
		open("new", new FlatLightLaf(), drilling());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Drill"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, window.getTable().getTable().getColumnCount());
			assertEquals("A decision has no probabilities: you decide. Beliefs shows which option is best.",
					((JLabel) named(dock(), "modelTableHint")).getText());
		});
	}

	/** Dragged below what the table can be used with, the line stops there: it doesn't jump back to what the rows need. */
	@Test
	public void aTableDraggedSmallerStopsWhereItCanStillBeUsed() throws Throwable {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many");
		chance(net, "Many", 14);
		open("new", new FlatLightLaf(), net);
		EdtTestSupport.runOnEdt(() -> frame.setSize(1300, 850));
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Many"))));
		settle();
		int opened = dock().getPlace().getHeight();
		for (int height : new int[] {250, 40}) {
			EdtTestSupport.runOnEdt(() -> {
				JSplitPane split = (JSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, dock().getPlace());
				split.setDividerLocation(split.getHeight() - split.getDividerSize() - height);
			});
			settle();
		}
		EdtTestSupport.runOnEdt(() -> {
			int now = dock().getPlace().getHeight();
			assertTrue("lower than it opened: " + now + " of " + opened, now < 250);
			assertTrue("two rows are in view", window.getTable().getTable().getVisibleRect().height >= 2 * window.getTable().getTable().getRowHeight());
		});
	}

	/**
	 * A dragged height counts only while the window is high enough for it; and when the network goes away, the focus goes to
	 * the table, where Esc brings the network back.
	 */
	@Test
	public void aWindowMadeLowGivesADraggedTableAllOfThePlaceAndItsFocus() throws Throwable {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many");
		chance(net, "Many", 14);
		open("new", new FlatLightLaf(), net);
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1300, 850);
			frame.toFront();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Many"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JSplitPane split = (JSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, dock().getPlace());
			split.setDividerLocation(split.getHeight() - split.getDividerSize() - 200);
			window.getGraphPane().requestFocusInWindow();
		});
		settle();
		boolean[] focused = new boolean[1];
		EdtTestSupport.runOnEdt(() -> focused[0] = window.getGraphPane().isFocusOwner());
		for (int height : new int[] {600, 500, 400}) {
			EdtTestSupport.runOnEdt(() -> frame.setSize(640, height));
			settle();
		}
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertFalse("the network went away", window.getGraphPane().isShowing());
			assertTrue("two rows are in view", table.getVisibleRect().height >= 2 * table.getRowHeight());
		});
		assumeTrue("the window has no focus here", focused[0]);
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertTrue("the focus is in the table", table.isFocusOwner());
			pressEscape(table);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("the network is back", window.getGraphPane().isShowing()));
	}

	/** The smallest window the design supports: the table takes the place, a number can be typed, and Esc brings the network back. */
	@Test
	public void inALowWindowAnOpenTableTakesThePlaceOfTheNetwork() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> frame.setSize(640, 400));
		settle();
		Node node = node("E");
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node)));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertFalse("the network went away", window.getGraphPane().isShowing());
			assertTrue("two rows are in view", table.getVisibleRect().height >= 2 * table.getRowHeight());
			assertTrue(table.editCellAt(0, 1));
			assertTrue(table.getEditorComponent().isShowing());
			table.getCellEditor().cancelCellEditing();
			frame.setSize(1000, 900);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("a larger window brings it back", window.getGraphPane().isShowing());
			frame.setSize(640, 400);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.getGraphPane().isShowing());
			window.getNetWindowEdition().getBtnCompile().doClick(0);
		});
		settle();
		settle();
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("back from the compiled view, the focus is on the table", window.getTable().getTable(),
					KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
			((JButton) named(dock().getPlace(), "modelTableClose")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("closed, the network is back", window.getGraphPane().isShowing()));
	}

	/** Back from Beliefs with the table docked, the focus is where it was: the table, else the network. */
	@Test
	public void backFromBeliefsTheFocusIsWhereItWas() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("E"))));
		settle();
		EdtTestSupport.runOnEdt(() -> window.getTable().getTable().requestFocusInWindow());
		settle();
		beliefsAndBack();
		EdtTestSupport.runOnEdt(() -> assertEquals(window.getTable().getTable(),
				KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().requestFocusInWindow());
		settle();
		beliefsAndBack();
		EdtTestSupport.runOnEdt(() -> assertEquals(window.getGraphPane(),
				KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
		// from the table to the network by way of another control: the network was used last
		EdtTestSupport.runOnEdt(() -> window.getTable().getTable().requestFocusInWindow());
		settle();
		EdtTestSupport.runOnEdt(() -> named(window, "seeBeliefs").requestFocusInWindow());
		settle();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().requestFocusInWindow());
		settle();
		beliefsAndBack();
		EdtTestSupport.runOnEdt(() -> assertEquals(window.getGraphPane(),
				KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
		// and with no table open
		EdtTestSupport.runOnEdt(() -> ((JButton) named(dock().getPlace(), "modelTableClose")).doClick(0));
		settle();
		beliefsAndBack();
		EdtTestSupport.runOnEdt(() -> assertEquals(window.getGraphPane(),
				KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()));
	}

	private void beliefsAndBack() throws Throwable {
		EdtTestSupport.runOnEdt(() -> ((JButton) named(window, "seeBeliefs")).doClick(0));
		settle();
		settle();
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		settle();
		settle();
	}

	private static ProbabilisticNetwork drilling() throws Exception {
		return (ProbabilisticNetwork) new NetIO()
				.load(new File(ModelTableDockTest.class.getResource("/testCases/id/oil-wildcatter.net").toURI()));
	}

	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(ModelTableDockTest.class.getResource("/testCases/asia.net").toURI()));
	}

	/** @return how many labels that show in there read this */
	private static int shownWith(Component in, String text) {
		if (!in.isVisible()) {
			return 0;
		}
		int found = in instanceof JLabel && text.equals(((JLabel) in).getText()) ? 1 : 0;
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				found += shownWith(child, text);
			}
		}
		return found;
	}

	/** A wide table keeps the names beside its numbers, wide enough for the names above, and Total stays under them. */
	@Test
	public void aWideTableKeepsTheNamesAndTheWordTotalInPlace() throws Throwable {
		open("new", new FlatLightLaf(), wide());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Result"))));
		settle();
		int[] before = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, window.getTable().getTable());
			assertNotNull("the names have a column of their own", scroll.getRowHeader());
			JTable names = keptNames(window.getTable().getTable());
			int needed = names.getFontMetrics(names.getFont().deriveFont(Font.BOLD))
					.stringWidth("Quality of the seismic structure 1");
			assertTrue("as wide as the names above", scroll.getRowHeader().getWidth() >= needed);
			assertEquals("no other colour under the names", scroll.getViewport().getBackground(),
					scroll.getRowHeader().getView().getBackground());
			JTable corner = (JTable) scroll.getCorner(ScrollPaneConstants.UPPER_LEFT_CORNER);
			assertEquals("a row of names for each row of the heading",
					window.getTable().getTable().getTableHeader().getPreferredSize().height,
					corner.getRowHeight() * corner.getRowCount(), corner.getRowCount());
			ColumnTotals totals = (ColumnTotals) named(dock(), "modelTableTotals");
			before[0] = totals.wordLeft();
			assertTrue("Total stands under the names",
					before[0] < SwingUtilities.convertPoint(scroll.getViewport(), 0, 0, totals).x);
			scroll.getHorizontalScrollBar().setValue(scroll.getHorizontalScrollBar().getMaximum());
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("and stays there while the table scrolls", before[0],
				((ColumnTotals) named(dock(), "modelTableTotals")).wordLeft()));
	}

	/** The table's own first column has no width while the names are beside it: no key and no selection reaches it. */
	@Test
	public void noKeyReachesTheColumnThatIsOutOfSight() throws Throwable {
		open("new", new FlatLightLaf(), wide());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Result"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			for (String key : new String[] {"selectPreviousColumn", "selectFirstColumn",
					"selectPreviousColumnExtendSelection", "selectFirstColumnExtendSelection", "numberBefore"}) {
				table.changeSelection(0, 1, false, false);
				Action action = table.getActionMap().get(key);
				action.actionPerformed(new ActionEvent(table, ActionEvent.ACTION_PERFORMED, key));
				assertTrue(key, table.getSelectedColumn() != 0);
				assertTrue(key + " lead", table.getColumnModel().getSelectionModel().getLeadSelectionIndex() != 0);
			}
			table.selectAll();
			assertEquals("all the numbers", 1, table.getSelectedColumns()[0]);
			table.changeSelection(0, 0, false, false);
			assertEquals(1, table.getSelectedColumn());
		});
	}

	@Test
	public void namesArePastedIntoTheKeptColumn() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable names = keptNames(window.getTable().getTable());
			names.changeSelection(0, 0, false, false);
			paste(names, "sim\nnao\n");
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("sim", node("D").getStateAt(0));
			assertEquals("nao", node("D").getStateAt(1));
			assertEquals("sim", keptNames(window.getTable().getTable()).getValueAt(0, 0));
		});
	}

	/** Select all and Copy takes the names along, which stand beside the table, and the block can be pasted back. */
	@Test
	public void aCopyOfWholeRowsHasTheNames() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.selectAll();
			String all = copy(table);
			assertTrue(all, all.startsWith("yes\t") && all.contains("\nno\t"));
			for (String key : new String[] {"selectPreviousColumn", "selectFirstColumn",
					"selectPreviousColumnExtendSelection", "selectFirstColumnExtendSelection"}) {
				table.changeSelection(0, 1, false, false);
				press(table, key);
				assertFalse(key + " " + copy(table), copy(table).startsWith("yes"));
			}
			table.changeSelection(0, 2, false, false);
			press(table, "selectFirstColumnExtendSelection");
			assertFalse("a part of a row: " + copy(table), copy(table).startsWith("yes"));
			table.changeSelection(0, table.getColumnCount() - 1, false, false);
			press(table, "selectFirstColumnExtendSelection");
			assertTrue(copy(table), copy(table).startsWith("yes\t"));
			table.changeSelection(0, 1, false, false);
			assertFalse(copy(table), copy(table).startsWith("yes"));
			table.changeSelection(1, 2, false, true);
			assertFalse("a block of numbers", copy(table).startsWith("yes"));
			float second = tableOf("D").getValue(2);
			table.changeSelection(0, 1, false, false);
			paste(table, all.replace("0.9", "0.7").replace("\t0.1", "\t0.3"));
			assertEquals("yes", node("D").getStateAt(0));
			assertEquals(0.7f, tableOf("D").getValue(0), 1e-6f);
			assertEquals(second, tableOf("D").getValue(2), 1e-6f);
		});
	}

	/** States named 0 and 1 are not probabilities: a copy of ours that has them leaves them aside among the numbers. */
	@Test
	public void namesThatAreNumbersAreNotPastedAsProbabilities() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			((ProbabilisticNode) node("A")).setStateAt("0", 0);
			((ProbabilisticNode) node("A")).setStateAt("1", 1);
			tableOf("A").setValue(0, 0.3f);
			tableOf("A").setValue(1, 0.7f);
			assertTrue(window.openTable(node("A")));
		});
		settle();
		String[] copied = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.selectAll();
			copied[0] = copy(table);
			assertTrue(copied[0], copied[0].startsWith("0\t"));
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false);
			paste(table, copied[0]);
			assertEquals(0.3f, tableOf("D").getValue(0), 1e-6f);
			assertEquals(0.7f, tableOf("D").getValue(1), 1e-6f);
			assertEquals("the next case stays", 0.8f, tableOf("D").getValue(2), 1e-6f);
			// a block from elsewhere goes in as it is
			table.changeSelection(0, 1, false, false);
			paste(table, "0\t0.4\n1\t0.6\n");
			assertEquals(0f, tableOf("D").getValue(0), 1e-6f);
			assertEquals(0.4f, tableOf("D").getValue(2), 1e-6f);
			// the same in pages, where the names are a column of the table
			window.getController().getSENController().setGUIPotentialTableFactory(new PagedGUIPotentialTableFactoryImpl());
			window.getController().createTable(node("A"));
			assertTrue(window.openTable(node("A")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			tableOf("A").setValue(0, 0.2f);
			tableOf("A").setValue(1, 0.8f);
			window.getController().createTable(node("A"));
			assertTrue(window.openTable(node("A")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.selectAll();
			copied[0] = copy(table);
			assertTrue(copied[0], copied[0].startsWith("0\t"));
			window.getController().createTable(node("D"));
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false);
			paste(table, copied[0]);
			assertEquals(0.2f, tableOf("D").getValue(0), 1e-6f);
			assertEquals(0.8f, tableOf("D").getValue(1), 1e-6f);
		});
	}

	private static void press(JTable table, String key) {
		table.getActionMap().get(key).actionPerformed(new ActionEvent(table, ActionEvent.ACTION_PERFORMED, key));
	}

	private static String copy(JTable table) {
		KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
		table.getActionForKeyStroke(key).actionPerformed(new ActionEvent(table, ActionEvent.ACTION_PERFORMED, "Copy"));
		try {
			return (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	/** The list marks each table that has to be corrected, and the mark goes when the table is right again. */
	@Test
	public void theListMarksAWrongTableUntilItIsRight() throws Throwable {
		open("new", new FlatLightLaf(), wide());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Result"))));
		settle();
		assertFalse(rowOf("Result").contains("adds up to"));
		EdtTestSupport.runOnEdt(() -> window.getTable().getTable().setValueAt("0.9", window.getTable().getTable().getRowCount() - 2, 1));
		settle();
		assertTrue(rowOf("Result"), rowOf("Result").contains("adds up to"));
		EdtTestSupport.runOnEdt(() -> window.getTable().getTable().setValueAt("0.5", window.getTable().getTable().getRowCount() - 2, 1));
		settle();
		assertFalse(rowOf("Result"), rowOf("Result").contains("adds up to"));
	}

	/** @return the table of names that stays beside this one while it scrolls */
	private static JTable keptNames(JTable table) {
		JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, table);
		return (JTable) ((JViewport) scroll.getRowHeader().getView()).getView();
	}

	/** @return what a screen reader reads for the node's row of the list */
	@SuppressWarnings("unchecked")
	private String rowOf(String name) throws Throwable {
		String[] read = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			JList<Node> list = (JList<Node>) named(window.getNetWindowEdition().getModelColumns(), "nodes");
			read[0] = ((JComponent) list.getCellRenderer().getListCellRendererComponent(list, node(name), 0, false, false))
					.getAccessibleContext().getAccessibleName();
		});
		return read[0];
	}

	/** Averages learned for a node without states come from the data: the title line says so and no cell takes a number. */
	@Test
	public void numbersFromDataCantBeTypedOver() throws Throwable {
		open("new", new FlatLightLaf(), naive());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("Length"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("These numbers come from the data and can't be changed here.",
					((JLabel) named(dock(), "modelTableProblem")).getText());
			assertFalse(window.getTable().getTable().editCellAt(1, 1));
			assertFalse(named(dock(), "modelTableFill").isVisible());
		});
	}

	/** The pages of a table stand on its title line and count cases; Enter and Tab go on to the next page (#2039). */
	@Test
	public void theTitleLineHasThePagesOfAPagedTable() throws Throwable {
		Preferences node = Preferences.userRoot().node("unbbayes-test-case-pages");
		CasesPerPage.useNodeForTests(node);
		try {
			CasesPerPage.set(10);
			open("new", new FlatLightLaf(), wide());
			settle();
			EdtTestSupport.runOnEdt(() -> {
				window.getController().getSENController()
						.setGUIPotentialTableFactory(new PagedGUIPotentialTableFactoryImpl());
				window.getController().createTable(node("Result"));
				assertTrue(window.openTable(node("Result")));
			});
			settle();
			assertPage("1", "to 10 of 36");
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(11, window.getTable().getTable().getColumnCount());
				assertTrue("its own first column", window.getTable().getTable().getColumnModel().getColumn(0).getWidth() > 0);
				assertFalse(((JButton) named(dock().getPlace(), "modelPagePrevious")).isEnabled());
				((JButton) named(dock().getPlace(), "modelPageNext")).doClick(0);
			});
			settle();
			assertPage("11", "to 20 of 36");
			EdtTestSupport.runOnEdt(() -> {
				JTable table = window.getTable().getTable();
				table.changeSelection(1, table.getColumnCount() - 1, false, false);
				press(table, "numberBelow");
			});
			settle();
			assertPage("21", "to 30 of 36");
			EdtTestSupport.runOnEdt(() -> {
				JTable table = window.getTable().getTable();
				assertEquals("the first number of the new page", 1, table.getSelectedColumn());
				assertEquals(0, table.getSelectedRow());
				table.changeSelection(1, table.getColumnCount() - 1, false, false);
				press(table, "numberAfter");
			});
			settle();
			assertPage("27", "to 36 of 36"); // the last page is a whole one
			EdtTestSupport.runOnEdt(() -> dock().getActionMap().get("previousCases").actionPerformed(null));
			settle();
			assertPage("17", "to 26 of 36");
			EdtTestSupport.runOnEdt(() -> type("modelPageFirst", "999"));
			settle();
			assertPage("27", "to 36 of 36");
			EdtTestSupport.runOnEdt(() -> window.getNetWindowEdition().showColumn(34));
			settle();
			EdtTestSupport.runOnEdt(() -> assertEquals("case 35 on the last page", 9, window.getTable().getTable().getSelectedColumn()));
			EdtTestSupport.runOnEdt(() -> {
				JTextField first = (JTextField) named(dock().getPlace(), "modelPageFirst");
				String said = first.getText();
				first.setText("500");
				first.getActionMap().get("pageNumber").actionPerformed(null);
				assertEquals("Esc", said, first.getText());
				first.setText("500");
				for (FocusListener each : first.getFocusListeners()) {
					each.focusLost(new FocusEvent(first, FocusEvent.FOCUS_LOST));
				}
				assertEquals("left without Enter", said, first.getText());
			});
			// only a whole number is taken, and a page has no more cases than it can show
			EdtTestSupport.runOnEdt(() -> {
				for (String part : new String[] {"1,5", "1 000", "1e3", "2.5", "12abc"}) {
					type("modelPagePerPage", part);
					assertEquals(part, 10, CasesPerPage.get());
					assertEquals(part, "10", ((JTextField) named(dock().getPlace(), "modelPagePerPage")).getText());
				}
				type("modelPagePerPage", "1000000");
				assertEquals(CasesPerPage.MOST, CasesPerPage.get());
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				JLabel said = (JLabel) named(dock().getPlace(), "modelTableProblem");
				assertTrue(said.getText(), said.getText().contains("at most 500 cases"));
				node.putInt("casesOnAPage", 1_000_000); // kept by an earlier build
				assertEquals(CasesPerPage.MOST, CasesPerPage.get());
				type("modelPagePerPage", "10");
			});
			settle();
			EdtTestSupport.runOnEdt(() -> type("modelPageFirst", "999"));
			settle();
			assertPage("27", "to 36 of 36");
			// each width is set here: the window of a test starts as wide as its screen lets it
			width(1900);
			EdtTestSupport.runOnEdt(() -> assertTrue("on the title line", pagesBesideTitle()));
			width(700);
			EdtTestSupport.runOnEdt(() -> assertFalse("a line of their own, under the title", pagesBesideTitle()));
			width(1900);
			EdtTestSupport.runOnEdt(() -> assertTrue("back on the title line", pagesBesideTitle()));
			EdtTestSupport.runOnEdt(() -> {
				typeInCell("abc"); // no number: refused, so the page stays
				((JButton) named(dock().getPlace(), "modelPagePrevious")).doClick(0);
			});
			settle();
			assertPage("27", "to 36 of 36");
			EdtTestSupport.runOnEdt(() -> {
				typeInCell("0.9");
				((JButton) named(dock().getPlace(), "modelPagePrevious")).doClick(0);
			});
			settle();
			assertPage("17", "to 26 of 36");
			EdtTestSupport.runOnEdt(() -> assertEquals("what was being typed counts", 0.9f,
					((ProbabilisticNode) node("Result")).getProbabilityFunction().getValue(26 * 2), 0.0001f));
			EdtTestSupport.runOnEdt(() -> {
				typeInCell("0.3"); // on a later page
				assertTrue(window.getTable().getTable().getCellEditor().stopCellEditing());
			});
			settle();
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
			settle();
			EdtTestSupport.runOnEdt(() -> assertEquals("undone", 0.5f,
					((ProbabilisticNode) node("Result")).getProbabilityFunction().getValue(16 * 2), 0.0001f));
			assertPage("17", "to 26 of 36");
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().fillTable(node("Result"), TableFill.SAME));
			settle();
			assertPage("17", "to 26 of 36");
			EdtTestSupport.runOnEdt(() -> type("modelPagePerPage", "36"));
			settle();
			assertPage("1", "to 36 of 36");
			assertEquals("remembered", 36, CasesPerPage.get());
		} finally {
			CasesPerPage.useNodeForTests(null);
			node.removeNode();
		}
	}

	private void assertPage(String first, String rest) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(first, ((JTextField) named(dock().getPlace(), "modelPageFirst")).getText());
			Container pages = (Container) named(dock().getPlace(), "modelTablePages");
			assertTrue(rest, Arrays.stream(pages.getComponents())
					.anyMatch(part -> part instanceof JLabel && rest.equals(((JLabel) part).getText())));
		});
	}

	private void width(int wide) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(wide, 900);
			frame.validate();
		});
		settle();
	}

	/** @return whether the pages stand on the title line of the table's area */
	private boolean pagesBesideTitle() {
		Component pages = named(dock().getPlace(), "modelTablePages");
		Component title = named(dock().getPlace(), "modelTableTitle");
		int apart = SwingUtilities.convertPoint(pages, 0, pages.getHeight() / 2, dock().getPlace()).y
				- SwingUtilities.convertPoint(title, 0, title.getHeight() / 2, dock().getPlace()).y;
		return Math.abs(apart) < title.getHeight();
	}

	/** Types a number in the first cell of the table, without Enter. */
	private void typeInCell(String text) {
		JTable table = window.getTable().getTable();
		table.changeSelection(0, 1, false, false);
		assertTrue(table.editCellAt(0, 1));
		((JTextField) table.getEditorComponent()).setText(text);
	}

	private void type(String field, String text) {
		JTextField in = (JTextField) named(dock().getPlace(), field);
		in.setText(text);
		in.postActionEvent();
	}

	/** A plug-in's tabs are buttons on the title line; only the first tab's table has totals, and a taller tab gets its height. */
	@Test
	public void theTitleLineHasTheTabsOfAPlugin() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		JTable own = new JTable(2, 3);
		JTable other = new JTable(2, 3);
		JTabbedPane tabs = new JTabbedPane();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.openTable(node("D")));
			tabs.addTab("Table", new JScrollPane(own));
			JPanel tall = new JPanel(new BorderLayout());
			tall.add(new JScrollPane(other));
			tall.setPreferredSize(new Dimension(300, 260));
			tabs.addTab("Noisy", tall);
			tabs.addTab("Frequency", new JPanel(new BorderLayout())); // asks for no height
			PagedGUIPotentialTableFactoryImpl factory = new PagedGUIPotentialTableFactoryImpl(
					((ProbabilisticNode) node("D")).getProbabilityFunction());
			tabs.addTab("Opinions", factory.makeTable().getTopComponent());
			dock().show(tabs, node("D"));
		});
		settle();
		int[] low = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("the content only", tabs.getSelectedComponent().getPreferredSize(), tabs.getPreferredSize());
			assertTrue(named(dock().getPlace(), "modelTableFill").isVisible());
			assertEquals(1, count(dock().getPlace(), ColumnTotals.class));
			low[0] = dock().getPlace().getHeight();
			((AbstractButton) named(dock().getPlace(), "modelTableTab1")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("no Fill for a plug-in's table", named(dock().getPlace(), "modelTableFill").isVisible());
			assertEquals(1, count(dock().getPlace(), ColumnTotals.class));
			assertTrue(dock().getPlace().getHeight() + " after " + low[0], dock().getPlace().getHeight() > low[0]);
			((AbstractButton) named(dock().getPlace(), "modelTableTab2")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("a usable height", tabs.getHeight() >= UIScale.scale(100));
			((AbstractButton) named(dock().getPlace(), "modelTableTab3")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("its own pages, not the title line's", 1, count((Container) tabs.getSelectedComponent(), JToolBar.class));
			assertTrue(shownBar((Container) tabs.getSelectedComponent()));
			((AbstractButton) named(dock().getPlace(), "modelTableTab0")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(named(dock().getPlace(), "modelTableFill").isVisible()));
	}

	private static boolean shownBar(Container in) {
		for (Component child : in.getComponents()) {
			if (child instanceof JToolBar ? child.isShowing() : child instanceof Container && shownBar((Container) child)) {
				return true;
			}
		}
		return false;
	}

	private static int count(Container in, Class<?> type) {
		int found = type.isInstance(in) ? 1 : 0;
		for (Component child : in.getComponents()) {
			found += child instanceof Container ? count((Container) child, type) : type.isInstance(child) ? 1 : 0;
		}
		return found;
	}

	/** Result depends on two nodes with long names and many states, which makes a table of 36 columns. */
	private static ProbabilisticNetwork wide() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("wide");
		ProbabilisticNode result = chance(net, "Result", 2);
		for (int i = 1; i <= 2; i++) {
			ProbabilisticNode parent = chance(net, "Cause" + i, 6);
			parent.setDescription("Quality of the seismic structure " + i);
			parent.setName("Quality of the seismic structure " + i);
			Edge edge = new Edge(parent, result);
			try {
				net.addEdge(edge);
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		}
		PotentialTable table = result.getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 0.5f);
		}
		return net;
	}

	private static ProbabilisticNode chance(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		PotentialTable table = node.getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 1f / states);
		}
		node.setPosition(100 + 150 * net.getNodeCount(), 100);
		net.addNode(node);
		return node;
	}

	private static ProbabilisticNetwork naive() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("naive");
		ProbabilisticNode kind = chance(net, "Kind", 2);
		ProbabilisticNode length = new ProbabilisticNode();
		length.setName("Length");
		length.setMean(new double[] {1.5, 2.5});
		length.setStandardDeviation(new double[] {0.1, 0.2});
		length.setPosition(100, 250);
		net.addNode(length);
		try {
			net.addEdge(new Edge(kind, length));
		} catch (Exception e) {
			throw new AssertionError(e);
		}
		return net;
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	private ModelTableDock dock() {
		return window.getNetWindowEdition().getTableDock();
	}

	private void settle() throws Throwable {
		for (int i = 0; i < 4; i++) {
			EdtTestSupport.settle();
		}
	}

	private void doubleClick(Node node) {
		UShape shape = window.getGraphPane().getNodeUShape(node);
		shape.mouseClicked(new MouseEvent(shape, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, shape.getWidth() / 2,
				shape.getHeight() / 2, 2, false, MouseEvent.BUTTON1));
	}

	private static Component named(Component in, String name) {
		if (name.equals(in.getName())) {
			return in;
		}
		if (in instanceof java.awt.Container) {
			for (Component child : ((java.awt.Container) in).getComponents()) {
				Component found = named(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private String title() {
		return ((JLabel) named(dock().getPlace(), "modelTableTitle")).getText();
	}

	private boolean showsTable() {
		return dock().isOpen() && SwingUtilities.isDescendingFrom(window.getTable().getTable(), dock())
				&& window.getTable().getTable().isShowing();
	}

	@Test
	public void theTableOpensUnderTheCanvasAndStaysForTheNextNode() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("closed until it is opened", dock().isOpen());
			window.getGraphPane().selectNode(node("D"));
			assertFalse("a selection doesn't open it", dock().isOpen());
			doubleClick(node("D"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(showsTable());
			assertEquals(node("D"), window.getTableOwner());
			assertTrue(title(), title().contains(NamesPreference.fullNameOf(node("D")).toString()));
			assertTrue("under the canvas",
					SwingUtilities.convertPoint(dock().getPlace(), 0, 0, dock()).y
							>= SwingUtilities.convertPoint(window.getJspGraph(), 0, window.getJspGraph().getHeight(), dock()).y);
			assertTrue("at most half", dock().getPlace().getHeight() <= dock().getHeight() / 2);
			assertTrue("no higher than two rows need", dock().getPlace().getHeight() < dock().getHeight() / 3);
			assertFalse("the name on the canvas isn't edited",
					UShape.STATE_WAIT_EDIT.equals(window.getGraphPane().getNodeUShape(node("D")).getState()));
			window.getGraphPane().setShapeStateAll(UShape.STATE_NONE, null);
			window.getGraphPane().selectNode(node("S"));
			window.getGraphPane().showPanelOf(node("S"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("open for the next node", showsTable());
			assertTrue(title(), title().contains(NamesPreference.fullNameOf(node("S")).toString()));
		});
	}

	@Test
	public void itClosesWithItsButtonWithEscAndWithItsNode() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.openTable(node("D")));
			((AbstractButton) named(dock().getPlace(), "modelTableClose")).doClick(0);
			assertFalse(dock().isOpen());
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			Object esc = dock().getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
					.get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
			dock().getActionMap().get(esc).actionPerformed(null);
			assertFalse(dock().isOpen());
			assertTrue(window.openTable(node("D")));
			window.clearTable(); // as after its node was deleted
			assertFalse(dock().isOpen());
			assertFalse("no node, no table", window.openTable(null));
		});
	}

	@Test
	public void openingPutsTheFocusOnTheFirstNumberAndEscGivesItBack() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			frame.toFront();
			window.getGraphPane().selectNode(node("D"));
			window.getGraphPane().requestFocusInWindow();
		});
		settle();
		boolean[] focused = new boolean[1];
		EdtTestSupport.runOnEdt(() -> focused[0] = window.getGraphPane().isFocusOwner());
		assumeTrue("the window has no focus here", focused[0]);
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertTrue("the focus is in the table", table.isFocusOwner());
			assertEquals(0, table.getSelectedRow());
			assertEquals(1, table.getSelectedColumn());
			pressEscape(table);
			assertFalse(dock().isOpen());
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("back where it was", window.getGraphPane().isFocusOwner());
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().requestFocusInWindow());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			pressEscape(window.getGraphPane());
			assertFalse(dock().isOpen());
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("Esc on the canvas keeps the focus there", window.getGraphPane().isFocusOwner()));
	}

	private static void pressEscape(Component on) {
		on.dispatchEvent(new KeyEvent(on, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE,
				KeyEvent.CHAR_UNDEFINED));
	}

	@Test
	public void aTallerWindowDoesNotMakeTheTableHigher() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		int[] height = new int[1];
		EdtTestSupport.runOnEdt(() -> height[0] = dock().getPlace().getHeight());
		for (int change : new int[] { 150, -250, 100 }) {
			EdtTestSupport.runOnEdt(() -> {
				dock().setSize(dock().getWidth(), dock().getHeight() + change);
				layOut(dock());
				assertEquals("after " + change, height[0], dock().getPlace().getHeight());
			});
		}
	}

	private static void layOut(Component in) {
		in.doLayout();
		if (in instanceof java.awt.Container) {
			for (Component child : ((java.awt.Container) in).getComponents()) {
				layOut(child);
			}
		}
	}

	@Test
	public void aNumberThatIsBeingTypedCountsWhenTheTableCloses() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false); // the editor is only there for a selected cell
			assertTrue(table.editCellAt(0, 1));
			((JTextField) table.getEditorComponent()).setText("0.25");
			((AbstractButton) named(dock().getPlace(), "modelTableClose")).doClick(0);
			assertFalse(table.isEditing());
			assertEquals(0.25f, ((ProbabilisticNode) node("D")).getProbabilityFunction().getValue(0), 1e-6f);
		});
	}

	private PotentialTable tableOf(String name) {
		return ((ProbabilisticNode) node(name)).getProbabilityFunction();
	}

	private JLabel problem() {
		return (JLabel) named(dock().getPlace(), "modelTableProblem");
	}

	private AbstractButton repair() {
		return (AbstractButton) named(dock().getPlace(), "modelTableRepair");
	}

	private ColumnTotals totals() {
		return (ColumnTotals) named(dock().getPlace(), "modelTableTotals");
	}

	@Test
	public void aColumnThatDoesNotAddUpIsSaidAndRepaired() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			tableOf("D").setValue(0, 0.8f); // the first column is 0.9, 0.1
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(problem().isVisible());
			assertTrue(problem().getText(), problem().getText().startsWith("! "));
			assertTrue(problem().getText(), problem().getText().contains("0"));
			assertTrue(repair().isVisible());
			assertEquals("the total stands under its column", "0.9".replace('.', DecimalFormatSymbols.getInstance().getDecimalSeparator()),
					totals().totalOf(1));
			assertEquals("1", totals().totalOf(2));
			repair().doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1f, tableOf("D").getValue(0) + tableOf("D").getValue(1), 1e-6f);
			assertFalse(problem().isVisible());
			assertFalse(repair().isVisible());
			assertEquals("1", totals().totalOf(1));
		});
	}

	@Test
	public void seeBeliefsOpensTheWrongTableWithoutAsking() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			tableOf("D").setValue(4, -0.5f); // the third column
			window.getRefusedTables().setQuestion((parent, title, message, text, buttons) -> {
				throw new AssertionError("asked: " + text);
			});
			window.getNetWindowEdition().getBtnCompile().doClick(0);
		});
		settle();
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.isCompiled());
			assertTrue(showsTable());
			assertEquals(node("D"), window.getTableOwner());
			assertEquals("the wrong column is shown", 3, window.getTable().getTable().getSelectedColumn());
			assertTrue(problem().isVisible());
			assertFalse("a number below 0 can't be divided away", repair().isVisible());
		});
	}

	@Test
	public void aNumberThatIsBeingTypedStaysWithItsNode() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		float[] other = new float[1];
		EdtTestSupport.runOnEdt(() -> {
			other[0] = tableOf("S").getValue(0);
			type("0.35");
			window.getGraphPane().showPanelOf(node("S"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(node("S"), window.getTableOwner());
			assertEquals("the next node keeps its number", other[0], tableOf("S").getValue(0), 1e-6f);
			assertEquals(0.35f, tableOf("D").getValue(0), 1e-6f);
		});
	}

	@Test
	public void escTakesATypedNumberBackAndLeavesTheTableOpen() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			float before = tableOf("D").getValue(0);
			type("0.35");
			pressEscape(window.getTable().getTable()); // as when the cell's field doesn't have the focus
			assertFalse(window.getTable().getTable().isEditing());
			assertTrue(dock().isOpen());
			assertEquals(before, tableOf("D").getValue(0), 1e-6f);
		});
	}

	@Test
	public void removingAStateChangesNoOtherNumberThanTheTypedOne() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectNode(node("D"));
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			PotentialTable table = tableOf("D");
			float[] before = new float[table.tableSize()];
			for (int i = 0; i < before.length; i++) {
				before[i] = table.getValue(i);
			}
			JTable shown = window.getTable().getTable();
			shown.changeSelection(1, 3, false, false);
			assertTrue(shown.editCellAt(1, 3));
			((JTextField) shown.getEditorComponent()).setText("0.35");
			window.getNetWindowEdition().getBtnRemoveState().doClick(0);
			assertEquals(1, node("D").getStatesSize());
			PotentialTable after = tableOf("D");
			for (int column = 0; column < after.tableSize(); column++) {
				// the typed number counted, and filled in the other state of its column before that state went
				assertEquals("column " + column, column == 2 ? 0.65f : before[2 * column], after.getValue(column), 1e-6f);
			}
		});
	}

	@Test
	public void undoWhileANumberIsTypedOnlyUndoes() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		float[] before = new float[1];
		EdtTestSupport.runOnEdt(() -> {
			before[0] = tableOf("D").getValue(0);
			type("0.25");
			window.getTable().getTable().getCellEditor().stopCellEditing();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			type("0.6");
			window.getGraphPane().undo();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(before[0], tableOf("D").getValue(0), 1e-6f);
			assertTrue("redo is still there", window.getGraphPane().canRedo());
			window.getGraphPane().redo();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(0.25f, tableOf("D").getValue(0), 1e-6f));
	}

	@Test
	public void aContinuousNodeHasItsOwnTitle() throws Throwable {
		ProbabilisticNetwork network = asia();
		ContinuousNode continuous = new ContinuousNode();
		continuous.setName("W");
		continuous.setDescription("Weight");
		network.addNode(continuous);
		open("new", new FlatLightLaf(), network);
		settle();
		for (boolean after : new boolean[] { false, true }) {
			EdtTestSupport.runOnEdt(() -> {
				dock().close();
				if (after) {
					assertTrue(window.openTable(node("D")));
				}
				window.getController().createTable(continuous);
				assertTrue("opens", dock().isOpen() || window.getNetWindowEdition().openTable());
				assertTrue(title(), title().contains(NamesPreference.fullNameOf(continuous).toString()));
			});
			settle();
		}
	}

	@Test
	public void aPagedTableOpensWithItsRowsInSight() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setGUIPotentialTableFactory(new PagedGUIPotentialTableFactoryImpl());
			window.getController().createTable(node("D"));
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertTrue("rows in sight: " + table.getVisibleRect(), table.getVisibleRect().height >= table.getPreferredSize().height);
		});
	}

	@Test
	public void theHeadingHasTheParentsFullNames() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			Node first = (Node) tableOf("D").getVariableAt(1);
			assertEquals(NamesPreference.fullNameOf(first),
					window.getTable().getTable().getColumnModel().getColumn(0).getHeaderValue());
			JTableHeader header = window.getTable().getTable().getTableHeader();
			FontMetrics bold = header.getFontMetrics(header.getFont().deriveFont(Font.BOLD));
			for (int i = 1; i < tableOf("D").getVariablesSize(); i++) {
				String name = NamesPreference.fullNameOf((Node) tableOf("D").getVariableAt(i));
				// the column that shows is the one that stays beside the numbers
				assertTrue(name + " is not cut off", keptNames(window.getTable().getTable()).getColumnModel().getColumn(0).getWidth()
						> bold.stringWidth(name));
			}
		});
	}

	@Test
	public void aNumberThatIsBeingTypedCountsBeforeTheRepair() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			tableOf("D").setValue(4, 0.5f);
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			type("0.6");
			repair().doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			PotentialTable table = tableOf("D");
			assertEquals("the typed number counts, and filled in the other state", 0.6f, table.getValue(0), 1e-6f);
			assertTrue(TableCheck.wrongColumnsOf(table).isEmpty());
			assertEquals("the column was scaled", 0.625f, table.getValue(4), 1e-6f);
			assertTrue("nothing is left being typed", !window.getTable().getTable().isEditing());
		});
	}

	@Test
	public void theRepairStaysInSightInANarrowWindow() throws Throwable {
		ProbabilisticNetwork network = asia();
		network.getNode("D").setDescription("Shortness of breath when climbing stairs, as the patient reports it at the first visit");
		open("new", new FlatLightLaf(), network);
		settle();
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(800, 700);
			frame.validate();
			tableOf("D").setValue(4, 0.5f);
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			for (JComponent part : new JComponent[] { problem(), repair() }) {
				assertEquals(part.getName() + " is whole", part.getPreferredSize().width, part.getVisibleRect().width);
				assertEquals(part.getName() + " is in sight", part.getHeight(), part.getVisibleRect().height);
			}
			JTable table = window.getTable().getTable();
			Component under = named(dock().getPlace(), "modelTableTotals").getParent(); // the totals and the line under them
			assertTrue(under.isVisible());
			table.getParent().getParent().setVisible(false); // as under another tab
			assertFalse(under.isVisible());
			table.getParent().getParent().setVisible(true);
			assertTrue(under.isVisible());
		});
	}

	@Test
	public void theNextPageHasTotalsAndFullNamesToo() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setGUIPotentialTableFactory(new PagedGUIPotentialTableFactoryImpl());
			window.getController().createTable(node("D"));
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl pages
					= (PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl) window.getTable();
			pages.setPageSize(4);
			pages.setCurrentPageCell(4);
		});
		settle();
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			assertEquals(NamesPreference.fullNameOf((Node) tableOf("D").getVariableAt(1)),
					table.getColumnModel().getColumn(0).getHeaderValue());
			Component totals = named(dock().getPlace(), "modelTableTotals");
			assertTrue("totals on the second page", totals.isShowing());
			table.setValueAt("0.5", 0, 1);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("the title line follows the new page", problem().isVisible()));
	}

	@Test
	public void whatCannotBeUsedIsSaidOnTheTitleLineUntilTheNextKey() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		String[][] cases = { { "50%", "0.9" }, { "-0.5", "below 0" } };
		List<Object> read = new ArrayList<>();
		EdtTestSupport.runOnEdt(() -> problem().getAccessibleContext().addPropertyChangeListener(e -> {
			if (AccessibleContext.ACCESSIBLE_NAME_PROPERTY.equals(e.getPropertyName())) {
				read.add(e.getNewValue());
			}
		}));
		for (String[] typed : cases) {
			EdtTestSupport.runOnEdt(() -> window.getTable().getTable().setValueAt(typed[0], 0, 1));
			settle();
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(0.9f, tableOf("D").getValue(0), 1e-6f);
				assertTrue(problem().getText(), problem().isVisible() && problem().getText().contains(typed[1]));
				assertTrue(problem().getText(), problem().getText().startsWith("! "));
				assertEquals(problem().getText(), problem().getToolTipText());
				assertTrue("a screen reader is told, without the sign", read.contains(problem().getText().substring(2)));
				pressEscape(window.getTable().getTable());
			});
			settle();
			EdtTestSupport.runOnEdt(() -> assertFalse("gone with the next key", problem().isVisible()));
		}
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, table.getColumnCount() - 1, false, false);
			paste(table, "0.3\t0.4\n");
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("all or nothing", 0.1f, tableOf("D").getValue(6), 1e-6f);
			assertTrue(problem().getText(), problem().getText().contains("there is room for 1"));
			window.getTable().getTable().setValueAt("no", 0, 0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("yes", node("D").getStateAt(0));
			assertTrue(problem().getText(), problem().getText().contains("is a state already"));
		});
	}

	private static void paste(JTable table, String text) {
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
		KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_V, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
		table.getActionForKeyStroke(key).actionPerformed(new ActionEvent(table, ActionEvent.ACTION_PERFORMED, "Paste"));
	}

	@Test
	public void theKeysGoFromNumberToNumber() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			int last = table.getColumnCount() - 1;
			for (int key : new int[] { KeyEvent.VK_TAB, KeyEvent.VK_ENTER }) {
				table.clearSelection();
				press(table, key);
				assertCell(table, 0, 1);
			}
			press(table, KeyEvent.VK_ENTER);
			assertCell(table, 1, 1);
			press(table, KeyEvent.VK_ENTER);
			assertCell(table, 0, 2);
			press(table, KeyEvent.VK_TAB);
			assertCell(table, 0, 3);
			table.changeSelection(0, last, false, false);
			press(table, KeyEvent.VK_TAB);
			assertCell(table, 1, 1); // not the name of the state
			table.changeSelection(0, 1, false, false);
			assertTrue(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_3, '3')));
			((JTextField) table.getEditorComponent()).setText("0.3");
			press((JComponent) table.getEditorComponent(), KeyEvent.VK_RIGHT);
			assertFalse("an arrow counts a number that was typed", table.isEditing());
			assertCell(table, 0, 2);
			assertEquals(0.3f, tableOf("D").getValue(0), 1e-6f);
			assertEquals("the other of two states", 0.7f, tableOf("D").getValue(1), 1e-6f);
			window.getGraphPane().undo();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("one step", 0.9f, tableOf("D").getValue(0), 1e-6f);
			assertEquals(0.1f, tableOf("D").getValue(1), 1e-6f);
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false);
			assertTrue(table.editCellAt(0, 1));
			Object right = ((JComponent) table.getEditorComponent()).getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
			assertFalse("after F2 the arrow moves inside the number", String.valueOf(right).startsWith("cell"));
			table.getCellEditor().cancelCellEditing();
			assertTrue(((JLabel) named(dock().getPlace(), "modelTableHint")).getText().startsWith("Type a number"));
		});
	}

	private static void assertCell(JTable table, int row, int column) {
		assertEquals("row", row, table.getSelectedRow());
		assertEquals("column", column, table.getSelectedColumn());
	}

	private static void press(JComponent on, int key) {
		KeyStroke stroke = KeyStroke.getKeyStroke(key, 0);
		Object name = on.getInputMap().get(stroke);
		on.getActionMap().get(name).actionPerformed(new ActionEvent(on, ActionEvent.ACTION_PERFORMED, null));
	}

	@Test
	public void aCalculatedTableSaysSoAndCanOnlyBeRead() throws Throwable {
		open("new", new FlatLightLaf(), (ProbabilisticNetwork) new NetIO().load(new File("release-examples/bn/net/machine.net")));
		settle();
		Node calculated = window.getSingleEntityNetwork().getNodes().stream().filter(NumericNodes::isCalculated).findFirst().get();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(calculated)));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(problem().getText(), problem().isVisible() && problem().getText().contains(calculated.getName()));
			assertFalse(window.getTable().getTable().isCellEditable(0, 1));
			assertEquals(null, named(dock().getPlace(), "modelTableHint"));
		});
	}

	@Test
	public void namesPastedInAnotherOrderChangeNothing() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		for (String block : new String[] { "no\t0.2\nyes\t0.8\n", "maybe\t0.2\nmaybe\t0.8\n" }) {
			EdtTestSupport.runOnEdt(() -> {
				JTable names = keptNames(window.getTable().getTable());
				names.changeSelection(0, 0, false, false);
				paste(names, block);
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				assertEquals("yes", node("D").getStateAt(0));
				assertEquals("no", node("D").getStateAt(1));
				assertEquals(0.9f, tableOf("D").getValue(0), 1e-6f);
				assertTrue(problem().getText(), problem().getText().contains("is a state already"));
			});
		}
	}

	@Test
	public void aCellOpensWithItsNumberAndOpeningItChangesNothing() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			PotentialTable numbers = tableOf("D");
			numbers.setValue(0, 0.3f);
			numbers.setValue(1, 0.3f);
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false);
			assertTrue(table.editCellAt(0, 1)); // as F2
			JTextField field = (JTextField) table.getEditorComponent();
			focusArrives(field);
			assertTrue("still open", table.isEditing());
			assertEquals("0.3", field.getText());
			assertTrue(table.getCellEditor().stopCellEditing());
			assertEquals("an unfinished column stays as it is", 0.3f, tableOf("D").getValue(1), 1e-6f);
			table.changeSelection(0, 1, false, false);
			assertTrue(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_5, '5')));
			assertEquals("a typed key replaces the number", "", ((JTextField) table.getEditorComponent()).getText());
			table.getCellEditor().cancelCellEditing();
		});
	}

	@Test
	public void theArrowsStayInANameAndAShortcutOpensNothing() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			table.changeSelection(0, 1, false, false);
			assertTrue(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_5, '5')));
			table.getCellEditor().cancelCellEditing(); // the number's arrows are on the field now
			JTable names = keptNames(window.getTable().getTable());
			names.changeSelection(0, 0, false, false);
			assertTrue(names.editCellAt(0, 0));
			JTextField name = (JTextField) names.getEditorComponent();
			for (int key : new int[] { KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT }) {
				assertFalse(String.valueOf(name.getInputMap().get(KeyStroke.getKeyStroke(key, 0))).startsWith("cell"));
			}
			names.getCellEditor().cancelCellEditing();
			table.changeSelection(0, 1, false, false);
			assertFalse(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0,
					InputEvent.META_DOWN_MASK, KeyEvent.VK_S, 's')));
			assertFalse(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0,
					InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_P, (char) 16)));
			assertFalse(table.isEditing());
		});
	}

	@Test
	public void afterARefusedTextTheSelectionStays() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JTable table = window.getTable().getTable();
			for (int key : new int[] { KeyEvent.VK_ENTER, KeyEvent.VK_TAB, KeyEvent.VK_RIGHT }) {
				table.changeSelection(0, 1, false, false);
				assertTrue(table.editCellAt(0, 1, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_5, '5')));
				JTextField field = (JTextField) table.getEditorComponent();
				field.setText("50%");
				press(key == KeyEvent.VK_TAB ? table : field, key); // Tab is the table's key, also while typing
				assertFalse(table.isEditing());
				assertCell(table, 0, 1);
			}
		});
	}

	@Test
	public void theMenuFillChangesTheWholeTableAsOneStepOfUndo() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		float[] before = new float[1];
		EdtTestSupport.runOnEdt(() -> {
			AbstractButton fill = (AbstractButton) named(dock(), "modelTableFill");
			assertTrue(fill.isVisible() && fill.isEnabled());
			assertNull("the list and Apply are today's window's", named(dock(), "cmbFunction"));
			JPopupMenu menu = dock().fillMenu();
			assertFalse("it adds up already", ((JMenuItem) named(menu, "tableFillAddUp")).isEnabled());
			assertFalse("no zeros", ((JMenuItem) named(menu, "tableFillShare")).isEnabled());
			before[0] = tableOf("D").getValue(0);
			window.getTable().getTable().changeSelection(1, 2, false, false);
			((JMenuItem) named(menu, "tableFillSame")).doClick(0);
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(0.5, tableOf("D").getValue(0), 0);
			JTable table = window.getTable().getTable(); // drawn again
			assertEquals(1, table.getSelectedRow());
			assertEquals(2, table.getSelectedColumn());
			assertSame("the keyboard is on the table", table,
					KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
			window.getGraphPane().undo();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(before[0], tableOf("D").getValue(0), 0));
	}

	@Test
	public void fillIsNotThereForANodeWithoutProbabilities() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(window.openTable(node("D"))));
		settle();
		EdtTestSupport.runOnEdt(() -> dock().show(null, null));
		EdtTestSupport.runOnEdt(() -> assertFalse(named(dock().getPlace(), "modelTableFill").isVisible()));
	}

	private static void focusArrives(JTextField field) {
		for (FocusListener listener : field.getFocusListeners()) {
			listener.focusGained(new FocusEvent(field, FocusEvent.FOCUS_GAINED));
		}
	}

	@Test
	public void theFixedFirstColumnShowsTheNameThatWasKept() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().setUseFloatingColumn(true);
			assertTrue(window.openTable(node("D")));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, window.getTable().getTable());
			JTable names = (JTable) ((JViewport) pane.getRowHeader().getView()).getView();
			names.setValueAt("no", 0, 0);
			assertEquals("yes", names.getValueAt(0, 0));
			assertEquals("yes", node("D").getStateAt(0));
		});
	}

	/** Leaves the first number of the table being typed. */
	private void type(String text) {
		JTable table = window.getTable().getTable();
		table.changeSelection(0, 1, false, false);
		assertTrue(table.editCellAt(0, 1));
		((JTextField) table.getEditorComponent()).setText(text);
	}

	@Test
	public void todaysWindowKeepsItsTableAboveTheCanvas() throws Throwable {
		open("classic", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(null, dock());
			assertFalse(window.openTable(node("D")));
		});
	}
}
