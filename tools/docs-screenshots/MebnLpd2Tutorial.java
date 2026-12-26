import java.awt.Container;
import java.io.File;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for the guide to LPD 2 ({@code docs/user-guide/lpd2.md}) and "Count the parents in a table" of "A first MEBN
 * model and query" ({@code docs/tutorials/mebn.md}), issue #3950.
 * <ol>
 * <li>{@code 01-script.png}: the script of both pages in the table editor of DangerToSelf;</li>
 * <li>{@code 02-error.png}: the same script with a misspelt parent, and what <b>Compile</b> says;</li>
 * <li>{@code 03-answer.png}: the script saved, and the answer for ST0 at T0.</li>
 * </ol>
 * Run it with MEBN 1.25.0 or later installed ({@code UNBBAYES_HOME}). Arguments: output folder, {@code StarTrek.ubf}; the
 * situation is {@code KnowledgeBase_Situation1.plm} in the same folder.
 */
public final class MebnLpd2Tutorial {

	/** The script of the pages; only the comment is translated. {@code unbbayes.docs.Lpd2PageTest} compiles it. */
	private static final String SCRIPT = "lpd2\n// %s\nlet harmful = count { st : HarmPotential(st, t) };\ncase {\n"
			+ "  harmful >= 2 -> { Un: 0.8, Hi: 0.2 };\n  harmful = 1 -> { Un: 0.3, Hi: 0.3, rest };\n  else -> Low\n}";
	private static final String ENGLISH = "Two or more starships that can harm us are worse than one.";
	private static final String PORTUGUESE = "Duas ou mais naves que podem nos causar dano s\u00e3o piores do que uma.";

	private MebnLpd2Tutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code StarTrek.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			File out = new File(args[0]);
			File mtheory = new File(args[1]);
			String script = String.format(SCRIPT, "pt".equals(Locale.getDefault().getLanguage()) ? PORTUGUESE : ENGLISH);
			UnBBayesFrame frame = Shots.start();
			JInternalFrame window = MebnTutorial.openMTheory(frame, mtheory);
			Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
			Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(mtheory.getParentFile(), "KnowledgeBase_Situation1.plm"));
			Dialogs.click(MebnTutorial.waitForMessage("Knowledge Base was successfully loaded",
					"Base de conhecimento carregado com sucesso"), "OK");
			Shots.settle();

			MebnTutorial.selectInTree(window, "MTheoryTree", "DangerToSelf_MFrag");
			MebnTutorial.selectInTree(window, "MTheoryTree", "DangerToSelf(s, t)");
			Dialogs.clickLater(MebnScriptTutorial.withTip(window, "Edit table", "Editar tabela"));
			JFrame editor = Dialogs.waitForFrameOfClass("CPTFrame");
			Shots.onEdt(() -> {
				editor.setSize(820, 560); // it opens at 600 x 200, too small for the script
				editor.validate();
			});
			type(editor, script);
			Shots.shoot(editor, out, "01-script.png");

			type(editor, script.replace("HarmPotential", "HarmPotentail"));
			JDialog error = compile(editor);
			Dialogs.shootWithDialog(editor, error, out, "02-error.png");
			Dialogs.click(error, "OK");
			Shots.settle();

			type(editor, script);
			Dialogs.click(compile(editor), "OK");
			Shots.settle();
			Dialogs.clickLater(MebnScriptTutorial.withTip(editor.getContentPane(), "Save table", "Salvar tabela"));
			Dialogs.click(Dialogs.waitForMessage(), "OK");
			Shots.settle();
			Shots.onEdt(editor::dispose);
			MebnTutorial.query(frame, window, null, null, null, "DangerToSelf", "ST0", "T0");
			MebnTutorial.waitForSsbn(window);
			Shots.shoot(frame, out, "03-answer.png");
			Shots.quit();
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	private static void type(JFrame editor, String script) throws Exception {
		JTextComponent text = (JTextComponent) MebnTutorial.find((Container) editor.getContentPane(), "CPTTextPane");
		Shots.onEdt(() -> text.setText(script));
		Shots.settle();
	}

	/** Clicks <b>Compile</b> and returns its message. */
	private static JDialog compile(JFrame editor) throws Exception {
		AbstractButton compile = MebnScriptTutorial.withTip(editor.getContentPane(), "Compile table", "Compilar tabela");
		Dialogs.clickLater(compile);
		return Dialogs.waitForMessage();
	}
}
