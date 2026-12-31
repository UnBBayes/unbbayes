package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.FileHistoryController;

/**
 * MLN's file windows share the folder of File &gt; Open (#3002).
 */
public class FileWindowsTest {

	/** Ends a test that waits for a window (#5119): after two minutes, closes the dialogs that show and names them. */
	@org.junit.Rule
	public final org.junit.rules.ExternalResource windowLimit = new org.junit.rules.ExternalResource() {
		private final java.util.List<String> closed = new java.util.concurrent.CopyOnWriteArrayList<String>();
		private javax.swing.Timer timer;

		@Override
		protected void before() {
			// a Swing timer also runs while a modal window waits
			timer = new javax.swing.Timer(1000, event -> {
				for (java.awt.Window window : java.awt.Window.getWindows()) {
					if (window instanceof java.awt.Dialog && window.isShowing()) {
						closed.add(((java.awt.Dialog) window).getTitle());
						window.dispose();
					}
				}
			});
			timer.setInitialDelay(120000);
			timer.start();
		}

		@Override
		protected void after() {
			timer.stop();
			org.junit.Assert.assertEquals("still open after the time limit", java.util.Collections.emptyList(), closed);
		}
	};

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private File before;

	/** Both cores keep the folder in Swing classes, and core 4.50.0's needs a display. */
	@Before
	public void keepFolder() {
		assumeFalse("a file window needs a display", GraphicsEnvironment.isHeadless());
		before = FileHistoryController.getInstance().getCurrentDirectory();
	}

	@After
	public void restoreFolder() {
		if (before != null) {
			FileHistoryController.getInstance().setCurrentDirectory(before);
		}
	}

	/** The window starts where File &gt; Open is, and File &gt; Open follows the file the user accepts. */
	@Test
	public void testSharesTheFolderOfFileOpen() throws IOException {
		// canonical paths: on macOS the temporary folder is behind a symbolic link
		File first = folder.newFolder("first").getCanonicalFile();
		File second = folder.newFolder("second").getCanonicalFile();

		FileHistoryController.getInstance().setCurrentDirectory(first);
		assertEquals(first, new File(FileWindows.startFolder()).getCanonicalFile());

		// a full path typed in the window: it still shows the first folder when the user accepts
		JFileChooser chooser = new JFileChooser(first);
		chooser.setSelectedFile(new File(second, "prog.mln"));
		chooser.setCurrentDirectory(first);
		FileWindows.remember(chooser);
		assertEquals(second, FileHistoryController.getInstance().getCurrentDirectory().getCanonicalFile());
	}

	/** The three Load buttons open their window in the shared folder, and share the folder of the file the user picks. */
	@Test
	public void testTheLoadButtonsUseTheSharedFolder() throws Exception {
		Janela[] panel = new Janela[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new Janela());
		for (String name : new String[] {"mLNLoadButton", "evdLoadButton", "qryLoadButton"}) {
			File start = folder.newFolder(name + "-start").getCanonicalFile();
			File picked = folder.newFolder(name + "-picked").getCanonicalFile();
			File file = new File(picked, "file.txt");
			assertTrue(file.createNewFile());
			FileHistoryController.getInstance().setCurrentDirectory(start);

			Field field = Janela.class.getDeclaredField(name);
			field.setAccessible(true);
			JButton button = (JButton) field.get(panel[0]);
			SwingUtilities.invokeLater(button::doClick); // returns only when its modal window closes
			JFileChooser chooser = waitForFileWindow();
			File[] opened = new File[1];
			SwingUtilities.invokeAndWait(() -> {
				opened[0] = chooser.getCurrentDirectory();
				chooser.setSelectedFile(file);
				chooser.approveSelection();
			});
			SwingUtilities.invokeAndWait(() -> { }); // the button's action has finished
			assertEquals(name, start, opened[0].getCanonicalFile());
			assertEquals(name, picked, FileHistoryController.getInstance().getCurrentDirectory().getCanonicalFile());
		}
	}

	/** @return the file window that is open, waiting up to 20 seconds for it */
	private static JFileChooser waitForFileWindow() throws Exception {
		JFileChooser[] found = new JFileChooser[1];
		for (long end = System.nanoTime() + 20_000_000_000L; System.nanoTime() < end; Thread.sleep(20)) {
			SwingUtilities.invokeAndWait(() -> {
				for (Window window : Window.getWindows()) {
					if (window.isShowing() && window instanceof JDialog) {
						for (Component child : ((JDialog) window).getContentPane().getComponents()) {
							if (child instanceof JFileChooser) {
								found[0] = (JFileChooser) child;
							}
						}
					}
				}
			});
			if (found[0] != null) {
				return found[0];
			}
		}
		throw new AssertionError("no file window opened");
	}
}
