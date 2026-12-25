import java.awt.Component;
import java.awt.Container;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.RepaintManager;

import unbbayes.gui.UnBBayesFrame;

/**
 * The MEBN Learning window of an installed plug-in, through its real menu item (#3017): the start page without and with the learning
 * program, an older program (#3252), then each recent run opened, and the first page of the way for the user's own data. The runs are the ones in the list of
 * the user folder, so give it one of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). The user's saved program is put back.
 *
 * <pre>
 * UNBBAYES_HOME=... [WHEEL=mebn_learning-x.whl JAR=mebn-learning-bridge-x.jar UV_DIR=...] tools/docs-screenshots/capture.sh MebnLearningWindow PROGRAM target/window [en|pt]
 * </pre>
 *
 * PROGRAM is any file that can be started. The PATH must have no mebn-learning. With WHEEL, JAR and UV_DIR, the folder of a real uv, it also
 * takes the states of <i>Install</i>, and the last one really installs both files, taken from the disk as if they were the release. First set
 * UV_TOOL_DIR, UV_TOOL_BIN_DIR and MEBN_LEARNING_CACHE to folders of your own, and MEBN_LEARNING_BRIDGE_URL_BASE to the file: address of the
 * folder that has JAR as {@code mebn-learning-v<version>/<name>}.
 *
 * With AGAIN, the number of a stopped check in the list, it goes on with that run, for which PROGRAM must be the real one. With OWN, a script that
 * plays a run from the user's own data, it takes the page that learns for that way (#3020).
 */
