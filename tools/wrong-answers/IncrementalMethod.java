import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;

/** The plug-in <i>Incremental junction tree</i>, with the settings of the window. Its approximate mode isn't tried here. */
final class IncrementalMethod extends JunctionTreeMethod {

	private final boolean isReused;

	/** @param isReused also reuse the tree of a small network; without it, only networks of more than 100 nodes do */
	IncrementalMethod(boolean isReused) {
		super(isReused ? "incremental-junction-tree-reused" : "incremental-junction-tree");
		this.isReused = isReused;
	}

	@Override
	protected void compile() throws Exception {
		algorithm = create();
		algorithm.run();
	}

	private JunctionTreeAlgorithm create() {
		IncrementalJunctionTreeAlgorithm ret = new IncrementalJunctionTreeAlgorithm();
		ret.setToCreateVirtualNode(true);
		if (isReused) {
			ret.setDynamicJunctionTreeNetSizeThreshold(0);
		}
		ret.setNetwork(network);
		return ret;
	}

	@Override
	protected void compileAgain() throws Exception {
		network.resetEvidences();
		network.setFirstInitialization(true);
		algorithm.setNetwork(network);
		algorithm.run();
	}
}
