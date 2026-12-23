import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Screenshots for the "PRM - RU" part of "Try probabilistic relational models (PRM)"
 * ({@code docs/tutorials/prm.md}), issues #502 and #443. Run it with the PRM - RU plug-in
 * ({@code unbbayes.prs.prm2}) installed (see {@code capture.sh}, {@code UNBBAYES_HOME}):
 * <ol>
 * <li>{@code 06-ru-source.png}: the plug-in's menu item, the "New data source" dialog with the JDBC URL of the
 * example Derby database;</li>
 * <li>{@code 07-ru-schema.png}: the window with the database's tables;</li>
 * <li>{@code 08-ru-dependency.png}: BLOODTYPE clicked twice (parent, then child), the "Select a parent path"
 * dialog with the path through the mother, {@code PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE}
 * (#2384);</li>
 * <li>{@code 09-ru-table.png}: the table's button clicked, after the first table (the share of each blood type in
 * the data, accepted as it is), the second table with the page's numbers typed in;</li>
 * <li>{@code 10-ru-compiled.png}: the PERSON rows shown, XX's empty BLOODTYPE cell clicked, the network that
 * builds, with its probabilities.</li>
 * </ol>
 * The scenario prints the compiled network's probabilities, {@code marginals XX: <node> <state>=<percent>%}, for the
 * first-use run's known answers ({@code tools/first-use/expected.txt}, #1850).
 * Arguments: output folder, a copy of the example database folder ({@code BloodType.db}) at
 * {@code <folder>/plugins/<plug-in>/examples/bloodType/BloodType.db}: Derby writes into the database it opens, and
 * the dialog then shows the URL relative to {@code <folder>}, as a reader types it in the UnBBayes folder.
 */
public final class PrmRuTutorial {

	/** The path through the mother, as the path dialog lists it. */
	private static final String MOTHER_PATH = "PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE";

	/** The blood types in the order the plug-in reads them from the database, the rows of both tables. */
	private static final String[] STATES = { "A", "AB", "B", "O" };

	/**
	 * The page's table, P(child | mother): one column per mother's type, in the order of {@link #STATES}, rows in the
	 * same order. Made-up numbers for the tutorial (the mother's type 70 %, each other 10 %); the same numbers as
	 * {@code BloodTypeQueryTest} in the plug-in's tests.
	 */
	private static final double[][] CHILD_GIVEN_MOTHER = {
		{ 0.7, 0.1, 0.1, 0.1 },
		{ 0.1, 0.7, 0.1, 0.1 },
		{ 0.1, 0.1, 0.7, 0.1 },
		{ 0.1, 0.1, 0.1, 0.7 },
	};

	private PrmRuTutorial() {
	}

	/**
	 * @param args the output folder and the database folder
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

		// 1. The plug-in's item asks for a data source: the JDBC URL of the database
		Dialogs.clickLater(Dialogs.menuItem(frame, "PRM - RU"));
		JDialog source = Dialogs.waitForDialogOfClass("DialogNewDBSchema"); // its title follows the language (#560)
		JTextField url = Dialogs.component(source, JTextField.class);
		// the reader's URL is relative to the UnBBayes folder; here Derby resolves it against derby.system.home
		String path = new File(args[1]).getAbsolutePath();
		int plugins = path.lastIndexOf("/plugins/");
		if (plugins < 0) {
			throw new IllegalArgumentException("the database copy must be in a plugins/ folder: " + path);
		}
		System.setProperty("derby.system.home", path.substring(0, plugins));
		String jdbc = "jdbc:derby:" + path.substring(plugins + 1);
		Shots.onEdt(() -> {
			url.setText(jdbc);
			url.setCaretPosition(0);
		});
		Dialogs.shootWithDialog(frame, source, out, "06-ru-source.png");
		Dialogs.click(source, "OK");

		// 2. The window shows the tables of the database
		JInternalFrame window = null;
		for (int i = 0; i < 300 && window == null; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> found[0] = frame.getSelectedWindow());
			window = found[0];
			if (window == null) {
				Thread.sleep(200);
			}
		}
		if (window == null) {
			throw new IllegalStateException("the PRM - RU window did not open");
		}
		JInternalFrame shown = window;
		Shots.onEdt(() -> {
			try {
				shown.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.shoot(frame, out, "07-ru-schema.png");

		// 3. The dependency: click BLOODTYPE (the parent), then BLOODTYPE again (the child); pick the mother's path
		JTable schema = (JTable) Dialogs.componentOfClass(shown.getContentPane(), "GraphicRelTable");
		if (schema == null) {
			throw new IllegalStateException("no PERSON table in the PRM - RU window");
		}
		int bloodType = rowWith(schema, 1, "BLOODTYPE");
		clickCell(schema, bloodType, 1);
		Shots.settle();
		clickCell(schema, bloodType, 1); // opens the modal path dialog
		JDialog pathDialog = Dialogs.waitForDialogOfClass("ParentPathDialog");
		Shots.onEdt(() -> {
			for (JComboBox<?> combo : combos(pathDialog)) {
				for (int i = 0; i < combo.getItemCount(); i++) {
					if (MOTHER_PATH.equals(String.valueOf(combo.getItemAt(i)).trim())) {
						combo.setSelectedIndex(i);
						return;
					}
				}
			}
			throw new IllegalStateException("the path dialog has no " + MOTHER_PATH);
		});
		Dialogs.shootWithDialog(frame, pathDialog, out, "08-ru-dependency.png");
		Dialogs.click(pathDialog, "OK");
		Shots.settle();

		// 4. The tables: the button in BLOODTYPE's third column; first the table for a person without a mother in
		// the database (filled from the data: accept it), then the table given the mother's type
		clickCell(schema, bloodType, 2);
		JDialog prior = Dialogs.waitForDialogContaining("PrmTable", null);
		Dialogs.click(prior, "Accept", "Aceitar");
		JDialog conditional = Dialogs.waitForDialogContaining("PrmTable", prior);
		JTable cpt = Dialogs.component(conditional, JTable.class);
		Shots.onEdt(() -> {
			// column 0 names the child's states; column 1 + m is the mother's state m
			for (int m = 0; m < STATES.length; m++) {
				for (int c = 0; c < STATES.length; c++) {
					cpt.setValueAt(CHILD_GIVEN_MOTHER[m][c], c, m + 1);
				}
			}
			conditional.pack();
		});
		Dialogs.shootWithDialog(frame, conditional, out, "09-ru-table.png");
		Dialogs.click(conditional, "Accept", "Aceitar");
		Shots.settle();

		// 5. The PERSON rows (the table's button in its title), then XX's empty BLOODTYPE cell: the network
		AbstractButton showRows = buttonWithTip(shown.getContentPane(), "Collapse/Expand", "Recolher/expandir");
		Dialogs.clickLater(showRows);
		JTable rows = waitForRows(shown);
		int xx = rowWith(rows, rows.getColumnModel().getColumnIndex("ID"), "34");
		int rowsBloodType = rows.getColumnModel().getColumnIndex("BLOODTYPE");
		clickCell(rows, xx, rowsBloodType);
		NetworkWindow compiled = waitForNetworkWindow(frame);
		printMarginals(compiled, "XX");
		Shots.shoot(frame, out, "10-ru-compiled.png");
		Shots.quit();
	}

	/**
	 * Selects a cell and sends the table a click, as a reader's click does: the plug-in's tables act in
	 * {@code mouseClicked} on the selected cell. Later on the event thread, since a click can open a modal dialog.
	 */
	private static void clickCell(JTable table, int row, int column) throws Exception {
		Shots.onEdt(() -> table.changeSelection(row, column, false, false));
		SwingUtilities.invokeLater(() -> {
			java.awt.Rectangle cell = table.getCellRect(row, column, true);
			table.dispatchEvent(new MouseEvent(table, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
					cell.x + cell.width / 2, cell.y + cell.height / 2, 1, false, MouseEvent.BUTTON1));
		});
	}

