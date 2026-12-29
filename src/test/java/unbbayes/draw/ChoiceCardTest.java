package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.BestPlan;
import unbbayes.util.PercentText;

/** A decision's card has a row for each option, and nothing to observe by a click yet (#2993). */
public class ChoiceCardTest {

	@Test
	public void aDecisionHasARowForEachOption() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/oil-wildcatter.net"));
		final BestPlan plan = BestPlan.of(net);
		NodeBeliefs beliefs = new NodeBeliefs() {
			public String getName(Node node) {
				return node.getName();
			}

			public List<Integer> getStates(Node node) {
				return Collections.emptyList();
			}

			public double getBelief(Node node, int state) {
				return 0;
			}

			public boolean isObserved(Node node, int state) {
				return false;
			}

			@Override
			public List<ChoiceRows.Row> getChoices(Node node) {
				return ChoiceRows.of(plan.getEntry(node), new ChoiceRows.Words("best choice", "equally good", "only choice left", "impossible", "{0} more"));
			}

			@Override
			public String getTitleNote(Node node) {
				return "expected value";
			}
		};
		Node test = net.getNode("Test");
		BeliefCard card = new BeliefCard(beliefs, new PercentText());
		Dimension size = card.getSize(test);
		assertEquals(NodeStyle.HEADER_HEIGHT + 2 * NodeStyle.STATE_ROW_HEIGHT + NodeStyle.CARD_BOTTOM_PADDING, size.height);
		assertEquals(-1, card.getStateAt(test, new Rectangle(size), 10, NodeStyle.HEADER_HEIGHT + 2));
		BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		card.paint(g, test, new Rectangle(size), false, -1);
		g.dispose();
		assertTrue(ImageIO.write(image, "png", new File("target/choice-card.png")));
	}
}
