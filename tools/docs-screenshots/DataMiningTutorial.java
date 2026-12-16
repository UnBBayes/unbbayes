import java.awt.Component;
import java.awt.Container;
import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Learn a decision tree with UnBMiner" ({@code docs/tutorials/data-mining.md}), issues #507,
 * #422 and #443. Run it with the data-mining plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}).
 * Each step is the one the page describes, through the same menus and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-unbminer.png}: Tools &gt; Data Mining Project, the UnBMiner window;</li>
 * <li>{@code 02-types.png}: Select Program &gt; ID3 Classifier, the data file chosen, the dialog that sets the
 * attribute types;</li>
 * <li>{@code 03-attributes.png}: the Attributes tab, with the class attribute {@code play};</li>
 * <li>{@code 04-tree.png}: the learned tree, in the Inference tab;</li>
 * <li>{@code 05-walk.png}: the tree walked for a sunny, humid day: Sunny, then High;</li>
 * <li>{@code 06-nn-settings.png}: Select Program &gt; Neural Network, the same data file opened, its Settings
 * tab (#2097);</li>
 * <li>{@code 07-nn-chart.png}: Learn, then the Training Chart tab: the mean squared error of each epoch, drawn by
 * UnBMiner's own chart in the theme's colours (#1478, #2097).</li>
 * </ol>
 * Arguments: output folder, data file ({@code weather.nominal.arff}).
 * <p>
 * The plug-in's classes are not on the class path when this compiles, so its windows are found by class name
 * and driven through Swing only.
 */
public final class DataMiningTutorial {

	private DataMiningTutorial() {
	}

	/**
	 * @param args the output folder and the path of the data file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. Tools > Data Mining Project opens UnBMiner in its own window, maximized like a network window
		Dialogs.clickLater(Dialogs.menuItem(frame, "Data Mining Project"));
		JInternalFrame unbminer = waitForInternalFrame(frame, "UnBMinerJPFModule");
		Shots.onEdt(() -> {
			try {
				unbminer.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.shoot(frame, out, "01-unbminer.png");

		// 2. Select Program > ID3 Classifier, then its Open button and the data file
		Dialogs.clickLater(item(unbminer.getJMenuBar(), "ID3 Classifier", "Classificador ID3"));
		JInternalFrame id3 = waitForInternalFrame(frame, "DecisionTreeMain");
		Shots.onEdt(() -> {
			try {
				id3.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		Dialogs.clickLater(toolbarButton(id3, 0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		// the attribute types: an internal dialog inside the UnBBayes window
		JOptionPane types = waitForOptionPane(frame);
		Shots.shoot(frame, out, "02-types.png");
		Shots.onEdt(() -> types.setValue(JOptionPane.OK_OPTION));

		// 3. The Attributes tab: the class is the last attribute, play
		Shots.settle();
		Shots.shoot(frame, out, "03-attributes.png");

		// 4. The Learn button builds the tree and shows the Inference tab
		Dialogs.clickLater(toolbarButton(id3, 1));
		Shots.settle();
		Shots.shoot(frame, out, "04-tree.png");

		// 5. Walk the tree for a sunny, humid day: choose sunny, then high
		chooseBranch(id3, "outlook = sunny");
		chooseBranch(id3, "humidity = high");
		Shots.shoot(frame, out, "05-walk.png");

		// 6. Select Program > Neural Network, its Open button and the same data file (#2097)
		Dialogs.clickLater(item(unbminer.getJMenuBar(), "Neural Network", "Rede Neural"));
		JInternalFrame nn = waitForInternalFrame(frame, "NeuralNetworkMain");
		Shots.onEdt(() -> {
			try {
				nn.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.settle();
		Dialogs.clickLater(toolbarButton(nn, 0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JOptionPane nnTypes = waitForOptionPane(frame);
		Shots.onEdt(() -> nnTypes.setValue(JOptionPane.OK_OPTION));
		Shots.settle();
		Shots.shoot(frame, out, "06-nn-settings.png");

		// 7. Learn trains the network on the event thread and opens the Training Chart tab, one point per epoch
		Dialogs.clickLater(toolbarButton(nn, 1));
		Shots.settle();
		Shots.shoot(frame, out, "07-nn-chart.png");

		Shots.quit();
	}

	/** Picks the radio button of a branch in the Inference tab, as a click does, and waits. */
	private static void chooseBranch(Container window, String text) throws Exception {
		AbstractButton[] found = new AbstractButton[1];
		for (int i = 0; i < 50 && found[0] == null; i++) {
			Shots.onEdt(() -> found[0] = Dialogs.button(window, text));
			if (found[0] == null) {
				Thread.sleep(200);
			}
		}
		if (found[0] == null) {
			throw new IllegalStateException("no branch " + text + "; buttons: " + radioButtons(window));
		}
		Dialogs.clickLater(found[0]);
		Shots.settle();
	}

	/** @return the texts of every radio button, for error messages */
	private static String radioButtons(Container root) {
		StringBuilder all = new StringBuilder();
		for (Component c : root.getComponents()) {
			if (c instanceof JRadioButton) {
				all.append('"').append(((JRadioButton) c).getText()).append("\" ");
			}
			if (c instanceof Container) {
				all.append(radioButtons((Container) c));
			}
		}
		return all.toString();
	}

	/** @return the n-th button of the window's tool bar (0 = Open, 1 = Learn) */
	private static AbstractButton toolbarButton(JInternalFrame window, int n) throws Exception {
		javax.swing.JToolBar bar = Dialogs.component(window.getContentPane(), javax.swing.JToolBar.class);
		int seen = 0;
		for (Component c : bar.getComponents()) {
			if (c instanceof AbstractButton && seen++ == n) {
				return (AbstractButton) c;
			}
		}
		throw new IllegalStateException("no tool bar button " + n);
	}

	/** Finds a menu item of an internal window's menu bar by its text in either language. */
	private static JMenuItem item(JMenuBar bar, String... texts) {
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			JMenu menu = bar.getMenu(i);
			for (int j = 0; j < menu.getItemCount(); j++) {
				JMenuItem item = menu.getItem(j);
				if (item == null) {
					continue;
				}
				for (String text : texts) {
					if (text.equals(item.getText())) {
						return item;
					}
				}
				all.append(item.getText()).append(", ");
			}
		}
		throw new IllegalStateException("no menu item " + String.join(" or ", texts) + "; items: " + all);
	}

	/** Waits for an internal window of the given class (simple name) anywhere in the main window. */
	private static JInternalFrame waitForInternalFrame(UnBBayesFrame frame, String simpleName) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> found[0] = findInternal(frame.getRootPane(), simpleName));
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no internal window " + simpleName + " appeared");
	}

	private static JInternalFrame findInternal(Container root, String simpleName) {
		for (Component c : root.getComponents()) {
			if (c instanceof JInternalFrame && c.isShowing() && c.getClass().getSimpleName().equals(simpleName)) {
				return (JInternalFrame) c;
			}
			if (c instanceof Container) {
				JInternalFrame inner = findInternal((Container) c, simpleName);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** Waits for an internal option pane (JOptionPane.showInternal...) anywhere in the main window. */
	private static JOptionPane waitForOptionPane(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JOptionPane[] found = new JOptionPane[1];
			Shots.onEdt(() -> {
				JOptionPane pane = Dialogs.component(frame.getLayeredPane(), JOptionPane.class);
				found[0] = pane != null && pane.isShowing() ? pane : null;
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no internal dialog appeared");
	}
}
