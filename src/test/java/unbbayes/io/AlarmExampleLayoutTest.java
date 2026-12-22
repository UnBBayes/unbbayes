package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * No two nodes of the ALARM example ({@code examples/bn/net/alarm.net}) overlap, in edit mode or
 * as compiled belief cards (issue #1777). The file used to store a layout with nodes as little as
 * 6 pixels apart, so once compiled the cards covered each other's names and bars (the
 * docs-gallery-1 kit pictures showed it). The new layout keeps the old arrangement (each node's
 * row and left-to-right column) on a grid sized for compiled cards: 260-pixel columns, and rows as
 * tall as their tallest card. It is 2630 by 1004 pixels; {@code layout_network} gave 3480 by 1974.
 * Only the {@code position} lines changed, so the network and its posteriors are the same.
 * <p>
 * Headless: it checks the rectangles the canvas paints, computed with {@link NodeCardSize}, the
 * formula the canvas and {@code layout_network} share (#2046).
 */
public class AlarmExampleLayoutTest {

	private static final String ALARM = "examples/bn/net/alarm.net";

	/** No two compiled cards overlap: each card starts at its node's corner and grows right and down. */
	@Test
	public void compiledCardsDoNotOverlap() throws Exception {
		assertNoOverlap(rectangles(true), "compiled card");
	}

	/** No two nodes overlap in the edit view either, at the file's node size. */
	@Test
	public void nodesDoNotOverlapInEditView() throws Exception {
		assertNoOverlap(rectangles(false), "node");
	}

	/** The layout changed positions only: all 37 nodes of Beinlich et al.'s ALARM are still there. */
	@Test
	public void networkIsStillAlarm() throws Exception {
		assertEquals(37, load().getNodes().size());
	}

	private static ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(ALARM));
	}

	/** One rectangle per node, named, as the edit view or the compiled view paints it. */
	private static List<Object[]> rectangles(boolean compiled) throws Exception {
		List<Object[]> out = new ArrayList<Object[]>();
		for (Node n : load().getNodes()) {
			int x = (int) Math.round(n.getPosition().getX());
			int y = (int) Math.round(n.getPosition().getY());
			int w = compiled ? NodeCardSize.width(n.getWidth()) : n.getWidth();
			int h = compiled ? NodeCardSize.height(n.getStatesSize()) : n.getHeight();
			out.add(new Object[] { n.getName(), new Rectangle(x, y, w, h) });
		}
		return out;
	}

	private static void assertNoOverlap(List<Object[]> rects, String what) {
		for (int i = 0; i < rects.size(); i++) {
			for (int j = i + 1; j < rects.size(); j++) {
				Rectangle a = (Rectangle) rects.get(i)[1];
				Rectangle b = (Rectangle) rects.get(j)[1];
				assertTrue(what + "s " + rects.get(i)[0] + " " + a + " and " + rects.get(j)[0] + " " + b
						+ " overlap", !a.intersects(b));
			}
		}
	}
}
