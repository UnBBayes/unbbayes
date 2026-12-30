package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;

/**
 * The small pictures of MEBN's examples (#4747): the page <i>New MTheory</i> draws them from {@code examples.json}, so that it
 * reads no model. This test makes each picture from its model again, so that the two can't drift apart. After a change to a
 * model, the failure shows the text to put in the list.
 */
public class ExamplePicturesTest {

	/** A picture has no words, so a node's size is the same for every name and on every system. */
	private static final Dimension NODE = new Dimension(120, 44);
	private static final Dimension VARIABLE = new Dimension(90, 34);
	private static final int PADDING = 16;
	private static final int TITLE = 24;

	@Test
	public void everyCardHasThePictureAndSizeOfItsModel() throws Exception {
		// the tests of the plug-ins run in the folder of unbbayes.prs.mebn
		File examples = new File("examples");
		JSONArray list = new JSONObject(new String(Files.readAllBytes(new File(examples, "examples.json").toPath()),
				StandardCharsets.UTF_8)).getJSONArray("examples");
		for (int i = 0; i < list.length(); i++) {
			JSONObject entry = list.getJSONObject(i);
			String file = entry.getString("file");
			MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File(examples, file));
			String size = model.getDomainMFragList().size() + " MFrags";
			JSONObject picture = pictureOf(model);
			String expected = "\"size\": {\"en\": \"" + size + "\", \"pt\": \"" + size + "\"},\n\"picture\": " + picture;
			assertEquals(file + " should have\n" + expected, size, entry.getJSONObject("size").getString("en"));
			assertEquals(file + " should have\n" + expected, size, entry.getJSONObject("size").getString("pt"));
			assertEquals(file + " should have\n" + expected, picture.toString(), ordered(entry.getJSONObject("picture")));
		}
	}

	/** @return the picture as this test writes it, whatever order its members have in the list */
	private static String ordered(JSONObject picture) {
		return new JSONObject().put("frames", picture.getJSONArray("frames")).put("nodes", picture.getJSONArray("nodes"))
				.put("arcs", picture.getJSONArray("arcs")).toString();
	}

	/** Every MFrag as a frame, packed as in the full MTheory, with its nodes where the file puts them. */
	private static JSONObject pictureOf(MultiEntityBayesianNetwork model) {
		List<MFrag> mfrags = new ArrayList<MFrag>(model.getDomainMFragList());
		mfrags.sort(Comparator.comparing(MFrag::getName));

		List<Dimension> sizes = new ArrayList<Dimension>();
		List<List<Node>> nodes = new ArrayList<List<Node>>();
		List<List<Point>> places = new ArrayList<List<Point>>();
		for (MFrag mfrag : mfrags) {
			List<Node> own = new ArrayList<Node>();
			own.addAll(mfrag.getResidentNodeList());
			own.addAll(mfrag.getInputNodeList());
			own.addAll(mfrag.getContextNodeList());
			own.addAll(mfrag.getOrdinaryVariableList());
			// the same nodes in the same order, however the file was read
			own.sort(Comparator.<Node>comparingDouble(node -> node.getPosition().y)
					.thenComparingDouble(node -> node.getPosition().x).thenComparing(ExamplePicturesTest::kind)
					.thenComparing(Node::getName));
			List<Rectangle> bodies = new ArrayList<Rectangle>();
			List<Dimension> bodySizes = new ArrayList<Dimension>();
			for (Node node : own) {
				Dimension body = node instanceof OrdinaryVariable ? VARIABLE : NODE;
				bodySizes.add(body);
				bodies.add(new Rectangle((int) Math.round(node.getPosition().x) - body.width / 2,
						(int) Math.round(node.getPosition().y) - body.height / 2, body.width, body.height));
			}
			if (NodeRows.isUnplaced(own)) {
				bodies = NodeRows.of(own, bodySizes, 0);
			}
			bodies = NodeSpread.separate(bodies, new ArrayList<Rectangle>());
			Rectangle all = new Rectangle(bodies.get(0));
			for (Rectangle body : bodies) {
				all = all.union(body);
			}
			List<Point> middles = new ArrayList<Point>();
			for (Rectangle body : bodies) {
				middles.add(new Point(body.x + body.width / 2 - all.x + PADDING,
						body.y + body.height / 2 - all.y + PADDING + TITLE));
			}
			nodes.add(own);
			places.add(middles);
			sizes.add(new Dimension(all.width + 2 * PADDING, all.height + 2 * PADDING + TITLE));
		}

		List<Rectangle> frames = FramePacking.arrange(sizes, FramePacking.Shape.WIDE);
		JSONArray boxes = new JSONArray();
		JSONArray dots = new JSONArray();
		JSONArray lines = new JSONArray();
		for (int i = 0; i < frames.size(); i++) {
			Rectangle frame = frames.get(i);
			boxes.put(new JSONArray().put(frame.x).put(frame.y).put(frame.width).put(frame.height));
			int first = dots.length();
			for (int j = 0; j < nodes.get(i).size(); j++) {
				dots.put(new JSONArray().put(frame.x + places.get(i).get(j).x).put(frame.y + places.get(i).get(j).y)
						.put(kind(nodes.get(i).get(j))));
			}
			List<int[]> arcs = new ArrayList<int[]>();
			for (Edge edge : mfrags.get(i).getEdges()) {
				int from = nodes.get(i).indexOf(edge.getOriginNode());
				int to = nodes.get(i).indexOf(edge.getDestinationNode());
				if (from >= 0 && to >= 0) {
					arcs.add(new int[] {first + from, first + to});
				}
			}
			arcs.sort(Comparator.<int[]>comparingInt(arc -> arc[0]).thenComparingInt(arc -> arc[1]));
			for (int[] arc : arcs) {
				lines.put(new JSONArray().put(arc[0]).put(arc[1]));
			}
		}
		return new JSONObject().put("frames", boxes).put("nodes", dots).put("arcs", lines);
	}

	private static String kind(Node node) {
		return node instanceof OrdinaryVariable ? "v" : node instanceof ContextNode ? "x" : node instanceof InputNode ? "i" : "r";
	}
}
