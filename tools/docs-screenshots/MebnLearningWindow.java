import java.awt.Component;
import java.awt.Container;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTable;

import unbbayes.gui.UnBBayesFrame;

/**
 * The MEBN Learning window of an installed plug-in, through its real menu item (#3017): the start page without and with the learning
 * program, then each recent run opened, and the first page of the way for the user's own data. The runs are the ones in the list of
 * the user folder, so give it one of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). The user's saved program is put back.
 *
 * <pre>
 * UNBBAYES_HOME=... tools/docs-screenshots/capture.sh MebnLearningWindow PROGRAM target/window [en|pt]
 * </pre>
 *
 * PROGRAM is any file that can be started: it is only looked for, never run. The PATH must have no mebn-learning.
 */
public class MebnLearningWindow {

	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		out.mkdirs();
		Runnable restore = LearnMTheoryTutorial.keepProgramSetting();
		Preferences prefs = Preferences.userRoot().node("unbbayes/learning/mebn/gui");
		try {
			prefs.remove("mebnLearningProgram");
			UnBBayesFrame frame = Shots.start();
			Shots.onEdt(() -> frame.setSize(1300, 980));
			Shots.settle();
			boolean pt = "pt".equals(System.getProperty("user.language"));
			String item = pt ? "Aprendizado MEBN..." : "MEBN Learning...";
			Shots.onEdt(() -> Dialogs.menuItem(frame, item).doClick(0));
			Shots.settle();
			JInternalFrame window = frame.getDesktop().getSelectedFrame();
			ready(window);
			shoot(window, out, "02-start-missing");
			shootFocused(window, out, "focus-link", "howToInstall");
			shootFocused(window, out, "focus-field", "installLine");
			prefs.put("mebnLearningProgram", new File(args[1]).getAbsolutePath());
			Shots.onEdt(() -> Dialogs.menuItem(frame, item).doClick(0)); // the same window comes to the front
			Shots.settle();
			if (frame.getDesktop().getAllFrames().length != 1) {
				throw new IllegalStateException("a second window opened");
			}
			ready(window);
			shoot(window, out, "01-start");
			shootFocused(window, out, "focus-blue-button", "chooseTables");
			shootFocused(window, out, "focus-table", "recent");
			boolean dark = "dark".equals(System.getProperty("unbbayes.theme"));
			Shots.onEdt(() -> theme(!dark));
			ready(window);
			shoot(window, out, "after-theme-change");
			Shots.onEdt(() -> theme(dark));
			ready(window);
			int runs = ((JTable) named(window, "recent")).getRowCount();
			for (int i = 0; i < runs; i++) {
				int row = i;
				Shots.onEdt(() -> {
					JTable table = (JTable) named(window, "recent");
					table.setRowSelectionInterval(row, row);
					table.getActionMap().get("openRun").actionPerformed(null);
				});
				Shots.settle();
				shoot(window, out, "run-" + (i + 1));
				Shots.onEdt(() -> ((AbstractButton) named(window, "startPage")).doClick(0));
				ready(window);
			}
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	/** What View > Theme does, without saving it as the user's choice. */
	private static void theme(boolean dark) {
		try {
			java.lang.reflect.Method setup = unbbayes.gui.Theme.class.getDeclaredMethod("setup", boolean.class);
			setup.setAccessible(true);
			setup.invoke(null, dark);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		com.formdev.flatlaf.FlatLaf.updateUI();
	}

	/** A picture with the keyboard on a control, as far as painting asks: the program must not take the real focus. */
	private static void shootFocused(JInternalFrame window, File dir, String name, String control) throws Exception {
		KeyboardFocusManager old = KeyboardFocusManager.getCurrentKeyboardFocusManager();
		Component focused = named(window, control);
		KeyboardFocusManager.setCurrentKeyboardFocusManager(new DefaultKeyboardFocusManager() {
			@Override
			public Component getFocusOwner() {
				return focused;
			}
		});
		try {
			shoot(window, dir, name);
		} finally {
			KeyboardFocusManager.setCurrentKeyboardFocusManager(old);
		}
	}

	/** Waits until the start page has read the runs. */
	private static void ready(JInternalFrame window) throws Exception {
		for (int i = 0; i < 100; i++) {
			Shots.settle();
			if (((JLabel) named(window, "startStatus")).getText().trim().isEmpty()) {
				return;
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("the start page still reads the runs");
	}

	private static void shoot(JInternalFrame window, File dir, String name) throws Exception {
		File file = new File(dir, name + ".png");
		BufferedImage image = new BufferedImage(window.getWidth() * 2, window.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		Shots.onEdt(() -> {
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			window.printAll(g);
			g.dispose();
		});
		ImageIO.write(image, "png", file);
		System.out.println("wrote " + file + " " + window.getWidth() + "x" + window.getHeight());
	}

	private static Component named(Container root, String name) {
		for (Component c : root.getComponents()) {
			Component found = name.equals(c.getName()) ? c : c instanceof Container ? named((Container) c, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
