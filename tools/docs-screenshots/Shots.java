import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import unbbayes.controller.MainController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.builder.NetworkWindowBuilder;

/**
 * Helpers for documentation screenshots (issue #411): start UnBBayes, open a network, and paint the main
 * window into a PNG.
 * <p>
 * The window paints itself into an image ({@link JRootPane#printAll}), so no screen capture is involved:
 * nothing else on the desktop appears, and it works while someone uses the computer (or under xvfb).
 * The macOS screen menu bar is outside the window and so is not in the images.
 */
final class Shots {

	/** Painted at Retina scale, so the images stay sharp on high-density screens. */
	static final double SCALE = 2.0;

	/** The window size every screenshot uses, so pages look consistent. */
	static final int WIDTH = 1200, HEIGHT = 760;

	private Shots() {
	}

	/**
	 * Starts UnBBayes with its GUI and waits for the main window, sized to {@link #WIDTH} x {@link #HEIGHT}.
	 *
	 * @return the main window
	 * @throws Exception if it does not appear within 20 seconds
	 */
	static UnBBayesFrame start() throws Exception {
		failFast();
		unbbayes.Main.main(new String[] { "-gui" });
		UnBBayesFrame frame = null;
		for (int i = 0; i < 200 && frame == null; i++) {
			if (UnBBayesFrame.getIUnBBayes() != null && ((UnBBayesFrame) UnBBayesFrame.getIUnBBayes()).isShowing()) {
				frame = (UnBBayesFrame) UnBBayesFrame.getIUnBBayes();
			} else {
				Thread.sleep(100);
			}
		}
		if (frame == null) {
			throw new IllegalStateException("the UnBBayes window did not appear");
		}
		final UnBBayesFrame shown = frame;
		// On macOS, leaving the maximized state completes asynchronously and can undo setBounds when the screen is
		// large (e.g. a 5120-pixel monitor), so set the size again until it sticks
		for (int attempt = 0; attempt < 10; attempt++) {
			onEdt(() -> {
				shown.setExtendedState(JFrame.NORMAL);
				shown.setSize(WIDTH, HEIGHT);
				shown.setLocation(40, 40);
				shown.validate();
			});
			settle();
			if (shown.getWidth() == WIDTH && shown.getHeight() == HEIGHT) {
				break;
			}
		}
		return frame;
	}

	/**
	 * Makes a failing step end the JVM with status 1 (#2035).
	 * <p>
	 * When a scenario's {@code main} throws, the exception is printed but UnBBayes's window threads keep the
	 * JVM alive, so the run never ends; and {@code capture.sh}, which pipes the output through {@code grep},
	 * shows nothing until the JVM ends. The run then looked silent and stuck. Printing the exception and
	 * exiting makes it show at once and fail the run.
	 */
	static void failFast() {
		Thread main = Thread.currentThread();
		Thread.UncaughtExceptionHandler previous = main.getUncaughtExceptionHandler();
		main.setUncaughtExceptionHandler((thread, error) -> {
			previous.uncaughtException(thread, error);
			System.err.flush();
			System.exit(1);
		});
	}

	/**
	 * Opens a network the way File &gt; Open does, maximized inside the main window.
	 *
	 * @param frame the main window
	 * @param file the network file
	 * @return its window
	 * @throws Exception if it cannot be opened
	 */
	static NetworkWindow open(UnBBayesFrame frame, File file) throws Exception {
		Field field = UnBBayesFrame.class.getDeclaredField("controller");
		field.setAccessible(true);
		MainController controller = (MainController) field.get(frame);
		final NetworkWindow[] window = new NetworkWindow[1];
		onEdt(() -> {
			try {
				UnBBayesModule module = controller.loadNet(file, new NetworkWindowBuilder().buildUnBBayesModule());
				module.setFile(file);
				frame.addWindow(module);
				module.setMaximum(true);
				module.setSelected(true);
				window[0] = (NetworkWindow) module;
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		settle();
		return window[0];
	}

	/** Runs code on the event dispatch thread and waits for it. */
	static void onEdt(Runnable code) throws Exception {
		SwingUtilities.invokeAndWait(code);
	}

	/** Waits for layout, painting and background work (e.g. a compilation) to finish. */
	static void settle() throws Exception {
		Thread.sleep(1500);
		onEdt(() -> { });
	}

	/**
	 * Paints the main window into {@code dir/name}.
	 *
	 * @param frame the main window
	 * @param dir the folder of the images
	 * @param name the file name, e.g. {@code 01-open.png}
	 * @throws Exception if the image cannot be written
	 */
	static void shoot(JFrame frame, File dir, String name) throws Exception {
		settle();
		onEdt(() -> {
			try {
				JRootPane root = frame.getRootPane();
				BufferedImage image = new BufferedImage((int) (root.getWidth() * SCALE),
						(int) (root.getHeight() * SCALE), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(SCALE, SCALE);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);
				g.dispose();
				dir.mkdirs();
				ImageIO.write(image, "png", new File(dir, name));
				System.out.println("wrote " + new File(dir, name));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	/** Closes every window and ends the JVM (UnBBayes keeps threads alive otherwise). */
	static void quit() throws Exception {
		onEdt(() -> {
			for (Frame f : Frame.getFrames()) {
				f.dispose();
			}
		});
		System.exit(0);
	}
}
