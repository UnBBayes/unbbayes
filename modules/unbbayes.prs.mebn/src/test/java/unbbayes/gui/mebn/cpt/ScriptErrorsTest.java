package unbbayes.gui.mebn.cpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

import javax.swing.JTextArea;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.IdentityNodeCompiler;
import unbbayes.prs.mebn.compiler.lpd.LpdChecker;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;

/** The list of a script's errors in the editors (#2602). No window: the dialog itself is only the list in a JOptionPane. */
public class ScriptErrorsTest {

	private static final String THREE_ERRORS = "if any st have ( Operatorspecies = Klingon )\n [ Un = 1 - Hgih ]\nelse [ Un = \"a\" ]";

	private Locale locale;
	private ResidentNode node;

	@Before
	public void loadStarTrek() throws Exception {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		node = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf")).getDomainResidentNode("DangerToSelf");
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	/** Compiles as the editors do. */
	private List<LpdDiagnostic> errorsOf(String script) {
		ICompiler compiler = Compiler.getInstance(node);
		try {
			compiler.init(script);
			compiler.parse();
		} catch (Exception e) {
			return ScriptErrors.find(compiler, node, script);
		}
		throw new AssertionError("the compiler must refuse " + script);
	}

	@Test
	public void allTheErrorsAreListedAndSelectable() {
		List<LpdDiagnostic> errors = errorsOf(THREE_ERRORS);
		assertEquals("Errors in the script: 3", ScriptErrors.title(errors, false));
		String text = ScriptErrors.list(errors).getText();
		assertTrue(text, text.startsWith("Line 1, column 18: ") && text.contains("\n\nLine 2, column 13: ") && text.contains("\n\nLine 3, column 13: "));
		JTextArea editor = new JTextArea(THREE_ERRORS);
		String[] selected = { "Operatorspecies", "Hgih", "\"a\"" };
		for (int i = 0; i < selected.length; i++) {
			ScriptErrors.select(editor, errors.get(i));
			assertEquals(selected[i], editor.getSelectedText());
		}
	}

	@Test
	public void aScriptThatEndsTooSoonPutsTheCaretAtItsEnd() {
		JTextArea editor = new JTextArea("[ Un = 1");
		ScriptErrors.select(editor, errorsOf(editor.getText()).get(0));
		assertEquals(8, editor.getCaretPosition());
	}

	/** Then the editors show the compiler's own message, as before. */
	@Test
	public void noErrorsWhenTheCheckerDoesNotKnowTheReason() {
		assertTrue("negative probability", errorsOf("[ Un = -1 ]").isEmpty());
		assertTrue("another compiler", ScriptErrors.find(new IdentityNodeCompiler(), node, THREE_ERRORS).isEmpty());
	}

	@Test
	public void aScriptThatCompilesCanHaveWarnings() throws Exception {
		String script = "[ Un = .5, Hgih = .5 ]";
		ICompiler compiler = Compiler.getInstance(node);
		compiler.init(script);
		compiler.parse();
		List<LpdDiagnostic> warnings = ScriptErrors.warnings(compiler, node, script);
		assertEquals("The script compiles, with warnings: 1", ScriptErrors.title(warnings, true));
		JTextArea editor = new JTextArea(script);
		ScriptErrors.select(editor, warnings.get(0));
		assertEquals("Hgih", editor.getSelectedText());
		assertTrue("another compiler", ScriptErrors.warnings(new IdentityNodeCompiler(), node, script).isEmpty());
	}

	/** A script with the marker is checked as LPD 2, and a part that isn't built yet is an error with a place (#2594). */
	@Test
	public void aScriptInLpd2() throws Exception {
		JTextArea editor = new JTextArea("lpd2 case { any { st : HarmPotentail(st, t) } -> noisy_max { leak: { Un: 1 } }; else -> Loww }");
		List<LpdDiagnostic> errors = errorsOf(editor.getText());
		String[] selected = { "HarmPotentail", "noisy_max", "Loww" };
		assertEquals(selected.length, errors.size());
		for (int i = 0; i < selected.length; i++) {
			ScriptErrors.select(editor, errors.get(i));
			assertEquals(selected[i], editor.getSelectedText());
		}

		String script = "lpd2 case { any { st : st = ST99 and HarmPotential(st, t) } -> Un; else -> Low }";
		ICompiler compiler = Compiler.getInstance(node);
		compiler.init(script);
		compiler.parse();
		List<LpdDiagnostic> warnings = ScriptErrors.warnings(compiler, node, script);
		assertEquals(1, warnings.size());
		assertEquals("ST99", script.substring(warnings.get(0).getStart(), warnings.get(0).getEnd()));
	}

	/** The script compiled, so the editor must say so and not show the check's own failure as an error in it (#3161). */
	@Test
	public void aFailureOfTheWarningCheckGivesNoWarnings() throws Exception {
		String script = "[ Un = .5, Hgih = .5 ]";
		ICompiler compiler = Compiler.getInstance(node);
		compiler.init(script);
		compiler.parse();
		try {
			LpdChecker.warnings(script, null);
			fail("without a node the check itself must fail, or this test shows nothing");
		} catch (RuntimeException expected) {
			// what the editors must not see
		}
		PrintStream err = System.err;
		ByteArrayOutputStream log = new ByteArrayOutputStream();
		System.setErr(new PrintStream(log, true));
		try {
			assertTrue(ScriptErrors.warnings(compiler, null, script).isEmpty());
		} finally {
			System.setErr(err);
		}
		assertTrue("the failure is logged: " + log, log.toString().contains(LpdChecker.class.getName()));
	}

	@Test
	public void thePortugueseTitle() {
		List<LpdDiagnostic> errors = errorsOf(THREE_ERRORS);
		assertFalse(errors.isEmpty());
		assertEquals("Erros no script: {0}", new unbbayes.gui.mebn.resources.Resources_pt().getString("scriptErrors"));
	}
}
