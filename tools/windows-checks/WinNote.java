import java.awt.Component;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.prefs.Preferences;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTable;

import unbbayes.gui.UnBBayesFrame;

/** The advice about the columns of a link (#4008) on the three pages that show it, letter for letter: the installed plug-in with the real program. */
public class WinNote {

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

			open(new File(tables, "factory-tables"));
			row(2);
			shoot("data"); says("Data");
			press("editKeys");
			shoot("edit-keys"); says("Edit keys");
			press("cancelKeys");
			open(new File(tables, "a"));
			row(2);
			press("editKeys");
			press("addLink");
			pick("newLinkTo", "Reading");
			Shots.onEdt(() -> { JComponent c = (JComponent) MebnLearningWindow.named(window, "newLinkNoteRead"); c.scrollRectToVisible(new java.awt.Rectangle(0, 0, 10, c.getHeight() + 90)); });
			Shots.settle();
			shoot("add-link"); says("Add a link");
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	/** The designer's words (#4008), with the tables of this example. */
	private static final String EN = "The columns Machine and Day are used to find the row in Reading, so they aren't learned themselves. If one of them matters, add a copy of the matching column to Reading under another name, then read the tables again. Columns of Alarm can then depend on the copy. It isn't learned if it is a date, or if it is used as a link itself. If a link is proposed for it, remove that link.", PT = "As colunas Machine e Day servem para encontrar a linha em Reading, por isso elas n\u00e3o s\u00e3o aprendidas. Se uma delas for importante, inclua em Reading uma c\u00f3pia da coluna correspondente com outro nome e leia as tabelas de novo. Assim, colunas de Alarm podem depender da c\u00f3pia. Ela n\u00e3o \u00e9 aprendida se for uma data, ou se ela mesma for usada como liga\u00e7\u00e3o. Se uma liga\u00e7\u00e3o for proposta para ela, remova essa liga\u00e7\u00e3o.";

	private static void says(String page) throws Exception {
		String want = "pt".equals(System.getProperty("user.language")) ? PT : EN;
		java.util.List<String> all = new java.util.ArrayList<>();
		Shots.onEdt(() -> texts(window, all));
		boolean ok = all.contains(want), old = all.stream().anyMatch(t -> t.contains("to Alarm under another name") || t.contains("inclua em Alarm"));
		System.out.println("CHECK " + (ok && !old ? "ok   " : "FAIL ") + page + ": the corrected advice" + (ok ? "" : ", but the page says " + all));
	}

	private static void texts(java.awt.Container of, java.util.List<String> all) {
		for (Component c : of.getComponents()) {
			if (c instanceof JLabel && c.isShowing() && ((JLabel) c).getText() != null) {
				all.add(((JLabel) c).getText().replaceAll("<[^>]+>", "").replace("&#39;", "'").replace("&quot;", "\"").replace("&amp;", "&").trim());
			}
			if (c instanceof java.awt.Container) {
				texts((java.awt.Container) c, all);
			}
		}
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
