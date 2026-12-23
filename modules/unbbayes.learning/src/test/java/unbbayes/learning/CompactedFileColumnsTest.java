package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * The column choices of Tools &gt; Learning on a compacted file, and the node widths of Edit the Learned Network
 * (#1857), without a display: which column the frequency window chooses first, which columns the variables window
 * offers, and how wide each learned node is made for its name. {@link CompactedFileDialogGuiTest} walks the same
 * file through the windows.
 */
public class CompactedFileColumnsTest {

	/** contact-lenses3.txt's columns. */
	private static final List<String> CONTACT_LENSES = Arrays.asList("age", "spectacle", "astigmatism", "tear",
			"contact", "tot");

	@Test
	public void theFrequencyWindowChoosesTheCountColumn() {
		assertEquals("tot, not age", 5, CompactChooseWindow.countColumn(CONTACT_LENSES));
		assertEquals(1, CompactChooseWindow.countColumn(Arrays.asList("a", " Count ", "b")));
		assertEquals("PT", 0, CompactChooseWindow.countColumn(Arrays.asList("Frequência", "a")));
		// tot is preferred to count, whatever their order
		assertEquals(1, CompactChooseWindow.countColumn(Arrays.asList("count", "TOT")));
	}

	@Test
	public void withNoCountNameTheFirstColumnStays() {
		assertEquals(-1, CompactChooseWindow.countColumn(Arrays.asList("age", "total_cholesterol", "counter")));
		assertEquals(-1, CompactChooseWindow.countColumn(Collections.<String>emptyList()));
	}

	@Test
	public void theVariablesWindowDoesNotOfferTheCount() {
		ArrayList<Node> columns = new ArrayList<Node>();
		for (int i = 0; i < CONTACT_LENSES.size(); i++) {
			columns.add(new LearningNode(CONTACT_LENSES.get(i), i));
		}
		assertEquals("not compacted: every column", CONTACT_LENSES, names(ChooseVariablesWindow.offered(columns)));
		((LearningNode) columns.get(5)).isRep(true);
		assertEquals(CONTACT_LENSES.subList(0, 5), names(ChooseVariablesWindow.offered(columns)));
		assertEquals("the file's columns are kept", 6, columns.size());
	}

	@Test
	public void aNodeIsWidenedForItsNameAndPutBack() {
		LearningNode shortName = new LearningNode("age", 0);
		LearningNode longName = new LearningNode("astigmatism", 1);
		LearningNode veryLong = new LearningNode("a name far too long to fit in any node of the dialog", 2);
		List<Node> nodes = Arrays.<Node>asList(shortName, longName, veryLong);
		int defaultWidth = Node.getDefaultWidth();
		Map<Node, double[]> before = LearnedNodeWidths.fit(nodes);

		assertEquals("a short name keeps the default width", defaultWidth, shortName.getWidth());
		assertTrue("astigmatism is widened: " + longName.getWidth(), longName.getWidth() > defaultWidth);
		assertEquals("astigmatism is drawn whole", "astigmatism", fitted(longName));
		assertEquals("never wider than its row allows", LearnedNodeWidths.MAX_WIDTH, veryLong.getWidth());
		assertEquals(Node.getDefaultHeight(), longName.getHeight());

		LearnedNodeWidths.restore(before);
		for (Node node : nodes) {
			assertEquals(node.getName(), defaultWidth, node.getWidth());
		}
	}

	@Test
	public void aWideNodeIsNeverNarrowed() {
		assertEquals(300, LearnedNodeWidths.widthFor(10, 300));
		assertEquals(NodeStyle.widthToFitLabel(100), LearnedNodeWidths.widthFor(100, 80));
	}

	/** @return the name as the node card draws it at the node's width: whole, or cut with an ellipsis */
	private static String fitted(Node node) {
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			FontMetrics metrics = g.getFontMetrics(NodeStyle.labelFont());
			int room = (int) NodeStyle.body(node.getWidth(), node.getHeight()).width - NodeStyle.LABEL_INSET_LEFT
					- NodeStyle.LABEL_INSET_RIGHT;
			return NodeStyle.fit(metrics, node.getName(), room);
		} finally {
			g.dispose();
		}
	}

	private static List<String> names(List<Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		return names;
	}
}
