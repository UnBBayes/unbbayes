package unbbayes.draw;

import java.awt.Font;
import java.awt.Graphics;
import java.awt.geom.GeneralPath;

import unbbayes.prs.Node;

public class UShapeUtilityNode extends UShape   implements INodeHolderShape
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = 6554173137402074445L;
	
	protected GeneralPath parallelogram; 
	
	public UShapeUtilityNode(UCanvas c, Node pNode, int x, int y, int w, int h)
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
		parallelogram = new GeneralPath();
		parallelogram.moveTo((float)((getWidth())/2),		(float)(GAP));
		parallelogram.lineTo((float)(-GAP + getWidth()), 	(float)(getHeight()/2));  
		parallelogram.lineTo((float)((getWidth())/2 ), 		(float)(getHeight()-GAP));  
		parallelogram.lineTo((float)(GAP ), 				(float)(getHeight()/2));
		parallelogram.closePath(); 
	}
	 
	/**
	 * Paints a diamond, the classic utility-node shape, in the modern card style (see
	 * {@link NodeStyle} and {@link UShape#paintNodeCard}). The diamond has the same corners
	 * as {@link #parallelogram} (to within a pixel), so hit-testing is unchanged.
	 */
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		paintNodeCard(g, NodeStyle.Kind.UTILITY);
	}	    
	
	public boolean contain(double x, double y) 
	{
		return parallelogram.contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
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

