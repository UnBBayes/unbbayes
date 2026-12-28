package unbbayes.gui.option.extension;

import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;

public class IncrementalJunctionTreeOptionPanel extends JunctionTreeOptionPanel {

	private static final long serialVersionUID = 3100668742564046903L;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public IncrementalJunctionTreeOptionPanel() {
		super();
		IncrementalJunctionTreeAlgorithm algorithmToSet = new IncrementalJunctionTreeAlgorithm();
		algorithmToSet.setToCreateVirtualNode(true); // or the window loses likelihood evidence without a word (#3851)
		algorithmToSet.setOptionPanel(this);
		this.setInferenceAlgorithm(algorithmToSet);
		this.setName("IncrementalJunctionTreeCompilation");
	}

	/**
	 * No components shall be added
	 */
	@Override
	protected void initComponents() {
		// TODO Auto-generated method stub
	}

	/**
	 * No components shall be added
	 */
	@Override
	protected void initListeners() {
		// TODO Auto-generated method stub
	}

	/**
	 * Nothing to commit because there is no component
	 */
	@Override
	public void commitChanges() {
		// TODO Auto-generated method stub
	}

}