package unbbayes.io.mebn.prowl2.owlapi.renamer;

import unbbayes.prs.mebn.ssbn.SSBN;

/**
 * Common interface for drivers of {@link ISSBNNodeCommand}. Classes
 * implementing this interface shall support chain of responsibility design
 * pattern.
 * 
 * @author cardialfly
 */
public interface ISSBNNodeChainOfResponsibility {

	/**
	 * Inserts a new command to {@link #getChain()}
	 * 
	 * @param cmd : command to add
	 * @return true if chain was changed. False otherwise.
	 */
	public boolean add(ISSBNNodeCommand cmd);

	/**
	 * Delete a command to {@link #getChain()}
	 * 
	 * @param cmd : command to delete
	 * @return true if chain was changed. False otherwise.
	 */
	public boolean remove(ISSBNNodeCommand cmd);

	/**
	 * Deletes all elements from {@link #getChain()}
	 */
	public void clear();

	/**
	 * @param ssbn : ssbn containing nodes which will be changed with
	 *             {@link ISSBNNodeCommand}.
	 */
	public void runChainOfResponsibility(SSBN ssbn);

}
