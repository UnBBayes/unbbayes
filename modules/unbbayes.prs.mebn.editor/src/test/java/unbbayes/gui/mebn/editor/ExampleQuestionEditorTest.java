package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.OpenedExample;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;

/** The editor of an example that was opened, with its question to try (#4747). */
public class ExampleQuestionEditorTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");

	private JFrame frame;
	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private Locale before;

	@Before
	public void setUp() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void tearDown() throws Exception {
		if (before != null) {
			Locale.setDefault(before);
		}
		if (window != null) {
			SwingUtilities.invokeAndWait(() -> {
				ModelController commands = editor.getController().getModelController();
				if (commands.getKnowledgeBaseInUse() instanceof PowerLoomKB) {
					commands.clearKnowledgeBase(); // PowerLoom is one for the whole program
				}
				window.dispose();
				frame.dispose();
			});
		}
	}

	/** Opens the example in a window of this width, the way Core marks the window it opens an example in. */
	private void open(int width) throws Exception {
		open(width, 720);
	}

	private void open(int width, int height) throws Exception {
		File file = new File(FOLDER, "StarTrek.ubf");
		Constructor<OpenedExample.Evidence> set = OpenedExample.Evidence.class.getDeclaredConstructor(File.class, String.class, String.class);
		set.setAccessible(true);
		Constructor<OpenedExample> example = OpenedExample.class.getDeclaredConstructor(File.class, List.class);
		example.setAccessible(true);
		List<OpenedExample.Evidence> sets = new ArrayList<OpenedExample.Evidence>();
		sets.add(set.newInstance(new File(FOLDER, "KnowledgeBase_Situation1.plm"), "Four starships around ours", ""));
		OpenedExample opened = example.newInstance(file, sets);
		SwingUtilities.invokeAndWait(() -> {
			try {
				window = new MEBNEditorWindow(new UbfIO().loadMebn(file));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			editor = window.getEditor();
			window.putClientProperty("unbbayes.openedExample", opened);
			JDesktopPane desktop = new JDesktopPane();
			frame = new JFrame();
			frame.add(desktop);
			frame.setSize(1400, height + 80);
			desktop.add(window);
			window.setBounds(0, 0, width, height);
			window.setVisible(true);
			frame.setVisible(true);
		});
		for (int i = 0; i < 3; i++) {
			SwingUtilities.invokeAndWait(() -> { });
		}
	}

	@Test
	public void opensTheMFragOfTheQuestionBesideAskAndAClickFillsItInWithoutAsking() throws Exception {
		open(1280);
		SwingUtilities.invokeAndWait(() -> {
			JButton offered = editor.getQueryPanel().suggestion();
			assertNotNull("Ask is open with the question", offered);
			assertNull("no node is picked yet", editor.getQueryPanel().getNode());
			offered.doClick();
			assertEquals("the set's observations are loaded", 36, observations());
			assertEquals("HarmPotential", editor.getQueryPanel().getNode().getName());
			assertEquals(Arrays.asList("ST4", "T1"), editor.getQueryPanel().getNames());
			assertNotNull("it stays until the first answer", editor.getQueryPanel().suggestion());
		});
	}

	@Test
	public void aClickAfterClearingLoadsAgainAndOneThatLoadsNothingFillsNothing() throws Exception {
		open(1280);
		SwingUtilities.invokeAndWait(() -> {
			editor.setConfirm(question -> true);
			JButton offered = editor.getQueryPanel().suggestion();
			offered.doClick();
			editor.getKnowledgeBase().clear();
			editor.getQueryPanel().refresh();
			assertEquals(0, observations());
			assertNotNull("it stays until the first answer", editor.getQueryPanel().suggestion());
			editor.getQueryPanel().suggestion().doClick();
			assertEquals(36, observations());

			// after Save as the model is the user's: no set, so no question, and an old card fills nothing
			editor.getKnowledgeBase().clear();
			window.setFile(new File("target/a-copy.ubf"));
			editor.getQueryPanel().setNode(null);
			offered.doClick();
			assertEquals(0, observations());
			assertNull(editor.getQueryPanel().getNode());
			assertNull(editor.getQueryPanel().suggestion());
		});
	}

	/** In a low window the button that a click or <i>Tab</i> goes to is scrolled into view (#4968). */
	@Test
	public void theFocusedButtonOfAskIsInViewInALowWindow() throws Exception {
		open(1280, 600);
		SwingUtilities.invokeAndWait(() -> editor.getQueryPanel().suggestion().doClick());
		settle();
		SwingUtilities.invokeAndWait(() -> {
			JComponent ask = find(window, "askNow");
			assertEquals("the focus is on Ask", ask, KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
			assertInView(ask);
			Component previous = ask.getFocusCycleRootAncestor().getFocusTraversalPolicy().getComponentBefore(ask.getFocusCycleRootAncestor(), ask);
			view(ask).setViewPosition(new Point());
			previous.requestFocusInWindow();
		});
		settle();
		SwingUtilities.invokeAndWait(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().focusNextComponent());
		settle();
		int[] at = new int[1];
		SwingUtilities.invokeAndWait(() -> {
			JComponent ask = find(window, "askNow");
			assertEquals(ask, KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
			assertInView(ask);
			at[0] = view(ask).getViewPosition().y;
			KeyboardFocusManager.getCurrentKeyboardFocusManager().focusPreviousComponent(); // in view as well
		});
		settle();
		SwingUtilities.invokeAndWait(() -> assertEquals("it stays still for what is in view", at[0], view(find(window, "askNow")).getViewPosition().y));
	}

	private static void settle() throws Exception {
		for (int i = 0; i < 5; i++) {
			Thread.sleep(40);
			SwingUtilities.invokeAndWait(() -> { });
		}
	}

	private static JViewport view(Component inside) {
		return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, inside);
	}

	private static void assertInView(JComponent component) {
		JViewport view = view(component);
		Rectangle there = SwingUtilities.convertRectangle(component.getParent(), component.getBounds(), view);
		assertTrue(there + " in " + view.getSize(), there.y >= 0 && there.y + there.height <= view.getHeight());
	}

	private static JComponent find(Container in, String name) {
		for (Component each : in.getComponents()) {
			if (name.equals(each.getName())) {
				return (JComponent) each;
			}
			if (each instanceof Container) {
				JComponent found = find((Container) each, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private int observations() {
		int found = 0;
		for (MFrag mfrag : editor.getModel().getMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				found += node.getRandomVariableFindingList().size();
			}
		}
		return found;
	}

	@Test
	public void belowAThousandPixelsAskStaysClosedUntilItIsAskedFor() throws Exception {
		open(900);
		SwingUtilities.invokeAndWait(() -> {
			assertNull(editor.getQueryPanel());
			editor.openAsk();
			assertNotNull(editor.getQueryPanel().suggestion());
		});
	}
}
