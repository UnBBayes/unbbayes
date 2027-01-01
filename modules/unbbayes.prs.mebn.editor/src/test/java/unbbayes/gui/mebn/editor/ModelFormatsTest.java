package unbbayes.gui.mebn.editor;

import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import java.util.Set;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import javax.swing.JMenuItem;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.model.IRI;

import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.io.ReaderChoices;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.extension.OWLImportTreePanelBuilder;
import unbbayes.gui.OpenAs;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator.MoreThanOneCompatibleIOException;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.Graph;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/** The window opens and saves models in the formats of plug-ins too: here PR-OWL 2, with its own plugin.xml (#2217). */
public class ModelFormatsTest {

	private static final String PROWL2 = "unbbayes.prs.mebn.ontology.prowl2.textmode";
	private static final File MODULE = new File("../" + PROWL2);
	private static final File VEHICLES = new File(MODULE, "src/test/resources/VehicleIdentificationTBox/VehicleIdentificationTBox.ubf");
	private static final File STAR_TREK = new File("../unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf");
	private static final String LINK = "http://example.org/vehicles#hasSpeed";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private File plugins;
	private UnBBayesPluginContextHolder holder;
	private final List<MEBNEditorWindow> windows = new ArrayList<MEBNEditorWindow>();

	private interface Step {
		void run() throws Exception;
	}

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
	}

	@Before
	public void install() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		plugins = folder.newFolder("plugins");
		copy(new File("../../plugins/unbbayes.core/plugin.xml"), "core");
		copy(new File("../unbbayes.prs.mebn/plugins/unbbayes.prs.mebn/plugin.xml"), "mebn");
		copy(new File(MODULE, "plugins/unbbayes.io.mebn.UbfIO/plugin.xml"), "ubf");
		copy(new File(MODULE, "plugins/" + PROWL2 + "/plugin.xml"), "prowl2");
		publish();
	}

	private void publish() throws Exception {
		holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(new File(folder.getRoot(), "none"));
		holder.publishPlugins();
	}

	@After
	public void uninstall() throws Exception {
		on(() -> windows.forEach(MEBNEditorWindow::dispose));
		ReaderChoices.remember(STAR_TREK, null); // the next test is asked too
	}

	private void copy(File plugin, String name) throws Exception {
		assertTrue(new File(plugins, name).mkdir());
		Files.copy(plugin.toPath(), new File(plugins, name + "/plugin.xml").toPath());
	}

	private static MEBNEditor editorIn(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof MEBNEditor) {
				return (MEBNEditor) child;
			}
			MEBNEditor inside = child instanceof Container ? editorIn((Container) child) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** Opens a file as the main window does. */
	private MEBNEditorWindow open(File file) throws Exception {
		on(() -> windows.add((MEBNEditorWindow) empty().openFile(file)));
		return windows.get(windows.size() - 1);
	}

	/** This knowledge base has no file of its own: saving the evidence rewrites the ontology at once, so it asks first (#4794). */
	@Test
	public void savingTheEvidenceAsksBeforeTheOntologyFileIsRewritten() throws Exception {
		File model = folder.newFolder("vehicles");
		for (File file : VEHICLES.getParentFile().listFiles()) {
			Files.copy(file.toPath(), new File(model, file.getName()).toPath());
		}
		File ontology = new File(model, "VehicleIdentificationTBox.owl");
		byte[] before = Files.readAllBytes(ontology.toPath());
		List<String> asked = new ArrayList<String>();
		MEBNEditorWindow window = open(new File(model, VEHICLES.getName()));
		on(() -> {
			editorIn(window).setConfirm(question -> !asked.add(question)); // no
			named(editorIn(window).knowledgeBaseMenu(), "saveEvidence").doClick();
		});
		assertEquals(1, asked.size());
		assertTrue(asked.get(0), asked.get(0).contains("VehicleIdentificationTBox.owl?\n"));
		assertArrayEquals(before, Files.readAllBytes(ontology.toPath()));
		on(() -> {
			editorIn(window).setConfirm(question -> true);
			named(editorIn(window).knowledgeBaseMenu(), "saveEvidence").doClick();
		});
		assertFalse(Arrays.equals(before, Files.readAllBytes(ontology.toPath())));
	}

	private static javax.swing.AbstractButton named(Container parent, String name) {
		for (Component child : parent instanceof javax.swing.JMenu ? ((javax.swing.JMenu) parent).getMenuComponents()
				: parent.getComponents()) {
			if (name.equals(child.getName())) {
				return (javax.swing.AbstractButton) child;
			}
			javax.swing.AbstractButton inside = child instanceof Container ? named((Container) child, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** The window's wrapper of a format passes on whether the format knows the file by its content (#2223). */
	@Test
	public void aFormatIsAskedAboutTheContent() throws Exception {
		UbfIO sure = new UbfIO() {
			@Override
			public boolean recognises(File file) {
				return true;
			}
		};
		on(() -> {
			ModelFormats formats = (ModelFormats) empty().getIO();
			assertTrue(formats.new Format(sure).recognises(new File("model.ubf")));
		});
	}

	private MEBNEditorWindow empty() {
		return new MEBNEditorWindow(new MultiEntityBayesianNetwork("Model"), holder);
	}

	private static MultiEntityBayesianNetwork model(MEBNEditorWindow window) {
		return (MultiEntityBayesianNetwork) window.getPersistingGraph();
	}

	private static IRI property(MultiEntityBayesianNetwork model) {
		return IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, model.getDomainResidentNode("Speed"));
	}

	/** Without the plug-ins' formats, MEBN's own reader refuses this file. */
	@Test
	public void aPrOwl2ModelIsOpenedAndSavedAsOne() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		assertTrue(model(window).getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator);
		File saved = folder.newFile("saved.ubf");
		on(() -> {
			ResidentNode speed = model(window).getDomainResidentNode("Speed");
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model(window), speed, IRI.create(LINK));
			window.getIO().save(saved, window.getPersistingGraph()); // two formats write .ubf: no question, it is the model's own
		});
		assertEquals(2, UbfIO.readDeclaredUbfVersion(saved), 0);
		MEBNEditorWindow again = open(saved);
		assertEquals(IRI.create(LINK), property(model(again)));
	}

	/** Its knowledge base reads them, and opening changes nothing in the model that closing would ask about (#4794). */
	@Test
	public void aModelWhoseOntologyHasFactsOpensWithTheKnowledgeBaseThatReadsThem() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		on(() -> {
			assertEquals("PROWL2KnowledgeBase", editorIn(window).getController().getModelController()
					.getKnowledgeBaseInUse().getClass().getSimpleName());
			assertFalse(window.hasUnsavedChanges());
		});
	}

	/** What the ontology brought is in the file, so Save has nothing to say about it (#5022). */
	@Test
	public void savingSaysNothingAboutTheFactsThatTheModelCameWith() throws Exception {
		MEBNEditorWindow window = open(withFacts("as-opened"));
		on(() -> {
			assertTrue(observations(model(window)) > 0);
			assertFalse("closing asks nothing", window.hasUnsavedEvidence());
			editorIn(window).modelSaved();
			assertFalse(editorIn(window).getStatus().getText(), editorIn(window).getStatus().getText().startsWith("Model saved."));
		});
	}

	/** <i>Save the model with its evidence</i> writes a new observation, so Save doesn't say it is missing (#5022). */
	@Test
	public void savingSaysNothingAfterTheEvidenceWasSavedWithTheModel() throws Exception {
		MEBNEditorWindow window = open(withFacts("saved-evidence"));
		on(() -> {
			MEBNEditor editor = editorIn(window);
			ModelController commands = editor.getController().getModelController();
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding first = node.getRandomVariableFindingList().get(0);
			Entity other = node.getPossibleValueList().stream()
					.filter(state -> state != first.getState()).findFirst().get();
			commands.removeFinding(first);
			commands.addFinding(node, first.getArguments(), other);
			editor.setConfirm(question -> true); // the menu asks before it writes the file again
			editor.setWarn(text -> fail(text));
			for (Component item : editor.knowledgeBaseMenu().getComponents()) {
				if (item instanceof JMenuItem && "saveEvidence".equals(item.getName())) {
					((JMenuItem) item).doClick();
				}
			}
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Knowledge base saved:"));
			editor.modelSaved();
			assertFalse(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Model saved."));
		});
	}

	/** <i>File &rsaquo; Save</i> writes a changed observation into the model's ontology, once (#5022). */
	@Test
	public void fileSaveWritesAChangedObservationIntoTheOntology() throws Exception {
		File file = withFacts("file-save");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		MEBNEditorWindow window = open(file);
		String[] changed = new String[1];
		long[] sizes = new long[2];
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding first = node.getRandomVariableFindingList().get(0);
			Entity other = node.getPossibleValueList().stream().filter(state -> state != first.getState()).findFirst().get();
			ModelController commands = editorIn(window).getController().getModelController();
			commands.removeFinding(first);
			commands.addFinding(node, first.getArguments(), other);
			changed[0] = first.getArguments()[0].getName() + " " + other.getName();
		});
		for (int i = 0; i < 2; i++) {
			int time = i;
			on(() -> {
				window.getIO().save(file, window.getPersistingGraph());
				sizes[time] = ontology.length();
			});
		}
		assertEquals("saving again adds nothing", sizes[0], sizes[1]);
		MEBNEditorWindow again = open(file);
		on(() -> {
			RandomVariableFinding now = model(again).getDomainResidentNode("TerrainType").getRandomVariableFindingList().stream()
					.filter(one -> changed[0].startsWith(one.getArguments()[0].getName() + " ")).findFirst().get();
			assertEquals(changed[0], now.getArguments()[0].getName() + " " + now.getState().getName());
		});
	}

	/** A new observation about a new entity is in the ontology after <i>File &rsaquo; Save</i> (#5022). */
	@Test
	public void fileSaveWritesANewObservationIntoTheOntology() throws Exception {
		File file = withFacts("file-save-new");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		MEBNEditorWindow window = open(file);
		int[] had = new int[1];
		long[] sizes = new long[2];
		on(() -> {
			MultiEntityBayesianNetwork mebn = model(window);
			had[0] = observations(mebn);
			ResidentNode node = mebn.getDomainResidentNode("ReportedRegion");
			RandomVariableFinding existing = node.getRandomVariableFindingList().get(0);
			ObjectEntityInstance report;
			try {
				report = existing.getArguments()[0].getInstanceOf().addInstance("zzReport");
				mebn.getObjectEntityContainer().addEntityInstance(report);
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			editorIn(window).getController().getModelController().addFinding(node,
					new ObjectEntityInstance[] {report},
					existing.getState());
		});
		for (int i = 0; i < 2; i++) {
			int time = i;
			on(() -> {
				window.getIO().save(file, window.getPersistingGraph());
				sizes[time] = ontology.length();
			});
		}
		assertEquals("saving again adds nothing", sizes[0], sizes[1]);
		MEBNEditorWindow again = open(file);
		on(() -> assertEquals(had[0] + 1, observations(model(again))));
	}

	/** The classic editor doesn't ask about observations, so switching to it does (#5022). */
	@Test
	public void switchingToTheClassicEditorAsksAboutEvidence() throws Exception {
		MEBNEditorWindow window = open(withFacts("classic-switch"));
		on(() -> {
			RandomVariableFinding first = model(window).getDomainResidentNode("TerrainType").getRandomVariableFindingList().get(0);
			editorIn(window).getController().getModelController().removeFinding(first);
			assertFalse("staying keeps the window", window.mayLeaveEvidence(module -> !module.hasUnsavedEvidence()));
		});
	}

	/** The line after <i>File &rsaquo; Save</i> counts what the saved file really doesn't have (#5022). */
	@Test
	public void theLineAfterSaveAgreesWithTheSavedFile() throws Exception {
		assertLineAgrees("line-changed", false, true);
		assertLineAgrees("line-new", true, false);
		assertLineAgrees("line-new-changed", true, true);
	}

	/** Adds an observation about a new entity, changes one, or both; saves, opens the file again and compares. */
	private void assertLineAgrees(String name, boolean add, boolean change) throws Exception {
		File file = withFacts(name);
		MEBNEditorWindow window = open(file);
		Set<String> now = new HashSet<String>();
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding first = node.getRandomVariableFindingList().get(0);
			ObjectEntityInstance[] arguments = first.getArguments();
			Entity state = first.getState();
			ModelController commands = editorIn(window).getController().getModelController();
			if (add) {
				try {
					ObjectEntityInstance report = arguments[0].getInstanceOf().addInstance("zzRegion");
					model(window).getObjectEntityContainer().addEntityInstance(report);
					arguments = new ObjectEntityInstance[] {report};
				} catch (Exception e) {
					throw new AssertionError(e);
				}
				commands.addFinding(node, arguments, state);
			}
			if (change) {
				Entity old = state;
				RandomVariableFinding changed = add ? node.getRandomVariableFindingList().get(node.getRandomVariableFindingList().size() - 1)
						: first;
				Entity other = node.getPossibleValueList().stream().filter(one -> one != old).findFirst().get();
				commands.removeFinding(changed);
				commands.addFinding(node, arguments, other);
			}
			now.addAll(described(model(window)));
		});
		String[] line = new String[1];
		on(() -> {
			window.getIO().save(file, window.getPersistingGraph());
			line[0] = editorIn(window).getStatus().getText();
		});
		MEBNEditorWindow again = open(file);
		on(() -> {
			now.removeAll(described(model(again)));
			if (now.isEmpty()) {
				assertEquals(name, "Model saved with 1 new observation.", line[0]);
			} else {
				assertTrue(name + ": " + line[0], line[0].contains(" " + now.size() + " observation"));
			}
		});
	}

	private static Set<String> described(MultiEntityBayesianNetwork model) {
		Set<String> all = new HashSet<String>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				StringBuilder one = new StringBuilder(node.getName());
				for (ObjectEntityInstance argument : finding.getArguments()) {
					one.append(' ').append(argument.getName());
				}
				all.add(one.append('=').append(finding.getState().getName()).toString());
			}
		}
		return all;
	}

	/** <i>File &rsaquo; Save</i> takes a removed observation out, and <i>Save as</i> leaves the first file alone (#5022). */
	@Test
	public void fileSaveTakesOutARemovedObservationAndSaveAsLeavesTheFirstFile() throws Exception {
		File file = withFacts("save-removed");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		byte[] first = Files.readAllBytes(ontology.toPath());
		File other = new File(folder.newFolder("save-removed-as"), "Copy.ubf");
		MEBNEditorWindow window = open(file);
		int[] had = new int[1];
		on(() -> {
			had[0] = observations(model(window));
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			editorIn(window).getController().getModelController().removeFinding(node.getRandomVariableFindingList().get(0));
			window.getIO().save(other, window.getPersistingGraph());
		});
		assertArrayEquals("the first file is unchanged", first, Files.readAllBytes(ontology.toPath()));
		MEBNEditorWindow copy = open(other);
		on(() -> assertEquals(had[0] - 1, observations(model(copy))));
	}

	/** After a save, closing compares with what the saved file has: the new value, not the one it had (#5022). */
	@Test
	public void closingAfterSaveComparesWithWhatTheFileHas() throws Exception {
		File file = withFacts("close-after-save");
		MEBNEditorWindow window = open(file);
		Entity[] states = new Entity[2];
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			states[0] = node.getRandomVariableFindingList().get(0).getState();
			states[1] = node.getPossibleValueList().stream().filter(one -> one != states[0]).findFirst().get();
		});
		changeTerrain(window, states[1]);
		on(() -> {
			assertTrue(window.hasUnsavedEvidence());
			window.getIO().save(file, window.getPersistingGraph());
		});
		on(() -> assertFalse("the file has it", window.hasUnsavedEvidence()));
		changeTerrain(window, states[0]);
		on(() -> assertTrue("the file has the other one", window.hasUnsavedEvidence()));
	}

	/** Changes the first observation about terrain, as removing it and adding another does. */
	private void changeTerrain(MEBNEditorWindow window, Entity state) throws Exception {
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding first = node.getRandomVariableFindingList().stream()
					.filter(one -> one.getArguments()[0].getName().equals("Rgn2")).findFirst().get();
			ModelController commands = editorIn(window).getController().getModelController();
			commands.removeFinding(first);
			commands.addFinding(node, first.getArguments(), state);
		});
	}

	/** <i>Save</i> writes the model's ontology with any knowledge base, so the line asks the ontology with any (#5022). */
	@Test
	public void theLineAfterSaveAsksTheModelsFileWhateverKnowledgeBaseIsChosen() throws Exception {
		File file = withFacts("line-powerloom");
		MEBNEditorWindow window = open(file);
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding first = node.getRandomVariableFindingList().get(0);
			Entity other = node.getPossibleValueList().stream().filter(one -> one != first.getState()).findFirst().get();
			ModelController commands = editorIn(window).getController().getModelController();
			commands.removeFinding(first);
			commands.addFinding(node, first.getArguments(), other);
			commands.setKnowledgeBase(PowerLoomKB.getNewInstanceKB());
			window.getIO().save(file, window.getPersistingGraph());
			String line = editorIn(window).getStatus().getText();
			assertFalse(line, line.contains("in the file"));
		});
	}

	/** A value that a save wrote takes the place of the one on record, whichever file brought that one (#5022). */
	@Test
	public void aWrittenValueTakesThePlaceOfTheRecordedOne() throws Exception {
		MEBNEditorWindow window = open(withFacts("record"));
		AsOpened[] recorded = new AsOpened[1];
		Entity[] other = new Entity[1];
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			Entity now = node.getRandomVariableFindingList().get(0).getState();
			other[0] = node.getPossibleValueList().stream().filter(one -> one != now).findFirst().get();
			recorded[0] = AsOpened.of(model(window));
		});
		changeTerrain(window, other[0]);
		on(() -> {
			List<RandomVariableFinding> written = model(window).getDomainResidentNode("TerrainType")
					.getRandomVariableFindingList();
			assertTrue(recorded[0].plus(written).hasObservationsOf(AsOpened.of(model(window))));
		});
	}

	/** The menu's item runs <i>File &rsaquo; Save</i> itself, so it asks nothing of its own (#5022). */
	@Test
	public void savingTheEvidenceIsFileSaveWhereTheFactsAreInTheModel() throws Exception {
		MEBNEditorWindow window = open(withFacts("menu-save"));
		List<String> saves = new ArrayList<String>();
		on(() -> {
			editorIn(window).setModelSaver(() -> saves.add("File > Save"));
			editorIn(window).setConfirm(question -> {
				throw new AssertionError(question);
			});
			named(editorIn(window).knowledgeBaseMenu(), "saveEvidence").doClick();
		});
		assertEquals(1, saves.size());
	}

	/** <i>File &rsaquo; Save</i> can't keep an uncertain observation, so closing asks before it is lost (#5022). */
	@Test
	public void savingTheEvidenceAsksAboutUncertainObservationsFirst() throws Exception {
		MEBNEditorWindow window = open(withFacts("menu-uncertain"));
		List<String> saves = new ArrayList<String>();
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			RandomVariableFinding known = node.getRandomVariableFindingList().get(0);
			node.removeRandomVariableFinding(known);
			node.addRandomVariableFinding(new RandomVariableFinding(node, known.getArguments(), new UncertainEvidence(
					"uncertain", node, Collections.singletonMap(known.getState(), 70d), false), model(window)));
			editorIn(window).setModelSaver(() -> saves.add("File > Save"));
			editorIn(window).setConfirm(question -> false);
			assertFalse(window.saveEvidence());
			assertEquals(0, saves.size());
			editorIn(window).setConfirm(question -> true);
			assertTrue(window.saveEvidence());
		});
		assertEquals(1, saves.size());
	}

	/** With PowerLoom chosen, <i>File &rsaquo; Save</i> adds no observation to the model's ontology (#5022). */
	@Test
	public void fileSaveAddsNoObservationWhenPowerLoomIsChosen() throws Exception {
		assertNoObservationAdded("power-loom-adds", model -> model.setKnowledgeBase(PowerLoomKB.getNewInstanceKB()));
	}

	@Test
	public void fileSaveAddsNoObservationWhenTheFactsAreInASeparateFile() throws Exception {
		assertNoObservationAdded("separate-file", model -> {
			((unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase) model.getKnowledgeBaseInUse()).setToUseSameOntology(false);
			assertFalse(model.getKnowledgeBaseInUse().keepsFactsInModel());
		});
	}

	private void assertNoObservationAdded(String name, java.util.function.Consumer<ModelController> choose) throws Exception {
		File file = withFacts(name);
		MEBNEditorWindow window = open(file);
		int[] had = new int[1];
		on(() -> {
			had[0] = observations(model(window));
			MultiEntityBayesianNetwork mebn = model(window);
			ResidentNode node = mebn.getDomainResidentNode("ReportedRegion");
			RandomVariableFinding existing = node.getRandomVariableFindingList().get(0);
			ModelController commands = editorIn(window).getController().getModelController();
			choose.accept(commands);
			try {
				ObjectEntityInstance report = existing.getArguments()[0].getInstanceOf().addInstance("zzReport");
				mebn.getObjectEntityContainer().addEntityInstance(report);
				commands.addFinding(node, new ObjectEntityInstance[] {report}, existing.getState());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			window.getIO().save(file, window.getPersistingGraph());
		});
		MEBNEditorWindow again = open(file);
		on(() -> assertEquals("the observation was written", had[0], observations(model(again))));
	}

	/** @return a set of evidence, as a .plm, where Rgn1 has another terrain than in the model's file (#5022) */
	private File setWithAnotherTerrain(File file, String[] value) throws Exception {
		File set = new File(file.getParentFile(), "battle.plm");
		MEBNEditorWindow window = open(file);
		on(() -> {
			MultiEntityBayesianNetwork mebn = model(window);
			ResidentNode node = mebn.getDomainResidentNode("TerrainType");
			RandomVariableFinding known = node.getRandomVariableFindingList().get(0);
			Entity other = node.getPossibleValueList().stream().filter(one -> one != known.getState()).findFirst().get();
			value[0] = known.getArguments()[0].getName() + "=" + other.getName();
			ModelController commands = editorIn(window).getController().getModelController();
			commands.setKnowledgeBase(PowerLoomKB.getNewInstanceKB());
			commands.removeFinding(known);
			commands.addFinding(node, known.getArguments(), other);
			commands.resetKnowledgeBase();
			commands.getKnowledgeBase().saveFindings(mebn, set);
		});
		return set;
	}

	/** A .plm is loaded with PowerLoom chosen; then the model's own knowledge base is chosen again. */
	private static void loadWithPowerLoom(MEBNEditorWindow window, File set) {
		ModelController commands = editorIn(window).getController().getModelController();
		unbbayes.prs.mebn.kb.KnowledgeBase own = commands.getKnowledgeBaseInUse();
		commands.setKnowledgeBase(PowerLoomKB.getNewInstanceKB());
		editorIn(window).getKnowledgeBase().loadSet(new KnowledgeBaseMenu.ExampleSet(set, "Battle", ""));
		commands.setKnowledgeBase(own);
	}

	private static List<String> terrains(MultiEntityBayesianNetwork mebn) {
		return mebn.getDomainResidentNode("TerrainType").getRandomVariableFindingList().stream()
				.map(one -> one.getArguments()[0].getName() + "=" + one.getState().getName()).sorted()
				.collect(java.util.stream.Collectors.toList());
	}

	/** A loaded set is saved like what is entered by hand, and the line says where it came from (#5022). */
	@Test
	public void fileSaveWritesALoadedValueInPlaceOfTheFilesAndSaysWhereItCameFrom() throws Exception {
		File file = withFacts("loaded-saved");
		String[] value = new String[1];
		File set = setWithAnotherTerrain(file, value);
		MEBNEditorWindow window = open(file);
		on(() -> {
			editorIn(window).setConfirm(question -> true);
			editorIn(window).knowledgeBaseMenu();
			loadWithPowerLoom(window, set);
			window.getIO().save(file, window.getPersistingGraph());
			String line = editorIn(window).getStatus().getText();
			assertTrue(line, line.contains("1 new observation, from battle.plm."));
		});
		MEBNEditorWindow again = open(file);
		on(() -> {
			List<String> now = terrains(model(again));
			String region = value[0].substring(0, value[0].indexOf('=') + 1);
			assertEquals(value[0], Collections.singletonList(value[0]),
					now.stream().filter(one -> one.startsWith(region)).collect(java.util.stream.Collectors.toList()));
		});
	}

	/** A set that is cleared before saving leaves the facts of the model's file as they were (#5022). */
	@Test
	public void aClearedSetLeavesTheFilesFactsAlone() throws Exception {
		File file = withFacts("loaded-cleared");
		File set = setWithAnotherTerrain(file, new String[1]);
		MEBNEditorWindow window = open(file);
		List<String> had = new ArrayList<String>();
		int[] count = new int[1];
		on(() -> {
			had.addAll(terrains(model(window)));
			count[0] = observations(model(window));
			editorIn(window).setConfirm(question -> true);
			loadWithPowerLoom(window, set);
			named(editorIn(window).knowledgeBaseMenu(), "clearEvidence").doClick();
			window.getIO().save(file, window.getPersistingGraph());
		});
		MEBNEditorWindow again = open(file);
		on(() -> {
			assertEquals(had, terrains(model(again)));
			assertEquals(count[0], observations(model(again)));
		});
	}

	/** The ontology has no properties for the arguments of Speed, so the line doesn't claim it was written (#5022). */
	@Test
	public void fileSaveSaysThatAFactWithoutItsArgumentsIsNotInTheFile() throws Exception {
		File file = withFacts("two-arguments");
		MEBNEditorWindow window = open(file);
		on(() -> {
			MultiEntityBayesianNetwork mebn = model(window);
			ResidentNode node = mebn.getDomainResidentNode("Speed");
			Entity fast = node.getPossibleValueListIncludingEntityInstances().stream()
					.filter(one -> one.getName().equals("VeryFast")).findFirst().get();
			editorIn(window).getController().getModelController().addFinding(node,
					new ObjectEntityInstance[] {mebn.getObjectEntityContainer().getEntityInstanceByName("Obj1"),
							mebn.getObjectEntityContainer().getEntityInstanceByName("T1")},
					fast);
			window.getIO().save(file, window.getPersistingGraph());
			String line = editorIn(window).getStatus().getText();
			assertTrue(line, line.contains("1 observation isn't in the file"));
			assertTrue("closing still asks", window.hasUnsavedEvidence());
		});
		MEBNEditorWindow again = open(file);
		on(() -> assertTrue(model(again).getDomainResidentNode("Speed").getRandomVariableFindingList().isEmpty()));
	}

	/** What only an imported ontology states isn't written into the model's (#5022). */
	@Test
	public void fileSaveDoesNotCopyAFactOutOfAnImport() throws Exception {
		File file = withFacts("only-imported");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		File imported = new File(file.getParentFile(), "Imported.owl");
		String text = new String(Files.readAllBytes(ontology.toPath()), "UTF-8");
		java.util.regex.Matcher fact = java.util.regex.Pattern.compile(
				"\\s*<ObjectPropertyAssertion>\\s*<ObjectProperty IRI=\"#TerrainType\"/>\\s*<NamedIndividual IRI=\"#Rgn1\"/>"
						+ "\\s*<NamedIndividual IRI=\"#VeryRough\"/>\\s*</ObjectPropertyAssertion>").matcher(text);
		assertTrue(fact.find());
		String base = "http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentification2.owl";
		Files.write(imported.toPath(), ("<?xml version=\"1.0\"?>\n<Ontology xmlns=\"http://www.w3.org/2002/07/owl#\" "
				+ "ontologyIRI=\"http://example.org/imported.owl\">" + fact.group().replace("IRI=\"#", "IRI=\"" + base + "#")
				+ "\n</Ontology>\n").getBytes("UTF-8"));
		text = (text.substring(0, fact.start()) + text.substring(fact.end()))
				.replace("<Import>", "<Import>" + imported.toURI() + "</Import>\n    <Import>");
		Files.write(ontology.toPath(), text.getBytes("UTF-8"));
		MEBNEditorWindow window = open(file);
		on(() -> {
			assertFalse("the imported fact is read", model(window).getDomainResidentNode("TerrainType")
					.getRandomVariableFindingList().isEmpty());
			window.getIO().save(file, window.getPersistingGraph());
		});
		org.semanticweb.owlapi.model.OWLOntology written = org.semanticweb.owlapi.apibinding.OWLManager.createOWLOntologyManager()
				.loadOntologyFromOntologyDocument(new org.semanticweb.owlapi.io.FileDocumentSource(ontology),
						new org.semanticweb.owlapi.model.OWLOntologyLoaderConfiguration().setMissingImportHandlingStrategy(
								org.semanticweb.owlapi.model.MissingImportHandlingStrategy.SILENT));
		assertFalse("the imported fact was copied",
				written.axioms(org.semanticweb.owlapi.model.AxiomType.OBJECT_PROPERTY_ASSERTION).map(Object::toString)
						.anyMatch(axiom -> axiom.contains("#TerrainType>") && axiom.contains("#Rgn1>")));
	}

	/** A fact of an imported ontology stays there: <i>Save</i> doesn't write it into the model's (#5022). */
	@Test
	public void fileSaveDoesNotWriteAFactThatAnImportHas() throws Exception {
		File file = withFacts("imported");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		MEBNEditorWindow window = open(file);
		long[] sizes = new long[2];
		int[] had = new int[1];
		for (int i = 0; i < 2; i++) {
			int time = i;
			on(() -> {
				had[0] = observations(model(window));
				window.getIO().save(file, window.getPersistingGraph());
				sizes[time] = ontology.length();
			});
		}
		assertEquals("saving what was only read adds nothing", sizes[0], sizes[1]);
		MEBNEditorWindow again = open(file);
		on(() -> assertEquals(had[0], observations(model(again))));
	}

	/** A save that fails, here as the model's file can't be replaced, leaves the ontology as it was (#5022). */
	@Test
	public void aSaveThatFailsKeepsTheOntology() throws Exception {
		File file = withFacts("save-fails");
		File ontology = new File(file.getParentFile(), "VehicleIdentification.owl");
		byte[] facts = Files.readAllBytes(ontology.toPath());
		MEBNEditorWindow window = open(file);
		assertTrue(file.delete() && file.mkdir() && new File(file, "in the way").createNewFile()); // for any user
		on(() -> {
			ResidentNode node = model(window).getDomainResidentNode("TerrainType");
			editorIn(window).getController().getModelController().removeFinding(node.getRandomVariableFindingList().get(0));
			try {
				window.getIO().save(file, window.getPersistingGraph());
				fail("the model's file can't be written");
			} catch (Exception expected) {
				assertTrue(window.hasUnsavedEvidence());
			}
		});
		assertArrayEquals(facts, Files.readAllBytes(ontology.toPath()));
	}

	/** @return a copy of the example whose ontology has facts */
	private File withFacts(String name) throws Exception {
		File copy = folder.newFolder(name);
		File example = new File(MODULE, "../unbbayes.gui.mebn.ontology.protege/src/test/resources/VehicleIdentification");
		for (File file : example.listFiles()) {
			Files.copy(file.toPath(), new File(copy, file.getName()).toPath());
		}
		return new File(copy, "VehicleIdentification.ubf");
	}

	private static int observations(MultiEntityBayesianNetwork model) {
		return model.getDomainResidentNodes().stream().mapToInt(node -> node.getRandomVariableFindingList().size()).sum();
	}

	/**
	 * A link to the ontology is no step of <i>Undo</i>: taking back a later step of the same node leaves it, and the file has
	 * what the screen shows (#4794).
	 */
	@Test
	public void undoLeavesAChangedPropertyInTheSavedFile() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		File saved = folder.newFile("undone.ubf");
		on(() -> {
			MEBNEditor editor = editorIn(window);
			ResidentNode speed = model(window).getDomainResidentNode("Speed");
			String table = speed.getTableFunction();
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model(window), speed, IRI.create(LINK));
			assertTrue(editor.getPartHost().editNode(speed, "distribution", null,
					() -> speed.setTableFunction("// another"), "Done."));
			editor.getCanvas().undo();
			assertEquals(table, speed.getTableFunction());
			window.getIO().save(saved, window.getPersistingGraph());
		});
		assertEquals(IRI.create(LINK), property(model(open(saved))));
	}

	@Test
	public void aModelOfMebnStaysInMebnsOwnFormat() throws Exception {
		MEBNEditorWindow window = open(STAR_TREK);
		assertFalse(model(window).getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator);
		File saved = folder.newFile("trek.ubf");
		on(() -> window.getIO().save(saved, window.getPersistingGraph()));
		assertTrue(UbfIO.readDeclaredUbfVersion(saved) < 2);
	}

	/**
	 * The classic editor's window that this one opens saves in the file's format without a question (#2218): after
	 * <i>Open in the classic editor</i>, and when a model needs the classic editor. It is saved as the main window saves.
	 */
	@Test
	public void theClassicEditorsWindowKeepsTheFormat() throws Exception {
		MEBNEditorWindow button = open(VEHICLES);
		MEBNEditorWindow needs = empty();
		File first = folder.newFile("button.ubf"), second = folder.newFile("needs.ubf");
		on(() -> {
			saveAndClose(button.classicWindow(), first);
			Graph loaded = needs.getIO().load(VEHICLES);
			MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) loaded;
			MFrag mfrag = new MFrag("Trip_MFrag", model);
			model.addDomainMFrag(mfrag);
			mfrag.addResidentNode(new DecisionModelOpensInClassicEditorTest.ClassicOnlyNode("Go", mfrag));
			// the classic window draws the current MFrag, and can draw only nodes of plug-ins that are installed
			model.setCurrentMFrag(model.getDomainMFragList().get(0));
			saveAndClose((MEBNNetworkWindow) needs.open(model, VEHICLES), second);
		});
		DecisionModelOpensInClassicEditorTest.closeMessages();
		assertEquals(2, UbfIO.readDeclaredUbfVersion(first), 0);
		assertEquals(2, UbfIO.readDeclaredUbfVersion(second), 0);
	}

	private static void saveAndClose(MEBNNetworkWindow classic, File file) throws Exception {
		try {
			classic.getIO().save(file, classic.getPersistingGraph()); // two formats write .ubf: no question
		} finally {
			classic.dispose();
		}
	}

	/** As the readers of plug-ins that are older than UbfIO's rule about versions. */
	public static class OldReader extends UbfIO {
	}

	@Test
	public void whenTwoFormatsClaimAFileTheUserChooses() throws Exception {
		File descriptor = new File(plugins, "old/plugin.xml");
		assertTrue(descriptor.getParentFile().mkdir());
		Files.write(descriptor.toPath(), ("<?xml version=\"1.0\"?><!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
				+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\"><plugin id=\"old\" version=\"1.0.0\"><requires>"
				+ "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\" match=\"compatible\"/><import plugin-id=\"unbbayes.prs.mebn\"/></requires><extension plugin-id=\"unbbayes.prs.mebn\" point-id=\"MEBNIO\" "
				+ "id=\"Old\"><parameter id=\"class\" value=\"" + OldReader.class.getName()
				+ "\"/><parameter id=\"name\" value=\"Old\"/></extension></plugin>").getBytes("UTF-8"));
		publish();
		List<String> offered = new ArrayList<String>();
		String[] answer = {"Old"};
		on(() -> {
			MEBNEditorWindow asks = new MEBNEditorWindow(new MultiEntityBayesianNetwork("Model"), holder) {
				@Override
				OpenAs.Question question() {
					return (text, formats) -> {
						formats.forEach(one -> offered.add(one.getName()));
						return formats.stream().filter(one -> one.getName().equals(answer[0])).findFirst().orElse(null);
					};
				}
			};
			windows.add((MEBNEditorWindow) asks.openFile(STAR_TREK));
			assertEquals(new HashSet<String>(Arrays.asList("Old", "UnBBayes File")), new HashSet<String>(offered));
			windows.get(0).getIO().save(folder.newFile("again.ubf"), windows.get(0).getPersistingGraph()); // no question
			offered.clear();
			windows.add((MEBNEditorWindow) asks.openFile(STAR_TREK));
			assertTrue("the choice was remembered: no question", offered.isEmpty());
			ReaderChoices.askAgain(STAR_TREK); // as File > Open as does
			answer[0] = null; // the user cancels
			assertNull(asks.openFile(STAR_TREK));
		});
	}

	/** The main window asks then, and saves with the chosen format alone; the window's own part has to be done all the same. */
	@Test
	public void aNewModelAsksForItsFormatOnce() throws Exception {
		File saved = folder.newFile("new.ubf");
		on(() -> {
			MEBNEditorWindow window = empty();
			windows.add(window);
			List<BaseIO> offered = null;
			try {
				window.getIO().save(saved, window.getPersistingGraph());
			} catch (MoreThanOneCompatibleIOException e) {
				offered = e.getIOs();
			}
			assertNotNull(offered);
			assertEquals(2, offered.size());
			BaseIO mebns = offered.stream().filter(one -> one.getName().equals("UnBBayes File")).findFirst().get();
			mebns.save(saved, window.getPersistingGraph());
			long first = saved.length();
			assertTrue(first > 0);
			window.getIO().save(saved, window.getPersistingGraph()); // doesn't ask again
		});
	}

	/** Saves a model in the format that the user chooses when the window asks. @return whether it asked */
	private static boolean save(MEBNEditorWindow window, File file, boolean mebnsOwn) throws Exception {
		try {
			window.getIO().save(file, window.getPersistingGraph());
			return false;
		} catch (MoreThanOneCompatibleIOException e) {
			e.getIOs().stream().filter(one -> one.getName().equals("UnBBayes File") == mebnsOwn).findFirst().get()
					.save(file, window.getPersistingGraph());
			return true;
		}
	}

	/** PR-OWL 2 can't keep every condition. Its message says to save as a "UnBBayes File", so the next save has to offer that. */
	@Test
	public void aRefusedSaveLetsTheUserChooseAnotherFormat() throws Exception {
		File first = folder.newFile("first.ubf"), other = new File(folder.getRoot(), "other.ubf");
		on(() -> {
			MEBNEditorWindow window = empty();
			windows.add(window);
			MultiEntityBayesianNetwork model = model(window);
			ModelController edits = new ModelController(model);
			MFrag mfrag = new MFrag("Ship_MFrag", model);
			model.addDomainMFrag(mfrag);
			ObjectEntity ship = model.getObjectEntityContainer().createObjectEntity("Starship");
			OrdinaryVariable s = new OrdinaryVariable("s", ship.getType(), mfrag);
			mfrag.addOrdinaryVariable(s);
			ResidentNode own = new ResidentNode("IsOwnStarship", mfrag);
			mfrag.addResidentNode(own);
			own.addArgument(s, true);
			edits.addBooleanAsPossibleValue(own);
			own.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			assertTrue("a new model asks", save(window, first, false));
			assertFalse("and then keeps its format", save(window, first, false));

			ResidentNodePointer pointer = new ResidentNodePointer(own, null);
			pointer.addOrdinaryVariable(s, 0);
			BuiltInRVEqualTo equalTo = new BuiltInRVEqualTo();
			NodeFormulaTree isTrue = new NodeFormulaTree(equalTo.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equalTo);
			isTrue.setMnemonic(equalTo.getMnemonic());
			isTrue.addChild(new NodeFormulaTree("IsOwnStarship", EnumType.OPERAND, EnumSubType.NODE, pointer));
			isTrue.addChild(new NodeFormulaTree("true", EnumType.OPERAND, EnumSubType.ENTITY, own.getPossibleValueByName("true").getState()));
			ContextNode condition = new ContextNode("CX1", mfrag);
			mfrag.addContextNode(condition);
			condition.setFormulaTree(isTrue);
			String written = condition.getFormula();
			try {
				window.getIO().save(first, model);
				fail("PR-OWL 2 can't keep the condition");
			} catch (IOException e) {
				assertFalse(e instanceof MoreThanOneCompatibleIOException);
				assertTrue(e.getMessage(), e.getMessage().contains("CX1"));
			}
			assertTrue("still unsaved", window.hasUnsavedChanges());
			assertTrue("asks again", save(window, other, true));
			assertFalse(window.hasUnsavedChanges());
			assertFalse("the new choice stays", save(window, other, true));
			MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(other);
			assertNotNull(opened.getObjectEntityContainer().getObjectEntityByName("Starship"));
			assertEquals(written, opened.getMFragByName("Ship_MFrag").getContextNodeList().get(0).getFormula());
		});
	}

	private static List<String> tabs(Container in) {
		List<String> names = new ArrayList<String>();
		for (Component one : in.getComponents()) {
			if (one instanceof AbstractButton && one.getName() != null && one.getName().startsWith(PROWL2)) {
				names.add(one.getName());
			}
			if (one instanceof Container) {
				names.addAll(tabs((Container) one));
			}
		}
		return names;
	}

	/** Saving puts it in an ontology, and PR-OWL 2's tabs are for models in one. */
	@Test
	public void aNewModelSavedAsPrOwl2HasItsTabs() throws Exception {
		File saved = folder.newFile("becomes.ubf");
		on(() -> {
			MEBNEditorWindow window = empty();
			windows.add(window);
			assertEquals(Collections.emptyList(), tabs(window));
			try {
				window.getIO().save(saved, window.getPersistingGraph());
				fail("two formats fit");
			} catch (MoreThanOneCompatibleIOException e) {
				e.getIOs().stream().filter(one -> !one.getName().equals("UnBBayes File")).findFirst().get()
						.save(saved, window.getPersistingGraph());
			}
			assertEquals(3, tabs(window).size());
			assertFalse(window.hasUnsavedChanges());
			List<Component> before = components(window);
			window.getIO().save(saved, window.getPersistingGraph());
			assertEquals("the tabs aren't made again without a reason", before, components(window));

			MultiEntityBayesianNetwork model = model(window);
			MFrag mfrag = new MFrag("Things_MFrag", model);
			model.addDomainMFrag(mfrag);
			ResidentNode node = new ResidentNode("Thing", mfrag);
			mfrag.addResidentNode(node);
			window.getIO().save(saved, model);
			assertFalse(window.hasUnsavedChanges());
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, IRI.create(LINK));
			assertTrue("only a link", window.hasUnsavedChanges());
			window.getIO().save(saved, model);
			assertFalse(window.hasUnsavedChanges());
		});
	}

	private static List<Component> components(Container in) {
		List<Component> all = new ArrayList<Component>();
		for (Component one : in.getComponents()) {
			all.add(one);
			if (one instanceof Container) {
				all.addAll(components((Container) one));
			}
		}
		return all;
	}

	@Test
	public void theModelKeepsItsFormatWhenThePlugInsAreReloaded() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		File saved = folder.newFile("reloaded.ubf");
		on(() -> {
			((ModelFormats) window.getIO()).reloadPlugins();
			window.getIO().save(saved, window.getPersistingGraph());
		});
		assertEquals(2, UbfIO.readDeclaredUbfVersion(saved), 0);
	}

	private void publishWithoutProwl2() throws Exception {
		plugins = folder.newFolder("fewer");
		copy(new File("../../plugins/unbbayes.core/plugin.xml"), "core");
		copy(new File("../unbbayes.prs.mebn/plugins/unbbayes.prs.mebn/plugin.xml"), "mebn");
		copy(new File(MODULE, "plugins/unbbayes.io.mebn.UbfIO/plugin.xml"), "ubf");
		publish();
	}

	/** As above, but the save before the reload failed, so the next one asks. With one format in the list it didn't, and wrote that one. */
	@Test
	public void theModelsFormatCanBeChosenAfterAFailedSaveWhenItsPlugInIsGone() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		File saved = folder.newFile("failed.ubf");
		on(() -> window.getIO().save(saved, model(window)));
		publishWithoutProwl2();
		on(() -> {
			ModelFormats formats = (ModelFormats) window.getIO();
			try {
				formats.save(new File(folder.getRoot(), "no such folder/model.ubf"), model(window));
				fail("there is no such folder");
			} catch (IOException e) {
				assertFalse("the save fails, it doesn't ask", e instanceof MoreThanOneCompatibleIOException);
			}
			formats.setUnbbayesPluginContextHolder(holder);
			for (int time = 0; time < 2; time++) {
				formats.reloadPlugins();
				assertEquals(2, formats.getDelegators().size());
			}
			assertTrue("it asks", save(window, saved, false));
			assertEquals(2, UbfIO.readDeclaredUbfVersion(saved), 0);
			assertFalse("and then keeps the format", save(window, saved, false));
		});
	}

	/** The model's plug-in is gone after a reload. Saving in the format that is left would lose what only PR-OWL 2 keeps, without a word. */
	@Test
	public void theModelKeepsItsFormatWhenItsPlugInIsGone() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		File saved = folder.newFile("gone.ubf");
		on(() -> window.getIO().save(saved, model(window)));
		publishWithoutProwl2();
		on(() -> {
			ModelFormats formats = (ModelFormats) window.getIO();
			formats.setUnbbayesPluginContextHolder(holder);
			for (int time = 0; time < 2; time++) {
				formats.reloadPlugins();
				assertEquals("the format that is left, and the model's own", 2, formats.getDelegators().size());
				formats.save(saved, model(window));
				assertEquals(2, UbfIO.readDeclaredUbfVersion(saved), 0);
			}
			assertTrue("and a new model has the other one", ((ModelFormats) empty().getIO()).getDelegators().size() == 1);
		});
	}

	/** Before, closing the window after one of these lost it without a question. */
	@Test
	public void aLinkAndAnImportAreUnsavedChanges() throws Exception {
		MEBNEditorWindow window = open(VEHICLES);
		MultiEntityBayesianNetwork model = model(window);
		File saved = folder.newFile("changes.ubf");
		File other = folder.newFile("other.owl");
		Files.write(other.toPath(), ("<?xml version=\"1.0\"?><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
				+ "xmlns:owl=\"http://www.w3.org/2002/07/owl#\"><owl:Ontology rdf:about=\"http://example.org/other\"/></rdf:RDF>").getBytes("UTF-8"));
		on(() -> {
			assertFalse(window.hasUnsavedChanges());
			ResidentNode speed = model.getDomainResidentNode("Speed");
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, speed, IRI.create(LINK));
			assertTrue("a link", window.hasUnsavedChanges());
			window.getIO().save(saved, model);
			assertFalse(window.hasUnsavedChanges());
			IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, speed.getArgumentList().get(0), IRI.create(LINK));
			assertTrue("an argument", window.hasUnsavedChanges());
			window.getIO().save(saved, model);
			assertFalse(window.hasUnsavedChanges());
			URI address = other.toURI();
			new OWLImportTreePanelBuilder().addOWLImportDeclarationToOntology(
					((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee(), address);
			assertTrue("an import", window.hasUnsavedChanges());
		});
	}
}
