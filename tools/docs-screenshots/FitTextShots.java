import java.io.File;

import unbbayes.draw.UShape;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots of "Resize to fit text" with every node selected (#481): before, the names
 * are cut off with an ellipsis; after, every name is drawn whole. Run it through
 * {@code capture.sh}:
 * <pre>
 * tools/docs-screenshots/capture.sh FitTextShots examples/bn/net/ChestClinic.net /path/to/out
 * </pre>
 * Writes {@code 01-before.png} and {@code 02-after.png} in each theme's folder.
 */
public class FitTextShots {

	/**
	 * @param args the output folder, then the network file
	 * @throws Exception if the window can't be started or shot
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, new File(args[1]));
		GraphPane pane = window.getGraphPane();
		// every node selected, as with Edit > Select All
		Shots.onEdt(() -> pane.setShapeStateAll(UShape.STATE_SELECTED, null));
		Shots.shoot(frame, out, "01-before.png");
		Shots.onEdt(pane::onResizeToFitText);
		Shots.shoot(frame, out, "02-after.png");
		Shots.quit();
	}
}
