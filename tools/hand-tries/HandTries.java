import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.PrintStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JTabbedPane;
import javax.swing.text.JTextComponent;
import javax.swing.SwingUtilities;

/**
 * The tries by hand of the new MEBN editor (issue #2967), run inside the app that people download: a Java agent that moves the
 * real mouse of one of GitHub's Windows computers. It refuses to start anywhere else.
 */
public final class HandTries {

	private static PrintStream report;
	private static File pictures;
	private static Robot robot;

	public static void premain(String folder, Instrumentation instrumentation) {
		if (!"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")) || !"Windows".equals(System.getenv("RUNNER_OS"))) {
			System.err.println("HandTries moves the real mouse: it runs on GitHub's Windows computers only.");
			System.exit(2);
		}
		Thread script = new Thread(() -> run(new File(folder)), "hand-tries");
		script.setDaemon(true);
		script.start();
	}

	private static int failed;
	private static int shot = 1;

	private static void run(File folder) {
		try {
			folder.mkdirs();
			pictures = folder;
			report = new PrintStream(new File(folder, "report.txt"), "UTF-8");
			waitForFrame();
			robot = new Robot();
			robot.setAutoDelay(40);
			Thread.sleep(3000);
			say("screen: " + Toolkit.getDefaultToolkit().getScreenSize());
			script(new File(System.getProperty("user.dir")), folder);
		} catch (Throwable e) {
			failed++;
			if (report != null) {
				e.printStackTrace(report);
			}
			e.printStackTrace();
		}
		if (report != null) {
			say(failed == 0 ? "all passed" : failed + " failed");
			report.close();
		}
		Runtime.getRuntime().halt(failed == 0 ? 0 : 1);
	}

	/** One step of the list; a failure is recorded, with a picture, and the next step is still tried. */
	private interface Step {
		void run() throws Exception;
	}

	private static void step(String name, Step step) {
		try {
			step.run();
			settle();
			say("PASS " + name);
			picture(name);
		} catch (Throwable e) {
			failed++;
			say("FAIL " + name + ": " + e);
			e.printStackTrace(report);
			try {
				picture(name + "-failed");
				onEdt(() -> {
					dumpAll();
					return null;
				});
				press(KeyEvent.VK_ESCAPE);
				// a dialog left open would fail every step after this one
				onEdt(() -> {
					for (Window window : Window.getWindows()) {
						if (window instanceof java.awt.Dialog && window.isShowing()) {
							window.dispose();
						}
					}
					return null;
				});
			} catch (Throwable again) {
				again.printStackTrace(report);
			}
		}
	}

	private static void script(File unused, File folder) throws Exception {
		File example = new File(System.getenv("HAND_TRIES_EXAMPLE"));
		File work = new File(folder, "StarTrek-tried.ubf");

		step("opens-in-todays-editor", () -> {
			open(example);
			waitFor("today's editor", () -> find(c -> "Open MEBN Options".equals(tip(c))));
		});

		step("options-new-editor", () -> {
			click(waitFor("the MEBN Options button", () -> find(c -> "Open MEBN Options".equals(tip(c)))));
			JTabbedPane tabs = (JTabbedPane) waitFor("the options' tabs",
					() -> find(c -> c instanceof JTabbedPane && ((JTabbedPane) c).indexOfTab("Miscellaneous") >= 0));
			Point tab = onEdt(() -> {
				java.awt.Rectangle r = tabs.getBoundsAt(tabs.indexOfTab("Miscellaneous"));
				Point at = tabs.getLocationOnScreen();
				return new Point(at.x + r.x + r.width / 2, at.y + r.y + r.height / 2);
			});
			clickAt(tab);
			Component box = waitFor("the classic editor's box",
					() -> find(c -> c instanceof AbstractButton && "Open models in the classic editor".equals(((AbstractButton) c).getText())));
			check(((AbstractButton) box).isSelected(), "the classic editor is the default");
			click(box);
			check(!((AbstractButton) box).isSelected(), "the box is off");
			click(waitFor("Confirm", () -> find(c -> c instanceof AbstractButton && "Confirm".equals(((AbstractButton) c).getText()))));
		});

		step("new-editor-opens", () -> {
			open(example);
			waitFor("the new editor", () -> named("mfragCanvas"));
			check(mfrag() != null, "an MFrag is shown");
		});

		step("draw-node-and-arc", () -> {
			Object mfrag = mfrag();
			int nodes = nodes(mfrag).size();
			int edges = edges(mfrag).size();
			click(waitFor("the resident tool", () -> named("toolResident")));
			clickAt(emptySpot(mfrag));
			waitFor("one node more", () -> nodes(mfrag()).size() == nodes + 1 ? Boolean.TRUE : null);
			Object made = nodes(mfrag()).get(nodes);
			Object from = nodes(mfrag()).get(0);
			say("made " + call(made, "getName") + ", arc from " + call(from, "getName"));
			press(KeyEvent.VK_ESCAPE);
			click(waitFor("the arc tool", () -> named("toolArc")));
			drag(centre(from), centre(made));
			waitFor("one arc more", () -> edges(mfrag()).size() == edges + 1 ? Boolean.TRUE : null);
			press(KeyEvent.VK_ESCAPE);
		});

		step("undo-and-redo", () -> {
			int edges = edges(mfrag()).size();
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
			waitFor("the arc undone", () -> edges(mfrag()).size() == edges - 1 ? Boolean.TRUE : null);
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT, KeyEvent.VK_Z);
			waitFor("the arc back", () -> edges(mfrag()).size() == edges ? Boolean.TRUE : null);
		});

		step("cut-and-paste", () -> {
			int nodes = nodes(mfrag()).size();
			clickAt(centre(nodes(mfrag()).get(nodes - 1)));
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_X);
			waitFor("the node cut", () -> nodes(mfrag()).size() == nodes - 1 ? Boolean.TRUE : null);
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
			waitFor("the node pasted", () -> nodes(mfrag()).size() == nodes ? Boolean.TRUE : null);
		});

		step("arrange", () -> click(waitFor("Arrange", () -> named("arrange"))));

		step("map-and-back", () -> {
			click(waitFor("Map", () -> named("viewMap")));
			waitFor("the map", () -> named("mapCanvas"));
			picture("map");
			click(waitFor("Model", () -> named("viewModel")));
			waitFor("the model view", () -> named("mfragCanvas"));
		});

		step("zoom-buttons-and-wheel", () -> {
			Component canvas = waitFor("the canvas", () -> named("mfragCanvas"));
			Supplier<Double> zoom = () -> ((Number) call(canvas, "getZoom")).doubleValue();
			double before = zoom.get();
			click(waitFor("zoom in", () -> named("zoomIn")));
			check(zoom.get() > before, "zoom in zooms in");
			click(waitFor("zoom out", () -> named("zoomOut")));
			double back = zoom.get();
			move(middle(canvas));
			robot.keyPress(KeyEvent.VK_CONTROL);
			robot.mouseWheel(-1);
			robot.keyRelease(KeyEvent.VK_CONTROL);
			settle();
			check(zoom.get() > back, "Ctrl and the wheel zoom in");
			click(waitFor("Fit", () -> named("zoomFit")));
		});
	}

	// ---- the model, by reflection: the plug-in's classes are not the agent's

	private static Object call(Object target, String method, Object... arguments) {
		for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
			for (Method candidate : type.getDeclaredMethods()) {
				if (candidate.getName().equals(method) && candidate.getParameterCount() == arguments.length) {
					try {
						candidate.setAccessible(true);
						return candidate.invoke(target, arguments);
					} catch (ReflectiveOperationException e) {
						throw new AssertionError(method + " on " + type.getName(), e);
					}
				}
			}
		}
		throw new AssertionError("no " + method + " on " + target.getClass().getName());
	}

	private static Object mfrag() {
		Component editor = named("mebnEditor");
		return editor == null ? null : call(call(editor, "getController"), "getCurrentMFrag");
	}

	private static List<?> nodes(Object mfrag) {
		return new ArrayList<Object>((List<?>) call(mfrag, "getNodeList"));
	}

	private static List<?> edges(Object mfrag) {
		return new ArrayList<Object>((List<?>) call(mfrag, "getEdges"));
	}

	/** Where on the screen a node of the model is drawn. */
	private static Point centre(Object node) throws Exception {
		Component canvas = named("mfragCanvas");
		return onEdt(() -> {
			Object shape = call(canvas, "getNodeUShape", node);
			check(shape != null, call(node, "getName") + " is drawn");
			java.awt.Rectangle bounds = ((Component) shape).getBounds();
			((JComponent) canvas).scrollRectToVisible(toView(canvas, bounds));
			return screen(canvas, toView(canvas, bounds));
		});
	}

	private static java.awt.Rectangle toView(Component canvas, java.awt.Rectangle model) {
		double zoom = ((Number) call(canvas, "getZoom")).doubleValue();
		return new java.awt.Rectangle((int) (model.x * zoom), (int) (model.y * zoom), (int) (model.width * zoom),
				(int) (model.height * zoom));
	}

	private static Point screen(Component canvas, java.awt.Rectangle view) {
		Point at = canvas.getLocationOnScreen();
		return new Point(at.x + view.x + view.width / 2, at.y + view.y + view.height / 2);
	}

	/** A spot of the canvas in sight with no node near it. */
	private static Point emptySpot(Object mfrag) throws Exception {
		JComponent canvas = (JComponent) named("mfragCanvas");
		return onEdt(() -> {
			java.awt.Rectangle seen = canvas.getVisibleRect();
			for (int y = seen.y + 60; y < seen.y + seen.height - 90; y += 20) {
				for (int x = seen.x + 90; x < seen.x + seen.width - 90; x += 20) {
					java.awt.Rectangle room = new java.awt.Rectangle(x - 80, y - 50, 160, 100);
					boolean free = true;
					for (Object node : nodes(mfrag)) {
						Object shape = call(canvas, "getNodeUShape", node);
						free &= shape == null || !toView(canvas, ((Component) shape).getBounds()).intersects(room);
					}
					Point at = canvas.getLocationOnScreen();
					Component top = javax.swing.SwingUtilities.getDeepestComponentAt(javax.swing.SwingUtilities.getWindowAncestor(canvas),
							at.x + x - javax.swing.SwingUtilities.getWindowAncestor(canvas).getX(),
							at.y + y - javax.swing.SwingUtilities.getWindowAncestor(canvas).getY());
					if (free && top != null && javax.swing.SwingUtilities.isDescendingFrom(top, canvas)) {
						return new Point(at.x + x, at.y + y);
					}
				}
			}
			throw new AssertionError("no empty spot on the canvas");
		});
	}

	private static void open(File file) throws Exception {
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_O);
		Component field = waitFor("the file chooser's name field", () -> {
			Component chooser = find(c -> c instanceof javax.swing.JFileChooser);
			return chooser == null ? null : find(chooser, c -> c instanceof JTextComponent);
		});
		click(field);
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
		type(file.getAbsolutePath());
		press(KeyEvent.VK_ENTER);
		waitFor("the chooser to close", () -> find(c -> c instanceof javax.swing.JFileChooser) == null ? Boolean.TRUE : null);
		settle();
	}

	// ---- finding components

	private static String tip(Component component) {
		return component instanceof JComponent ? ((JComponent) component).getToolTipText() : null;
	}

	private static Component named(String name) {
		return find(c -> name.equals(c.getName()));
	}

	/** The first component in sight that matches, the newest windows first: a dialog before what is under it. */
	private static Component find(Predicate<Component> matches) {
		Window[] windows = Window.getWindows();
		for (int i = windows.length - 1; i >= 0; i--) {
			if (windows[i].isShowing()) {
				Component found = find(windows[i], matches);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static Component find(Component component, Predicate<Component> matches) {
		if (!component.isShowing()) {
			return null;
		}
		if (matches.test(component)) {
			return component;
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				Component found = find(child, matches);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static <T> T waitFor(String what, Supplier<T> supplier) throws Exception {
		for (int i = 0; i < 150; i++) {
			T value = onEdt(() -> supplier.get());
			if (value != null) {
				return value;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("waited 15 s for " + what);
	}

	private interface OnEdt<T> {
		T get() throws Exception;
	}

	private static <T> T onEdt(OnEdt<T> work) throws Exception {
		List<T> value = new ArrayList<T>();
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				value.add(work.get());
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		if (thrown[0] != null) {
			throw new AssertionError(thrown[0].toString(), thrown[0]);
		}
		return value.get(0);
	}

	private static void check(boolean passed, String what) {
		if (!passed) {
			throw new AssertionError("not so: " + what);
		}
	}

	// ---- the mouse and the keys

	private static void settle() throws InterruptedException {
		robot.waitForIdle();
		Thread.sleep(400);
	}

	private static void move(Point at) throws InterruptedException {
		robot.mouseMove(at.x, at.y);
		Thread.sleep(150);
	}

	private static void clickAt(Point at) throws InterruptedException {
		move(at);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		settle();
	}

	private static Point middle(Component component) throws Exception {
		return onEdt(() -> {
			Point at = component.getLocationOnScreen();
			return new Point(at.x + component.getWidth() / 2, at.y + component.getHeight() / 2);
		});
	}

	private static void click(Component component) throws Exception {
		clickAt(middle(component));
	}

	private static void drag(Point from, Point to) throws InterruptedException {
		move(from);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		for (int i = 1; i <= 10; i++) {
			robot.mouseMove(from.x + (to.x - from.x) * i / 10, from.y + (to.y - from.y) * i / 10);
		}
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		settle();
	}

	private static void press(int... keys) throws InterruptedException {
		for (int key : keys) {
			robot.keyPress(key);
		}
		for (int i = keys.length - 1; i >= 0; i--) {
			robot.keyRelease(keys[i]);
		}
		settle();
	}

	/** Types letters, digits and what a path has, as on the US keyboard of GitHub's computers. */
	private static void type(String text) throws InterruptedException {
		for (char c : text.toCharArray()) {
			boolean shift = Character.isUpperCase(c) || c == ':' || c == '_';
			int key = c == ':' ? KeyEvent.VK_SEMICOLON : c == '_' ? KeyEvent.VK_MINUS : c == '\\' ? KeyEvent.VK_BACK_SLASH
					: KeyEvent.getExtendedKeyCodeForChar(c);
			if (shift) {
				robot.keyPress(KeyEvent.VK_SHIFT);
			}
			robot.keyPress(key);
			robot.keyRelease(key);
			if (shift) {
				robot.keyRelease(KeyEvent.VK_SHIFT);
			}
		}
		settle();
	}

	// ---- the record

	private static void dumpAll() {
		for (Window window : Window.getWindows()) {
			if (window.isShowing()) {
				dump(window, 0);
			}
		}
	}

	private static Window waitForFrame() throws InterruptedException {
		for (int i = 0; i < 600; i++) {
			if (!GraphicsEnvironment.isHeadless()) {
				for (Window window : Window.getWindows()) {
					if (window.isShowing() && window.getClass().getName().equals("unbbayes.gui.UnBBayesFrame")) {
						return window;
					}
				}
			}
			Thread.sleep(200);
		}
		throw new AssertionError("UnBBayes' window didn't show in two minutes");
	}

	private static void dump(Component component, int depth) {
		String name = component.getName();
		String words = component instanceof AbstractButton ? ((AbstractButton) component).getText() : null;
		if (component.isShowing() && (depth < 2 || name != null || words != null || tip(component) != null)) {
			say(new String(new char[depth]).replace('\0', ' ') + component.getClass().getName() + " name=" + name + " text=" + words
					+ " tip=" + tip(component) + " " + component.getBounds());
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				dump(child, depth + 1);
			}
		}
	}

	private static void say(String line) {
		report.println(line);
		report.flush();
		System.out.println(line);
	}

	private static void picture(String name) throws Exception {
		Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
		ImageIO.write(robot.createScreenCapture(screen), "png", new File(pictures, String.format("%02d-%s.png", shot++, name)));
	}
}
