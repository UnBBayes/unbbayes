package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.draw.BeliefCard;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.PercentText;

/** What a card of <i>Beliefs</i> says (#2989): five states at most, a line for the others, and <i>uncertain</i>. Nothing needs a display. */
public class BeliefCardTextTest {

	private static final ResourceBundle[] LANGUAGES = {new GuiResources(), new GuiResources_pt()};

	private double[] numbers;
	private int observed = -1;
	private boolean uncertain;

	private final NodeBeliefs beliefs = new NodeBeliefs() {
		@Override
		public String getName(Node node) {
			return node.getName();
		}

		@Override
		public List<Integer> getStates(Node node) {
			List<Integer> states = new ArrayList<Integer>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				states.add(i);
			}
			return states;
		}

		@Override
		public double getBelief(Node node, int state) {
			return numbers[state];
		}

		@Override
		public boolean isObserved(Node node, int state) {
			return state == observed;
		}

		@Override
		public boolean isUncertain(Node node) {
			return uncertain;
		}
	};

	private Node node(double... numbers) {
		this.numbers = numbers;
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A name that is long enough");
		while (node.getStatesSize() > 0) {
			node.removeLastState();
		}
		for (int i = 0; i < numbers.length; i++) {
			node.appendState("s" + i);
		}
		return node;
	}

	private BeliefCard card(ResourceBundle words) {
		return new BeliefCard(beliefs, new PercentText(1, Locale.ENGLISH), words);
	}

	private BufferedImage paint(BeliefCard card, Node node) {
		Dimension size = card.getSize(node);
		BufferedImage image = new BufferedImage(size.width + 20, size.height + 20, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		card.paint(g, node, new Rectangle(10, 10, size.width, size.height), false, -1);
		g.dispose();
		return image;
	}

	private static int count(BufferedImage image, Color color, Rectangle area) {
		int count = 0;
		for (int x = area.x; x < area.x + area.width; x++) {
			for (int y = area.y; y < area.y + area.height; y++) {
				count += image.getRGB(x, y) == color.getRGB() ? 1 : 0;
			}
		}
		return count;
	}

	private static double[] many(int count) {
		double[] numbers = new double[count];
		Arrays.fill(numbers, 0.1 / (count - 5));
		int[] likely = {70, 3, 41, 12, 8};
		double[] most = {0.4, 0.2, 0.15, 0.1, 0.05};
		for (int i = 0; i < likely.length; i++) {
			numbers[likely[i]] = most[i];
		}
		return numbers;
	}

	@Test
	public void theFiveMostLikelyStatesHaveARow() {
		Node node = node(many(77));
		BeliefCard card = card(LANGUAGES[0]);
		assertEquals(Arrays.asList(70, 3, 41, 12, 8), card.getStatesShown(node));
		assertEquals("equal ones stay in the file's order", Arrays.asList(0, 1, 2, 3, 4),
				card.getStatesShown(node(0.125, 0.125, 0.125, 0.125, 0.125, 0.125, 0.125, 0.125)));
	}

	/** The row <i>1 more</i> has room, also when there are as many rows as states. */
	@Test
	public void sixStatesHaveRoomForTheirLastRow() {
		for (ResourceBundle words : LANGUAGES) {
			Node six = node(0.3, 0.2, 0.2, 0.1, 0.1, 0.1), seven = node(0.3, 0.2, 0.1, 0.1, 0.1, 0.1, 0.1);
			six.setName("S");
			seven.setName("S");
			assertEquals(card(words).getSize(seven), card(words).getSize(six));
		}
	}

	/** An update leaves noise in the last digits, which must not change which state comes first. */
	@Test
	public void statesThatDifferOnlyByRoundingKeepTheOrderOfTheFile() {
		assertEquals(Arrays.asList(6, 0, 1, 2, 3), card(LANGUAGES[0]).getStatesShown(
				node(0.1, 0.1 + 1e-9, 0.1 + 3e-9, 0.1 + 2e-9, 0.1 + 5e-9, 0.1 + 4e-9, 0.4)));
	}

	@Test
	public void theLineForTheOthersCountsThem() {
		String[][] texts = {{"1 more", "72 more"}, {"1 outro", "72 outros"}};
		for (int i = 0; i < LANGUAGES.length; i++) {
			String pattern = LANGUAGES[i].getString("beliefCardMore");
			assertEquals(texts[i][0], MessageFormat.format(pattern, 1));
			assertEquals(texts[i][1], MessageFormat.format(pattern, 72));
		}
	}

	@Test
	public void fiveOrFewerKeepTheOrderOfTheFile() {
		assertEquals(Arrays.asList(0, 1, 2, 3, 4), card(LANGUAGES[0]).getStatesShown(node(0.1, 0.2, 0.4, 0.1, 0.2)));
	}

	@Test
	public void withoutWordsACardShowsEveryState() {
		Node node = node(many(77));
		BeliefCard card = new BeliefCard(beliefs, new PercentText(1, Locale.ENGLISH));
		assertEquals(77, card.getStatesShown(node).size());
		int before = card.getSize(node).height;
		uncertain = true;
		assertEquals(before, card.getSize(node).height);
		assertEquals(NodeStyle.STATE_ROW_HEIGHT * 71, before - card(LANGUAGES[0]).getSize(node).height);
	}

	@Test
	public void aClickFindsTheStateThatTheRowShowsAndNoneOnTheLineForTheOthers() {
		Node node = node(many(77));
		BeliefCard card = card(LANGUAGES[0]);
		Rectangle box = new Rectangle(card.getSize(node));
		int[] expected = {70, 3, 41, 12, 8, -1};
		for (int row = 0; row < expected.length; row++) {
			assertEquals("row " + row, expected[row],
					card.getStateAt(node, box, 30, NodeStyle.HEADER_HEIGHT + row * NodeStyle.STATE_ROW_HEIGHT + 5));
			for (int x : new int[] {1, box.width - 2}) { // the whole row, from the name to the percentage
				assertEquals("row " + row, expected[row],
						card.getStateAt(node, box, x, NodeStyle.HEADER_HEIGHT + row * NodeStyle.STATE_ROW_HEIGHT + 5));
			}
		}
	}

	/** The line for the others also says how probable they are together. */
	@Test
	public void theLineForTheOthersHasTheirTotal() {
		BeliefCard card = card(LANGUAGES[0]);
		double[][] others = {{0.06, 0.04}, {0.05, 0.05}, {0.08, 0.04}};
		int[][] lines = new int[others.length][];
		for (int i = 0; i < others.length; i++) {
			Node node = node(0.4, 0.2, 0.15, 0.1, 0.09, others[i][0], others[i][1]);
			BufferedImage image = paint(card, node);
			lines[i] = image.getRGB(10, 10 + NodeStyle.HEADER_HEIGHT + 5 * NodeStyle.STATE_ROW_HEIGHT, card.getSize(node).width,
					NodeStyle.STATE_ROW_HEIGHT, null, 0, card.getSize(node).width);
		}
		assertTrue("the same total, the same line", Arrays.equals(lines[0], lines[1]));
		assertFalse("another total", Arrays.equals(lines[0], lines[2]));
	}

	/** A list that has room for one shows the first in the order of the file, also when an update left noise in the last digits. */
	@Test
	public void ofEquallyLikelyStatesTheFirstIsNamed() {
		assertEquals(0, beliefs.getMostLikely(node(0.5, 0.5)));
		assertEquals(0, beliefs.getMostLikely(node(0.5 - 1e-8, 0.5 + 1e-8)));
		assertEquals(1, beliefs.getMostLikely(node(0.4, 0.6)));
	}

	/** A shape keeps the green outline and the check mark of an observed node, and the dashed outline of uncertain evidence. */
	@Test
	public void aShapeKeepsTheMarksOfItsEvidence() {
		BeliefCard card = card(LANGUAGES[0]);
		Node node = node(0.5, 0.5);
		CanvasPalette palette = CanvasPalette.current();
		Dimension size = card.getShapeSize(node, "s0");
		Rectangle box = new Rectangle(10, 10, size.width, size.height);
		Rectangle corner = new Rectangle(box.x + box.width - 30, box.y + 3, 27, 22);
		int across = box.width - 40;
		BufferedImage plain = shape(card, node, box);
		assertEquals("a whole outline", across, columns(plain, box, palette.line(CanvasPalette.MFragNode.RESIDENT)));
		uncertain = true;
		int dashed = columns(shape(card, node, box), box, palette.line(CanvasPalette.MFragNode.RESIDENT));
		assertTrue("dashes: " + dashed, dashed > 0 && dashed < across);
		uncertain = false;
		observed = 0;
		BufferedImage marked = shape(card, node, box);
		assertEquals("a green outline", across, columns(marked, box, palette.observed()));
		assertEquals(0, count(plain, palette.observed(), corner));
		assertTrue("a check mark", count(marked, palette.observed(), corner) > 10);
	}

	private static BufferedImage shape(BeliefCard card, Node node, Rectangle box) {
		BufferedImage image = new BufferedImage(box.width + 20, box.height + 20, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		card.paintShape(g, node, box, "s0", false);
		g.dispose();
		return image;
	}

	/** @return in how many columns the upper edge of the box has this colour, without its corners */
	private static int columns(BufferedImage image, Rectangle box, Color color) {
		int found = 0;
		for (int x = box.x + 20; x < box.x + box.width - 20; x++) {
			found += count(image, color, new Rectangle(x, box.y - 1, 1, 3)) > 0 ? 1 : 0;
		}
		return found;
	}

	/** Its text is in the colour of a link, and it has no bar. */
	@Test
	public void theLastLineCountsTheOthers() {
		assertEquals("72 more", java.text.MessageFormat.format(LANGUAGES[0].getString("beliefCardMore"), 72));
		assertEquals("72 outros", java.text.MessageFormat.format(LANGUAGES[1].getString("beliefCardMore"), 72));
		Node node = node(many(77));
		BeliefCard card = card(LANGUAGES[0]);
		BufferedImage image = paint(card, node);
		int width = card.getSize(node).width, top = 10 + NodeStyle.HEADER_HEIGHT + 5 * NodeStyle.STATE_ROW_HEIGHT;
		CanvasPalette palette = CanvasPalette.current();
		assertTrue(count(image, palette.accent(), new Rectangle(10, top, width / 2, NodeStyle.STATE_ROW_HEIGHT)) > 5);
		assertEquals("no track of a bar", 0,
				count(image, palette.divider(), new Rectangle(10 + width - 50, top, 40, NodeStyle.STATE_ROW_HEIGHT)));
	}

	/** Whatever is learned, and in each language. Otherwise, two cards could come to touch. */
	@Test
	public void evidenceNeverMakesACardLarger() {
		for (ResourceBundle words : LANGUAGES) {
			for (double[] numbers : new double[][] {{0.3, 0.7}, many(77)}) {
				uncertain = false;
				observed = -1;
				Node node = node(numbers);
				BeliefCard card = card(words);
				Dimension before = card.getSize(node);
				assertEquals(card.getLargestSize(node), before);
				uncertain = true;
				assertEquals(before, card.getSize(node));
				observed = 1;
				assertEquals(before, card.getSize(node));
			}
		}
	}

	@Test
	public void uncertainEvidenceHasADashedOutlineAndAWord() {
		Node node = node(0.3, 0.7);
		BeliefCard card = card(LANGUAGES[0]);
		Dimension size = card.getSize(node);
		Rectangle top = new Rectangle(30, 10, size.width - 40, 1), sign = new Rectangle(10 + size.width - 40, 14, 28, 18);
		Color outline = CanvasPalette.current().outline();
		BufferedImage before = paint(card, node);
		assertEquals("a line without a gap", top.width, count(before, outline, top));
		uncertain = true;
		BufferedImage image = paint(card, node);
		int painted = count(image, outline, top);
		assertTrue("dashes: " + painted, painted > top.width / 3 && painted < top.width * 3 / 4);
		assertTrue("the word", differ(before, image, sign));
		assertEquals("the bars stay as they were", bars(before, size), bars(image, size));
		observed = 1;
		BufferedImage both = paint(card, node);
		uncertain = false;
		assertFalse("an observed state is certain", differ(paint(card, node), both, new Rectangle(both.getWidth(), both.getHeight())));
	}

	private static boolean differ(BufferedImage one, BufferedImage other, Rectangle area) {
		for (int x = area.x; x < area.x + area.width; x++) {
			for (int y = area.y; y < area.y + area.height; y++) {
				if (one.getRGB(x, y) != other.getRGB(x, y)) {
					return true;
				}
			}
		}
		return false;
	}

	private static int bars(BufferedImage image, Dimension size) {
		return count(image, CanvasPalette.current().mostLikely(),
				new Rectangle(10 + size.width / 2, 10 + NodeStyle.HEADER_HEIGHT, size.width / 2 - 5, size.height - NodeStyle.HEADER_HEIGHT - 4));
	}

	@Test
	public void twoStatesThatAreEquallyLikelyAreBothBlue() {
		BeliefCard card = card(LANGUAGES[0]);
		Node one = node(0.4, 0.3, 0.3), two = node(0.4, 0.4, 0.2);
		int single = bars(paint(card, node(0.4, 0.3, 0.3)), card.getSize(one));
		assertNotEquals(0, single);
		assertEquals(2 * single, bars(paint(card, node(0.4, 0.4, 0.2)), card.getSize(two)));
	}
}
