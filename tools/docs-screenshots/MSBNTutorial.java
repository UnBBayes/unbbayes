import java.io.File;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JTree;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Multiply-sectioned networks" ({@code docs/tutorials/msbn.md}), issues #418 and #443. Run it
 * with the MSBN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one the page
 * describes, through the same menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-open.png}: File &gt; Open of the folder {@code starTrek}: one section per {@code .net} file;</li>
 * <li>{@code 02-compiled.png}: the compile button: the tree of sections, the first one active;</li>
 * <li>{@code 03-shift.png}: a click on Zone8, which asks whether to shift attention to it;</li>
 * <li>{@code 04-zone.png}: Zone8_ZoneEShips = C2 entered and propagated in Zone8;</li>
 * <li>{@code 05-starship.png}: attention shifted to StarShip0, which now knows about the two enemy ships;</li>
 * <li>{@code 06-distance.png}: DistanceTimeslice21_DistFromOwn = OutOfRange entered in DistanceTimeslice21;</li>
 * <li>{@code 07-starship-again.png}: attention back on StarShip0, through DistanceTimeslice18 and 15.</li>
 * </ol>
 * Arguments: output folder, the MSBN folder.
 */
public final class MSBNTutorial {

	private MSBNTutorial() {
	}

	/**
	 * @param args the output folder and the path of the folder {@code starTrek}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open, with the folder selected: an MSBN, one section per .net file in it
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JInternalFrame msbn = MSBNSteps.waitForWindow(frame, "MSBNWindow");
		MSBNSteps.maximize(msbn);
		Shots.shoot(frame, out, "01-open.png");

		// 2. Compile: the sections become a tree, and the first one is active
		MSBNSteps.compile(msbn);
		Shots.shoot(frame, out, "02-compiled.png");

		// 3. Click Zone8: UnBBayes asks whether to shift attention to it
		JTree sections = Dialogs.component(msbn, JTree.class);
		JDialog shift = MSBNSteps.shiftAttention(sections, "Zone8");
		Dialogs.shootWithDialog(frame, shift, out, "03-shift.png");
		MSBNSteps.yes(shift);

		// 4. Two enemy ships in the zone
		MSBNSteps.evidence(MSBNSteps.activeSection(msbn), "Zone8_ZoneEShips", "C2");
		Shots.shoot(frame, out, "04-zone.png");

		// 5. Attention on the starship: the evidence reaches it
		MSBNSteps.yes(MSBNSteps.shiftAttention(sections, "StarShip0"));
		Shots.shoot(frame, out, "05-starship.png");

		// 6. Two time steps ago the ship was out of range
		MSBNSteps.yes(MSBNSteps.shiftAttention(sections, "DistanceTimeslice21"));
		MSBNSteps.evidence(MSBNSteps.activeSection(msbn), "DistanceTimeslice21_DistFromOwn", "OutOfRange");
		Shots.shoot(frame, out, "06-distance.png");

		// 7. Back to the starship, through the two later time steps
		MSBNSteps.yes(MSBNSteps.shiftAttention(sections, "StarShip0"));
		Shots.shoot(frame, out, "07-starship-again.png");

		Shots.quit();
	}
}
