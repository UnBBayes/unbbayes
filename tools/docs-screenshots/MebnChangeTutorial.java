import java.awt.Component;
import java.awt.Container;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.io.File;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;

import unbbayes.draw.UShape;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Rename and delete" of "A first MEBN model and query" ({@code docs/tutorials/mebn.md}), issue #3599.
 * <ol>
 * <li>{@code 01-renamed.png}: the variable st of DangerToSelf_MFrag is now called x, in every node that uses it;</li>
 * <li>{@code 02-delete.png}: the question before OperatorSpecies is deleted, which DangerToSelf_MFrag uses.</li>
 * </ol>
 * Between the two it loads the situation and asks DangerToSelf(ST0, T0), as the page does; {@code unbbayes.docs.MebnPageTest}
 * checks the answer. Run it with the MEBN plug-in installed ({@code UNBBAYES_HOME}). Arguments: output folder,
 * {@code StarTrek.ubf}. With {@code -Dshots.answer=true} it also writes the answer, {@code 00-answer.png}, to look at.
 */
public final class MebnChangeTutorial {

	private MebnChangeTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code StarTrek.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			File out = new File(args[0]);
			File mtheory = new File(args[1]);
			UnBBayesFrame frame = Shots.start();
			JInternalFrame window = MebnTutorial.openMTheory(frame, mtheory);

			// the situation, as in step 2 of the page
			Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
			Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(mtheory.getParentFile(), "KnowledgeBase_Situation1.plm"));
			Dialogs.click(MebnTutorial.waitForMessage("Knowledge Base was successfully loaded",
					"Base de conhecimento carregado com sucesso"), "OK");
			Shots.settle();

			// the variable: a click in the MFrag shows its tool bar, with its name
			MebnTutorial.selectInTree(window, "MTheoryTree", "DangerToSelf_MFrag");
			clickInMFrag(MebnTutorial.find(window, "MEBNGraphPane"), "st");
			JTextField name = (JTextField) MebnTutorial.field(MebnTutorial.find(window, "ToolBarOrdVariable"), "txtName");
			Shots.onEdt(() -> {
				name.setText("x");
				// the field has no focus here, and AWT sends keys only to the component that has it
				KeyEvent enter = new KeyEvent(name, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n');
				for (KeyListener listener : name.getKeyListeners()) {
					listener.keyPressed(enter);
				}
			});
			Shots.settle();
			Shots.shoot(frame, out, "01-renamed.png");

			MebnTutorial.query(frame, window, null, null, null, "DangerToSelf", "ST0", "T0");
			MebnTutorial.waitForSsbn(window);
			if (Boolean.getBoolean("shots.answer")) {
				Shots.shoot(frame, out, "00-answer.png");
			}
			javax.swing.AbstractButton editMode = (javax.swing.AbstractButton) MebnTutorial.field(
					MebnTutorial.find(window, "SSBNCompilationPane"), "editMode");
			Shots.onEdt(editMode::doClick);
			Shots.settle();

			// Delete in the menu of OperatorSpecies(st), in the tree
			MebnTutorial.selectInTree(window, "MTheoryTree", "Starship_MFrag");
			MebnTutorial.selectInTree(window, "MTheoryTree", "OperatorSpecies(st)");
			JPopupMenu menu = (JPopupMenu) MebnTutorial.field(MebnTutorial.find(window, "MTheoryTree"), "popupNode");
			Dialogs.clickLater((JMenuItem) menu.getComponent(0));
			JDialog question = Dialogs.waitForMessage();
			Dialogs.shootWithDialog(frame, question, out, "02-delete.png");
			Dialogs.click(question, "Cancel", "Cancelar");
			Shots.quit();
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** Clicks the middle of a node that the open MFrag draws. */
	private static void clickInMFrag(Container canvas, String node) throws Exception {
		Shots.onEdt(() -> {
			for (Component c : canvas.getComponents()) {
				if (c instanceof UShape && ((UShape) c).getNode() != null && node.equals(((UShape) c).getNode().getName())) {
					for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
						c.dispatchEvent(new MouseEvent(c, id, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK,
								c.getWidth() / 2, c.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
					}
					return;
				}
			}
			throw new IllegalStateException("no " + node + " in the MFrag");
		});
		Shots.settle();
	}
}
