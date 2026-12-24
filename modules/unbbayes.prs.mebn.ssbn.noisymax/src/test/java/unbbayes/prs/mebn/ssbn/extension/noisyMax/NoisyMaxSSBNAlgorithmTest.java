package unbbayes.prs.mebn.ssbn.extension.noisyMax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.util.extension.bn.inference.ICIFactorizationJunctionTreeAlgorithm;

/**
 * {@link NoisyMaxSSBNAlgorithm#setDefaultAlgorithm(unbbayes.util.extension.bn.inference.IInferenceAlgorithm)}
 * accepts any inference algorithm (issue #351).
 */
public class NoisyMaxSSBNAlgorithmTest {

	@Test
	public void acceptsAPlainJunctionTreeAlgorithm() {
		NoisyMaxSSBNAlgorithm generator = new NoisyMaxSSBNAlgorithm(new LaskeyAlgorithmParameters());
		JunctionTreeAlgorithm plain = new JunctionTreeAlgorithm();
		generator.setDefaultAlgorithm(plain);
		assertSame(plain, generator.getDefaultAlgorithm());
		// the error margin only applies to the ICI algorithm: no exception for a plain one
		generator.setProbErrorMargin(0.01f);
		assertSame(plain, generator.getDefaultAlgorithm());
	}

	@Test
	public void defaultsToTheIciAlgorithmWithTheErrorMargin() {
		NoisyMaxSSBNAlgorithm generator = new NoisyMaxSSBNAlgorithm(new LaskeyAlgorithmParameters());
		generator.setProbErrorMargin(0.02f);
		assertTrue(generator.getDefaultAlgorithm() instanceof ICIFactorizationJunctionTreeAlgorithm);
		ICIFactorizationJunctionTreeAlgorithm ici = (ICIFactorizationJunctionTreeAlgorithm) generator.getDefaultAlgorithm();
		assertEquals(0.02f, ici.getProbErrorMargin(), 0f);
		generator.setProbErrorMargin(0.03f);
		assertEquals(0.03f, ici.getProbErrorMargin(), 0f);
	}

	/** It extends the default algorithm, but its own steps never look at the stop signal (#2960). */
	@Test
	public void doesNotClaimThatAQueryCanBeStopped() {
		assertFalse(new NoisyMaxSSBNAlgorithm(new LaskeyAlgorithmParameters()).isCancellable());
	}
}
