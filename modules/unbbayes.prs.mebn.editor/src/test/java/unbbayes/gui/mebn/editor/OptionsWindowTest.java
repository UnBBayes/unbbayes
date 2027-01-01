package unbbayes.gui.mebn.editor;

import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;
import org.junit.After;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.OptionsDialog;
import unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder;
import unbbayes.gui.mebn.extension.ssbn.ISSBNOptionPanelBuilder;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.IKnowledgeBaseBuilder;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/** The MEBN options (#2884): what they list, what OK and Cancel do, and that no option of the classic dialog is missing. */
public class OptionsWindowTest {

	private static final String ID = "test.options.plugin", BROKEN = "test.broken";
	/** The id that the Bayes-Ball Algorithm had in the options, until #4305. */
	private static final String BAYES_BALL = "unbbayes.prs.mebn.BayesBall";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MEBNEditor editor;
	private OptionsWindow options;

	// ---- the test plug-in, with the interfaces that released plug-ins use ----

	/** An algorithm with one setting. */
	public static class Sampler extends LaskeySSBNGenerator {
		int samples = 100;

		public Sampler() {
			super(new LaskeyAlgorithmParameters());
		}
	}

	/** Makes the algorithm, and keeps the name it gets. */
	public static class SamplerBuilder implements ISSBNGeneratorBuilder {
		private String name;

		@Override
		public ISSBNGenerator buildSSBNGenerator() throws InstantiationException {
			return new Sampler();
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public void setName(String name) {
			this.name = name;
		}
	}

	/** Can't make its algorithm. */
	public static class BrokenBuilder extends SamplerBuilder {
		@Override
		public ISSBNGenerator buildSSBNGenerator() throws InstantiationException {
			throw new InstantiationException("broken on purpose");
		}
	}

	/** One field; a text that isn't a number is refused, as Noisy-MAX does. */
	public static class SamplerPanel implements ISSBNOptionPanelBuilder {
		private final JTextField field = new JTextField("100");
		private Sampler sampler;

		@Override
		public JComponent getPanel() {
			field.setName("samples");
			return field;
		}

		@Override
		public void commitChanges() {
			sampler.samples = Integer.parseInt(field.getText());
		}

		@Override
		public void discardChanges() {
			field.setText(String.valueOf(sampler.samples));
		}

		@Override
		public void setSSBNGenerator(ISSBNGenerator generator) {
			sampler = (Sampler) generator;
		}

		@Override
		public ISSBNGenerator getSSBNGenerator() {
			return sampler;
		}
	}

	/** Another type of knowledge base than the default one. */
	public static class Base extends PowerLoomKB {
		private static boolean fails;

		public Base() {
			super(9);
		}

		@Override
		public void clearKnowledgeBase() {
			if (fails) {
				throw new IllegalStateException("broken on purpose");
			}
			super.clearKnowledgeBase();
		}
	}

	/** Makes {@link Base}. */
	public static class BaseBuilder implements IKnowledgeBaseBuilder {
		private String name;

		@Override
		public KnowledgeBase buildKB() throws InstantiationException {
			return new Base();
		}

		@Override
		public KnowledgeBase buildKB(MultiEntityBayesianNetwork mebn, IMEBNMediator mediator) throws InstantiationException {
			assertSame(mebn, mediator.getMultiEntityBayesianNetwork());
			return new Base();
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public void setName(String name) {
			this.name = name;
		}
	}

	/** The settings of a knowledge base. */
	public static class BasePanel implements IKBOptionPanelBuilder {
		private KnowledgeBase base;

		@Override
		public JComponent getPanel() {
			return new JLabel("settings of a base");
		}

		@Override
		public void commitChanges() {
			// nothing to keep
		}

		@Override
		public void discardChanges() {
			// nothing to put back
		}

		@Override
		public void setKB(KnowledgeBase kb) {
			base = kb;
		}

		@Override
		public KnowledgeBase getKB() {
			return base;
		}
	}

	// ---- helpers ----

