package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The published models in {@code examples/gallery/bnma/} (issue #4141) give the right answers and can be read on the
 * canvas.
 * <p>
 * The expected answers were calculated from the original Netica files without UnBBayes, by
 * {@code tools/gallery/netica_answers.py}: probabilities with and without findings, and the values of the options of
 * each decision.
 */
@RunWith(Parameterized.class)
public class BnmaGalleryTest {

	private static final File MODELS = new File("examples/gallery/bnma");
	private static final File ANSWERS = new File("src/test/resources/unbbayes/io/bnma-gallery");
	/** UnBBayes keeps its tables as float. */
	private static final double PROBABILITY = 2e-6;
	/** For values, relative to the value if that is above 1. */
	private static final double VALUE = 1e-5;

	/** @return the names of the models: those with expected answers */
	@Parameters(name = "{0}")
	public static Collection<Object[]> models() {
		List<Object[]> out = new ArrayList<Object[]>();
		for (String name : names(ANSWERS, ".tsv")) {
			out.add(new Object[] { name });
		}
		return out;
	}

	private static List<String> names(File folder, String end) {
		List<String> out = new ArrayList<String>();
		for (String f : folder.list()) {
			if (f.endsWith(end)) {
				out.add(f.substring(0, f.length() - end.length()));
			}
		}
		Collections.sort(out);
		return out;
	}

	private final String name;

	/** @param name the model's name, without {@code .net} */
	public BnmaGalleryTest(String name) {
		this.name = name;
	}

	/** No model is in the folder without expected answers, and none is missing. */
	@Test
	public void everyModelHasExpectedAnswers() {
		assertEquals(names(ANSWERS, ".tsv"), names(MODELS, ".net"));
	}

	/** Every answer agrees with the one calculated without UnBBayes. */
	@Test
	public void answersAreRight() throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		String question = null;
		int compared = 0;
		for (String line : Files.readAllLines(new File(ANSWERS, name + ".tsv").toPath(), StandardCharsets.UTF_8)) {
			String[] c = line.split("\t");
			if (c[0].equals("Q")) {
				question = line.replace('\t', ' ');
				ask(net, algorithm, c);
			} else if (c[0].equals("P") || c[0].equals("U")) {
				TreeVariable node = (TreeVariable) net.getNode(c[1]);
				assertNotNull(name + " has " + c[1], node);
				assertEquals(name + ": states of " + c[1], c.length - 2, node.getStatesSize());
				for (int i = 2; i < c.length; i++) {
					if (c[i].equals("-")) {
						continue; // an impossible option has no value (#3490)
					}
					double expected = Double.parseDouble(c[i]);
					double tolerance = c[0].equals("P") ? PROBABILITY : VALUE * Math.max(1, Math.abs(expected));
					assertEquals(name + ", " + question + ": " + c[1] + " " + node.getStateAt(i - 2), expected,
							node.getMarginalAt(i - 2), tolerance);
					compared++;
				}
			}
		}
		assertTrue(name + " was compared", compared > 0);
	}

	private void ask(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm, String[] question) throws Exception {
		if (question.length == 1) {
			return; // the first question: no findings
		}
		algorithm.reset();
		for (String finding : Arrays.asList(question).subList(1, question.length)) {
			int at = finding.lastIndexOf('=');
			((TreeVariable) net.getNode(finding.substring(0, at))).addFinding(Integer.parseInt(finding.substring(at + 1)));
		}
		algorithm.propagate();
	}

	/** What the import takes out is out: Netica's text boxes and the state for impossible rows. */
	@Test
	public void onlyTheNetworkIsLeft() throws Exception {
		for (Node n : load().getNodes()) {
			assertFalse(name + ": text box " + n.getName(), n.getName().matches("(NOTE|TITLE)\\d+"));
			for (int i = 0; i < n.getStatesSize(); i++) {
				assertFalse(name + ": " + n.getName(), "absurd".equals(n.getStateAt(i)));
			}
		}
	}

	/** No two nodes overlap, as nodes to edit or as compiled cards. */
	@Test
	public void nothingOverlaps() throws Exception {
		for (boolean compiled : new boolean[] { false, true }) {
			List<Rectangle> places = new ArrayList<Rectangle>();
			for (INode node : load().getNodes()) {
				Node n = (Node) node;
				Rectangle r = new Rectangle((int) Math.round(n.getPosition().getX()), (int) Math.round(n.getPosition().getY()),
						compiled ? NodeCardSize.width(n.getWidth()) : n.getWidth(),
						compiled ? NodeCardSize.height(n.getStatesSize()) : n.getHeight());
				for (Rectangle other : places) {
					assertFalse(name + ": " + n.getName() + (compiled ? ", compiled" : "") + " overlaps", r.intersects(other));
				}
				places.add(r);
			}
		}
	}

	private ProbabilisticNetwork load() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(MODELS, name + ".net"));
	}
}
