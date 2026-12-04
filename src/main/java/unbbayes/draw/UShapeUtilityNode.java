package unbbayes.draw;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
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
	 
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		Graphics2D g2 = (Graphics2D) g;
		 
		g2.setPaint( new GradientPaint( getWidth()/2, getHeight(),  getPaintBackColor(), 
				getWidth()/2, 0, getPaintFillTop(), false));
 
		g2.fill(parallelogram);
		g2.setColor(getLineColor());
 		g2.draw(parallelogram);
 		drawText(g);
		 
	}	    
	
	public boolean contain(double x, double y) 
	{
		return parallelogram.contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
	}
}

