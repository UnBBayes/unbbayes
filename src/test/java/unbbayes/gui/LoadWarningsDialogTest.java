package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static unbbayes.gui.HierarchicDefinitionPaneTest.onEdt;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog.ModalityType;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.io.LoadWarning;
import unbbayes.testutil.RestoreGlobalState;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.builder.NetworkWindowBuilder;

/**
 * The main window shows the non-fatal problems found while opening a file (issue #116) in a
 * non-modal dialog, and in the status bar of the network window. Runs on the event dispatch
 * thread; needs a display (e.g. Xvfb).
 */
public class LoadWarningsDialogTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	/**
	 * Opening the main window sets {@link UnBBayesFrame#getIUnBBayes()}; put it back
	 * and dispose any window left open (issue #123).
	 */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	private final List<Window> windows = new ArrayList<Window>();

	static File resource(String name) throws Exception {
		return new File(LoadWarningsDialogTest.class.getResource(name).toURI());
	}

	@Before
	public void setUp() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void tearDown() throws Exception {
		onEdt(() -> {
			for (Window window : windows) {
				window.dispose();
			}
			for (Window window : Window.getWindows()) {
				if (window instanceof LoadWarningsDialog) {
					window.dispose();
				}
			}
			return null;
		});
	}

	static List<LoadWarningsDialog> visibleDialogs() {
		List<LoadWarningsDialog> dialogs = new ArrayList<LoadWarningsDialog>();
		for (Window window : Window.getWindows()) {
			if (window instanceof LoadWarningsDialog && window.isVisible()) {
				dialogs.add((LoadWarningsDialog) window);
			}
		}
		return dialogs;
	}

	static List<NetworkWindow> networkWindows(Container container, List<NetworkWindow> found) {
		for (Component component : container.getComponents()) {
			if (component instanceof NetworkWindow) {
				found.add((NetworkWindow) component);
			} else if (component instanceof Container) {
				networkWindows((Container) component, found);
			}
		}
		return found;
	}

	/** The network window keeps the warnings of the reader that opened its file. */
	@Test
	public void testNetworkWindowKeepsWarnings() throws Exception {
		List<LoadWarning> warnings = onEdt(() -> {
			UnBBayesModule module = new NetworkWindowBuilder().buildUnBBayesModule();
			UnBBayesModule opened = module.openFile(resource("/testCases/dne/netica-user-block.dne"));
			return opened.getLoadWarnings();
		});
		assertEquals(1, warnings.size());
		assertEquals(LoadWarning.DNE_BLOCK_IGNORED, warnings.get(0).getCode());

		List<LoadWarning> none = onEdt(() -> new NetworkWindowBuilder().buildUnBBayesModule()
				.openFile(resource("/testCases/asia.net")).getLoadWarnings());
		assertTrue(none.isEmpty());
	}

	/**
	 * The warnings are listed in the given language (#120): messages of the core are translated
	 * by their codes, other messages (e.g. of plug-ins) are kept, and the line is written in full.
	 */
	@Test
	public void testFormatWarningsTranslated() throws Exception {
		List<LoadWarning> warnings = new ArrayList<LoadWarning>();
		warnings.add(LoadWarning.create(LoadWarning.NET_POTENTIAL_EMPTY, "A", 13, "A"));
		warnings.add(new LoadWarning("b", "Second problem.", null, 7));
		assertEquals("• Line 13: The potential of node A is empty: its table was left empty, please fill it in"
				+ " before compiling the network.\n\n• Line 7: Second problem.",
				LoadWarningsDialog.formatWarnings(warnings, java.util.Locale.ENGLISH));
		assertEquals("• Linha 13: O potencial do nó A está vazio: sua tabela ficou vazia, preencha-a antes de"
				+ " compilar a rede.\n\n• Linha 7: Second problem.",
				LoadWarningsDialog.formatWarnings(warnings, java.util.Locale.forLanguageTag("pt-BR")));
	}

	/** The dialog is not modal, lists each warning and closes with its button. */
	@Test
	public void testDialog() throws Exception {
		final File file = new File("network.dne");
		final List<LoadWarning> warnings = new ArrayList<LoadWarning>();
		warnings.add(new LoadWarning("a", "First problem.", "A", 0));
		warnings.add(new LoadWarning("b", "Second problem.", null, 7));
		LoadWarningsDialog dialog = onEdt(() -> {
			JFrame owner = new JFrame();
			windows.add(owner);
			LoadWarningsDialog d = new LoadWarningsDialog(owner, file, warnings);
			d.setVisible(true);
			return d;
		});
		onEdt(() -> {
			assertEquals(ModalityType.MODELESS, dialog.getModalityType());
			assertTrue(dialog.getTitle(), dialog.getTitle().endsWith("network.dne"));
			// in the language of the GUI (#120)
			assertEquals(LoadWarningsDialog.formatWarnings(warnings,
					unbbayes.util.ResourceController.newInstance().getDefaultLocale()),
					dialog.getTextArea().getText());
			assertFalse(dialog.getTextArea().isEditable());
			assertTrue(dialog.isVisible());
			dialog.getCloseButton().doClick();
			assertFalse(dialog.isDisplayable());
			return null;
		});
	}

	/**
	 * Opening a file in the main window with the open action (as the File menu and the recent
	 * files do) shows the dialog and a message in the status bar of the network window; a file
	 * without problems shows nothing.
	 */
	@Test
	public void testMainWindowShowsWarningsAfterOpening() throws Exception {
		final UnBBayesFrame frame = onEdt(() -> {
			UnBBayesFrame f = new MainController().getScreen();
			windows.add(f);
			return f;
		});
		onEdt(() -> {
			frame.new OpenFileUsingModulesActionListener(resource("/testCases/asia.net")).actionPerformed(null);
			return null;
		});
		assertTrue(onEdt(() -> visibleDialogs().isEmpty()));

		final File file = resource("/testCases/dne/netica-statetitles.dne");
		onEdt(() -> {
			frame.new OpenFileUsingModulesActionListener(file).actionPerformed(null);
			return null;
		});
		onEdt(() -> {
			List<LoadWarningsDialog> dialogs = visibleDialogs();
			assertEquals(1, dialogs.size());
			LoadWarningsDialog dialog = dialogs.get(0);
			assertTrue(dialog.getTitle(), dialog.getTitle().contains("netica-statetitles.dne"));
			String text = dialog.getTextArea().getText();
			assertTrue(text, text.contains("The state titles of node C are not unique"));
			assertEquals(frame, dialog.getOwner());

			NetworkWindow window = null;
			for (NetworkWindow internal : networkWindows(frame.getContentPane(), new ArrayList<NetworkWindow>())) {
				if (file.equals(internal.getFile())) {
					window = internal;
				}
			}
			assertNotNull(window);
			assertEquals(1, window.getLoadWarnings().size());
			assertTrue(window.getStatus().getText(), window.getStatus().getText().contains("1"));

			// nothing to show for a module without warnings
			assertNull(frame.showLoadWarnings(new NetworkWindowBuilder().buildUnBBayesModule(), file));
			return null;
		});
	}
}
