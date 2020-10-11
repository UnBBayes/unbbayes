package unbbayes.prs.bn;

import unbbayes.prs.Graph;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Common interface for inference algorithms that translate network formats
 * 
 * @author cardialfly
 *
 */
public interface INetworkTranslationAlgorithm extends IInferenceAlgorithm {

	/**
	 * @return the compiled translated format. Note: some implementations may
	 *         return a illustrative representation (for visualization) which is
	 *         not actually used internally.
	 */
	Graph getTranslatedFormat();

}
