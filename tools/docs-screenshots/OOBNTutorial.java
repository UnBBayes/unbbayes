import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JList;
import javax.swing.JTree;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Object-oriented networks" ({@code docs/tutorials/oobn.md}), issues #417 and #443. Run it
 * with the OOBN plug-in (and MSBN, which it needs) installed: see {@code capture.sh}, {@code UNBBAYES_HOME}.
 * Each step is the one the page describes, through the same menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-open.png}: File &gt; Open of {@code HarmPotentialST4T3.oobn}; its four classes, the first one,
 * StarShip, open for editing;</li>
 * <li>{@code 02-top.png}: a double-click on HarmPotentialST4T3, the class made of instances of the others;</li>
 * <li>{@code 03-sections.png}: the compile button of the class list, which turns the class into a
 * multiply-sectioned network (MSBN) with one section per instance;</li>
 * <li>{@code 04-compiled.png}: the MSBN window's compile button;</li>
 * <li>{@code 05-shift.png}: a click on the Zone8 section, which asks whether to shift attention to it;</li>
 * <li>{@code 06-evidence.png}: Zone8_ZoneEShips = C2 entered and propagated in Zone8;</li>
 * <li>{@code 07-starship.png}: attention shifted to StarShip0, which now knows about the two enemy ships.</li>
 * </ol>
 * Arguments: output folder, the {@code .oobn} file.
 */
public final class OOBNTutorial {

	private OOBNTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code HarmPotentialST4T3.oobn}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open: the file and the classes next to it open in the OOBN window
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JInternalFrame oobn = MSBNSteps.waitForWindow(frame, "OOBNWindow");
		MSBNSteps.maximize(oobn);
		Shots.shoot(frame, out, "01-open.png");

		// 2. Double-click the class to compile: its nodes are instances of the other classes
		JList<?> classes = Dialogs.component(oobn, JList.class);
		MSBNSteps.doubleClick(classes, "HarmPotentialST4T3");
		Shots.shoot(frame, out, "02-top.png");

		// 3. The class list's compile button: an MSBN, one section per instance
		Dialogs.clickLater((AbstractButton) MSBNSteps.call(oobn, "getCompileBtn"));
		JInternalFrame msbn = MSBNSteps.waitForWindow(frame, "MSBNWindow");
		MSBNSteps.maximize(msbn);
		Shots.shoot(frame, out, "03-sections.png");

		// 4. The MSBN window's compile button
		MSBNSteps.compile(msbn);
		Shots.shoot(frame, out, "04-compiled.png");

		// 5. Click the Zone8 section; UnBBayes asks whether to shift attention to it
		JTree sections = Dialogs.component(msbn, JTree.class);
		JDialog shift = MSBNSteps.shiftAttention(sections, "Zone8");
		Dialogs.shootWithDialog(frame, shift, out, "05-shift.png");
		MSBNSteps.yes(shift);

		// 6. Two enemy ships in the zone
		NetworkWindow zone = MSBNSteps.activeSection(msbn);
		MSBNSteps.evidence(zone, "Zone8_ZoneEShips", "C2");
		Shots.shoot(frame, out, "06-evidence.png");

		// 7. Shift attention to the starship: the evidence reaches it
		MSBNSteps.yes(MSBNSteps.shiftAttention(sections, "StarShip0"));
		Shots.shoot(frame, out, "07-starship.png");

		Shots.quit();
	}
}
