package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.formdev.flatlaf.FlatLightLaf;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * <i>Save as</i> of a PR-OWL 2 model from a MEBN window, whose formats are wrapped by {@link ModelFormats} (#2223). It
 * needs a display.
 */
public class ModelFormatsSaveAsTest {

	private static final String PROWL2 = "unbbayes.prs.mebn.ontology.prowl2.textmode";
	private static final File MODULE = new File("../" + PROWL2);

	/** What the list calls MEBN's own format, as its plug-in names it. */
	private static final String MEBNS_OWN = "UnBBayes File";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private MEBNEditorWindow window;
	private File file;
	private final LinkedList<Object> answers = new LinkedList<Object>();
	private final List<String> dialogs = new ArrayList<String>();

	@Before
	public void openAPrOwl2Model() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		// the program's look: the Mac's own has another save window
		SwingUtilities.invokeAndWait(FlatLightLaf::setup);
		// the main window first: it wants the application's own plug-ins
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
		File plugins = folder.newFolder("plugins");
		copy(new File("../../plugins/unbbayes.core/plugin.xml"), new File(plugins, "core"));
		copy(new File("../unbbayes.prs.mebn/plugins/unbbayes.prs.mebn/plugin.xml"), new File(plugins, "mebn"));
		copy(new File(MODULE, "plugins/unbbayes.io.mebn.UbfIO/plugin.xml"), new File(plugins, "ubf"));
		copy(new File(MODULE, "plugins/" + PROWL2 + "/plugin.xml"), new File(plugins, "prowl2"));
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(new File(folder.getRoot(), "none"));
		for (String ending : new String[] { "ubf", "owl" }) {
			Files.copy(new File(MODULE, "src/test/resources/VehicleIdentificationTBox/VehicleIdentificationTBox." + ending).toPath(),
					new File(folder.getRoot(), "VehicleIdentificationTBox." + ending).toPath());
		}
		holder.publishPlugins();
		file = new File(folder.getRoot(), "VehicleIdentificationTBox.ubf");
		SwingUtilities.invokeAndWait(() -> {
			try {
				window = (MEBNEditorWindow) new MEBNEditorWindow(new MultiEntityBayesianNetwork("Model"), holder).openFile(file);
				frame.addWindow(window);
				window.setVisible(true);
				window.setSelected(true);
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			SwingUtilities.invokeAndWait(() -> {
				if (window != null) {
					window.dispose();
				}
				frame.dispose();
			});
		}
	}

	@Test
	public void mebnsOwnFormatAsksBeforeItReplacesTheOntology() throws Exception {
		byte[] read = Files.readAllBytes(file.toPath());
		answers.addAll(Arrays.asList(MEBNS_OWN, file, "Cancel"));

		save();

		assertTrue(dialogs.toString(), dialogs.get(dialogs.size() - 1).contains("replaces this model's PR-OWL 2 ontology"));
		assertTrue("nothing was written", Arrays.equals(read, Files.readAllBytes(file.toPath())));
	}

	@Test
	public void afterARefusalSaveAsStartsOnTheFormatThatKeeps() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode speed = ((MultiEntityBayesianNetwork) window.getPersistingGraph()).getDomainResidentNode("Speed");
			speed.removeAllPossibleValues();
			speed.setNumber(new NodeNumber(NumericType.REAL));
		});
		// Save as in the model's own format is refused; Save as… there; the second file window is closed
		answers.addAll(Arrays.asList(file, "Save as", null));

		save();

		assertEquals(dialogs.toString(), MEBNS_OWN, dialogs.get(dialogs.size() - 1));
	}

	/** After a refused save, a plain Save lists the formats; the one that is picked there asks too. */
	@Test
	public void afterARefusalAPlainSaveAsksAboutThePickedFormat() throws Exception {
		byte[] read = Files.readAllBytes(file.toPath());
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode speed = ((MultiEntityBayesianNetwork) window.getPersistingGraph()).getDomainResidentNode("Speed");
			speed.removeAllPossibleValues();
			speed.setNumber(new NodeNumber(NumericType.REAL));
		});
		save(false, false);
		dialogs.clear();
		answers.addAll(Arrays.asList(MEBNS_OWN, "Cancel"));

		save(false, false);

		assertTrue(dialogs.toString(), dialogs.get(dialogs.size() - 1).contains("replaces this model's PR-OWL 2 ontology"));
		assertTrue("nothing was written", Arrays.equals(read, Files.readAllBytes(file.toPath())));
	}

	/** The classic editor's window that is opened after a refused save knows the model's format, to ask by it. */
	@Test
	public void theClassicEditorsWindowKnowsTheFormatAfterARefusal() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode speed = ((MultiEntityBayesianNetwork) window.getPersistingGraph()).getDomainResidentNode("Speed");
			speed.removeAllPossibleValues();
			speed.setNumber(new NodeNumber(NumericType.REAL));
		});
		save(false, false);

		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow classic = window.classicWindow();
			try {
				BaseIO known = ((FileExtensionIODelegator) classic.getIO()).getPresentFormat(file);
				assertNotNull(known);
				assertEquals(((FileExtensionIODelegator) window.getIO()).getPresentFormat(file).getFormatClass(),
						known.getFormatClass());
			} finally {
				classic.dispose();
			}
		});
	}

	/** Save as, and what the window says after it. */
	private void save() throws Exception {
		save(true, true);
	}

	private void save(boolean saveAs, boolean tells) throws Exception {
		Method write = UnBBayesFrame.class.getDeclaredMethod("saveModule", UnBBayesModule.class, boolean.class,
				boolean.class);
		Method tell = UnBBayesFrame.class.getDeclaredMethod("showSaveResult", UnBBayesModule.class, String.class,
				boolean.class);
		write.setAccessible(true);
		tell.setAccessible(true);
		List<Window> answered = new ArrayList<Window>();
		SwingUtilities.invokeAndWait(() -> {
			long limit = System.currentTimeMillis() + 30000;
			Timer user = new Timer(100, event -> {
				if (System.currentTimeMillis() > limit) {
					closeAll(); // fails the test instead of waiting forever (#5119)
				} else {
					answer(answered);
				}
			});
			user.start();
			try {
				String problem = (String) write.invoke(frame, window, saveAs, false);
				if (tells && problem != null && !problem.isEmpty()) {
					tell.invoke(frame, window, problem, false);
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			} finally {
				user.stop();
			}
		});
	}

	/** Closes every dialog that is still open and notes its title. */
	private void closeAll() {
		for (Window open : Window.getWindows()) {
			if (open instanceof JDialog && open.isShowing()) {
				dialogs.add("still open after the time limit: " + ((JDialog) open).getTitle());
				open.dispose();
			}
		}
	}

	/** A file window takes a format's name and then a file, or null to close it; a question takes its button. */
	private void answer(List<Window> answered) {
		for (Window dialog : Window.getWindows()) {
			if (!(dialog instanceof JDialog) || !dialog.isShowing() || answered.contains(dialog)) {
				continue;
			}
			answered.add(dialog);
			JFileChooser chooser = find((Container) dialog, JFileChooser.class);
			JOptionPane pane = find((Container) dialog, JOptionPane.class);
			if (chooser != null) {
				Object next = answers.isEmpty() ? null : answers.removeFirst();
				if (next instanceof String) {
					JRadioButton choice = radio(chooser, (String) next);
					if (choice == null) {
						dialogs.add("no " + next + " among " + texts(chooser));
						chooser.cancelSelection(); // fails the test instead of leaving the window open
						return;
					}
					choice.doClick(0);
					next = answers.removeFirst();
				}
				dialogs.add(selected(chooser));
				if (next == null) {
					chooser.cancelSelection();
				} else {
					chooser.setSelectedFile((File) next);
					SwingUtilities.invokeLater(chooser::approveSelection);
				}
				return;
			}
			if (pane != null && pane.getSelectionValues() != null) { // the list of formats of a plain Save
				dialogs.add("list");
				pane.setInputValue(answers.removeFirst());
				pane.setValue(JOptionPane.OK_OPTION);
				return;
			}
			dialogs.add(String.valueOf(pane == null ? dialog : pane.getMessage()));
			if (pane != null && pane.getOptions() != null) {
				Object wanted = answers.peek();
				for (Object option : pane.getOptions()) {
					if (wanted instanceof String && String.valueOf(option).startsWith((String) wanted)) {
						answers.removeFirst();
						pane.setValue(option);
						return;
					}
				}
				pane.setValue(pane.getOptions()[0]); // the file window's Replace?
				return;
			}
			dialog.dispose();
		}
	}

	private static List<String> texts(Container where) {
		List<String> texts = new ArrayList<String>();
		for (Component part : where.getComponents()) {
			if (part instanceof JRadioButton) {
				texts.add(((JRadioButton) part).getText());
			} else if (part instanceof Container) {
				texts.addAll(texts((Container) part));
			}
		}
		return texts;
	}

	private static String selected(Container where) {
		for (Component part : where.getComponents()) {
			if (part instanceof JRadioButton && ((JRadioButton) part).isSelected()) {
				return ((JRadioButton) part).getText();
			}
			if (part instanceof Container) {
				String found = selected((Container) part);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static JRadioButton radio(Container where, String text) {
		for (Component part : where.getComponents()) {
			if (part instanceof JRadioButton && text.equals(((JRadioButton) part).getText())) {
				return (JRadioButton) part;
			}
			if (part instanceof Container) {
				JRadioButton found = radio((Container) part, text);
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

	private static void copy(File plugin, File where) throws Exception {
		assertTrue(where.mkdir());
		Files.copy(plugin.toPath(), new File(where, "plugin.xml").toPath());
	}
}
