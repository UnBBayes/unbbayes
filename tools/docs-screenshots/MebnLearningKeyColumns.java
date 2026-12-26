import java.io.File;
import java.util.prefs.Preferences;

import javax.swing.JComboBox;
import javax.swing.JInternalFrame;
import javax.swing.JTable;
import javax.swing.JTextField;

import unbbayes.gui.UnBBayesFrame;

/**
 * A column that is part of a key or a link of several columns (#3315): the note at the link, its row on the page <i>Columns</i> without and with a tick, the tick that moves to another
 * table, and a changed value on the page <i>Ask</i>. In an installed plug-in and with the real learning program. Give it a user folder of its own with {@code -Duser.home} (through
 * {@code JAVA_TOOL_OPTIONS}), and new tables for each theme: the window saves its runs next to them. The user's saved program is put back.
 *
 * <pre>
 * python3 tools/docs-screenshots/mebn_learning_tables.py modules/unbbayes.learning.mebn/src/main/resources/unbbayes/learning/mebn/gui/example TABLES
 * THEMES=light UNBBAYES_HOME=... TABLES=... tools/docs-screenshots/capture.sh MebnLearningKeyColumns PROGRAM target/key-columns [en|pt]
 * </pre>
 */
public class MebnLearningKeyColumns {

	private static JInternalFrame window;
	private static File out;

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
		Runnable restore = MebnLearningWindow.keepProgramSetting();
		try {
			Preferences.userRoot().node("unbbayes/learning/mebn/gui").put("mebnLearningProgram", new File(args[1]).getAbsolutePath());
			UnBBayesFrame frame = Shots.start();
			Shots.onEdt(() -> frame.setSize(1300, 980));
			Shots.settle();
			String item = "pt".equals(System.getProperty("user.language")) ? "Aprendizado MEBN..." : "MEBN Learning...";
			Shots.onEdt(() -> Dialogs.menuItem(frame, item).doClick(0));
			Shots.settle();
			window = frame.getDesktop().getSelectedFrame();
			MebnLearningWindow.ready(window);

			MebnLearningColumns.open(window, new File(System.getenv("TABLES"), "airport-tables").getAbsoluteFile());
			Shots.onEdt(() -> ((JTable) MebnLearningWindow.named(window, "tables")).setRowSelectionInterval(2, 2));
			Shots.settle();
			shoot("26-data-note");
			press("editKeys");
			shoot("26-keys-note");
			press("addLink");
			shoot("26-add-link-note");
			press("cancelKeys");
			press("main");
			select("Weather.hour");
			shoot("26-key-columns");
			tick("Weather.hour");
			shoot("26-key-columns-ticked");
			select("Staff.hour");
			shoot("26-key-columns-same");
			tick("Staff.hour");
			shoot("26-key-columns-moved");
			tick("Weather.hour");
			press("main");
			MebnLearningColumns.end(window);
			press("step.own.ask");
			ask();
			shoot("26-ask-only-value");
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	/** Asks about the first flight, and what if its hour was another one. */
	private static void ask() throws Exception {
		Shots.onEdt(() -> {
			JComboBox<?> column = (JComboBox<?>) MebnLearningWindow.named(window, "askColumn");
			for (int i = 0; i < column.getItemCount(); i++) {
				if (String.valueOf(column.getItemAt(i)).startsWith("late")) {
					column.setSelectedIndex(i);
				}
			}
			JTextField key = (JTextField) MebnLearningWindow.named(window, "askKey0");
			key.setText("f1");
			key.postActionEvent();
		});
		until("askKnown");
		Shots.onEdt(() -> {
			JTable known = (JTable) MebnLearningWindow.named(window, "askKnown");
			for (int i = 0; i < known.getRowCount(); i++) {
				if (String.valueOf(known.getValueAt(i, 0)).startsWith("hour")) {
					known.editCellAt(i, 1);
					((JComboBox<?>) known.getEditorComponent()).setSelectedItem("9");
					if (known.isEditing()) {
						known.getCellEditor().stopCellEditing();
					}
					return;
				}
			}
			throw new IllegalStateException("the hour isn't known");
		});
		until("askOnlyValue");
		press("main");
		until("askHeadline");
		Shots.onEdt(() -> {
			JTable known = (JTable) MebnLearningWindow.named(window, "askKnown");
			for (int i = 0; i < known.getRowCount(); i++) {
				System.out.println("KNOWN " + known.getValueAt(i, 0) + " = " + known.getValueAt(i, 1));
			}
			System.out.println("ANSWER " + ((javax.swing.JLabel) MebnLearningWindow.named(window, "askHeadline")).getText().replaceAll("<[^>]+>", ""));
		});
	}

	/** Waits until something is there, and the page isn't busy. */
	private static void until(String name) throws Exception {
		for (int i = 0; i < 1200; i++) {
			boolean[] there = new boolean[1];
			Shots.onEdt(() -> there[0] = MebnLearningWindow.named(window, name) != null && MebnLearningWindow.named(window, name).isShowing()
					&& !MebnLearningWindow.named(window, "cancel").isVisible());
			if (there[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(100);
		}
		shoot("not-there");
		throw new IllegalStateException(name + " isn't there");
	}

	private static void shoot(String name) throws Exception {
		MebnLearningWindow.shoot(window, out, name);
	}

	private static void press(String name) throws Exception {
		MebnLearningWindow.press(window, name);
		MebnLearningColumns.read(window);
	}

	private static void select(String column) throws Exception {
		Shots.onEdt(() -> {
			JTable list = (JTable) MebnLearningWindow.named(window, "columns");
			for (int i = 0; i < list.getRowCount(); i++) {
				if (column.equals(list.getValueAt(i, 2) + "." + list.getValueAt(i, 1))) {
					list.setRowSelectionInterval(i, i);
					return;
				}
			}
			throw new IllegalStateException(column);
		});
		Shots.settle();
	}

	private static void tick(String column) throws Exception {
		select(column);
		Shots.onEdt(() -> ((JTable) MebnLearningWindow.named(window, "columns")).getActionMap().get("tick").actionPerformed(null));
		MebnLearningColumns.read(window);
	}
}
