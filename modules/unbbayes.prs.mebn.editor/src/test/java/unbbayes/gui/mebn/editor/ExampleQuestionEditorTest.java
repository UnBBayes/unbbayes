package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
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
			frame.setSize(1400, 800);
			desktop.add(window);
			window.setBounds(0, 0, width, 720);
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
