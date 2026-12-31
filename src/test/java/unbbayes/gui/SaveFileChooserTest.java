package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.FileHistoryController;
import unbbayes.controller.MainController;
import unbbayes.controller.NetworkController;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Save and Save as ask before they replace a file (#2905), driven in-process with the real file window and question.
 * Needs a display; run it with the window-placement agent, so that the windows stay off the main screen.
 */
public class SaveFileChooserTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog) {
					window.dispose(); // ends a modal window that a failed test left open
				}
			}
			if (frame != null) {
				frame.dispose();
			}
		});
	}

	private static <T extends Component> T find(Container in, Class<T> type, Predicate<T> wanted) {
		for (Component c : in.getComponents()) {
			if (type.isInstance(c) && wanted.test(type.cast(c))) {
				return type.cast(c);
			}
			T found = c instanceof Container ? find((Container) c, type, wanted) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return the component of this type in a dialog that shows now, or null */
	private static <T extends Component> T showing(Class<T> type) throws Exception {
		FutureTask<T> look = new FutureTask<T>(() -> {
			for (Window window : Window.getWindows()) {
				T found = window instanceof JDialog && window.isShowing() ? find(window, type, c -> true) : null;
				if (found != null) {
					return found;
				}
			}
			return null;
		});
		SwingUtilities.invokeLater(look);
		return look.get(20, TimeUnit.SECONDS);
	}

	private static <T extends Component> T waitFor(Class<T> type) throws Exception {
		for (int i = 0; i < 200; i++) {
			T found = showing(type);
			if (found != null) {
				return found;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no " + type.getSimpleName() + " appeared");
	}

	/** Presses a button of the question, found by its text. */
	private static void answer(JOptionPane question, String text) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JButton button = find(question, JButton.class, b -> text.equals(b.getText()));
			assertNotNull("no button " + text, button);
			button.doClick();
		});
	}

	private static void choose(JFileChooser chooser, File file) {
		SwingUtilities.invokeLater(() -> { // the question is modal, so do not wait for it here
			chooser.setSelectedFile(file);
			chooser.approveSelection();
		});
	}

	/** Opens the frame with one network window that has this file, and the file window of Save as. */
	private FutureTask<File> saveAs(File own) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			NetworkWindow window = new NetworkWindow(new ProbabilisticNetwork("n"));
			window.setFile(own);
			frame.addWindow(window);
			assertEquals(window, frame.getDesktop().getSelectedFrame());
		});
		FutureTask<File> chosen = new FutureTask<File>(() -> frame.chooseFile("Net (.net)", new String[] { "net" }));
		SwingUtilities.invokeLater(chosen);
		return chosen;
	}

	/** Cancel goes back to the file window, where another name can be chosen; Replace accepts the file. */
	@Test(timeout = 90000)
	public void asksBeforeReplacing() throws Exception {
		File existing = folder.newFile("asia.net");
		FutureTask<File> chosen = saveAs(null);
		JFileChooser chooser = waitFor(JFileChooser.class);

		choose(chooser, existing);
		JOptionPane question = waitFor(JOptionPane.class);
		assertTrue("names the file: " + question.getMessage(), question.getMessage().toString().contains("asia.net"));
		answer(question, (String) question.getOptions()[1]);
		assertEquals("back in the file window", chooser, waitFor(JFileChooser.class));
		assertFalse(chosen.isDone());

		choose(chooser, existing);
		answer(waitFor(JOptionPane.class), (String) question.getOptions()[0]);
		assertEquals(existing, chosen.get(20, TimeUnit.SECONDS));
	}

	/** A new name needs no question. */
	@Test(timeout = 90000)
	public void aNewNameIsNotAsked() throws Exception {
		File free = new File(folder.getRoot(), "new.net");
		FutureTask<File> chosen = saveAs(null);
		choose(waitFor(JFileChooser.class), free);
		assertEquals(free, chosen.get(20, TimeUnit.SECONDS));
	}

	/** Saving a file under its own name needs no question. */
	@Test(timeout = 90000)
	public void theWindowsOwnFileIsNotAsked() throws Exception {
		File own = folder.newFile("mine.net");
		FutureTask<File> chosen = saveAs(own);
		choose(waitFor(JFileChooser.class), own);
		assertEquals(own, chosen.get(20, TimeUnit.SECONDS));
	}

	/** The question in English and Portuguese: its texts, and the name that is written when the format adds an extension. */
	@Test(timeout = 90000)
	public void theQuestionInBothLanguages() throws Exception {
		folder.newFile("model.ubf");
		Object[][] languages = {
				{ new GuiResources(), "Replace file?", "model.ubf already exists. Do you want to replace it?", "Replace", "Cancel" },
				{ new GuiResources_pt(), "Substituir arquivo?", "model.ubf j\u00e1 existe. Deseja substituir?", "Substituir", "Cancelar" } };
		for (Object[] texts : languages) {
			SaveFileChooser[] chooser = new SaveFileChooser[1];
			SwingUtilities.invokeAndWait(() -> chooser[0] = new SaveFileChooser(folder.getRoot(), (ResourceBundle) texts[0],
					f -> Collections.singletonList(new File(f.getPath() + ".ubf"))));
			boolean[] approved = new boolean[1];
			chooser[0].addActionListener(e -> approved[0] = true);
			for (int button : new int[] { 4, 3 }) { // Cancel, then Replace
				choose(chooser[0], new File(folder.getRoot(), "model"));
				JOptionPane question = waitFor(JOptionPane.class);
				assertEquals(texts[1], ((JDialog) SwingUtilities.getWindowAncestor(question)).getTitle());
				assertEquals(texts[2], question.getMessage());
				assertEquals("Cancel is the default", texts[4], question.getInitialValue());
				answer(question, (String) texts[button]);
				SwingUtilities.invokeAndWait(() -> { });
				assertNull(showing(JOptionPane.class));
				assertEquals(button == 3, approved[0]);
			}
		}
	}

	/** Which files are in the way: those a format says it writes, that exist and are not the window's own (#3047). */
	@Test
	public void theFilesInTheWay() throws Exception {
		File plain = folder.newFile("a");
		File net = folder.newFile("a.net");
		File second = folder.newFile("a.owl");
		File x = folder.newFile("x.net");
		File xSecond = folder.newFile("x.owl");
		File models = folder.newFolder("mymodels");
		File section = new File(models, "net1.net");
		assertTrue(section.createNewFile());
		File besideModels = folder.newFile("mymodels.net");
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("a format is still to pick", Collections.emptyList(), UnBBayesFrame.replacedFiles(window(null), plain));
			assertEquals(Collections.singletonList(net), UnBBayesFrame.replacedFiles(window(null), net));
			// a format that takes any name and writes a second file
			BaseIO two = new NetIO() {
				@Override
				public boolean supports(File file, boolean isLoadOnly) {
					return true;
				}

				@Override
				public List<File> getFilesWritten(File output, Graph graph) {
					File file = super.getFilesWritten(output, graph).get(0);
					return Arrays.asList(file, new File(file.getPath().replace(".net", ".owl")));
				}
			};
			assertEquals(Arrays.asList(net, second), UnBBayesFrame.replacedFiles(window(two), plain));
			NetworkWindow own = window(two);
			own.setFile(x);
			assertEquals("its own two files", Collections.emptyList(), UnBBayesFrame.replacedFiles(own, x));
			assertEquals(Arrays.asList(net, second), UnBBayesFrame.replacedFiles(own, net));
			// an older format that adds its extension without saying so
			BaseIO silent = new NetIO() {
				@Override
				public boolean supports(File file, boolean isLoadOnly) {
					return true;
				}

				@Override
				public List<File> getFilesWritten(File output, Graph graph) {
					return Collections.singletonList(output);
				}
			};
			assertEquals(Arrays.asList(plain, net), UnBBayesFrame.replacedFiles(window(silent), plain));
			// a network that .net can't hold goes into the folder in the format's own way. The MSBN plug-in up to 1.2.1 doesn't
			// say which files that writes, and a newer one does
			Graph sections = (Graph) java.lang.reflect.Proxy.newProxyInstance(Graph.class.getClassLoader(),
					new Class<?>[] { Graph.class }, (proxy, method, arguments) -> null);
			BaseIO oldFolders = folderFormat(null);
			assertEquals("mymodels.net is not in its way", Collections.emptyList(),
					UnBBayesFrame.replacedFiles(window(oldFolders, sections), models));
			assertEquals("the section that is there, and nothing beside the folder", Collections.singletonList(section),
					UnBBayesFrame.replacedFiles(window(folderFormat(Arrays.asList(section, new File(models, "net2.net"))), sections), models));
			assertEquals("nor with an extension", Collections.emptyList(), UnBBayesFrame.replacedFiles(window(silent, sections), models));
			// an ordinary network saved onto a folder is written beside it
			assertEquals(Collections.singletonList(besideModels), UnBBayesFrame.replacedFiles(window(oldFolders), models));
		});
		assertTrue(xSecond.isFile());
	}

	/** @param written what the format says it writes, or null for the answer it inherits from NetIO */
	private static BaseIO folderFormat(List<File> written) {
		return new NetIO() {
			@Override
			public boolean supports(File file, boolean isLoadOnly) {
				return true;
			}

			@Override
			public String[] getSupportedFileExtensions(boolean isLoadOnly) {
				return new String[0];
			}

			@Override
			public List<File> getFilesWritten(File output, Graph graph) {
				return written == null ? super.getFilesWritten(output, graph) : written;
			}
		};
	}

	private static NetworkWindow window(BaseIO io) {
		return window(io, new ProbabilisticNetwork("n"));
	}

	private static NetworkWindow window(BaseIO io, Graph saved) {
		return new NetworkWindow(new ProbabilisticNetwork("n")) {
			@Override
			public Graph getPersistingGraph() {
				return saved;
			}

			@Override
			public BaseIO getIO() {
				return io == null ? super.getIO() : io;
			}
		};
	}

	/** What saves a picture: each of the ways that the menus have. */
	private interface Pictures {
		void save(NetworkController controller) throws Exception;
	}

	private NetworkController asia() throws Exception {
		ProbabilisticNetwork network = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		NetworkController[] controller = new NetworkController[1];
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			NetworkWindow window = new NetworkWindow(network);
			frame.addWindow(window);
			controller[0] = window.getController();
		});
		return controller[0];
	}

	/** Waits for a message other than this one, and closes it. @return its text */
	private static String nextMessage(JOptionPane before) throws Exception {
		for (int i = 0; i < 200; i++) {
			JOptionPane found = showing(JOptionPane.class);
			if (found != null && found != before) {
				SwingUtilities.invokeAndWait(() -> SwingUtilities.getWindowAncestor(found).dispose());
				return found.getMessage().toString();
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no message appeared");
	}

	/** A picture asks too, and names the file that is written: a name without an ending gets one (#4581). */
	@Test(timeout = 180000)
	public void aPictureAsksBeforeReplacing() throws Exception {
		NetworkController controller = asia();
		JPanel cards = new JPanel();
		cards.setSize(40, 30);
		Pictures[] ways = { NetworkController::saveNetImage, each -> each.saveNetImage(cards),
				each -> each.saveTableImage(each.getSingleEntityNetwork().getNode("D")) };
		File folderBefore = FileHistoryController.getInstance().getCurrentDirectory();
		try {
			for (Pictures way : ways) {
				File in = folder.newFolder(), there = new File(in, "asia.png");
				byte[] old = { 1, 2, 3 };
				Files.write(there.toPath(), old);
				FutureTask<Void> saved = new FutureTask<Void>(() -> {
					way.save(controller);
					return null;
				});
				SwingUtilities.invokeLater(saved);
				JFileChooser chooser = waitFor(JFileChooser.class);

				choose(chooser, new File(in, "asia"));
				JOptionPane question = waitFor(JOptionPane.class);
				assertTrue("names the file: " + question.getMessage(), question.getMessage().toString().startsWith("asia.png "));
				answer(question, (String) question.getOptions()[1]);
				assertEquals("back in the file window", chooser, waitFor(JFileChooser.class));
				assertFalse(saved.isDone());
				assertArrayEquals("Cancel leaves it", old, Files.readAllBytes(there.toPath()));

				File odd = new File(in, "asia.xpng"); // a picture is written to it too
				assertTrue(odd.createNewFile());
				choose(chooser, odd);
				question = waitFor(JOptionPane.class);
				answer(question, (String) question.getOptions()[1]);
				assertTrue(odd.delete());

				choose(chooser, there);
				question = waitFor(JOptionPane.class);
				answer(question, (String) question.getOptions()[0]);
				nextMessage(question); // File saved.
				saved.get(20, TimeUnit.SECONDS);
				assertNotNull("Replace writes it", ImageIO.read(there));
				assertArrayEquals(new String[] { "asia.png" }, in.list());
			}
		} finally {
			FileHistoryController.getInstance().setCurrentDirectory(folderBefore);
		}
	}

	/** Without a file in the way there is no question; nor for an ending that isn't a picture's, because nothing is written. */
	@Test(timeout = 90000)
	public void aPictureWithANewNameIsNotAsked() throws Exception {
		NetworkController controller = asia();
		File notes = folder.newFile("notes.txt");
		File folderBefore = FileHistoryController.getInstance().getCurrentDirectory();
		try {
			ResourceBundle words = unbbayes.util.ResourceController.newInstance()
					.getBundle(unbbayes.controller.resources.ControllerResources.class.getName());
			for (String name : new String[] { "notes.txt", "notes" }) {
				SwingUtilities.invokeLater(controller::saveNetImage);
				choose(waitFor(JFileChooser.class), new File(folder.getRoot(), name));
				assertEquals(words.getString(name.equals("notes") ? "saveSucess" : "wrongImageFormat"), nextMessage(null));
				SwingUtilities.invokeAndWait(() -> { });
			}
			assertEquals(0, notes.length());
			assertNotNull(ImageIO.read(new File(folder.getRoot(), "notes.png")));
		} finally {
			FileHistoryController.getInstance().setCurrentDirectory(folderBefore);
		}
	}

	/** Several files are named in one question. */
	@Test(timeout = 90000)
	public void twoFilesInOneQuestion() throws Exception {
		List<File> files = Arrays.asList(new File("X.ubf"), new File("X.owl"));
		Object[][] languages = {
				{ new GuiResources(), "These files already exist:\nX.ubf\nX.owl\nDo you want to replace them?", false },
				{ new GuiResources_pt(), "Estes arquivos j\u00e1 existem:\nX.ubf\nX.owl\nDeseja substitu\u00ed-los?", true } };
		for (Object[] language : languages) {
			FutureTask<Boolean> asked = new FutureTask<Boolean>(
					() -> SaveFileChooser.confirmsReplacing(null, (ResourceBundle) language[0], files));
			SwingUtilities.invokeLater(asked);
			JOptionPane question = waitFor(JOptionPane.class);
			assertEquals(language[1], question.getMessage());
			boolean replace = (Boolean) language[2];
			answer(question, (String) question.getOptions()[replace ? 0 : 1]);
			assertEquals(replace, asked.get(10, TimeUnit.SECONDS));
		}
	}
}