public class MebnLearningWindow {

	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		out.mkdirs();
		Runnable restore = keepProgramSetting();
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
			if (System.getenv("WHEEL") != null) {
				install(window, out, new File(System.getenv("WHEEL")), new File(System.getenv("JAR")), new File(System.getenv("UV_DIR")));
				prefs.remove("mebnLearningProgram");
			}
			update(window, out, prefs);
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
				if (named(window, "detailsToggle") != null && i == 0) {
					Shots.onEdt(() -> ((AbstractButton) named(window, "detailsToggle")).doClick(0));
					Shots.settle();
				}
				shoot(window, out, "run-" + (i + 1));
				Shots.onEdt(() -> ((AbstractButton) named(window, "startPage")).doClick(0));
				ready(window);
			}
			if (System.getenv("AGAIN") != null) {
				again(window, out, Integer.parseInt(System.getenv("AGAIN")));
			}
			if (System.getenv("OWN") != null) {
				own(window, out, new File(System.getenv("OWN")));
			}
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	/**
	 * Remembers the program saved in the user's Java preferences: a separate home folder doesn't isolate them on a Mac.
	 *
	 * @return puts the setting back as it is now
	 */
	static Runnable keepProgramSetting() {
		Preferences prefs = Preferences.userRoot().node("unbbayes/learning/mebn/gui"); // ProgramLocator's node and key
		String key = "mebnLearningProgram";
		String saved = prefs.get(key, null);
		return () -> {
			try {
				if (saved == null) {
					prefs.remove(key);
				} else {
					prefs.put(key, saved);
				}
				prefs.flush();
			} catch (BackingStoreException e) {
				throw new IllegalStateException("could not put back the saved mebn-learning program", e);
			}
		};
	}

	/** The page that learns (#3020), with the real program: goes on with a stopped check of the list, stops it, and goes on to its result. */
	private static void again(JInternalFrame window, File out, int row) throws Exception {
		Shots.onEdt(() -> {
			JTable table = (JTable) named(window, "recent");
			table.setRowSelectionInterval(row - 1, row - 1);
			table.getActionMap().get("openRun").actionPerformed(null);
		});
		Shots.settle();
		press(window, "main");
		until(window, "cancel", true);
		Thread.sleep(1500);
		shoot(window, out, "again-running");
		press(window, "cancel");
		shoot(window, out, "again-stopping");
		until(window, "why", true);
		shoot(window, out, "again-cancelled");
		press(window, "main");
		until(window, "cancel", true);
		until(window, "cancel", false);
		if (named(window, "why") != null) {
			shoot(window, out, "again-problem");
			throw new IllegalStateException("the run didn't finish: " + ((JLabel) named(window, "why")).getText());
		}
		shoot(window, out, "again-result");
		press(window, "step.check.learn");
		shoot(window, out, "again-done");
		press(window, "startPage");
		ready(window);
		shoot(window, out, "again-recent");
	}

	/** The same page for the user's own data. Its command comes with #3014, so a script plays it: PROGRAM java stops for lack of Java, PROGRAM wait waits. */
	private static void own(JInternalFrame window, File out, File program) throws Exception {
		Component content = window.getContentPane();
		ClassLoader plugin = content.getClass().getClassLoader();
		Class<?> request = plugin.loadClass("unbbayes.learning.mebn.gui.RunRequest"), path = plugin.loadClass("unbbayes.learning.mebn.gui.LearningPath");
		java.lang.reflect.Field fake = content.getClass().getDeclaredField("fake");
		fake.setAccessible(true);
		for (String mode : new String[] { "java", "wait" }) {
			File dir = java.nio.file.Files.createTempDirectory("own-run").toFile();
			Object asked = java.lang.reflect.Proxy.newProxyInstance(plugin, new Class<?>[] { request }, (proxy, method, a) -> {
				switch (method.getName()) {
				case "getOutDir":
					return dir;
				case "argv":
					java.util.List<Object> argv = new java.util.ArrayList<>((java.util.List<?>) a[0]);
					argv.addAll(java.util.Arrays.asList("learn-data", "--out", dir.getPath()));
					return argv;
				case "missing":
					return new java.util.ArrayList<File>();
				default:
					return method.getReturnType().getConstructor().newInstance();
				}
			});
			fake.set(content, java.util.Arrays.asList(program.getPath(), mode));
			Object own = plugin.loadClass("unbbayes.learning.mebn.gui.LearningPaths").getField("OWN_DATA").get(null);
			Shots.onEdt(() -> {
				try {
					content.getClass().getMethod("learn", path, request, String.class).invoke(content, own, asked, "vehicle-tables");
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
			boolean stops = "java".equals(mode);
			until(window, stops ? "why" : "cancel", true);
			Thread.sleep(1000);
			shoot(window, out, stops ? "07-learn-failed" : "06-learn");
			press(window, "detailsToggle");
			shoot(window, out, stops ? "07-learn-failed-details" : "06-learn-details");
			if (!stops) {
				press(window, "cancel");
				until(window, "why", true);
				shoot(window, out, "learn-cancelled");
			}
		}
	}

	static void press(JInternalFrame window, String name) throws Exception {
		Shots.onEdt(() -> {
			AbstractButton b = (AbstractButton) named(window, name);
			if (!b.isEnabled()) {
				throw new IllegalStateException(name + " is off");
			}
			b.doClick(0);
		});
		Shots.settle();
	}

	/** Waits until a control is there, or gone. */
	static void until(JInternalFrame window, String name, boolean there) throws Exception {
		for (int i = 0; i < 6000; i++) {
			boolean[] found = new boolean[1];
			Shots.onEdt(() -> found[0] = named(window, name) != null);
			if (found[0] == there) {
				Shots.settle();
				return;
			}
			Thread.sleep(50);
		}
		throw new IllegalStateException(name + (there ? " didn't come" : " is still there"));
	}

	/** Each state of the card, through its own buttons. Only where the file comes from, and where uv is, are put in. */
	private static void install(JInternalFrame window, File out, File wheel, File jar, File uv) throws Exception {
		for (String name : new String[] { "UV_TOOL_DIR", "UV_TOOL_BIN_DIR", "MEBN_LEARNING_CACHE", "MEBN_LEARNING_BRIDGE_URL_BASE" }) {
			if (System.getenv(name) == null) {
				throw new IllegalStateException("set " + name + ": this installs a program");
			}
		}
		String sha256 = sha256(wheel), javaPart = sha256(jar), wrong = new String(new char[64]).replace('\0', '0');
		String url = wheel.toURI().toString();
		from(window, url, sha256, javaPart, out); // a folder without uv
		shoot(window, out, "02-start-missing-no-uv");
		from(window, url, sha256, javaPart, uv);
		shoot(window, out, "02-start-missing-install");
		from(window, "http://127.0.0.1:1/" + wheel.getName(), sha256, javaPart, uv);
		click(window);
		shoot(window, out, "02-start-missing-failed");
		from(window, url, wrong, javaPart, uv);
		click(window);
		shoot(window, out, "02-start-missing-wrong-file");
		from(window, url, sha256, wrong, uv);
		click(window);
		shoot(window, out, "02-start-java-part-wrong-file");
		from(window, url, sha256, javaPart, uv);
		shoot(window, out, "02-start-java-part");
		Shots.onEdt(() -> ((AbstractButton) named(window, "install")).doClick(0));
		shoot(window, out, "02-start-java-part-installing");
		done(window);
		if (named(window, "installLine") != null) {
			throw new IllegalStateException("the program wasn't installed");
		}
		System.out.println(((JLabel) named(window, "startStatus")).getText());
		shoot(window, out, "02-start-installed");
	}

	/** An older program (#3252): the card, a copy that uv didn't install, and the line after <i>Go on</i>. The programs are stand-ins; nothing is installed. */
	private static void update(JInternalFrame window, File out, Preferences prefs) throws Exception {
		String went = prefs.get("mebnLearningWentOn", null);
		File dir = java.nio.file.Files.createTempDirectory("older").toFile(), wheel = new File(dir, "mebn_learning-0.3.0-py3-none-any.whl");
		File old = script(new File(dir, "old/mebn-learning"), "echo mebn-learning 0.2.0");
		File uv = script(new File(dir, "bin/uv"), "[ \"$2\" = dir ] && { dirname \"$0\"; exit 0; }; echo 'error: Executable already exists: mebn-learning'; exit 2");
		java.nio.file.Files.write(wheel.toPath(), new byte[] { 1 });
		java.awt.Dimension size = window.getSize();
		try {
			prefs.remove("mebnLearningWentOn");
			prefs.put("mebnLearningProgram", old.getPath());
			String url = wheel.toURI().toString(), sha256 = sha256(wheel);
			from(window, url, sha256, "", new File(dir, "none"));
			shoot(window, out, "03-update-no-uv");
			narrow(window, out, "03-update-no-uv-narrow");
			from(window, url, sha256, "", uv.getParentFile());
			shoot(window, out, "03-update");
			click(window);
			shoot(window, out, "03-update-pipx");
			narrow(window, out, "03-update-pipx-narrow");
			Shots.onEdt(() -> ((AbstractButton) named(window, "goOnWith")).doClick(0));
			ready(window);
			shoot(window, out, "03-went-on");
			shootFocused(window, out, "focus-update-link", "openUpdate");
		} finally {
			if (went == null) {
				prefs.remove("mebnLearningWentOn");
			} else {
				prefs.put("mebnLearningWentOn", went);
			}
		}
	}

	/** At the smallest width that doesn't need the page's own horizontal scroll bar. */
	private static void narrow(JInternalFrame window, File out, String name) throws Exception {
		java.awt.Dimension size = window.getSize();
		Component view = named(window, "install");
		while (!(view.getParent() instanceof javax.swing.JViewport)) {
			view = view.getParent();
		}
		int width = view.getMinimumSize().width + size.width - view.getParent().getWidth();
		Shots.onEdt(() -> window.setSize(width, size.height));
		Shots.settle();
		shoot(window, out, name);
		Shots.onEdt(() -> window.setSize(size));
		Shots.settle();
	}

	private static File script(File file, String line) throws Exception {
		file.getParentFile().mkdirs();
		java.nio.file.Files.write(file.toPath(), ("#!/bin/sh\n" + line + "\n").getBytes("UTF-8"));
		file.setExecutable(true);
		return file;
	}

	private static String sha256(File file) throws Exception {
		StringBuilder hex = new StringBuilder();
		for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(file.toPath()))) {
			hex.append(String.format("%02x", b));
		}
		return hex.toString();
	}

	private static void click(JInternalFrame window) throws Exception {
		Shots.onEdt(() -> ((AbstractButton) named(window, "install")).doClick(0));
		done(window);
	}

	private static void done(JInternalFrame window) throws Exception {
		for (int i = 0; named(window, "installProgress") != null; i++) {
			if (i == 1200) {
				throw new IllegalStateException("the install goes on");
			}
			Thread.sleep(100);
		}
		ready(window);
	}

	private static void from(JInternalFrame window, String url, String sha256, String javaPart, File uv) throws Exception {
		Component page = named(window, "startStatus");
		while (!page.getClass().getSimpleName().equals("StartPage")) {
			page = page.getParent();
		}
		Component start = page;
		ClassLoader plugin = page.getClass().getClassLoader();
		java.lang.reflect.Constructor<?> file = plugin.loadClass("unbbayes.learning.mebn.gui.ProgramFile")
				.getDeclaredConstructor(String.class, String.class, String.class, String.class);
		file.setAccessible(true);
		java.lang.reflect.Constructor<?> installer = plugin.loadClass("unbbayes.learning.mebn.gui.ProgramInstaller")
				.getDeclaredConstructor(file.getDeclaringClass(), java.util.List.class, boolean.class);
		installer.setAccessible(true);
		java.lang.reflect.Field field = page.getClass().getDeclaredField("installer");
		field.setAccessible(true);
		String version = new File(url).getName().split("-")[1];
		Object made = installer.newInstance(file.newInstance(version, url, sha256, javaPart), java.util.Collections.singletonList(uv),
				System.getProperty("os.name").startsWith("Windows"));
		field.set(page, made);
		java.lang.reflect.Field failed = page.getClass().getDeclaredField("failed");
		failed.setAccessible(true);
		failed.set(page, null);
		java.lang.reflect.Method refresh = page.getClass().getDeclaredMethod("refresh");
		refresh.setAccessible(true);
		Shots.onEdt(() -> {
			javax.swing.SwingUtilities.updateComponentTreeUI(start); // builds the page again
			try {
				refresh.invoke(start); // and asks the program for its version
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		ready(window);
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
	static void shootFocused(JInternalFrame window, File dir, String name, String control) throws Exception {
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
	static void ready(JInternalFrame window) throws Exception {
		for (int i = 0; i < 100; i++) {
			Shots.settle();
			if (!((JLabel) named(window, "startStatus")).getText().endsWith("…")) {
				return;
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("the start page still reads the runs");
	}

	static void shoot(JInternalFrame window, File dir, String name) throws Exception {
		File file = new File(dir, name + ".png");
		BufferedImage image = new BufferedImage(window.getWidth() * 2, window.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		Shots.onEdt(() -> {
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			g.setColor(window.getDesktopPane().getBackground()); // behind the window's shadow
			g.fillRect(0, 0, window.getWidth(), window.getHeight());
			RepaintManager painter = RepaintManager.currentManager(window);
			boolean buffered = painter.isDoubleBufferingEnabled();
			painter.setDoubleBufferingEnabled(false); // the buffer has the size of the screen, half of the picture's
			window.paint(g); // not printAll: a printed table doesn't show which row is chosen
			painter.setDoubleBufferingEnabled(buffered);
			g.dispose();
		});
		ImageIO.write(image, "png", file);
		System.out.println("wrote " + file + " " + window.getWidth() + "x" + window.getHeight());
	}

	static Component named(Container root, String name) {
		for (Component c : root.getComponents()) {
			Component found = name.equals(c.getName()) ? c : c instanceof Container ? named((Container) c, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
