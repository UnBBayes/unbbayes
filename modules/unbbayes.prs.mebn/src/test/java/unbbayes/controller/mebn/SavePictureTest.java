package unbbayes.controller.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** Saving a picture in the MEBN window asks before it replaces a file (#4587). */
public class SavePictureTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@After
	public void tearDown() throws Exception {
		if (!GraphicsEnvironment.isHeadless()) {
			SwingUtilities.invokeAndWait(() -> {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog) {
						window.dispose(); // ends a modal window that a failed test left open
					}
				}
			});
		}
	}

	/** Without a display the question can't show, and says so by throwing: that tells whether it is asked. */
	@Test
	public void asksOnlyWhenAPictureFileIsThere() throws Exception {
		assumeTrue("with a display, the window test covers this", GraphicsEnvironment.isHeadless());
		folder.newFile("asia.png");
		folder.newFile("b.jpg");
		folder.newFile("notes.txt");
		for (String asked : new String[] { "asia", "asia.png", "b.jpg" }) {
			try {
				choose(asked);
				fail("no question for " + asked);
			} catch (HeadlessException expected) {
				// the question
			}
		}
		for (String free : new String[] { "new", "new.png", "b", "notes.txt" }) {
			choose(free);
		}
	}

	private void choose(String name) {
		JFileChooser chooser = MEBNController.newPictureChooser(folder.getRoot());
		chooser.setSelectedFile(new File(folder.getRoot(), name));
		chooser.approveSelection();
	}

	/** Cancel leaves the file and the file window as they were; Replace writes the picture. */
	@Test(timeout = 90000)
	public void asksBeforeAPictureReplacesAFile() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		File existing = folder.newFile("asia.png");
		byte[] before = "old".getBytes(StandardCharsets.UTF_8);
		Files.write(existing.toPath(), before);
		FutureTask<Void> saving = new FutureTask<Void>(() -> {
			MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("m");
			MEBNController controller = new MEBNController(mebn, new MEBNNetworkWindow(mebn));
			JPanel picture = new JPanel();
			picture.setSize(20, 10);
			controller.saveImage(picture, new Dimension(20, 10));
		}, null);
		SwingUtilities.invokeLater(saving);
		JFileChooser chooser = waitFor(JFileChooser.class);

		approve(chooser, new File(folder.getRoot(), "asia"));
		JOptionPane question = waitFor(JOptionPane.class);
		assertTrue("names the file: " + question.getMessage(), question.getMessage().toString().contains("asia.png"));
		press(question, (String) question.getOptions()[1]); // Cancel
		assertEquals("the file window stays open", chooser, waitFor(JFileChooser.class));
		assertArrayEquals(before, Files.readAllBytes(existing.toPath()));

		approve(chooser, new File(folder.getRoot(), "asia"));
		question = waitFor(JOptionPane.class);
		press(question, (String) question.getOptions()[0]); // Replace
		JOptionPane saved = waitFor(JOptionPane.class);
		SwingUtilities.invokeAndWait(() -> SwingUtilities.getWindowAncestor(saved).dispose());
		saving.get(20, TimeUnit.SECONDS);
		assertEquals(20, ImageIO.read(existing).getWidth());
	}

	private static void approve(JFileChooser chooser, File file) {
		SwingUtilities.invokeLater(() -> { // the question is modal, so do not wait for it here
			chooser.setSelectedFile(file);
			chooser.approveSelection();
		});
	}

	private static void press(JOptionPane question, String text) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JButton button = find(question, JButton.class, text);
			assertNotNull("no button " + text, button);
			button.doClick();
		});
	}

	/** @return the component of this type in a dialog that shows, waiting for it */
	private static <T extends Component> T waitFor(Class<T> type) throws Exception {
		for (int i = 0; i < 200; i++) {
			FutureTask<T> look = new FutureTask<T>(() -> {
				for (Window window : Window.getWindows()) {
					T found = window instanceof JDialog && window.isShowing() ? find((JDialog) window, type, null) : null;
					if (found != null) {
						return found;
					}
				}
				return null;
			});
			SwingUtilities.invokeLater(look);
			T found = look.get(20, TimeUnit.SECONDS);
			if (found != null) {
				return found;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no " + type.getSimpleName() + " appeared");
	}

	/** @param text the text of the button that is looked for, or null for any component of the type */
	private static <T extends Component> T find(Container in, Class<T> type, String text) {
		for (Component c : in.getComponents()) {
			if (type.isInstance(c) && (text == null || text.equals(((JButton) c).getText()))) {
				return type.cast(c);
			}
			T found = c instanceof Container ? find((Container) c, type, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
