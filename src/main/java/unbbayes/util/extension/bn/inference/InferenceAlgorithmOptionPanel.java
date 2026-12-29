/**
 * 
 */
package unbbayes.util.extension.bn.inference;

import javax.swing.JPanel;

import unbbayes.controller.INetworkMediator;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;

/**
 * JPanel containing some forms that a user 
 * can fill up. By extending this panel, we can initialize some 
 * attributes for inference algorithm.
 * This panel is usually implemented
 * in a way that any change on the fields reflects 
 * directly the attributes of the algorithm.
 * 
 * @author Shou Matsumoto
 *
 */
public abstract class InferenceAlgorithmOptionPanel extends JPanel {
	
	private static final long serialVersionUID = 1377907003286358357L;
	
	private INetworkMediator mediator;

	/**
	 * Default constructor for plugin support
	 */
	public InferenceAlgorithmOptionPanel() {
		super();
	}

	/**
	 * Obtains the algorithm to run.
	 * @return
	 */
	public abstract IInferenceAlgorithm getInferenceAlgorithm();
	
	/**
	 * Commit the changes of the parameters given by the user.
	 */
	public abstract void commitChanges();
	
	/**
	 * Revert the changes of the parameters given by the user.
	 */
	public abstract void revertChanges();
	
	/**
	 * Obtains the main controller (mediator) of BN module.
	 * @return the mediator (main controller)
	 */
	public INetworkMediator getMediator() {
		return this.mediator;
	}
	
	/**
	 * The main controller (mediator) of BN module.
	 * <br/>
	 * If the algorithm of this panel is a {@link unbbayes.prs.bn.JunctionTreeAlgorithm},
	 * this also registers {@link JunctionTreeAlgorithmGUIListener} in it, which performs the
	 * GUI updates (compilation pane, status label) that used to be hard-coded in the algorithm (issue #40).
	 * @param mediator 
	 */
	public void setMediator(INetworkMediator mediator){
		this.mediator = mediator;
		// also update mediator in algorithm
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		if (algorithm != null
				&& algorithm.getMediator() != mediator) {
			algorithm.setMediator(mediator);
		}
		if (mediator != null) {
			// the algorithm is now attached to a GUI: let the GUI listener update the window.
			// This does nothing if the algorithm is not supported or the listener is already registered.
			JunctionTreeAlgorithmGUIListener.install(algorithm, this::getMediator);
		}
	}
	
}
