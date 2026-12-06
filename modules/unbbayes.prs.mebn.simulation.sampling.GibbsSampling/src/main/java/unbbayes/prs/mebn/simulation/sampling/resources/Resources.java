package unbbayes.prs.mebn.simulation.sampling.resources;

import java.util.ListResourceBundle;

/** English texts of the MEBN Gibbs sampling plug-in (issue #556). */
public class Resources extends ListResourceBundle {

	/** @return the key and text pairs */
	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "gibbsUnreliable", "Gibbs sampling did not converge: these probabilities may be wrong.\n"
				+ "Use the Default Algorithm (MEBN Options > SSBN Algorithm) for exact probabilities." },
		{ "gibbsUnreliableDetails", "Chains: {0}; largest R-hat: {1} (reliable up to 1.05); largest standard error: {2} percentage points (reliable up to 2)." },
	};
}
