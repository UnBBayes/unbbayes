package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.EngineLock;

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
		String added = node.getRandomVariableFindingList().get(0).toString();
		on(() -> {
			assertEquals("Added " + added + ".", editor.getStatus().getText());
			assertEquals("Knowledge base: 1 observation", button().getText());
			assertEquals("the choice stays", 3, ((JComboBox<?>) part("argument")).getSelectedIndex());
			((JComboBox<?>) part("value")).setSelectedIndex(0);
			press(part("addObservation"));
			assertEquals("one value for the same entity", 1, node.getRandomVariableFindingList().size());
			assertTrue(part("evidenceProblem").isVisible());
			assertTrue(((JTextArea) part("evidenceProblem")).getText().startsWith("ST3 already has the value "));
			press(part("removeObservation"));
		});
		on(() -> {
			assertTrue(node.getRandomVariableFindingList().isEmpty());
			assertEquals("Removed " + added + ".", editor.getStatus().getText());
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
					});
			assertEquals("Starship has no entities yet. Add them in the Entities tab.",
					((JTextArea) all(form, "evidenceProblem").get(0)).getText());
		});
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
}
