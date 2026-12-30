package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import tuffy.parse.CommandOptions;
import unbbayes.util.ApplicationDirectory;

/**
 * The Parameters tab reads its file from the installed plug-in's folder, wherever UnBBayes was started (#509), and the
 * window opens again with the values that Apply and Save wrote (#3096). The tests run in the module's folder, which has
 * a {@code plugins} folder of its own; what the window reads must come from UnBBayes' home instead.
 */
public class ParametersTabTest {

	private static final String LINES = "// a comment\n-maxTries;options.maxTries;Tries; or so;Integer;7\n"
			+ "-cw;cwaPreds;Closed;String;\n-learnwt;a;Learn;Boolean;false\n";

	@Rule
	public TemporaryFolder home = new TemporaryFolder();

	private String savedHome;
	private File file;
	private final List<String> messages = new ArrayList<String>();

	@Before
	public void installThePlugin() throws Exception {
		savedHome = System.getProperty(ApplicationDirectory.HOME_PROPERTY);
		System.setProperty(ApplicationDirectory.HOME_PROPERTY, home.getRoot().getAbsolutePath());
		File folder = home.newFolder("plugins", "unbbayes.prs.mln-9.9.9");
		assertTrue(new File(folder, DatabaseConfiguration.CONFIGURATION_FILE_NAME).createNewFile());
		file = new File(folder, "parameters.txt");
		write(LINES.replace("Tries; or so", "Tries"));
	}

	@After
	public void putTheHomeBack() {
		if (savedHome == null) {
			System.clearProperty(ApplicationDirectory.HOME_PROPERTY);
		} else {
			System.setProperty(ApplicationDirectory.HOME_PROPERTY, savedHome);
		}
	}

	private void write(String text) throws Exception {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	/** The panel, as Tools > MLN and File > Open make it. */
	private Janela window() {
		final List<String> shown = messages;
		return new Janela() {
			@Override
			void showError(String message, String title) {
				shown.add(message);
			}
		};
	}

	private static Object get(Janela window, String name) throws Exception {
		Field field = Janela.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(window);
	}

	private static String text(Janela window, String label) {
		return ((JTextField) window.parameterGuiMap.get(label)).getText();
	}

	@Test
	public void readsTheInstalledPluginsFile() {
		Janela window = window();
		assertEquals(Arrays.asList("-cw", "-learnwt", "-maxTries"), sorted(window));
		assertEquals("7", text(window, "-maxTries"));
		assertEquals(messages.toString(), 0, messages.size());
	}

	private static List<String> sorted(Janela window) {
		List<String> labels = new ArrayList<String>(window.parameterGuiMap.keySet());
		Collections.sort(labels);
		return labels;
	}

	/** Without the file, making the panel says nothing (File > Open does only that); showing it says so, once. */
	@Test
	public void aMissingFileIsSaidWhenTheWindowIsShown() throws Exception {
		assertTrue(file.delete());
		Janela window = window();
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(messages.toString(), 0, messages.size());
		window.addNotify();
		window.addNotify();
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains("parameters.txt"));
		((AbstractButton) get(window, "paramApplyButton")).doClick(); // nowhere to write
		assertEquals(2, messages.size());
	}

	/** What File > Open does with each installed module: it makes the window and asks for its file types, no more. */
	@Test
	public void fileOpenSaysNothingAboutAMissingFile() throws Exception {
		assertTrue(file.delete());
		MlnModule module = new MlnModule();
		module.getIO();
		assertTrue("the message waits until the window is shown", get(module.getJanela(), "parametersProblem") != null);
	}

	/** Apply and Save write what the next window reads; before, it didn't open. */
	@Test
	public void theNextWindowHasTheSavedValues() throws Exception {
		int value = 40;
		for (String button : new String[] {"paramApplyButton", "paramSaveButton"}) {
			Janela window = window();
			value++;
			((JTextField) window.parameterGuiMap.get("-maxTries")).setText(String.valueOf(value));
			((JTextField) window.parameterGuiMap.get("-cw")).setText("a;b");
			((JCheckBox) window.parameterGuiMap.get("-learnwt")).setSelected(true);
			AbstractButton click = (AbstractButton) get(window, button);
			click.setEnabled(true);
			click.doClick();

			Janela next = window();
			assertEquals(button, String.valueOf(value), text(next, "-maxTries"));
			assertEquals(button, "a;b", text(next, "-cw"));
			assertTrue(button, ((JCheckBox) next.parameterGuiMap.get("-learnwt")).isSelected());
			assertEquals("Tries", next.parameterMap.get("-maxTries").getDescription());
			// both also set the values for this window's Infer (#4411)
			CommandOptions options = (CommandOptions) get(window, "options");
			assertEquals(button, value, options.maxTries);
			assertEquals(button, "a;b", options.cwaPreds);
		}
		assertEquals(messages.toString(), 0, messages.size());
	}

	/** An empty field gives Tuffy nothing: with an empty text it looked for a predicate without a name in every run (#3096). */
	@Test
	public void saveWithAnEmptyFieldGivesNothing() throws Exception {
		for (String empty : new String[] {"", "  "}) {
			Janela window = window();
			CommandOptions options = (CommandOptions) get(window, "options");
			options.cwaPreds = "Smokes";
			((JTextField) window.parameterGuiMap.get("-cw")).setText(empty);
			AbstractButton save = (AbstractButton) get(window, "paramSaveButton");
			save.setEnabled(true);
			save.doClick();
			assertEquals(null, options.cwaPreds);
		}
		assertEquals(messages.toString(), 0, messages.size());
	}

