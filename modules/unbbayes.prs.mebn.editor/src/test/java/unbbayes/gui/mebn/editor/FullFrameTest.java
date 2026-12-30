package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.ResourceController;

/** One MFrag of the full MTheory (#4745). */
public class FullFrameTest {

	@Test
	public void everyNodeIsInsideItsFrameAndCoversNoOtherAndTheModelStays() throws Exception {
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		Words words = new Words();
		for (MFrag mfrag : starTrek.getDomainMFragList()) {
			List<Node> nodes = new ArrayList<Node>(mfrag.getResidentNodeList());
			nodes.addAll(mfrag.getInputNodeList());
			nodes.addAll(mfrag.getContextNodeList());
			nodes.addAll(mfrag.getOrdinaryVariableList());
			List<String> before = new ArrayList<>();
			for (Node node : nodes) {
				before.add(node.getPosition().x + " " + node.getPosition().y + " " + node.getWidth() + " " + node.getHeight());
			}
			FullFrame frame = new FullFrame(mfrag, words, true, true);
			Rectangle whole = new Rectangle(frame.getSize());
			List<Rectangle> bodies = new ArrayList<>();
			for (int i = 0; i < nodes.size(); i++) {
				Node node = nodes.get(i);
				Rectangle body = frame.bodyOf(node);
				assertNotNull(node.getName(), body);
				assertTrue(mfrag.getName() + " " + node.getName(), whole.contains(body));
				for (Rectangle other : bodies) {
					assertTrue(mfrag.getName() + " " + node.getName(), !other.intersects(body));
				}
				bodies.add(body);
				assertEquals(before.get(i),
						node.getPosition().x + " " + node.getPosition().y + " " + node.getWidth() + " " + node.getHeight());
			}
			BufferedImage picture = new BufferedImage(whole.width, whole.height, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = picture.createGraphics();
			frame.paint(g, false);
			g.dispose();
		}
	}
	/** With both boxes of <i>Show</i> empty, the variables are one line and a resident node has its name alone. */
	@Test
	public void withoutVariablesAndStatesTheFrameIsSmaller() throws Exception {
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		MFrag mfrag = starTrek.getDomainMFragList().stream().filter(one -> "DangerToSelf_MFrag".equals(one.getName())).findFirst().get();
		Words words = new Words();
		FullFrame all = new FullFrame(mfrag, words, true, true);
		FullFrame less = new FullFrame(mfrag, words, false, false);
		assertEquals("s, st: Starship \u00b7 t: TimeStep", less.getVariablesLine());
		assertEquals(null, all.getVariablesLine());
		assertEquals(null, less.bodyOf(mfrag.getOrdinaryVariableList().get(0)));
		assertTrue(less.getSize().height < all.getSize().height);
		Node resident = mfrag.getResidentNodeList().get(0);
		assertTrue(less.bodyOf(resident).height < all.bodyOf(resident).height);
	}

	/** Nodes that nobody has placed are in rows, as in Model: variables at the top, residents at the bottom. */
	@Test
	public void nodesWithoutPlacesAreInRows() throws Exception {
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		MFrag mfrag = starTrek.getDomainMFragList().stream().filter(one -> "DangerToSelf_MFrag".equals(one.getName())).findFirst().get();
		List<Node> nodes = new ArrayList<Node>(mfrag.getResidentNodeList());
		nodes.addAll(mfrag.getInputNodeList());
		nodes.addAll(mfrag.getContextNodeList());
		nodes.addAll(mfrag.getOrdinaryVariableList());
		for (Node node : nodes) {
			node.setPosition(100, 100);
		}
		FullFrame frame = new FullFrame(mfrag, new Words(), true, true);
		int resident = frame.bodyOf(mfrag.getResidentNodeList().get(0)).y;
		for (Node input : mfrag.getInputNodeList()) {
			assertTrue("the inputs are above the resident", frame.bodyOf(input).y < resident);
		}
		List<?> variables = mfrag.getOrdinaryVariableList();
		assertTrue(variables.size() > 1);
		assertEquals("the variables are one row", frame.bodyOf((Node) variables.get(0)).y, frame.bodyOf((Node) variables.get(1)).y);
	}

	/** A frame takes the same room in both languages, on an English system and on a Portuguese one. */
	@Test
	public void aFrameIsAsLargeInEnglishAsInPortuguese() throws Exception {
		Locale before = Locale.getDefault();
		try {
			List<Dimension> first = new ArrayList<Dimension>();
			for (Locale system : new Locale[] {Locale.US, new Locale("pt", "BR")}) {
				Locale.setDefault(system);
				ResourceController.newInstance().setDefaultLocale(system);
				MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
				List<Dimension> sizes = new ArrayList<Dimension>();
				for (MFrag mfrag : starTrek.getDomainMFragList()) {
					Dimension english = new FullFrame(mfrag, new Words(Locale.ENGLISH), true, true).getSize();
					assertEquals(mfrag.getName(), english,
							new FullFrame(mfrag, new Words(new Locale("pt", "BR")), true, true).getSize());
					sizes.add(english);
				}
				if (first.isEmpty()) {
					first = sizes;
				}
				assertEquals("on " + system, first, sizes);
			}
		} finally {
			Locale.setDefault(before);
			ResourceController.newInstance().setDefaultLocale(before);
		}
	}

}
