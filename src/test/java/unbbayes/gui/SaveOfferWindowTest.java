package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.beans.PropertyVetoException;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.SaveRefusedException;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.UnBBayesModule;

/**
 * <i>Save as…</i> beside a refused save, and the question before a file that was read with parts missing is written over
 * (#2223). It needs a display.
 */
public class SaveOfferWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** What came up during the last save: the texts of the questions, and "window: " with the chosen format. */
	private final List<String> dialogs = new ArrayList<String>();
	/** What the user does at each dialog, in turn: the index of a button, or the file chosen (null: cancel). */
	private final LinkedList<Object> answers = new LinkedList<Object>();

	private final Plain plain = new Plain();
	private final Keeping keeping = new Keeping();
	private final ProbabilisticNetwork network = new ProbabilisticNetwork("n");
	private UnBBayesFrame frame;
	private Module window;
	private File read;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		read = folder.newFile("model.net");
		Files.write(read.toPath(), "as it was read".getBytes(StandardCharsets.UTF_8));
		final FileExtensionIODelegator io = new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>(Arrays.asList(plain, keeping)));
			}
		};
		io.savedBy(read, plain);
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			window = new Module(io, network);
			window.setFile(read);
			frame.addWindow((UnBBayesModule) window); // the file window takes its formats from the window in front
			window.setVisible(true);
			try {
				window.setSelected(true);
			} catch (PropertyVetoException e) {
				throw new AssertionError(e);
			}
		});
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			SwingUtilities.invokeAndWait(frame::dispose);
		}
	}

	@Test
	public void aRefusedSaveOffersSaveAsWithTheFormatThatKeeps() throws Exception {
		plain.refuses = true;
		File other = new File(folder.getRoot(), "other.net");
		answers.addAll(Arrays.asList(0 /* Save as… */, other, 0 /* the message "saved" */));

		save(false);

		assertEquals(Arrays.asList("refused", "window: keeping", "File saved"), dialogs);
		assertEquals("keeping", text(other));
		assertEquals("as it was read", text(read));
		assertEquals(other, window.getFile());
	}

	@Test
	public void cancelWritesNothing() throws Exception {
		window.question = "Parts are missing";
		answers.add(2);

		assertEquals("", save(false));

		assertEquals(Arrays.asList("Parts are missing"), dialogs);
		assertEquals("as it was read", text(read));
		assertEquals(read, window.getFile());
	}

	@Test
	public void saveOverItWrites() throws Exception {
		window.question = "Parts are missing";
		answers.add(1);

		assertNull(save(false));

		assertEquals("plain", text(read));
	}

	/** Save as to another file needs no question; choosing the file that was read asks again. */
	@Test
	public void saveAsAsksOnlyForTheFileThatWasRead() throws Exception {
		window.question = "Parts are missing";
		File other = new File(folder.getRoot(), "other.net");
		answers.addAll(Arrays.asList(0, read, 0, other));

		assertNull(save(false));

		assertEquals(Arrays.asList("Parts are missing", "window: plain", "Parts are missing", "window: plain"), dialogs);
		assertEquals("as it was read", text(read));
		assertEquals("plain", text(other));
	}

	@Test
	public void cancelInTheFileWindowWritesNothing() throws Exception {
		window.question = "Parts are missing";
		answers.addAll(Arrays.asList(0, null));

		assertEquals("", save(false));

		assertEquals("as it was read", text(read));
		assertEquals(read, window.getFile());
	}

	/** After Cancel, a later Save as starts on the present format again. */
	@Test
	public void theRefusedFormatIsOfferedOnlyOnce() throws Exception {
		plain.refuses = true;
		answers.add(1);
		save(false);
		dialogs.clear();
		answers.add(null);

		save(true);

		assertEquals(Arrays.asList("window: plain"), dialogs);
	}

	/** While a tab closes, a save that works says nothing, as an ordinary one. */
	@Test
	public void noMessageWhenTheWindowCloses() throws Exception {
		plain.refuses = true;
		answers.addAll(Arrays.asList(0, new File(folder.getRoot(), "other.net")));

		save(false, true);

		assertEquals(Arrays.asList("refused", "window: keeping"), dialogs);
	}

	/** The model's second file is asked about too, once: by the question about what would be lost. */
	@Test
	public void aFileWrittenBesideTheReadOneIsAskedAbout() throws Exception {
		window.question = "Parts are missing";
		File beside = folder.newFile("model.extra");
		answers.addAll(Arrays.asList(beside, 2 /* Cancel */));

		assertEquals("", save(true));

		assertEquals(Arrays.asList("window: plain", "Parts are missing"), dialogs);
		assertEquals("", text(beside));
	}

	/** Another format than the model's own says what it would replace. */
	@Test
	public void anotherFormatAsksBeforeItReplacesTheModelsFiles() throws Exception {
		keeping.question = "The ontology is replaced";
		answers.addAll(Arrays.asList("keeping", read, 2 /* Cancel */));

		assertEquals("", save(true));

		assertEquals("as it was read", text(read));
		assertEquals("The ontology is replaced", dialogs.get(dialogs.size() - 1));
	}

	private static String text(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** Calls what Save calls, answering the dialogs, and says how it went as a menu entry does. */
	private String save(boolean saveAs) throws Exception {
		return save(saveAs, false);
	}

	private String save(boolean saveAs, boolean closes) throws Exception {
		final Method write = UnBBayesFrame.class.getDeclaredMethod("saveModule", UnBBayesModule.class, boolean.class,
				boolean.class);
		final Method tell = UnBBayesFrame.class.getDeclaredMethod("showSaveResult", UnBBayesModule.class, String.class,
				boolean.class);
		write.setAccessible(true);
		tell.setAccessible(true);
		final String[] problem = new String[1];
		final List<Window> answered = new ArrayList<Window>();
		final Timer user = new Timer(100, event -> answer(answered));
		SwingUtilities.invokeAndWait(() -> {
			user.start();
			try {
				problem[0] = (String) write.invoke(frame, window, saveAs, closes);
				if (problem[0] != null && problem[0].length() > 0) {
					tell.invoke(frame, window, problem[0], closes);
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			} finally {
				user.stop();
			}
		});
		return problem[0];
	}

	private void answer(List<Window> answered) {
		for (Window dialog : Window.getWindows()) {
			if (!(dialog instanceof JDialog) || !dialog.isShowing() || answered.contains(dialog)) {
				continue;
			}
			answered.add(dialog);
			JFileChooser chooser = find(dialog, JFileChooser.class);
			JOptionPane pane = find(dialog, JOptionPane.class);
			if (answers.isEmpty() || (chooser == null && (pane == null || pane.getOptions() == null && !"File saved".equals(pane.getMessage())))) {
				dialogs.add("unexpected: " + (pane == null ? dialog : pane.getMessage()));
				dialog.dispose(); // fails the test instead of leaving it open
				continue;
			}
			Object next = answers.removeFirst();
			if (chooser != null && next instanceof String) {
				button(chooser, (String) next).doClick(0);
				next = answers.removeFirst();
			}
			if (chooser != null) {
				dialogs.add("window: " + chosen(chooser));
				if (next == null) {
					chooser.cancelSelection();
				} else {
					chooser.setSelectedFile((File) next);
					SwingUtilities.invokeLater(chooser::approveSelection);
				}
			} else if (pane.getOptions() != null && pane.getOptions().length <= (Integer) next) {
				dialogs.add("unexpected: " + pane.getMessage());
				dialog.dispose();
			} else {
				dialogs.add(String.valueOf(pane.getMessage()));
				pane.setValue(pane.getOptions() == null ? Integer.valueOf(JOptionPane.OK_OPTION)
						: pane.getOptions()[(Integer) next]);
			}
		}
	}

	private static JRadioButton button(Container where, String text) {
		for (Component part : where.getComponents()) {
			if (part instanceof JRadioButton && text.equals(((JRadioButton) part).getText())) {
				return (JRadioButton) part;
			}
			if (part instanceof Container) {
				JRadioButton found = button((Container) part, text);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** @return the name of the format that is chosen in the file window */
	private static String chosen(Container where) {
		for (Component part : where.getComponents()) {
			if (part instanceof JRadioButton && ((JRadioButton) part).isSelected()) {
				return ((JRadioButton) part).getText();
			}
			if (part instanceof Container) {
				String found = chosen((Container) part);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static <T extends Component> T find(Container where, Class<T> kind) {
		for (Component part : where.getComponents()) {
			if (kind.isInstance(part)) {
				return kind.cast(part);
			}
			if (part instanceof Container) {
				T found = find((Container) part, kind);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** A format of .net files that writes its name into the file, and may refuse. */
	private static class Plain implements BaseIO {
		boolean refuses;
		String question;

		@Override
		public String getSaveOverQuestion(Graph graph) {
			return question;
		}

		/** A second file of each model, as an ontology is. */
		@Override
		public List<File> getFilesWritten(File output, Graph graph) {
			File beside = new File(output.getPath().replaceAll("\\.net$", ".extra"));
			return output.getName().endsWith(".net") ? Arrays.asList(output, beside) : Arrays.asList(output);
		}

		@Override
		public String getName() {
			return "plain";
		}

		@Override
		public void setName(String name) {
		}

		@Override
		public Graph load(File input) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void save(File output, Graph net) throws IOException {
			if (refuses) {
				throw new SaveRefusedException("refused", Keeping.class);
			}
			Files.write(output.toPath(), getName().getBytes(StandardCharsets.UTF_8));
		}

		@Override
		public boolean supports(File file, boolean isLoadOnly) {
			return file.getName().endsWith(".net") || file.getName().endsWith(".extra");
		}

		@Override
		public String[] getSupportedFileExtensions(boolean isLoadOnly) {
			return new String[] { "net", "extra" };
		}

		@Override
		public String getSupportedFilesDescription(boolean isLoadOnly) {
			return "Net (.net)";
		}
	}

	private static final class Keeping extends Plain {
		@Override
		public String getName() {
			return "keeping";
		}

		@Override
		public String getSaveSummary(Graph graph) {
			return "Keeps everything.";
		}
	}

	/** A window with a model, two formats and a question that it has until it is saved. */
	private static final class Module extends UnBBayesModule {
		private static final long serialVersionUID = 1L;
		private final transient BaseIO io;
		private final transient Graph model;
		String question;

		Module(BaseIO io, Graph model) {
			this.io = io;
			this.model = model;
		}

		@Override
		public BaseIO getIO() {
			return io;
		}

		@Override
		public Graph getPersistingGraph() {
			return model;
		}

		@Override
		public String getSaveOverQuestion(BaseIO format) {
			return question;
		}

		@Override
		public String getModuleName() {
			return "test";
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return this;
		}
	}
}
