/**
 * 
 */
package unbbayes.io.medg;

import java.io.File;

import unbbayes.io.mebn.UbfIO;

/**
 * @author Shou Matsumoto
 *
 */
public class MEDGUBFIO extends UbfIO {

	/**
	 * @deprecated
	 */
	public MEDGUBFIO() {
		super();
		this.setProwlIO(PROWLDecisionIO.getInstance());
		this.setName("PR-OWL Decision");
	}
	
	/** This method was added in order to make sure {@link MEDGUBFIO#getInstance()} returns this class instead of {@link UbfIO} */
	public static UbfIO getInstance() {
		return new MEDGUBFIO();
	}

	/**
	 * Takes the versions that {@link UbfIO} takes, up to 0.04. It has to say so: UbfIO applies its version rule only to
	 * readers that declare one, and without it this reader claimed PR-OWL 2 files, which it can't read (#3117).
	 */
	@Override
	protected boolean claimsUbfVersion(double declared) {
		return super.claimsUbfVersion(declared);
	}

	/**
	 * Opens only models that may have decision or utility nodes. A plain MEBN model is left to its own reader: otherwise
	 * File &gt; Open asked which reader to use, with one of MEDG's preselected (#3117).
	 */
	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		return super.supports(file, isLoadOnly) && (!isLoadOnly || DecisionNodesInFile.mayBeIn(file));
	}

}
