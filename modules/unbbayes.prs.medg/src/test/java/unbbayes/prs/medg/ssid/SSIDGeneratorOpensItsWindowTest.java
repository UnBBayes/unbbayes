package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JDesktopPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.docs.TutorialPage;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.Network;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;

/**
 * Pins that MEDG's algorithm opens the window of its answer itself, from inside the run (#2875): the query goes
 * through {@link MEBNController#executeQuery(List)}, which gives the generator its mediator, and the generator
 * adds a {@link NetworkWindow} to the main window and keeps the MEBN editor from switching to its own compiled
 * view. The split of {@code MEBNController} (#2959) must keep this for the classic editor.
 * <p>
 * The main window is built but never shown, so nothing appears on a developer's screen. Building it needs a
 * display (CI runs the module under xvfb-run). Without a mediator the generator only returns the network:
 * {@code MedgPageTest} runs it that way.
 */
public class SSIDGeneratorOpensItsWindowTest {

	/** The main window, whose constructor shows it: this one stays hidden. */
	private static class HiddenMainWindow extends UnBBayesFrame {
		private static final long serialVersionUID = 1L;

		HiddenMainWindow() {
			super(null); // the main controller is only for the menus, which the test doesn't use
		}

		@Override
		public void setVisible(boolean visible) {
			// never on a developer's screen
		}
	}

	private UnBBayesFrame frame;
	private MEBNNetworkWindow editor;

	@Before
	public void buildTheMainWindow() throws Exception {
		Assume.assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> frame = new HiddenMainWindow());
	}

	@After
	public void disposeTheMainWindow() throws Exception {
		if (frame != null) {
			SwingUtilities.invokeAndWait(() -> frame.dispose());
		}
	}

	@Test
	public void theRunOpensTheAnswersWindowAndTheEditorStays() throws Exception {
		PrintStream out = System.out;
		// the reader and the algorithm print a long trace; keep the build log readable
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		Network answer;
		MEBNController controller;
		try {
			MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) new MEDGUBFIO2()
					.load(TutorialPage.projectFile("modules/unbbayes.prs.medg/release-examples/fisher/fisher.ubf"));
			SwingUtilities.invokeAndWait(() -> {
				editor = new MEBNNetworkWindow(model);
				frame.addWindow(editor);
			});
			controller = (MEBNController) editor.getController();
			controller.loadFindingsFile(
					TutorialPage.projectFile("modules/unbbayes.prs.medg/release-examples/fisher/fisher.plm"));
			controller.setSSBNGenerator(new SSIDGeneratorBuilder().buildSSBNGenerator());
			// the generator adds the utility nodes to the list
			List<Query> queries = new ArrayList<Query>();
			queries.add(new MEBNQueryService().createQuery(model, "AllowableCatchVolume", "NORTHSEA", "YEAR2015"));
			answer = controller.executeQuery(queries);
			// the generator opens the window on the event thread, then fits its boxes in a second event
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(() -> { });
		} finally {
			System.setOut(out);
		}

		assertNotNull(answer);
		SwingUtilities.invokeAndWait(() -> {
			List<NetworkWindow> opened = openedBeside(editor);
			assertEquals("the run opened one window", 1, opened.size());
			NetworkWindow window = opened.get(0);
			assertSame("it shows the answer", answer, window.getController().getNetwork());
			assertEquals("SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)", window.getTitle());
			assertSame(frame, window.getUnbbayesFrame());
			assertFalse("the main window was never shown", frame.isShowing());
			assertFalse("the editor doesn't switch to its compiled view", controller.isToTurnToSSBNMode());
			assertTrue("the editor's pane is still there",
					SwingUtilities.isDescendingFrom(editor.getMebnEditionPane(), editor));
		});
	}

	/** The network windows in the editor's desktop, apart from the editor itself. */
	private static List<NetworkWindow> openedBeside(MEBNNetworkWindow editor) {
		JDesktopPane desktop = editor.getDesktopPane();
		assertNotNull("the editor is in the main window", desktop);
		List<NetworkWindow> windows = new ArrayList<NetworkWindow>();
		for (Component component : desktop.getComponents()) {
			if (component instanceof NetworkWindow && component != editor) {
				windows.add((NetworkWindow) component);
			}
		}
		return windows;
	}
}