	/** @return the first row whose cell in this column shows the text */
	private static int rowWith(JTable table, int column, String text) {
		for (int r = 0; r < table.getRowCount(); r++) {
			if (text.equals(String.valueOf(table.getValueAt(r, column)).trim())) {
				return r;
			}
		}
		throw new IllegalStateException("no row with " + text + " in column " + column);
	}

	/** @return every combo box under {@code root} */
	private static java.util.List<JComboBox<?>> combos(Container root) {
		java.util.List<JComboBox<?>> found = new java.util.ArrayList<>();
		for (Component c : root.getComponents()) {
			if (c instanceof JComboBox) {
				found.add((JComboBox<?>) c);
			} else if (c instanceof Container) {
				found.addAll(combos((Container) c));
			}
		}
		return found;
	}

	/** @return the first button under {@code root} whose tool tip is one of the texts (EN, PT), never null */
	private static AbstractButton buttonWithTip(Container root, String... tips) {
		AbstractButton found = findButtonWithTip(root, tips);
		if (found == null) {
			throw new IllegalStateException("no button with the tool tip " + String.join(" / ", tips));
		}
		return found;
	}

	private static AbstractButton findButtonWithTip(Container root, String... tips) {
		for (Component c : root.getComponents()) {
			if (c instanceof AbstractButton) {
				for (String tip : tips) {
					if (tip.equals(((AbstractButton) c).getToolTipText())) {
						return (AbstractButton) c;
					}
				}
			}
			if (c instanceof Container) {
				AbstractButton inner = findButtonWithTip((Container) c, tips);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** Waits for the rows of the table, which the window shows under the schema. */
	private static JTable waitForRows(JInternalFrame window) throws Exception {
		for (int i = 0; i < 300; i++) {
			Component[] viewer = new Component[1];
			Shots.onEdt(() -> viewer[0] = Dialogs.componentOfClass(window.getContentPane(), "InstancesTableViewer"));
			if (viewer[0] != null) {
				Shots.settle();
				return Dialogs.component((Container) viewer[0], JTable.class);
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the PERSON rows did not appear");
	}

	/** Waits for the compiled network's window, which the plug-in opens in the main window. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] selected = new JInternalFrame[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] instanceof NetworkWindow) {
				NetworkWindow window = (NetworkWindow) selected[0];
				Shots.onEdt(() -> {
					try {
						window.setMaximum(true);
					} catch (java.beans.PropertyVetoException e) {
						throw new RuntimeException(e);
					}
				});
				Shots.settle();
				return window;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no compiled network opened");
	}

	/**
	 * Prints every node's probabilities, {@code marginals <when>: <node> <state>=<percent>%}, spaces in node names as
	 * {@code _}, for the first-use run's known answers.
	 */
	private static void printMarginals(NetworkWindow window, String when) throws Exception {
		Shots.onEdt(() -> {
			for (Node node : window.getNet().getNodes()) {
				StringBuilder line = new StringBuilder("marginals " + when + ": " + node.getName().replace(' ', '_'));
				ProbabilisticNode p = (ProbabilisticNode) node;
				for (int i = 0; i < p.getStatesSize(); i++) {
					line.append(String.format(Locale.ROOT, " %s=%.2f%%", p.getStateAt(i), p.getMarginalAt(i) * 100));
				}
				System.out.println(line);
			}
		});
	}
}