	private static String extension(String point, String id, Class<?> code, String name, Class<?> panel) {
		return "<extension plugin-id=\"unbbayes.prs.mebn\" point-id=\"" + point + "\" id=\"" + id + "\"><parameter id=\"class\" value=\""
				+ code.getName() + "\"/><parameter id=\"name\" value=\"" + name + "\"/>"
				+ (panel == null ? "" : "<parameter id=\"optionPanel\" value=\"" + panel.getName() + "\"/>") + "</extension>";
	}

	private void plugin(String id, String inside) throws Exception {
		File place = new File(folder.getRoot(), "plugins/" + id);
		assertTrue(place.mkdirs());
		Files.write(new File(place, "plugin.xml").toPath(), ("<?xml version=\"1.0\" ?>\n<!DOCTYPE plugin PUBLIC "
				+ "\"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n<plugin id=\"" + id
				+ "\" version=\"1.0.0\"><requires><import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\" match=\"compatible\"/><import plugin-id=\"unbbayes.prs.mebn\"/></requires>" + inside + "</plugin>")
				.getBytes(StandardCharsets.UTF_8));
	}

	/** An algorithm with settings, a knowledge base without any, and an algorithm that fails. */
	private void plugins() throws Exception {
		plugin(ID, extension("SSBN", "sampler", SamplerBuilder.class, "A sampler", SamplerPanel.class)
				+ extension("KnowledgeBase", "base", BaseBuilder.class, "Test base", null));
		plugin(BROKEN, extension("SSBN", "broken", BrokenBuilder.class, "Broken", null));
	}

	private interface Step {
		void run() throws Exception;
	}

	/** Runs a step on the interface thread, and then what it left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** Makes the options for Star Trek, without showing them. */
	private void open(Locale locale) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(new File("plugins").getAbsolutePath());
		holder.setUserPluginsDirectory(new File(folder.getRoot(), "plugins"));
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		on(() -> {
			editor = new MEBNEditor(model, null, null, locale, holder);
			options = editor.getClassicViews().options(new Words(locale), editor.getPlugins());
		});
	}

	@After
	public void close() throws Exception {
		Base.fails = false;
		if (options != null) {
			on(options::dispose);
		}
	}

	private static List<Component> all(Container parent) {
		List<Component> found = new ArrayList<Component>();
		for (Component child : parent.getComponents()) {
			found.add(child);
			if (child instanceof Container) {
				found.addAll(all((Container) child));
			}
		}
		return found;
	}

	/** @return the part with this name; null if there is none */
	private Component find(String name) {
		Component found = null;
		for (Component one : all(options.getContentPane())) {
			if (name.equals(one.getName())) {
				assertNull("two parts are called " + name, found);
				found = one;
			}
		}
		return found;
	}

	private void click(String name) {
		((AbstractButton) find(name)).doClick(0);
	}

	private boolean isOn(String name) {
		return ((AbstractButton) find(name)).isSelected();
	}

	private String text(String name) {
		Component part = find(name);
		return part == null || !part.isVisible() ? null
				: part instanceof JLabel ? ((JLabel) part).getText() : ((javax.swing.text.JTextComponent) part).getText();
	}

	private List<String> names(int tab) {
		List<String> names = new ArrayList<String>();
		for (Component one : all((Container) options.getTabs().getComponentAt(tab))) {
			if (one instanceof JRadioButton) {
				names.add(((JRadioButton) one).getText());
			}
		}
		return names;
	}

	private ModelController used() {
		return editor.getController().getModelController();
	}

	private MEBNController classic() {
		return editor.getClassicViews().controller();
	}

	// ---- tests ----

