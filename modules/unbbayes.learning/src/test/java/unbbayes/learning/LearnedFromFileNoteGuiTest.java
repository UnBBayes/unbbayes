package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JRadioButton;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tools &gt; Learning, TAN and BAN on a CSV file, through every window with its defaults, except that one column is
 * left out: the network has the note <i>learned from a file</i> when it is shown (#3409). The windows run on the
 * event thread, as in the application, and are clicked through their own components. Needs a display.
 */
public class LearnedFromFileNoteGuiTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final AtomicReference<ProbabilisticNetwork> shown = new AtomicReference<ProbabilisticNetwork>();
	private final AtomicReference<Object> noteWhenShown = new AtomicReference<Object>();
	private final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
	private final Set<Window> clicked = new HashSet<Window>();
	private String userHome;
	private MainController controller;
	private File data;

	private interface Learning {
		void start() throws Exception;
	}

	@Before
	public void openTheMainWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		userHome = System.getProperty("user.home");
		System.setProperty("user.home", folder.newFolder("home").toString());
		StringBuilder rows = new StringBuilder("\"Age, years\",My smoking,Secret,Cancer\n");
		for (int i = 0; i < 40; i++) {
			rows.append(i % 2 == 0 ? "old," : "young,").append(i % 4 < 2 ? "yes," : "no,").append(i % 3 == 0 ? "x," : "y,")
					.append(i % 4 == 0 ? "yes\n" : "no\n");
		}
		data = folder.newFile("clinic.csv");
		Files.write(data.toPath(), rows.toString().getBytes(StandardCharsets.UTF_8));
		SwingUtilities.invokeAndWait(() -> {
			controller = new MainController() {
				@Override
				public void showProbabilisticNetwork(ProbabilisticNetwork net) {
					noteWhenShown.set(net.getProperty(LearnedFromFileNote.PROPERTY));
					shown.set(net);
					super.showProbabilisticNetwork(net);
				}
			};
			controller.getScreen().setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
	}

	@After
	public void close() throws Exception {
		if (userHome == null) {
			return;
		}
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog && window.isShowing()) {
					window.dispose();
				}
			}
			if (controller != null) {
				controller.getScreen().dispose();
			}
		});
		System.setProperty("user.home", userHome);
	}

	@Test(timeout = 120000)
	public void learning() throws Exception {
		learn(() -> new ConstructionController(data, controller));
	}

	@Test(timeout = 120000)
	public void tan() throws Exception {
		learn(() -> new ConstructionController(data, controller, 0));
	}

	@Test(timeout = 120000)
	public void ban() throws Exception {
		learn(() -> new ConstructionController(data, controller, 0, true));
	}

	private void learn(Learning learning) throws Exception {
		SwingUtilities.invokeLater(() -> {
			try {
				learning.start();
			} catch (Throwable t) {
				failure.set(t);
			}
		});
		for (int i = 0; i < 1000 && shown.get() == null && failure.get() == null; i++) {
			SwingUtilities.invokeAndWait(this::goOn);
			Thread.sleep(50);
		}
		if (failure.get() != null) {
			throw new AssertionError("the learning failed", failure.get());
		}
		assertNotNull("the network was shown", shown.get());
		assertNotNull("the note is there when the network is shown", noteWhenShown.get());
		JSONObject note = new JSONObject((String) noteWhenShown.get());
		assertEquals(Arrays.<Object>asList("Age, years", "My smoking", "Cancer"), note.getJSONArray("columns").toList());
		assertNull("left out", shown.get().getNode("Secret"));
		if (!"false".equals(System.getProperty("unbbayes.core.expectLearnedFromFile"))) { // the released core doesn't save it
			SwingUtilities.invokeAndWait(() -> {
				try {
					LearnedFromFileNoteTest.assertSavedAndOpened(shown.get(), Arrays.asList("Age, years", "My smoking", "Cancer"),
							folder.newFolder("saved"));
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
		}
	}

	/** Clicks the button that goes on in each window, once, later: the click can open the next modal window. */
	private void goOn() {
		for (Window window : Window.getWindows()) {
			if (!(window instanceof JDialog) || !window.isShowing() || clicked.contains(window)) {
				continue;
			}
			String name = window.getClass().getSimpleName();
			AbstractButton next = null;
			if (name.equals("CompactFileWindow")) {
				next = find(window, AbstractButton.class, LearningWindows.text("no"));
			} else if (name.equals("ChooseVariablesWindow")) {
				JCheckBox secret = find(window, JCheckBox.class, "Secret");
				if (secret != null && secret.isSelected()) {
					secret.doClick();
				}
				// TAN and BAN; a class after the left-out column fails for another reason, also without the note
				JRadioButton classVariable = find(window, JRadioButton.class, "My_smoking");
				if (classVariable != null) {
					classVariable.doClick();
				}
				next = find(window, AbstractButton.class, LearningWindows.text("ok"));
			} else if (name.equals("OrdenationWindow")) {
				next = find(window, AbstractButton.class, LearningWindows.text("continue"));
			} else if (name.equals("LearningPNEditionDialog")) {
				next = (AbstractButton) find(window, JToolBar.class, null).getComponent(1);
			}
			if (next != null) {
				clicked.add(window);
				SwingUtilities.invokeLater(next::doClick);
			}
		}
	}

	private static <T> T find(Container root, Class<T> type, String text) {
		for (Component child : root.getComponents()) {
			if (type.isInstance(child) && (text == null || text.equals(((AbstractButton) child).getText()))) {
				return type.cast(child);
			}
			T found = child instanceof Container ? find((Container) child, type, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
