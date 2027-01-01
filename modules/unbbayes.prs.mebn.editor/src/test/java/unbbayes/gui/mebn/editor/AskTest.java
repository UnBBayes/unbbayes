package unbbayes.gui.mebn.editor;

import unbbayes.prs.mebn.kb.ExplainedProblem;
import unbbayes.prs.mebn.ContextNode;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.INode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.Node;
import unbbayes.prs.Network;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.IBridgeImplementor;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.CancellableSSBNGenerator;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** The <i>Ask a question</i> panel, and the editor while a question is being answered (#2880). */
public class AskTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");
	private static final File SITUATION = new File(FOLDER, "KnowledgeBase_Situation1.plm");
	private static final String WHEN_READY = "Available when the question ends";

	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private Slow slow;
	private final List<NetworkWindow> answers = new ArrayList<>();
	private final List<Boolean> onInterfaceThread = new ArrayList<>();

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		Locale.setDefault(Locale.ENGLISH);
		open(new File(FOLDER, "StarTrek.ubf"));
	}

	private void open(File file) throws Exception {
		open(new UbfIO().loadMebn(file), file);
	}

	private void open(MultiEntityBayesianNetwork model, File file) throws Exception {
		on(() -> {
			if (window != null) {
				window.dispose();
			}
			window = new MEBNEditorWindow(model);
			window.setFile(file);
			editor = window.getEditor();
			editor.setSize(1280, 700);
			layOut(editor);
			editor.setWarn(text -> fail(text));
			editor.setOpenAnswer(answer -> {
				onInterfaceThread.add(SwingUtilities.isEventDispatchThread());
				answers.add(answer);
			});
			return null;
		});
	}

	/** The engine and PowerLoom are one for the whole program. */
	@After
	public void close() throws Exception {
		if (window == null) {
			return;
		}
		if (slow != null) {
			slow.go.countDown();
		}
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			if (commands().getKnowledgeBaseInUse() instanceof PowerLoomKB) {
				commands().clearKnowledgeBase();
			}
			window.dispose();
			answers.forEach(NetworkWindow::dispose);
			return null;
		});
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static <T> T on(Callable<T> step) throws Exception {
		List<T> result = new ArrayList<>();
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.add(step.call());
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		} else if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		return result.get(0);
	}

	private static void waitUntil(Callable<Boolean> done) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
		while (!on(done)) {
			assertTrue("it takes too long", System.nanoTime() < end);
			Thread.sleep(10);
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

	private AbstractButton button(String name) {
		List<Component> found = all(editor, name);
		assertFalse("no button " + name, found.isEmpty());
		return (AbstractButton) found.get(0);
	}

	private static void press(AbstractButton button) {
		assertTrue(button.getName() + " is off", button.isEnabled());
		button.doClick(0);
	}

	private void press(String name) {
		press(button(name));
	}

	private void key(int key, int modifiers) {
		Object name = editor.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(KeyStroke.getKeyStroke(key, modifiers));
		assertNotNull("no such key", name);
		editor.getActionMap().get(name).actionPerformed(null);
	}

	/** Esc in the inspector. */
	private void esc() {
		editor.getInspector().getActionMap().get("close").actionPerformed(null);
	}

	private ModelController commands() {
		return editor.getController().getModelController();
	}

	/** A problem that its knowledge base explains has its condition, or a link to the options, under the message (#5024). */
	@Test
	public void anExplainedProblemShowsItsConditionAndItsLinks() throws Exception {
		openAbout("HarmPotential", "ST0", "T0");
		ContextNode condition = editor.getModel().getDomainMFragList().stream()
				.flatMap(mfrag -> mfrag.getContextNodeList().stream()).findFirst().get();
		class Explained extends RuntimeException implements ExplainedProblem {
			private static final long serialVersionUID = 1L;

			public String getHeadline() {
				return "headline";
			}

			public String getExplanation() {
				return "explanation";
			}

			public ContextNode getCondition() {
				return condition;
			}

			public String getHelp() {
				return "help";
			}
		}
		on(() -> {
			editor.getQueryPanel().showFailure("headline", "explanation", null, null, new Explained());
			assertEquals(Part.label(condition, new Words(java.util.Locale.ENGLISH)), shown("queryCondition"));
			assertEquals("help", shown("queryWhatHelps"));
			assertFalse(isShown(all(editor.getQueryPanel(), "queryConnect").get(0)));
			((javax.swing.JButton) all(editor.getQueryPanel(), "queryShowCondition").get(0)).doClick();
			assertSame(condition.getMFrag(), editor.getController().getCurrentMFrag());
			return null;
		});
	}

	private ResidentNode node(String name) {
		return editor.getModel().getDomainResidentNode(name);
	}

	/** @return the text of a visible line of the panel; null if it doesn't show */
	private String shown(String name) {
		Component line = all(editor.getQueryPanel(), name).get(0);
		return isShown(line) ? ((JTextArea) line).getText() : null;
	}

	private boolean isShown(Component part) {
		return part == editor.getQueryPanel() || part.isVisible() && isShown(part.getParent());
	}

	private JComboBox<?> argument(int i) {
		return (JComboBox<?>) all(editor.getQueryPanel(), "argument").get(i);
	}

	private void type(int argument, String name) {
		((JTextField) argument(argument).getEditor().getEditorComponent()).setText(name);
	}

	private String status() {
		return editor.getStatus().getText();
	}

	/** Loads the first situation, in which ST4 is near the user's ship. */
	private void loadSituation() throws Exception {
		on(() -> {
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> SITUATION);
			editor.getKnowledgeBase().load();
			return null;
		});
	}

	/** Opens the panel about a node. */
	private void openAbout(String node, String... names) throws Exception {
		on(() -> {
			editor.openAsk();
			editor.getQueryPanel().setNode(node(node));
			for (int i = 0; i < names.length; i++) {
				if (argument(i).isEditable()) {
					type(i, names[i]);
				} else {
					argument(i).setSelectedItem(names[i]);
				}
			}
			assertEquals(Arrays.asList(names), editor.getQueryPanel().getNames());
			return null;
		});
	}

	private void slowDown(boolean cancellable) throws Exception {
		slow = new Slow(commands().getSSBNGenerator(), cancellable);
		commands().setSSBNGenerator(slow);
	}

	/** Asks, and comes back when the engine is in the middle of it. */
	private void ask() throws Exception {
		on(() -> {
			press("askNow");
			return null;
		});
		assertTrue(slow.started.await(60, TimeUnit.SECONDS));
	}

	private void waitForTheEnd() throws Exception {
		waitUntil(() -> QueryRun.getCurrent() == null);
	}

	/** The usual algorithm, which first waits for the test. */
	private static class Slow implements CancellableSSBNGenerator {

		final CountDownLatch started = new CountDownLatch(1), go = new CountDownLatch(1);
		private final ISSBNGenerator generator;
		private final boolean cancellable;

		Slow(ISSBNGenerator generator, boolean cancellable) {
			this.generator = generator;
			this.cancellable = cancellable;
		}

		@Override
		public boolean isCancellable() {
			return cancellable;
		}

		@Override
		public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase, BooleanSupplier cancelled) throws Exception {
			started.countDown();
			go.await();
			if (cancelled != null && cancelled.getAsBoolean()) {
				throw new QueryCancelledException();
			}
			return generator.generateSSBN(queries, knowledgeBase);
		}

		@Override
		public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase) {
			try {
				return generateSSBN(queries, knowledgeBase, null);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public void setLogEnabled(boolean on) {
			generator.setLogEnabled(on);
		}

		@Override
		public boolean isLogEnabled() {
			return generator.isLogEnabled();
		}

		@Override
		public int getLastIterationCount() {
			return generator.getLastIterationCount();
		}
	}

	// ---- the question ----

	@Test
	public void theSelectedNodeIsPickedWithItsEntities() throws Exception {
		loadSituation();
		on(() -> {
			editor.getModelTree().getCommands().open(node("HarmPotential"));
			press("ask");
			assertTrue(editor.isAsking());
			assertEquals("Ask a question", editor.getInspector().getTitle());
			assertSame(node("HarmPotential"), editor.getQueryPanel().getNode());
			assertEquals("Uses the 36 observations in the knowledge base.", shown("queryUses"));
			assertNull(shown("queryMessageTitle"));
			editor.getModelTree().getCommands().open(node("StarshipClass"));
			return null;
		});
		on(() -> {
			assertTrue("the panel stays, and is about the node that is selected now", editor.isAsking());
			assertSame(node("StarshipClass"), editor.getQueryPanel().getNode());
			assertEquals(1, all(editor.getQueryPanel(), "argument").size());
			return null;
		});
	}

	@Test
	public void theFilterFindsNodes() throws Exception {
		on(() -> {
			press("ask");
			JTextField filter = (JTextField) all(editor.getQueryPanel(), "queryFilter").get(0);
			RowTree nodes = (RowTree) all(editor.getQueryPanel(), "queryNodes").get(0);
			filter.setText("harm");
			assertEquals(1, nodes.getRowCount());
			nodes.setSelectionRow(0);
			assertSame(node("HarmPotential"), editor.getQueryPanel().getNode());
			filter.setText("zzz");
			assertEquals("No nodes match \"zzz\".", shown("queryNothing"));
			assertSame("a row that is hidden stays chosen", node("HarmPotential"), editor.getQueryPanel().getNode());
			return null;
		});
	}

	/** <i>Ask…</i> on a node shows it in the list, so a filter typed earlier that hides it is emptied (#4819). */
	@Test
	public void askOnANodeEmptiesAFilterThatHidesIt() throws Exception {
		on(() -> {
			editor.getModelTree().getCommands().open(node("HarmPotential"));
			press("ask");
			JTextField filter = (JTextField) all(editor.getQueryPanel(), "queryFilter").get(0);
			RowTree nodes = (RowTree) all(editor.getQueryPanel(), "queryNodes").get(0);
			for (String asked : new String[] { "HarmPotential", "DangerToSelf" }) { // the same node, and another
				filter.setText("zzz");
				esc();
				editor.getModelTree().getCommands().open(node(asked));
				press("ask");
				assertEquals("", filter.getText());
				assertSame(node(asked), editor.getQueryPanel().getNode());
				assertSame(node(asked), RowTree.elementOf(nodes.getSelectionPath()));
			}
			filter.setText("danger"); // one that shows the node stays
			esc();
			press("ask");
			assertEquals("danger", filter.getText());
			return null;
		});
	}

	/** An unknown entity is a question about the general model, but a time step that isn't in the order has no place in it. */
	@Test
	public void aNameCanBeTypedExceptForAnOrderedType() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		on(() -> {
			assertTrue(argument(0).isEditable());
			assertFalse("only the steps in the list", argument(1).isEditable());
			type(0, "ST9");
			assertEquals("ST9 is not in the knowledge base. The answer uses only the general model.", shown("argumentNote"));
			assertTrue(button("askNow").isEnabled());
			type(0, "st4");
			assertNull("the engine doesn't tell capitals apart", shown("argumentNote"));
			type(0, "T0");
			assertEquals("T0 is an entity of TimeStep, not of Starship.", shown("argumentNote"));
			assertFalse(button("askNow").isEnabled());
			type(0, "ST 4");
			assertEquals("Use only letters, digits and _, with no spaces or accents.", shown("argumentNote"));
			assertFalse(button("askNow").isEnabled());
			type(0, "");
			assertEquals("Choose an entity for Starship", button("askNow").getToolTipText());
			return null;
		});
	}

	@Test
	public void theEntitiesOfSubtypesAreOffered() throws Exception {
		on(() -> {
			Entities entities = new Entities(commands(), new Words(Locale.ENGLISH));
			unbbayes.prs.mebn.entity.ObjectEntity type = commands().getModel().getObjectEntityContainer()
					.getObjectEntityByType(node("StarshipClass").getOrdinaryVariableList().get(0).getValueType());
			unbbayes.prs.mebn.entity.ObjectEntity below = entities.addType(type);
			assertNull(entities.addEntity(type, "ST77"));
			assertNull(entities.addEntity(below, "SHUTTLE1"));
			editor.getController().editedElsewhere();
			return null;
		});
		openAbout("StarshipClass", "ST77");
		on(() -> {
			assertEquals("after the type's own", "SHUTTLE1", argument(0).getItemAt(argument(0).getItemCount() - 1));
			assertEquals("ST77", argument(0).getItemAt(argument(0).getItemCount() - 2));
			return null;
		});
	}

	/** The numbers of MEBN 1.x, from its engine without a window. */
	@Test
	public void theAnswerIsThatOfMebn1() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		slowDown(true);
		slow.go.countDown();
		ask();
		waitForTheEnd();
		HeadlessMebn.Answer expected = HeadlessMebn.query(HeadlessMebn.load(new File(FOLDER, "StarTrek.ubf"), SITUATION),
				Collections.<HeadlessMebn.Finding>emptyList(), Arrays.asList(new HeadlessMebn.Question("HarmPotential", "ST4", "T0"))).getAnswers().get(0);
		on(() -> {
			assertTrue("no window: the Beliefs view has it", answers.isEmpty());
			Answer answer = editor.getBeliefs().getAnswer();
			TreeVariable asked = (TreeVariable) answer.getAsked();
			assertEquals("HarmPotential(ST4, T0)", answer.nameOf(asked));
			assertEquals(expected.getMarginals().length, asked.getStatesSize());
			for (int i = 0; i < asked.getStatesSize(); i++) {
				assertEquals(expected.getMarginals()[i], answer.beliefIn(asked, i), 1e-6);
			}
			return null;
		});
	}

	/** The <i>Beliefs</i> view shows no decisions and utilities, so such a network has a window of its own. */
	@Test
	public void theWindowGetsTheAlgorithmThatCompiledTheNetwork() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		SSBN[] made = new SSBN[1];
		ISSBNGenerator usual = commands().getSSBNGenerator();
		commands().setSSBNGenerator((ISSBNGenerator) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {ISSBNGenerator.class}, (proxy, method, arguments) -> {
					Object result = method.invoke(usual, arguments);
					if (result instanceof SSBN) {
						made[0] = (SSBN) result;
						UtilityNode cost = new UtilityNode();
						cost.setName("Cost");
						made[0].getNetwork().addNode(cost);
					}
					return result;
				}));
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
		on(() -> {
			assertEquals("on the interface thread", Arrays.asList(true), onInterfaceThread);
			assertEquals("HarmPotential(ST4, T0)", answers.get(0).getTitle());
			assertTrue("it shows the compiled network", answers.get(0).isCompiled());
			assertEquals("The answer is in the window \"HarmPotential(ST4, T0)\"", status());
			assertSame(made[0].getNetwork(), answers.get(0).getController().getNetwork());
			assertSame(made[0].getAlgorithm(), answers.get(0).getController().getInferenceAlgorithm());
			return null;
		});
	}

	// ---- while it runs ----

	@Test
	public void theWindowStaysUsableAndNothingCanBeEdited() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		slowDown(true);
		long[] now = new long[1];
		on(() -> {
			editor.setClock(() -> now[0]);
			return null;
		});
		ask();
		int nodes = editor.getModel().getCurrentMFrag().getNodes().size();
		on(() -> {
			assertEquals("Building the network\u2026 0 s", shown("queryProgress"));
			assertEquals("Building the network\u2026", status());
			assertEquals("You can look around and save. Editing resumes when the answer is ready.", shown("queryLookAround"));
			assertEquals("Cancel", button("queryStop").getText());
			assertNull(shown("querySlow"));
			assertFalse(argument(0).isEnabled());
			RowTree list = (RowTree) all(editor.getQueryPanel(), "queryNodes").get(0);
			Container row = (Container) list.getCellRenderer().getTreeCellRendererComponent(list, list.getPathForRow(0).getLastPathComponent(),
					false, false, true, 0, false);
			JLabel name = (JLabel) row.getComponent(0);
			assertFalse("the rows look off", name.isEnabled());
			assertNotNull("and keep their icons", name.getDisabledIcon());
			AbstractButton ask = button("ask");
			assertFalse(ask.isEnabled());
			assertEquals(WHEN_READY, ask.getToolTipText());

			// looking around
			MFrag other = editor.getModel().getDomainMFragList().get(1);
			editor.getModelTree().getCommands().open(other);
			assertSame(other, editor.getController().getCurrentMFrag());
			editor.getModelTree().getCommands().open(node("StarshipClass"));
			assertSame("the question stays what was asked", node("HarmPotential"), editor.getQueryPanel().getNode());

			// the menus
			for (AbstractButton item : items(editor.knowledgeBaseMenu())) {
				assertFalse(item.getName(), item.isEnabled());
				assertEquals(WHEN_READY, item.getToolTipText());
			}
			for (AbstractButton item : items(editor.moreMenu())) {
				assertEquals(item.getName(), "savePicture".equals(item.getName()), item.isEnabled());
			}
			RowTree model = (RowTree) editor.getModelTree().getTree();
			for (AbstractButton item : items(model.menuFor(node("StarshipClass")))) {
				assertFalse(item.getName(), item.isEnabled());
			}
			assertFalse(model.isPathEditable(model.getPathForRow(0)));

			// the commands themselves, which a key can reach
			editor.getModelTree().getCommands().addNode(Part.RESIDENT, editor.getController().getCurrentMFrag());
			assertEquals("You can change the model when the question ends.", status());
			editor.getModelTree().getCommands().addMFrag();
			editor.getModelTree().getCommands().delete(node("StarshipClass"));
			assertNotNull(editor.getModelTree().getCommands().rename(node("StarshipClass"), "Other"));
			assertNotNull(node("StarshipClass"));
			return null;
		});
		on(() -> {
			now[0] = 59000;
			return null;
		});
		waitUntil(() -> "Building the network\u2026 59 s".equals(shown("queryProgress")));
		assertNull(on(() -> shown("querySlow")));
		now[0] = 61000;
		waitUntil(() -> shown("querySlow") != null);
		assertEquals("This is taking long. You can stop it and try another algorithm in More \u203a Options.", on(() -> shown("querySlow")));
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			assertTrue(button("ask").isEnabled());
			assertTrue(button("askNow").isEnabled());
			assertNull(shown("queryProgress"));
			assertTrue(items(editor.knowledgeBaseMenu()).get(0).isEnabled());
			editor.getController().setCurrentMFrag(editor.getModel().getDomainMFragList().get(0));
			editor.getModelTree().getCommands().addNode(Part.RESIDENT, editor.getController().getCurrentMFrag());
			assertNotSame("You can change the model when the question ends.", status());
			return null;
		});
		assertTrue(nodes > 0);
	}

	private static List<AbstractButton> items(JPopupMenu menu) {
		List<AbstractButton> items = new ArrayList<>();
		for (Component item : menu.getComponents()) {
			if (item instanceof AbstractButton) {
				items.add((AbstractButton) item);
			}
		}
		assertFalse(items.isEmpty());
		return items;
	}

	@Test
	public void nodesCannotBeMovedOrDeletedMeanwhile() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		ask();
		on(() -> {
			editor.getModelTree().getCommands().open(node("StarshipClass"));
			Component shape = editor.getCanvas().getNodeUShape(node("StarshipClass"));
			Point before = shape.getLocation();
			drag(shape);
			assertEquals(before, shape.getLocation());
			assertFalse(editor.getCanvas().isStructureEditable());
			editor.getCanvas().deleteSelection();
			assertEquals("the Delete key says why", "You can change the model when the question ends.", status());
			editor.getCanvas().cutSelection();
			editor.getCanvas().DeleteSelectedShape();
			assertNotNull(node("StarshipClass"));
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			Component shape = editor.getCanvas().getNodeUShape(node("StarshipClass"));
			Point before = shape.getLocation();
			drag(shape);
			assertFalse("and now it moves", before.equals(shape.getLocation()));
			return null;
		});
	}

	private static void drag(Component shape) {
		int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
		int[] ids = {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_DRAGGED, MouseEvent.MOUSE_RELEASED};
		for (int i = 0; i < ids.length; i++) {
			int far = i == 0 ? 0 : 60;
			shape.dispatchEvent(new MouseEvent(shape, ids[i], i, InputEvent.BUTTON1_DOWN_MASK, x + (i == 2 ? 0 : far),
					y + (i == 2 ? 0 : far), 1, false, MouseEvent.BUTTON1));
		}
	}

	/** The panel of an entity or of evidence can be read, and its buttons that go somewhere work. */
	@Test
	public void theInspectorOnlyLooksAroundMeanwhile() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		slowDown(true);
		ask();
		on(() -> {
			esc();
			assertFalse(editor.isAsking());
			assertEquals("Building the network\u2026", status());
			editor.getSideBar().setSelectedIndex(2);
			RowTree tree = editor.getEntityTree().getTree();
			for (int i = 0; i < tree.getRowCount(); i++) {
				if (((unbbayes.prs.mebn.entity.Entity) RowTree.elementOf(tree.getPathForRow(i))).getName().equals("Starship")) {
					tree.setSelectionRow(i);
					break;
				}
			}
			assertFalse(all(editor.getInspector(), "entityName").get(0).isEnabled());
			assertFalse(button("deleteType").isEnabled());
			assertEquals(WHEN_READY, button("deleteType").getToolTipText());
			assertFalse(button("addEntity").isEnabled());
			assertTrue(button("entity").isEnabled());
			if (!all(editor.getInspector(), "allUsers").isEmpty()) {
				press("allUsers");
			}
			assertTrue(button("user").isEnabled());
			assertFalse("also after it filled itself again", button("ordered").isEnabled());
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			assertTrue(all(editor.getInspector(), "entityName").get(0).isEnabled());
			assertTrue(button("deleteType").isEnabled());
			assertTrue(button("addEntity").isEnabled());
			return null;
		});
	}

	/** Everything it is asked goes to PowerLoom, and is noted with its thread. */
	@Test
	public void noKnowledgeBaseCallRunsOnTheInterfaceThreadMeanwhile() throws Exception {
		loadSituation();
		List<String> here = Collections.synchronizedList(new ArrayList<>()), elsewhere = Collections.synchronizedList(new ArrayList<>());
		KnowledgeBase real = commands().getKnowledgeBase();
		commands().setKnowledgeBase((KnowledgeBase) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {KnowledgeBase.class}, (proxy, method, arguments) -> {
					(SwingUtilities.isEventDispatchThread() ? here : elsewhere).add(method.getName());
					try {
						return method.invoke(real, arguments);
					} catch (InvocationTargetException e) {
						throw e.getCause();
					}
				}));
		openAbout("HarmPotential", "ST4", "T0");
		slowDown(true);
		ask();
		here.clear();
		File saved = folder.newFile("saved.ubf");
		on(() -> {
			editor.knowledgeBaseMenu();
			editor.moreMenu();
			for (int tab = 0; tab < 4; tab++) {
				editor.getSideBar().setSelectedIndex(tab);
			}
			esc();
			editor.getEvidenceTree().getTree().setSelectionRow(0);
			editor.getEntityTree().getTree().setSelectionRow(0);
			editor.openAsk();
			editor.getQueryPanel().showState();
			window.getIO().save(saved, window.getPersistingGraph());
			return null;
		});
		assertEquals(Collections.emptyList(), here);
		assertTrue(saved.length() > 0);
		assertNotNull(new UbfIO().loadMebn(saved).getDomainResidentNode("HarmPotential"));
		slow.go.countDown();
		waitForTheEnd();
		assertFalse("the question did ask it", elsewhere.isEmpty());
		assertNotNull(on(() -> editor.getBeliefs().getAnswer()));
		on(() -> {
			commands().setKnowledgeBase(real); // so that it is emptied
			return null;
		});
	}

	@Test
	public void savingMakesNoKnowledgeBase() throws Exception {
		File saved = folder.newFile("saved.ubf");
		on(() -> {
			window.getIO().save(saved, window.getPersistingGraph());
			assertNull(commands().getKnowledgeBaseInUse());
			return null;
		});
		assertTrue(saved.length() > 0);
	}

	@Test
	public void aModelInAnOntologyIsNotSavedMeanwhile() throws Exception {
		openAbout("StarshipClass", "ST9");
		editor.getModel().setStorageImplementor((IBridgeImplementor) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {IBridgeImplementor.class}, (proxy, method, arguments) -> null));
		slowDown(true);
		ask();
		File saved = folder.newFile("saved.ubf");
		on(() -> {
			assertEquals("You can look around. Saving and editing resume when the answer is ready.", shown("queryLookAround"));
			try {
				window.getIO().save(saved, window.getPersistingGraph());
				fail("the question reads the ontology");
			} catch (IOException e) {
				assertEquals("This model is in an ontology, which the question is reading. Save again when the question ends.", e.getMessage());
			}
			return null;
		});
		assertEquals("nothing was written", 0, saved.length());
	}

	@Test
	public void cancelStopsTheEngineAndThenEditingResumes() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		ask();
		on(() -> {
			press("queryStop");
			assertEquals("Stopping\u2026", shown("queryProgress"));
			assertFalse(button("queryStop").isEnabled());
			assertTrue("until the engine has stopped", editor.isPaused());
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			assertFalse(editor.isPaused());
			assertEquals("The question was stopped. You can edit again.", status());
			assertNull(editor.getBeliefs().getAnswer());
			assertTrue("the question can be asked again", button("askNow").isEnabled());
			assertEquals(Arrays.asList("ST9"), editor.getQueryPanel().getNames());
			return null;
		});
	}

	@Test
	public void stopWaitingDropsTheAnswerAndTheNextQuestionWaits() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(false);
		ask();
		on(() -> {
			assertEquals("Stop waiting", button("queryStop").getText());
			press("queryStop");
			assertEquals("The last question is still finishing. Editing resumes when it ends.", shown("queryLookAround"));
			assertTrue(editor.isPaused());
			assertFalse("no second question", button("ask").isEnabled());
			assertFalse(isShown(button("askNow")));
			editor.getQueryPanel().askNow();
			assertNull(shown("queryProgress"));
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			assertFalse(editor.isPaused());
			assertNull("the late answer is dropped", editor.getBeliefs().getAnswer());
			assertTrue(button("askNow").isEnabled());
			return null;
		});
	}

	@Test
	public void anotherWindowSaysWhoIsAnswering() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		ask();
		MEBNEditor[] other = new MEBNEditor[1];
		on(() -> {
			other[0] = new MEBNEditor(new UbfIO().loadMebn(new File(FOLDER, "StarTrek.ubf")), null, Locale.ENGLISH);
			other[0].openAsk();
			other[0].getQueryPanel().setNode(other[0].getModel().getDomainResidentNode("StarshipClass"));
			JTextArea busy = (JTextArea) all(other[0].getQueryPanel(), "queryBusy").get(0);
			AbstractButton ask = (AbstractButton) all(other[0].getQueryPanel(), "askNow").get(0);
			((JTextField) all(other[0].getQueryPanel(), "argumentField").get(0)).setText("ST9");
			assertTrue(busy.isVisible());
			assertEquals("StarTrek.ubf is answering a question.", busy.getText());
			assertFalse(ask.isEnabled());
			assertFalse("only the window that asked is paused", other[0].isPaused());
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			other[0].getQueryPanel().showState(); // the panel looks again by itself, twice a second
			assertTrue(((AbstractButton) all(other[0].getQueryPanel(), "askNow").get(0)).isEnabled());
			other[0].close();
			return null;
		});
	}

	/** The classic editor and the other tools take the lock with words of their own. */
	@Test
	public void askIsOffWhileSomethingElseHasTheEngine() throws Exception {
		openAbout("StarshipClass", "ST9");
		try (EngineLock.Hold hold = EngineLock.getInstance().acquireNow("a query on LSERA")) {
			on(() -> {
				editor.getQueryPanel().showState();
				assertFalse(button("askNow").isEnabled());
				assertTrue(shown("queryBusy"), shown("queryBusy").contains("a query on LSERA"));
				return null;
			});
		}
	}

	/** Closing it doesn't wait for the engine, and the next question does. */
	@Test
	public void aWindowClosedMeanwhileIsFreedWhenTheEngineEnds() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(false);
		ask();
		WeakReference<Object> model = new WeakReference<>(editor.getModel());
		WeakReference<Object> closed = new WeakReference<>(editor);
		CountDownLatch go = slow.go;
		on(() -> {
			window.setClosed(true);
			window.dispose();
			assertNotNull("the engine goes on", QueryRun.getCurrent());
			return null;
		});
		window = null;
		editor = null;
		slow = null;
		go.countDown();
		waitForTheEnd();
		assertTrue(answers.isEmpty());
		new TypeContainer(); // the engine keeps the built-in types of the last model that was made, and with them that model
		for (int i = 0; i < 50 && (closed.get() != null || model.get() != null); i++) {
			System.gc();
			Thread.sleep(20);
		}
		assertNull("the editor", closed.get());
		assertNull("the model", model.get());
	}

	// ---- when there is no answer ----

	@Test
	public void aModelWithoutResidentNodesOffersToAddOne() throws Exception {
		open(new MultiEntityBayesianNetwork("New"), null);
		on(() -> {
			press("ask");
			assertEquals("This model has no resident nodes yet.", shown("queryMessageTitle"));
			press("queryAddResident");
			return null;
		});
		on(() -> {
			assertTrue(editor.isAsking());
			assertNull(shown("queryMessageTitle"));
			assertNotNull("the new node is picked", editor.getQueryPanel().getNode());
			return null;
		});
	}

	@Test
	public void typesWithoutEntitiesAreNamed() throws Exception {
		on(() -> {
			commands().clearFindings();
			editor.getController().editedElsewhere();
			editor.openAsk();
			editor.getQueryPanel().setNode(node("HarmPotential"));
			assertEquals("This model has no Starship or TimeStep entities yet.", shown("queryMessageTitle"));
			assertEquals("Load evidence, or add them in the Entities tab.", shown("queryMessageText"));
			assertFalse(argument(1).isEnabled());
			assertFalse(button("askNow").isEnabled());
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> SITUATION);
			press("queryLoad");
			return null;
		});
		on(() -> {
			assertNull("the panel has read the model again", shown("queryMessageTitle"));
			assertTrue(argument(0).getItemCount() > 1);
			assertTrue(button("askNow").isEnabled());
			editor.getQueryPanel().setNode(node("StarshipClass"));
			return null;
		});
	}

	@Test
	public void aFailureSaysWhyAndWhereAndKeepsTheQuestion() throws Exception {
		openAbout("StarshipClass", "ST9");
		commands().setSSBNGenerator((ISSBNGenerator) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] {ISSBNGenerator.class}, (proxy, method, arguments) -> {
					if (method.getName().equals("generateSSBN")) {
						throw new Exception(new IllegalStateException("The table of HarmPotential__ST9__T0 is empty"));
					}
					return method.getReturnType() == boolean.class ? (Object) false : method.getReturnType() == int.class ? 0 : null;
				}));
		String mfrag = node("HarmPotential").getMFrag().getName();
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
		on(() -> {
			String title = "The network could not be built. The problem is in " + mfrag + ".";
			assertEquals(title, shown("queryMessageTitle"));
			assertEquals("The table of HarmPotential__ST9__T0 is empty", shown("queryMessageText"));
			assertEquals("a screen reader says it", title + " The table of HarmPotential__ST9__T0 is empty", status());
			assertTrue(isShown(button("queryDetails")));
			assertEquals(Arrays.asList("ST9"), editor.getQueryPanel().getNames());
			assertFalse(editor.isPaused());
			assertNull(editor.getBeliefs().getAnswer());
			type(0, "ST8");
			assertNull("it was about another question", shown("queryMessageTitle"));
			return null;
		});
	}

	/** With the exception of the engine, whose own message is a paragraph about the program's memory. */
	@Test
	public void aTableThatIsTooLargeIsSaidInWords() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		((LaskeySSBNGenerator) commands().getSSBNGenerator()).setMaxTableCells(1000);
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
		on(() -> {
			String said = shown("queryMessageText");
			assertTrue(said, said.matches("The table of \\w+\\(\\w+(, \\w+)*\\) would have [\\d,]+ numbers, and the limit is 1,000\\."
					+ " With fewer entities in the knowledge base, it gets smaller\\."));
			assertTrue(isShown(button("queryDetails")));
			return null;
		});
	}

	@Test
	public void theSizesFollowTheLanguage() throws Exception {
		loadSituation();
		Words en = new Words(Locale.ENGLISH), pt = new Words(new Locale("pt"));
		Exception table = new Exception(new SSBNTableTooLargeException("heap", "DangerToSelf__ST0_T0", 9, 4100625, 1048576));
		assertEquals("The table of DangerToSelf(ST0, T0) would have 4,100,625 numbers, and the limit is 1,048,576."
				+ " With fewer entities in the knowledge base, it gets smaller.", QueryProblem.reason(table, editor.getModel(), en));
		assertTrue(QueryProblem.reason(table, editor.getModel(), pt).contains("4.100.625"));
		assertTrue("the whole message is in the details", QueryProblem.log(table).contains("heap"));
		assertEquals("The table of DangerToSelf(ST0, T0) would have more numbers than the limit, 1,048,576."
				+ " With fewer entities in the knowledge base, it gets smaller.",
				QueryProblem.reason(new SSBNTableTooLargeException("", "DangerToSelf__ST0_T0", 90, Long.MAX_VALUE, 1048576), editor.getModel(), en));
		assertEquals("The network for this question would need more than 5,000 numbers, which is the limit."
				+ " With fewer entities in the knowledge base, it gets smaller.",
				QueryProblem.reason(new SSBNTableTooLargeException("", "A, B", -1, 9000, 5000), editor.getModel(), en));
		assertEquals("a name that can't be read stays", "Other__X", QueryProblem.asQuestion("Other__X", editor.getModel()));
	}

	/** The situation says a value that the model rules out. */
	@Test
	public void impossibleEvidenceIsSaid() throws Exception {
		open(new File("../../examples/mebn/StarTrek/StarTrek_Laxmi.ubf"));
		on(() -> {
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> new File("../../examples/mebn/StarTrek/KB_Laxmi.plm"));
			editor.getKnowledgeBase().load();
			return null;
		});
		openAbout("OperatorSpecies", "ST0");
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
		on(() -> {
			assertEquals("The evidence leaves no answer.", shown("queryMessageTitle"));
			assertTrue(shown("queryMessageText").startsWith("These observations can't all be true"));
			assertNull("no answer with zeros", editor.getBeliefs().getAnswer());
			esc();
			editor.openAsk();
			assertEquals("closing the panel changes nothing", "The evidence leaves no answer.", shown("queryMessageTitle"));
			// what the text asks for: the reason is gone with the observations
			commands().clearFindings();
			editor.getController().editedElsewhere();
			return null;
		});
		on(() -> { // the editor is told after the event
			assertFalse("The evidence leaves no answer.".equals(shown("queryMessageTitle")));
			return null;
		});
	}

	/** HarmPotential(ST0, T0) depends on none of the observations that can't be true, and is refused all the same (#4652). */
	@Test
	public void impossibleEvidenceElsewhereIsSaidToo() throws Exception {
		open(new File("../../examples/mebn/StarTrek/StarTrek_Laxmi.ubf"));
		on(() -> {
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> new File("../../examples/mebn/StarTrek/KB_Laxmi.plm"));
			editor.getKnowledgeBase().load();
			return null;
		});
		openAbout("HarmPotential", "ST0", "T0");
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
		on(() -> {
			assertEquals("The evidence leaves no answer.", shown("queryMessageTitle"));
			assertNull(editor.getBeliefs().getAnswer());
			return null;
		});
	}

	/** The model changes while the panel is closed. */
	@Test
	public void aFailureIsForgottenWhenTheModelChanges() throws Exception {
		openAbout("HarmPotential", "ST4", "T0");
		on(() -> {
			editor.getQueryPanel().showFailure("Old", "news", "details", null);
			assertEquals("Old", shown("queryMessageTitle"));
			esc();
			editor.getController().editedElsewhere();
			return null;
		});
		on(() -> {
			editor.openAsk();
			assertFalse("Old".equals(shown("queryMessageTitle")));
			assertFalse(isShown(all(editor.getQueryPanel(), "queryDetails").get(0)));
			return null;
		});
	}

	/** The inspector's pages edit the model at once, the description at each letter (#2878), so they wait too. */
	@Test
	public void theInspectorsPagesAreOffDuringAQuestion() throws Exception {
		loadSituation();
		openAbout("HarmPotential", "ST4", "T0");
		slowDown(true);
		ask();
		InputNode input = editor.getModel().getDomainMFragList().stream().flatMap(mfrag -> mfrag.getInputNodeList().stream())
				.filter(one -> MFragNodeShape.homeOf(one) != null && !MFragNodeShape.homeOf(one).getOrdinaryVariableList().isEmpty())
				.findFirst().get();
		on(() -> {
			esc(); // the question goes on; the inspector is back
			editor.getModelTree().getCommands().open(node("DangerToSelf"));
			return null;
		});
		on(() -> {
			assertTrue(editor.isPaused());
			assertPagesOff("editArguments", "editStates", "editTable", "description", "colour", "nodeName");
			assertTrue("looking around goes on", button("parent").isEnabled());
			SwingUtilities.updateComponentTreeUI(editor); // another theme: the page fills itself again
			assertPagesOff("editArguments", "editStates", "editTable", "description", "colour", "nodeName");
			editor.getController().editedElsewhere(); // whatever tells it to read the model again
			return null;
		});
		on(() -> {
			assertPagesOff("editArguments", "editStates", "editTable", "description", "colour", "nodeName");
			editor.getModelTree().getCommands().open(input);
			return null;
		});
		on(() -> {
			assertPagesOff("chooseCopied", "inputArgument", "description", "colour");
			assertTrue(button("openHome").isEnabled());
			editor.getModelTree().getCommands().open(editor.getController().getCurrentMFrag());
			return null;
		});
		on(() -> {
			assertPagesOff("nodeName", "description");
			editor.getModelTree().getCommands().open(node("DangerToSelf"));
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			assertFalse(editor.isPaused());
			for (String name : new String[] {"editArguments", "editStates", "editTable", "description", "colour"}) {
				JComponent control = (JComponent) all(editor.getInspector(), name).get(0);
				assertTrue(name, control.isEnabled());
				assertFalse(name, WHEN_READY.equals(control.getToolTipText()));
			}
			return null;
		});
	}

	private void assertPagesOff(String... names) {
		for (String name : names) {
			List<Component> found = all(editor.getInspector(), name);
			assertFalse("no " + name, found.isEmpty());
			for (Component one : found) {
				JComponent control = (JComponent) one;
				assertFalse(name + " is on", control.isEnabled());
				assertEquals(name, WHEN_READY, control.getToolTipText());
			}
		}
	}

	// ---- opening and closing ----

	@Test
	public void escClosesThePanelAndThenTheInspector() throws Exception {
		on(() -> {
			editor.getModelTree().getCommands().open(node("HarmPotential"));
			assertTrue(editor.getColumns().isPanelOpen());
			key(java.awt.event.KeyEvent.VK_ENTER, Shortcuts.menuMask());
			assertTrue(editor.isAsking());
			esc();
			return null;
		});
		on(() -> {
			assertFalse(editor.isAsking());
			assertTrue("the inspector is back", editor.getColumns().isPanelOpen());
			assertEquals("Resident node", editor.getInspector().getTitle());
			assertTrue("with the focus in it", SwingUtilities.isDescendingFrom(editor.getFocusAskedFor(), editor.getInspector()));
			esc();
			assertFalse(editor.getColumns().isPanelOpen());
			editor.openAsk();
			assertTrue(editor.getColumns().isPanelOpen());
			esc();
			return null;
		});
		assertFalse("it was closed before", on(() -> editor.getColumns().isPanelOpen()));
	}

	/** The status line has the way back to a panel that was closed during a question. */
	@Test
	public void thePanelComesBackWithShow() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		ask();
		on(() -> {
			esc();
			assertFalse(editor.isAsking());
			assertTrue(editor.isPaused());
			List<AbstractButton> show = new ArrayList<>();
			buttons(editor.getStatus(), show);
			show.removeIf(button -> !"Show".equals(button.getText()));
			assertEquals(1, show.size());
			press(show.get(0));
			assertTrue(editor.isAsking());
			assertNotNull(shown("queryProgress"));
			return null;
		});
	}

	/** A key that has to wait says so in the same line, which must not take the way back away. */
	@Test
	public void showStaysBesideWhatAKeySays() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		ask();
		on(() -> {
			editor.getCanvas().deleteSelection();
			assertFalse("the panel is there", button("statusAction").isVisible());
			esc();
			editor.getCanvas().deleteSelection();
			assertEquals("You can change the model when the question ends.", status());
			assertTrue(button("statusAction").isVisible());
			press("statusAction");
			assertTrue(editor.isAsking());
			assertTrue("Cancel can be reached", isShown(button("queryStop")));
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		on(() -> {
			esc();
			editor.getStatus().setText("Something else");
			assertFalse("no question runs", button("statusAction").isVisible());
			return null;
		});
	}

	private static void buttons(Container parent, List<AbstractButton> found) {
		for (Component child : parent.getComponents()) {
			if (child instanceof AbstractButton && child.isVisible()) {
				found.add((AbstractButton) child);
			} else if (child instanceof Container) {
				buttons((Container) child, found);
			}
		}
	}

	/** The answer comes from the model, so what is only typed in the table goes into it, or nothing is asked. */
	@Test
	public void aTypedTableIsAppliedFirst() throws Exception {
		openAbout("StarshipClass", "ST9");
		slowDown(true);
		List<String> asked = new ArrayList<>(), told = new ArrayList<>();
		TableDock.Typed[] answer = {TableDock.Typed.CANCEL};
		String table = node("StarshipClass").getTableFunction();
		on(() -> {
			editor.setWarn(told::add);
			editor.openTable(node("StarshipClass"));
			editor.openAsk();
			text().setText(table + "\n ");
			editor.setAskToApply(name -> {
				asked.add(name);
				return answer[0];
			});
			press("askNow");
			assertEquals("only spaces at the end: nothing to apply", Collections.emptyList(), asked);
			assertFalse("the script can only be looked at", text().isEditable());
			assertTrue("in its own colours", text().isEnabled());
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
		slowDown(true);
		on(() -> {
			assertTrue(text().isEditable());
			text().setText(table.replaceFirst("=", " ="));
			press("askNow");
			assertEquals(Arrays.asList("StarshipClass"), asked);
			assertNull("nothing was asked", QueryRun.getCurrent());
			assertFalse(editor.isPaused());
			assertEquals(table, node("StarshipClass").getTableFunction());
			text().setText("[ " + table.trim() + " x");
			press("askNow");
			assertEquals("a script with a problem can't be applied", 1, asked.size());
			assertEquals(told.toString(), 1, told.size());
			assertNull(QueryRun.getCurrent());
			text().setText(table.replaceFirst("=", " ="));
			answer[0] = TableDock.Typed.APPLY;
			press("askNow");
			assertEquals(table.replaceFirst("=", " ="), node("StarshipClass").getTableFunction());
			assertTrue(editor.isPaused());
			return null;
		});
		slow.go.countDown();
		waitForTheEnd();
	}

	/** @return the node that the <i>Beliefs</i> view has the answer of */
	private String asked() {
		return editor.getBeliefs().getAnswer().nameOf(editor.getBeliefs().getAnswer().getAsked());
	}

	private void askAndWait(String node, String... names) throws Exception {
		openAbout(node, names);
		on(() -> {
			press("askNow");
			return null;
		});
		waitForTheEnd();
	}

	/** Somebody who is still writing one table can ask about the others (#3819). */
	@Test
	public void aTableWithAProblemStopsOnlyTheQuestionsThatNeedIt() throws Exception {
		loadSituation();
		on(() -> {
			node("DangerToSelf").setTableFunction("if any");
			return null;
		});
		askAndWait("HarmPotential", "ST4", "T0");
		on(() -> {
			assertNull(shown("queryMessageTitle"));
			assertTrue(asked(), asked().equalsIgnoreCase("HarmPotential(ST4, T0)"));
			return null;
		});
		askAndWait("DangerToSelf", "ST0", "T0");
		on(() -> {
			assertEquals("The network could not be built. The problem is in " + node("DangerToSelf").getMFrag().getName() + ".", shown("queryMessageTitle"));
			assertEquals("The table of DangerToSelf has a problem. Correct it and ask again.", shown("queryMessageText"));
			assertTrue("the engine's own message is there too", isShown(button("queryDetails")));
			return null;
		});
	}

	/** The table of WineSugar in this example can't be read. */
	@Test
	public void anExampleWithSuchATableAnswersToo() throws Exception {
		open(new File("../../examples/mebn/WineAndPizza/WineAndPizza.ubf"));
		assertTrue(TableCheck.isRefused(node("WineSugar"), new Words(Locale.ENGLISH)));
		on(() -> {
			ObjectEntityContainer all = editor.getModel().getObjectEntityContainer();
			all.addEntityInstance(all.getObjectEntityByName("Wine").addInstance("wine1"));
			editor.getController().editedElsewhere();
			return null;
		});
		askAndWait("WineBody", "wine1");
		on(() -> {
			assertNull(shown("queryMessageTitle"));
			assertTrue(asked(), asked().equalsIgnoreCase("WineBody(wine1)"));
			return null;
		});
		askAndWait("WineType", "wine1"); // it depends on WineSugar
		on(() -> {
			assertEquals("The table of WineSugar has a problem. Correct it and ask again.", shown("queryMessageText"));
			return null;
		});
	}

	/** Its MFrag isn't on the canvas, and the question isn't about that node: it must still be there to ask again (#3897). */
	@Test
	public void theLinkOpensTheTableAndTheQuestionStays() throws Exception {
		open(new File("../../examples/mebn/WineAndPizza/WineAndPizza.ubf"));
		on(() -> {
			ObjectEntityContainer all = editor.getModel().getObjectEntityContainer();
			all.addEntityInstance(all.getObjectEntityByName("Wine").addInstance("wine1"));
			editor.getController().editedElsewhere();
			return null;
		});
		askAndWait("WineType", "wine1");
		on(() -> {
			MFrag other = editor.getModel().getDomainMFragList().stream().filter(one -> one != node("WineSugar").getMFrag()).findFirst().get();
			editor.getController().setCurrentMFrag(other);
			AbstractButton link = button("queryEditTable");
			assertTrue(isShown(link));
			assertEquals("Edit table", link.getText());
			assertTrue("the keyboard reaches it", link.isFocusable());
			assertEquals("a screen reader says which", shown("queryMessageText"), link.getAccessibleContext().getAccessibleDescription());
			press(link);
			return null;
		});
		on(() -> { // the panel hears of the selection after the click
			assertSame(node("WineSugar"), editor.getDock().getTable().getNode());
			assertSame(node("WineSugar").getMFrag(), editor.getController().getCurrentMFrag());
			assertQuestion("WineType", "wine1");
			assertEquals("The table of WineSugar has a problem. Correct it and ask again.", shown("queryMessageText"));

			text().setText("[ Dry = 1 ]".replace("Dry", node("WineSugar").getPossibleValueList().get(0).getName()));
			assertTrue(editor.getDock().getTable().apply());
			return null;
		});
		on(() -> {
			assertQuestion("WineType", "wine1");
			return null;
		});
	}

	private void assertQuestion(String node, String... names) {
		assertTrue("the panel is there", isShown(button("askNow")));
		assertSame(node(node), editor.getQueryPanel().getNode());
		assertEquals(Arrays.asList(names), editor.getQueryPanel().getNames());
	}

	/** No link if a table isn't the reason, and none to a node that was deleted meanwhile. */
	@Test
	public void theLinkIsThereOnlyForATable() throws Exception {
		loadSituation();
		on(() -> {
			editor.openAsk();
			QueryPanel panel = editor.getQueryPanel();
			ResidentNode danger = node("DangerToSelf");
			panel.showFailure("Title", "text", "log", null);
			assertFalse(isShown(button("queryEditTable")));
			panel.showFailure("Title", "text", "log", danger);
			assertTrue(isShown(button("queryEditTable")));
			danger.setTableFunction("if any");
			Exception named = new Exception("DangerToSelf__ST0_T0 has a problem");
			assertSame(danger, QueryProblem.tableOf(named, editor.getModel(), new Words(Locale.ENGLISH)));
			assertNull("too large is the reason", QueryProblem.tableOf(new Exception("DangerToSelf", new OutOfMemoryError()), editor.getModel(),
					new Words(Locale.ENGLISH)));
			danger.delete();
			panel.showState();
			assertFalse("the node is gone", isShown(button("queryEditTable")));
			return null;
		});
	}

	private ScriptText text() {
		return editor.getDock().getTable().getScript();
	}

	/** Every text of the panel is in both languages. */
	@Test
	public void theReasonLeavesOutTheNamesOfClasses() {
		Words words = new Words(Locale.ENGLISH);
		assertEquals("There is no reason given. Show details has the whole error.", QueryProblem.reason(new NullPointerException(), editor.getModel(), words));
		assertEquals("no parents", QueryProblem.reason(new Exception(new Exception(new IOException("no parents"))), editor.getModel(), words));
		assertEquals("There isn't enough memory for this network.",
				QueryProblem.reason(new Exception(new OutOfMemoryError("Java heap space")), editor.getModel(), words));
	}
}
