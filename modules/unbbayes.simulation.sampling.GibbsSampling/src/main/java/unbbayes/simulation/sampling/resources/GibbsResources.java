package unbbayes.simulation.sampling.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the Gibbs sampling plug-in, in English (issue #550). Load them with the plug-in's class loader,
 * see {@code GibbsSampling.resources()}.
 */
public class GibbsResources extends ListResourceBundle {

	/** @return the texts */
	@Override
	protected Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "gibbsUnreliableTitle", "Gibbs sampling" },
		{ "gibbsUnreliable", "Gibbs sampling did not converge: these probabilities may be wrong.\n"
				+ "Largest R-hat: {0} (reliable up to {2}); largest standard error: {1} percentage points "
				+ "(reliable up to {3}).\n"
				+ "Raise the sample size in Global Option, or use the junction tree." },
		{ "gibbsDependentEvidence", "Gibbs sampling can''t count the uncertain evidence on {0}, because it depends on other nodes.\n"
				+ "Use likelihood weighting or the junction tree." },
		{ "chainsLabel", "Chains (1: no checks, can be wrong if a table has zeros):" },
	};
}
