package unbbayes.learning.gui.page;

import javax.swing.JTable;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.nio.file.Files;
import java.io.File;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.learning.api.LearningSettings;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningData;
import unbbayes.gui.PanelSection;
import unbbayes.gui.NetworkWindow;
import unbbayes.controller.MainController;
import unbbayes.gui.PageWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.learning.gui.extension.LearningModule;
import unbbayes.learning.gui.extension.LearningPageModule;
import unbbayes.util.extension.UnBBayesModule;

/** <i>Tools › Learning</i> in the new window opens one tab with the page (#1155). Needs a display. */
public class LearningTabTest {

	private String style;
	private final Locale locale = Locale.getDefault();
	private UnBBayesFrame frame;

	@Before
	public void newWindow() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		Locale.setDefault(Locale.US);
		style = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
	}

	@After
	public void close() throws Exception {
		if (frame == null) {
			return;
		}
		SwingUtilities.invokeAndWait(frame::dispose);
		Locale.setDefault(locale);
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void learningOpensOnePageAndSaveIsOffThere() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame.addWindow((UnBBayesModule) new LearningModule());
			LearningPageModule first = (LearningPageModule) frame.getSelectedWindow();
			assertNotNull(first.getPage());
			assertTrue(first.isVisible());
			assertEquals("Learning", first.getTitle());
			assertEquals("Open the network first, then save it.", ((PageWindow) first).getSaveOffReason());

			frame.addWindow((UnBBayesModule) new LearningModule());
			int windows = 0;
			for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
				windows += window instanceof LearningModule || window instanceof LearningPageModule ? 1 : 0;
			}
			assertEquals("one page, and the module that opened it is gone", 1, windows);
			assertEquals(first, frame.getSelectedWindow());

			assertNull("nothing to lose yet", first.getCloseQuestion());
			first.open(new java.io.File("no-such-file.txt"));
			assertNull("a file was chosen and nothing was changed", first.getCloseQuestion());
		});
	}

	/** The module is what gives the button something to do (#3137). */
	/** The link to the choices ends with the next run; the watch on the opened network doesn't (#3137). */
	@Test
	public void closedUnsavedAfterLearningAgainItStillAsksAboutTheColumns() throws Exception {
		File data = File.createTempFile("three", ".txt");
		data.deleteOnExit();
		Files.write(data.toPath(), Arrays.asList("a b c", "x x x", "y y y", "x x y", "y x x"));
		LearningPageModule[] module = new LearningPageModule[1];
		SwingUtilities.invokeAndWait(() -> {
			frame.addWindow((UnBBayesModule) new LearningModule());
			module[0] = (LearningPageModule) frame.getSelectedWindow();
			module[0].open(data);
		});

		click(module[0], "next", "Continue");
		SwingUtilities.invokeAndWait(() -> table(module[0].getPage()).setValueAt(false, 2, 0));
		click(module[0], "next", "Continue");
		click(module[0], "act", "Learn the network");
		click(module[0], "act", "Open the network");

		SwingUtilities.invokeAndWait(() -> {
			assertNull(module[0].getCloseQuestion());
			NetworkWindow network = (NetworkWindow) Arrays.stream(frame.getDesktop().getAllFrames())
					.filter(window -> window instanceof NetworkWindow
							&& window.getTitle().startsWith(data.getName().replace(".txt", "")))
					.findFirst().get();
			network.getPanelSection().getHeadingAction(null).actionPerformed(null); // Learn again…
			((AbstractButton) find(module[0].getPage(), "act")).doClick(); // a new run ends the link
		});
		click(module[0], "act", "Open the network", false);
		SwingUtilities.invokeAndWait(() -> {
			((AbstractButton) find(module[0].getPage(), "toChoices")).doClick();
			assertNull("the opened network has the columns", module[0].getCloseQuestion());
			Arrays.stream(frame.getDesktop().getAllFrames()).filter(window -> window instanceof NetworkWindow
					&& window.getTitle().startsWith(data.getName().replace(".txt", ""))).forEach(JInternalFrame::dispose);
			assertNotNull("the unticked column is in no network now", module[0].getCloseQuestion());
			module[0].dispose();
		});
	}

	/** Waits until the button has the text and is on, then presses it. */
	private static void click(LearningPageModule module, String name, String text) throws Exception {
		click(module, name, text, true);
	}

	private static void click(LearningPageModule module, String name, String text, boolean press) throws Exception {
		boolean[] done = new boolean[1];
		for (long end = System.currentTimeMillis() + 20000; !done[0] && System.currentTimeMillis() < end; Thread.sleep(50)) {
			SwingUtilities.invokeAndWait(() -> {
				AbstractButton found = (AbstractButton) find(module.getPage(), name);
				if (found.isEnabled() && found.getText().startsWith(text)) {
					if (press) {
						found.doClick();
					}
					done[0] = true;
				}
			});
		}
		assertTrue(text, done[0]);
	}

	private static JTable table(Container container) {
		for (Component part : container.getComponents()) {
			JTable found = part instanceof JTable ? (JTable) part
					: part instanceof Container ? table((Container) part) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void openTheNetworkOpensATabNamedAfterTheDataFile() throws Exception {
		File data = File.createTempFile("clinic", ".txt");
		data.deleteOnExit();
		Files.write(data.toPath(), Arrays.asList("a b", "x x", "y y", "x x", "y x"));
		LearningPageModule[] module = new LearningPageModule[1];
		SwingUtilities.invokeAndWait(() -> {
			frame.addWindow((UnBBayesModule) new LearningModule());
			module[0] = (LearningPageModule) frame.getSelectedWindow();
			module[0].open(data);
		});

		// the file is read away from the window's thread, so Continue and Learn come on when they can
		for (String button : new String[] { "next", "next", "act", "act" }) {
			boolean[] clicked = new boolean[1];
			for (long end = System.currentTimeMillis() + 20000; !clicked[0] && System.currentTimeMillis() < end; Thread.sleep(50)) {
				SwingUtilities.invokeAndWait(() -> {
					AbstractButton found = (AbstractButton) find(module[0].getPage(), button);
					if (found.isEnabled() && !"Cancel".equals(found.getText())) {
						found.doClick();
						clicked[0] = true;
					}
				});
			}
			assertTrue(button, clicked[0]);
		}

		String name = data.getName().replace(".txt", "");
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(Arrays.stream(frame.getDesktop().getAllFrames())
					.anyMatch(window -> window instanceof NetworkWindow && name.equals(window.getTitle())));
		});

		SwingUtilities.invokeAndWait(() -> {
			NetworkWindow network = (NetworkWindow) Arrays.stream(frame.getDesktop().getAllFrames())
					.filter(window -> window instanceof NetworkWindow && name.equals(window.getTitle())).findFirst().get();
			PanelSection from = network.getPanelSection();
			assertEquals("Learned from", from.getTitle());
			assertEquals(data.getName(), ((JLabel) ((Container) from.getContent(null)).getComponent(0)).getText());

			assertNotNull(find((Container) from.getContent(null), "saveSettings"));
			from.getHeadingAction(null).actionPerformed(null);

			AbstractButton act = (AbstractButton) find(module[0].getPage(), "act");
			assertEquals("Learn the network", act.getText());
			assertNotNull("edited choices alone take no link away", from.getHeadingAction(null));
			assertNull("the choices are in the opened network, so closing asks nothing", module[0].getCloseQuestion());
			((AbstractButton) find(module[0].getPage(), "method.HILL_CLIMBING")).doClick(0);
			assertNotNull("a choice changed since", module[0].getCloseQuestion());
			((AbstractButton) find(module[0].getPage(), "method.GES")).doClick(0);
			assertNull("and changed back", module[0].getCloseQuestion());
			act.doClick();
		});

		PanelSection[] first = new PanelSection[1];
		SwingUtilities.invokeAndWait(() -> first[0] = ((NetworkWindow) Arrays.stream(frame.getDesktop().getAllFrames())
				.filter(window -> window instanceof NetworkWindow && name.equals(window.getTitle())).findFirst().get())
						.getPanelSection());
		boolean[] learned = new boolean[1];
		for (long end = System.currentTimeMillis() + 20000; !learned[0] && System.currentTimeMillis() < end; Thread.sleep(50)) {
			SwingUtilities.invokeAndWait(() -> {
				AbstractButton act = (AbstractButton) find(module[0].getPage(), "act");
				learned[0] = "Open the network".equals(act.getText());
			});
		}

		SwingUtilities.invokeAndWait(() -> {
			assertNull("it would lead to the choices of the newer network", first[0].getHeadingAction(null));
			((AbstractButton) find(module[0].getPage(), "act")).doClick();
			NetworkWindow other = (NetworkWindow) Arrays.stream(frame.getDesktop().getAllFrames())
					.filter(window -> window instanceof NetworkWindow && (name + " 2").equals(window.getTitle()))
					.findFirst().get();
			PanelSection second = other.getPanelSection();
			assertNotNull(second.getHeadingAction(null));
			assertNull(module[0].getCloseQuestion());
			((AbstractButton) find(module[0].getPage(), "act")).doClick();
			assertNull(module[0].getCloseQuestion());
			NetworkWindow third = (NetworkWindow) Arrays.stream(frame.getDesktop().getAllFrames())
					.filter(window -> window instanceof NetworkWindow && (name + " 3").equals(window.getTitle()))
					.findFirst().get();
			third.dispose(); // closed without being saved
			assertNotNull("what was learned is no longer open", module[0].getCloseQuestion());
			int listeners = other.getInternalFrameListeners().length;
			module[0].dispose();
			assertNull("no steps to go back to", second.getHeadingAction(null));
			assertNotNull("the settings can still be saved from the network's tab",
					find((Container) second.getContent(null), "saveSettings"));
			assertEquals("the network no longer holds on to the closed tab", listeners - 1,
					other.getInternalFrameListeners().length);
		});
	}

	/** A settings file that is opened reads the data beside it and shows step 3 with its choices (#1304). */
	@Test
	public void anOpenedSettingsFileShowsStep3WithItsChoices() throws Exception {
		File data = File.createTempFile("rows", ".txt");
		data.deleteOnExit();
		Files.write(data.toPath(), Arrays.asList("a b c", "x x x", "y y y", "x x y", "y x y"));
		File settings = new File(data.getPath().replace(".txt", LearningSettings.EXTENSION));
		settings.deleteOnExit();
		LearningSettings.write(settings, LearningRequest.of(LearningData.read(data)).variables(Arrays.asList("a", "b"))
				.method(LearningMethod.HILL_CLIMBING).score(LearningScore.BIC).seed(7).build(), data.getName(), "0");

		SwingUtilities.invokeAndWait(() -> {
			try {
				frame.addWindow(new LearningModule().openFile(settings));
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			LearningPageModule module = (LearningPageModule) frame.getSelectedWindow();

			AbstractButton act = (AbstractButton) find(module.getPage(), "act");
			assertEquals("Learn the network", act.getText());
			assertTrue(((AbstractButton) find(module.getPage(), "method.HILL_CLIMBING")).isSelected());
			Component said = find(module.getPage(), "settingsSaid");
			assertTrue(said.isVisible());
			assertTrue("another version wrote it", find(module.getPage(), "settingsNotes").isVisible());

			((AbstractButton) find(module.getPage(), "method.GES")).doClick(0);
			assertTrue("a choice changed", !said.isVisible());
		});
	}

	/** A column that has lost its values is named, and the file isn't said to be where the choices come from (#3137). */
	@Test
	public void aColumnWithNoValuesIsSaidToBeLeftOut() throws Exception {
		File data = File.createTempFile("emptied", ".txt");
		data.deleteOnExit();
		Files.write(data.toPath(), Arrays.asList("a b c", "x x x", "y y y", "x y x"));
		File settings = new File(data.getPath().replace(".txt", LearningSettings.EXTENSION));
		settings.deleteOnExit();
		LearningSettings.write(settings, LearningRequest.of(LearningData.read(data)).build(), data.getName(), "0");
		Files.write(data.toPath(), Arrays.asList("a b c", "x x ?", "y y ?", "x y ?"));

		SwingUtilities.invokeAndWait(() -> {
			try {
				frame.addWindow(new LearningModule().openFile(settings));
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			LearningPageModule module = (LearningPageModule) frame.getSelectedWindow();
			assertTrue(!find(module.getPage(), "settingsSaid").isVisible());
			assertTrue(find(module.getPage(), "settingsNotes").isVisible());
		});
	}

	/** <i>File &rsaquo; Open…</i> and a dropped file come this way (#3137). */
	@Test
	public void anOpenedDataFileGoesToTheStepData() throws Exception {
		File data = File.createTempFile("opened", ".txt");
		data.deleteOnExit();
		Files.write(data.toPath(), Arrays.asList("a b", "x x", "y y"));

		SwingUtilities.invokeAndWait(() -> {
			try {
				frame.addWindow(new LearningModule().openFile(data));
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			LearningPageModule tab = (LearningPageModule) frame.getSelectedWindow();
			assertEquals("Learning: " + data.getName().replace(".txt", ""), tab.getTitle());
		});
	}

	@Test
	public void theWaitCursorShowsWhileAFileIsReadAndGoesAfterAnError() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			int[] during = new int[1];
			try {
				DataStep.waiting(frame, () -> {
					during[0] = frame.getCursor().getType();
					throw new IllegalStateException("the file can't be read");
				});
				fail("the error goes on");
			} catch (IllegalStateException expected) {
				assertEquals(Cursor.WAIT_CURSOR, during[0]);
				assertEquals(Cursor.DEFAULT_CURSOR, frame.getCursor().getType());
			}
		});
	}

	private static Component find(Container in, String name) {
		for (Component part : in.getComponents()) {
			if (name.equals(part.getName())) {
				return part;
			}
			Component found = part instanceof Container ? find((Container) part, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
