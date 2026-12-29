package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collections;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;
import unbbayes.util.Debug;

/**
 * #2477: the cell cap ({@link Options#maxCells(long)}) refuses a node whose own table passes it before the tables are filled.
 *
 * <p>In LahoreBombing33 with its situation file, {@code IsAgentOf}'s probability table reads "any" victim expected at "any"
 * venue and "any" rival, so its SSBN node gets 17 parents of three states: 3^18 = 387,420,489 cells. Without the early check
 * the engine spent minutes or hours filling that table, a step that cannot be stopped, before the clique check refused it.</p>
 */
public class HeadlessMebnFamilyCapTest {

	private static final File LAHORE = new File("../../examples/mebn/LahoreBombing");

	private static Model lahore33;
	private static Model lahore35;

	@BeforeClass
	public static void load() throws Exception {
		Debug.setDebug(false);
		lahore33 = HeadlessMebn.load(new File(LAHORE, "LahoreBombing33.ubf"), new File(LAHORE, "LahoreBombing33.plm"));
		lahore35 = HeadlessMebn.load(new File(LAHORE, "LahoreBombing35.ubf"), new File(LAHORE, "LahoreBombing35.plm"));
	}

	/** A table over the cap: refused at once, naming the node, its parents and its size. Without chains, which would replace the table. */
	@Test
	public void aTableOverTheCapIsRefusedBeforeItIsBuilt() throws Exception {
		String before = System.getProperty(CountingChains.MODE_PROPERTY);
		System.setProperty(CountingChains.MODE_PROPERTY, "off");
		try {
			String message = refusal();
			assertTrue(message, message.contains("IsAgentOf"));
			assertTrue(message, message.contains("has 387420489 cells (18 variables)"));
		} finally {
			if (before == null) {
				System.clearProperty(CountingChains.MODE_PROPERTY);
			} else {
				System.setProperty(CountingChains.MODE_PROPERTY, before);
			}
		}
	}

	/** With chains the same node has small tables (#3227), and the junction tree is refused as early. */
	@Test
	public void withAChainTheJunctionTreeIsRefusedBeforeItIsBuilt() throws Exception {
		String message = refusal();
		assertTrue(message, message.contains("junction tree"));
	}

	/** @return why the question about IsAgentOf(AD, ConfAtk) in LahoreBombing33 is refused; it must not take as long as filling the table */
	private static String refusal() throws Exception {
		long start = System.nanoTime();
		String message = null;
		try {
			HeadlessMebn.query(lahore33, Collections.<Finding>emptyList(),
					Collections.singletonList(new Question("IsAgentOf", "AD", "ConfAtk")),
					new Options().maxCells(10000000L).timeoutMillis(120000L));
			fail("IsAgentOf(AD, ConfAtk) needs a table of 387,420,489 cells");
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
			message = e.getMessage();
		}
		long seconds = (System.nanoTime() - start) / 1000000000L;
		assertTrue("refused after " + seconds + " s: the table was built first?", seconds < 60);
		return message;
	}

	/**
	 * The early check never refuses what the clique check allows: on a model that answers (LahoreBombing35, 67 SSBN nodes),
	 * a cap equal to the largest clique still answers, and one cell less is refused.
	 */
	@Test
	public void aCapAtTheLargestCliqueStillAnswers() throws Exception {
		Question q = new Question("IsAgentOf", "AD", "ConfAtk");
		Result free = HeadlessMebn.query(lahore35, Collections.<Finding>emptyList(), Collections.singletonList(q), null);
		long largest = free.getLargestCliqueCells();
		assertTrue("an SSBN of some size: " + free.getSsbnNodes() + " nodes", free.getSsbnNodes() > 10);
		Result capped = HeadlessMebn.query(lahore35, Collections.<Finding>emptyList(), Collections.singletonList(q),
				new Options().maxCells(largest));
		assertEquals(free.getAnswers().get(0).getMarginals()[1], capped.getAnswers().get(0).getMarginals()[1], 1e-9);
		try {
			HeadlessMebn.query(lahore35, Collections.<Finding>emptyList(), Collections.singletonList(q), new Options().maxCells(largest - 1));
			fail("one cell under the largest clique");
		} catch (HeadlessMebnException e) {
			assertEquals(ErrorCode.CELL_CAP_EXCEEDED, e.getCode());
		}
	}
}
