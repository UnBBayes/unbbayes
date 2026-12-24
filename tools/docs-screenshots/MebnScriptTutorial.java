import java.awt.Container;
import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Find the mistakes in a script" of "A first MEBN model and query" ({@code docs/tutorials/mebn.md}),
 * issue #2602: the script editor of the resident node DangerToSelf, and what <b>Compile</b> says.
 * <ol>
 * <li>{@code 01-errors.png}: a script with three mistakes;</li>
 * <li>{@code 02-warning.png}: a script that compiles, with a misspelt state.</li>
 * </ol>
 * Run it with the MEBN plug-in installed ({@code UNBBAYES_HOME}). Arguments: output folder, {@code StarTrek.ubf}.
 */
public final class MebnScriptTutorial {

	/** The scripts of the page; {@code unbbayes.docs.MebnPageTest} checks what the page says about them. */
	private static final String ERRORS = "if any st have ( Operatorspecies = Klingon ) [\n  Un = 1 - Hgih,\n  Hi = .2\n] else [\n  Un = \"a\"\n]";
	private static final String WARNING = "[\n  Un = .5,\n  Hgih = .5\n]";

	private MebnScriptTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code StarTrek.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			File out = new File(args[0]);
			UnBBayesFrame frame = Shots.start();
			JInternalFrame window = MebnTutorial.openMTheory(frame, new File(args[1]));
			MebnTutorial.selectInTree(window, "MTheoryTree", "DangerToSelf_MFrag");
			MebnTutorial.selectInTree(window, "MTheoryTree", "DangerToSelf(s, t)");
			Dialogs.clickLater(withTip(window, "Edit table", "Editar tabela"));
			JFrame editor = Dialogs.waitForFrameOfClass("CPTFrame");
			Shots.onEdt(() -> {
				editor.setSize(820, 560);
				editor.validate();
			});
			compile(editor, ERRORS, out, "01-errors.png");
			compile(editor, WARNING, out, "02-warning.png");
			Shots.quit();
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	private static void compile(JFrame editor, String script, File out, String name) throws Exception {
		JTextComponent text = (JTextComponent) MebnTutorial.find(editor.getContentPane(), "CPTTextPane");
		Shots.onEdt(() -> text.setText(script));
		Dialogs.clickLater(withTip(editor.getContentPane(), "Compile table", "Compilar tabela"));
		JDialog dialog = Dialogs.waitForMessage();
		Dialogs.shootWithDialog(editor, dialog, out, name);
		Dialogs.click(dialog, "OK");
		Shots.settle();
	}

	/** @return the first button under {@code root} whose tooltip is one of these, one for each language */
	private static AbstractButton withTip(Container root, String... tips) {
		StringBuilder seen = new StringBuilder();
		for (AbstractButton b : MebnTutorial.buttons(root)) {
			for (String tip : tips) {
				if (tip.equalsIgnoreCase(b.getToolTipText())) {
					return b;
				}
			}
			seen.append(b.getToolTipText()).append("; ");
		}
		throw new IllegalStateException("no button " + String.join(" or ", tips) + " in " + seen);
	}
}
