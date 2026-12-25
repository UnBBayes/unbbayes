import java.awt.Component;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.prefs.Preferences;

import javax.swing.JComboBox;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTable;

import unbbayes.gui.UnBBayesFrame;

/**
 * The page <i>Columns</i> and <i>Learning settings…</i> of the MEBN Learning window (#3019), and a run on a user's tables, in an installed plug-in and with the real learning program. Give it a
 * user folder of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). The user's saved program is put back.
 *
 * <pre>
 * python3 tools/docs-screenshots/mebn_learning_tables.py modules/unbbayes.learning.mebn/src/main/resources/unbbayes/learning/mebn/gui/example TABLES
 * UNBBAYES_HOME=... TABLES=... tools/docs-screenshots/capture.sh MebnLearningColumns PROGRAM target/columns [en|pt]
 * </pre>
 */
public class MebnLearningColumns {

	private static JInternalFrame window;
	private static File out;

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
		File tables = new File(System.getenv("TABLES"));
		Runnable restore = LearnMTheoryTutorial.keepProgramSetting();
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

			open(window, new File(tables, "vehicle-tables"));
			press("main");
			select("Speed");
			shoot("05-columns");
			MebnLearningWindow.shootFocused(window, out, "focus-columns", "columns");
			press("learningSettings");
			shoot("21-settings");
			press("cancelSettings");
			open(window, new File(tables, "flights"));
			press("main");
			select("Origin");
			shoot("columns-dates-to-choose");
			pick("date", 2);
			shoot("columns-other");
			select("Delay");
			shoot("columns-number");
			select("Origin");
			pick("treatAs", 1);
			shoot("columns-refused");
			select("Ticket");
			shoot("columns-identifier");
			press("learningSettings");
			press("parents3");
			shoot("21-settings-periods");
			press("main");
			shoot("columns-three-parents");
			for (String c : new String[] { "Maker", "Age", "Origin", "Crew", "Delay" }) {
				untick(c);
			}
			shoot("columns-too-few");
			open(window, new File(tables, "wide"));
			press("main");
			press("learningSettings");
			press("parents3");
			shoot("21-time");
			press("main");
			press("main");
			shoot("21-time-question");
			press("backToColumns");
			open(window, new File(tables, "vehicle-tables"));
			press("main");
			press("main");
			end(window);
			press("step.own.learn");
			shoot("06-learn");
			press("step.own.columns");
			shoot("columns-after-a-run");
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	private static void shoot(String name) throws Exception {
		MebnLearningWindow.shoot(window, out, name);
	}

	private static void press(String name) throws Exception {
		MebnLearningWindow.press(window, name);
		read(window);
	}

	private static int row(String column) {
		JTable list = (JTable) MebnLearningWindow.named(window, "columns");
		for (int i = 0; i < list.getRowCount(); i++) {
			if (column.equals(list.getValueAt(i, 1))) {
				return i;
			}
		}
		throw new IllegalStateException(column);
	}

	private static void select(String column) throws Exception {
		Shots.onEdt(() -> ((JTable) MebnLearningWindow.named(window, "columns")).setRowSelectionInterval(row(column), row(column)));
		Shots.settle();
	}

	private static void untick(String column) throws Exception {
		select(column);
		Shots.onEdt(() -> ((JTable) MebnLearningWindow.named(window, "columns")).getActionMap().get("tick").actionPerformed(null));
		read(window);
	}

	private static void pick(String combo, int item) throws Exception {
		Shots.onEdt(() -> ((JComboBox<?>) MebnLearningWindow.named(window, combo)).setSelectedIndex(item));
		read(window);
	}

	/** Waits until the run has ended and its result is open. */
	static void end(JInternalFrame window) throws Exception {
		for (int i = 0; i < 6000; i++) {
			boolean[] done = new boolean[1];
			Shots.onEdt(() -> done[0] = MebnLearningWindow.named(window, "export") != null);
			if (done[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("the run hasn't ended");
	}

	/** Opens tables as the start page does after its dialog. */
	static void open(JInternalFrame window, File source) throws Exception {
		if (MebnLearningWindow.named(window, "startPage") != null) {
			MebnLearningWindow.press(window, "startPage");
			MebnLearningWindow.ready(window);
		}
		Component start = MebnLearningWindow.named(window, "startStatus");
		while (!start.getClass().getSimpleName().equals("StartPage")) {
			start = start.getParent();
		}
		Component page = start;
		Class<?> asker = page.getClass().getClassLoader().loadClass("unbbayes.learning.mebn.gui.StartPage$Asker");
		java.lang.reflect.Field field = page.getClass().getDeclaredField("asker");
		field.setAccessible(true);
		field.set(page, Proxy.newProxyInstance(asker.getClassLoader(), new Class<?>[] { asker }, (proxy, method, a) -> source));
		MebnLearningWindow.press(window, "chooseTables");
		read(window);
	}

	/** Waits until the program has read the tables: the status line has no more dots at its end. At most 5 minutes, since the wide table takes long. */
	static void read(JInternalFrame window) throws Exception {
		for (int i = 0; i < 6000; i++) {
			String[] says = new String[1];
			Shots.onEdt(() -> says[0] = ((JLabel) MebnLearningWindow.named(window, "status")).getText());
			if (!says[0].endsWith("\u2026")) {
				Shots.settle();
				return;
			}
			Thread.sleep(50);
		}
		throw new IllegalStateException("the tables are still being read");
	}
}
