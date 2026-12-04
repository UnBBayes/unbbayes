package unbbayes.metaphor.afin;

import java.util.List;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeSelectionModel;

import unbbayes.metaphor.MetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The AFIN (human identification) metaphor's tree: the medical metaphor's {@link MetaphorTree}
 * (issue #382), showing every variable of the network instead of only the description nodes,
 * leaving out variables that are not in the network's hierarchic tree, and letting the user select
 * a variable to read its explanation.
 */
public class AFINMetaphorTree extends MetaphorTree
{
	private static final long serialVersionUID = 1L;

	protected AFINMetaphorTree()
	{	super();
		this.setSelectionModel(new DefaultTreeSelectionModel());
	}

	public AFINMetaphorTree(ProbabilisticNetwork net)
	{	this(net, false);
	}

	public AFINMetaphorTree(ProbabilisticNetwork net, boolean showProbability)
	{	super(net, showProbability);
		this.setSelectionModel(new DefaultTreeSelectionModel());
	}

	/** Every variable of the network. */
	@Override
	protected List<Node> getNodesToShow(ProbabilisticNetwork net) {
		return net.getNodes();
	}

	/** Variables outside the hierarchic tree are not shown. */
	@Override
	protected boolean showsNodesOutsideTheHierarchy() {
		return false;
	}

	/**
	 * @return the variable of the selected tree node, or of its nearest ancestor that shows one (a
	 * selected state gives its variable); null if nothing is selected.
	 */
	@Override
	public Node getLastSelectedPathComponent() {
		DefaultMutableTreeNode selectedNode = null;
		Node returnNode = null;
		try {
			selectedNode = (DefaultMutableTreeNode)super.getLastSelectedPathComponent();
			Object o = this.objectsMap.get(selectedNode);
			while (!(o instanceof Node)) {
				selectedNode = (DefaultMutableTreeNode)selectedNode.getParent();
				if (selectedNode == null) {
					break;
				}
				o = this.objectsMap.get(selectedNode);
			}
			returnNode = (Node)o;
		} catch (Exception e) {
			// nothing
		}
		return returnNode;
	}

	/**
	 * checks if node is within MetaphorTree
	 * @param node
	 * @return
	 */
	public boolean hasNode(Node node) {
		return this.objectsMap.containsValue(node);
	}
}
