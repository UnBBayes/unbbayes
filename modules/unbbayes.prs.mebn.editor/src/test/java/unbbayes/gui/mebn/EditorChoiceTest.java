package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.function.Supplier;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.ConfigurationsController;
import unbbayes.gui.mebn.editor.MEBN2Editor;
import unbbayes.gui.mebn.editor.MEBNEditorWindow;
import unbbayes.gui.mebn.extension.MEBNWindowBuilder;
import unbbayes.gui.mebn.plugin.NewEditor;
import unbbayes.util.extension.UnBBayesModule;

/** Which editor models open in (#2967). */
public class EditorChoiceTest {

	private Preferences users;
	private Supplier<NewEditor> finder;

	@Before
	public void aNodeOfTheTestsOwn() throws Exception {
		users = EditorChoice.preferences;
		finder = EditorChoice.finder;
		EditorChoice.preferences = Preferences.userRoot().node("unbbayes-test-EditorChoiceTest");
		EditorChoice.preferences.clear();
		EditorChoice.finder = MEBN2Editor::new;
	}

	@After
	public void takeItAway() throws Exception {
		EditorChoice.preferences.removeNode();
		EditorChoice.preferences = users;
		EditorChoice.finder = finder;
	}

	@Test
	public void theClassicEditorIsTheDefaultAndTheChoiceIsKept() throws Exception {
		assertTrue(EditorChoice.isClassic());
		assertNull(EditorChoice.chosen());

		EditorChoice.setClassic(false);
		EditorChoice.preferences.flush();
		EditorChoice.preferences.sync(); // as a later run of the program reads it
		assertFalse(EditorChoice.isClassic());
		assertTrue(EditorChoice.chosen() instanceof MEBN2Editor);
	}

	@Test
	public void withoutTheNewEditorModelsOpenInTheClassicOne() {
		EditorChoice.finder = () -> null;
		EditorChoice.setClassic(false);
		assertNull(EditorChoice.chosen());
	}

	@Test
	public void newAndOpenedModelsGetTheChosenEditor() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			try {
				File model = new File("examples/mebn/VehicleIdentification/VehicleIdentification.ubf");
				UnBBayesModule classic = new MEBNWindowBuilder().buildUnBBayesModule();
				assertEquals(MEBNNetworkWindow.class, classic.getClass());

				EditorChoice.setClassic(false);
				UnBBayesModule made = new MEBNWindowBuilder().buildUnBBayesModule();
				assertEquals("New shows the page New MTheory (#4747)", "NewModelPage", made.getClass().getSimpleName());
				// the way the program opens a file: with the window that the builder makes
				UnBBayesModule fromBuilder = made.openFile(model);
				assertEquals(MEBNEditorWindow.class, fromBuilder.getClass());
				assertTrue(ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles().contains(model.toString()));
				fromBuilder.dispose();
				UnBBayesModule opened = classic.openFile(model); // the classic window's opening is the program's
				assertEquals(MEBNEditorWindow.class, opened.getClass());
				opened.dispose();

				EditorChoice.setClassic(true);
				UnBBayesModule again = new MEBNWindowBuilder().buildUnBBayesModule().openFile(model);
				assertEquals(MEBNNetworkWindow.class, again.getClass());
				again.dispose();
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}
}
