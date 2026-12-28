package unbbayes.draw;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/** Lets tests of other packages use {@link NamesPreference} without touching the user's own choice. */
public final class NamesPreferenceTestSupport {

	private static Preferences scratch;

	private NamesPreferenceTestSupport() {
	}

	/** Stores the choice in a new, empty node. */
	public static synchronized void useScratchNode() {
		scratch = Preferences.userRoot().node("unbbayes-tests/names-" + System.nanoTime());
		NamesPreference.useNodeForTests(scratch);
	}

	/** Forgets what is in memory, as a restart does. */
	public static synchronized void restart() {
		NamesPreference.useNodeForTests(scratch);
	}

	/** Goes back to the real user preferences and deletes the scratch node. */
	public static synchronized void restore() throws BackingStoreException {
		NamesPreference.useNodeForTests(null);
		if (scratch != null) {
			scratch.removeNode();
			scratch = null;
		}
	}

	/** @return the name that is painted on a node */
	public static String shownName(UShape shape) {
		return shape.getShownName();
	}

	/** @return the lines of the name as they are painted, with | between them */
	public static String linesOn(UShape shape) {
		java.awt.geom.Rectangle2D.Double body = NodeStyle.body(shape.getWidth(), shape.getHeight());
		java.awt.FontMetrics metrics = shape.getFontMetrics(shape.getLabelFont());
		NodeStyle.Kind kind = shape instanceof UShapeUtilityNode ? NodeStyle.Kind.UTILITY : NodeStyle.Kind.CHANCE;
		return String.join("|", NameBox.lines(metrics, shape.getShownName(), NameBox.lineWidth(kind, body.width),
				NameBox.mostLines(metrics, body.height)));
	}
}
