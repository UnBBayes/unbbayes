package unbbayes.controller.mebn;

import javax.swing.ImageIcon;

/**
 * Created this MEBN specific icon controller in order to allow the addition 
 * of new icons without having to change UnBBayes core.
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @version 1.0 - (feature:3317031) First version adding MTheory view icon
 *
 */
public class IconController extends unbbayes.controller.IconController {
	
	private static final long serialVersionUID = -8636074503907649076L;

	private static IconController singleton;
	
	protected ImageIcon mTheoryViewIcon; 
	
	public static IconController getInstance() {
		if (singleton == null) {
			singleton = new IconController();
		}
		return singleton;
	}
	
	public ImageIcon getMTheoryViewIcon() {
		if (mTheoryViewIcon != null) {
			return mTheoryViewIcon;
		} else {
			// SVG that follows the theme (#1805), loaded with SvgIcons.fromUrl, which every
			// core from 4.48.85 has; the old bitmap is the fallback
			mTheoryViewIcon = svgOrBitmap(
					unbbayes.gui.SvgIcons.fromUrl(getClass().getResource("/icons/svg/mtheory-view.svg")),
					"/icons/mtheory-view.gif");
			return mTheoryViewIcon;
		}
	}	

}
