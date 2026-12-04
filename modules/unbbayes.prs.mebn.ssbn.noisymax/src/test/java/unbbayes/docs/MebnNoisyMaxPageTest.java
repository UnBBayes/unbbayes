package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithm;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Tutorial test for the Noisy-MAX section of "A first MEBN model and query" ({@code docs/tutorials/mebn.md})
 * and of its Portuguese version ({@code docs/pt/mebn.md}), issues #420 and #443. The pages' marker names
 * {@code MebnPageTest} (in the MEBN module); this test lives here because it needs the Noisy-MAX plug-in.
 * <p>
 * It opens {@code or.ubf} and queries OR(a) twice, with the two SSBN algorithms of MEBN Options the page uses:
 * "Default Algorithm" (Laskey's) and "NoisyMaxSSBN". For each, the page's table gives the number of nodes of
 * the SSBN and P(OR__a = Yes), checked to two decimals of a percentage.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Fix the code, or update the page and its
 * screenshots if the new result is right.
 */
@RunWith(Parameterized.class)
public class MebnNoisyMaxPageTest {

	/** The MTheory of the section, from the repository folder. */
	static final String MTHEORY = "modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf";

	/** @return each page with the headers of its table: algorithm, number of nodes, probability */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/mebn.md", "Algorithm", "Nodes in the SSBN", "P(OR__a = Yes)" },
			{ "docs/pt/mebn.md", "Algoritmo", "Nós da SSBN", "P(OR__a = Yes)" },
		});
	}

	private final String pagePath, algorithm, nodes, probability;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param algorithm header of the algorithm column
	 * @param nodes header of the column with the number of nodes
	 * @param probability header of the probability column
	 */
	public MebnNoisyMaxPageTest(String pagePath, String algorithm, String nodes, String probability) {
		this.pagePath = pagePath;
		this.algorithm = algorithm;
		this.nodes = nodes;
		this.probability = probability;
	}

	/** One row per algorithm the section uses: the SSBN's size and P(OR__a = Yes). */
	@Test
	public void bothAlgorithmsGiveTheTableValues() throws Exception {
		TutorialPage page = TutorialPage.read(pagePath);
		TutorialPage.Table table = page.tableWithColumn(nodes);
		assertEquals(table + ": one row per algorithm", 2, table.rows().size());
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(algorithm));
			Network ssbn = query(generator(name));
			assertEquals(table.where() + ", " + name + ": nodes in the SSBN", (long) table.number(row,
					table.column(nodes)), ssbn.getNodeCount());
			ProbabilisticNode or = (ProbabilisticNode) ssbn.getNode("OR__a");
			assertNotNull(name + ": OR__a in the SSBN " + ssbn.getNodes(), or);
			double computed = or.getMarginalAt(or.getStateIndex("Yes"));
			assertEquals(table.where() + ", " + name + ": P(OR__a = Yes) (computed: " + computed + ")",
					Math.round(table.number(row, table.column(probability)) * 100), Math.round(computed * 10000));
		}
	}

	/** @return the SSBN algorithm the MEBN Options dialog lists under that name */
	private static LaskeySSBNGenerator generator(String name) {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator;
		if ("Default Algorithm".equals(name)) {
			generator = new LaskeySSBNGenerator(parameters);
		} else if ("NoisyMaxSSBN".equals(name)) {
			generator = new NoisyMaxSSBNAlgorithm(parameters);
		} else {
			throw new AssertionError("Unknown algorithm on the page: " + name);
		}
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}

	/** Opens {@code or.ubf} afresh and queries OR(a) with the given algorithm. */
	private static Network query(LaskeySSBNGenerator generator) throws Exception {
		Debug.setDebug(false);
		File file = TutorialPage.projectFile(MTHEORY);
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		// the SSBN algorithm prints a long trace on standard output; keep the build log readable
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		SSBN ssbn;
		try {
			ssbn = service.executeQuery(mtheory, kb, generator,
					Collections.singletonList(service.createQuery(mtheory, "OR", "a")));
		} finally {
			System.setOut(out);
		}
		assertNotNull("SSBN of OR(a)", ssbn);
		return ssbn.getNetwork();
	}
}
