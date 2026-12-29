import java.awt.Component;
import java.awt.Container;
import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.tree.TreePath;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshots for "Try probabilistic relational models (PRM)" ({@code docs/tutorials/prm.md}), issues #502 and
 * #443. Run it with the PRM plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the
 * one the page describes, through the same menus, tabs and buttons a reader uses:
 * <ol>
 * <li>{@code 01-schema.png}: File &gt; Open, the {@code .sql} file opened in the PRM window, the class Person
 * selected in the Schema tab;</li>
 * <li>{@code 02-skeleton.png}: the Skeleton tab, Person's rows, George Washington's BloodType cell selected;</li>
 * <li>{@code 03-compiled.png}: the network the compile button builds, with its probabilities;</li>
 * <li>{@code 04-evidence.png}: O typed in Mary's BloodType cell;</li>
 * <li>{@code 05-given-mary.png}: the network compiled again with that evidence.</li>
 * </ol>
 * The compiler places the nodes at random (#536), so the scenario moves them where a reader would drag them,
 * the same in every image. Arguments: output folder, the {@code .sql} file ({@code BloodType_AUX.sql}).
 */
public final class PrmTutorial {

	/** Where the nodes go, by name: the parents above, George Washington below. */
	private static final Object[][] LAYOUT = {
		{ "Person_Mary_BloodType", 500, 60 },
		{ "AuxPerson_Mary_BloodType", 500, 230 },
		{ "Person_Augustine_BloodType", 100, 230 },
		{ "Person_George Washington_BloodType", 300, 400 },
	};

	private PrmTutorial() {
	}

	/**
	 * @param args the output folder and the path of the {@code .sql} file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(args);
		} catch (Throwable e) {
			// a failed step must end the JVM, or capture.sh waits for ever
			e.printStackTrace();
			System.exit(1);
		}
	}

	private static void run(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open, the .sql file: the PRM plug-in is the only one that opens it
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JInternalFrame prmWindow = waitForWindow(frame, "PRMWindow");
		maximize(prmWindow);
		JTabbedPane tabs = Dialogs.component(prmWindow.getContentPane(), JTabbedPane.class);
		selectClass(tabs, 0, "Person");
		Shots.shoot(frame, out, "01-schema.png");

		// 2. The Skeleton tab: Person's objects; select George Washington's BloodType
		Shots.onEdt(() -> tabs.setSelectedIndex(1));
		selectClass(tabs, 1, "Person");
		JTable table = Dialogs.component((Container) tabs.getComponentAt(1), JTable.class);
		selectCell(table, "George Washington", "BloodType");
		Shots.shoot(frame, out, "02-skeleton.png");

		// 3. Compile PRM using selected cell: a Bayesian network opens, already compiled
		compile(tabs);
		acceptMessage();
		NetworkWindow first = waitForNetworkWindow(frame, null);
		arrange(first);
		printMarginals(first, "compiled");
		Shots.shoot(frame, out, "03-compiled.png");

		// 4. Back in the PRM window, Mary's blood type is O: type it in her BloodType cell
		Shots.onEdt(() -> {
			first.dispose();
			try {
				prmWindow.setSelected(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		JTable table2 = Dialogs.component((Container) tabs.getComponentAt(1), JTable.class);
		int maryRow = row(table2, "Mary");
		int bloodType = table2.getColumnModel().getColumnIndex("BloodType");
		Shots.onEdt(() -> {
			table2.editCellAt(maryRow, bloodType);
			((javax.swing.text.JTextComponent) table2.getEditorComponent()).setText("O");
			table2.getCellEditor().stopCellEditing();
		});
		JTable table3 = Dialogs.component((Container) tabs.getComponentAt(1), JTable.class);
		selectCell(table3, "George Washington", "BloodType");
		Shots.shoot(frame, out, "04-evidence.png");

		// 5. Compile again from George Washington's BloodType
		compile(tabs);
		acceptMessage();
		NetworkWindow second = waitForNetworkWindow(frame, first);
		arrange(second);
		printMarginals(second, "given Mary O");
		Shots.shoot(frame, out, "05-given-mary.png");

		Shots.quit();
	}

	/**
	 * Prints every node's probabilities as the window shows them, {@code marginals <when>: <node> <state>=<percent>%},
	 * so the first-use run ({@code tools/first-use}, #1850) can compare them with the page's answer.
	 *
	 * @param window the compiled network's window
	 * @param when what the network was compiled with, as the check's key names it
	 */
	private static void printMarginals(NetworkWindow window, String when) throws Exception {
		Shots.onEdt(() -> {
			for (Node node : window.getNet().getNodes()) {
				StringBuilder line = new StringBuilder("marginals " + when + ": " + node.getName().replace(' ', '_'));
				unbbayes.prs.bn.ProbabilisticNode p = (unbbayes.prs.bn.ProbabilisticNode) node;
				for (int i = 0; i < p.getStatesSize(); i++) {
					line.append(String.format(java.util.Locale.ROOT, " %s=%.2f%%", p.getStateAt(i), p.getMarginalAt(i) * 100));
				}
				System.out.println(line);
			}
		});
	}

	/** Selects a class by name in the class tree of a tab (0 = Schema, 1 = Skeleton). */
	private static void selectClass(JTabbedPane tabs, int tab, String name) throws Exception {
		Shots.onEdt(() -> {
			JTree tree = Dialogs.component((Container) tabs.getComponentAt(tab), JTree.class);
			for (int i = 0; i < tree.getRowCount(); i++) {
				tree.expandRow(i);
			}
			for (int i = 0; i < tree.getRowCount(); i++) {
				TreePath path = tree.getPathForRow(i);
				if (name.equals(path.getLastPathComponent().toString())) {
					tree.setSelectionPath(path);
					return;
				}
			}
			StringBuilder rows = new StringBuilder();
			for (int i = 0; i < tree.getRowCount(); i++) {
				rows.append(tree.getPathForRow(i).getLastPathComponent()).append("; ");
			}
			throw new IllegalStateException("no class " + name + " in the tree: " + rows);
		});
		Shots.settle();
	}

	/** Selects the cell of a column in the row whose id is given, as a click on it does. */
	private static void selectCell(JTable table, String id, String column) throws Exception {
		int r = row(table, id);
		int c = table.getColumnModel().getColumnIndex(column);
		Shots.onEdt(() -> {
			table.requestFocusInWindow();
			table.changeSelection(r, c, false, false);
		});
		Shots.settle();
	}

	/** @return the row whose id column has this value */
	private static int row(JTable table, String id) {
		int idColumn = table.getColumnModel().getColumnIndex("id");
		for (int r = 0; r < table.getRowCount(); r++) {
			if (id.equals(table.getValueAt(r, idColumn))) {
				return r;
			}
		}
		throw new IllegalStateException("no row " + id);
	}

	/** Clicks the button "Compile PRM using selected cell." of the Skeleton tab. */
	private static void compile(JTabbedPane tabs) {
		// the tool tip is in the interface language (#560): PrmResources, PrmResources_pt
		AbstractButton button = buttonWithTip((Container) tabs.getComponentAt(1), "Compile PRM using selected cell.");
		if (button == null) {
			button = buttonWithTip((Container) tabs.getComponentAt(1), "Compilar o PRM a partir da célula selecionada.");
		}
		if (button == null) {
			throw new IllegalStateException("no compile button");
		}
		Dialogs.clickLater(button);
	}

	/** @return the first button under {@code root} with this tool tip, or null */
	private static AbstractButton buttonWithTip(Container root, String tip) {
		for (Component c : root.getComponents()) {
			if (c instanceof AbstractButton && tip.equals(((AbstractButton) c).getToolTipText())) {
				return (AbstractButton) c;
			}
			if (c instanceof Container) {
				AbstractButton inner = buttonWithTip((Container) c, tip);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** Places the nodes as {@link #LAYOUT} says, maximizes the window and repaints it. */
	private static void arrange(NetworkWindow window) throws Exception {
		Shots.onEdt(() -> {
			for (Object[] place : LAYOUT) {
				Node node = window.getNet().getNode((String) place[0]);
				if (node != null) {
					node.setPosition((Integer) place[1], (Integer) place[2]);
				}
			}
		});
		maximize(window);
		Shots.onEdt(() -> window.getGraphPane().repaint());
		Shots.settle();
	}

	private static void maximize(JInternalFrame window) throws Exception {
		Shots.onEdt(() -> {
			try {
				window.setMaximum(true);
				window.setSelected(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
	}

	/** Waits for an internal window of the given class (simple name) in the main window. */
	private static JInternalFrame waitForWindow(UnBBayesFrame frame, String simpleName) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> {
				for (JInternalFrame f : frame.getDesktop().getAllFrames()) {
					if (f.getClass().getSimpleName().equals(simpleName) && f.isVisible()) {
						found[0] = f;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no " + simpleName + " opened");
	}

	/** Closes the message about unknown parents (#535) that the window shows after compiling. */
	private static void acceptMessage() throws Exception {
		javax.swing.JDialog message = Dialogs.waitForMessage();
		Shots.onEdt(() -> Dialogs.click(message, "OK"));
		Shots.settle();
	}

	/** Waits for a network window other than {@code not}. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame, NetworkWindow not) throws Exception {
		for (int i = 0; i < 300; i++) {
			NetworkWindow[] found = new NetworkWindow[1];
			Shots.onEdt(() -> {
				for (JInternalFrame f : frame.getDesktop().getAllFrames()) {
					if (f instanceof NetworkWindow && f != not && f.isVisible()) {
						found[0] = (NetworkWindow) f;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the compiled network did not open");
	}
}
