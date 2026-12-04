import java.io.File;

import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot of the Help menu, which now opens the user guide on the docs site instead
 * of the old JavaHelp window (#449). Run it through {@code capture.sh}:
 * <pre>
 * tools/docs-screenshots/capture.sh HelpMenuShots examples/asia.net /path/to/out
 * </pre>
 * The network argument is unused; the shot shows the empty main window with the Help
 * menu open.
 */
public class HelpMenuShots {

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if the window can't be started or shot
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		Shots.onEdt(() -> {
			JMenuBar bar = frame.getJMenuBar();
			JMenu help = bar.getMenu(bar.getMenuCount() - 1);
			// open the menu as a click would: select the bar, the menu and its popup
			MenuSelectionManager.defaultManager().setSelectedPath(
					new MenuElement[] { bar, help, help.getPopupMenu() });
		});
		Shots.shoot(frame, out, "help-menu.png");
		Shots.quit();
	}
}
