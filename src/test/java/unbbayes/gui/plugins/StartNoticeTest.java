package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeNotNull;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.WindowStyle;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.Shelf;
import unbbayes.util.extension.install.StartMemory;

/** The message at the start of UnBBayes 5 (#4072): its words and buttons, and pictures of it with <code>-Dplugin.manager.shots=FOLDER</code>. */
public class StartNoticeTest {

	private static final Locale PT = new Locale("pt", "BR");

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Shelf shelf;
	private StartNotice.Message message;

	@After
	public void close() {
		if (shelf != null) {
			shelf.close();
		}
	}

	private void open(Locale language, boolean oldMebn, boolean offline) throws Exception {
		if (shelf != null) {
			shelf.close();
		}
		shelf = Shelf.fiveOld(root.newFolder(), Drawn.read(), oldMebn, offline);
		shelf.check();
		shelf.await(() -> StartNotice.isReady(shelf.shelf));
		SwingUtilities.invokeAndWait(() -> {
			StartNotice.Plan plan = StartNotice.plan(shelf.shelf, StartMemory.read(root.getRoot()), Collections.emptyList(), Collections.emptyList());
			message = new StartNotice.Message(shelf.shelf, plan, language, () -> { });
		});
	}

	@Test
	public void oneMessageNamesAllFiveInEnglishAndPortuguese() throws Exception {
		for (boolean oldMebn : new boolean[] { false, true }) {
			open(Locale.ENGLISH, oldMebn, false);
			assertEquals("5 plug-ins need a newer version", text("title"));
			assertNotNull(find(message, "updateAll"));
			assertEquals("Update all (4)", ((JButton) find(message, "updateAll")).getText());
			assertEquals("—  no newer version is known", text("ready River.flow"));
			assertEquals("✓  2.0.0 is ready", text("ready unbbayes.metaphor"));
			open(PT, oldMebn, false);
			assertEquals("5 plug-ins precisam de uma versão mais nova", text("title"));
			assertEquals("—  nenhuma versão nova conhecida", text("ready River.flow"));
		}
	}

	/** Without the internet, no versions are said, and the main button opens the manager. */
	@Test
	public void withoutTheInternet() throws Exception {
		open(Locale.ENGLISH, false, true);
		assertEquals("", text("ready unbbayes.metaphor"));
		assertNull(find(message, "updateAll"));
		assertEquals("Manage plug-ins…", ((JButton) find(message, "manage")).getText());
	}

	@Test
	public void theButtonsSayWhatWasChosen() throws Exception {
		open(Locale.ENGLISH, false, false);
		assertEquals(StartNotice.Choice.LATER, message.getChoice());
		SwingUtilities.invokeAndWait(() -> ((JButton) find(message, "updateAll")).doClick());
		assertEquals(StartNotice.Choice.UPDATE_ALL, message.getChoice());
		SwingUtilities.invokeAndWait(() -> ((JButton) find(message, "manage")).doClick());
		assertEquals(StartNotice.Choice.MANAGE, message.getChoice());
	}

	/** At the second start the message says nothing, and the loader's notice doesn't say it in its place. */
	@Test
	public void theSecondStartSaysNothingAboutWhatTheMessageNamed() throws Exception {
		open(Locale.ENGLISH, false, false);
		StartMemory memory = StartMemory.read(root.getRoot());
		List<String> loader = Collections.singletonList("the plug-in unbbayes.metaphor cannot be used and will not appear in UnBBayes: it is old.");
		StartNotice.Plan first = StartNotice.plan(shelf.shelf, memory, Collections.emptyList(), loader);
		assertTrue(first.isNews);
		memory.tell(first.named);
		StartNotice.Plan second = StartNotice.plan(shelf.shelf, StartMemory.read(root.getRoot()), Collections.emptyList(), loader);
		assertFalse(second.isNews);
		assertEquals(Collections.emptyList(), second.others());
	}

