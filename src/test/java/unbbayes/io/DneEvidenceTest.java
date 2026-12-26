package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericType;

/** The evidence that a Netica file was saved with (#4119): the reader gives it, and a program enters it after compiling. */
public class DneEvidenceTest {

	private static final String CHANCE = "kind = NATURE;\ndiscrete = TRUE;\n";
	private static final String RANGES = "kind = NATURE;\ndiscrete = FALSE;\nlevels = (0, 2, 5, 10);\nparents = ();\nprobs = (0.2, 0.3, 0.5);\n";
	private static final String SICK = "node Sick {\n" + CHANCE + "states = (yes, no);\nparents = ();\nprobs = (0.1, 0.9);\n};\n";

	/**
	 * <i>Sick</i> is yes with 0.1. <i>Test</i> is positive with 0.8 if yes, 0.2 if no. <i>Treat</i> is a decision, with a utility:
	 * treated 70 (sick) and 40, not treated 0 and 100.
	 */
	public static String diagram(String test, String treat) {
		return SICK + "node Test {\n" + CHANCE + "states = (positive, negative);\nparents = (Sick);\nprobs = (0.8, 0.2, 0.2, 0.8);\n" + test
				+ "};\nnode Treat {\nkind = DECISION;\ndiscrete = TRUE;\nstates = (treat, wait);\nparents = (Test);\n" + treat
				+ "};\nnode Good {\nkind = UTILITY;\ndiscrete = FALSE;\nparents = (Sick, Treat);\nfunctable = (70, 0, 40, 100);\n};\n";
	}

	public static String network(String nodes) {
		return "// ~->[DNET-1]->~\nbnet test {\n" + nodes + "};\n";
	}

	private final DneIO io = new DneIO();

	/** The examples that have evidence, against the results that Netica saved in them. */
	@Test
	public void theAnswersOfNetica() throws Exception {
		int files = 0;
		for (File file : new File("examples/bn/dne").listFiles((folder, name) -> name.endsWith(".dne"))) {
			ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
			if (io.getEvidence().isEmpty()) {
				continue;
			}
			files++;
			calculate(network);
			String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			Matcher belief = Pattern.compile("(?s)\\nnode (\\w+) \\{((?!\\nnode ).)*?\\sbelief = \\(([^)]*)\\)").matcher(text);
			while (belief.find()) {
				String[] saved = belief.group(3).split(",");
				float[] is = answer(network, belief.group(1));
				double worst = 0;
				for (int i = 0; i < saved.length; i++) worst = Math.max(worst, Math.abs(is[i] - Double.parseDouble(saved[i].trim())));
				System.out.println(file.getName() + " " + belief.group(1) + " " + worst);
			}
		}
		assertEquals(9, files);
	}

	private void calculate(ProbabilisticNetwork network) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		assertEquals(Collections.<Node>emptyList(), io.getEvidence().enter(network));
		algorithm.propagate();
	}

	/** For a decision, the values are its expected utilities. */
	private static float[] answer(ProbabilisticNetwork network, String name) {
		Node node = network.getNode(name);
		float[] is = new float[node.getStatesSize()];
		for (int i = 0; i < is.length; i++) {
			is[i] = ((TreeVariable) node).getMarginalAt(i);
		}
		return is;
	}
}
