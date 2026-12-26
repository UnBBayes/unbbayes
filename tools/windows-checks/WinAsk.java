import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JComboBox;
import javax.swing.JInternalFrame;
import javax.swing.JTable;
import javax.swing.JTextField;

import unbbayes.gui.UnBBayesFrame;

/** #3994: STAGE=kill learns from the tables, asks with a value taken out, and waits to be ended by force while Java works on it. STAGE=again starts afterwards and looks what is left. */
public class WinAsk {
	static JInternalFrame w;
	static File out;
	static final File PLACES = new File(System.getProperty("user.home"), ".unbbayes/mebn-learning-questions");

	static void must(String what, boolean ok) { System.out.println("CHECK " + (ok ? "ok   " : "FAIL ") + what); }

	/** The files of questions, and the text of the one with the user's values. */
	static List<String> kept() throws Exception {
		List<String> all = new ArrayList<>();
		if (PLACES.isDirectory()) try (Stream<Path> s = Files.walk(PLACES.toPath())) { for (Path p : s.filter(Files::isRegularFile).collect(Collectors.toList())) all.add(PLACES.toPath().relativize(p) + (p.endsWith("known.json") ? " = " + new String(Files.readAllBytes(p), "UTF-8") : "")); }
		return all;
	}

	static List<String> children() { return ProcessHandle.current().descendants().filter(ProcessHandle::isAlive).map(p -> p.info().command().orElse("?")).collect(Collectors.toList()); }

	static void press(String n) throws Exception { MebnLearningWindow.press(w, n); MebnLearningColumns.read(w); }

	static boolean there(String n) throws Exception { boolean[] b = new boolean[1]; Shots.onEdt(() -> b[0] = MebnLearningWindow.named(w, n) != null); return b[0]; }

	/** The question of the tutorial, whether flight 33401 was late, up to the blue button. */
	static void question() throws Exception {
		press("step.own.ask");
		Shots.onEdt(() -> { JComboBox<?> b = (JComboBox<?>) MebnLearningWindow.named(w, "askColumn"); for (int i = 0; i < b.getItemCount(); i++) if (String.valueOf(b.getItemAt(i)).startsWith("late")) b.setSelectedIndex(i); });
		MebnLearningColumns.read(w);
		Shots.onEdt(() -> { JTextField key = (JTextField) MebnLearningWindow.named(w, "askKey0"); key.setText("33401"); key.postActionEvent(); });
		for (int i = 0; i < 1200; i++) { boolean[] on = new boolean[1]; Shots.onEdt(() -> on[0] = MebnLearningWindow.named(w, "main").isEnabled()); if (on[0]) break; Thread.sleep(100); }
		Shots.settle();
		Shots.onEdt(() -> { JTable known = (JTable) MebnLearningWindow.named(w, "askKnown"); known.setRowSelectionInterval(0, 0); known.getActionMap().get("tick").actionPerformed(null); });
		Shots.settle();
	}

	public static void main(String[] a) throws Exception {
		out = new File(a[0]); out.mkdirs();
		boolean kill = "kill".equals(System.getenv("STAGE"));
		Runnable restore = MebnLearningWindow.keepProgramSetting();
		Runtime.getRuntime().addShutdownHook(new Thread(restore));
		Preferences.userRoot().node("unbbayes/learning/mebn/gui").put("mebnLearningProgram", a[1]);
		if (!kill) must("before the window opens, the question is still there: " + kept(), !kept().isEmpty());
		UnBBayesFrame frame = Shots.start(); Shots.onEdt(() -> frame.setSize(1300, 980)); Shots.settle();
		Shots.onEdt(() -> Dialogs.menuItem(frame, "MEBN Learning...").doClick(0)); Shots.settle();
		w = frame.getDesktop().getSelectedFrame(); MebnLearningWindow.ready(w);
		if (kill) {
			MebnLearningColumns.open(w, new File(System.getenv("TABLES")));
			while (there("keysPage")) press("main");
			press("main");
			JTable t = (JTable) MebnLearningWindow.named(w, "columns");
			for (int i = 0; i < t.getRowCount(); i++) { int r = i; Shots.onEdt(() -> { String c = t.getValueAt(r, 2) + "." + t.getValueAt(r, 1); if (Boolean.TRUE.equals(t.getValueAt(r, 6)) && !java.util.Arrays.asList("flights.late", "flights.carrier", "flights.origin", "flights.hour", "weather.wind_speed", "weather.precip", "planes.manufacturer").contains(c)) { t.setRowSelectionInterval(r, r); t.getActionMap().get("tick").actionPerformed(null); } }); MebnLearningColumns.read(w); }
			Shots.onEdt(() -> { JComboBox<?> b = (JComboBox<?>) MebnLearningWindow.named(w, "date"); for (int i = 0; i < b.getItemCount(); i++) if (String.valueOf(b.getItemAt(i)).startsWith("flights.time_hour")) b.setSelectedIndex(i); });
			MebnLearningColumns.read(w);
			MebnLearningWindow.shoot(w, out, "columns");
			MebnLearningWindow.press(w, "main"); MebnLearningColumns.end(w);
			question();
			MebnLearningWindow.shoot(w, out, "question");
			Shots.onEdt(() -> ((javax.swing.AbstractButton) MebnLearningWindow.named(w, "main")).doClick(0));
			for (int i = 0; i < 1000 && children().stream().noneMatch(s -> s.matches(".*java(\\.exe)?")); i++) Thread.sleep(10);
			must("Java works on the question: " + children(), children().stream().anyMatch(s -> s.matches(".*java(\\.exe)?")));
			must("its folder has the changed value: " + kept(), kept().stream().anyMatch(s -> s.contains("known.json")));
			restore.run();
			System.out.println("KILL " + ProcessHandle.current().pid()); System.out.flush();
			Thread.sleep(120000); must("somebody ended it", false); System.exit(3);
		}
		long start = System.currentTimeMillis();
		while (!kept().isEmpty() && System.currentTimeMillis() - start < 15000) Thread.sleep(50);
		must("the question that was cut off is gone " + (System.currentTimeMillis() - start) + " ms after the learning window was ready, left: " + kept(), kept().isEmpty());
		Shots.onEdt(() -> { JTable recent = (JTable) MebnLearningWindow.named(w, "recent"); recent.setRowSelectionInterval(0, 0); recent.getActionMap().get("openRun").actionPerformed(null); });
		MebnLearningColumns.end(w);
		question();
		MebnLearningWindow.press(w, "main");
		for (int i = 0; i < 1200 && !there("askHeadline") && !there("askFailed"); i++) Thread.sleep(100);
		Shots.settle(); MebnLearningWindow.shoot(w, out, "answer");
		must("the run opens again, and the same question gets its answer", there("askHeadline"));
		for (int i = 0; i < 100 && !kept().isEmpty(); i++) Thread.sleep(50);
		must("an answered question leaves nothing: " + kept(), kept().isEmpty());
		restore.run();
		Shots.quit();
	}
}
