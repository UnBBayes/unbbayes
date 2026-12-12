package unbbayes.prs.bn;

import java.util.Collection;
import java.util.HashSet;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.inference.extension.INodeFilterImplementation;
import unbbayes.prs.bn.inference.extension.MaxProductJunctionTree;
import unbbayes.prs.id.JunctionTreeID;

/**
 * This is a special builder that can temporarily store a collection of nodes to
 * be ignored by a {@link MaxProductJunctionTree}. It will copy the content of
 * {@link #getNodesToIgnore()} to
 * {@link MaxProductJunctionTree#setNodesToIgnore(Collection)} when
 * instantiating a {@link MaxProductJunctionTree} at
 * {@link #buildJunctionTree(Graph)}.
 * 
 * @author Shou Matsumoto
 * 
 * @see INodeFilterImplementation
 */
public class MAPJunctionTreeBuilder implements IMapJunctionTreeBuilder {

	private static final long serialVersionUID = 474520760714666309L;

	private transient Collection<INode> nodesToIgnore;

	/**
	 * Default constructor
	 */
	public MAPJunctionTreeBuilder() {
		// nothing to initialize
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.prs.bn.IJunctionTreeBuilder#buildJunctionTree(unbbayes.prs.Graph)
	 */
	@Override
	public IJunctionTree buildJunctionTree(Graph network) throws InstantiationException, IllegalAccessException {
		if (network instanceof SingleEntityNetwork) {
			SingleEntityNetwork singleEntityNetwork = (SingleEntityNetwork) network;
			if (singleEntityNetwork.isID()) {
				// if this is an influence diagram, return its default implementation.
				return new JunctionTreeID();
			}
		}

		// build an empty junction tree that supports max-product propagation
		MaxProductJunctionTree ret = new MaxProductJunctionTree();

		// copy the collection of nodes to be ignored
		ret.setNodesToIgnore(this.getNodesToIgnore());

		return ret;
	}

	@Override
	public synchronized Collection<INode> getNodesToIgnore() {
		if (nodesToIgnore == null) {
			nodesToIgnore = new HashSet<>();
		}
		return nodesToIgnore;
	}

	@Override
	public synchronized void setNodesToIgnore(Collection<INode> nodesToIgnore) {
		this.nodesToIgnore = nodesToIgnore;
	}

}
