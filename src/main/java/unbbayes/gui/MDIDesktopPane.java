package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.beans.PropertyVetoException;

import javax.swing.DefaultDesktopManager;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JLayeredPane;
import javax.swing.JScrollPane;
import javax.swing.JViewport;

/**
 * An extension of JDesktopPane that supports often used MDI functionality. This
 * class also handles setting scroll bars for when windows move too far to the left or
 * bottom, providing the MDIDesktopPane is in a ScrollPane.
 */
public class MDIDesktopPane extends JDesktopPane {
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
    private static int FRAME_OFFSET=20;
    private MDIDesktopManager manager;

    /** Shown in the middle while no window is open (#2905); null for none. */
    private JComponent startArea;

    public MDIDesktopPane() {
        manager=new MDIDesktopManager(this);
        setDesktopManager(manager);
        setDragMode(JDesktopPane.OUTLINE_DRAG_MODE);
    }

    /**
     * Moves and resizes this component.
     * The new location of the top-left corner is specified by x and y, and the new size is specified by width and height.
     *
     * @param x The new x-coordinate of this component.
     * @param y The new y-coordinate of this component.
     * @param w The new width of this component.
     * @param h The new height of this component.
     */
    public void setBounds(int x, int y, int w, int h) {
        super.setBounds(x,y,w,h);
        checkDesktopSize();
    }

    /**
     * Adds the specified component to the end of this container.
     *
     * @param frame the component to be added.
     * @return the the component argument.
     */
    public Component add(JInternalFrame frame) {
        JInternalFrame[] array = getAllFrames();
        Point p;
        int w;
        int h;

        useDefaultFrameIcon(frame);
        Component retval=super.add(frame);
        checkDesktopSize();
        if (array.length > 0) {
            p = array[0].getLocation();
            p.x = p.x + FRAME_OFFSET;
            p.y = p.y + FRAME_OFFSET;
        }
        else {
            p = new Point(0, 0);
        }
        frame.setLocation(p.x, p.y);
        if (frame.isResizable()) {
            w = getWidth() - (getWidth()/3);
            h = getHeight() - (getHeight()/3);
            if (w < frame.getMinimumSize().getWidth()) w = (int)frame.getMinimumSize().getWidth();
            if (h < frame.getMinimumSize().getHeight()) h = (int)frame.getMinimumSize().getHeight();
            frame.setSize(w, h);
        }
        moveToFront(frame);
        frame.setVisible(true);
        try {
            frame.setSelected(true);
        } catch (PropertyVetoException e) {
            frame.toBack();
        }
        return retval;
    }

    /**
     * Removes the specified component from this container.
     *
     * @param c The component to be removed.
     */
    public void remove(Component c) {
        super.remove(c);
        checkDesktopSize();
    }

    /**
     * Sets what shows in the middle of the desktop, behind any window, while no window is open (#2905). It goes away
     * with the first window and comes back when the last one closes.
     * @param area the component, or null for none
     */
    void setStartArea(JComponent area) {
        if (startArea == null) {
            addContainerListener(new java.awt.event.ContainerAdapter() {
                public void componentAdded(java.awt.event.ContainerEvent e) { showStartArea(); }
                public void componentRemoved(java.awt.event.ContainerEvent e) { showStartArea(); }
            });
        } else {
            super.remove(startArea);
        }
        startArea = area;
        if (area != null) {
            super.add(area, JLayeredPane.FRAME_CONTENT_LAYER); // under the layer of the windows
        }
        showStartArea();
        revalidate();
        repaint();
    }

    private void showStartArea() {
        if (startArea != null) {
            startArea.setVisible(getAllFrames().length == 0); // a minimized window counts: it is still open
        }
    }

    /** Keeps the start area in the middle; the windows place themselves. */
    public void doLayout() {
        super.doLayout();
        if (startArea != null) {
            Dimension size = startArea.getPreferredSize();
            startArea.setBounds(Math.max(0, (getWidth() - size.width) / 2), Math.max(0, (getHeight() - size.height) / 2),
                    size.width, size.height);
        }
    }

    /**
     * Cascade all internal frames
     */
    public void cascadeFrames() {
        int x = 0;
        int y = 0;
        JInternalFrame allFrames[] = getAllFrames();

        manager.setNormalSize();
        int frameHeight = (getBounds().height - 5) - allFrames.length * FRAME_OFFSET;
        int frameWidth = (getBounds().width - 5) - allFrames.length * FRAME_OFFSET;
        for (int i = allFrames.length - 1; i >= 0; i--) {
            allFrames[i].setSize(frameWidth,frameHeight);
            allFrames[i].setLocation(x,y);
            x = x + FRAME_OFFSET;
            y = y + FRAME_OFFSET;
        }
    }

    /**
     * Tile all internal frames vertically
     */
    public void tileFrames() {
        java.awt.Component allFrames[] = getAllFrames();
        manager.setNormalSize();
        int frameHeight = getBounds().height/allFrames.length;
        int y = 0;
        for (int i = 0; i < allFrames.length; i++) {
            allFrames[i].setSize(getBounds().width,frameHeight);
            allFrames[i].setLocation(0,y);
            y = y + frameHeight;
        }
    }

