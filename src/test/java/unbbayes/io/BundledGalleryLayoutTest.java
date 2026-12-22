package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * No two nodes of the bnlearn models bundled in {@code examples/gallery/bnlearn/} (#1894) overlap, in edit
 * mode or as compiled belief cards (issue #2467). bnlearn's files have no layout, so the first import saved
 * every node at (0, 0) and the editor showed one pile of cards. {@code tools/gallery/import_bnlearn.py} now
 * calls {@code layout_network} (a layered layout, causes above effects, with boxes as large as the compiled
 * cards) before it saves; only the {@code position} lines changed.
 * <p>
 * Headless, like {@link AlarmExampleLayoutTest}: it checks the rectangles the canvas paints, computed with
 * {@link NodeCardSize}, the formula the canvas and {@code layout_network} share (#2046).
 */
@RunWith(Parameterized.class)
public class BundledGalleryLayoutTest {

	/** @return each bundled file and its number of nodes (tools/gallery/catalogue.py) */
	@Parameters(name = "{0}")
	public static Collection<Object[]> files() {
		return Arrays.asList(new Object[][] {
			{ "sachs.net", 11 },
			{ "child.net", 20 },
			{ "insurance.net", 27 },
			{ "hailfinder.net", 56 },
			{ "win95pts.net", 76 },
		});
	}

	private final String file;
	private final int nodes;

	/**
	 * @param file  the file's name in {@code examples/gallery/bnlearn/}
	 * @param nodes its number of nodes
	 */
	public BundledGalleryLayoutTest(String file, int nodes) {
		this.file = file;
		this.nodes = nodes;
	}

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

	/** The layout changed positions only: every node of the model is still there. */
	@Test
	public void everyNodeIsStillThere() throws Exception {
		assertEquals(file, nodes, load().getNodes().size());
	}

	private ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/gallery/bnlearn/" + file));
	}

	/** One rectangle per node, named, as the edit view or the compiled view paints it. */
	private List<Object[]> rectangles(boolean compiled) throws Exception {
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

	private void assertNoOverlap(List<Object[]> rects, String what) {
		for (int i = 0; i < rects.size(); i++) {
			for (int j = i + 1; j < rects.size(); j++) {
				Rectangle a = (Rectangle) rects.get(i)[1];
				Rectangle b = (Rectangle) rects.get(j)[1];
				assertTrue(file + ": " + what + "s " + rects.get(i)[0] + " " + a + " and " + rects.get(j)[0] + " " + b
						+ " overlap", !a.intersects(b));
			}
		}
	}
}
