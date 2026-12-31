package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;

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
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.gui.OpenAs;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Saving a PR-OWL 2 model through the main window with the list <i>Format</i> (#2223), with MEBN's own format and the
 * text-mode PR-OWL 2 one. It needs a display.
 */
public class SaveAsFormatWindowTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The dialogs that came up during the last save. */
	private final List<String> dialogs = new ArrayList<String>();

	@Test
	public void saveKeepsTheChosenFormatOfAPrOwl2Model() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final File file = model();
		final BaseIO prowl2 = UbfIO2Simple.getInstance();
		final BaseIO mebn = UbfIO.getInstance();
		save(prowl2, prowl2.load(file), file, mebn, prowl2);
	}

	/** The other way round: a model of MEBN's own format, saved as PR-OWL 2. */
	@Test
	public void saveKeepsTheChosenFormatOfAMebnModel() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final File file = model();
		final BaseIO prowl2 = UbfIO2Simple.getInstance();
		final BaseIO mebn = UbfIO.getInstance();
		mebn.save(file, prowl2.load(file));
		save(mebn, mebn.load(file), file, prowl2, mebn);
	}

	/** @return a copy of a PR-OWL 2 model that both formats can save */
	private File model() throws IOException {
		for (String name : new String[] { "childAndParentExample.ubf", "childAndParentExample.owl" }) {
			Files.copy(new File("src/test/resources", name).toPath(), new File(folder.getRoot(), name).toPath());
		}
		return new File(folder.getRoot(), "childAndParentExample.ubf");
	}

	/** @return whether the ontology beside the file is a PR-OWL 2 one */
	private static boolean isPrOwl2(File file) throws IOException {
		File ontology = new File(file.getPath().replaceAll("ubf$", "owl"));
		return new String(Files.readAllBytes(ontology.toPath()), StandardCharsets.UTF_8).contains("pr-owl2");
	}

	/**
	 * Opens the model in the format that read it, and saves it in each of the two given formats: first with Save as and
	 * the list, then with a plain Save.
	 */
	private void save(BaseIO readBy, Graph model, File file, BaseIO first, BaseIO second) throws Exception {
		final FileExtensionIODelegator io = new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>(Arrays.asList(UbfIO2Simple.getInstance(), UbfIO.getInstance())));
			}
		};
		io.savedBy(file, readBy); // as it was opened
		// the program's look: the Mac's own has another save window
		SwingUtilities.invokeAndWait(FlatLightLaf::setup);
		final UnBBayesFrame[] frame = new UnBBayesFrame[1];
		final Module[] window = new Module[1];
		SwingUtilities.invokeAndWait(() -> {
			frame[0] = new MainController().getScreen();
			window[0] = new Module(io, model);
			window[0].setFile(file);
			// the save window takes its formats from the selected tab
			frame[0].addWindow((UnBBayesModule) window[0]);
			window[0].setVisible(true);
			try {
				window[0].setSelected(true);
			} catch (PropertyVetoException e) {
				throw new AssertionError(e);
			}
		});
		try {
			for (BaseIO format : new BaseIO[] { first, second }) {
				assertEquals(null, saveModule(frame[0], window[0], true, file, format));
				// MEBN's own format also says that it replaces a PR-OWL 2 ontology. That question stands for "replace?" too
				boolean replacesOntology = readBy instanceof UbfIO2Simple && !(format instanceof UbfIO2Simple);
				assertEquals("one question about the model's own files",
						Arrays.asList("window", replacesOntology ? "save over" : "replace"), dialogs);
				assertEquals(format.getClass(), io.getPresentFormat(file).getClass());
				long written = file.lastModified();
				file.setLastModified(written - 10000);
				assertEquals(format instanceof UbfIO2Simple, isPrOwl2(file));

				assertEquals(null, saveModule(frame[0], window[0], false, file, format));
				assertEquals("a plain Save asks nothing", Arrays.asList(), dialogs);
				assertEquals("still in the chosen format", format.getClass(), io.getPresentFormat(file).getClass());
				org.junit.Assert.assertTrue("it was written", file.lastModified() > written - 10000);
				assertEquals("the ontology of the chosen format", format instanceof UbfIO2Simple, isPrOwl2(file));
			}
		} finally {
			SwingUtilities.invokeAndWait(frame[0]::dispose);
		}
	}

	/** Calls what Save and Save as call, answering the dialogs as a user would. */
	private String saveModule(UnBBayesFrame frame, UnBBayesModule window, boolean saveAs, File file, BaseIO format)
			throws Exception {
		final Method method = UnBBayesFrame.class.getDeclaredMethod("saveModule", UnBBayesModule.class, boolean.class,
				boolean.class);
		method.setAccessible(true);
		final String[] problem = new String[1];
		final List<Window> answered = new ArrayList<Window>();
		final long limit = System.currentTimeMillis() + 30000;
		final Timer user = new Timer(100, event -> {
			if (System.currentTimeMillis() > limit) {
				closeAll(); // fails the test instead of waiting forever (#5119)
			} else {
				answer(answered, file, OpenAs.displayName(format));
			}
		});
		dialogs.clear();
		SwingUtilities.invokeAndWait(() -> {
			user.start();
			try {
				problem[0] = (String) method.invoke(frame, window, saveAs, false);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			} finally {
				user.stop();
			}
		});
		return problem[0];
	}

	/** Closes every dialog that is still open and notes its title. */
	private void closeAll() {
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()) {
				dialogs.add("still open after the time limit: " + ((JDialog) window).getTitle());
				window.dispose();
			}
		}
	}

	private void answer(List<Window> answered, File file, String format) {
		for (Window dialog : Window.getWindows()) {
			if (!(dialog instanceof JDialog) || !dialog.isShowing() || answered.contains(dialog)) {
				continue;
			}
			JFileChooser chooser = find(dialog, JFileChooser.class, null);
			JOptionPane pane = find(dialog, JOptionPane.class, null);
			answered.add(dialog);
			if (chooser != null && find(chooser, JRadioButton.class, format) == null) {
				dialogs.add("window without " + format);
				dialog.dispose(); // fails the test instead of leaving the window open
			} else if (chooser != null) {
				dialogs.add("window");
				find(chooser, JRadioButton.class, format).doClick(0);
				chooser.setSelectedFile(file);
				SwingUtilities.invokeLater(chooser::approveSelection);
			} else if (pane == null || pane.getOptions() == null) {
				dialogs.add("an unexpected dialog: " + (pane == null ? dialog : pane.getMessage()));
				dialog.dispose(); // fails the test instead of leaving it open
			} else {
				System.out.println("ASKED " + pane.getMessage());dialogs.add(pane.getOptions().length == 3 ? "save over" : "replace");
				pane.setValue(pane.getOptions()[pane.getOptions().length == 3 ? 1 : 0]); // Replace, or Save over it
			}
		}
	}

	private static <T extends Component> T find(Container where, Class<T> kind, String text) {
		for (Component part : where.getComponents()) {
			if (kind.isInstance(part) && (text == null || text.equals(((JRadioButton) part).getText()))) {
				return kind.cast(part);
			}
			if (part instanceof Container) {
				T found = find((Container) part, kind, text);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** A window with a model and the formats that a MEBN window would offer. */
	private static final class Module extends UnBBayesModule {
		private final transient BaseIO io;
		private final transient Graph model;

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
		public String getModuleName() {
			return "test";
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return this;
		}
	}
}