	/**
	 * Infer takes what the tab shows, also when nothing was clicked in the tab, as after a restart (#4411). The second
	 * field has a wrong value, so Infer stops there and needs no database.
	 */
	@Test
	public void inferTakesTheValuesOfTheTab() throws Exception {
		write("-mcsatSamples;a;Samples;Integer;3000\n-maxTries;options.maxTries;Tries;Integer;many\n");
		Janela window = window();
		AbstractButton infer = (AbstractButton) get(window, "inferButton");
		infer.setEnabled(true);
		infer.doClick();
		assertEquals(3000, ((CommandOptions) get(window, "options")).mcsatSamples);
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains("-maxTries"));
	}

	/** An older file still has the three fields that did nothing: it loads, shows none, and they stay without effect (#4572). */
	@Test
	public void anOlderFileWithTheRemovedFieldsLoads() throws Exception {
		write("-ActivateAll;activateAll;Mark all.;Boolean;true\n"
				+ "Qualquer;qualquer;Closed.;Boolean;true\n-maxFlips;options.maxFlips;Flips.;Float;100\n-maxTries;options.maxTries;Tries;Integer;7\n");
		Janela window = window();
		assertEquals(Arrays.asList("-maxTries"), sorted(window));
		AbstractButton save = (AbstractButton) get(window, "paramSaveButton");
		save.setEnabled(true);
		save.doClick();
		CommandOptions options = (CommandOptions) get(window, "options");
		assertEquals(7, options.maxTries);
		assertEquals(new CommandOptions().maxFlips, options.maxFlips);
		assertEquals(new CommandOptions().activateAllAtoms, options.activateAllAtoms);
		assertEquals(Arrays.asList("-maxTries"), sorted(window()));
		assertEquals(messages.toString(), 0, messages.size());
	}

	/** What the file that ships gives Tuffy. */
	@Test
	public void theShippedFile() throws Exception {
		File shipped = new File("plugins/unbbayes.prs.mln", ParametersFile.NAME);
		String text = new String(Files.readAllBytes(shipped.toPath()), StandardCharsets.UTF_8);
		assertTrue(text, !text.contains("-maxFlips") && !text.contains("-ActivateAll")
				&& !text.contains("Qualquer"));
		CommandOptions options = new CommandOptions();
		assertEquals(Collections.emptyList(), ParametersFile.apply(ParametersFile.read(shipped), options));
		assertEquals(new CommandOptions().maxFlips, options.maxFlips);
		assertEquals(100, options.maxTries);
		// more samples than Tuffy's 20, which give multiples of 5 % (#4572)
		assertEquals(1000, options.mcsatSamples);
		assertEquals(null, options.cwaPreds);
	}

	/** A value that isn't a number is a message, and nothing is written. Empty gives Tuffy its own value. */
	@Test
	public void aValueThatIsNotANumberIsSaid() throws Exception {
		Janela window = window();
		JTextField tries = (JTextField) window.parameterGuiMap.get("-maxTries");
		tries.setText("many");
		AbstractButton save = (AbstractButton) get(window, "paramSaveButton");
		save.setEnabled(true);
		save.doClick();
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains("-maxTries"));
		assertEquals("7", text(window(), "-maxTries"));

		tries.setText("");
		save.doClick();
		assertEquals(messages.toString(), 1, messages.size());
		assertEquals(new CommandOptions().maxTries, ((CommandOptions) get(window, "options")).maxTries);
	}

	/**
	 * When no line can be read, as after versions up to 1.0.8 saved the file, the window says so and names the ZIP, and
	 * Apply and Save leave the file as it is; before, the tab was empty without a word, and Apply emptied the file (#3096).
	 */
	@Test
	public void aFileWithNoReadableLineIsSaidAndKept() throws Exception {
		String damaged = "-maxTries = 7\n-cw = \n";
		write(damaged);
		Janela window = window();
		window.addNotify();
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains(file.getPath()));
		assertTrue(messages.get(0), messages.get(0).contains("ZIP"));
		for (String button : new String[] {"paramApplyButton", "paramSaveButton"}) {
			AbstractButton click = (AbstractButton) get(window, button);
			click.setEnabled(true);
			click.doClick();
			assertEquals(button, damaged, new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
		}
		assertEquals(messages.toString(), 3, messages.size());
	}

	/** The evidence's and the query's Save buttons did nothing, so they are gone: the program's and the tab's stay. */
	@Test
	public void everySaveButtonDoesSomething() {
		List<AbstractButton> saves = new ArrayList<AbstractButton>();
		findButtons(window(), Texts.get("save"), saves);
		assertEquals(2, saves.size());
		for (AbstractButton save : saves) {
			assertTrue(save.getActionListeners().length > 0);
		}
	}

	private static void findButtons(Container container, String text, List<AbstractButton> found) {
		for (Component child : container.getComponents()) {
			if (child instanceof AbstractButton && text.equals(((AbstractButton) child).getText())) {
				found.add((AbstractButton) child);
			} else if (child instanceof Container) {
				findButtons((Container) child, text, found);
			}
		}
	}

	/** A file that an older version damaged no longer stops the window; what can be read is there. */
	@Test
	public void aDamagedFileDoesNotStopTheWindow() throws Exception {
		write("-cw = \n/\n\n-x;y;z;NoType;1\n-maxTries;options.maxTries;Tries;Integer;7\n");
		assertEquals(Arrays.asList("-maxTries"), sorted(window()));
	}
}
