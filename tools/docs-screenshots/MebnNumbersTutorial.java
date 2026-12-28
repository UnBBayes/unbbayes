import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JTextField;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Ask about a number" of "A first MEBN model and query" ({@code docs/tutorials/mebn.md}), issue #2595: a server room whose
 * temperature is a number. The steps are those of the page:
 * <ol>
 * <li>{@code 01-type.png}: the page of the node Temperature, which is a number;</li>
 * <li>{@code 02-two-sensors.png}: the network of the question Cooling(R1), after two readings;</li>
 * <li>{@code 03-finding.png}: the finding Reading(S3) = 29.3;</li>
 * <li>{@code 04-three-sensors.png}: the same question again.</li>
 * </ol>
 * Run it with the MEBN plug-in installed ({@code UNBBAYES_HOME}), version 1.26.0 or later. Arguments: output folder, {@code ServerRoom.ubf}; the
 * findings are {@code ServerRoom.plm} in the same folder.
 */
public final class MebnNumbersTutorial {

	private MebnNumbersTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code ServerRoom.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(new File(args[0]), new File(args[1]));
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	private static void run(File out, File model) throws Exception {
		UnBBayesFrame frame = Shots.start();
		JInternalFrame window = MebnTutorial.openMTheory(frame, model);
		MebnTutorial.selectInTree(window, "MTheoryTree", "Room_MFrag");
		MebnTutorial.selectInTree(window, "MTheoryTree", "Temperature(r)");
		Shots.shoot(frame, out, "01-type.png");

		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(model.getParentFile(), "ServerRoom.plm"));
		JDialog loaded = MebnTutorial.waitForMessage("Knowledge Base was successfully loaded", "Base de conhecimento carregado com sucesso");
		Dialogs.click(loaded, "OK");
		Shots.settle();
		ask(frame, window, out, "02-two-sensors.png");

		AbstractButton editMode = (AbstractButton) MebnTutorial.field(MebnTutorial.find(window, "SSBNCompilationPane"), "editMode");
		Shots.onEdt(editMode::doClick);
		Shots.settle();
		MebnTutorial.showFindingsPane(window);
		Container findings = MebnTutorial.find(MebnTutorial.find(window, "MEBNEditionPane"), "RandomVariableFindingEdtitionPane");
		MebnTutorial.selectInList(findings, "Reading");
		// the list's tool bar: an empty panel, Edit finding, Remove finding, an empty panel
		AbstractButton edit = MebnTutorial.buttons(MebnTutorial.ownToolBar(MebnTutorial.find(findings, "RandomVariableListPane"))).get(0);
		Shots.onEdt(edit::doClick);
		Shots.settle();
		Container argumentPane = MebnTutorial.find(findings, "FindingArgumentPane");
		List<JComboBox<?>> combos = MebnTutorial.combos(argumentPane);
		JTextField value = valueField(argumentPane);
		Shots.onEdt(() -> {
			MebnTutorial.selectItem(combos.get(0), "S3");
			value.setText("pt".equals(Locale.getDefault().getLanguage()) ? "29,3" : "29.3");
		});
		Shots.shoot(frame, out, "03-finding.png");
		// the edition pane's tool bar: an empty panel, Back, Add finding, an empty panel
		AbstractButton add = MebnTutorial.buttons(MebnTutorial.ownToolBar(MebnTutorial.find(findings, "RandomVariableInstanceEditionPane"))).get(1);
		Shots.onEdt(add::doClick);
		Shots.settle();
		ask(frame, window, out, "04-three-sensors.png");
		Shots.quit();
	}

	/** @return the field "Value", not the editor inside a list, which is a text field too */
	private static JTextField valueField(Container root) {
		for (Component each : root.getComponents()) {
			if ("findingNumber".equals(each.getName())) {
				return (JTextField) each;
			}
			JTextField inner = each instanceof Container ? valueField((Container) each) : null;
			if (inner != null) {
				return inner;
			}
		}
		return null;
	}

	private static void ask(UnBBayesFrame frame, JInternalFrame window, File out, String name) throws Exception {
		MebnTutorial.query(frame, window, null, null, null, "Cooling", "R1");
		MebnTutorial.waitForSsbn(window);
		Shots.shoot(frame, out, name);
	}
}
