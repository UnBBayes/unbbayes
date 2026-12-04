package unbbayes.io.mebn.prowl2.owlapi.renamer;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * Common interface for commands which can be used, for instance, to rename
 * nodes in SSBN
 * 
 * @author cardialfly
 * 
 * @see ISSBNNodeChainOfResponsibility
 */
public interface ISSBNNodeCommand {

	/**
	 * This is invoked before other methods in order to initialize common attributes
	 * in this command.
	 * 
	 * @param mebn : the MEBN object to consider
	 * @param ssbn : the ssbn object to consider
	 */
	void init(MultiEntityBayesianNetwork mebn, SSBN ssbn);

	/**
	 * @param node : node to check for compatibility.
	 * @return true if this command can be used to change something in this node
	 *         (e.g., to change its name). False otherwise. This will be used in
	 *         chain of responsibility in order to pass the control to next command.
	 */
	boolean isCompatible(SSBNNode node);

	/**
	 * Actually performs the operation.
	 * 
	 * @param node : node in which {@link #isCompatible(SSBNNode)} is true.
	 */
	void run(SSBNNode node);

}
