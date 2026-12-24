import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * The GUI path of MEBN Learning (#2582, E3; pictures for the E4 tutorial #2583): Tools &gt; "Learn MTheory from
 * data... (preview)", the dialog filled in, the run's output, then the original and the learned MTheory side by side
 * with the comparison report. Needs the MEBN plug-in and the unbbayes.learning.mebn plug-in in UNBBAYES_HOME's
 * plugins folder, and mebn-learning on the PATH or in {@code -Dshots.program}. Everything is driven in-process and
 * painted with printAll.
 *
 * <pre>
 * UNBBAYES_HOME=... tools/docs-screenshots/capture.sh LearnMTheoryTutorial ORIGINAL.ubf docs/assets/tutorials/mebn-learning-gui
 * </pre>
 *
 * System properties (pass them through JAVA_TOOL_OPTIONS): {@code shots.population} (the population file; default
 * {@code <name>.population.json} next to the MTheory, as the dialog suggests),
 * {@code shots.seed} (1), {@code shots.run} (the run folder; default the dialog's, {@code <name>-learned-seed<seed>} next
 * to the MTheory, removed first when it holds this scenario's earlier run), {@code shots.program}
 * (the mebn-learning program; default the dialog's setting, then the PATH). The dialog saves the program in the user's Java preferences;
 * the scenario puts back what was there (#2712).
 */
public class LearnMTheoryTutorial {

	/** The menu item's text in English and Portuguese (the plug-in's Resources and Resources_pt). */
	static final String[] ITEM = { "Learn MTheory from data... (preview)", "Aprender MTheory a partir de dados... (prévia)" };

	/** Ten minutes: a real e2e run samples, learns, exports and compares. */
	static final long RUN_TIMEOUT = 600_000L;

	public static void main(String[] args) throws Exception {
		Runnable restore = keepProgramSetting();
		try {
			shoot(args);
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

	private static void shoot(String[] args) throws Exception {
		File out = new File(args[0]);
		File ubf = new File(args[1]).getAbsoluteFile();
		String population = System.getProperty("shots.population");
		String seed = System.getProperty("shots.seed", "1");
		String program = System.getProperty("shots.program");
		// the dialog's own default run folder, <name>-learned-seed<seed> next to the MTheory; the scenario's earlier run
		// there (the other theme's) is removed first, since a run never writes into a folder that holds one
		File run = System.getProperty("shots.run") != null ? new File(System.getProperty("shots.run"))
				: new File(ubf.getParentFile(), ubf.getName().replaceFirst("(?i)\\.ubf$", "") + "-learned-seed" + seed);
		if (run.isDirectory() && new File(run, "run.json").isFile()) {
			deleteTree(run);
		}

		UnBBayesFrame frame = Shots.start();
		Shots.settle();
		JMenuItem item = Dialogs.menuItem(frame, ITEM);
		Shots.onEdt(() -> shootMenu(frame, item, out, "01-tools-menu.png"));

		Dialogs.clickLater(item);
		JDialog dialog = Dialogs.waitForDialogOfClass("LearnMTheoryDialog");
		Shots.onEdt(() -> {
			text(dialog, "mtheory").setText(ubf.getPath());
			if (population != null) {
				text(dialog, "population").setText(new File(population).getAbsolutePath());
			}
			text(dialog, "seed").setText(seed);
			text(dialog, "outDir").setText(run.getAbsolutePath());
			if (program != null) {
				text(dialog, "program").setText(program);
			}
		});
		Shots.settle();
		Dialogs.shootWithDialog(frame, dialog, out, "02-dialog.png");

		AbstractButton runButton = (AbstractButton) named(dialog, "run");
		Dialogs.clickLater(runButton);
		waitForRunEnd(dialog, runButton);
		Shots.settle();
		String status = ((JLabel) named(dialog, "status")).getText();
		System.out.println("status: " + status);
		Dialogs.shootWithDialog(frame, dialog, out, "03-run.png");
		for (javax.swing.JInternalFrame f : frame.getDesktop().getAllFrames()) {
			System.out.println("window: " + f.getClass().getSimpleName() + " \"" + f.getTitle() + "\" visible=" + f.isVisible()
					+ " bounds=" + f.getBounds());
		}
		for (java.awt.Window w : java.awt.Window.getWindows()) {
			if (w.isShowing() && w != frame && w != dialog) {
				System.out.println("other window: " + w.getClass().getSimpleName() + " " + w.getName());
			}
		}

		Dialogs.clickLater((AbstractButton) named(dialog, "close"));
		Shots.settle();
		Shots.shoot(frame, out, "04-results.png");
	}

	/** Waits until Run is enabled again: the run ended, one way or another. */
	private static void waitForRunEnd(JDialog dialog, AbstractButton runButton) throws Exception {
		long end = System.currentTimeMillis() + RUN_TIMEOUT;
		Thread.sleep(500);
		while (!runButton.isEnabled()) {
			if (System.currentTimeMillis() > end) {
				throw new IllegalStateException("the run did not end within " + RUN_TIMEOUT / 1000 + " s");
			}
			Thread.sleep(200);
		}
	}

	/** Paints the window with the Tools menu open and the item in it (as ToolsMenuShots does). */
	private static void shootMenu(UnBBayesFrame frame, JMenuItem item, File out, String name) {
		try {
			JRootPane root = frame.getRootPane();
			JPopupMenu popup = (JPopupMenu) item.getParent();
			JMenu menu = (JMenu) popup.getInvoker();
			menu.setSelected(true);
			item.setArmed(true);
			double s = Shots.SCALE;
			int w = Math.min(root.getWidth(), 760);
			int h = Math.min(root.getHeight(), 420);
			BufferedImage image = new BufferedImage((int) (w * s), (int) (h * s), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(s, s);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			root.printAll(g);
			Point at = SwingUtilities.convertPoint(menu, 0, menu.getHeight(), root);
			ToolsMenuShots.paintPopup(g, popup, at);
			g.dispose();
			menu.setSelected(false);
			item.setArmed(false);
			out.mkdirs();
			File file = new File(out, name);
			ImageIO.write(image, "png", file);
			System.out.println("wrote " + file);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private static void deleteTree(File f) {
		File[] children = f.listFiles();
		if (children != null) {
			for (File c : children) {
				deleteTree(c);
			}
		}
		f.delete();
	}

	private static JTextComponent text(Container root, String name) {
		return (JTextComponent) named(root, name);
	}

	/** Finds a component by the name the plug-in's dialog gives it. */
	static Component named(Container root, String name) {
		Component found = find(root, name);
		if (found == null) {
			throw new IllegalStateException("no component named " + name);
		}
		return found;
	}

	private static Component find(Container root, String name) {
		for (Component c : root.getComponents()) {
			if (name.equals(c.getName())) {
				return c;
			}
			if (c instanceof Container) {
				Component inner = find((Container) c, name);
				if (inner != null) {
					return inner;
				}
			}
		}
		return null;
	}
}
