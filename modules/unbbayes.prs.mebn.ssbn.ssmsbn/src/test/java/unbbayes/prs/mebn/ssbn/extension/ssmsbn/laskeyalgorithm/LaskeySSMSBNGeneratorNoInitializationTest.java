package unbbayes.prs.mebn.ssbn.extension.ssmsbn.laskeyalgorithm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.ArrayList;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * With initialization off there is no SSBN to build on: generateSSBN says so instead of
 * failing with a NullPointerException (#341).
 */
public class LaskeySSMSBNGeneratorNoInitializationTest {

	@Test
	public void initializationOffIsAClearError() throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "false");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		try {
			new LaskeySSMSBNGenerator(parameters).generateSSBN(new ArrayList<Query>(), null);
			fail("generateSSBN returned without initialization");
		} catch (IllegalArgumentException expected) {
			assertEquals(LaskeySSBNGenerator.NO_INITIALIZATION_MESSAGE, expected.getMessage());
		}
	}
}
