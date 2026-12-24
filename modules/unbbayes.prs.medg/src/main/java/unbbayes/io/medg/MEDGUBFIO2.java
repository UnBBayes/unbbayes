/**
 * 
 */
package unbbayes.io.medg;

import java.io.File;

import unbbayes.io.mebn.UbfIO2;

/**
 * @author Shou Matsumoto
 *
 */
public class MEDGUBFIO2 extends UbfIO2 {

	/**
	 * @deprecated
	 */
	public MEDGUBFIO2() {
		super();
		this.setProwlIO(PROWL2DecisionIO.getInstance());
		this.setName("PR-OWL 2 Decision");
	}

	/**
	 * Opens only models that may have decision or utility nodes. A plain PR-OWL 2 model is left to its own reader: otherwise
	 * File &gt; Open asked which reader to use, with one of MEDG's preselected (#3117).
	 */
	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		return super.supports(file, isLoadOnly) && (!isLoadOnly || DecisionNodesInFile.mayBeIn(file));
	}

}
