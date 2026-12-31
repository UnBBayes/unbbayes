package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.mebn.EditorChoice;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.extension.UnBBayesModule;

/** The page <i>New MTheory</i> (#4747) in the main window: its card makes a model with an MFrag beside it. Needs a display. */
public class NewModelPageTest {

	private Field preferences;
	private Object users;

	/** The page is the new editor's, so the choice is that one, kept in a node of the test's own. */
	@Before
	public void chooseTheNewEditor() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		preferences = EditorChoice.class.getDeclaredField("preferences");
		preferences.setAccessible(true);
		users = preferences.get(null);
		preferences.set(null, node());
		EditorChoice.setClassic(false);
	}

	@After
	public void theUsersChoiceAgain() throws Exception {
		if (users != null) {
			preferences.set(null, users);
			node().removeNode();
		}
	}

	/** Not the package's node, which the editor keeps the user's settings in: the test removes its own. */
	private static Preferences node() {
		return Preferences.userNodeForPackage(NewModelPageTest.class).node("NewModelPageTest");
	}

	@Test
	public void thePageOpensWithTheKeysOnTheFirstCard() throws Exception {
		UnBBayesFrame[] frame = new UnBBayesFrame[1];
		AbstractButton[] add = new AbstractButton[1];
		try {
			SwingUtilities.invokeAndWait(() -> {
				frame[0] = new MainController().getScreen();
				frame[0].setVisible(true);
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame[0].addWindow(page);
				page.setVisible(true);
				add[0] = buttons(page.getContentPane()).get(0);
			});
			// the focus moves in later events
			Component[] owner = new Component[1];
			boolean[] window = new boolean[1];
			for (int i = 0; i < 100 && owner[0] != add[0]; i++) {
				Thread.sleep(50);
				SwingUtilities.invokeAndWait(() -> {
					owner[0] = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
					window[0] = frame[0].isFocused();
					// another program's window can take the keyboard: asked again only then, so that what the page does is what is seen
					if (!window[0]) {
						frame[0].toFront();
						// for the component that the window remembers: asking for the window itself would forget the card that the page asked for (#4979)
						Component keys = frame[0].getMostRecentFocusOwner();
						(keys != null ? keys : frame[0]).requestFocus();
					}
				});
			}
			assertSame("the window had the keyboard: " + window[0], add[0], owner[0]);
		} finally {
			SwingUtilities.invokeAndWait(() -> frame[0].dispose());
		}
	}

	/** New twice, and the tab's close button: there is one page, and closing it asks nothing. */
	@Test
	public void thereIsOnePageAndItClosesWithoutAQuestion() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesFrame frame = new MainController().getScreen();
			try {
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame.addWindow(page);
				page.setVisible(true);
				int windows = frame.getDesktop().getAllFrames().length;
				frame.addWindow(new MEBN2Editor().newModel());
				assertEquals(windows, frame.getDesktop().getAllFrames().length);

				page.doDefaultCloseAction(); // what the close button does; a question would block here
				assertTrue(page.isClosed());
			} finally {
				frame.dispose();
			}
		});
	}

	/** An example's card opens its file through the main window: the model is beside the page, which stays. */
	@Test
	public void aFileOpensBesideThePageAndOneThatCannotBeReadLeavesIt() throws Exception {
		File broken = File.createTempFile("broken", ".ubf");
		broken.deleteOnExit();
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesFrame frame = new MainController().getScreen();
			try {
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame.addWindow(page);
				page.setVisible(true);

				try {
					new NewModelPage().openFile(broken);
					fail("an empty file is no model");
				} catch (Exception expected) {
					assertFalse(page.isClosed());
				}

				UnBBayesModule made = new NewModelPage().openFile(new File("examples/mebn/StarTrek/StarTrek.ubf"));
				frame.addWindow(made);
				assertTrue(made instanceof MEBNEditorWindow);
				assertFalse(page.isClosed());
			} catch (IOException e) {
				throw new AssertionError(e);
			} finally {
				frame.dispose();
			}
		});
	}

	@Test
	public void theCardFollowsTheChoiceOfTheClassicEditor() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesFrame frame = new MainController().getScreen();
			try {
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame.addWindow(page);
				EditorChoice.setClassic(true);
				buttons(page.getContentPane()).get(0).doClick(0);

				MEBNNetworkWindow model = null;
				for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
					assertFalse(window instanceof MEBNEditorWindow);
					if (window instanceof MEBNNetworkWindow) {
						model = (MEBNNetworkWindow) window;
					}
				}
				assertNotNull(model);
				assertEquals(1, ((MultiEntityBayesianNetwork) model.getPersistingGraph()).getDomainMFragList().size());
			} finally {
				frame.dispose();
			}
		});
	}

	@Test
	public void theGuidesAreInTheProgramsLanguage() {
		assertTrue(NewModelPage.guide(false, java.util.Locale.ENGLISH).toString().endsWith("/tutorials/mebn/"));
		assertTrue(NewModelPage.guide(true, java.util.Locale.ENGLISH).toString().endsWith("/user-guide/mebn-numbers/"));
		assertTrue(NewModelPage.guide(false, new java.util.Locale("pt", "BR")).toString().endsWith("/pt/mebn/"));
		assertTrue(NewModelPage.guide(true, new java.util.Locale("pt", "BR")).toString().endsWith("/pt/mebn-numeros/"));
		assertTrue(NewModelPage.starter(java.util.Locale.ENGLISH).toString().endsWith("/tutorials/mebn-editor/"));
		assertTrue(NewModelPage.starter(new java.util.Locale("pt", "BR")).toString().endsWith("/pt/mebn-editor/"));
	}

	@Test
	public void theFirstCardAddsAnMFragInATabBesideThePage() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesFrame frame = new MainController().getScreen();
			try {
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame.addWindow(page);
				page.setVisible(true);

				List<AbstractButton> buttons = buttons(page.getContentPane());
				AbstractButton add = buttons.get(0);
				assertEquals("Add an MFrag", add.getAccessibleContext().getAccessibleName());
				add.doClick(0);

				MEBNEditorWindow model = null;
				for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
					if (window instanceof MEBNEditorWindow) {
						model = (MEBNEditorWindow) window;
					}
				}
				assertTrue("a model, and the page stays", model != null && !page.isClosed());
				assertEquals(1, model.getEditor().getModel().getDomainMFragList().size());
			} finally {
				frame.dispose();
			}
		});
	}

	private static List<AbstractButton> buttons(Container in) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (Component c : in.getComponents()) {
			if (c instanceof javax.swing.JScrollBar) {
				continue;
			}
			if (c instanceof AbstractButton) {
				found.add((AbstractButton) c);
			} else if (c instanceof Container) {
				found.addAll(buttons((Container) c));
			}
		}
		return found;
	}
}
