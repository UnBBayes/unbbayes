package unbbayes.gui.plugins;

import static org.junit.Assume.assumeNotNull;

import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.ThemeForTests;
import unbbayes.gui.WindowStyle;
import unbbayes.gui.plugins.PluginListPanel.View;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.Shelf;

/**
 * Paints the plug-in manager as in the pictures of its design, to compare the two. It only runs with
 * <code>-Dplugin.manager.shots=FOLDER</code>, and paints the components without a window, so nothing comes from the screen.
 */
public class PluginManagerPicturesTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private int number;
	private Shelf shelf;
	private PluginManagerPanel panel;
	private int width;
	private int height;
	private String suffix;

	@Test
	public void paint() throws Exception {
		assumeNotNull(System.getProperty("plugin.manager.shots"));
		String before = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			for (boolean dark : new boolean[] { false, true }) {
				for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
					suffix = (dark ? "-dark" : "-light") + "-" + language.getLanguage();
					look(dark, 13);
					width = 960;
					height = 788;
					all(language);
				}
			}
			suffix = "-large";
			look(false, 26);
			width = 1230;
			height = 750;
			all(Locale.ENGLISH);
		} finally {
			UIManager.put("defaultFont", null);
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
			SwingUtilities.invokeAndWait(() -> ThemeForTests.setUp(false));
		}
	}

	private static void look(boolean dark, int size) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UIManager.put("defaultFont", null);
			ThemeForTests.setUp(dark);
			UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont((float) size));
			ThemeForTests.setUp(dark);
		});
	}

	private void open(Locale language, boolean offline, Blocked blocked) throws Exception {
		if (shelf != null) {
			shelf.close();
		}
		shelf = Shelf.drawn(new File(root.getRoot(), String.valueOf(number++)), Drawn.read(), offline, blocked);
		SwingUtilities.invokeAndWait(() -> panel = new PluginManagerPanel(shelf.shelf, language, new QuietHost()));
		shelf.check();
	}

	private void all(Locale language) throws Exception {
		open(language, false, null);
		shoot("01-installed", 0);
		shoot("02-installed-down", 100000);
		SwingUtilities.invokeAndWait(() -> panel.show(View.MORE));
		shoot("03-more", 0);
		SwingUtilities.invokeAndWait(() -> {
			panel.show(View.INSTALLED);
			panel.getSearch().setText(language == Locale.ENGLISH ? "learn" : "aprend");
		});
		shoot("09-search", 0);
		SwingUtilities.invokeAndWait(() -> panel.getSearch().setText("quantum"));
		shoot("search-nothing", 0);
		SwingUtilities.invokeAndWait(() -> panel.getSearch().setText(""));
		shelf.hold("unbbayes.prs.mebn-2.1.0");
		click("noticeButton");
		shelf.await(() -> shelf.get("unbbayes.prs.mebn").getState() == State.DOWNLOADING && shelf.get("unbbayes.prs.mebn").getDone() > 3000000);
		shoot("05-updating", 0);
		shelf.letGo();
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		shoot("waits-for-restart", 0);
		open(language, false, null);
		shelf.corrupt("unbbayes.prs.mebn-2.1.0");
		click("noticeButton");
		shelf.await(() -> shelf.shelf.getBatch().isEmpty());
		shoot("06-not-updated", 0);
		open(language, true, null);
		shoot("15-offline", 0);
		SwingUtilities.invokeAndWait(() -> panel.show(View.MORE));
		shoot("15-offline-more", 0);
		open(language, false, Blocked.ANOTHER_OPEN);
		shoot("another-open", 0);
	}

	private void click(String name) throws Exception {
		shelf.run(() -> ((JButton) find(panel, name)).doClick(0));
	}

	static java.awt.Component find(Container root, String name) {
		for (java.awt.Component each : root.getComponents()) {
			java.awt.Component found = name.equals(each.getName()) ? each : each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	static void layOut(Container root) {
		root.doLayout();
		for (java.awt.Component each : root.getComponents()) {
			if (each instanceof Container) {
				layOut((Container) each);
			}
		}
	}

	private void shoot(String name, int down) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				panel.setSize(width, height);
				layOut(panel);
				layOut(panel); // the scroll bar changes the width of the list
				JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, find(panel, "pluginList"));
				int most = scroll.getViewport().getView().getHeight() - scroll.getViewport().getHeight();
				scroll.getViewport().setViewPosition(new java.awt.Point(0, Math.max(0, Math.min(down, most))));
				BufferedImage image = new BufferedImage(2 * width, 2 * height, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.setColor(java.awt.Color.GRAY);
				g.fillRect(0, 0, 2 * width, 2 * height);
				g.scale(2, 2);
				panel.printAll(g);
				g.dispose();
				File folder = new File(System.getProperty("plugin.manager.shots"));
				folder.mkdirs();
				ImageIO.write(image, "png", new File(folder, name + suffix + ".png"));
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
	}
}
