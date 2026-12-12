package unbbayes.io.mebn.prowl2.owlapi.renamer;

import java.util.List;

import org.semanticweb.owlapi.model.IRI;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.util.Debug;

/**
 * Abstract class containing methods to help implementing
 * general cases of {@link ISSBNNodeCommand}.
 * @author cardialfly
 */
public abstract class AbstractSSBNNodeRenamer implements ISSBNNodeCommand {
	
	private ResidentNode residentNode;
	private MultiEntityBayesianNetwork mebn;
	private SSBN ssbn;
	private String objectEntityNameToExpect = "IPs";

	@Override
	public void init(MultiEntityBayesianNetwork mebn, SSBN ssbn) {
		this.mebn = mebn;
		this.ssbn = ssbn;
		residentNode = mebn.getDomainResidentNode("hasFeature");
	}

	public boolean isCompatible(SSBNNode ssbnNode) {
		if (getMebn() == null) {
			throw new NullPointerException(
					getClass().getName() + " must be initialized with some instance of MEBN");
		}
		if (getResidentNode() == null) {
			Debug.println(getClass(), "No resident node provided. This renamer will be ignored.");
			return false;
		}

		if (!ssbnNode.getResident().equals(getResidentNode())) {
			return false;
		}

		List<OVInstance> arguments = ssbnNode.getArgumentsAsList();

		if (arguments.size() != 1) {
			return false;
		}

		try {
			String arg1Name = arguments.get(0).getEntity().getInstanceName();
			ObjectEntityInstance instance = getMebn().getObjectEntityContainer()
					.getObjectEntityByName(getObjectEntityNameToExpect()).getInstanceByName(arg1Name);
			return instance != null;
		} catch (Exception e) {
			Debug.println(getClass(), "Could not access associated entities.", e);
		}
		return false;
	}

	public void wrapSSBNNode(String iriString, SSBNNode node, SSBN ssbn, MultiEntityBayesianNetwork mebn) {

		if (ssbn == null) {
			Debug.println(getClass(), "SSBN not provided to " + getClass().getName());
			return;
		}

		if (mebn == null) {
			Debug.println(getClass(), "MEBN not provided to " + getClass().getName());
			return;
		}

		// replace with wrapper
		int indexToReplace = ssbn.getSsbnNodeList().indexOf(node);
		if (indexToReplace < 0) {
			Debug.println(getClass(), "SSBN node " + node + " was not found in SSBN.");
			return;
		}

		// associated with IRI of desired OWL property
		IRI iri = IRI.create(iriString);

		IRIAwareMultiEntityBayesianNetwork.addIRIToMEBN(mebn, node, iri);

	}

	/**
	 * @return the residentNode
	 */
	public ResidentNode getResidentNode() {
		return this.residentNode;
	}

	/**
	 * @param residentNode the hasFeatureResidentNode to set
	 */
	public void setResidentNode(ResidentNode residentNode) {
		this.residentNode = residentNode;
	}

	/**
	 * @return the mebn
	 */
	public MultiEntityBayesianNetwork getMebn() {
		return this.mebn;
	}

	/**
	 * @param mebn the mebn to set
	 */
	public void setMebn(MultiEntityBayesianNetwork mebn) {
		this.mebn = mebn;
	}

	/**
	 * @return the ssbn
	 */
	public SSBN getSsbn() {
		return this.ssbn;
	}

	/**
	 * @param ssbn the ssbn to set
	 */
	public void setSsbn(SSBN ssbn) {
		this.ssbn = ssbn;
	}

	/**
	 * @return the objectEntityNameToExpect
	 */
	public String getObjectEntityNameToExpect() {
		return objectEntityNameToExpect;
	}

	/**
	 * @param objectEntityNameToExpect the objectEntityNameToExpect to set
	 */
	public void setObjectEntityNameToExpect(String objectEntityNameToExpect) {
		this.objectEntityNameToExpect = objectEntityNameToExpect;
	}

}


