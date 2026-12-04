import java.awt.Container;
import java.io.File;

import javax.swing.JTabbedPane;
import javax.swing.JTable;

import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshots for "Fill a table with Noisy-MAX" ({@code docs/tutorials/noisy-max.md}), issues #419 and #443.
 * Run it with the NoisyMax plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the
 * one the page describes:
 * <ol>
 * <li>{@code 01-table.png}: {@code Fever.net} opened with File &gt; Open, node Fever selected: its table, all
 * "no";</li>
 * <li>{@code 02-noisy.png}: the Noisy Min/Max/XOR/Add tab, with the three numbers typed in;</li>
 * <li>{@code 03-filled.png}: after Confirm, the Table tab: the whole table filled in;</li>
 * <li>{@code 04-fever.png}: compiled, Fever = yes double-clicked in the evidence tree, then Propagate
 * evidence.</li>
 * </ol>
 * Arguments: output folder, network file ({@code Fever.net}).
 */
public final class NoisyMaxTutorial {

	/** The tab the plug-in adds to the table pane; its name comes from the plug-in's plugin.xml. */
	static final String NOISY_TAB = "Noisy Min/Max/XOR/Add";

	/**
	 * The probability of fever for each cause alone, in the order of the tab's columns: Malaria, Flu, Cold. In
	 * Portuguese they are typed with a decimal comma, as the Portuguese page says.
	 */
	static final String[] VALUES = "pt".equals(java.util.Locale.getDefault().getLanguage())
			? new String[] { "0,9", "0,8", "0,4" }
			: new String[] { "0.9", "0.8", "0.4" };

	private NoisyMaxTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code Fever.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open, then click the node Fever: its table
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		NetworkWindow window = waitForNetworkWindow(frame);
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			Node fever = window.getNet().getNode("Fever");
			pane.selectNode(fever);
			pane.showCPT(fever);
			frame.validate();
		});
		Shots.shoot(frame, out, "01-table.png");

		// 2. The Noisy Min/Max/XOR/Add tab: type the probability of fever for each cause alone
		Shots.onEdt(() -> tabs(window).setSelectedIndex(tabs(window).indexOfTab(NOISY_TAB)));
		Shots.settle();
		Shots.onEdt(() -> {
			JTable table = Dialogs.component((Container) tabs(window).getSelectedComponent(), JTable.class);
			for (int column = 1; column <= VALUES.length; column++) {
				// what typing in the cell and pressing Enter stores
				table.setValueAt(VALUES[column - 1], 0, column);
			}
		});
		Shots.shoot(frame, out, "02-noisy.png");

		// 3. Confirm, then the Table tab
		Shots.onEdt(() -> Dialogs.button((Container) tabs(window).getSelectedComponent(),
				Dialogs.button((Container) tabs(window).getSelectedComponent(), "Confirm") != null ? "Confirm"
						: "Confirmar").doClick());
		Shots.settle();
		Shots.onEdt(() -> tabs(window).setSelectedIndex(0));
		Shots.shoot(frame, out, "03-filled.png");

		// 4. Compile, then Fever = yes and Propagate evidence
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("Fever"), "yes"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.shoot(frame, out, "04-fever.png");

		Shots.quit();
	}

	/** @return the tabs above the drawing: Table and the plug-in's tabs */
	private static JTabbedPane tabs(NetworkWindow window) {
		return Dialogs.component(window, JTabbedPane.class);
	}

	/** Waits for the window of the opened network and maximizes it. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			Object[] selected = new Object[1];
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
		throw new IllegalStateException("the network did not open");
	}
}
