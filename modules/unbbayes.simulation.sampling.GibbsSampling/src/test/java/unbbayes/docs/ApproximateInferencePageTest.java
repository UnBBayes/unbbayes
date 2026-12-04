package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Tutorial test for "Approximate inference" ({@code docs/tutorials/approximate-inference.md}) and its
 * Portuguese version ({@code docs/pt/inferencia-aproximada.md}), issues #416 and #443.
 * <p>
 * Sampling is random. The GUI has no seed (#551), so the screenshot scenario
 * ({@code tools/docs-screenshots/ApproximateInferenceTutorial.java}) gives every sampler a generator seeded
 * with {@link #SEED}; this test does the same, with the same calls the GUI makes, so the sampled numbers on
 * the page are reproduced <em>exactly</em> (to the two decimals shown). On top of that it checks what the page
 * says about the error of an unseeded run: each sampled number is within the page's tolerance of the exact
 * (junction tree) number. The tolerances, in percentage points, come from 200 runs with seeds 1 to 200: the
 * largest differences seen were 1.63 (logic sampling, 10,000 cases), 1.13 (likelihood weighting, 100,000
 * trials) and 3.11 (Gibbs, 100,000 trials, against P(. | X = yes, E = no)).
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either a sampler changed (then the screenshots
 * change too: run the scenario again and update the tables), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class ApproximateInferencePageTest {

	/** The network the page uses, from the repository folder. */
	static final String NETWORK = "examples/bn/net/asia.net";

	/** The seed of every sampler, the same as in the screenshot scenario. */
	static final long SEED = 417L;

	/** Cases drawn by Sampling &gt; Logic Sampling on the page. */
	static final int CASES = 10000;

	/** Trials of likelihood weighting and Gibbs: the default of the Global Option dialog. */
	static final int TRIALS = 100000;

	/** Largest allowed difference, in percentage points, between a frequency in the cases and the exact value. */
	static final double LOGIC_TOLERANCE = 2.0;

	/** The same for likelihood weighting. */
	static final double LIKELIHOOD_WEIGHTING_TOLERANCE = 1.5;

	/** The same for Gibbs, against the exact values given E = no (where its chain is stuck, see the page). */
	static final double GIBBS_TOLERANCE = 4.0;

	/** How many lines of the samples file the page shows, after the header. */
	static final int SAMPLE_LINES = 3;

	/**
	 * @return each page with the headers of its tables: node, exact, in the cases (logic sampling), likelihood
	 *         weighting, Gibbs, exact given E = no
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/approximate-inference.md", "Node", "Exact", "In the cases", "Likelihood weighting",
				"Gibbs", "Exact given E = no" },
			{ "docs/pt/inferencia-aproximada.md", "Nó", "Exato", "Nos casos", "Ponderação pela verossimilhança",
				"Gibbs", "Exato dado E = no" },
		});
	}

	private final String pagePath;
	private final String node, exact, inTheCases, likelihoodWeighting, gibbs, exactGivenENo;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param node header of the node column
	 * @param exact header of the exact (junction tree) column
	 * @param inTheCases header of the column of frequencies in the sampled cases
	 * @param likelihoodWeighting header of the likelihood weighting column
	 * @param gibbs header of the Gibbs column
	 * @param exactGivenENo header of the column of exact values given X = yes and E = no
	 */
	public ApproximateInferencePageTest(String pagePath, String node, String exact, String inTheCases,
			String likelihoodWeighting, String gibbs, String exactGivenENo) {
		this.pagePath = pagePath;
		this.node = node;
		this.exact = exact;
		this.inTheCases = inTheCases;
		this.likelihoodWeighting = likelihoodWeighting;
		this.gibbs = gibbs;
		this.exactGivenENo = exactGivenENo;
	}

	/** Reads the page. */
	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/**
	 * Section 1: Sampling &gt; Logic Sampling draws {@link #CASES} cases; the page shows the first lines of the
	 * file and, for each node, the exact P(yes) and the share of cases with yes.
	 */
	@Test
	public void logicSampling() throws Exception {
		ProbabilisticNetwork net = load();
		// what MCMainController.startMC does after OK, with the scenario's seed
		MatrixMonteCarloSampling sampler = new MatrixMonteCarloSampling();
		sampler.setRandom(new Random(SEED));
		sampler.start(net, CASES);
		byte[][] cases = sampler.getSampledStatesMatrix();
		List<Node> columns = sampler.getSamplingNodeOrderQueue();
		assertEquals(CASES, cases.length);

		// the first lines of the file, as MonteCarloIO writes them (tab-separated state names)
		List<String> lines = new ArrayList<String>();
		StringBuilder header = new StringBuilder();
		for (Node n : columns) {
			header.append(header.length() == 0 ? "" : " ").append(n.getName());
		}
		lines.add(header.toString());
		for (int row = 0; row < SAMPLE_LINES; row++) {
			StringBuilder line = new StringBuilder();
			for (int column = 0; column < columns.size(); column++) {
				line.append(column == 0 ? "" : " ").append(columns.get(column).getStateAt(cases[row][column]));
			}
			lines.add(line.toString());
		}
		assertPageHasLines(lines);

		// one row per node: exact P(yes), then the share of cases with yes
		JunctionTreeAlgorithm exactAlgorithm = new JunctionTreeAlgorithm(net);
		exactAlgorithm.run();
		TutorialPage.Table table = page.tableWithColumn(inTheCases);
		assertEquals(table + ": one row per node", net.getNodeCount(), table.rows().size());
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(net, row.get(table.column(node)));
			int column = columns.indexOf(n);
			int yes = 0;
			for (byte[] c : cases) {
				yes += c[column] == 0 ? 1 : 0;
			}
			double share = 100.0 * yes / CASES;
			double onPageExact = assertCell(table, row, exact, 100.0 * n.getMarginalAt(0));
			double onPageShare = assertCell(table, row, inTheCases, share);
			assertWithin(table, row, LOGIC_TOLERANCE, onPageExact, onPageShare);
		}
	}

	/**
	 * Section 2: likelihood weighting, chosen in the Global Option dialog, after X = yes. Exact and sampled
	 * P(yes) of every other node.
	 */
	@Test
	public void likelihoodWeighting() throws Exception {
		LikelihoodWeightingInference algorithm = new LikelihoodWeightingInference();
		algorithm.setNTrials(TRIALS);
		LikelihoodWeightingSampling sampler = new LikelihoodWeightingSampling();
		sampler.setRandom(new Random(SEED));
		algorithm.setLikelihoodWeightingSampler(sampler);
		ProbabilisticNetwork sampled = compileAndEnterXRay(algorithm);
		ProbabilisticNetwork exactNet = exact(false);

		TutorialPage.Table table = page.tableWithColumn(likelihoodWeighting);
		assertEquals(table + ": one row per node but X", sampled.getNodeCount() - 1, table.rows().size());
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(node));
			double onPageExact = assertCell(table, row, exact, 100.0 * node(exactNet, name).getMarginalAt(0));
			double onPageSampled = assertCell(table, row, likelihoodWeighting,
					100.0 * node(sampled, name).getMarginalAt(0));
			assertWithin(table, row, LIKELIHOOD_WEIGHTING_TOLERANCE, onPageExact, onPageSampled);
		}
	}

	/**
	 * Section 3: Gibbs, the same way. Its chain cannot leave E = no (E is a deterministic OR of T and L), so it
	 * estimates P(. | X = yes, E = no), not P(. | X = yes): the page shows both exact columns.
	 */
	@Test
	public void gibbs() throws Exception {
		GibbsSampling algorithm = new GibbsSampling();
		algorithm.setSampleSize(TRIALS);
		algorithm.setRandom(new Random(SEED));
		ProbabilisticNetwork sampled = compileAndEnterXRay(algorithm);
		ProbabilisticNetwork exactNet = exact(false);
		ProbabilisticNetwork exactGivenENoNet = exact(true);

		TutorialPage.Table table = page.tableWithColumn(exactGivenENo);
		assertEquals(table + ": one row per node but X", sampled.getNodeCount() - 1, table.rows().size());
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(node));
			assertCell(table, row, exact, 100.0 * node(exactNet, name).getMarginalAt(0));
			double onPageSampled = assertCell(table, row, gibbs, 100.0 * node(sampled, name).getMarginalAt(0));
			double onPageGivenENo = assertCell(table, row, exactGivenENo,
					100.0 * node(exactGivenENoNet, name).getMarginalAt(0));
			assertWithin(table, row, GIBBS_TOLERANCE, onPageGivenENo, onPageSampled);
		}
	}

	/**
	 * Does what the GUI does with a sampling algorithm: Compile ({@code setNetwork}, {@code run}), then
	 * X = yes and Propagate evidence ({@code propagate}).
	 */
	private static ProbabilisticNetwork compileAndEnterXRay(IInferenceAlgorithm algorithm) throws Exception {
		ProbabilisticNetwork net = load();
		algorithm.setNetwork(net);
		algorithm.run();
		ProbabilisticNode xray = (ProbabilisticNode) net.getNode("X");
		xray.addFinding(0); // yes
		algorithm.propagate();
		return net;
	}

	/** The network compiled with the junction tree, given X = yes (and E = no if asked). */
	private static ProbabilisticNetwork exact(boolean givenENo) throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((ProbabilisticNode) net.getNode("X")).addFinding(0); // yes
		if (givenENo) {
			((ProbabilisticNode) net.getNode("E")).addFinding(1); // no
		}
		algorithm.propagate();
		return net;
	}

	private static ProbabilisticNetwork load() throws Exception {
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	/**
	 * Checks that a cell shows a percentage, rounded to two decimals.
	 *
	 * @return the number on the page
	 */
	private static double assertCell(TutorialPage.Table table, List<String> row, String header, double computed) {
		int column = table.column(header);
		assertTrue(table + ": no column " + header, column >= 0);
		double onPage = table.number(row, column);
		assertEquals(table.where() + ", row " + TutorialPage.Table.key(row) + ", column \"" + header
				+ "\" (computed: " + computed + ")", Math.round(computed * 100), Math.round(onPage * 100));
		return onPage;
	}

	/** Checks the page's claim that a sampled number is within the tolerance of its exact reference. */
	private static void assertWithin(TutorialPage.Table table, List<String> row, double tolerance, double exact,
			double sampled) {
		assertTrue(table.where() + ", row " + TutorialPage.Table.key(row) + ": " + sampled + " is more than "
				+ tolerance + " points from " + exact, Math.abs(sampled - exact) <= tolerance);
	}

	/** Checks that the page has these lines one after the other, comparing words (tabs or spaces). */
	private void assertPageHasLines(List<String> expected) {
		List<String> pageLines = new ArrayList<String>();
		for (String line : page.lines()) {
			pageLines.add(line.trim().replaceAll("\\s+", " "));
		}
		assertTrue(pagePath + " must show the first lines of the samples file:\n" + String.join("\n", expected),
				Collections.indexOfSubList(pageLines, expected) >= 0);
	}

	private ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " of " + NETWORK + " (from " + pagePath + ")", n);
		return n;
	}
}
