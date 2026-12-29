package unbbayes.controller.mebn;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.CycleFoundException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.util.mebn.extension.manager.MEBNPluginNodeManager;

/**
 * What {@link unbbayes.gui.mebn.MEBNGraphPane} asks for when the user edits an MFrag on it (#2959). The canvas knows
 * neither the window nor {@link MEBNController}, which is the classic editor's implementation.
 * <p>
 * The methods keep the names they have in {@link IMEBNMediator}, whose Javadoc says more about each.
 */
public interface MFragCommands {

	/** @return the MFrag being edited, or null if there is none */
	MFrag getCurrentMFrag();

	/** Adds a new MFrag, which becomes the current one. */
	void insertDomainMFrag();

	/** @return a new context node, already in the current MFrag */
	Node insertContextNode(double x, double y) throws MFragDoesNotExistException;

	/** @return a new resident node, already in the current MFrag */
	Node insertResidentNode(double x, double y) throws MFragDoesNotExistException;

	/** @return a new input node, already in the current MFrag */
	Node insertInputNode(double x, double y) throws MFragDoesNotExistException;

	/** @return a new ordinary variable, already in the current MFrag */
	OrdinaryVariable insertOrdinaryVariable(double x, double y) throws MFragDoesNotExistException;

	/** Says which resident node an input node is an instance of. */
	void setInputInstanceOf(InputNode input, ResidentNode resident)
			throws CycleFoundException, OVDontIsOfTypeExpected, ArgumentNodeAlreadySetException;

	/** Brings a node's label up to date after its arguments changed. */
	void updateArgumentsOfObject(Object node);

	/** @return the node types plug-ins add */
	MEBNPluginNodeManager getPluginNodeManager();
}
