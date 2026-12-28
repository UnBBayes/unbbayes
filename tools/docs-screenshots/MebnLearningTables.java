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
 * The pages <i>Data</i> and <i>Edit keys…</i> of the MEBN Learning window (#3019), in an installed plug-in and with the real learning program. Give it a
 * user folder of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). The user's saved program is put back.
 *
 * <pre>
 * python3 tools/docs-screenshots/mebn_learning_tables.py modules/unbbayes.learning.mebn/src/main/resources/unbbayes/learning/mebn/gui/example TABLES
 * UNBBAYES_HOME=... TABLES=... tools/docs-screenshots/capture.sh MebnLearningTables PROGRAM target/tables [en|pt]
 * </pre>
 */
public class MebnLearningTables {

	private static JInternalFrame window;
	private static File out;

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
		File tables = new File(System.getenv("TABLES"));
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

			open(new File(tables, "vehicle-tables"));
			shoot("03-data");
			MebnLearningWindow.shootFocused(window, out, "focus-tables", "tables");
			open(new File(tables, "vehicle-gaps"));
			shoot("04-problems");
			press("choice1.drop-link");
			shoot("04-problems-other-choice");
			press("choice1.leave-rows-out");
			press("showLeftOut");
			shoot("04-rows-left-out");
			press("backToTables");
			press("showTables");
			shoot("04-tables");
			open(new File(tables, "vehicle-broken"));
			shoot("data-unread");
			open(new File(tables, "empty-folder"));
			shoot("data-no-tables");
			open(new File(tables, "vehicle-nokeys"));
			shoot("17-keys-proposed");
			press("cancelKeys");
			shoot("data-no-keys");
			open(new File(tables, "vehicle.sqlite"));
			shoot("data-sqlite");
			open(new File(tables, "vehicle-unlinked"));
			shoot("data-proposed-link");
			open(new File(tables, "factory-tables"));
			row(1);
			press("editKeys");
			shoot("17-keys");
			press("part1");
			shoot("17-keys-repeats");
			press("cancelKeys");
			row(2);
			press("editKeys");
			press("addLink");
			pick("newLinkTo", "Reading");
			Shots.onEdt(() -> {
				javax.swing.JComponent add = (javax.swing.JComponent) MebnLearningWindow.named(window, "addThisLink");
				add.scrollRectToVisible(new java.awt.Rectangle(0, 0, add.getWidth(), add.getHeight() + 20));
			});
			Shots.settle();
			shoot("24-add-link");
			pick("newLinkPart1", "Kind");
			shoot("24-add-link-no-match");
			pick("newLinkPart1", "Day");
			press("addThisLink");
			shoot("24-link-added");
			press("main");
			shoot("24-data");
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
		read();
	}

	private static void row(int row) throws Exception {
		Shots.onEdt(() -> ((JTable) MebnLearningWindow.named(window, "tables")).setRowSelectionInterval(row, row));
		Shots.settle();
	}

	private static void pick(String combo, String value) throws Exception {
		Shots.onEdt(() -> ((JComboBox<?>) MebnLearningWindow.named(window, combo)).setSelectedItem(value));
		read();
	}

	/** Opens tables as the start page does after its dialog. */
	private static void open(File source) throws Exception {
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
		read();
	}

	/** Waits until the program has read the tables: the status line has no more dots at its end. */
	private static void read() throws Exception {
		for (int i = 0; i < 1200; i++) {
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
