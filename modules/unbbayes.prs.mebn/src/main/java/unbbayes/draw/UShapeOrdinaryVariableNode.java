package unbbayes.draw;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.GeneralPath;

import unbbayes.prs.Node;

public class UShapeOrdinaryVariableNode extends UShapeMultiEntityNode   implements INodeHolderShape
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = 2115651887895153483L;
	
	protected GeneralPath parallelogram;
	
	public UShapeOrdinaryVariableNode(UCanvas c, Node pNode, int x, int y, int w, int h)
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

		parallelogram.moveTo((float)((getWidth())/2),	(float)(GAP));
		parallelogram.lineTo((float)(-GAP + getWidth()), 	(float)(GAP + (0.20)*getHeight()));  
		parallelogram.lineTo((float)(-GAP + getWidth()), 	(float)(-GAP + getHeight()));  
		parallelogram.lineTo((float)(GAP ), 				(float)(-GAP + getHeight()));  
		parallelogram.lineTo((float)(GAP ), 				(float)(GAP + (0.20)*getHeight()));
		parallelogram.closePath(); 
	} 
	 
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		Graphics2D g2 = (Graphics2D) g;
		g2.setPaint( new GradientPaint( getWidth()/2, getHeight(),  getBackColor(), 
										getWidth()/2, 0, 			Color.white, false));

		g2.fill(parallelogram);
		
		g2.setPaint(Color.black);
 		g2.draw(parallelogram);
 		
 		g2.setPaint(Color.black);
 		drawText(g);
	    
	}	    
	
	public boolean contain(double x, double y) 
	{
		return parallelogram.contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
	}
}

