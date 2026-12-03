package unbbayes.draw;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

import unbbayes.prs.Node;
  

public class UShapeResidentNode extends UShapeMultiEntityNode   implements INodeHolderShape
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = -3577145414171234382L;
	
	private RoundRectangle2D roundRect;
	
	public UShapeResidentNode(UCanvas c, Node pNode, int x, int y, int w, int h)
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
		setRoundRect(new RoundRectangle2D.Double(GAP ,GAP,getWidth()-GAP*2-1,getHeight()-GAP*2-1, getHeight()/2,getHeight()/2 ));
	} 
	 
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		Graphics2D g2 = (Graphics2D) g;
	 
		g2.setPaint( new GradientPaint( getWidth()/2, getHeight(),  getBackColor(), 
										getWidth()/2, 0, 			Color.white, false));
		
	   
		g2.fill(getRoundRect());
	 	g2.setPaint(Color.black);
 		g2.draw(getRoundRect());
 		
 		g2.setPaint(Color.black);
 		drawText(g);
	    
	}	    
	
	public boolean contain(double x, double y) 
	{
		return getRoundRect().contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
	}

	/**
	 * @param roundRect the roundRect to set
	 */
	public void setRoundRect(RoundRectangle2D roundRect) {
		this.roundRect = roundRect;
	}

	/**
	 * @return the roundRect
	 */
	public RoundRectangle2D getRoundRect() {
		return roundRect;
	}
}

