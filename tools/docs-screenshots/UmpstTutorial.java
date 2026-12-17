import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for the experimental "Write the requirements of a model with UMP-ST" tutorial
 * ({@code docs/tutorials/umpst.md}), issue #506. Run it with the UMP-ST plug-in installed (see
 * {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one the page describes, through the same menus,
 * buttons and forms a reader uses:
 * <ol>
 * <li>{@code 01-new-project.png}: Tools &gt; UMPST, then the window's File &gt; New Project;</li>
 * <li>{@code 02-goal.png}: Add new goal, its description typed, saved;</li>
 * <li>{@code 03-hypotheses.png}: two hypotheses added to the goal, back on the goal's form;</li>
 * <li>{@code 04-entity.png}: the Entities tab, the entity Enterprise saved;</li>
 * <li>{@code 05-entities.png}: back on the Entities tab, two entities;</li>
 * <li>{@code 06-saved.png}: the window's File &gt; Save as, and its message;</li>
 * <li>{@code 07-reopened.png}: the project opened again with the main File &gt; Open.</li>
 * </ol>
 * The UMP-ST window has its own menu bar and forms, in English in every language (#555). Its buttons have only
 * icons, so they are found by their tool tips. Arguments: output folder, the project file to save (it is
 * overwritten).
 */
public final class UmpstTutorial {

	/** The project's texts; {@code UmpstPageTest} checks the page's tables against the same texts. */
	static final String GOAL = "Identify whether a procurement should be audited";
	static final String[] HYPOTHESES = { "Is the winner enterprise run by a front?", "Was competition compromised?" };
	static final String[] ENTITIES = { "Enterprise", "Person" };

	private UmpstTutorial() {
	}

	/**
	 * @param args the output folder and the path of the project file to save
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File project = new File(args[1]).getAbsoluteFile();
		project.delete();
		UnBBayesFrame frame = Shots.start();

		// 1. Tools > UMPST opens the UMP-ST window; its own File > New Project shows the tabs
		Dialogs.clickLater(Dialogs.menuItem(frame, "UMPST"));
		JInternalFrame module = waitForModule(frame);
		Shots.onEdt(() -> {
			try {
				module.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		// the UMP-ST texts in the interface's language (#2308): the plug-in's bundle, through its class loader
		texts = java.util.ResourceBundle.getBundle("unbbayes.gui.umpst.resources.Resources", java.util.Locale.getDefault(),
				module.getClass().getClassLoader());
		JMenuBar bar = Dialogs.component(module.getContentPane(), JMenuBar.class);
		Dialogs.clickLater(item(bar, t("mnNewFile")));
		Shots.settle();
		Shots.shoot(frame, out, "01-new-project.png");

		// 2. A goal: what the model must answer
		// the forms replace the window's content pane (changePanel), so it is looked up again at each step
		Dialogs.clickLater(button(module.getContentPane(), t("hpAddGoal")));
		Shots.settle();
		setText(module.getContentPane(), GOAL);
		Dialogs.click(module.getContentPane(), t("btnSave"));
		Shots.settle();
		Shots.shoot(frame, out, "02-goal.png");

		// 3. Two hypotheses of that goal; each Save opens the hypothesis' form, Return goes back to the goal
		for (String hypothesis : HYPOTHESES) {
			Dialogs.clickLater(button(module.getContentPane(), t("HpAddHyphotesis")));
			Shots.settle();
			setText(module.getContentPane(), hypothesis);
			Dialogs.click(module.getContentPane(), t("btnSave"));
			Shots.settle();
			Dialogs.click(module.getContentPane(), t("btnReturn"));
			Shots.settle();
		}
		Shots.shoot(frame, out, "03-hypotheses.png");
		Dialogs.click(module.getContentPane(), t("btnReturn"));
		Shots.settle();

		// 4. Two entities: the things the model talks about
		JTabbedPane tabs = Dialogs.component(module.getContentPane(), JTabbedPane.class);
		Shots.onEdt(() -> tabs.setSelectedIndex(1));
		Shots.settle();
		for (String entity : ENTITIES) {
			Dialogs.clickLater(button(module.getContentPane(), t("hpAddEntity")));
			Shots.settle();
			setText(module.getContentPane(), entity);
			Dialogs.click(module.getContentPane(), t("btnSave"));
			Shots.settle();
			if (entity.equals(ENTITIES[0])) {
				Shots.shoot(frame, out, "04-entity.png");
			}
			Dialogs.click(module.getContentPane(), t("btnReturn"));
			Shots.settle();
		}
		Shots.shoot(frame, out, "05-entities.png");

		// 5. The window's File > Save as writes the project
		Dialogs.clickLater(item(bar, t("mnSaveAs")));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), project);
		JDialog saved = Dialogs.waitForDialog("OK");
		Dialogs.shootWithDialog(frame, saved, out, "06-saved.png");
		Dialogs.click(saved, "OK");
		Shots.settle();

		// 6. Close the window and open the project again with the main File > Open
		Shots.onEdt(module::dispose);
		Shots.settle();
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), project);
		JInternalFrame reopened = waitForModule(frame);
		Shots.onEdt(() -> {
			try {
				reopened.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.shoot(frame, out, "07-reopened.png");

		Shots.quit();
	}

	/** The UMP-ST plug-in's texts in the interface's language, loaded once its window is open. */
	private static java.util.ResourceBundle texts;

	/** The UMP-ST text of {@code key} in the interface's language, so the scenario runs in English and Portuguese. */
	private static String t(String key) {
		return texts.getString(key);
	}

	/** Waits until the selected window of the main window is a UMP-ST window. */
	private static JInternalFrame waitForModule(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 150; i++) {
			JInternalFrame[] selected = new JInternalFrame[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] != null && selected[0].getClass().getSimpleName().equals("UmpstModule")) {
				Shots.settle();
				return selected[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no UMP-ST window opened");
	}

	/** The item with the given text in one of the menus of the UMP-ST window's own menu bar. */
	private static JMenuItem item(JMenuBar bar, String text) {
		for (int i = 0; i < bar.getMenuCount(); i++) {
			for (int j = 0; j < bar.getMenu(i).getItemCount(); j++) {
				JMenuItem item = bar.getMenu(i).getItem(j);
				if (item != null && text.equals(item.getText())) {
					return item;
				}
			}
		}
		throw new IllegalStateException("no item " + text + " in the UMP-ST menus");
	}

	/** {@link #byTip}, or an error that lists the tool tips of the buttons showing. */
	private static AbstractButton button(Container root, String tip) throws Exception {
		for (int i = 0; i < 25; i++) {
			AbstractButton[] found = new AbstractButton[1];
			Shots.onEdt(() -> found[0] = byTip(root, tip));
			if (found[0] != null) {
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no button with the tool tip " + tip);
	}

	/** The showing button whose tool tip is {@code tip}: the UMP-ST add buttons have only an icon. */
	private static AbstractButton byTip(Container root, String tip) {
		for (Component c : root.getComponents()) {
			if (c instanceof AbstractButton && c.isShowing() && tip.equals(((AbstractButton) c).getToolTipText())) {
				return (AbstractButton) c;
			}
			if (c instanceof Container) {
				AbstractButton inner = byTip((Container) c, tip);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}

	/** Types a description in the first text box of the form showing (Description), as a reader does. */
	private static void setText(Container root, String text) throws Exception {
		List<JTextComponent> boxes = new ArrayList<JTextComponent>();
		collect(root, boxes);
		if (boxes.isEmpty()) {
			throw new IllegalStateException("no text box showing");
		}
		Shots.onEdt(() -> boxes.get(0).setText(text));
	}

	private static void collect(Component c, List<JTextComponent> boxes) {
		if (c instanceof JTextComponent && c.isShowing() && ((JTextComponent) c).isEditable()) {
			boxes.add((JTextComponent) c);
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				collect(child, boxes);
			}
		}
	}
}