	/**
	 * Tile all internal frames horizontally
	 */
	public void tileFramesHorizontally() {
		java.awt.Component allFrames[] = getAllFrames();
		manager.setNormalSize();
		int frameWidth = getBounds().width / allFrames.length;
		int x = 0;
		for (int i = 0; i < allFrames.length; i++) {
			allFrames[i].setSize(frameWidth, getBounds().height);
			allFrames[i].setLocation(x, 0);
			x = x + frameWidth;
		}
	}

    /**
     * Sets all component size properties ( maximum, minimum, preferred)
     * to the given dimension.
     */
    public void setAllSize(Dimension d){
        setMinimumSize(d);
        setMaximumSize(d);
        setPreferredSize(d);
    }

    /**
     * Sets all component size properties ( maximum, minimum, preferred)
     * to the given width and height.
     */
    public void setAllSize(int width, int height){
        setAllSize(new Dimension(width,height));
    }

    private void checkDesktopSize() {
        if (getParent()!=null&&isVisible()) manager.resizeDesktop();
    }

    /**
     * Gives a window the UnBBayes network glyph as its title-bar icon (issue #50), in place
     * of the look and feel's bitmap. An icon the window set itself is kept.
     * <p>
     * The glyph is an SVG drawn in {@code currentColor}, so it takes the title bar's text
     * colour and follows a theme switch; the window keeps it across look and feel changes
     * because it is not a {@link javax.swing.plaf.UIResource}.
     *
     * @param frame the window being added
     */
    static void useDefaultFrameIcon(JInternalFrame frame) {
        javax.swing.Icon current = frame.getFrameIcon();
        if (current == null || current instanceof javax.swing.plaf.UIResource) {
            javax.swing.Icon glyph = SvgIcons.unbbayes("bn-network");
            if (glyph != null) {
                frame.setFrameIcon(glyph);
            }
        }
    }
}

/**
 * Private class used to replace the standard DesktopManager for JDesktopPane.
 * Used to provide scrollbar functionality.
 */
class MDIDesktopManager extends DefaultDesktopManager {
    
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	private MDIDesktopPane desktop;

    /**
     * Creates a new MDIDesktopManager to manage the specified MDIDesktopPane
     *
     * @param desktop the MDIDesktopPane to be managed
     */
    public MDIDesktopManager(MDIDesktopPane desktop) {
        this.desktop = desktop;
    }

    /**
     * This method signals the end of the resize session.
     * Any state maintained by the DesktopManager can be removed here.
     * Normally f will be a JInternalFrame.
     *
     * @param f normally a JInternalFrame
     */
    public void endResizingFrame(JComponent f) {
        super.endResizingFrame(f);
        resizeDesktop();
    }


    /**
     * This method signals the end of the dragging session.
     * Any state maintained by the DesktopManager can be removed here.
     * Normally f will be a JInternalFrame.
     *
     * @param f normally a JInternalFrame
     */
    public void endDraggingFrame(JComponent f) {
        super.endDraggingFrame(f);
        resizeDesktop();
    }

    /**
     * Sets the desktop size to normal.
     */
    public void setNormalSize() {
        JScrollPane scrollPane = getScrollPane();
        int x = 0;
        int y = 0;
        Insets scrollInsets = getScrollPaneInsets();

        if (scrollPane != null) {
            Dimension d = scrollPane.getVisibleRect().getSize();
            if (scrollPane.getBorder() != null) {
               d.setSize(d.getWidth() - scrollInsets.left - scrollInsets.right,
                         d.getHeight() - scrollInsets.top - scrollInsets.bottom);
            }

            d.setSize(d.getWidth() - 20, d.getHeight() - 20);
            desktop.setAllSize(x,y);
            scrollPane.invalidate();
            scrollPane.validate();
        }
    }

    private Insets getScrollPaneInsets() {
        JScrollPane scrollPane = getScrollPane();
        if (scrollPane == null) {
			return new Insets(0,0,0,0);
        } else if (getScrollPane().getBorder() == null) {
			return new Insets(0,0,0,0);
        } else {
			return getScrollPane().getBorder().getBorderInsets(scrollPane);
        }
    }

    private JScrollPane getScrollPane() {
        if (desktop.getParent() instanceof JViewport) {
            JViewport viewPort = (JViewport)desktop.getParent();
            if (viewPort.getParent() instanceof JScrollPane)
                return (JScrollPane)viewPort.getParent();
        }
        return null;
    }

    protected void resizeDesktop() {
        int x = 0;
        int y = 0;
        JScrollPane scrollPane = getScrollPane();
        Insets scrollInsets = getScrollPaneInsets();

        if (scrollPane != null) {
            JInternalFrame allFrames[] = desktop.getAllFrames();
            for (int i = 0; i < allFrames.length; i++) {
                if (allFrames[i].getX()+allFrames[i].getWidth()>x) {
                    x = allFrames[i].getX() + allFrames[i].getWidth();
                }
                if (allFrames[i].getY()+allFrames[i].getHeight()>y) {
                    y = allFrames[i].getY() + allFrames[i].getHeight();
                }
            }
            Dimension d=scrollPane.getVisibleRect().getSize();
            if (scrollPane.getBorder() != null) {
               d.setSize(d.getWidth() - scrollInsets.left - scrollInsets.right,
                         d.getHeight() - scrollInsets.top - scrollInsets.bottom);
            }

            if (x <= d.getWidth()) x = ((int)d.getWidth()) - 20;
            if (y <= d.getHeight()) y = ((int)d.getHeight()) - 20;
            desktop.setAllSize(x,y);
            scrollPane.invalidate();
            scrollPane.validate();
        }
    }
}