	@Test
	public void theAlgorithmsAreInAFixedOrderWithALineEach() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			assertEquals("the default one, then by name; one that fails is left out",
					Arrays.asList("Default algorithm", "A sampler"), names(1));
			assertTrue(isOn("defaultAlgorithm"));
			assertNull("not an option, since it can give wrong answers", find(BAYES_BALL));
			assertNull("a plug-in without a line shows only its name", find(ID + ".sampler.line"));
			assertEquals(Arrays.asList("PowerLoom", "Test base"), names(0));
		});
	}

	@Test
	public void theSettingsOfTheChosenOneAreBelowTheList() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			assertEquals(Arrays.asList("Settings for the default algorithm"), titles());
			click(ID + ".sampler");
			assertEquals("100", text("samples"));
			assertNull("the default algorithm's are gone", find("settingPrune"));
			assertTrue(titles().contains("Settings for A sampler"));
			click("defaultAlgorithm");
			assertNull(find("samples"));
		});
	}

	/** @return the titles above settings that show; each of the two lists has one */
	private List<String> titles() {
		List<String> titles = new ArrayList<String>();
		for (Component one : all(options.getContentPane())) {
			if ("settingsTitle".equals(one.getName()) && one.isVisible()) {
				titles.add(((JLabel) one).getText());
			}
		}
		return titles;
	}

	/** Every check box and field of the classic dialog but one, whatever it says, is here too: they are the classic panel's own. */
	@Test
	public void everyOptionOfTheClassicDialogIsHere() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			OptionsDialog old = new OptionsDialog(null, classic());
			int boxes = 0, fields = 0;
			for (Component one : all(old.getContentPane())) {
				boxes += one instanceof JCheckBox ? 1 : 0;
				fields += one instanceof JTextField ? 1 : 0;
			}
			for (Component one : all(options.getContentPane())) {
				boxes -= one instanceof JCheckBox ? 1 : 0;
				fields -= one instanceof JTextField ? 1 : 0;
			}
			assertEquals("all but the one for the script editor with colours: the table under the canvas always has them", 1, boxes);
			assertEquals(0, fields);
			assertEquals(old.getTabPane().getTabCount(), options.getTabs().getTabCount());
			assertEquals(old.getSSBNToOptionMap().size(), names(1).size());
			assertEquals(old.getKbToOptionMap().size(), names(0).size());
			old.dispose();
		});
	}

	@Test
	public void okUsesWhatIsChosen() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			click(ID + ".sampler");
			((JTextField) find("samples")).setText("250");
			click(ID + ".base");
			click("optionSoftEvidence");
			click("optionAliases");
			assertTrue("nothing changes before OK", used().getSSBNGenerator().getClass() == LaskeySSBNGenerator.class);
			click("ok");
			assertEquals(250, ((Sampler) used().getSSBNGenerator()).samples);
			assertEquals(Base.class, used().getKnowledgeBaseInUse().getClass());
			assertTrue(classic().isToIncludeSoftEvidences());
			assertTrue(used().isPolymorphismEnabled());
		});
		on(() -> {
			assertSame(options, editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins()));
			assertTrue(isOn(ID + ".sampler") && isOn(ID + ".base"));
			click("ok");
		});
	}

	/** After <i>Reload plug-ins</i>, the algorithm in use is of another class than the listed one, with the same name (#3281). */
	@Test
	public void theAlgorithmOfAPluginThatWasLoadedAgainStaysChosen() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		ClassLoader again = new ClassLoader(getClass().getClassLoader()) {
			@Override
			protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
				if (!name.equals(Sampler.class.getName())) {
					return super.loadClass(name, resolve);
				}
				try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
					byte[] code = in.readAllBytes();
					return defineClass(name, code, 0, code.length);
				} catch (IOException e) {
					throw new ClassNotFoundException(name, e);
				}
			}
		};
		ISSBNGenerator reloaded = (ISSBNGenerator) again.loadClass(Sampler.class.getName()).getConstructor().newInstance();
		assertTrue(reloaded.getClass() != Sampler.class);
		on(() -> {
			classic().setSSBNGenerator(reloaded);
			editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins());
			assertTrue(isOn(ID + ".sampler"));
			click("ok");
			assertEquals(Sampler.class.getName(), used().getSSBNGenerator().getClass().getName());
		});
	}

	@Test
	public void theDefaultAlgorithmTakesItsSettings() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			click("settingUncertain");
			click("settingBarren");
			click("ok");
			LaskeySSBNGenerator algorithm = (LaskeySSBNGenerator) used().getSSBNGenerator();
			assertEquals("true", algorithm.getParameters()
					.getParameterValue(LaskeyAlgorithmParameters.ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY));
			click("settingPrune");
			assertFalse("they are part of taking nodes out", find("settingSeparated").isEnabled());
		});
	}

	@Test
	public void cancelPutsEverythingBack() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			ISSBNGenerator before = used().getSSBNGenerator();
			click("settingUncertain");
			boolean changed = isOn("settingUncertain");
			click(ID + ".sampler");
			((JTextField) find("samples")).setText("250");
			click("optionAliases");
			click("cancel");
			assertSame(before, used().getSSBNGenerator());
			editor.getClassicViews().options(new Words(Locale.ENGLISH), editor.getPlugins());
			assertTrue(isOn("defaultAlgorithm"));
			assertFalse(isOn("optionAliases"));
			click(ID + ".sampler");
			assertEquals("100", text("samples"));
			assertTrue(changed != isOnAfterChoosingDefault());
		});
	}

	private boolean isOnAfterChoosingDefault() {
		click("defaultAlgorithm");
		return isOn("settingUncertain");
	}

	/** The plug-in throws an exception; the user gets a sentence, and what was typed stays to be corrected. */
	@Test
	public void settingsThatThePluginRefusesKeepTheWindowOpen() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			ISSBNGenerator before = used().getSSBNGenerator();
			click(ID + ".sampler");
			((JTextField) find("samples")).setText("many");
			options.getTabs().setSelectedIndex(2);
			click("optionAliases");
			click("ok");
			String problem = "A sampler: these settings can't be used, so nothing has changed. Correct them and press OK again.";
			assertEquals(problem, text("problem"));
			assertEquals("a screen reader reads it with the focused choice", problem,
					find(ID + ".sampler").getAccessibleContext().getAccessibleDescription());
			assertEquals("the tab with the settings", 1, options.getTabs().getSelectedIndex());
			assertSame(before, used().getSSBNGenerator());
			assertFalse(used().isPolymorphismEnabled());
			click("defaultAlgorithm");
			click("ok"); // the other one's text is wrong still, but it isn't used
			assertTrue(used().isPolymorphismEnabled());
			click(ID + ".sampler");
			assertEquals("100", text("samples"));
		});
	}

	private boolean uncertainIsUsed(ISSBNGenerator algorithm) {
		return Boolean.parseBoolean(((LaskeySSBNGenerator) algorithm).getParameters()
				.getParameterValue(LaskeyAlgorithmParameters.ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY));
	}

	/** Changes a setting of the default algorithm, which is in use, and chooses other things that OK then refuses. */
	private void refusedThenCancelled(Step choose, String problem) throws Exception {
		ISSBNGenerator before = used().getSSBNGenerator();
		KnowledgeBase base = used().getKnowledgeBaseInUse();
		boolean uncertain = uncertainIsUsed(before);
		click("settingUncertain");
		assertTrue(uncertain != isOn("settingUncertain"));
		choose.run();
		click("ok");
		assertTrue(text("problem"), text("problem").contains(problem));
		assertEquals("a refused OK doesn't use it", uncertain, uncertainIsUsed(before));
		click("cancel");
		assertSame(before, used().getSSBNGenerator());
		assertSame(base, used().getKnowledgeBaseInUse());
		options.showInUse();
		assertNull(text("problem"));
		assertEquals("Cancel puts it back", uncertain, isOnAfterChoosingDefault());
		assertEquals(uncertain, uncertainIsUsed(before));
	}

	@Test
	public void cancelAfterRefusedSettingsPutsEverythingBack() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> refusedThenCancelled(() -> {
			click(ID + ".base"); // it is taken before the algorithm refuses
			click(ID + ".sampler");
			((JTextField) find("samples")).setText("many");
		}, "A sampler"));
	}

	@Test
	public void cancelAfterAKnowledgeBaseFailedPutsEverythingBack() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			Base.fails = true;
			refusedThenCancelled(() -> click(ID + ".base"), "Test base");
		});
	}

	@Test
	public void cancelAfterABusyEnginePutsEverythingBack() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		whileTheEngineIsBusy(() -> refusedThenCancelled(() -> click(ID + ".base"), "another model"));
	}

	/** Another window's question has the engine: the knowledge base can't change, so nothing does. */
	@Test
	public void whileTheEngineIsBusyTheKnowledgeBaseStays() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		whileTheEngineIsBusy(() -> {
			KnowledgeBase before = used().getKnowledgeBaseInUse();
			click(ID + ".sampler");
			click(ID + ".base");
			click("ok");
			assertTrue(text("problem"), text("problem").contains("another model"));
			assertSame(before, used().getKnowledgeBaseInUse());
			assertEquals(LaskeySSBNGenerator.class, used().getSSBNGenerator().getClass());
			click("defaultKnowledgeBase");
			click("ok"); // the algorithm alone doesn't need the engine
			assertEquals(Sampler.class, used().getSSBNGenerator().getClass());
		});
	}

	/** A model can be opened with a knowledge base that is none of the window's own: OK leaves it (#4794). */
	@Test
	public void okKeepsTheKnowledgeBaseTheModelWasOpenedWith() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			for (KnowledgeBase opened : Arrays.asList(new Base(), new Base() { })) { // one of a listed type, and of none
				used().setKnowledgeBase(opened);
				options.showInUse();
				click("ok");
				assertSame(opened, used().getKnowledgeBaseInUse());
				options.showInUse();
				click("defaultKnowledgeBase");
				click("ok");
				assertNotSame("the user's choice is used", opened, used().getKnowledgeBaseInUse());
			}
			Base opened = new Base();
			used().setKnowledgeBase(opened);
			options = new OptionsWindow(null, new Words(Locale.ENGLISH), editor.getPlugins(), classic());
			click(ID + ".base");
			click("ok");
			assertSame("a window made afterwards has that one as its choice", opened, used().getKnowledgeBaseInUse());
		});
	}

	/** <i>Connect…</i> of the <i>Ask</i> panel opens the window with the keyboard in the field that the knowledge base names (#5024). */
	@Test
	public void goingToAFieldOfTheSettingsPutsTheKeyboardThere() throws Exception {
		plugin(ID, extension("KnowledgeBase", "base", BaseBuilder.class, "Test base", BasePanel.class));
		open(Locale.ENGLISH);
		JTextField address = new JTextField();
		on(() -> {
			click(ID + ".base");
			JLabel settings = labelled(options.getContentPane(), "settings of a base");
			address.setName("DatabaseURL"); // inside the panel's one component, where the window looks for it too
			address.setBounds(0, 0, 100, 20);
			settings.add(address);
			options.setModal(false);
			options.goTo("DatabaseURL");
			options.setVisible(true);
		});
		Component[] owner = new Component[1]; // the keyboard moves only after the window system answers: wait for it
		for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10); owner[0] != address && System.nanoTime() < end;) {
			Thread.sleep(20);
			on(() -> owner[0] = options.getMostRecentFocusOwner());
		}
		assertSame(address, owner[0]);
		on(() -> options.setVisible(false));
	}

	private static JLabel labelled(Container in, String text) {
		for (Component part : in.getComponents()) {
			JLabel found = part instanceof JLabel && text.equals(((JLabel) part).getText()) ? (JLabel) part
					: part instanceof Container ? labelled((Container) part, text) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** Runs a step on the interface thread while another thread has the engine. */
	private void whileTheEngineIsBusy(Step step) throws Exception {
		CountDownLatch taken = new CountDownLatch(1), done = new CountDownLatch(1);
		Thread other = new Thread(() -> {
			try (EngineLock.Hold hold = EngineLock.getInstance().acquire("another model")) {
				taken.countDown();
				done.await();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		other.start();
		taken.await();
		try {
			on(step);
		} finally {
			done.countDown();
			other.join();
		}
	}

	@Test
	public void aKnowledgeBaseThatCantTakeTheModelIsntUsed() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			KnowledgeBase before = used().getKnowledgeBaseInUse();
			Base.fails = true;
			click(ID + ".base");
			click("ok");
			assertEquals("Test base couldn't take this model, so the knowledge base stays the same. The error output says why.",
					text("problem"));
			assertSame(before, used().getKnowledgeBaseInUse());
		});
	}

	/** The settings of a knowledge base are committed and shown like an algorithm's. */
	@Test
	public void aKnowledgeBaseCanHaveSettings() throws Exception {
		plugin(ID, extension("KnowledgeBase", "base", BaseBuilder.class, "Test base", BasePanel.class));
		open(Locale.ENGLISH);
		on(() -> {
			click(ID + ".base");
			assertTrue(titles().contains("Settings for Test base"));
			click("ok");
			assertEquals(Base.class, used().getKnowledgeBaseInUse().getClass());
		});
	}

	/** <i>Open in the classic editor</i>: its own dialog shows what was chosen here. */
	@Test
	public void theClassicEditorHasTheSameChoice() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			click("optionSoftEvidence");
			click("optionAliases");
			click("ok");
			MEBNNetworkWindow window = new MEBNNetworkWindow(editor.getModel());
			MEBNController taken = (MEBNController) window.getController();
			OptionsWindow.handOver(used(), classic(), taken);
			assertSame(used().getKnowledgeBaseInUse(), taken.getModelController().getKnowledgeBaseInUse());
			OptionsDialog dialog = new OptionsDialog(null, taken);
			dialog.getSSBNToOptionMap().forEach((button, panel) -> assertEquals(button.getText(),
					panel.getSSBNGenerator().getClass() == LaskeySSBNGenerator.class, button.isSelected()));
			assertTrue(dialog.getUseSoftEvidence().isSelected());
			assertTrue(dialog.getIsPolymorphismEnabledCheckbox().isSelected());
			dialog.dispose();
			window.dispose();
		});
	}

	@Test
	public void inPortugueseEverythingIsInPortuguese() throws Exception {
		open(new Locale("pt"));
		on(() -> {
			assertEquals("Op\u00e7\u00f5es de MEBN", options.getTitle());
			assertEquals(Arrays.asList("Algoritmo padr\u00e3o"), names(1));
			assertNull(find(BAYES_BALL));
		});
	}

	/**
	 * At any width, a line wraps, and what is below it moves down. The sizes follow the window's scale and the line is made long
	 * enough to take several lines at both widths: with the program's own sentence and fixed pixels, the two heights depended
	 * on the font that the tests before this one had left (#3581).
	 */
	@Test
	public void theLinesWrapInANarrowWindow() throws Exception {
		plugins();
		open(Locale.ENGLISH);
		on(() -> {
			options.addNotify(); // laid out as if it were shown
			options.getTabs().setSelectedIndex(1);
			JTextArea line = (JTextArea) find("defaultAlgorithm.line");
			line.setText(String.join(" ", Collections.nCopies(8, line.getText())));
			options.setSize(UIScale.scale(new Dimension(600, 540)));
			options.validate();
		});
		int[] wide = new int[1];
		on(() -> {
			options.validate();
			wide[0] = find("defaultAlgorithm.line").getHeight();
			options.setSize(UIScale.scale(new Dimension(460, 540)));
			options.validate();
		});
		on(() -> {
			options.validate();
			JTextArea line = (JTextArea) find("defaultAlgorithm.line");
			assertTrue(line.getHeight() + " > " + wide[0], line.getHeight() > wide[0]);
			assertEquals("all of the text shows", line.getPreferredSize().height, line.getHeight());
			assertTrue(find(ID + ".sampler").getY() >= line.getY() + line.getHeight());
		});
	}

	/** Nothing keeps the choice between runs: who had chosen Bayes-Ball gets the default algorithm (#4305). */
	@Test
	public void theDefaultAlgorithmIsChosenAtTheStart() throws Exception {
		open(Locale.ENGLISH);
		on(() -> {
			assertTrue(isOn("defaultAlgorithm"));
			click("ok");
			assertEquals(LaskeySSBNGenerator.class, used().getSSBNGenerator().getClass());
		});
	}

	/** After a reload of the plug-ins the window is made again, with what they add now. */
	@Test
	public void aReloadBringsNewAlgorithms() throws Exception {
		open(Locale.ENGLISH);
		plugins();
		on(() -> {
			EditorPlugins now = EditorPlugins.load(new UnBBayesPluginContextHolder() {
				{
					setPluginsDirectoryName(new File("plugins").getAbsolutePath());
					setUserPluginsDirectory(new File(folder.getRoot(), "plugins"));
				}
			}, Locale.ENGLISH);
			OptionsWindow old = options;
			options = editor.getClassicViews().options(new Words(Locale.ENGLISH), now);
			assertNotSame(old, options);
			assertTrue(names(1).contains("A sampler"));
		});
	}
}
