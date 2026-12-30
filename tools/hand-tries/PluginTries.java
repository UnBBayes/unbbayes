import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.RandomAccessFile;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Installs, updates and removes a plug-in in the app as built, with the program's own restart between the steps (issue #4938). A
 * -javaagent: the new process inherits JAVA_TOOL_OPTIONS, so it runs in each one, and a file in its folder says which step is next.
 * The window is the program's own manager; only the address of the list is replaced, by a server on this computer that
 * plugin-tries.py runs. It reaches the program by reflection, so it compiles without the program.
 * <p>
 * Its argument is the folder for the step, the report and the pictures. The script's other values come in environment variables.
 * <p>
 * On Windows the mouse is real and the pictures are of the screen. On a Mac a button is pressed from inside the program and a
 * picture is painted by the program's windows, which needs no permission of macOS.
 */
public final class PluginTries {
	/** The plug-in that the app doesn't bring. */
	private static final String NEW = "unbbayes.metaphor";
	/** A plug-in that the app brings and that another one needs. */
	private static final String BROUGHT = "unbbayes.prs.msbn";
	private static final String NEEDS_IT = "unbbayes.prs.oobn";
	private static final String OLD = "example.madebefore";

	private static final boolean MAC = System.getProperty("os.name").startsWith("Mac");

	private static File out;
	private static Window frame;
	private static int failed;

