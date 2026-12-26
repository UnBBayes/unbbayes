import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.io.File;
import java.util.Locale;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * The tutorial on learning from your own data in the window (#3025): the flights of {@code python/mebn-learning/examples/flights} through all six steps,
 * as a reader does them, with an installed plug-in and the real learning program. At the end it prints the text of each page (see {@code SCENARIO_LOG}), to check
 * the tutorial's numbers. Give it a user folder of its own with {@code -Duser.home}, and a settings folder with {@code UNBBAYES_CONFIG_DIR}: the program counts
 * there how often the test rows were used. Both folders must be new for each theme, or the pages show the run before. TABLES is best a copy named {@code flights}: the window saves its runs next to it. The user's saved program is put back.
 * With {@code ONLY_BEFORE_LEARNING=1} it ends after the pictures of the first two steps.
 *
 * <pre>
 * THEMES=light UNBBAYES_HOME=... UNBBAYES_CONFIG_DIR=... TABLES=.../flights tools/docs-screenshots/capture.sh MebnLearningOwnData PROGRAM docs/assets/tutorials/mebn-learning-own-data [en|pt]
 * </pre>
 */
public class MebnLearningOwnData {

	/** What the tutorial leaves out: the same columns as {@code examples/flights-choices.json}. */
	private static final String[] LEFT_OUT = { "flights.dep_time", "flights.dep_delay", "flights.arr_time", "flights.arr_delay", "flights.air_time",
			"flights.sched_dep_time", "flights.sched_arr_time", "flights.minute", "flights.flight", "flights.month", "flights.day", "weather.month",
			"weather.day", "weather.hour", "weather.wind_gust", "planes.speed" };

	static JInternalFrame window;
	static File out;
	static final StringBuilder WORDS = new StringBuilder();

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
			shoot("01-start");

			MebnLearningColumns.open(window, new File(System.getenv("TABLES")).getAbsoluteFile());
			for (int i = 0; MebnLearningWindow.named(window, "keysPage") != null; i++) { // it opens by itself for each table without a key
				if (i == 3) {
					throw new IllegalStateException("a table needs a key again");
				}
				words("02-keys-" + (i + 1));
				if (i == 0) {
					show("addLink");
					shoot("02-links");
				}
				press("main");
			}
			shoot("03-data");

			press("main");
			words("04-columns-all");
			for (String c : LEFT_OUT) {
				untick(c);
			}
			pick("date", "flights.time_hour");
			select("flights.late");
			shoot("04-columns");
			if (System.getenv("ONLY_BEFORE_LEARNING") != null) {
				return;
			}
			press("main");
			MebnLearningColumns.end(window);
			pick("pickColumn", "late");
			pick("pickValue", "yes");
			shoot("06-quality");
			show("pickCard");
			shoot("06-quality-pick");
			press("step.own.learn");
			words("05-learn");

			press("step.own.review");
			arc("carrier", "model");
			words("07-review");
			press("notTried");
			shoot("07-review-not-tried");
			press("notTried");
			press("asPicture");
			shoot("07-review-picture");
			press("asList");
			arc("late", "hour");
			shoot("07-review-not-clear");

			press("step.own.ask");
			ask("33401");
			shoot("08-ask");
			ask("287351");
			words("08-ask-rain");

			press("step.own.review");
			arc("hour", "humid");
			press("remove");
			words("remove");
			press("main");
			MebnLearningColumns.end(window);
			words("learned-again");
		} finally {
			System.out.println(WORDS);
			restore.run();
			if (System.getenv("ONLY_BEFORE_LEARNING") != null) {
				Shots.quit();
			}
		}
		Shots.quit();
	}

	/** Asks whether the flight was late, as a reader does: the column, the key, Enter, then <i>Ask</i>. */
	private static void ask(String flight) throws Exception {
		ask("late", flight);
	}

	static void ask(String column, String row) throws Exception {
		pick("askColumn", column);
		Shots.onEdt(() -> {
			JTextComponent key = (JTextComponent) MebnLearningWindow.named(window, "askKey0");
			key.setText(row);
			((javax.swing.JTextField) key).postActionEvent();
		});
		Shots.settle();
		until("main");
		press("main");
		for (int i = 0; i < 1200; i++) {
			boolean[] there = new boolean[1];
			Shots.onEdt(() -> there[0] = MebnLearningWindow.named(window, "askHeadline") != null || MebnLearningWindow.named(window, "askFailed") != null);
			if (there[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("no answer");
	}

	/** Chooses an arc in the list, as the reader does. */
	static void arc(String child, String parent) throws Exception {
		Shots.onEdt(() -> {
			JTable list = (JTable) MebnLearningWindow.named(window, "reviewList");
			for (int i = 0; i < list.getRowCount(); i++) {
				if ((parent + " \u2192 " + child).equals(list.getValueAt(i, 0))) {
					list.setRowSelectionInterval(i, i);
					list.scrollRectToVisible(list.getCellRect(i, 0, true));
					return;
				}
			}
			throw new IllegalStateException(parent + " to " + child);
		});
		Shots.settle();
	}

	/** Waits until a button is on: the program first looks up what is known about the row. */
	private static void until(String button) throws Exception {
		for (int i = 0; i < 1200; i++) {
			boolean[] on = new boolean[1];
			Shots.onEdt(() -> on[0] = MebnLearningWindow.named(window, button).isEnabled());
			if (on[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(100);
		}
		shoot("not-on");
		throw new IllegalStateException(button + " is off");
	}

	static void press(String name) throws Exception {
		MebnLearningWindow.press(window, name);
		MebnLearningColumns.read(window);
	}

	/** Scrolls its page until a control is in sight. */
	static void show(String name) throws Exception {
		Shots.onEdt(() -> {
			JComponent c = (JComponent) MebnLearningWindow.named(window, name);
			c.scrollRectToVisible(new Rectangle(0, 0, c.getWidth(), c.getHeight() + 30));
		});
		Shots.settle();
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

	private static void untick(String column) throws Exception {
		select(column);
		JTable list = (JTable) MebnLearningWindow.named(window, "columns");
		if (Boolean.TRUE.equals(list.getValueAt(list.getSelectedRow(), 6))) { // some start unticked
			Shots.onEdt(() -> list.getActionMap().get("tick").actionPerformed(null));
			MebnLearningColumns.read(window);
		} else {
			WORDS.append("already unticked: ").append(column).append('\n');
		}
	}

	static void pick(String combo, String start) throws Exception {
		Shots.onEdt(() -> {
			JComboBox<?> box = (JComboBox<?>) MebnLearningWindow.named(window, combo);
			for (int i = 0; i < box.getItemCount(); i++) {
				if (String.valueOf(box.getItemAt(i)).toLowerCase(Locale.ROOT).startsWith(start)) {
					box.setSelectedIndex(i);
					return;
				}
			}
			throw new IllegalStateException(combo + " has no " + start);
		});
		MebnLearningColumns.read(window);
	}

	static void shoot(String name) throws Exception {
		MebnLearningWindow.shoot(window, out, name);
		words(name);
	}

	static void words(String name) throws Exception {
		WORDS.append("== ").append(name).append('\n');
		Shots.onEdt(() -> words(window));
	}

	/** Adds what a page says to {@link #WORDS}. */
	static void words(Container root) {
		for (Component c : root.getComponents()) {
			if (!c.isVisible()) {
				continue;
			}
			String text = c instanceof JLabel ? ((JLabel) c).getText() : c instanceof AbstractButton ? "[" + ((AbstractButton) c).getText() + "]" : null;
			if (text != null && !text.trim().isEmpty() && !text.equals("[]")) {
				WORDS.append(text.replaceAll("<[^>]+>", "").trim()).append('\n');
			}
			if (c instanceof JTable) {
				JTable t = (JTable) c;
				for (int i = 0; i < t.getRowCount(); i++) {
					for (int j = 0; j < t.getColumnCount(); j++) {
						WORDS.append(t.getValueAt(i, j)).append(" | ");
					}
					WORDS.append('\n');
				}
			} else if (c instanceof JList) {
				WORDS.append(((JList<?>) c).getModel().getSize()).append(" in a list\n");
			} else if (c instanceof Container) {
				words((Container) c);
			}
		}
	}
}