	/** A plug-in that doesn't start isn't something the message knows, so it keeps the loader's sentence, also inside the message. */
	@Test
	public void whatTheMessageDoesNotNameStillReachesTheUser() throws Exception {
		open(Locale.ENGLISH, false, false);
		String sentence = "the plug-in org.broken cannot be used and will not appear in UnBBayes: it is installed but did not start.";
		StartNotice.Plan plan = StartNotice.plan(shelf.shelf, StartMemory.read(root.getRoot()), Collections.emptyList(), Collections.singletonList(sentence));
		assertEquals(Collections.singletonList(sentence), plan.problems);
		SwingUtilities.invokeAndWait(() -> message = new StartNotice.Message(shelf.shelf, plan, Locale.ENGLISH, () -> { }));
		assertEquals("5 plug-ins need your attention", text("title"));
		assertEquals(sentence, ((javax.swing.JTextArea) find(message, "other")).getText());
	}

	@Test
	public void paint() throws Exception {
		assumeNotNull(System.getProperty("plugin.manager.shots"));
		File folder = new File(System.getProperty("plugin.manager.shots"));
		folder.mkdirs();
		String before = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			for (boolean dark : new boolean[] { false, true }) {
				for (Locale language : new Locale[] { Locale.ENGLISH, PT }) {
					look(dark, 13);
					open(language, false, false);
					save(folder, "08-refused-" + (dark ? "dark-" : "light-") + language.getLanguage(), 620, 370);
				}
			}
			look(false, 26);
			open(Locale.ENGLISH, false, false);
			save(folder, "08-refused-large", 900, 620);
			for (Object[] each : new Object[][] { { Locale.ENGLISH, 13, "en" }, { PT, 13, "pt" }, { Locale.ENGLISH, 26, "large" } }) {
				look(false, (Integer) each[1]);
				removed((Locale) each[0], folder, (String) each[2], (Integer) each[1] == 26);
			}
		} finally {
			UIManager.put("defaultFont", null);
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
		}
	}

	/** The list after <i>Remove</i>, with the longest sentence: the copy that UnBBayes 4 uses stays. */
	private void removed(Locale language, File folder, String name, boolean isLarge) throws Exception {
		if (shelf != null) {
			shelf.close();
		}
		shelf = Shelf.removedWithACopyOfUnBBayes4(root.newFolder(), Drawn.read());
		PluginManagerPanel[] panel = new PluginManagerPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new PluginManagerPanel(shelf.shelf, language, new QuietHost()));
		shelf.check();
		shelf.await(() -> StartNotice.isReady(shelf.shelf));
		shelf.run(() -> shelf.shelf.remove(shelf.get("unbbayes.metaphor")));
		SwingUtilities.invokeAndWait(() -> { });
		int width = isLarge ? 1230 : 960;
		int height = isLarge ? 750 : 500;
		SwingUtilities.invokeAndWait(() -> draw(panel[0], folder, "removed-" + name, width, height));
	}

	private void save(File folder, String name, int width, int height) throws Exception {
		SwingUtilities.invokeAndWait(() -> draw(message, folder, name, width, height));
	}

	private static void draw(Component component, File folder, String name, int width, int height) {
		component.setSize(width, height);
		layOut(component);
		layOut(component);
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.setColor(UIManager.getColor("Panel.background"));
		g.fillRect(0, 0, width, height);
		component.printAll(g);
		g.dispose();
		try {
			ImageIO.write(image, "png", new File(folder, name + ".png"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void layOut(Component component) {
		if (component instanceof Container) {
			((Container) component).doLayout();
			for (Component each : ((Container) component).getComponents()) {
				layOut(each);
			}
		}
	}

	private static void look(boolean dark, int size) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UIManager.put("defaultFont", null);
			unbbayes.gui.ThemeForTests.setUp(dark);
			UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont((float) size));
			unbbayes.gui.ThemeForTests.setUp(dark);
		});
	}

	private String text(String name) {
		return ((JLabel) find(message, name)).getText();
	}

	private static Component find(Container in, String name) {
		for (Component each : in.getComponents()) {
			if (name.equals(each.getName())) {
				return each;
			}
			if (each instanceof Container) {
				Component found = find((Container) each, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
