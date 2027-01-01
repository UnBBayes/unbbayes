package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.prefs.Preferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFileChooser;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;

/** The side bar's <i>Evidence</i> tab, its inspector, and the <i>Knowledge base</i> button with its menu (#2879). */
public class EvidenceTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");
	private static final File SITUATION = new File(FOLDER, "KnowledgeBase_Situation1.plm");

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private final List<String> asked = new ArrayList<>(), warned = new ArrayList<>();
	private boolean answer = true;

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		model = new UbfIO().loadMebn(new File(FOLDER, "StarTrek.ubf"));
		remembered = EvidenceFiles.remembered;
		EvidenceFiles.remembered = Preferences.userRoot().node("unbbayes-test-evidence-window");
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setConfirm(question -> {
				asked.add(question);
				return answer;
			});
			editor.setWarn(warned::add);
			editor.setSize(1280, 700);
			layOut(editor);
			editor.getSideBar().setSelectedIndex(3);
		});
	}

	/** The user's own record of evidence files, put back after each test. */
	private Preferences remembered;

	@After
	public void forgetTheFiles() throws Exception {
		if (remembered != null) {
			Preferences mine = EvidenceFiles.remembered;
			EvidenceFiles.remembered = remembered; // first: nothing reads a removed node
			mine.removeNode();
		}
	}

	/** PowerLoom is one for the whole program. */
	@After
	public void emptyTheKnowledgeBase() throws Exception {
		if (editor != null && editor.getController().getModelController().getKnowledgeBaseInUse() instanceof PowerLoomKB) {
			on(() -> editor.getController().getModelController().clearKnowledgeBase());
		}
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		}
		if (failed[0] != null) {
			throw (Exception) failed[0];
		}
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static List<Component> all(Container parent, String name) {
		List<Component> found = new ArrayList<>();
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				found.add(child);
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, name));
			}
		}
		return found;
	}

	private Component part(String name) {
		List<Component> found = all(editor.getInspector(), name);
		return found.isEmpty() ? null : found.get(0);
	}

	private static void press(Component button) {
		assertNotNull(button);
		assertTrue(button.isEnabled());
		((AbstractButton) button).doClick(0);
	}

	private void choose(String item) {
		press(all(editor.knowledgeBaseMenu(), item).get(0));
	}

	private ResidentNode node(String name) {
		return model.getDomainResidentNode(name);
	}

	private void select(ResidentNode node) {
		RowTree tree = editor.getEvidenceTree().getTree();
		for (int i = 0; i < tree.getRowCount(); i++) {
			if (RowTree.elementOf(tree.getPathForRow(i)) == node) {
				tree.setSelectionRow(i);
				return;
			}
		}
		throw new AssertionError("no row for " + node);
	}

	private void load(File file) {
		editor.getKnowledgeBase().setChoose((chooser, toLoad) -> file);
		choose("loadEvidence");
	}

	private Header.CutButton button() {
		return (Header.CutButton) all(editor, "knowledgeBase").get(0);
	}

	private String line() {
		return editor.knowledgeBaseMenu().getAccessibleContext().getAccessibleDescription();
	}

	@Test
	public void aLoadReportsInTheStatusLineAndTheTabHasTheCounts() throws Exception {
		on(() -> {
			assertEquals("", editor.getEvidenceTree().getTree().count(node("StarshipClass")));
			load(SITUATION);
		});
		on(() -> {
			assertEquals("Knowledge base loaded: 16 entities, 36 observations.", editor.getStatus().getText());
			assertFalse("a file has them", editor.hasUnsavedEvidence());
			assertTrue("no dialog", warned.isEmpty() && asked.isEmpty());
			assertEquals("Knowledge base: 36 observations", button().getText());
			assertEquals("16 entities, 36 observations\nFrom KnowledgeBase_Situation1.plm", line());
			assertEquals("2", editor.getEvidenceTree().getTree().count(node("StarshipClass")));
			assertEquals("StarshipClass(st), 2 observations", editor.getEvidenceTree().getTree().spoken(node("StarshipClass")));
			load(SITUATION);
		});
		on(() -> {
			assertEquals("the same file adds nothing", "Knowledge base: 36 observations", button().getText());
			select(node("StarshipClass"));
		});
		on(() -> {
			assertEquals("StarshipClass(st)", editor.getInspector().getTitle());
			assertEquals(2, all(editor.getInspector(), "observation").size());
		});
	}

	private File changed(String from, String to, String... more) throws Exception {
		String text = new String(Files.readAllBytes(SITUATION.toPath()), StandardCharsets.UTF_8);
		assertTrue(from, text.contains(from));
		File file = new File(folder.getRoot(), "other.plm");
		Files.write(file.toPath(), (text.replace(from, to) + "\n" + String.join("\n", more)).getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static List<String> cells(LoadDialog dialog, String name) {
		JTable table = (JTable) all(dialog.getContentPane(), name).get(0);
		List<String> rows = new ArrayList<>();
		for (int row = 0; row < table.getRowCount(); row++) {
			List<String> cells = new ArrayList<>();
			for (int column = 0; column < table.getColumnCount(); column++) {
				cells.add(String.valueOf(table.getValueAt(row, column)));
			}
			rows.add(String.join(" | ", cells));
		}
		return rows;
	}

	private String classOf(String ship) {
		List<String> found = new ArrayList<>();
		for (RandomVariableFinding one : node("StarshipClass").getRandomVariableFindingList()) {
			if (one.getArguments()[0].getName().equals(ship)) {
				found.add(one.getState().getName());
			}
		}
		return String.join(" and ", found);
	}

	/** #3388: the second value was added beside the first one, and the status line said that all was well. */
	@Test
	public void aLoadAsksOnceWhichValuesWin() throws Exception {
		File other = changed("(STARSHIPCLASS ST2) WARBIRD", "(STARSHIPCLASS ST2) FRIGATE", "(ASSERT (STARSHIP_LABEL ST8))");
		on(() -> load(SITUATION));
		List<LoadDialog> shown = new ArrayList<>();
		String[] button = {"cancel"};
		on(() -> {
			editor.setShowDialog(dialog -> {
				shown.add(dialog);
				assertEquals("Loading other.plm\u2026", editor.getStatus().getText());
				assertEquals("the model waits for the answer", "WarBird", classOf("ST2"));
				assertEquals("keepHere", dialog.getRootPane().getDefaultButton().getName());
				press(all(dialog.getContentPane(), button[0]).get(0));
			});
			load(other);
			LoadDialog question = shown.get(0);
			assertEquals(Arrays.asList("StarshipClass(ST2) | WarBird | Frigate"), cells(question, "clashes"));
			assertEquals("1 observation has another value in the file. Which values do you want? The other 35 observations in other.plm "
					+ "are loaded either way. Using the file's values replaces the ones here. This can't be undone.",
					question.getAccessibleContext().getAccessibleDescription());
			assertEquals("Cancel loads nothing", "WarBird", classOf("ST2"));
			assertNull(model.getObjectEntityContainer().getEntityInstanceByName("ST8"));
			assertEquals("Knowledge base loaded: 16 entities, 36 observations.", editor.getStatus().getText());
			assertEquals("16 entities, 36 observations\nFrom KnowledgeBase_Situation1.plm", line());

			button[0] = "keepHere";
			load(other);
			assertEquals("WarBird", classOf("ST2"));
			assertNotNull("the rest is loaded", model.getObjectEntityContainer().getEntityInstanceByName("ST8"));
			assertEquals("Knowledge base loaded: 17 entities, 36 observations.", editor.getStatus().getText());

			button[0] = "useFile";
			load(other);
			assertEquals("Frigate", classOf("ST2"));
			assertEquals(3, shown.size());
			load(other);
			assertEquals("the same values again are no question", 3, shown.size());
		});
	}

	@Test
	public void theQuestionShowsUncertainEvidence() throws Exception {
		on(() -> {
			load(SITUATION);
			ResidentNode node = node("StarshipClass");
			RandomVariableFinding known = node.getRandomVariableFindingList().stream()
					.filter(one -> one.getArguments()[0].getName().equals("ST2")).findFirst().get();
			Map<Entity, Double> numbers = new LinkedHashMap<>();
			numbers.put(known.getState(), 70d);
			node.removeRandomVariableFinding(known);
			node.addRandomVariableFinding(new RandomVariableFinding(node, known.getArguments(),
					new UncertainEvidence("uncertain", node, numbers, false), model));
			editor.setShowDialog(dialog -> {
				assertEquals(Arrays.asList("StarshipClass(ST2) | uncertain | WarBird"), cells(dialog, "clashes"));
				JTable table = (JTable) all(dialog.getContentPane(), "clashes").get(0);
				assertEquals("How probable each state should be in the answer: WarBird 70%",
						((JComponent) table.prepareRenderer(table.getCellRenderer(0, 1), 0, 1)).getToolTipText());
			});
			load(SITUATION);
			assertEquals("closing it is Cancel", 1, node.getRandomVariableFindingList().stream().filter(Evidence::isUncertain).count());
		});
	}

	/** #3388: the reason went only to the console. */
	@Test
	public void whatWasNotLoadedIsCountedAndListed() throws Exception {
		File other = changed("(STARSHIPCLASS ST1) FREIGHTER", "(STARSHIPCLASS ST1) TUGBOAT",
				"(ASSERT (= (OPERATORSPECIES ST3) UNKNOWN))", "(ASSERT (ISOWNSTARSHIP ST1 ST2))", "(ASSERT (CLOAKMODE ST77))");
		on(() -> {
			List<LoadDialog> shown = new ArrayList<>();
			editor.setShowDialog(shown::add);
			load(other);
			assertEquals("Knowledge base loaded: 17 entities, 36 observations. 3 weren't loaded.", editor.getStatus().getText());
			assertTrue("no question", shown.isEmpty());
			AbstractButton show = (AbstractButton) all(editor.getStatus(), "statusAction").get(0);
			assertEquals("Show", show.getText());
			press(show);
			List<String> rows = cells(shown.get(0), "problems");
			assertEquals(4, rows.size());
			assertTrue(rows.get(0), rows.get(0).matches("\\d+ \\| StarshipClass\\(ST1\\) = TUGBOAT: not one of its states"));
			assertTrue(rows.get(1), rows.get(1).endsWith("= UNKNOWN: the knowledge base can't store the value UNKNOWN"));
			assertTrue(rows.get(2), rows.get(2).endsWith("IsOwnStarship takes 1 argument, not 2"));
			assertTrue(rows.get(3), rows.get(3).endsWith("| ST77 was added: no line declares it"));
			assertTrue("the list can be opened again", show.isVisible());
			assertEquals("What to check in other.plm", shown.get(0).getTitle());
			JTable table = (JTable) all(shown.get(0).getContentPane(), "problems").get(0);
			for (int row = 0; row < table.getRowCount(); row++) {
				JComponent reason = (JComponent) table.prepareRenderer(table.getCellRenderer(row, 1), row, 1);
				assertTrue("not cut: " + rows.get(row), reason.getPreferredSize().width <= table.getColumnModel().getColumn(1).getPreferredWidth());
			}
			assertEquals("Tab leaves the table", KeyboardFocusManager.getCurrentKeyboardFocusManager()
					.getDefaultFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS),
					table.getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS));
		});
	}

	/** #3264, #3498: a refused entity was said to be a refused value, and two names that are one here went without a word. */
	@Test
	public void theListSaysWhatIsWrongWithAName() throws Exception {
		File other = changed("(ASSERT (STARSHIP_LABEL ST0))", "(ASSERT (STARSHIP_LABEL ST0))",
				"(ASSERT (STARSHIP_LABEL |Old One|))", "(ASSERT (STARSHIP_LABEL |old one|))", "(ASSERT (CLOAKMODE UNKNOWN))", "(ASSERT (STARSHIP_LABEL ?7))");
		on(() -> {
			FindingsLoad load = editor.getController().getModelController().readFindings(other);
			String[][] ends = {{"| Old One and old one are one entity here: their names differ only in capitals",
					": the knowledge base can't store an entity called UNKNOWN",
					": a name that starts with ? is a variable, so the line wasn't loaded"},
					{"| Old One e old one s\u00e3o uma s\u00f3 entidade aqui: os nomes s\u00f3 diferem em mai\u00fasculas e min\u00fasculas",
							": a base de conhecimento n\u00e3o aceita uma entidade chamada UNKNOWN",
							": um nome que come\u00e7a com ? \u00e9 uma vari\u00e1vel, ent\u00e3o a linha n\u00e3o foi carregada"}};
			for (int language = 0; language < 2; language++) {
				Words words = new Words(language == 0 ? Locale.ENGLISH : new Locale("pt"));
				LoadDialog list = LoadDialog.problems(null, words, load.getProblems(), "other.plm", text -> { });
				String rows = String.join("\n", cells(list, "problems")) + "\n";
				for (String end : ends[language]) {
					assertTrue(end + " in " + rows, rows.contains(end + "\n"));
				}
				list.dispose();
			}
		});
	}

	@Test
	public void copyGivesTheListAsText() throws Exception {
		File other = changed("(STARSHIPCLASS ST1) FREIGHTER", "(STARSHIPCLASS ST1) TUGBOAT");
		on(() -> {
			FindingsLoad load = editor.getController().getModelController().readFindings(other);
			List<String> copied = new ArrayList<>();
			LoadDialog list = LoadDialog.problems(null, new Words(new Locale("pt")), load.getProblems(), "other.plm", copied::add);
			press(all(list.getContentPane(), "copy").get(0));
			assertEquals(1, copied.size());
			assertTrue(copied.get(0), copied.get(0).endsWith("\tStarshipClass(ST1) = TUGBOAT: n\u00e3o \u00e9 um dos estados do n\u00f3"));
			list.dispose();
		});
	}

	@Test
	public void aFileThatStopsMakingSenseSaysWhere() throws Exception {
		File other = changed("(ASSERT (STARSHIP_LABEL ST0))", "(ASSERT (STARSHIP_LABEL ST0)");
		on(() -> {
			int before = model.getObjectEntityContainer().getListEntityInstances().size();
			load(other);
			assertEquals(1, warned.size());
			assertTrue(warned.get(0), warned.get(0).matches(
					"other\\.plm couldn't be read: it stops making sense at line \\d+\\. Nothing was loaded\\."));
			assertEquals("nothing was loaded", before, model.getObjectEntityContainer().getListEntityInstances().size());
		});
	}

	/** A question would fail later, when the knowledge base gets it. */
	@Test
	public void aValueThatTheKnowledgeBaseRefusesIsNotAdded() throws Exception {
		on(() -> {
			load(SITUATION);
			ResidentNode node = node("OperatorSpecies");
			Evidence evidence = new Evidence(editor.getController().getModelController(), null, new Words(Locale.ENGLISH));
			List<ObjectEntityInstance> ship = Arrays.asList(model.getObjectEntityContainer().getEntityInstanceByName("ST3"));
			assertEquals("The knowledge base can't store the value Unknown, so nothing was added.",
					evidence.add(node, ship, node.getPossibleValueByName("Unknown").getState()));
			assertTrue(node.getRandomVariableFindingList().isEmpty());
			assertNull(evidence.add(node, ship, node.getPossibleValueByName("Friend").getState()));
		});
	}

	@Test
	public void clearingAsksFirstAndSaysItCantBeUndone() throws Exception {
		on(() -> load(SITUATION));
		on(() -> {
			answer = false;
			choose("clearEvidence");
			assertEquals(Arrays.asList("Clear all evidence and entities? This can't be undone."), asked);
			assertEquals("the answer was no", "Knowledge base: 36 observations", button().getText());
			answer = true;
			choose("clearEvidence");
		});
		on(() -> {
			assertEquals("Knowledge base: empty", button().getText());
			assertEquals("no entities, no observations", line());
			assertFalse("nothing is left to clear", all(editor.knowledgeBaseMenu(), "clearEvidence").get(0).isEnabled());
			assertTrue(model.getObjectEntityContainer().getListEntityInstances().isEmpty());
		});
	}

	/** #3865: the status said that the evidence was saved, and the old file was empty. The message is the one for a model. */
	@Test
	public void evidenceThatCantBeWrittenGivesTheReason() throws Exception {
		on(() -> load(SITUATION));
		File named = new File(new File(folder.getRoot(), "gone"), "mine.plm"); // there is no such folder
		on(() -> {
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> named);
			choose("saveEvidence");
			assertEquals(1, warned.size());
			assertTrue(warned.get(0), warned.get(0).contains("mine.plm") && !warned.get(0).contains("Exception"));
			assertFalse(editor.getStatus().getText(), editor.getStatus().getText().contains("saved"));
		});
	}

	@Test
	public void evidenceIsSavedAndLoadedAgain() throws Exception {
		on(() -> load(SITUATION));
		File named = new File(folder.getRoot(), "mine"), file = new File(folder.getRoot(), "mine.plm");
		on(() -> {
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> named);
			choose("saveEvidence");
			assertTrue("it gets the ending", file.isFile());
			assertEquals("Evidence saved in mine.plm.", editor.getStatus().getText());
			assertTrue(asked.isEmpty());
			Files.write(file.toPath(), "old".getBytes(StandardCharsets.UTF_8));
			answer = false;
			choose("saveEvidence");
			assertEquals(Arrays.asList("Replace mine.plm?"), asked);
			assertEquals("old", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
			answer = true;
			choose("saveEvidence");
			choose("clearEvidence");
			load(file);
		});
		on(() -> assertEquals("Knowledge base: 36 observations", button().getText()));
	}

	/** Evidence that a file has isn't missing: after it was loaded from one, and after it was saved in one (#5022). */
	@Test
	public void savingTheModelSaysNothingAboutEvidenceThatAFileHas() throws Exception {
		ResidentNode node = node("StarshipClass");
		File saved = new File(folder.getRoot(), "added.plm");
		on(() -> select(node));
		on(() -> {
			press(part("addObservation"));
			editor.modelSaved();
			assertEquals("Model saved. 1 observation isn't in the file.", editor.getStatus().getText());
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> saved);
			choose("saveEvidence");
			editor.modelSaved();
			assertFalse(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Model saved."));
			choose("clearEvidence");
			load(saved);
		});
		on(() -> {
			assertEquals("Knowledge base: 1 observation", button().getText());
			editor.modelSaved();
			assertFalse(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Model saved."));
		});
		on(() -> {
			choose("clearEvidence");
			load(SITUATION); // a file that this model never wrote
		});
		on(() -> {
			editor.modelSaved();
			assertFalse(editor.getStatus().getText(), editor.getStatus().getText().startsWith("Model saved."));
		});
	}

	@Test
	public void whatFailsIsSaidAndNoFileChosenDoesNothing() throws Exception {
		on(() -> {
			String before = editor.getStatus().getText();
			load(null);
			assertEquals("no file, so nothing is said", before, editor.getStatus().getText());
			load(new File(folder.getRoot(), "missing.plm"));
			assertEquals(1, warned.size());
			assertTrue(warned.get(0), warned.get(0).startsWith("The evidence couldn't be loaded: "));
			assertFalse(warned.get(0).contains("\n"));
		});
	}

	@Test
	public void aBusyEngineIsSaidAndNothingChanges() throws Exception {
		on(() -> load(SITUATION));
		EngineLock.Hold hold = EngineLock.getInstance().acquireNow("another model");
		try {
			on(() -> choose("clearEvidence"));
		} finally {
			hold.close();
		}
		on(() -> {
			assertTrue(editor.getStatus().getText(), editor.getStatus().getText().contains("another model"));
			assertEquals("Knowledge base: 36 observations", button().getText());
		});
	}

	@Test
	public void anObservationIsAddedOnceAndRemoved() throws Exception {
		ResidentNode node = node("StarshipClass");
		on(() -> select(node));
		on(() -> {
			assertTrue(part("evidenceNone").isVisible());
			JComboBox<?> ship = (JComboBox<?>) part("argument"), value = (JComboBox<?>) part("value");
			assertEquals("ST0", ((Entity) ship.getItemAt(0)).getName());
			assertEquals("st \u00b7 Starship", ((JLabel) ship.getParent().getComponent(0)).getText());
			ship.setSelectedIndex(3);
			value.setSelectedIndex(1);
			press(part("addObservation"));
			assertEquals(1, node.getRandomVariableFindingList().size());
		});
		RandomVariableFinding first = node.getRandomVariableFindingList().get(0);
		// without the entity's type, which its toString writes (#4757)
		String added = "StarshipClass(" + first.getArguments()[0].getName() + ") = " + first.getState().getName();
		on(() -> {
			assertEquals("Added " + added + ".", editor.getStatus().getText());
			assertEquals("Knowledge base: 1 observation", button().getText());
			assertEquals("the choice stays", 3, ((JComboBox<?>) part("argument")).getSelectedIndex());
			((JComboBox<?>) part("value")).setSelectedIndex(0);
			assertTrue("closing asks about it", editor.hasUnsavedEvidence());
			editor.modelSaved(); // File > Save writes no observation (#5022)
			assertEquals("Model saved. 1 observation isn't in the file.", editor.getStatus().getText());
			press(part("addObservation"));
			assertEquals("one value for the same entity", 1, node.getRandomVariableFindingList().size());
			assertTrue(part("evidenceProblem").isVisible());
			assertTrue(((JTextArea) part("evidenceProblem")).getText().startsWith("ST3 already has the value "));
			press(part("removeObservation"));
		});
		on(() -> {
			assertTrue(node.getRandomVariableFindingList().isEmpty());
			assertEquals("Removed " + added + ".", editor.getStatus().getText());
			assertFalse("as it was opened", editor.hasUnsavedEvidence());
			editor.modelSaved();
			assertEquals("nothing is left out, so nothing more is said", "Removed " + added + ".", editor.getStatus().getText());
			assertTrue(part("evidenceNone").isVisible());
		});
	}

	@Test
	public void absurdIsNoValueAndATypeWithoutEntitiesIsNamed() throws Exception {
		on(() -> {
			select(node("ItExists"));
		});
		on(() -> {
			assertEquals("true and false", 2, ((JComboBox<?>) part("value")).getItemCount());
			assertTrue("also with a capital letter", new Evidence(editor.getController().getModelController(), null, null)
					.valuesOf(node("StarshipClass")).stream().noneMatch(one -> one.getName().equals("Absurd")));
			choose("clearEvidence");
		});
		on(() -> {
			assertFalse(part("addObservation").isEnabled());
			assertEquals("Starship has no entities yet. Add them in the Entities tab, or load evidence.",
					((JTextArea) part("evidenceProblem")).getText());
			// a triplestore's menu has no Load, so the form doesn't advise it
			Words words = new Words(Locale.ENGLISH);
			unbbayes.controller.mebn.ModelController commands = editor.getController().getModelController();
			EvidencePanel form = new EvidencePanel(node("ItExists"), words,
					new Evidence(commands, new Entities(commands, words), words), new EvidencePanel.Commands() {
						@Override
						public String add(ResidentNode node, List<ObjectEntityInstance> arguments, Entity value) {
							return null;
						}

						@Override
						public void remove(RandomVariableFinding observation) {
						}

						@Override
						public boolean loadsEvidence() {
							return false;
						}

						@Override
						public boolean allowsUncertain() {
							return false;
						}
					});
			assertEquals("Starship has no entities yet. Add them in the Entities tab.",
					((JTextArea) all(form, "evidenceProblem").get(0)).getText());
		});
	}

	/** Opens a node with the option on or off, as OK in the options does. */
	private void allowUncertain(boolean allowed) throws Exception {
		java.lang.reflect.Field field = MEBNEditor.class.getDeclaredField("classic");
		field.setAccessible(true);
		((ClassicViews) field.get(editor)).controller().setToIncludeSoftEvidences(allowed);
		((TabPanel) part("evidencePanel")).refresh();
	}

	private JComboBox<?> values() {
		return (JComboBox<?>) part("value");
	}

	private void type(String... percents) {
		List<Component> fields = all(editor.getInspector(), "percent");
		assertEquals(percents.length, fields.size());
		for (int i = 0; i < percents.length; i++) {
			((JTextField) fields.get(i)).setText(percents[i]);
		}
	}

	private String text(String name) {
		return part(name) instanceof JLabel ? ((JLabel) part(name)).getText() : ((JTextArea) part(name)).getText();
	}

	@Test
	public void uncertainEvidenceIsOfferedOnlyWithTheOption() throws Exception {
		on(() -> select(node("StarshipClass")));
		on(() -> {
			assertEquals("the values only", 5, values().getItemCount());
			assertFalse(part("uncertainForm").isVisible());
			allowUncertain(true);
			assertEquals(6, values().getItemCount());
			assertFalse("not chosen yet", part("uncertainForm").isVisible());
			assertTrue(part("addObservation").isEnabled());
			values().setSelectedIndex(5);
			assertTrue(part("uncertainForm").isVisible());
			assertFalse("no numbers yet", part("addObservation").isEnabled());
			allowUncertain(false);
			assertEquals(5, values().getItemCount());
			assertFalse(part("uncertainForm").isVisible());
			assertTrue(part("addObservation").isEnabled());
		});
	}

	@Test
	public void theNumbersDecideWhetherItCanBeAdded() throws Exception {
		on(() -> select(node("StarshipClass")));
		on(() -> {
			allowUncertain(true);
			values().setSelectedIndex(5);
			Component add = part("addObservation");
			assertEquals("Each state needs a number, 0 or more.", text("uncertainRatio"));
			type("40", "30", "20", "10", "");
			assertFalse("a field is empty", add.isEnabled());
			for (String wrong : new String[] { "-1", "x", "NaN", "1e3" }) {
				type("40", "30", "20", "10", wrong);
				assertFalse(wrong, add.isEnabled());
				assertEquals(wrong, "Each state needs a number, 0 or more.", text("uncertainRatio"));
			}
			type("0", "0", "0", "0", "0");
			assertFalse("all are 0", add.isEnabled());
			assertEquals("At least one number must be above 0.", text("uncertainRatio"));
			assertEquals(text("uncertainRatio"), part("uncertainLikelihood").getAccessibleContext().getAccessibleDescription());
			type("90", "80", "20", "10", "0");
			assertTrue("likelihoods needn't add up to 100", add.isEnabled());
			assertEquals("Only the ratio between the numbers matters.", text("uncertainRatio"));
			assertFalse(part("uncertainSum").isVisible());
			press(part("uncertainProbability"));
			assertFalse(add.isEnabled());
			assertTrue(part("uncertainSum").isVisible());
			assertEquals("Add up to 100% to continue. Now: 200%.", text("uncertainSum"));
			type("60", "40", "", "", "");
			assertFalse("the sum is 100%, but fields are empty", add.isEnabled());
			assertTrue(part("uncertainSum").isVisible());
			assertEquals("Each state needs a number, 0 or more.", text("uncertainSum"));
			assertEquals(text("uncertainSum"), part("uncertainProbability").getAccessibleContext().getAccessibleDescription());
			assertEquals("the other choice has its own line", "Only the ratio between the numbers matters.", text("uncertainRatio"));
			type("33.3", "33,3", "33.4", "0", "0");
			assertTrue("a comma is a decimal sign too", add.isEnabled());
			assertFalse(part("uncertainSum").isVisible());
			((TabPanel) part("evidencePanel")).refresh();
			assertEquals("a refresh keeps what was typed", "33.3", ((JTextField) part("percent")).getText());
		});
	}

	@Test
	public void anUncertainObservationIsShownAndRefusesASecondOne() throws Exception {
		ResidentNode node = node("StarshipClass");
		on(() -> select(node));
		on(() -> {
			allowUncertain(true);
			((JComboBox<?>) part("argument")).setSelectedIndex(3);
			values().setSelectedIndex(5);
			type("12.5", "50", "0", "0", "0");
			press(part("addObservation"));
		});
		on(() -> {
			assertEquals("Added uncertain evidence: StarshipClass(ST3).", editor.getStatus().getText());
			allowUncertain(false); // it stays
			Container row = (Container) part("observation");
			assertEquals("ST3:", ((JLabel) row.getComponent(0)).getText());
			JLabel value = (JLabel) row.getComponent(1);
			assertEquals("uncertain", value.getText());
			assertEquals("How often you would see this sign in each state: "
					+ "Cruiser 12.5%, Explorer 50%, Freighter 0%, Frigate 0%, WarBird 0%", value.getToolTipText());
			assertEquals(value.getToolTipText(), part("removeObservation").getAccessibleContext().getAccessibleDescription());
			assertEquals("Remove ST3: uncertain", part("removeObservation").getAccessibleContext().getAccessibleName());
			press(part("addObservation"));
			assertEquals("ST3 already has uncertain evidence. Remove it first.", text("evidenceProblem"));
			// one that the classic editor added
			node.getRandomVariableFindingList().clear();
			node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {
					(ObjectEntityInstance) ((JComboBox<?>) part("argument")).getItemAt(3) },
					new SoftEvidenceEntity("x", Arrays.asList(0f, 2f), false), model));
			((TabPanel) part("evidencePanel")).refresh();
			value = (JLabel) ((Container) part("observation")).getComponent(1);
			assertEquals("uncertain", value.getText());
			assertEquals("How probable each state should be in the answer: Absurd 0.0, Cruiser 2.0", value.getToolTipText());
			press(part("removeObservation"));
		});
		on(() -> {
			assertTrue(node.getRandomVariableFindingList().isEmpty());
			assertEquals("Removed uncertain evidence: StarshipClass(ST3).", editor.getStatus().getText());
		});
	}

	/** The engine reads the numbers by place; here an entity goes and another comes after they were typed. */
	@Test
	public void theNumbersStayWithTheirEntities() throws Exception {
		ModelController commands = editor.getController().getModelController();
		ResidentNode node = model.getDomainResidentNodes().stream().filter(one -> one.getTypeOfStates() == IResidentNode.OBJECT_ENTITY)
				.findFirst().get();
		Words words = new Words(Locale.ENGLISH);
		Entities entities = new Entities(commands, words);
		Evidence evidence = new Evidence(commands, entities, words);
		on(() -> {
			ObjectEntity type = (ObjectEntity) node.getPossibleValueLinkList().get(0).getState();
			while (type.getInstanceList().size() < 3) {
				assertNull(entities.addEntity(type, "EXTRA" + type.getInstanceList().size()));
			}
			List<Entity> all = evidence.valuesOf(node);
			Map<Entity, Double> percents = new LinkedHashMap<>();
			for (Entity one : all) {
				percents.put(one, 0d);
			}
			percents.put(all.get(1), 20d);
			percents.put(all.get(2), 60d);
			UncertainEvidence likelihood = new UncertainEvidence("uncertain", node, percents, true);
			UncertainEvidence probability = new UncertainEvidence("uncertain", node, percents, false);
			assertEquals("the largest is 1", 1 / 3f, numberOf(likelihood, node, all.get(1)), 1e-6f);
			assertEquals(1f, numberOf(likelihood, node, all.get(2)), 1e-6f);
			assertEquals("they add up to 1", .75f, numberOf(probability, node, all.get(2)), 1e-6f);
			node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[0], likelihood, model));
			assertEquals("0% isn't about it", 0, entities.observationsOf(all.get(0)));
			assertEquals(1, entities.observationsOf(all.get(1)));
			entities.delete(all.get(0));
			assertNull(entities.addEntity(type, "AAA"));
			assertEquals(1, node.getRandomVariableFindingList().size());
			assertEquals(1f, numberOf(likelihood, node, all.get(2)), 1e-6f);
			assertEquals(type.getInstanceList().size(), likelihood.getSoftEvidence().size());
			entities.delete(all.get(2));
			assertTrue("it was about that entity", node.getRandomVariableFindingList().isEmpty());
		});
	}

	private static float numberOf(UncertainEvidence evidence, ResidentNode node, Entity value) {
		return evidence.getSoftEvidence().get(node.getPossibleValueListIncludingEntityInstances().indexOf(value));
	}

	@Test
	public void savingSaysThatUncertainEvidenceIsLeftOut() throws Exception {
		on(() -> load(SITUATION));
		on(() -> select(node("StarshipClass")));
		File file = new File(folder.getRoot(), "rest.plm");
		on(() -> {
			allowUncertain(true);
			JComboBox<?> ship = (JComboBox<?>) part("argument");
			for (int i = 0; i < ship.getItemCount(); i++) { // the first ship without an observation
				ship.setSelectedIndex(i);
				values().setSelectedIndex(5);
				type("1", "2", "3", "4", "5");
				press(part("addObservation"));
				if (editor.getStatus().getText().startsWith("Added")) {
					break;
				}
			}
		});
		on(() -> {
			assertEquals("Knowledge base: 37 observations", button().getText());
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> file);
			answer = false;
			choose("saveEvidence");
			assertEquals(Arrays.asList("1 uncertain observation can't be saved: a knowledge base only keeps plain values. Save the rest?"),
					asked);
			assertFalse(file.exists());
			answer = true;
			choose("saveEvidence");
			assertTrue(file.isFile());
			choose("clearEvidence");
			load(file);
		});
		on(() -> assertEquals("Knowledge base: 36 observations", button().getText()));
	}

	/** The same numbers and question give the same answer as in the classic editor, for both choices. */
	@Test
	public void theAnswerIsTheClassicEditorsAnswer() throws Exception {
		List<double[]> answers = new ArrayList<>();
		// a prior that isn't uniform: with a uniform one, both choices would give the same answer
		String prior = "[ Absurd = 0, Cruiser = 0.4, Explorer = 0.3, Freighter = 0.1, Frigate = 0.1, WarBird = 0.1 ]";
		for (boolean likelihood : new boolean[] { true, false }) {
			ResidentNode node = node("StarshipClass");
			on(() -> {
				node.setTableFunction(prior);
				node.getRandomVariableFindingList().clear();
				select(node);
			});
			on(() -> {
				allowUncertain(true);
				((JComboBox<?>) part("argument")).setSelectedIndex(3);
				values().setSelectedIndex(5);
				press(part(likelihood ? "uncertainLikelihood" : "uncertainProbability"));
				type("5", "10", "15", "20", "50");
				press(part("addObservation"));
			});
			assertEquals(1, node.getRandomVariableFindingList().size());
			double[][] found = new double[2][];
			on(() -> {
				found[0] = marginals(editor.getController().getModelController()
						.query(Arrays.asList(new MEBNQueryService().createQuery(model, "StarshipClass", "ST3"))).getNetwork());
				MultiEntityBayesianNetwork other = new UbfIO().loadMebn(new File(FOLDER, "StarTrek.ubf"));
				MEBNController classic = new MEBNController(other, new MEBNNetworkWindow(other));
				classic.setSSBNGenerator(editor.getController().getModelController().getSSBNGenerator());
				ResidentNode same = other.getDomainResidentNode("StarshipClass");
				same.setTableFunction(prior);
				ObjectEntityInstance ship = other.getObjectEntityContainer().getListEntityInstances().stream()
						.filter(one -> one.getName().equals("ST3")).findFirst().get();
				// what its form makes of "0,0.05,0.1,0.15,0.2,0.5": the first state is Absurd
				classic.createRandomVariableFinding(same, new ObjectEntityInstance[] { ship },
						new SoftEvidenceEntity("x", Arrays.asList(0f, .05f, .1f, .15f, .2f, .5f), likelihood));
				found[1] = marginals(classic.executeQuery(Arrays.asList(new MEBNQueryService().createQuery(other, "StarshipClass", "ST3"))));
			});
			assertArrayEquals(found[1], found[0], 1e-5);
			answers.add(found[0]);
		}
		assertArrayEquals("the probabilities that were typed", new double[] { 0, .05, .1, .15, .2, .5 }, answers.get(1), 1e-5);
		// prior times number: .02, .03, .015, .02, .05, which add up to .135
		assertArrayEquals("the likelihoods that were typed", new double[] { 0, .02 / .135, .03 / .135, .015 / .135, .02 / .135, .05 / .135 },
				answers.get(0), 1e-5);
	}

	private static double[] marginals(Network network) {
		TreeVariable node = (TreeVariable) network.getNode("StarshipClass__ST3");
		double[] found = new double[node.getStatesSize()];
		for (int i = 0; i < found.length; i++) {
			found[i] = node.getMarginalAt(i);
		}
		return found;
	}

	@Test
	public void theTabFiltersAndSaysThatMebnCallsItAFinding() throws Exception {
		on(() -> {
			editor.getEvidenceTree().getFilter().setText("zone");
			assertEquals(5, editor.getEvidenceTree().getTree().getRowCount());
			assertTrue(((javax.swing.JComponent) all(editor.getSideBar(), "tabEvidence").get(0)).getToolTipText().contains("finding"));
			select(node("ZoneMD"));
			press(all(editor.getEvidenceTree().getTree().menuOf(node("ZoneMD")), "showOnCanvas").get(0));
		});
		on(() -> {
			assertSame(node("ZoneMD"), editor.getController().getSelectedNode());
			assertEquals("Resident node", editor.getInspector().getTitle());
			assertNull(editor.getEvidenceTree().getSelected());
		});
	}

	/** @return a knowledge base that has no files, because it keeps its evidence elsewhere; it only notes what it is asked */
	private static KnowledgeBase remote(List<String> calls) {
		return (KnowledgeBase) Proxy.newProxyInstance(EvidenceTest.class.getClassLoader(), new Class<?>[] {KnowledgeBase.class},
				(proxy, method, arguments) -> {
					if (Arrays.asList("loadModule", "saveGenerativeMTheory", "saveFindings").contains(method.getName())) {
						calls.add(method.getName() + (Arrays.asList(arguments).contains(null) ? " without a file" : " with a file"));
					}
					return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
				});
	}

	@Test
	public void aKnowledgeBaseWithoutFilesAsksForNone() throws Exception {
		on(() -> {
			List<String> calls = new ArrayList<>();
			editor.getController().getModelController().setKnowledgeBase(remote(calls));
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> {
				throw new AssertionError("no file dialog");
			});
			JPopupMenu menu = editor.knowledgeBaseMenu();
			assertEquals("Load evidence", ((AbstractButton) all(menu, "loadEvidence").get(0)).getText());
			assertEquals("Save evidence", ((AbstractButton) all(menu, "saveEvidence").get(0)).getText());
			choose("loadEvidence");
			choose("saveEvidence");
			assertEquals(Arrays.asList("loadModule without a file", "saveGenerativeMTheory without a file",
					"saveFindings without a file"), calls);
			assertTrue(warned.toString(), warned.isEmpty());
		});
	}

	@Test
	public void aSectionWithoutLoadAndSaveHidesThem() throws Exception {
		on(() -> {
			Words words = new Words(Locale.ENGLISH);
			unbbayes.controller.mebn.ModelController commands = editor.getController().getModelController();
			Entities entities = new Entities(commands, words);
			KnowledgeBaseMenu menu = new KnowledgeBaseMenu(words, commands, entities, new Evidence(commands, entities, words),
					editor, new Host());
			List<String> names = new ArrayList<>();
			for (Component item : menu.menu().getComponents()) {
				if (item instanceof AbstractButton) {
					names.add(item.getName());
				}
			}
			assertEquals("what was added here can still be cleared", Arrays.asList("clearEvidence", "chooseKnowledgeBase"), names);
			menu.clear();
			assertEquals(Arrays.asList("Clear the evidence and entities added here? The triplestore isn't changed. "
					+ "This can't be undone."), asked);
			assertEquals("Triplestore: connected\nhttp://localhost/repository",
					menu.menu().getAccessibleContext().getAccessibleDescription());
		});
	}

	@Test
	public void aSectionNamesTheCommandsThatLoadAndSave() throws Exception {
		on(() -> {
			Words words = new Words(Locale.ENGLISH);
			unbbayes.controller.mebn.ModelController commands = editor.getController().getModelController();
			Entities entities = new Entities(commands, words);
			KnowledgeBaseMenu menu = new KnowledgeBaseMenu(words, commands, entities, new Evidence(commands, entities, words),
					editor, new Host() {
						@Override
						public boolean canLoadAndSave(KnowledgeBase knowledgeBase) {
							return true;
						}

						@Override
						public String getLoadName(KnowledgeBase knowledgeBase, String usual) {
							return usual.replace("\u2026", "");
						}

						@Override
						public String getLoadTooltip(KnowledgeBase knowledgeBase) {
							return "The facts are already here.";
						}

						@Override
						public String getSaveName(KnowledgeBase knowledgeBase, String usual) {
							return "Save the model with its evidence";
						}
					});
			JPopupMenu shown = menu.menu();
			AbstractButton load = (AbstractButton) all(shown, "loadEvidence").get(0);
			AbstractButton save = (AbstractButton) all(shown, "saveEvidence").get(0);
			assertEquals("Load evidence", load.getText());
			assertEquals("The facts are already here.", load.getToolTipText());
			assertEquals("Save the model with its evidence", save.getText());
			assertNull(save.getToolTipText());
		});
	}

	/** An editor whose knowledge base is only read. */
	private class Host implements KnowledgeBaseMenu.Host, KnowledgeBaseSection {

		@Override
		public KnowledgeBaseSection section() {
			return this;
		}

		@Override
		public boolean isFor(KnowledgeBase knowledgeBase) {
			return true;
		}

		@Override
		public String getTitle(KnowledgeBase knowledgeBase) {
			return "Triplestore: connected";
		}

		@Override
		public List<String> getDetails(KnowledgeBase knowledgeBase) {
			return Arrays.asList("http://localhost/repository");
		}

		@Override
		public boolean canLoadAndSave(KnowledgeBase knowledgeBase) {
			return false;
		}

		@Override
		public void failed(Throwable error) {
			throw new AssertionError(error);
		}

		@Override
		public void say(String text) {
		}

		@Override
		public void warn(String text) {
		}

		@Override
		public boolean confirm(String question, String action) {
			asked.add(question);
			return false;
		}

		@Override
		public void say(String text, List<FindingsLoad.Problem> problems, String source) {
		}

		@Override
		public FindingsLoad.Choice choose(FindingsLoad load, String source) {
			throw new AssertionError("nothing is loaded");
		}

		@Override
		public String paused() {
			return null;
		}

		@Override
		public void modelChanged() {
		}

		@Override
		public void showOptions() {
		}
	}

	@Test
	public void theButtonsWordsAreCutUntilTheNumberNoLongerFits() throws Exception {
		on(() -> {
			Header.CutButton button = new Header.CutButton();
			button.setWords("Base: 36 observations", "Base: 36".length());
			int whole = button.getPreferredSize().width, height = button.getPreferredSize().height;
			button.setSize(whole, height);
			assertFalse(button.isSmall());
			assertNull(button.getToolTipText(null));
			button.setSize(whole - 20, height);
			assertFalse("the number fits", button.isSmall());
			assertEquals("Base: 36 observations", button.getToolTipText(null));
			button.setSize(button.getMinimumSize().width, height);
			assertTrue(button.isSmall());
			assertEquals("it still wants all of its words", whole, button.getPreferredSize().width);
			button.setWords("Base: 37 observations", "Base: 37".length());
			assertEquals("", button.getText());
			assertEquals("Base: 37 observations", button.getToolTipText(null));
			button.setSize(whole + 20, height);
			assertEquals("Base: 37 observations", button.getText());
		});
	}

	// ---- numbers (#4151) ----

	private static final File SERVER_ROOM = new File(FOLDER.getParentFile(), "ServerRoom");

	private void openServerRoom(Locale language, File findings) throws Exception {
		model = new UbfIO().loadMebn(new File(SERVER_ROOM, "ServerRoom.ubf"));
		on(() -> {
			editor = new MEBNEditor(model, null, language);
			editor.setWarn(warned::add);
			editor.setSize(1280, 700);
			layOut(editor);
			editor.getSideBar().setSelectedIndex(3);
			load(findings);
		});
		on(() -> select(node("Reading")));
	}

	private void typeNumber(String typed) {
		((JTextField) part("number")).setText(typed);
		press(part("addObservation"));
	}

	private List<String> observations() {
		List<String> rows = new ArrayList<>();
		for (Component row : all(editor.getInspector(), "observation")) {
			rows.add(java.util.Arrays.stream(((Container) row).getComponents()).filter(JLabel.class::isInstance)
					.map(one -> ((JLabel) one).getText()).collect(java.util.stream.Collectors.joining(" ")));
		}
		return rows;
	}

	@Test
	public void aNumberIsTypedWithItsUnitBesideIt() throws Exception {
		openServerRoom(Locale.ENGLISH, new File(SERVER_ROOM, "ServerRoom.plm"));
		on(() -> {
			assertEquals(Arrays.asList("S1 = 28.4 \u00b0C", "S2 = 27.1 \u00b0C"), observations());
			assertNull("no list of values", part("value"));
			assertEquals("\u00b0C", text("numberUnit"));
			assertEquals("From -50 to 150 \u00b0C.", text("numberLimits"));
			assertFalse(part("evidenceHint").isVisible());
			String[][] refused = {{"", "Type a number."}, {"warm", "Type a number."}, {"1,000", "Type the number without a sign for thousands."},
					{"151", "Reading has no value above 150 \u00b0C."}, {"-51", "Reading has no value below -50 \u00b0C."},
					{"20", "S1 already has the value 28.4 \u00b0C. Remove it first."}};
			for (String[] one : refused) {
				typeNumber(one[0]);
				assertEquals(one[1], text("numberReason"));
				assertEquals("what was typed stays", one[0], ((JTextField) part("number")).getText());
			}
			((JComboBox<?>) part("argument")).setSelectedIndex(2);
			assertFalse("the reason was about S1", part("numberReason").isVisible());
			assertEquals("what was typed stays", "20", ((JTextField) part("number")).getText());
			((JTextField) part("number")).setText("29,3");
			((JTextField) part("number")).postActionEvent(); // Enter
		});
		on(() -> {
			assertEquals("Added Reading(S3) = 29.3 \u00b0C.", editor.getStatus().getText());
			assertEquals(Arrays.asList("S1 = 28.4 \u00b0C", "S2 = 27.1 \u00b0C", "S3 = 29.3 \u00b0C"), observations());
			assertEquals("the field is ready for the next one", "", ((JTextField) part("number")).getText());
			assertFalse(part("numberReason").isVisible());
			select(node("Temperature"));
		});
		on(() -> {
			assertFalse("another MFrag is on the canvas", editor.getController().getCurrentMFrag() == node("Reading").getMFrag());
			editor.getCanvas().undo();
		});
		on(() -> {
			assertEquals("the tab goes to the node", node("Reading"), editor.getEvidenceTree().getSelected());
			assertEquals(2, observations().size());
			((JComboBox<?>) part("argument")).setSelectedIndex(0);
			typeNumber("20");
			assertEquals("S1 already has the value 28.4 \u00b0C. Remove it first.", text("numberReason"));
			press(part("removeObservation"));
			assertEquals("Removed Reading(S1) = 28.4 \u00b0C.", editor.getStatus().getText());
		});
		on(() -> {
			assertFalse("S1 has no value now", part("numberReason").isVisible());
			assertEquals("20", ((JTextField) part("number")).getText());
		});
	}

	@Test
	public void theFieldFollowsTheNodesType() throws Exception {
		openServerRoom(Locale.ENGLISH, new File(SERVER_ROOM, "ServerRoom.plm"));
		on(() -> select(node("Temperature")));
		on(() -> assertFalse("no limits", part("numberLimits").isVisible()));
		ResidentNode temperature = node("Temperature");
		on(() -> {
			temperature.setNumber(new NodeNumber(NumericType.whole(0, Double.POSITIVE_INFINITY)));
			editor.getController().editedElsewhere();
		});
		on(() -> {
			assertEquals("0 or more.", text("numberLimits"));
			assertEquals("", text("numberUnit"));
			typeNumber("2.5");
			assertEquals("Type a whole number.", text("numberReason"));
			new NodeEdits(editor.getController().getModelController(), null, new Words(Locale.ENGLISH)).setValues(temperature, NodeEdits.Values.TRUE_FALSE, null);
			editor.getController().editedElsewhere();
		});
		on(() -> {
			assertNull(part("number"));
			assertEquals(2, values().getItemCount());
		});
	}

	@Test
	public void uncertainEvidenceAndNumbersDontGoTogether() throws Exception {
		openServerRoom(Locale.ENGLISH, new File(SERVER_ROOM, "ServerRoom.plm"));
		on(() -> {
			allowUncertain(true);
			select(node("Temperature"));
		});
		on(() -> {
			assertEquals("For a reading that can be wrong, make a node for it, as Reading is for Temperature.", text("evidenceHint"));
			select(node("Reading"));
		});
		on(() -> {
			assertFalse("Reading is such a node already", part("evidenceHint").isVisible());
			select(node("Cooling"));
		});
		on(() -> {
			assertFalse("nothing to warn about yet", part("evidenceHint").isVisible());
			values().setSelectedIndex(values().getItemCount() - 1);
			assertTrue(part("evidenceHint").isVisible());
			assertEquals("With this, a question whose network has a number can't be answered.", text("evidenceHint"));
			type("80", "20");
			assertTrue("it can still be added", part("addObservation").isEnabled());
			node("Temperature").getParentInputNodesList().clear();
			node("Reading").setNumber(null);
			node("Reading").setTypeOfStates(ResidentNode.CATEGORY_RV_STATES);
			select(node("Temperature"));
		});
		on(() -> assertEquals("without an example in the model", "For a reading that can be wrong, make a node for it.", text("evidenceHint")));
	}

	@Test
	public void aFileWithNumbersThatDontFit() throws Exception {
		openServerRoom(Locale.ENGLISH, new File(SERVER_ROOM, "ServerRoom.plm"));
		String text = new String(Files.readAllBytes(new File(SERVER_ROOM, "ServerRoom.plm").toPath()), StandardCharsets.UTF_8);
		File other = new File(folder.getRoot(), "other.plm");
		Files.write(other.toPath(), (text.replace("28.4", "30.25") + "\n(ASSERT (= (READING S3) 900))\n(ASSERT (= (READING S4) WARM))\n")
				.getBytes(StandardCharsets.UTF_8));
		List<LoadDialog> shown = new ArrayList<>();
		on(() -> {
			editor.setShowDialog(dialog -> {
				shown.add(dialog);
				press(all(dialog.getContentPane(), "useFile").get(0));
			});
			load(other);
			assertEquals(Arrays.asList("Reading(S1) | 28.4 \u00b0C | 30.25 \u00b0C"), cells(shown.get(0), "clashes"));
			editor.setShowDialog(shown::add);
			press(all(editor.getStatus(), "statusAction").get(0));
			List<String> rows = cells(shown.get(1), "problems");
			assertEquals(rows.toString(), 2, rows.size());
			assertTrue(rows.get(0), rows.get(0).endsWith("Reading(S3) = 900: doesn't fit -50 to 150 \u00b0C"));
			assertTrue(rows.get(1), rows.get(1).endsWith("Reading(S4) = WARM: not a number"));
		});
		on(() -> assertEquals(Arrays.asList("S1 = 30.25 \u00b0C", "S2 = 27.1 \u00b0C"), observations()));
	}

	/** Where only whole numbers go, a number with decimals is said to be no whole number, and one outside the limits not to fit them. */
	@Test
	public void aFileWithNumbersThatAreNotWhole() throws Exception {
		openServerRoom(Locale.ENGLISH, new File(SERVER_ROOM, "ServerRoom.plm"));
		File other = new File(folder.getRoot(), "whole.plm");
		Files.write(other.toPath(), "(ASSERT (= (READING S3) 2.5))\n(ASSERT (= (READING S4) -3))\n".getBytes(StandardCharsets.UTF_8));
		List<LoadDialog> shown = new ArrayList<>();
		on(() -> {
			node("Reading").setNumber(new NodeNumber(NumericType.whole(0, 150).withUnit("\u00b0C")));
			editor.setShowDialog(shown::add);
			load(other);
			press(all(editor.getStatus(), "statusAction").get(0));
			List<String> rows = cells(shown.get(0), "problems");
			assertEquals(rows.toString(), 2, rows.size());
			assertTrue(rows.get(0), rows.get(0).endsWith("Reading(S3) = 2.5: isn't a whole number"));
			assertTrue(rows.get(1), rows.get(1).endsWith("Reading(S4) = -3: doesn't fit 0 to 150 \u00b0C"));
		});
	}

	@Test
	public void numbersInPortuguese() throws Exception {
		openServerRoom(new Locale("pt"), new File(SERVER_ROOM, "ServerRoom.plm"));
		on(() -> {
			assertEquals("S1 = 28,4 \u00b0C", observations().get(0));
			assertEquals("De -50 a 150 \u00b0C.", text("numberLimits"));
			typeNumber("151,5");
			assertEquals("Reading n\u00e3o tem valor acima de 150 \u00b0C.", text("numberReason"));
		});
	}

	/** The names of the entities and every observation, as they are now. */
	private String held() {
		List<String> all = new ArrayList<>();
		model.getObjectEntityContainer().getListEntityInstances().forEach(one -> all.add(one.getName()));
		for (ResidentNode resident : model.getDomainResidentNodes()) {
			resident.getRandomVariableFindingList().forEach(one -> all.add(one.toString()));
		}
		Collections.sort(all);
		return all.toString();
	}

	private boolean ticked(int set) {
		return ((AbstractButton) all(editor.knowledgeBaseMenu(), "exampleEvidence" + set).get(0)).isSelected();
	}

	private void giveSets(File... files) {
		List<KnowledgeBaseMenu.ExampleSet> sets = new ArrayList<>();
		for (File file : files) {
			sets.add(new KnowledgeBaseMenu.ExampleSet(file, "Set " + file.getName(), "What it says."));
		}
		editor.getKnowledgeBase().setExampleSets(sets);
	}

	/** After Save as, the model is the user's own: nothing takes its entities and observations away. */
	@Test
	public void aWindowWithAFileOfItsOwnHasNoListOfTheExample() throws Exception {
		File saved = folder.newFile("mine.ubf");
		on(() -> {
			MEBNEditorWindow window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(new File(FOLDER, "StarTrek.ubf"));
			editor = window.getEditor();
			giveSets(SITUATION);
			window.setFile(null); // as an example's window opens
			assertFalse(all(editor.knowledgeBaseMenu(), "exampleEvidence0").isEmpty());
			window.setFile(saved);
			assertTrue(all(editor.knowledgeBaseMenu(), "exampleEvidence0").isEmpty());
		});
	}

	/** As an installed example: its evidence is loaded from the list, from a folder that can't be written to (#4741). */
	@Test
	public void theAnswerAfterASetIsLoadedFromAFolderThatCannotBeWritten() throws Exception {
		File installed = folder.newFolder("installed");
		File set = new File(installed, "KnowledgeBase_Simple_HP_ST4_T1.plm");
		Files.copy(new File(FOLDER, set.getName()).toPath(), set.toPath());
		assertTrue(set.setReadOnly() && installed.setWritable(false));
		try {
			on(() -> {
				giveSets(set);
				editor.setOpenAnswer(answer -> { });
				choose("exampleEvidence0");
			});
			on(() -> {
				assertTrue("nothing went wrong: " + warned, warned.isEmpty());
				editor.openAsk();
				editor.getQueryPanel().setQuestion(editor.getModel().getDomainResidentNode("HarmPotential"), Arrays.asList("ST4", "T1"));
				editor.getQueryPanel().askNow();
			});
			for (long end = System.currentTimeMillis() + 60000; QueryRun.getCurrent() != null;) {
				assertTrue("no answer in a minute", System.currentTimeMillis() < end);
				Thread.sleep(20);
			}
			on(() -> {
				Answer answer = editor.getBeliefs().getAnswer();
				TreeVariable asked = (TreeVariable) answer.getAsked();
				int yes = 0;
				while (!"true".equalsIgnoreCase(asked.getStateAt(yes))) {
					yes++;
				}
				assertEquals(0.595, answer.beliefIn(asked, yes), 0.0005);
			});
		} finally {
			installed.setWritable(true);
		}
	}

	@Test
	public void aModelOfTheUsersOwnListsTheFilesBesideItAndTheyAdd() throws Exception {
		File mine = folder.newFile("mine.ubf");
		File beside = new File(folder.getRoot(), "situation.plm");
		Files.copy(SITUATION.toPath(), beside.toPath());
		on(() -> {
			MEBNEditorWindow window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(new File(FOLDER, "StarTrek.ubf"));
			window.setFile(mine);
			editor = window.getEditor();
			editor.setWarn(warned::add);
			assertEquals(1, all(editor.knowledgeBaseMenu(), "ownEvidence0").size());
			assertFalse(((JCheckBoxMenuItem) all(editor.knowledgeBaseMenu(), "ownEvidence0").get(0)).isSelected());
			JFileChooser[] shown = new JFileChooser[1];
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> {
				shown[0] = chooser;
				return null;
			});
			editor.getKnowledgeBase().load();
			assertEquals("the file window starts in the model's folder", folder.getRoot().getCanonicalFile(),
					shown[0].getCurrentDirectory().getCanonicalFile());
			// no sensor report, so SRDistance can't be asked about until the file brings them
			ObjectEntityContainer container = editor.getModel().getObjectEntityContainer();
			for (ObjectEntityInstance one : new ArrayList<>(container.getListEntityInstances())) {
				if (one.getName().startsWith("R")) {
					container.removeEntityInstance(one);
				}
			}
			editor.openAsk();
			editor.getQueryPanel().setNode(editor.getModel().getDomainResidentNode("SRDistance"));
			assertEquals("under the note that a type has no entities", 1,
					all(editor.getQueryPanel(), "queryExample").size());
			press(all(editor.getQueryPanel(), "queryExample").get(0));
		});
		on(() -> {
			assertTrue("nothing went wrong: " + warned, warned.isEmpty());
			assertTrue(((JCheckBoxMenuItem) all(editor.knowledgeBaseMenu(), "ownEvidence0").get(0)).isSelected());
			assertFalse("the cards go once every type has entities",
					all(editor.getQueryPanel(), "queryExamples").get(0).isVisible());
		});
	}

	/** The model's own time steps stay, and still the file that brought the rest has no tick once that is gone. */
	@Test
	public void theTickGoesWhenWhatTheFileBroughtIsDeleted() throws Exception {
		File mine = folder.newFile("mine.ubf");
		Files.copy(SITUATION.toPath(), new File(folder.getRoot(), "situation.plm").toPath());
		on(() -> {
			MEBNEditorWindow window = (MEBNEditorWindow) new MEBNEditorWindow().openFile(new File(FOLDER, "StarTrek.ubf"));
			window.setFile(mine);
			editor = window.getEditor();
			editor.setWarn(warned::add);
			ObjectEntityContainer container = editor.getModel().getObjectEntityContainer();
			for (ObjectEntityInstance one : new ArrayList<>(container.getListEntityInstances())) {
				if (one.getName().startsWith("R")) {
					container.removeEntityInstance(one);
				}
			}
			editor.getKnowledgeBase().add(new File(folder.getRoot(), "situation.plm"));
		});
		on(() -> {
			assertTrue("nothing went wrong: " + warned, warned.isEmpty());
			assertTrue(((JCheckBoxMenuItem) all(editor.knowledgeBaseMenu(), "ownEvidence0").get(0)).isSelected());
			// by hand: the sensor reports the file brought, and every observation
			for (ResidentNode node : editor.getModel().getDomainResidentNodes()) {
				for (RandomVariableFinding finding : new ArrayList<>(node.getRandomVariableFindingList())) {
					node.removeRandomVariableFinding(finding);
				}
			}
			ObjectEntityContainer container = editor.getModel().getObjectEntityContainer();
			for (ObjectEntityInstance one : new ArrayList<>(container.getListEntityInstances())) {
				if (one.getName().startsWith("R")) {
					container.removeEntityInstance(one);
				}
			}
			assertFalse(((JCheckBoxMenuItem) all(editor.knowledgeBaseMenu(), "ownEvidence0").get(0)).isSelected());
		});
	}

	@Test
	public void theSetThatIsLoadedKeepsItsTickAfterSaveAs() throws Exception {
		File saved = folder.newFile("mine.ubf");
		MEBNEditorWindow[] window = new MEBNEditorWindow[1];
		on(() -> {
			window[0] = (MEBNEditorWindow) new MEBNEditorWindow().openFile(new File(FOLDER, "StarTrek.ubf"));
			window[0].setFile(null); // as an example's window opens
			editor = window[0].getEditor();
			editor.setWarn(warned::add);
			giveSets(SITUATION);
			choose("exampleEvidence0");
		});
		on(() -> {
			window[0].setFile(saved);
			assertTrue("nothing went wrong: " + warned, warned.isEmpty());
			assertTrue(((JCheckBoxMenuItem) all(editor.knowledgeBaseMenu(), "ownEvidence0").get(0)).isSelected());
		});
	}

	@Test
	public void theTickedSetComesBackAsItWasAfterAChangeWasSaved() throws Exception {
		File saved = new File(folder.getRoot(), "saved.plm");
		on(() -> {
			giveSets(SITUATION);
			choose("exampleEvidence0");
		});
		String[] asLoaded = new String[1];
		on(() -> {
			asLoaded[0] = held();
			editor.getController().getModelController().createEntityInstance(
					(ObjectEntity) model.getObjectEntityContainer().getListEntityInstances().stream()
							.filter(one -> one.getName().equals("ST0")).findFirst().get().getInstanceOf(), "Mine");
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> saved);
			choose("saveEvidence");
		});
		on(() -> choose("exampleEvidence0"));
		on(() -> {
			assertEquals(asLoaded[0], held());
			assertTrue("all of it is in the file: " + asked, asked.isEmpty());
		});
	}

	@Test
	public void askOffersTheExamplesEvidenceWhileThereIsNoObservation() throws Exception {
		on(() -> {
			editor.openAsk();
			assertTrue("no cards without sets", all(editor.getQueryPanel(), "queryExample").isEmpty());
			giveSets(SITUATION);
			editor.getQueryPanel().refresh();
			assertEquals(1, all(editor.getQueryPanel(), "queryExample").size());
			assertEquals("Load evidence from a file\u2026",
					all(editor.getQueryPanel(), "queryLoad").get(0).getAccessibleContext().getAccessibleName());
			press(all(editor.getQueryPanel(), "queryExample").get(0));
		});
		on(() -> {
			assertTrue(held(), held().contains("ST4"));
			assertFalse("the cards go once there are observations",
					all(editor.getQueryPanel(), "queryExamples").get(0).isVisible());
			assertTrue("nothing to lose: " + asked, asked.isEmpty());
		});
	}

	@Test
	public void aCardStaysWhenItsFileCannotBeRead() throws Exception {
		Component[] card = new Component[1];
		on(() -> {
			editor.openAsk();
			giveSets(new File(folder.getRoot(), "missing.plm"));
			editor.getQueryPanel().refresh();
			card[0] = all(editor.getQueryPanel(), "queryExample").get(0);
			press(card[0]);
		});
		on(() -> assertSame("the button that had the focus is still there", card[0],
				all(editor.getQueryPanel(), "queryExample").get(0)));
	}

	@Test
	public void theStatusLineSaysThatTheExampleComesWithEvidence() throws Exception {
		assertEquals("This example comes with evidence.", statusWhenShown("Ready."));
	}

	/** Saving would write the new places, so the line that says so stays. */
	@Test
	public void theNoticeThatNodesMovedStaysBesideTheOneAboutEvidence() throws Exception {
		String moved = "Some nodes were too close, so they were moved apart. The file changes only if you save.";
		assertEquals(moved + " This example comes with evidence.", statusWhenShown(moved));
	}

	/** @return what the status line says once the window of an example with evidence shows */
	private String statusWhenShown(String before) throws Exception {
		String[] said = new String[1];
		JFrame[] frame = new JFrame[1];
		try {
			on(() -> {
				giveSets(SITUATION);
				editor.getStatus().setText(before);
				frame[0] = new JFrame();
				frame[0].add(editor);
				frame[0].setSize(1280, 700);
				frame[0].setVisible(true);
			});
			on(() -> said[0] = editor.getStatus().getText());
		} finally {
			on(() -> frame[0].dispose());
		}
		return said[0];
	}

	@Test
	public void theExamplesSetsReplaceOneAnotherWithoutAsking() throws Exception {
		File second = new File(FOLDER, "KnowledgeBase_Simple_HP_ST4_T1.plm");
		String[] held = new String[2];
		List<RandomVariableFinding> replaced = new ArrayList<>();
		on(() -> {
			assertTrue("no section without sets", all(editor.knowledgeBaseMenu(), "exampleEvidence0").isEmpty());
			load(second);
		});
		on(() -> {
			held[1] = held();
			choose("clearEvidence");
		});
		on(() -> load(SITUATION));
		on(() -> {
			held[0] = held();
			choose("clearEvidence");
		});
		on(() -> {
			giveSets(SITUATION, second);
			choose("exampleEvidence0");
		});
		on(() -> {
			assertEquals(held[0], held());
			assertTrue(ticked(0));
			assertFalse(ticked(1));
			asked.clear();
			model.getDomainResidentNodes().forEach(node -> replaced.addAll(node.getRandomVariableFindingList()));
			choose("exampleEvidence1");
		});
		on(() -> {
			assertTrue(line(), line().contains("From \"Set KnowledgeBase_Simple_HP_ST4_T1.plm\""));
			assertEquals("nothing of the first set stays", held[1], held());
			assertTrue(ticked(1));
			assertTrue("nothing of the user's is lost: " + asked, asked.isEmpty());
			model.getDomainResidentNodes().forEach(node -> replaced.removeAll(node.getRandomVariableFindingList()));
			assertFalse(replaced.isEmpty());
			assertTrue("what the set replaced is removed", RemovedObservations.of(model).get().containsAll(replaced));
		});
	}

	/** The reviewer's case: a file brings a name that a new entity may not have, and the next set can't be read. */
	@Test
	public void aSetThatCannotBeReadKeepsEveryEntityItsOrderAndUndo() throws Exception {
		File odd = folder.newFile("odd.plm"), broken = folder.newFile("broken.plm");
		String situation = new String(Files.readAllBytes(SITUATION.toPath()), StandardCharsets.UTF_8);
		Files.write(odd.toPath(), (situation + "\n(assert (Starship_label exists))\n").getBytes(StandardCharsets.UTF_8));
		Files.write(broken.toPath(), "(assert (ST_s".getBytes(StandardCharsets.UTF_8));
		on(() -> {
			giveSets(broken);
			load(odd);
		});
		String[] before = new String[1];
		on(() -> {
			assertTrue(held(), held().contains("exists"));
			editor.getSideBar().setSelectedIndex(0);
			editor.getModelTree().getCommands().open(model.getMFragByName("Starship_MFrag"));
			press(all(editor, "arrange").get(0));
		});
		on(() -> {
			assertTrue(editor.getCanvas().canUndo());
			before[0] = held() + order();
			choose("exampleEvidence0");
		});
		on(() -> {
			assertEquals(1, asked.size());
			assertEquals(before[0], held() + order());
			assertTrue("nothing changed, so Undo stays", editor.getCanvas().canUndo());
		});
	}

	private String order() {
		StringBuilder all = new StringBuilder();
		model.getObjectEntityContainer().getListEntityInstances().forEach(one -> {
			if (one instanceof ObjectEntityInstanceOrdereable
					&& ((ObjectEntityInstanceOrdereable) one).getPrev() != null) {
				all.append(((ObjectEntityInstanceOrdereable) one).getPrev().getName()).append('<').append(one.getName()).append(' ');
			}
		});
		return all.toString();
	}

	@Test
	public void whatTheUserChangedIsAskedAboutAndAFileThatCannotBeReadTakesNothingAway() throws Exception {
		File broken = folder.newFile("broken.plm");
		Files.write(broken.toPath(), "(assert (ST_s".getBytes(StandardCharsets.UTF_8));
		on(() -> {
			giveSets(SITUATION, broken);
			choose("exampleEvidence0");
		});
		String[] changed = new String[1];
		on(() -> {
			editor.getController().getModelController().createEntityInstance(
					(ObjectEntity) model.getObjectEntityContainer().getListEntityInstances().stream()
							.filter(one -> one.getName().equals("ST0")).findFirst().get().getInstanceOf(), "Mine");
			changed[0] = held();
			answer = false;
			choose("exampleEvidence0");
		});
		on(() -> {
			assertEquals(1, asked.size());
			assertTrue(asked.get(0), asked.get(0).endsWith("This can't be undone."));
			assertEquals("the answer was Cancel", changed[0], held());
			answer = true;
			choose("exampleEvidence1");
		});
		on(() -> {
			assertEquals("the file can't be read", changed[0], held());
			assertTrue("nothing was removed", RemovedObservations.of(model).get().isEmpty());
			assertEquals(1, warned.size());
			assertTrue(ticked(0));
			choose("exampleEvidence0");
		});
		on(() -> assertFalse(held(), held().contains("Mine")));
	}

}
