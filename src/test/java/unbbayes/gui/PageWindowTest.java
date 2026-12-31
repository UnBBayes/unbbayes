package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.util.extension.UnBBayesModule;

/**
 * A plug-in's page (#4747): a window that is a {@link PageWindow}, with a {@link StartPage} of the plug-in's own cards in it.
 * Needs a display.
 */
public class PageWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;

	/** A page as a plug-in would write one. */
	private static class Page extends UnBBayesModule implements PageWindow {
		private static final long serialVersionUID = 1L;

		Page() {
			super("New thing");
			setClosable(true);
		}

		@Override
		public String getModuleName() {
			return "New thing";
		}

		@Override
		public unbbayes.io.BaseIO getIO() {
			return null;
		}

		@Override
		public unbbayes.prs.Graph getPersistingGraph() {
			return null;
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return null;
		}
	}

	@Test
	public void aPageWithSomethingToLoseAsksBeforeItCloses() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			Page page = new Page() {
				private static final long serialVersionUID = 1L;

				@Override
				public CloseQuestion getCloseQuestion() {
					return new CloseQuestion("Leave?", "It is lost.", "Leave");
				}
			};
			frame.addWindow(page);
			page.setVisible(true);

			answerQuestion("Cancel");
			page.doDefaultCloseAction();
			assertFalse("Cancel keeps the page", page.isClosed());

			answerQuestion("Leave");
			page.doDefaultCloseAction();
			assertTrue(page.isClosed());
		});
	}

	/** Gives this answer to the next question that shows. */
	private static void answerQuestion(String answer) {
		javax.swing.Timer timer = new javax.swing.Timer(50, null);
		timer.addActionListener(e -> {
			for (java.awt.Window window : java.awt.Window.getWindows()) {
				if (window instanceof JDialog && window.isShowing()) {
					for (Component child : ((JDialog) window).getContentPane().getComponents()) {
						if (child instanceof JOptionPane) {
							((JOptionPane) child).setValue(answer);
							timer.stop();
						}
					}
				}
			}
		});
		timer.start();
	}

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
	}

	@Test
	public void thereIsOneOfAPageAndItIsNotSaved() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			Page first = new Page();
			frame.addWindow(first);
			first.setVisible(true);
			frame.addWindow(new Page());

			assertEquals(1, frame.getDesktop().getAllFrames().length);
			assertSame(first, frame.getSelectedWindow());
			assertFalse("nothing to save", frame.canSaveWindowInFront());
		});
	}

	@Test
	public void aPluginsPageHasItsOwnCardsAndItsExamples() throws Exception {
		File examples = folder.newFolder("examples");
		java.nio.file.Files.copy(new File("release-examples", "bn/net/asia.net").toPath(), new File(examples, "asia.net").toPath());
		java.nio.file.Files.write(new File(examples, ExampleLibrary.LIST_FILE).toPath(), ("{\"examples\": [{\"file\": \"asia.net\","
				+ " \"name\": {\"en\": \"My example\", \"pt\": \"My example\"}}]}").getBytes("UTF-8"));
		AtomicInteger added = new AtomicInteger();
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			StartPage page = new StartPage("New thing",
					Arrays.asList(new StartPage.Choice("file-plus", "Add a thing", "A sentence.", added::incrementAndGet)),
					new ArrayList<StartPage.LearnLink>(), examples, frame);
			List<String> names = new ArrayList<String>();
			for (AbstractButton button : buttons(page)) {
				names.add(button.getAccessibleContext().getAccessibleName());
			}

			assertEquals("New thing", page.getAccessibleContext().getAccessibleName());
			assertTrue(names.toString(), names.contains("Add a thing") && names.contains("My example"));
			assertEquals("no Core cards", 1 + 1 + 1, names.size()); // the card, All examples, the example
			buttons(page).get(0).doClick(0);
		});
		assertEquals(1, added.get());
	}

	private static List<AbstractButton> buttons(Container in) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (Component c : in.getComponents()) {
			if (c instanceof AbstractButton && c.getAccessibleContext().getAccessibleName() != null
					&& !(c.getParent() instanceof javax.swing.JScrollBar)) {
				found.add((AbstractButton) c);
			} else if (c instanceof Container && !(c instanceof javax.swing.JScrollBar) && !(c instanceof StatusLine)) {
				found.addAll(buttons((Container) c));
			}
		}
		return found;
	}
}
