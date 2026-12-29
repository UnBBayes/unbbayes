package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TreeSet;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.option.extension.AutomaticAbsortionJunctionTreeOptionPanel;
import unbbayes.prs.bn.UniformMarkovNetJunctionTreeAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.resources.LPEResources;
import unbbayes.prs.bn.inference.extension.resources.LPEResources_pt;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;

/**
 * The algorithm names, descriptions and status text of this plug-in come from its own EN and PT bundles
 * (issue #534). Every text a user can see is asserted in both languages, so a mistyped key fails the build and
 * not the user's Global Options dialog.
 */
public class LPETranslationTest {

	private Locale original;

	@Before
	public void setUp() {
		original = Locale.getDefault();
	}

	@After
	public void tearDown() {
		Locale.setDefault(original);
	}

	/** Both bundles hold the same keys, so no key falls back to English or is missing in PT. */
	@Test
	public void bothBundlesHaveTheSameKeys() {
		assertEquals(new TreeSet<String>(new LPEResources().keySet()), new TreeSet<String>(new LPEResources_pt().keySet()));
	}

	@Test
	public void everyTextIsTranslated() {
		Locale.setDefault(new Locale("pt"));
		assertEquals("M\u00e1ximo a Posteriori", new JunctionTreeMAPAlgorithm().getName());
		assertEquals("Explica\u00e7\u00e3o Mais Prov\u00e1vel com \u00c1rvore de Jun\u00e7\u00e3o",
				new JunctionTreeMAPAlgorithm().getDescription());
		assertEquals("\u00c1rvore de Jun\u00e7\u00e3o - LPE", new JunctionTreeLPEAlgorithm().getName());
		assertEquals("Explica\u00e7\u00e3o Menos Prov\u00e1vel com \u00c1rvore de Jun\u00e7\u00e3o",
				new JunctionTreeLPEAlgorithm().getDescription());
		assertEquals("\u00c1rvore de Jun\u00e7\u00e3o - LPE, Compl", new JunctionTreeLPEComplementAlgorithm().getName());
		assertEquals("Explica\u00e7\u00e3o Menos Prov\u00e1vel com \u00c1rvore de Jun\u00e7\u00e3o usando a MPE com valor complementar",
				new JunctionTreeLPEComplementAlgorithm().getDescription());
		assertEquals("Explica\u00e7\u00e3o de arco por fator de Bayes (\u00c1rvore de Jun\u00e7\u00e3o - LPE)",
				new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeLPEAlgorithm()).getName());
		assertEquals("Explica\u00e7\u00e3o de arco baseada em entropia (" + new CPTMutualInformationAlgorithm().getName() + ")",
				new MutualInfoEdgeStrengthAlgorithm(new CPTMutualInformationAlgorithm()).getName());
		assertEquals("Selecione os n\u00f3s a considerar:", LPEText.get("mapSelectNodes"));
		assertEquals("Ignorar a evid\u00eancia nos n\u00f3s n\u00e3o selecionados.", LPEText.get("mapIgnoreEvidence"));
		assertEquals("LPE", LPEText.get("lpeLabel"));
		// #2330: the two algorithm names Global Options showed in English
		assertEquals("\u00c1rvore de Jun\u00e7\u00e3o com absor\u00e7\u00e3o",
				new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm().getName());
		assertEquals("Ao propagar, a evid\u00eancia passa a fazer parte da rede: uma evid\u00eancia posterior pode afastar um n\u00f3 das novas probabilidades informadas antes.",
				new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm().getDescription());
		assertEquals("O UnBBayes n\u00e3o consegue absorver esta evid\u00eancia: a tabela de X ficaria grande demais, com 21 pais. Nada foi alterado. Escolha o algoritmo \u00c1rvore de Jun\u00e7\u00e3o, que n\u00e3o altera as tabelas.",
				LPEText.get("absorptionTableTooLarge", "X", 21));
		assertEquals("Rede de Markov (alfa)", new UniformMarkovNetJunctionTreeAlgorithm().getName());
	}

	@Test
	public void englishIsKept() {
		Locale.setDefault(Locale.ENGLISH);
		assertEquals("Maximum a Posteriori", new JunctionTreeMAPAlgorithm().getName());
		assertEquals("Most Probable Explanation with Junction Tree", new JunctionTreeMAPAlgorithm().getDescription());
		assertEquals("Junction Tree Least PE", new JunctionTreeLPEAlgorithm().getName());
		assertEquals("Least Probable Explanation with Junction Tree", new JunctionTreeLPEAlgorithm().getDescription());
		assertEquals("Junction Tree Least PE, Compl", new JunctionTreeLPEComplementAlgorithm().getName());
		assertEquals("Least Probable Explanation with Junction Tree using MPE with complementar value",
				new JunctionTreeLPEComplementAlgorithm().getDescription());
		assertEquals("Bayes factor arc explanation (Junction Tree Least PE)",
				new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeLPEAlgorithm()).getName());
		assertEquals("Entropy-based arc explanation (" + new CPTMutualInformationAlgorithm().getName() + ")",
				new MutualInfoEdgeStrengthAlgorithm(new CPTMutualInformationAlgorithm()).getName());
		assertEquals("Select the nodes to consider:", LPEText.get("mapSelectNodes"));
		assertEquals("Ignore evidence in unselected nodes.", LPEText.get("mapIgnoreEvidence"));
		assertEquals("LPE", LPEText.get("lpeLabel"));
		// #2330: English unchanged, spelling included (core's GlobalOptionsDialogTest quotes it)
		assertEquals("Junction tree with absortion",
				new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm().getName());
		assertEquals("Evidence becomes part of the network when you propagate: a later finding can move a node away from new probabilities entered before.",
				new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm().getDescription());
		assertEquals("UnBBayes can't absorb this evidence: the table of X would get too large, with 21 parents. Nothing was changed. Choose the algorithm Junction Tree, which leaves the tables as they are.",
				LPEText.get("absorptionTableTooLarge", "X", 21));
		assertEquals("Markov Net (alpha)", new UniformMarkovNetJunctionTreeAlgorithm().getName());
	}
}
