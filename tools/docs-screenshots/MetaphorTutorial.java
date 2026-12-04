import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JList;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.tree.TreePath;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Try the metaphor plug-ins" ({@code docs/tutorials/metaphor.md}), issues #505 and #443.
 * Run it with the Medical Metaphor and AFIN Metaphor plug-ins installed (see {@code capture.sh},
 * {@code UNBBAYES_HOME}). Each step is the one the page describes, through the menus, toolbar buttons and tree
 * clicks a reader uses:
 * <ol>
 * <li>{@code 01-findings.png}: Tools &gt; Medical Metaphor, {@code Cardio7Final4.net} opened with the first
 * toolbar button: the tree of findings;</li>
 * <li>{@code 02-down.png}: <i>Síndrome de Down</i> checked <i>Sim</i>;</li>
 * <li>{@code 03-report-down.png}: the third toolbar button: the likely and unlikely diagnoses;</li>
 * <li>{@code 04-ecg.png}: back on the first tab, the ECG finding checked too;</li>
 * <li>{@code 05-report-ecg.png}: the diagnoses again, with the report of the likely one;</li>
 * <li>{@code 06-afin.png}: Tools &gt; AFIN Metaphor on {@code asia.net}, two findings, the result.</li>
 * </ol>
 * The plug-ins' classes are reached through Swing types only, so this compiles without their jars.
 * Arguments: output folder, {@code Cardio7Final4.net} (its folder must also hold {@code asia.net}).
 */
public final class MetaphorTutorial {

	private MetaphorTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code Cardio7Final4.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File cardio = new File(args[1]);
		File asia = new File(cardio.getParentFile(), "asia.net");
		UnBBayesFrame frame = Shots.start();

		// 1. Tools > Medical Metaphor, then its first toolbar button opens a network
		JInternalFrame medical = openModule(frame, cardio, "Medical Metaphor", "Metáfora Médica");
		JTree tree = Dialogs.component(medical.getContentPane(), JTree.class);
		showRow(tree, "Síndrome de Down");
		Shots.shoot(frame, out, "01-findings.png");

		// 2. A child with Down syndrome: click "Sim" (yes) under it
		clickState(tree, "Síndrome de Down", "Sim");
		Shots.shoot(frame, out, "02-down.png");

		// 3. The third toolbar button: the diagnoses, likely (>= 50 %) and unlikely
		diagnose(medical);
		Shots.shoot(frame, out, "03-report-down.png");

		// 4. Back to the findings: an ECG with a left anterior hemiblock
		JTabbedPane tabs = Dialogs.component(medical.getContentPane(), JTabbedPane.class);
		Shots.onEdt(() -> tabs.setSelectedIndex(0));
		String ecg = "ECG com padrão de hemibloqueio anterior esquerdo";
		clickState(tree, ecg, "Sim");
		showRow(tree, ecg);
		Shots.shoot(frame, out, "04-ecg.png");

		// 5. The diagnoses again; select the likely one to read its report
		diagnose(medical);
		JList<?> likely = Dialogs.component(medical.getContentPane(), JList.class);
		Shots.onEdt(() -> {
			for (int i = 0; i < likely.getModel().getSize(); i++) {
				if (likely.getModel().getElementAt(i).toString().trim().startsWith("Sim")) {
					likely.setSelectedIndex(i);
					return;
				}
			}
			throw new IllegalStateException("no likely diagnosis");
		});
		Shots.shoot(frame, out, "05-report-ecg.png");

		// 6. The AFIN metaphor on the Asia network: X-ray positive, dyspnoea
		Shots.onEdt(() -> medical.dispose());
		JInternalFrame afin = openModule(frame, asia, "AFIN Metaphor");
		JTree afinTree = Dialogs.component(afin.getContentPane(), JTree.class);
		clickState(afinTree, "Positive X-ray?", "yes");
		clickState(afinTree, "Dyspnoea?", "yes");
		diagnose(afin);
		Shots.shoot(frame, out, "06-afin.png");

		Shots.quit();
	}

	/**
	 * Starts a metaphor module from the Tools menu, maximizes it and opens a network with its first toolbar
	 * button.
	 */
	private static JInternalFrame openModule(UnBBayesFrame frame, File net, String... menuTexts) throws Exception {
		Dialogs.clickLater(Dialogs.menuItem(frame, menuTexts));
		JInternalFrame module = waitForModule(frame);
		Shots.onEdt(() -> {
			try {
				module.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Dialogs.clickLater(toolbarButton(module, 0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), net);
		Shots.settle();
		return module;
	}

	/** The third (medical) or second (AFIN) toolbar button: enter the checks and show the result. */
	private static void diagnose(JInternalFrame module) throws Exception {
		JToolBar bar = Dialogs.component(module.getContentPane(), JToolBar.class);
		AbstractButton last = (AbstractButton) bar.getComponent(bar.getComponentCount() - 1);
		Shots.onEdt(last::doClick);
		Shots.settle();
		JDialog error = null;
		for (java.awt.Window w : java.awt.Window.getWindows()) {
			if (w instanceof JDialog && w.isShowing()) {
				error = (JDialog) w;
			}
		}
		if (error != null) {
			throw new IllegalStateException("the module reported an error: " + error.getTitle());
		}
	}

	private static AbstractButton toolbarButton(JInternalFrame module, int index) {
		JToolBar bar = Dialogs.component(module.getContentPane(), JToolBar.class);
		return (AbstractButton) bar.getComponent(index);
	}

	/** Waits for the module's window, the selected internal frame once the menu item ran. */
	private static JInternalFrame waitForModule(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] selected = new JInternalFrame[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] != null) {
				Shots.settle();
				return selected[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the metaphor window did not open");
	}

	/**
	 * Left-clicks the row of a state under a finding, as a reader does: the click checks it YES, and the other
	 * states of the finding NO.
	 */
	private static void clickState(JTree tree, String finding, String state) throws Exception {
		Shots.onEdt(() -> {
			int row = stateRow(tree, finding, state);
			tree.scrollRowToVisible(row);
			Rectangle r = tree.getRowBounds(row);
			int x = r.x + r.width / 2, y = r.y + r.height / 2;
			tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
					InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
		});
		Shots.settle();
	}

	/** Scrolls the tree so that a finding and its states are in sight, near the top. */
	private static void showRow(JTree tree, String finding) throws Exception {
		Shots.onEdt(() -> {
			int row = stateRow(tree, finding, null);
			Rectangle r = tree.getRowBounds(row);
			Rectangle visible = tree.getVisibleRect();
			tree.scrollRectToVisible(new Rectangle(0, Math.max(0, r.y - r.height * 3), 1, visible.height));
		});
	}

	/** The row of a finding ({@code state == null}) or of one of its states, whose text starts with it. */
	private static int stateRow(JTree tree, String finding, String state) {
		for (int row = 0; row < tree.getRowCount(); row++) {
			TreePath path = tree.getPathForRow(row);
			String last = path.getLastPathComponent().toString().trim();
			if (state == null && last.equals(finding)) {
				return row;
			}
			if (state != null && path.getPathCount() > 1 && last.startsWith(state)
					&& path.getParentPath().getLastPathComponent().toString().trim().equals(finding)) {
				return row;
			}
		}
		throw new IllegalStateException("no row " + finding + (state == null ? "" : " = " + state));
	}
}
