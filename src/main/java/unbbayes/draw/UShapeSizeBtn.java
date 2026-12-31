package unbbayes.draw;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Ellipse2D;

public class UShapeSizeBtn extends UShape implements MouseMotionListener, MouseListener, Cloneable
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = 5019421060606694321L;
	
	Ellipse2D ellipse;
	
	public UShapeSizeBtn(UShape s, int x, int y, int cursor) 
	{
		super(s.getCanvas(), null, x, y, GAP, GAP);
        
		setOpaque(false);	
		s.add(this);
		setCursor(cursor); 
		
		InitShape();	
    }    
	  
	public void InitShape() 
	{
		ellipse = new Ellipse2D.Double(0,0,getWidth()-1,getHeight()-1);	
	} 
	
	public void paintComponent(Graphics g) 
	{ 
        Graphics2D g2 = (Graphics2D)g;
  
        if (ellipse == null || getCanvas() != null && getCanvas().isPaintingFile()) {
        	return; // a picture for a file or the printer has no handles
        }
        // Same colour as the selection frame (CanvasPalette accent), with a ring in the
        // canvas colour so a handle stays visible where it overlaps an arc or the frame.
        // It used to be a white-to-blue gradient that clashed with both themes.
        CanvasPalette palette = CanvasPalette.current();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setPaint(palette.accent());
        g2.fill(ellipse);
        g2.setPaint(palette.canvas());
        g2.draw(ellipse);
	}
	   
	public Rectangle getDraggedRect(int x, int y) 
	{
		Rectangle rc = new Rectangle(0,0,0,0);
		 
		if(m_cursor == Cursor.NW_RESIZE_CURSOR)
		{
			rc.x = x; rc.y = y;	rc.width -= x; rc.height -= y;
		}
		else
		if(m_cursor == Cursor.N_RESIZE_CURSOR)
		{
			rc.y = y;	rc.height -= y;
		}		
		else			
		if(m_cursor == Cursor.NE_RESIZE_CURSOR)
		{
			rc.width = x; rc.y = y;	rc.height -= y;
		}	
		else
		if(m_cursor == Cursor.E_RESIZE_CURSOR)
		{
			rc.x = x; rc.width -= x;
		}
		else
		if(m_cursor == Cursor.SW_RESIZE_CURSOR)
		{
			rc.x = x; rc.height = y; rc.width -= x; 
		}
		else
		if(m_cursor == Cursor.S_RESIZE_CURSOR)
		{
			rc.height = y;
		}		
		else
		if(m_cursor == Cursor.W_RESIZE_CURSOR)
		{
			rc.width = x; 
		}	
		else
		if(m_cursor == Cursor.SE_RESIZE_CURSOR)
		{
			rc.width = x; rc.height = y;
		}	   
		
		return rc;
	}
	

	public void mouseDragged(MouseEvent arg0) 
	{
//		Debug.println("UShapeSizeBtn_mouseDragged");
		
		Rectangle rc = getDraggedRect( arg0.getX(), arg0.getY() );
		
		getCanvas().drawResizeRectEnter(rc); 
	}


	public void mouseMoved(MouseEvent arg0) 
	{
		setCursor(new Cursor(getCursorStyle()));
	}


	public void mouseClicked(MouseEvent arg0) {
	
	}


	public void mouseEntered(MouseEvent arg0) {

	}


	public void mouseExited(MouseEvent arg0) {

	}


	public void mousePressed(MouseEvent arg0) {
		// a resize starts: let the canvas note every node's size (undo, #12)
		if (getCanvas() != null) {
			getCanvas().onGestureStarted(this);
		}
	}


	public void mouseReleased(MouseEvent arg0) {
//		Debug.println("mouseReleased");
		setDrawColor(getLineColor());
		repaint();
		
		Rectangle rc = getDraggedRect( arg0.getX(), arg0.getY() );
		
		getCanvas().drawResizeRectReleased(rc); 
		// one undo step for the whole resize (#12)
		getCanvas().onGestureEnded(this);
	}
}

