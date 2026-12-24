package unbbayes.gui.mebn.cpt;

import java.awt.Component;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.extension.IUserDefinedFunctionBuilder;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Compiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.LpdChecker;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.util.ResourceController;

/**
 * Finds every error of an LPD script at once, or the warnings of one that compiles, for all script editors (#2602, #2883), and shows them in the
 * classic ones.
 */
public final class ScriptErrors {

	/** the largest size of the list, in characters; it has room for four lines for each message */
	private static final int ROWS = 12;
	private static final int COLUMNS = 60;

	private ScriptErrors() {
	}

	/**
	 * Call it only for a script that the compiler refused: the checker is stricter in three rare cases (see {@link LpdChecker}).
	 *
	 * @param compiler the node's compiler; another plug-in's compiler may have another language, so the list is empty for it
	 * @return the errors that the parser and the checker find; empty when the compiler refused the script for another reason, such as
	 *         probabilities that do not add up to 1
	 */
	public static List<LpdDiagnostic> find(ICompiler compiler, ResidentNode node, String script) {
		if (compiler == null || compiler.getClass() != Compiler.class) {
			return Collections.emptyList();
		}
		if (Lpd2Parser.isLpd2(script)) {
			return Lpd2Compiler.check(script, node).getErrors();
		}
		List<String> functions = new ArrayList<String>();
		for (IUserDefinedFunctionBuilder builder : ((Compiler) compiler).getUserFunctionPluginManager().getFunctionBuilders()) {
			functions.add(builder.getFunctionName());
		}
		return LpdChecker.check(script, node, functions);
	}

	/**
	 * @param compiler the node's compiler, which accepted the script; the list is empty for another plug-in's compiler
	 * @return what is probably a mistake although the script compiles, such as a misspelt state; empty when the check itself fails
	 */
	public static List<LpdDiagnostic> warnings(ICompiler compiler, ResidentNode node, String script) {
		if (compiler == null || compiler.getClass() != Compiler.class) {
			return Collections.emptyList();
		}
		try {
			return Lpd2Parser.isLpd2(script) ? Lpd2Compiler.check(script, node).getWarnings() : LpdChecker.warnings(script, node);
		} catch (RuntimeException e) {
			// The script compiled. The editors call this where they catch the compiler's errors, so without this they would show the
			// failure as an error in the script (#3161).
			e.printStackTrace();
			return Collections.emptyList();
		}
	}

	/**
	 * Selects the first error or warning in the editor and shows all of them in a dialog.
	 *
	 * @param compiles whether these are the warnings of a script that compiles
	 */
	static void show(Component parent, JTextComponent editor, List<LpdDiagnostic> found, boolean compiles) {
		select(editor, found.get(0));
		JOptionPane.showMessageDialog(parent, new JScrollPane(list(found)), title(found, compiles),
				compiles ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE);
		editor.requestFocusInWindow();
	}

	/** @return how many errors or warnings there are, in the user's language */
	static String title(List<LpdDiagnostic> found, boolean compiles) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName())
				.getString(compiles ? "scriptWarnings" : "scriptErrors"), String.valueOf(found.size()));
	}

	/** Selects what an error is about; for a script that ends too soon, puts the caret at its end. */
	static void select(JTextComponent editor, LpdDiagnostic error) {
		int length = editor.getDocument().getLength();
		editor.select(Math.min(error.getStart(), length), Math.min(error.getEnd(), length));
		editor.getCaret().setSelectionVisible(true); // also when the button that compiles has the focus
	}

	/** @return the messages, one paragraph each, as text that can be copied */
	static JTextArea list(List<LpdDiagnostic> errors) {
		StringBuilder text = new StringBuilder();
		for (LpdDiagnostic error : errors) {
			text.append(text.length() == 0 ? "" : "\n\n").append(error.getMessage());
		}
		JTextArea area = new JTextArea(text.toString(), Math.min(ROWS, 4 * errors.size()), COLUMNS);
		area.setEditable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setCaretPosition(0);
		return area;
	}
}
