package unbbayes.prs;

import static org.junit.Assert.assertEquals;

import java.awt.Color;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNodeWrapper;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * The int colour API of {@link Node} (issue #964) goes through getColor and setColor, so nodes
 * that override them, such as wrappers, answer with the colour they show (TL review on #985).
 */
public class NodeColorRGBTest {

	@Test
	public void aWrapperAnswersWithTheWrappedNodesColour() {
		ProbabilisticNode wrapped = new ProbabilisticNode();
		wrapped.setColor(new Color(0x12, 0x34, 0x56));
		ProbabilisticNodeWrapper wrapper = new ProbabilisticNodeWrapper(wrapped);
		assertEquals(Integer.valueOf(new Color(0x12, 0x34, 0x56).getRGB()), wrapper.getColorRGB());
		wrapper.setColorRGB(Integer.valueOf(new Color(0xab, 0xcd, 0xef).getRGB()));
		assertEquals(new Color(0xab, 0xcd, 0xef), wrapped.getColor());
	}

	@Test
	public void aContinuousNodeDefaultsToItsOwnColour() {
		assertEquals(ContinuousNode.getStaticColor().getRGB(), new ContinuousNode().getDefaultColorRGB());
	}
}
