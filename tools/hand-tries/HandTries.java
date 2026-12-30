import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.File;
import java.io.PrintStream;
import java.lang.instrument.Instrumentation;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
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

	private static void run(File folder) {
		int status = 1;
		try {
			folder.mkdirs();
			pictures = folder;
			report = new PrintStream(new File(folder, "report.txt"), "UTF-8");
			Window frame = waitForFrame();
			robot = new Robot();
			robot.setAutoDelay(40);
			Thread.sleep(3000);
			picture("01-started");
			say("window: " + frame.getClass().getName() + " " + frame.getBounds());
			SwingUtilities.invokeAndWait(() -> {
				for (Window window : Window.getWindows()) {
					if (window.isShowing()) {
						dump(window, 0);
					}
				}
			});
			status = 0;
		} catch (Throwable e) {
			if (report != null) {
				e.printStackTrace(report);
			}
			e.printStackTrace();
		}
		if (report != null) {
			report.close();
		}
		Runtime.getRuntime().halt(status);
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
		if (depth < 2 || name != null || words != null) {
			say(new String(new char[depth]).replace('\0', ' ') + component.getClass().getName() + " name=" + name + " text=" + words
					+ " " + component.getBounds() + (component.isShowing() ? "" : " hidden"));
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
		ImageIO.write(robot.createScreenCapture(screen), "png", new File(pictures, name + ".png"));
	}
}
