package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.text.StyleConstants;
import javax.swing.tree.TreePath;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.exception.MEBNException;

/** The probability table under the canvas (#2883). The first tests need no display. */
public class TableTest {

	private final Words words = new Words(Locale.ENGLISH);
	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private JFrame frame;
	private final List<String> asked = new ArrayList<>();
	private TableDock.Typed answer = TableDock.Typed.CANCEL;

	@Before
	public void openStarTrek() throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			on(() -> {
				editor.close();
				frame.dispose();
				return null;
			});
		}
	}

	private static <T> T on(Callable<T> step) throws Exception {
		FutureTask<T> task = new FutureTask<>(step);
		SwingUtilities.invokeLater(task);
		return task.get(60, TimeUnit.SECONDS);
	}

	private ResidentNode node(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals(name)) {
					return node;
				}
			}
		}
		throw new AssertionError(name);
	}

	private void open(String name) throws Exception {
		open(name, 1280, 800);
	}

	private void open(String name, int width, int height) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setAskAboutTable((node, problem) -> {
				asked.add(node + (problem == null ? "" : ": " + problem));
				return answer;
			});
			frame = new JFrame();
			frame.setFocusableWindowState(false); // a test never takes the keyboard
			frame.add(editor);
			frame.setSize(width, height);
			frame.setVisible(true);
			editor.openTable(node(name));
			return null;
		});
		on(() -> null); // what the opening left for later
	}

	private TablePanel table() {
		return editor.getDock().getTable();
	}

	private ScriptText script() {
		return table().getScript();
	}

	private static Component find(Container in, String name) {
		for (Component child : in.getComponents()) {
			if (name.equals(child.getName())) {
				return child;
			}
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void press(String name) {
		((AbstractButton) find(editor, name)).doClick(0);
	}

	private void press(String name, String text) {
		List<AbstractButton> found = new ArrayList<>();
		buttons(table(), name, found);
		found.stream().filter(button -> button.getText().equals(text)).findFirst().get().doClick(0);
	}

	private static void buttons(Container in, String name, List<AbstractButton> found) {
		for (Component child : in.getComponents()) {
			if (child instanceof AbstractButton && name.equals(child.getName())) {
				found.add((AbstractButton) child);
			} else if (child instanceof Container) {
				buttons((Container) child, name, found);
			}
		}
	}

	private String answered() {
		return ((javax.swing.JLabel) find(table(), "tableAnswer")).getText();
	}

	// ---- without a window ----

	/** The compiler of the program decides, so nothing that the engine can use is called wrong. */
	@Test
	public void everyTableOfTheExampleHasNoProblem() {
		int tables = 0;
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				TableCheck check = TableCheck.of(node, node.getTableFunction() == null ? "" : node.getTableFunction(), words);
				assertFalse(node.getName() + check.getFindings(), check.isRefused());
				tables++;
			}
		}
		assertTrue(tables > 10);
	}

	@Test
	public void checkingFindsEveryProblemAndChangesNothing() {
		ResidentNode danger = node("DangerToSelf");
		String before = danger.getTableFunction();
		ICompiler compiler = danger.getCompiler();
		TableCheck check = TableCheck.of(danger, before.replaceFirst("OperatorSpecies", "OperatorSpecie").replaceFirst("HarmPotential", "Harm"), words);
		assertTrue(check.isRefused());
		assertEquals(2, check.getFindings().size());
		assertEquals(1, check.getFindings().get(0).line);
		assertTrue(check.getFindings().get(0).message, check.getFindings().get(0).message.contains("OperatorSpecie"));
		assertTrue(check.getFindings().get(0).message, check.getFindings().get(0).message.contains("ine 1"));
		assertEquals(before, danger.getTableFunction());
		assertSame(compiler, danger.getCompiler());
		assertFalse("no script is one: every state is equally likely", TableCheck.of(danger, "", words).isRefused());
	}

	/** @return a compiler that a plug-in brought, which refuses a script with "bad" in it. @param read gets each script that it is given */
	private static ICompiler ofAPlugin(List<String> read) {
		return (ICompiler) Proxy.newProxyInstance(TableTest.class.getClassLoader(), new Class<?>[] {ICompiler.class}, (proxy, method, given) -> {
			switch (method.getName()) {
			case "init":
				read.add((String) given[0]);
				return null;
			case "parse":
				if (read.get(read.size() - 1).contains("bad")) {
					throw new MEBNException("not mine");
				}
				return null;
			case "getIndex":
				return 2;
			default:
				throw new UnsupportedOperationException(method.getName());
			}
		});
	}

	/** It may keep what it read, so it reads a script only when that goes into the model, and has the model's one after refusing it. */
	@Test
	public void aCompilerOfAPluginReadsOnlyWhatIsApplied() {
		ResidentNode danger = node("DangerToSelf");
		List<String> read = new ArrayList<>();
		danger.setCompiler(ofAPlugin(read));
		read.clear();
		assertTrue(TableCheck.of(danger, "a\nbad", words).isLater());
		assertEquals(Collections.emptyList(), read);
		TableCheck check = TableCheck.beforeApplying(danger, "a\nbad", words);
		assertTrue(check.isRefused());
		assertEquals("not mine", check.getFindings().get(0).message);
		assertEquals(2, check.getFindings().get(0).line);
		assertEquals(Arrays.asList("a\nbad", danger.getTableFunction()), read);
		assertFalse(TableCheck.beforeApplying(danger, "good", words).isRefused());
	}

	@Test
	public void whatIsInsertedFitsTheScript() {
		ResidentNode danger = node("DangerToSelf");
		ScriptParts parts = new ScriptParts(danger);
		assertTrue(parts.getParents().containsAll(Arrays.asList("HarmPotential", "OperatorSpecies")));
		ScriptParts.Insertion any = parts.condition(true, "", 0);
		assertTrue(any.text, any.text.startsWith("if any st have (  ) [\n  ") && any.text.endsWith("\n]"));
		assertEquals("if any st have ( ", any.text.substring(0, any.cursor));
		String script = any.text.substring(0, any.cursor) + "HarmPotential = true" + any.text.substring(any.cursor);
		ScriptParts.Insertion more = parts.condition(false, script, script.length());
		assertTrue("after a row it goes on", more.text.startsWith(" else if all st have ("));
		script += parts.otherwise(script, script.length()).text;
		TableCheck check = TableCheck.of(danger, script, words);
		assertTrue(script + check.getFindings(), check.getFindings().isEmpty());

		assertEquals("HarmPotential", parts.parentBefore(script, script.indexOf("= true")));
		assertNull(parts.parentBefore(script, script.length()));
		assertTrue(parts.statesOfParent("OperatorSpecies").contains("Romulan"));

		assertEquals(" x", ScriptParts.name("x", "a=", 2, 2).text);
		assertEquals("no word grows together with another", " x ", ScriptParts.name("x", "ab", 1, 1).text);
		assertEquals("x", ScriptParts.name("x", "( )", 2, 2).text);
		ScriptParts.Insertion min = ScriptParts.function("MIN", "", 0, 0);
		assertEquals("MIN( |; )", min.text.substring(0, min.cursor) + "|" + min.text.substring(min.cursor + 1));
	}

	// ---- in the editor ----

	@Test
	public void theTableOpensUnderItsMFrag() throws Exception {
		open("DangerToSelf");
		on(() -> {
			Component canvas = SwingUtilities.getAncestorOfClass(javax.swing.JScrollPane.class, editor.getCanvas());
			assertTrue("both show", canvas.isShowing() && table().isShowing());
			assertTrue(canvas.getHeight() > 100 && table().getHeight() > 200);
			assertTrue("the table is below", canvas.getLocationOnScreen().y + canvas.getHeight() <= table().getLocationOnScreen().y);
			assertEquals("DangerToSelf_MFrag", editor.getController().getCurrentMFrag().getName());
			assertSame(node("DangerToSelf"), editor.getController().getSelection());
			assertTrue("its node is in sight", editor.getCanvas().getVisibleRect()
					.contains(editor.getCanvas().getNodeUShape(node("DangerToSelf")).getBounds()));
			assertEquals("\u2713 No problems", answered());
			assertFalse("nothing to apply", find(table(), "applyTable").isEnabled());
			assertEquals("Close", ((AbstractButton) find(table(), "cancelTable")).getText());
			JSplitPane split = (JSplitPane) find(editor, "tableHeight");
			int height = table().getHeight();
			split.setDividerLocation(split.getDividerLocation() - 60);
			split.validate();
			assertEquals("the border can be moved", height + 60, table().getHeight());
			ScriptText before = script();
			editor.openTable(node("DangerToSelf"));
			assertSame(before, script());
			press("cancelTable");
			assertNull(table());
			assertTrue(canvas.isShowing());
			return null;
		});
	}

	@Test
	public void applyIsOffWhileThereIsAProblem() throws Exception {
		open("DangerToSelf");
		String before = node("DangerToSelf").getTableFunction();
		on(() -> {
			script().setText(before.replaceFirst("OperatorSpecies", "OperatorSpecie"));
			table().check();
			assertTrue(answered(), answered().contains("ine 1"));
			assertFalse(find(table(), "applyTable").isEnabled());
			assertFalse("nor from the keyboard or another way", table().apply());
			assertEquals(before, node("DangerToSelf").getTableFunction());
			press("goToLine");
			assertEquals("OperatorSpecie", script().getSelectedText());
			assertNull("this language's checker has no fix to click", find(table(), "writeFix"));
			TableCheck.Finding wrong = new TableCheck.Finding(1, script().getSelectionStart(), script().getSelectionEnd(), "Line 1", "OperatorSpecies");
			table().show(new TableCheck(Arrays.asList(wrong), true, false));
			press("writeFix");
			assertEquals("\u2713 No problems", answered());
			assertFalse("it is what the model has", find(table(), "applyTable").isEnabled());
			script().setText(before.replaceFirst("Low = 0", "Low = 0.0"));
			table().check();
			assertTrue(find(table(), "applyTable").isEnabled());
			assertEquals("Cancel", ((AbstractButton) find(table(), "cancelTable")).getText());
			press("applyTable");
			assertTrue(node("DangerToSelf").getTableFunction().contains("Low = 0.0"));
			assertNotNull("it stays open", table());
			assertEquals("The table of DangerToSelf(s, t) is in the model now.", editor.getStatus().getText());
			return null;
		});
	}

	/** Without a click: the pause is enough. */
	@Test
	public void theTextIsCheckedWhenTypingPauses() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().getDocument().insertString(0, "x ", null);
			return null;
		});
		for (int i = 0; i < 100 && on(() -> answered().startsWith("\u2713")); i++) {
			Thread.sleep(50);
		}
		assertFalse(on(() -> answered().startsWith("\u2713")));
	}

	@Test
	public void leavingWithChangesAsks() throws Exception {
		open("DangerToSelf");
		String before = node("DangerToSelf").getTableFunction(), changed = before.replaceFirst("Low = 0", "Low = 0.0");
		on(() -> {
			script().setText(changed);
			press("cancelTable");
			assertEquals(Arrays.asList("DangerToSelf"), asked);
			assertEquals("Cancel stays", changed, script().getScript());
			editor.openTable(node("ZoneMD"));
			assertEquals("another table asks too", 2, asked.size());
			assertSame(node("DangerToSelf"), table().getNode());
			editor.getModelTree().getCommands().open(node("ZoneMD"));
			assertEquals("looking at another MFrag doesn't leave it", 2, asked.size());
			assertSame(node("DangerToSelf"), table().getNode());

			answer = TableDock.Typed.APPLY;
			editor.openTable(node("ZoneMD"));
			assertEquals(changed, node("DangerToSelf").getTableFunction());
			assertSame(node("ZoneMD"), table().getNode());

			script().setText("x");
			answer = TableDock.Typed.DISCARD;
			press("cancelTable");
			assertTrue("it says why it can't be applied: " + asked, asked.get(3).startsWith("ZoneMD: "));
			assertNull(table());
			assertNotEquals("x", node("ZoneMD").getTableFunction());
			return null;
		});
	}

	@Test
	public void theQuestionOffersApplyOnlyWithoutAProblem() throws Exception {
		open("DangerToSelf");
		on(() -> {
			assertEquals(Arrays.asList("Apply", "Discard", "Cancel"), Arrays.asList(editor.tableQuestion("A", null, true).getOptions()));
			assertEquals(Arrays.asList("Apply", "Cancel"), Arrays.asList(editor.tableQuestion("A", null, false).getOptions()));
			JOptionPane wrong = editor.tableQuestion("A", "Line 3: no.", true);
			assertEquals(Arrays.asList("Discard", "Cancel"), Arrays.asList(wrong.getOptions()));
			assertEquals("Line 3: no.", ((JTextArea) ((Object[]) wrong.getMessage())[2]).getText());
			return null;
		});
	}

	@Test
	public void aClickInsertsAtTheCursor() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().setText("");
			press("insertAny");
			press("insertParent", "OperatorSpecies");
			script().replaceSelection(" = ");
			press("insertParentState", "Romulan");
			assertTrue(script().getScript(), script().getScript().startsWith("if any st have ( OperatorSpecies = Romulan ) ["));
			script().setCaretPosition(script().getDocument().getLength());
			press("insertElse");
			table().check();
			assertEquals(script().getScript(), "\u2713 No problems", answered());
			script().getActionMap().get("undoTyping").actionPerformed(null);
			assertFalse("a click is one step", script().getScript().contains("else"));
			script().getActionMap().get("redoTyping").actionPerformed(null);
			assertTrue(script().getScript().contains("else"));
			return null;
		});
	}

	@Test
	public void wordsHaveTheColoursOfWhatTheyAre() throws Exception {
		open("DangerToSelf");
		on(() -> {
			assertEquals(ScriptText.Kind.KEYWORD, script().kindOf("IF"));
			assertEquals(ScriptText.Kind.PARENT, script().kindOf("OperatorSpecies"));
			assertEquals(ScriptText.Kind.STATE, script().kindOf("Un"));
			assertEquals(ScriptText.Kind.FUNCTION, script().kindOf("Cardinality"));
			assertNull(script().kindOf("operatorspecies"));
			script().getDocument().insertString(0, "Unx ", null);
			return null;
		});
		on(() -> {
			assertFalse(isColoured(0));
			script().getDocument().remove(2, 1);
			return null;
		});
		on(() -> {
			assertTrue("it is a state now", isColoured(0));
			for (int i = 0; i < 3; i++) { // colours are no steps, and a step fits the text whatever its colours are
				script().getActionMap().get("undoTyping").actionPerformed(null);
			}
			assertEquals(node("DangerToSelf").getTableFunction().trim(), script().getScript().trim());
			return null;
		});
	}

	private boolean isColoured(int at) {
		return script().getStyledDocument().getCharacterElement(at).getAttributes().isDefined(StyleConstants.Foreground);
	}

	/** Java paints the first row of a line with a hanging indent twice, which makes it look bold. */
	@Test
	public void everyRowIsPaintedOnce() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().setText("st = st");
			java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(400, 60, java.awt.image.BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image.createGraphics();
			g.setClip(0, 0, 400, 60);
			script().paint(g);
			int[] once = image.getRGB(0, 0, 400, 60, null, 0, 400);
			javax.swing.text.StyleConstants.setFirstLineIndent(
					script().getStyledDocument().getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE), 0);
			javax.swing.text.StyleConstants.setLeftIndent(
					script().getStyledDocument().getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE), 0);
			script().setText("st = st");
			script().paint(g);
			g.dispose();
			org.junit.Assert.assertArrayEquals("as without the indent", image.getRGB(0, 0, 400, 60, null, 0, 400), once);
			return null;
		});
	}

	@Test
	public void enterKeepsTheIndent() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().setText("  if x [");
			script().setCaretPosition(8);
			script().getActionMap().get("insert-break").actionPerformed(null);
			assertEquals("  if x [\n    ", script().getScript());
			script().replaceSelection("Un = 1");
			script().getActionMap().get("insert-break").actionPerformed(null);
			assertTrue(script().getScript().endsWith("\n    Un = 1\n    "));
			return null;
		});
	}

	/** What is edited elsewhere shows: a parent's name, and the node that is gone. */
	@Test
	public void theTableFollowsTheModel() throws Exception {
		open("DangerToSelf");
		on(() -> {
			assertNull(editor.getModelTree().getCommands().rename(node("OperatorSpecies"), "Crew"));
			List<AbstractButton> parents = new ArrayList<>();
			buttons(table(), "insertParent", parents);
			assertTrue(parents.stream().anyMatch(parent -> parent.getText().equals("Crew")));
			assertTrue(script().getScript().contains("Crew") && !script().getScript().contains("OperatorSpecies"));
			assertNull(editor.getModelTree().getCommands().rename(node("DangerToSelf"), "Risk"));
			assertEquals("Table of Risk(s, t)", script().getAccessibleContext().getAccessibleName());
			table().check();
			assertEquals("\u2713 No problems", answered());
			script().setText("typed");
			editor.getCanvas().onShapeDeleted(editor.getCanvas().getNodeUShape(node("Risk")));
			assertNull("a node that is gone has no table, wherever it was deleted", table());
			assertEquals(Collections.emptyList(), asked);
			return null;
		});
	}

	/** The map has the canvas's place, and with it the table's. */
	@Test
	public void theTableWaitsBehindTheMap() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().setText("typed");
			press("viewMap");
			assertFalse(table().isShowing());
			assertTrue(editor.hasTypedInTables());
			editor.openTable(node("DangerToSelf"));
			assertTrue(table().isShowing());
			assertEquals("typed", script().getScript());
			return null;
		});
	}

	/** A file can hold a script with a problem, and what was typed isn't lost. */
	@Test
	public void savingKeepsATableWithAProblem() throws Exception {
		open("DangerToSelf");
		on(() -> {
			script().setText("typed");
			editor.applyTables();
			assertEquals("typed", node("DangerToSelf").getTableFunction());
			assertFalse(editor.hasTypedInTables());
			return null;
		});
		on(() -> {
			assertEquals("The table of DangerToSelf was saved with a problem.", editor.getStatus().getText());
			return null;
		});
	}

	@Test
	public void theCompilerOfTheNodeIsUBBayesOwn() {
		assertSame("else every check here is only made with Apply", Compiler.class, node("DangerToSelf").getCompiler().getClass());
	}

	/** A closed table is no part for F6, and a node without parents says so. */
	@Test
	public void aNodeWithoutParentsSaysSo() throws Exception {
		open("DangerToSelf");
		on(() -> {
			press("cancelTable");
			assertFalse(editor.getDock().getPlace().isShowing());
			Node alone = editor.getController().residents().stream().filter(one -> one.getParentNodes().isEmpty()).findFirst().get();
			editor.openTable((ResidentNode) alone);
			assertNotNull(find(table(), "tableNoParents"));
			return null;
		});
	}

	private JTree tree() {
		return (JTree) find(editor, "modelTree");
	}

	/** A file can hold a script with a problem, and the model must not look finished then (#2883). */
	@Test
	public void aSavedTableWithAProblemHasAMark() throws Exception {
		ResidentNode danger = node("DangerToSelf");
		String good = danger.getTableFunction();
		danger.setTableFunction(good.replaceFirst("OperatorSpecies", "OperatorSpecie")); // it can be read, but no parent has the name
		open("HarmPotential");
		RowTree tree = (RowTree) tree();
		on(() -> {
			assertEquals("The table of this node has a problem.", tree.problem(danger));
			assertNull(tree.problem(node("HarmPotential")));
			tree.collapseRow(tree.getRowForPath(pathOf(danger.getMFrag())));
			assertEquals("A table in this MFrag has a problem.", tree.problem(danger.getMFrag()));
			editor.getModelTree().getCommands().open(danger);
			return null;
		});
		on(() -> {
			assertEquals("A script with an error", ((JTextArea) find(editor, "tableFacts")).getText());
			editor.openTable(danger);
			script().setText(good);
			table().check();
			press("applyTable");
			return null;
		});
		on(() -> {
			assertNull("corrected", tree.problem(danger));
			assertNull(tree.problem(danger.getMFrag()));
			assertEquals(1, TableCheck.of(danger, "if any", words).getFindings().size());
			script().setText("if any");
			editor.applyTables(); // as saving does
			return null;
		});
		on(() -> {
			assertEquals("The table of this node has a problem.", tree.problem(danger));
			return null;
		});
	}

	private TreePath pathOf(Object element) {
		for (int row = 0; row < tree().getRowCount(); row++) {
			if (RowTree.elementOf(tree().getPathForRow(row)) == element) {
				return tree().getPathForRow(row);
			}
		}
		throw new AssertionError(element);
	}

	/** Names can only be checked in a script that can be read, and the list says so. */
	@Test
	public void anUnreadableScriptSaysThatNamesComeLater() throws Exception {
		open("DangerToSelf");
		String before = node("DangerToSelf").getTableFunction();
		on(() -> {
			script().setText(before.replaceFirst("OperatorSpecies", "OperatorSpecie"));
			table().check();
			assertNull("the names are what is wrong", find(table(), "namesLater"));
			script().setText(before.replaceFirst("OperatorSpecies", "OperatorSpecie").replaceFirst("else", ""));
			table().check();
			assertEquals("Names are checked after this is corrected.", ((JTextArea) find(table(), "namesLater")).getText());
			script().setText(before);
			table().check();
			assertNull(find(table(), "namesLater"));
			return null;
		});
	}

	/** The new language has a parser of its own (#2594). */
	@Test
	public void theNewLanguageIsReadByItsOwnParser() throws Exception {
		ResidentNode danger = node("DangerToSelf");
		String good = "lpd2 case { any { st : HarmPotential(st, t) } -> Un; else -> Low }";
		assertFalse(TableCheck.of(danger, good, words).isRefused());
		TableCheck wrongName = TableCheck.of(danger, good.replace("HarmPotential", "HarmPotentail"), words);
		assertTrue(wrongName.isRefused());
		assertFalse("the names are what is wrong", wrongName.isUnread());
		TableCheck open = TableCheck.of(danger, good.replace("}", ""), words);
		assertTrue(open.isRefused());
		assertTrue(open.isUnread());
		danger.setTableFunction(good);
		assertFalse(TableCheck.isRefused(danger, words));
	}

	/** What the first word says decides, also while it is typed (#3805). */
	@Test
	public void insertAndColoursFollowTheLanguage() throws Exception {
		open("DangerToSelf");
		on(() -> {
			assertNotNull(find(table(), "insertAny"));
			script().setText("lpd2\n// case\n");
			script().setCaretPosition(script().getDocument().getLength());
			return null;
		});
		on(() -> {
			assertNull("today's conditions are gone", find(table(), "insertAny"));
			press("insertCondition", "case");
			press("insertCondition", "any");
			press("insertParent", "OperatorSpecies(st)");
			script().replaceSelection(" = ");
			press("insertParentState", "Romulan");
			table().check();
			assertTrue(script().getScript(), script().getScript().contains("any { st : OperatorSpecies(st) = Romulan } -> { Hi: 0.25,"));
			assertEquals(script().getScript(), "New language \u00b7 \u2713 No problems", answered());
			for (String keyword : unbbayes.prs.mebn.compiler.lpd.Lpd2Parser.getKeywords()) {
				assertEquals(keyword, ScriptText.Kind.KEYWORD, script().kindOf(keyword));
			}
			assertEquals(ScriptText.Kind.KEYWORD, script().kindOf("lpd2"));
			assertEquals(ScriptText.Kind.FUNCTION, script().kindOf("count"));
			assertEquals(ScriptText.Kind.PARENT, script().kindOf("OperatorSpecies"));
			assertEquals(ScriptText.Kind.STATE, script().kindOf("`Un`"));
			assertNull("a name in back-quotes is no keyword", script().kindOf("`case`"));
			assertNull("case matters", script().kindOf("Case"));
			return null;
		});
		on(() -> {
			assertFalse("a comment has no colours", isColoured("lpd2\n// ".length()));
			assertTrue(isColoured(script().getScript().indexOf("case {")));
			script().setText("if any");
			return null;
		});
		on(() -> {
			assertNotNull(find(table(), "insertAny"));
			assertEquals(ScriptText.Kind.KEYWORD, script().kindOf("IF"));
			assertNull(script().kindOf("case"));
			return null;
		});
	}

	/** The marker alone is no script yet: nothing to apply, nothing to ask, and nothing in the file (#3805). */
	@Test
	public void aNodeWithoutAScriptStartsInTheNewLanguage() throws Exception {
		node("DangerToSelf").setTableFunction("");
		open("DangerToSelf");
		on(() -> {
			assertEquals("lpd2\n", script().getScript());
			assertEquals("the first word comes after the marker", 5, script().getCaretPosition());
			assertEquals("New language \u00b7 \u2713 No problems", answered());
			assertFalse(find(table(), "applyTable").isEnabled());
			assertFalse(editor.hasTypedInTables());
			editor.applyTables(); // as saving does
			assertEquals("", node("DangerToSelf").getTableFunction());
			press("insertRow", "{ \u2026 }");
			table().check();
			press("applyTable");
			assertEquals("lpd2\n{ Hi: 0.25, Low: 0.25, Medium: 0.25, Un: 0.25 }", node("DangerToSelf").getTableFunction());
			press("cancelTable");
			assertEquals(Collections.emptyList(), asked);
			editor.openTable(node("HarmPotential"));
			assertFalse("an existing script keeps its language", script().getScript().startsWith("lpd2"));
			return null;
		});
	}

	@Test
	public void theTitleGoesBackToTheNode() throws Exception {
		open("DangerToSelf");
		on(() -> {
			AbstractButton home = (AbstractButton) find(table(), "tableNode");
			assertFalse("it is selected", home.isVisible());
			script().setText("typed");
			editor.getModelTree().getCommands().open(node("StarshipClass")); // in another MFrag
			return null;
		});
		on(() -> {
			AbstractButton home = (AbstractButton) find(table(), "tableNode");
			assertTrue(home.isVisible());
			assertEquals("DangerToSelf(s, t)", home.getText());
			assertEquals("Go to DangerToSelf(s, t)", home.getToolTipText());
			assertEquals("Table of DangerToSelf(s, t)", script().getAccessibleContext().getAccessibleName());
			home.doClick(0);
			return null;
		});
		on(() -> {
			assertSame(node("DangerToSelf"), editor.getController().getSelection());
			assertSame(node("DangerToSelf").getMFrag(), editor.getController().getCurrentMFrag());
			assertFalse(find(table(), "tableNode").isVisible());
			assertEquals("typed", script().getScript());
			assertEquals(Collections.emptyList(), asked);
			return null;
		});
	}

	/** The table takes more than half of the canvas's height, and the node must not be under it, also after the window got smaller. */
	@Test
	public void theNodeIsInViewAboveItsTable() throws Exception {
		for (int[] size : new int[][] { { 1280, 800 }, { 900, 640 }, { 700, 560 } }) {
			for (String name : new String[] { "DangerToSelf", "HarmPotential", "StarshipClass" }) {
				open(name, size[0], size[1]);
				waitForNode(name, size[0]);
				on(() -> {
					frame.setSize(700, 560);
					return null;
				});
				waitForNode(name, 700);
				on(() -> {
					editor.close();
					frame.dispose();
					return null;
				});
			}
		}
	}

	/** The columns fold and the bars come in layouts of their own, so the canvas has its size only after some events. */
	private void waitForNode(String name, int width) throws Exception {
		String[] where = new String[1];
		for (int calm = 0, i = 0; calm < 5; i++) {
			boolean seen = on(() -> {
				Rectangle canvas = editor.getCanvas().getVisibleRect(), box = editor.getCanvas().getNodeUShape(node(name)).getBounds();
				where[0] = box + " in " + canvas;
				return frame.getWidth() == width && canvas.contains(box);
			});
			calm = seen ? calm + 1 : 0; // and it stays there
			assertTrue(name + " at " + width + ": " + where[0], i < 200);
			Thread.sleep(10);
		}
	}
}
