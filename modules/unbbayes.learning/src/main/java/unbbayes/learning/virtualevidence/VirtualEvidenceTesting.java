package unbbayes.learning.virtualevidence;

import java.io.OutputStream;

import unbbayes.io.IEvidenceIO;

/**
 * This is a common interface for classes implementing the test (as opposed to
 * training) respective to the {@link VirtualEvidenceParameterLearning}.
 * 
 * @author Shou Matsumoto
 *
 */
public interface VirtualEvidenceTesting extends VirtualEvidenceParameterLearning {

	/**
	 * @param output : tells an implementation of this interface to save the result
	 *               of test to this input
	 */
	public void setOutput(OutputStream output);

	/**
	 * @param io : the I/O class to save the results of the test.
	 */
	public void setEvidenceIO(IEvidenceIO io);
}
