package unbbayes.draw;

import java.awt.FontMetrics;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Fits a node's name in its shape (MEBN editor 2.0, #2876), in three steps:
 * <ol>
 * <li>the node grows with its name, up to {@link #MAX_WIDTH};</li>
 * <li>a longer name wraps to two lines, where a reader would break it: after a space or a comma or before an
 * opening bracket; if that doesn't do, inside a word, after an underscore or a hyphen or between the words of a
 * camelCase name; and only then anywhere;</li>
 * <li>a name too long for two lines ends in an ellipsis, and {@link #getTooltip()} gives it whole.</li>
 * </ol>
 * It only measures: the caller draws the lines and sets the width. Belief cards have their own sizes, in
 * {@link unbbayes.prs.NodeCardSize}.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class NodeNameFit {

	/** The widest a node grows for its name, in pixels at 100%. */
	public static final int MAX_WIDTH = 250;

	private static final String ELLIPSIS = "\u2026";

	private final List<String> lines;
	private final int width;
	private final String tooltip;

	private NodeNameFit(int width, String tooltip, String... lines) {
		this.lines = Collections.unmodifiableList(Arrays.asList(lines));
		this.width = width;
		this.tooltip = tooltip;
	}

	/**
	 * Fits a name in a node that may grow to {@link #MAX_WIDTH}.
	 *
	 * @param name     the name; null counts as empty
	 * @param metrics  the metrics of the font the name is drawn in, at 100%
	 * @param minWidth the narrowest the node may be, in pixels
	 * @param insets   what the shape keeps free of text, left and right together, in pixels
	 * @return the lines to draw, the node's width, and the tooltip if the name was cut
	 */
	public static NodeNameFit of(String name, FontMetrics metrics, int minWidth, int insets) {
		String text = name == null ? "" : name.trim();
		int textWidth = metrics.stringWidth(text);
		// a shape whose minimum is already wider keeps its width, and the name may use it
		int widest = Math.max(minWidth, MAX_WIDTH);
		int room = Math.max(0, widest - insets);
		if (textWidth <= room) {
			return new NodeNameFit(Math.max(minWidth, textWidth + insets), null, text);
		}
		int longest = longestPrefix(text, metrics, room);
		// the last place between words whose rest fits, else the last inside a word, else anywhere
		int between = lastBreak(text, longest, false);
		int inside = lastBreak(text, longest, true);
		for (int at : new int[] {between, inside, longest}) {
			if (at > 0 && fits(rest(text, at), metrics, room)) {
				return new NodeNameFit(widest, null, head(text, at), rest(text, at));
			}
		}
		if (longest == 0) {
			// no room for a single character: one line with the ellipsis
			return new NodeNameFit(widest, text, ELLIPSIS);
		}
		// too long for two lines: break well if that keeps at least half of the first line
		int at = between * 2 >= longest ? between : inside * 2 >= longest ? inside : longest;
		String second = rest(text, at);
		int kept = longestPrefix(second, metrics, room - metrics.stringWidth(ELLIPSIS));
		// the two parts are measured apart, so check them together: some fonts kern
		while (kept > 0 && !fits(second.substring(0, kept) + ELLIPSIS, metrics, room)) {
			kept = second.offsetByCodePoints(kept, -1);
		}
		return new NodeNameFit(widest, text, head(text, at), second.substring(0, kept).trim() + ELLIPSIS);
	}

	/** One or two lines, in order; never empty. */
	public List<String> getLines() { return lines; }

	/** The node's width at 100%, with the insets. */
	public int getWidth() { return width; }

	/** The full name if the lines don't show all of it, else null (no tooltip needed). */
	public String getTooltip() { return tooltip; }

	private static boolean fits(String text, FontMetrics metrics, int room) {
		return metrics.stringWidth(text) <= room;
	}

	private static String head(String text, int at) { return text.substring(0, at).trim(); }

	private static String rest(String text, int at) { return text.substring(at).trim(); }

	/** The end of the longest prefix that fits, never in the middle of a surrogate pair; 0 if none does. */
	private static int longestPrefix(String text, FontMetrics metrics, int room) {
		int end = 0;
		while (end < text.length()) {
			int next = text.offsetByCodePoints(end, 1);
			if (!fits(text.substring(0, next), metrics, room)) {
				break;
			}
			end = next;
		}
		return end;
	}

	/**
	 * The last place up to {@code limit} where a reader would break the name; 0 if there is none.
	 *
	 * @param insideWords false for places between words only, true for places inside a word only
	 */
	private static int lastBreak(String text, int limit, boolean insideWords) {
		for (int at = Math.min(limit, text.length() - 1); at > 0; at--) {
			char before = text.charAt(at - 1);
			char after = text.charAt(at);
			boolean found;
			if (insideWords) {
				found = before == '_' || before == '-' || Character.isLowerCase(before) && Character.isUpperCase(after);
			} else {
				found = after == '(' || (before == ' ' || before == ',') && after != ' ' && after != ',';
			}
			if (found) {
				return at;
			}
		}
		return 0;
	}
}
