package unbbayes.util.extension.dto;

import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * Data transfer object for {@link unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel#getClass()}.
 * This is used in plug-ins of {@link unbbayes.util.extension.bn.inference.IInferenceAlgorithm}
 * @author Shou Matsumoto
 */
public interface IInferenceAlgorithmOptionPanelDataTransferObject extends IDataTransferObject {
	
	/**
	 * @return the {@link InferenceAlgorithmOptionPanel#getClass()}.
	 * {@link Class#newInstance()} can then be used to instantiate the option panel.
	 */
	public Class<? extends InferenceAlgorithmOptionPanel> getOptionPanelClass();
}
