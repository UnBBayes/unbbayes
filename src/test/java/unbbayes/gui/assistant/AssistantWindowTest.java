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
				assertTrue(target.isEditable());
			}
		});
	}
}
