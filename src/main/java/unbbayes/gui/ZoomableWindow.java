package unbbayes.gui;

import unbbayes.draw.UCanvas;

/**
 * An internal window that the <i>View</i> menu can zoom, such as a plug-in's window with a canvas of its own. A network
 * window needs not implement it (issue #4744).
 */
public interface ZoomableWindow {

	/** @return the canvas that the window shows now, or null if it shows none */
	UCanvas getZoomCanvas();
}