	public static void premain(String folder, Instrumentation ignored) {
		if (!"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT"))) {
			System.err.println("PluginTries moves the real mouse and changes plug-ins: it runs on GitHub's computers only.");
			System.exit(2);
		}
		Thread script = new Thread(() -> run(new File(folder)), "plugin-tries");
		script.setDaemon(true);
		script.start();
	}

	/** Holds a file open until the process is ended, as a second program would (case 6). */
	public static void main(String[] args) throws Exception {
		try (RandomAccessFile held = new RandomAccessFile(args[0], "r")) {
			System.out.println("holds " + args[0] + ", " + held.length() + " bytes");
			Thread.sleep(600_000);
		}
	}

	private static void run(File folder) {
		out = folder;
		int step = 0;
		try {
			File next = new File(folder, "step");
			step = next.exists() ? Integer.parseInt(read(next).trim()) : 1;
			write(next, String.valueOf(step + 1));
			frame = HandTries.waitForFrame();
			HandTries.start(folder);
			failed = new File(folder, "failed").exists() ? 1 : 0;
			Thread.sleep(8000); // the start's own message comes when the list has arrived, or can't
			HandTries.say("== step " + step + ", " + ProcessHandle.current().info().command().orElse("?") + " " + ProcessHandle.current().pid());
			restarted(step);
			step(step);
		} catch (Throwable e) {
			HandTries.say("FAIL step " + step + ": " + e);
			e.printStackTrace();
			try {
				HandTries.say("texts: " + HandTries.onEdt(PluginTries::texts));
				picture("failed-" + step);
			} catch (Exception again) {
				again.printStackTrace();
			}
			end(false);
		}
	}

	/** Each restart is the program's own: the old process has ended, and this one is the app's. */
	private static void restarted(int step) throws Exception {
		File last = new File(out, "pid");
		if (step > 1) {
			long pid = Long.parseLong(read(last).trim());
			// it starts the new process and only then ends itself, so on a fast computer it can still be ending: allow it a moment
			ProcessHandle before = ProcessHandle.of(pid).orElse(null);
			if (before != null) {
				try {
					before.onExit().get(30, java.util.concurrent.TimeUnit.SECONDS);
				} catch (java.util.concurrent.TimeoutException e) {
					whereItHangs(pid);
					check(false, "the process of the step before has ended");
				}
			}
			String app = MAC ? "UnBBayes.app/Contents/MacOS/UnBBayes" : "UnBBayes.exe";
			check(ProcessHandle.current().info().command().orElse("").endsWith(app), "the new process is the app's");
		}
		write(last, String.valueOf(ProcessHandle.current().pid()));
	}

	private static void step(int step) throws Exception {
		Object holder = call(frame, "getUnbbayesPluginContextHolder");
		Object core = descriptor(holder, (String) call(holder, "getPluginCoreID"));
		Object version = call(core, "getVersion");
		int major = (Integer) call(version, "getMajor");
		File folder = (File) call(holder, "getOwnPluginsDirectory", version);
		HandTries.say("UnBBayes " + version + ", the user's plug-ins " + folder);
		check(folder.getPath().contains(System.getProperty("user.home")), "the folder is the user's");
		switch (step) {
		case 1: // first start, then install
			verdict("1 no message at the first start", others().isEmpty());
			open(holder, "INSTALLED");
			verdict("1 the manager lists what the app brings", shows("Multi-Entity") || shows("MEBN"));
			picture("1-installed-list");
			close();
			open(holder, "MORE");
			press("Install");
			awaitButton("Restart UnBBayes");
			picture("2-waits");
			press("Restart UnBBayes");
			break;
		case 2: // installed: use it, then offer both updates
			verdict("2 " + NEW + " is loaded from the user's folder", from(holder, NEW).startsWith(folder.getPath()));
			close();
			use("2", "Medical Metaphor", NEW + ".");
			picture("2-used");
			write(new File(out, "old-version"), versionOf(holder, NEW));
			write(new File(out, "first-version"), versionOf(holder, NEW));
			close();
			list("plugins2.json");
			open(holder, "INSTALLED");
			for (int i = 0; i < 2 && button("Update") != null; i++) {
				press("Update");
			}
			awaitButton("Restart UnBBayes");
			picture("3-4-wait");
			press("Restart UnBBayes");
			break;
		case 3: // updated: then remove, with a file of the user
			verdict("3 the new version is loaded", !versionOf(holder, NEW).equals(read(new File(out, "old-version"))));
			verdict("3 its row says Updated from", HandTries.onEdt(() -> all().stream().map(PluginTries::textOf)
					.anyMatch(text -> text.contains("Metaphor") && text.contains("Updated from"))));
			verdict("4 the newer " + BROUGHT + " is the one in use", from(holder, BROUGHT).startsWith(folder.getPath()));
			verdict("4 " + NEEDS_IT + " is there with it", descriptor(holder, NEEDS_IT) != null && !from(holder, NEEDS_IT).isEmpty());
			picture("3-4-updated");
			close();
			use("4", "OOBN", "unbbayes.gui.oobn.");
			picture("4-used");
			close();
			open(holder, "INSTALLED");
			File mine = new File(from(holder, NEW), "my-notes.txt");
			write(mine, "mine");
			openRow(NEW);
			press("Remove");
			awaitButton("Restart UnBBayes");
			press("Restart UnBBayes");
			break;
		case 4: // removed: the file is kept; then install again
			verdict("5 it isn't loaded", descriptor(holder, NEW) == null);
			File kept = new File(System.getProperty("user.home"), ".unbbayes/kept");
			verdict("5 the user's file is kept", find(kept, "my-notes.txt") != null);
			picture("5-removed");
			press("Show the files");
			Thread.sleep(5000);
			picture("5-shown");
			close();
			if (MAC) {
				unpackByHand(folder);
				restart();
				break;
			}
			list("plugins1.json");
			open(holder, "MORE");
			press("Install");
			awaitButton("Restart UnBBayes");
			press("Restart UnBBayes");
			break;
		case 5: // Windows: installed again, update it while another program holds its JAR
			if (MAC) {
				verdict("8 a ZIP unpacked by hand, with the quarantine mark, loads", from(holder, NEW).startsWith(folder.getPath()));
				picture("8-by-hand");
				madeBefore(folder, major);
				break;
			}
			close();
			list("plugins2.json");
			open(holder, "INSTALLED");
			press("Update");
			awaitButton("Restart UnBBayes");
			File jar = find(new File(from(holder, NEW)), ".jar");
			ProcessBuilder holds = new ProcessBuilder(System.getenv("PLUGIN_TRIES_JAVA"), "-cp", System.getenv("PLUGIN_TRIES_JAR"),
					"PluginTries", jar.getPath()).inheritIO();
			holds.environment().remove("JAVA_TOOL_OPTIONS"); // else the holder runs this script as well, and takes a step
			Process process = holds.start();
			Thread.sleep(3000);
			check(process.isAlive(), "the JAR is held open");
			write(new File(out, "holder"), String.valueOf(process.pid()));
			press("Restart UnBBayes");
			break;
		case 6: // the change couldn't be made: the old version works; take the cause away
			verdict("6 the old version works", versionOf(holder, NEW).equals(read(new File(out, "old-version"))));
			picture("6-held");
			HandTries.say("texts: " + HandTries.onEdt(PluginTries::texts));
			verdict("6 the message says why", shows("was not updated") && shows("A file was in use"));
			ProcessHandle.of(Long.parseLong(read(new File(out, "holder")).trim())).ifPresent(ProcessHandle::destroyForcibly);
			Thread.sleep(3000);
			close();
			restart();
			break;
		case 7: // finished; then a plug-in made for the UnBBayes before
			verdict("6 the next restart finishes", !versionOf(holder, NEW).equals(read(new File(out, "old-version"))));
			picture("6-finished");
			madeBefore(folder, major);
			break;
		default:
			open(holder, "INSTALLED");
			verdict("7 it is named under Need your attention", shows("Need your attention") && shows(OLD));
			verdict("7 everything else works", descriptor(holder, NEW) != null && descriptor(holder, NEEDS_IT) != null);
			picture("7-old");
			end(true);
		}
	}

	/** Case 7: puts a plug-in made for the UnBBayes before in the user's folder and restarts; ends the run on a 4.x build. */
	private static void madeBefore(File folder, int major) throws Exception {
		if (major < 5) {
			HandTries.say("SKIP 7: this build is UnBBayes " + major + "; older plug-ins are refused from 5 on");
			end(true);
			return;
		}
		// the step that looks for it is the last one, whichever step put it there
		write(new File(out, "step"), "8");
		File old = new File(folder, OLD + "-1.0.0");
		old.mkdirs();
		write(new File(old, "plugin.xml"), "<?xml version=\"1.0\" ?>\n<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
				+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n<plugin id=\"" + OLD + "\" version=\"1.0.0\">\n<requires><import plugin-id=\""
				+ "unbbayes.util.extension.core\" plugin-version=\"" + (major - 1) + ".0.0\" match=\"greater-or-equal\"/></requires>\n</plugin>\n");
		close();
		restart();
	}

	/** Case 8: unpacks the plug-in's ZIP into the user's folder as a person would, and marks each file as downloaded. */
	private static void unpackByHand(File folder) throws Exception {
		File zip = find(new File(System.getenv("PLUGIN_TRIES_SERVED"), "v1"), "-" + read(new File(out, "first-version")) + ".zip");
		for (String[] command : new String[][] { { "ditto", "-x", "-k", zip.getPath(), folder.getPath() },
				{ "xattr", "-r", "-w", "com.apple.quarantine", "0081;00000000;Safari;", folder.getPath() } }) {
			check(new ProcessBuilder(command).inheritIO().start().waitFor() == 0, command[0] + " did it");
		}
	}

	private static void picture(String name) throws Exception {
		if (!MAC) {
			HandTries.picture(name);
			return;
		}
		HandTries.onEdt(() -> {
			int number = new File(out, ".").list((where, each) -> each.endsWith(".png")).length + 1;
			for (Window each : Window.getWindows()) {
				if (each.isShowing() && each.getWidth() > 0) {
					java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(each.getWidth(), each.getHeight(),
							java.awt.image.BufferedImage.TYPE_INT_RGB);
					java.awt.Graphics2D graphics = image.createGraphics();
					each.printAll(graphics);
					graphics.dispose();
					javax.imageio.ImageIO.write(image, "png", new File(out, String.format("%02d-%s.png", number++, name)));
				}
			}
			return null;
		});
	}

	/** Says what a process that should have ended is doing: its state, and where each of its threads stands. */
	private static void whereItHangs(long pid) throws Exception {
		String jdk = System.getenv("PLUGIN_TRIES_JAVA");
		String jstack = jdk == null ? "jstack" : new File(new File(jdk).getParentFile(), MAC ? "jstack" : "jstack.exe").getPath();
		String[][] commands = MAC ? new String[][] { { "ps", "-o", "pid,ppid,stat,etime,command", "-p", String.valueOf(pid) }, { jstack, String.valueOf(pid) } }
				: new String[][] { { jstack, String.valueOf(pid) } };
		for (String[] command : commands) {
			File said = new File(out, "hang.txt");
			ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(said);
			builder.environment().remove("JAVA_TOOL_OPTIONS"); // or the tool would take a step of the trial
			builder.start().waitFor(30, java.util.concurrent.TimeUnit.SECONDS);
			HandTries.say(new String(Files.readAllBytes(said.toPath()), StandardCharsets.UTF_8));
		}
	}

	private static void verdict(String what, boolean passed) throws Exception {
		if (!passed) {
			failed++;
			write(new File(out, "failed"), what);
		}
		HandTries.say((passed ? "PASS " : "FAIL ") + what);
	}

	private static void check(boolean passed, String what) {
		if (!passed) {
			throw new AssertionError("not so: " + what);
		}
	}

	private static void end(boolean complete) {
		try {
			write(new File(out, "done"), complete && failed == 0 ? "passed" : "failed");
		} catch (Exception e) {
			e.printStackTrace();
		}
		Runtime.getRuntime().halt(complete && failed == 0 ? 0 : 1);
	}

	// ---- the program, by reflection

	private static Object call(Object target, String method, Object... arguments) throws Exception {
		for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
			for (Method each : type.getDeclaredMethods()) {
				if (each.getName().equals(method) && each.getParameterCount() == arguments.length) {
					each.setAccessible(true);
					return each.invoke(target, arguments);
				}
			}
		}
		for (Method each : target.getClass().getMethods()) { // default methods of interfaces
			if (each.getName().equals(method) && each.getParameterCount() == arguments.length) {
				each.setAccessible(true);
				return each.invoke(target, arguments);
			}
		}
		throw new NoSuchMethodException(target.getClass() + "." + method);
	}

	/** @return the descriptor of the plug-in that is loaded under this id, or null */
	private static Object descriptor(Object holder, String id) throws Exception {
		Object registry = call(call(holder, "getPluginManager"), "getRegistry");
		for (Object each : (Iterable<?>) call(registry, "getPluginDescriptors")) {
			if (id.equals(call(each, "getId"))) {
				return each;
			}
		}
		return null;
	}

	private static String versionOf(Object holder, String id) throws Exception {
		Object descriptor = descriptor(holder, id);
		return descriptor == null ? "" : String.valueOf(call(descriptor, "getVersion"));
	}

	/** @return the folder that the plug-in is loaded from, or an empty text */
	private static String from(Object holder, String id) throws Exception {
		Object descriptor = descriptor(holder, id);
		if (descriptor == null) {
			return "";
		}
		java.net.URL manifest = (java.net.URL) call(descriptor, "getLocation");
		String address = manifest.toString();
		// a plug-in in a folder has the address file:/…/plugin.xml
		return address.startsWith("file:") ? new File(manifest.toURI()).getParentFile().getPath() : address;
	}

	/** Opens the program's manager on the shelf of this program, whose list comes from the server on this computer. */
	private static void open(Object holder, String view) throws Exception {
		Class<?> window = Class.forName("unbbayes.gui.plugins.PluginManagerWindow", true, ClassLoader.getSystemClassLoader());
		Method openShelf = window.getDeclaredMethod("openShelf", Class.forName("unbbayes.util.extension.manager.UnBBayesPluginContextHolder"));
		openShelf.setAccessible(true);
		Object shelf = openShelf.invoke(null, holder);
		Field field = shelf.getClass().getDeclaredField("download");
		field.setAccessible(true);
		Object download = field.get(shelf); // one object, which the installer and the pictures share
		String address = System.getenv("PLUGIN_TRIES_ADDRESS");
		for (String[] each : new String[][] { { "list", address + "plugins.json" }, { "releases", address } }) {
			Field value = download.getClass().getDeclaredField(each[0]);
			value.setAccessible(true);
			value.set(download, each[1]);
		}
		Constructor<?> constructor = null;
		for (Constructor<?> each : window.getDeclaredConstructors()) {
			if (each.getParameterCount() == 5) {
				constructor = each;
			}
		}
		constructor.setAccessible(true);
		Object chosen = null;
		for (Object each : constructor.getParameterTypes()[3].getEnumConstants()) {
			if (each.toString().equals(view)) {
				chosen = each;
			}
		}
		Consumer<Runnable> quit = again -> {
			try {
				call(frame, "restartWith", again);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		};
		Constructor<?> make = constructor;
		Object second = chosen;
		SwingUtilities.invokeLater(() -> {
			try {
				Window manager = (Window) make.newInstance((JFrame) frame, shelf, Locale.ENGLISH, second, quit);
				call(shelf, "check");
				manager.setVisible(true);
			} catch (Exception e) {
				e.printStackTrace();
			}
		});
		wait("the manager", () -> others().isEmpty() ? null : Boolean.TRUE);
		Thread.sleep(4000); // the list
	}

	/** Quits as the program does and starts it again with its own command, without the manager. */
	private static void restart() throws Exception {
		Class<?> restarter = Class.forName("unbbayes.gui.plugins.Restarter");
		Method getCommand = restarter.getDeclaredMethod("getCommand");
		getCommand.setAccessible(true);
		@SuppressWarnings("unchecked")
		List<String> command = (List<String>) getCommand.invoke(null);
		Runnable again = () -> {
			try {
				new ProcessBuilder(command).inheritIO().start();
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		};
		SwingUtilities.invokeLater(() -> {
			try {
				call(frame, "restartWith", again);
			} catch (Exception e) {
				e.printStackTrace();
			}
		});
	}

	/** Makes the server's list the given one. */
	private static void list(String name) throws Exception {
		File served = new File(System.getenv("PLUGIN_TRIES_SERVED"));
		Files.copy(new File(served, name).toPath(), new File(served, "plugins.json").toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	// ---- what shows, and the mouse

	/** @return the windows that show besides the program's own */
	private static List<Window> others() {
		List<Window> others = new ArrayList<Window>();
		for (Window each : Window.getWindows()) {
			if (each != frame && each.isShowing() && each.getWidth() > 0) {
				others.add(each);
			}
		}
		return others;
	}

	private static List<Component> all() {
		List<Component> found = new ArrayList<Component>();
		for (Window window : others()) {
			collect(window, found);
		}
		return found;
	}

	private static void collect(Component component, List<Component> found) {
		if (component.isVisible()) {
			found.add(component);
			if (component instanceof Container) {
				for (Component each : ((Container) component).getComponents()) {
					collect(each, found);
				}
			}
		}
	}

	private static String textOf(Component component) {
		String text = component instanceof AbstractButton ? ((AbstractButton) component).getText()
				: component instanceof JLabel ? ((JLabel) component).getText()
						: component instanceof JTextComponent ? ((JTextComponent) component).getText() : "";
		javax.accessibility.AccessibleContext spoken = component.getAccessibleContext();
		if (component.getClass().getName().startsWith("unbbayes.gui.plugins.") && spoken != null) {
			text += " " + spoken.getAccessibleName() + " " + spoken.getAccessibleDescription();
		}
		return text == null ? "" : text;
	}

	private static String texts() {
		StringBuilder texts = new StringBuilder();
		for (Component each : all()) {
			String text = textOf(each).trim();
			if (!text.isEmpty()) {
				texts.append(text).append(" | ");
			}
		}
		return texts.toString();
	}

	private static boolean shows(String words) throws Exception {
		return HandTries.onEdt(() -> texts().contains(words));
	}

	private static AbstractButton button(String text) {
		for (Component each : all()) {
			if (each instanceof AbstractButton && each.isEnabled() && each.isShowing() && text.equals(((AbstractButton) each).getText())) {
				return (AbstractButton) each;
			}
		}
		return null;
	}

	private static <T> T wait(String what, Supplier<T> supplier) throws Exception {
		for (int i = 0; i < 8; i++) { // two minutes: a download and an unpacking take longer than HandTries waits
			try {
				return HandTries.waitFor(what, supplier);
			} catch (AssertionError e) {
				if (i == 7) {
					throw e;
				}
			}
		}
		return null;
	}

	private static AbstractButton awaitButton(String text) throws Exception {
		return wait("the button " + text, () -> button(text));
	}

	private static void press(String text) throws Exception {
		AbstractButton button = awaitButton(text);
		HandTries.say("click " + text);
		if (MAC) {
			SwingUtilities.invokeLater(button::doClick);
		} else {
			HandTries.click(button);
		}
		Thread.sleep(2000);
	}

	/** Clicks the row of a plug-in, which opens its page. */
	private static void openRow(String id) throws Exception {
		String name = id.equals(NEW) ? "Metaphor" : id;
		Component row = wait("the row of " + name, () -> {
			for (Component each : all()) {
				if (each.getClass().getSimpleName().equals("PluginTile") && textOf(each).contains(name)) {
					return each;
				}
			}
			return null;
		});
		if (MAC) {
			HandTries.onEdt(() -> {
				((javax.swing.JComponent) row).getActionMap().get("open").actionPerformed(null);
				return null;
			});
		} else {
			HandTries.click(row);
		}
		Thread.sleep(2000);
		picture("page-of-" + name);
	}

	/** Uses something of a plug-in: its menu item opens its window, whose class is in the plug-in's package. */
	private static void use(String number, String words, String itsPackage) throws Exception {
		JMenuItem item = HandTries.onEdt(() -> {
			javax.swing.JMenuBar bar = ((JFrame) frame).getJMenuBar();
			for (int i = 0; i < bar.getMenuCount(); i++) {
				JMenuItem found = item(bar.getMenu(i), words);
				if (found != null) {
					return found;
				}
			}
			return null;
		});
		verdict(number + " the menu item " + words + " is there", item != null);
		if (item != null) {
			SwingUtilities.invokeLater(item::doClick); // the menus of the window are drawn by the program; the item is what counts
			Thread.sleep(5000);
			// the module's window is a tab or a window inside the program's: it must show, or the action has done nothing
			verdict(number + " its window opened", HandTries.onEdt(() -> {
				List<Component> shown = new ArrayList<Component>();
				collect(frame, shown);
				return shown.stream().anyMatch(each -> each.isShowing() && each.getClass().getName().startsWith(itsPackage));
			}));
		}
	}

	private static JMenuItem item(JMenu menu, String words) {
		if (menu == null) {
			return null;
		}
		for (Component each : menu.getMenuComponents()) {
			if (each instanceof JMenu) {
				JMenuItem found = item((JMenu) each, words);
				if (found != null) {
					return found;
				}
			} else if (each instanceof JMenuItem && words.equals(((JMenuItem) each).getText())) {
				return (JMenuItem) each;
			}
		}
		return null;
	}

	/** Closes what shows besides the program's window, as its close button does. */
	private static void close() throws Exception {
		HandTries.onEdt(() -> {
			for (Window each : others()) {
				each.dispatchEvent(new WindowEvent(each, WindowEvent.WINDOW_CLOSING));
				each.dispose();
			}
			return null;
		});
		Thread.sleep(1000);
	}

	// ---- files

	private static File find(File folder, String end) {
		File[] files = folder.listFiles();
		for (File each : files == null ? new File[0] : files) {
			File found = each.isDirectory() ? find(each, end) : each.getName().endsWith(end) ? each : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static String read(File file) throws java.io.IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	private static void write(File file, String text) throws java.io.IOException {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}
}
