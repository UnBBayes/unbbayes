package unbbayes.draw;

import java.awt.Font;
import java.awt.Graphics;
import java.awt.geom.Rectangle2D;

import unbbayes.prs.Node;

public class UShapeDecisionNode extends UShape   implements INodeHolderShape
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = 318257963893185847L;
	
	protected Rectangle2D rect; 
	
	public UShapeDecisionNode(UCanvas c, Node pNode, int x, int y, int w, int h)
	{
		super(c, pNode, x, y, w, h);  
		 		
		InitShape();
    }    
	 
	public void update() 
	{  		 
		//by young4
		super.update();
		
		//by young3
		updateNodeInformation();	
		InitShape();
		repaint();
	}
	
	public void InitShape() 
	{
		 rect = new Rectangle2D.Double(GAP ,GAP,getWidth()-GAP*2-1,getHeight()-GAP*2-1 );
	}
	
	/**
	 * Paints a rectangle with small corners, the classic decision-node shape in the modern
	 * card style (see {@link NodeStyle} and {@link UShape#paintNodeCard}).
	 */
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		paintNodeCard(g, NodeStyle.Kind.DECISION);
	}	    
	
	/** Hit-testing (and where arcs meet the node) follows the painted outline. */
	public boolean contain(double x, double y) 
	{
		return NodeStyle.outline(NodeStyle.Kind.DECISION, rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight())
				.contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
	}

	/** Labels use the modern UI font. */
	@Override
	protected Font getLabelFont() {
		return NodeStyle.labelFont();
	}

	/** Selection is drawn by {@link UShape#paintNodeCard} (accent border and halo). */
	@Override
	protected void paintSelectionFrame(Graphics g) {
	}
}

