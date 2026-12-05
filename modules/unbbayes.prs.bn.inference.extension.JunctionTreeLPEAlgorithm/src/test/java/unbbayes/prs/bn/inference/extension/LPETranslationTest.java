package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;


/**
 * The algorithm names, descriptions and status text of this plug-in come from the EN and PT bundles (issue #534).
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

	@Test
	public void namesAreTranslated() {
		Locale.setDefault(new Locale("pt"));
		assertEquals("Máximo a Posteriori", new JunctionTreeMAPAlgorithm().getName());
		assertEquals("Explicação Mais Provável com Árvore de Junção",
				new JunctionTreeMAPAlgorithm().getDescription());
		assertEquals("Árvore de Junção - Menos PE", new JunctionTreeLPEAlgorithm().getName());
		assertEquals("Explicação de arco por fator de Bayes (X)", LPEResources.get("bayesFactorArcExplanationName", "X"));
		assertEquals("Selecione os nós a considerar:", LPEResources.get("mapSelectNodes"));
		assertEquals("Explicação menos provável", LPEResources.get("lpeLabel"));
	}

	@Test
	public void englishIsKept() {
		Locale.setDefault(Locale.ENGLISH);
		assertEquals("Maximum a Posteriori", new JunctionTreeMAPAlgorithm().getName());
		assertEquals("Junction Tree Least PE", new JunctionTreeLPEAlgorithm().getName());
		assertEquals("LPE", LPEResources.get("lpeLabel"));
	}
}
