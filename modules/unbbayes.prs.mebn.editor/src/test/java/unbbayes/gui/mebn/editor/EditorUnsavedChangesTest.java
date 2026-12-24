package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.resources.GuiResources;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.util.ResourceController;

/**
 * Closing the editor and quitting ask once about everything that isn't saved, with the main window's own question (#3068).
 * Driven with the real main window and questions; run it with the window-placement agent, so that they stay off the main screen.
 */
public class EditorUnsavedChangesTest {

	private static final ResourceBundle TEXT = ResourceController.newInstance().getBundle(GuiResources.class.getName());
	private static final String TYPED = "% typed here";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private MEBNEditorWindow window;
	private File file;

	@Before
	public void openACopyOfStarTrek() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		file = new File(folder.getRoot(), "copy.ubf");
		new UbfIO().save(file, new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf")));
		on(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); // closing must not end the test's JVM
			window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(file);
			frame.addWindow(window);
			window.setBounds(0, 0, 1100, 700);
			window.setVisible(true);
			return null;
		});
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			on(() -> {
				for (Window open : Window.getWindows()) {
					if (open instanceof JDialog) {
						open.dispose(); // ends a question that a failed test left open
					}
				}
				window.dispose();
				frame.dispose();
				return null;
			});
		}
	}

	private static <T> T on(Callable<T> step) throws Exception {
		FutureTask<T> task = new FutureTask<>(step);
		SwingUtilities.invokeLater(task);
		return task.get(60, TimeUnit.SECONDS);
	}

	private static ResidentNode danger(MultiEntityBayesianNetwork model) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals("DangerToSelf")) {
					return node;
				}
			}
		}
		throw new AssertionError("no DangerToSelf");
	}

	/** Types at the end of the table of DangerToSelf, and doesn't apply it. */
	private JFrame typeInATable() throws Exception {
		return on(() -> {
			ResidentNode node = danger(window.getEditor().getModel());
			window.getEditor().getClassicViews().openTable(node);
			JFrame table = window.getEditor().getClassicViews().controller().getCPTEditionFrame(node);
			JTextComponent text = editable(table.getContentPane());
			text.getDocument().insertString(text.getDocument().getLength(), "\n" + TYPED, null);
			return table;
		});
	}

	private static JTextComponent editable(Container parent) {
		for (Component child : parent.getComponents()) {
			JTextComponent text = child instanceof JTextComponent ? (JTextComponent) child
					: child instanceof Container ? editable((Container) child) : null;
			if (text != null && text.isEditable()) {
				return text;
			}
		}
		return null;
	}

	/** Closes a window as its close button does, without waiting for the question. */
	private static FutureTask<Boolean> close(JInternalFrame closed) {
		FutureTask<Boolean> closing = new FutureTask<>(() -> {
			closed.doDefaultCloseAction();
			return closed.isClosed();
		});
		SwingUtilities.invokeLater(closing);
		return closing;
	}

	/** Quits as the main window does when it closes, without the program's end. */
	private FutureTask<Boolean> quit() throws Exception {
		Method confirm = UnBBayesFrame.class.getDeclaredMethod("confirmQuit");
		confirm.setAccessible(true);
		FutureTask<Boolean> quitting = new FutureTask<>(() -> (Boolean) confirm.invoke(frame));
		SwingUtilities.invokeLater(quitting);
		return quitting;
	}

	private static boolean result(FutureTask<Boolean> task) throws Exception {
		return task.get(30, TimeUnit.SECONDS); // a second question would keep it waiting
	}

	private static JButton button(Container parent, String words) {
		for (Component child : parent.getComponents()) {
			JButton found = child instanceof JButton && words.equals(((JButton) child).getText()) ? (JButton) child
					: child instanceof Container ? button((Container) child, words) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** Waits for the question with this title and presses one of its buttons. */
	private static void answer(String title, String key) throws Exception {
		for (int i = 0; i < 400; i++) {
			boolean answered = on(() -> {
				List<Window> dialogs = new ArrayList<>();
				for (Window open : Window.getWindows()) {
					if (open instanceof JDialog && open.isShowing()) {
						dialogs.add(open);
					}
				}
				if (dialogs.isEmpty()) {
					return false;
				}
				assertEquals("one question at a time", 1, dialogs.size());
				assertEquals(TEXT.getString(title), ((JDialog) dialogs.get(0)).getTitle());
				button(dialogs.get(0), TEXT.getString(key)).doClick(0);
				return true;
			});
			if (answered) {
				return;
			}
			Thread.sleep(25);
		}
		throw new AssertionError("no question " + title);
	}

	private boolean isInTheFile() throws Exception {
		return danger(new UbfIO().loadMebn(file)).getTableFunction().contains(TYPED);
	}

	@Test(timeout = 120000)
	public void anUnchangedModelClosesWithoutAQuestion() throws Exception {
		on(() -> {
			window.getEditor().getClassicViews().openTable(danger(window.getEditor().getModel()));
			return null;
		});
		assertFalse("a table that was only opened", on(window::hasUnsavedChanges));
		assertTrue(result(close(window)));
	}

	@Test(timeout = 120000)
	public void saveWritesTheTextInTheTables() throws Exception {
		typeInATable();
		FutureTask<Boolean> closing = close(window);
		answer("closeQuestionTitle", "closeSave");
		assertTrue("and no other question", result(closing));
		assertTrue(isInTheFile());
	}

	@Test(timeout = 120000)
	public void cancelAndDontSaveLeaveTheFile() throws Exception {
		JFrame table = typeInATable();
		FutureTask<Boolean> closing = close(window);
		answer("closeQuestionTitle", "closeCancel");
		assertFalse(result(closing));
		assertTrue("the table stays open", on(() -> table.isShowing() && window.hasUnsavedChanges()));
		assertFalse(on(() -> danger(window.getEditor().getModel()).getTableFunction().contains(TYPED)));

		closing = close(window);
		answer("closeQuestionTitle", "closeDontSave");
		assertTrue(result(closing));
		assertFalse(on(table::isDisplayable));
		assertFalse(isInTheFile());
	}

	@Test(timeout = 120000)
	public void quittingAsksAboutTheTablesToo() throws Exception {
		typeInATable();
		FutureTask<Boolean> quitting = quit();
		answer("quitTitle", "quitKeepWorking");
		assertFalse(result(quitting));
		assertFalse(isInTheFile());

		quitting = quit();
		answer("quitTitle", "quitSaveAndQuit");
		assertTrue(result(quitting));
		assertTrue(isInTheFile());
	}

	/** Nothing was saved when the model moved to the classic editor, so closing that one asks. */
	@Test(timeout = 120000)
	public void theClassicWindowKnowsTheChanges() throws Exception {
		MEBNNetworkWindow classic = on(() -> {
			danger(window.getEditor().getModel()).setTableFunction(TYPED);
			MEBNNetworkWindow opened = window.classicWindow();
			frame.addWindow(opened);
			opened.setVisible(true);
			window.dispose();
			return opened;
		});
		FutureTask<Boolean> closing = close(classic);
		answer("closeQuestionTitle", "closeCancel");
		assertFalse(result(closing));

		closing = close(classic);
		answer("closeQuestionTitle", "closeSave");
		assertTrue(result(closing));
		assertTrue(isInTheFile());
	}
}
