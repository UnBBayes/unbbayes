package unbbayes.prs.hybridbn;

import java.awt.Color;
import java.awt.Graphics2D;
import java.io.Serializable;
import java.util.ResourceBundle;

import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.ResourceController;

// FIXME We have to refactor the Node inheritance to separate discrete from continuous and other messy things!
// FIXME GATO no continuous node
/**
 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
 */
public class ContinuousNode extends TreeVariable implements Serializable {
	
	public final static int MEAN_MARGINAL_INDEX = 0;
	public final static int VARIANCE_MARGINAL_INDEX = 1;
    
	//by young2
	private static Color staticColor = Color.GREEN;	
	
	private static final long serialVersionUID = 1L;
	
	private transient CNNormalDistribution cnNormalDistribution;
	
	private ResourceBundle resource = ResourceController.newInstance().getBundle(
			unbbayes.prs.hybridbn.resources.HybridBnResources.class.getName());
	
	// Please, avoid using @Override annotation, since it makes interface extraction (refactor) very difficult,
	// because it supposes a inherited method is declared always inside a class, 
	// and fails if it becomes declared inside an interface.
//	@Override
	public int getType() {
		return Node.CONTINUOUS_NODE_TYPE;
	}
	
	public static Color getStaticColor(){
		return staticColor;
	}
	
	/** The continuous node colour of the desktop (issue #964). */
	@Override
	public int getDefaultColorRGB() {
		return getStaticColor().getRGB();
	}
	
	public ContinuousNode() {
		cnNormalDistribution = new CNNormalDistribution(this);
		this.appendState(resource.getString("meanName"));
		this.appendState(resource.getString("varianceName"));
		
		//by young2
		setColor(staticColor);
	}
	
	public CNNormalDistribution getCnNormalDistribution() {
		return cnNormalDistribution;
	}
	
	@Override
	protected void marginal() {
		// TODO Auto-generated method stub
		
	}
	
	@Override
	public void addParent(Node parent) throws InvalidParentException {
		if (parent.getType() != Node.PROBABILISTIC_NODE_TYPE && parent.getType() != Node.CONTINUOUS_NODE_TYPE) {
			throw new InvalidParentException(resource.getString("continuousNodeInvalidParentException"));
		}
		super.addParent(parent);
		cnNormalDistribution.refreshParents();
	}
	
	@Override
	public void removeParent(Node parent) {
		int before = getParents().size();
		super.removeParent(parent);
		// removing a node asks every other node to drop it, so only a real parent starts the functions again (#4974)
		if (getParents().size() != before) {
			cnNormalDistribution.refreshParents();
		}
	}
	
	@Override
	public void addChild(Node child) throws InvalidParentException {
		if (child.getType() != Node.CONTINUOUS_NODE_TYPE) {
			throw new InvalidParentException(resource.getString("continuousNodeInvalidParentException"));
		}
		super.addChild(child); // the node's own functions depend only on its parents (#4974)
	}
	
	@Override
	public void removeChild(Node child) {
		super.removeChild(child);
	}

	@Override
	public ContinuousNode getClone() {
		ContinuousNode node = new ContinuousNode();
		super.clone(node);
		return node;
	}

}
