package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JSplitPane;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.EdtTestSupport;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * The assistant docked on the right of the main window, or floating, and starting a network
 * when none is open (issue #711). Needs a display: headless runs skip it.
 */
public class AssistantWindowTest {

	private UnBBayesFrame frame;
	private Preferences saved;
	private Preferences testNode;

	@Before
	public void openFrame() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		saved = AssistantWindow.preferences;
		testNode = Preferences.userRoot().node("unbbayes-test/assistant-window-" + System.nanoTime());
		AssistantWindow.preferences = testNode;
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				frame = new MainController().getScreen();
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		if (saved == null) {
			return; // skipped
		}
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				if (AssistantWindow.current() != null) {
					AssistantWindow.current().hide();
				}
				for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
					window.dispose();
				}
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
		AssistantWindow.preferences = saved;
		testNode.removeNode();
	}

	private Component center() {
		return ((BorderLayout) frame.getContentPane().getLayout()).getLayoutComponent(BorderLayout.CENTER);
	}

	/** Docked by default: a split pane with the desktop on the left and the assistant on the right. */
	@Test
	public void docksOnTheRightByDefault() throws Throwable {
		final Component desktop = center();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow.open(frame);
				AssistantWindow assistant = AssistantWindow.current();
				assertTrue(assistant.isDocked());
				assertNull(assistant.getDialog());
				JSplitPane split = (JSplitPane) center();
				assertSame(desktop, split.getLeftComponent());
				assertSame(assistant.getPanel(), split.getRightComponent());
				assertEquals("Float", assistant.getPanel().dockButtonForTest().getText());
			}
		});
	}

	/** Float moves it to a window and puts the desktop back; the choice is remembered; Dock returns it. */
	@Test
	public void floatsAndDocksAgain() throws Throwable {
		final Component desktop = center();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow.open(frame);
				AssistantWindow assistant = AssistantWindow.current();
				assistant.getPanel().dockButtonForTest().doClick();
				assertFalse(assistant.isDocked());
				assertSame("the desktop is back", desktop, center());
				assertNotNull(assistant.getDialog());
				assertSame(assistant.getPanel(), assistant.getDialog().getContentPane());
				assertFalse(testNode.getBoolean(AssistantWindow.DOCKED_KEY, true));

				assistant.getPanel().dockButtonForTest().doClick();
				assertTrue(assistant.isDocked());
				assertNull(assistant.getDialog());
				assertTrue(testNode.getBoolean(AssistantWindow.DOCKED_KEY, false));
			}
		});
	}

	/** The docked close button hides it; Help &gt; UnBBayes Assistant brings back the same conversation. */
	@Test
	public void closeHidesAndOpenRestores() throws Throwable {
		final Component desktop = center();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow.open(frame);
				AssistantWindow assistant = AssistantWindow.current();
				AssistantPanel panel = assistant.getPanel();
				panel.closeButtonForTest().doClick();
				assertSame(desktop, center());
				AssistantWindow.open(frame);
				assertSame("same panel, same conversation", panel, AssistantWindow.current().getPanel());
				assertTrue(AssistantWindow.current().isDocked());
			}
		});
	}

	/**
	 * Cancel on the first set-up closes the docked panel and the floating window, and the next opening shows the
	 * set-up again (#3353).
	 */
	@Test
	public void cancelOnTheFirstSetupClosesTheAssistant() throws Throwable {
		final Component desktop = center();
		final java.io.File settings = java.nio.file.Files.createTempDirectory("assistant-setup").toFile();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow assistant = new AssistantWindow(frame, settings, new ScriptedTransport(),
						java.util.Locale.ENGLISH);
				JButton cancel = button(assistant.getPanel(), "Cancel");
				assistant.place(true);
				assertTrue(assistant.isDocked());
				cancel.doClick();
				assertFalse(assistant.isDocked());
				assertSame("the desktop is back", desktop, center());

				assistant.place(false);
				assertNotNull(assistant.getDialog());
				assertTrue("the set-up again", cancel.isShowing());
				cancel.doClick();
				assertNull(assistant.getDialog());
			}
		});
	}

	/** The button with this text in {@code parent}, or null. */
	private static JButton button(java.awt.Container parent, String text) {
		for (Component c : parent.getComponents()) {
			if (c instanceof JButton && text.equals(((JButton) c).getText())) {
				return (JButton) c;
			}
			JButton inside = c instanceof java.awt.Container ? button((java.awt.Container) c, text) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** With no network open, the host's create() starts one and selects it. */
	@Test
	public void createStartsASelectedNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow.open(frame);
				assertNull(frame.getSelectedWindow());
				AssistantPanel.Target target = AssistantWindow.current().targets().create();
				assertNotNull(target);
				assertTrue(frame.getSelectedWindow() instanceof NetworkWindow);
				assertSame(frame.getSelectedWindow(), target.getKey());
				assertTrue(target.getWorkspace().isEditable());
			}
		});
	}

	/** Names that are not plain file names, and files that aren't there, give no lesson network. */
	@Test
	public void lessonNetworksComeFromTheLessonsFolderOnly() throws Exception {
		java.nio.file.Path folder = java.nio.file.Files.createTempDirectory("lesson");
		java.io.File file = AssistantWindow.lessonFile("asia.net", folder);
		assertEquals(folder.resolve("asia.net").toFile(), file);
		assertTrue(new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8").contains("node"));
		assertNull(AssistantWindow.lessonFile("../index.json", folder));
		assertNull(AssistantWindow.lessonFile("missing.net", folder));
	}

	/** Starts the lesson that begins with asia and returns its window. */
	private NetworkWindow startLesson() throws Throwable {
		final NetworkWindow[] window = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				AssistantWindow.open(frame);
				AssistantWindow.current().getPanel().clickLinkForTest(AssistantPanel.LINK + "lesson/first-network");
			}
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				JInternalFrame selected = frame.getDesktop().getSelectedFrame();
				assertTrue(String.valueOf(selected), selected instanceof NetworkWindow);
				window[0] = (NetworkWindow) selected;
			}
		});
		return window[0];
	}

	/** Starting a lesson that begins with asia opens asia in a new, selected window (#914), as an example is opened. */
	@Test
	public void aLessonOpensItsNetworkInTheMainWindow() throws Throwable {
		java.util.List<String> recent = new java.util.ArrayList<String>(unbbayes.controller.ConfigurationsController
				.getInstance().getConfigurations().getPreviewOpenFiles());
		NetworkWindow window = startLesson();
		assertNotNull(window.getNet().getNode("X"));
		assertNotNull(AssistantWindow.current().getPanel().getLessonForTest());
		assertTrue(window.getTitle(), window.getTitle().startsWith("asia ("));
		assertEquals("a lesson's network is not a recent file", recent, unbbayes.controller.ConfigurationsController
				.getInstance().getConfigurations().getPreviewOpenFiles());
	}

	/**
	 * What the user saved from a lesson stays when the lesson starts again, and so does a file that an earlier version
	 * put in ~/.unbbayes/lessons (#3354).
	 */
	@Test
	public void startingALessonAgainKeepsTheSavedNetwork() throws Throwable {
		final String home = System.getProperty("user.home");
		java.nio.file.Path fake = java.nio.file.Files.createTempDirectory("home");
		java.nio.file.Path old = java.nio.file.Files.createDirectories(fake.resolve(".unbbayes/lessons"))
				.resolve("asia.net");
		java.nio.file.Files.write(old, "from an earlier version".getBytes("UTF-8"));
		System.setProperty("user.home", fake.toString());
		try {
			final NetworkWindow first = startLesson();
			assertNull("no file, so Save asks where to put it", first.getFile());
			final java.io.File mine = fake.resolve("asia.net").toFile();
			EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
				public void run() throws Exception {
					first.getNet().getNode("X").setDescription("changed by the user");
					frame.getController().saveNet(mine, first);
					first.setFile(mine);
				}
			});
			byte[] saved = java.nio.file.Files.readAllBytes(mine.toPath());

			NetworkWindow second = startLesson();
			assertTrue("a new window", first != second);
			assertNull(second.getFile());
			org.junit.Assert.assertArrayEquals(saved, java.nio.file.Files.readAllBytes(mine.toPath()));
			assertEquals("from an earlier version", new String(java.nio.file.Files.readAllBytes(old), "UTF-8"));
			assertEquals("nothing new in the lessons folder", 1, old.getParent().toFile().list().length);
		} finally {
			System.setProperty("user.home", home);
		}
	}
}
