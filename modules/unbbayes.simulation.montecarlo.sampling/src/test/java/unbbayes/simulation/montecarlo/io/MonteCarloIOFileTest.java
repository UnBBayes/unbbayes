package unbbayes.simulation.montecarlo.io;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.montecarlo.sampling.IRealSampler;

/**
 * The sample files of {@link MonteCarloIO} and {@link NumberMonteCarloIO} hold every row after {@code makeFile} returns:
 * the writers are buffered since #2694, and closing the stream flushes the buffer.
 */
public class MonteCarloIOFileTest {

	/** More rows than one 8 KiB buffer holds, so the file is written in several flushes and the last one at close. */
	private static final int ROWS = 3000;

	private File file;

	@Before
	public void setUp() throws Exception {
		file = File.createTempFile("montecarlo-2694-", ".txt", new File("target"));
	}

	@After
	public void tearDown() {
		file.delete();
	}

	private static ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		return node;
	}

	private List<String> lines() throws Exception {
		return Files.readAllLines(file.toPath(), Charset.defaultCharset());
	}

	@Test
	public void monteCarloIOWritesTheHeaderAndEveryRow() throws Exception {
		ProbabilisticNode a = node("A", "a0", "a1");
		ProbabilisticNode b = node("B", "b0", "b1", "b2");
		byte[][] matrix = new byte[ROWS][];
		for (int row = 0; row < ROWS; row++) {
			matrix[row] = new byte[] { (byte) (row % 2), (byte) (row % 3) };
		}
		List<Node> order = Arrays.<Node>asList(a, b);
		MonteCarloIO io = new MonteCarloIO(matrix, order);
		io.setFile(file);
		io.makeFile(Arrays.<Node>asList(b, a));	// printed in another order than sampled

		List<String> lines = lines();
		assertEquals(ROWS + 1, lines.size());
		assertEquals("B\tA", lines.get(0));
		assertEquals("b0\ta0", lines.get(1));
		assertEquals("b1\ta1", lines.get(2));
		int last = ROWS - 1;
		assertEquals("b" + (last % 3) + "\ta" + (last % 2), lines.get(ROWS));
	}

	@Test
	public void numberMonteCarloIOWritesTheHeaderAndEveryRow() throws Exception {
		final float[][] matrix = new float[ROWS][];
		for (int row = 0; row < ROWS; row++) {
			matrix[row] = new float[] { row, row + 0.5f, -row };
		}
		NumberMonteCarloIO io = new NumberMonteCarloIO(new IRealSampler() {
			public float[][] getSampledNumbersMatrix() {
				return matrix;
			}

			public List<String> getAttributeNames() {
				return Arrays.asList("x", "y", "z");
			}
		});
		io.setFile(file);
		io.makeFile(true);

		List<String> lines = lines();
		assertEquals(ROWS + 1, lines.size());
		assertEquals("x\ty\tz", lines.get(0));
		assertEquals("0.0\t0.5\t0.0", lines.get(1));
		int last = ROWS - 1;
		assertEquals((float) last + "\t" + (last + 0.5f) + "\t" + (float) -last, lines.get(ROWS));

		// without the header: only the rows
		io.makeFile(false);
		assertEquals(ROWS, lines().size());
	}
}
