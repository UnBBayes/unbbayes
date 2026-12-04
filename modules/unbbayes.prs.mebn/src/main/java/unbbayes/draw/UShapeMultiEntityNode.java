package unbbayes.draw;

import unbbayes.prs.Node;

/**
 * This is to restrict some GUI features on canvas under the context of MEBN.
 * 
 * @author cardialfly
 */
public abstract class UShapeMultiEntityNode extends UShape {

	private static final long serialVersionUID = -905880744178453079L;

	/**
	 * @param c
	 * @param pNode
	 * @param x
	 * @param y
	 * @param w
	 * @param h
	 */
	public UShapeMultiEntityNode(UCanvas c, Node pNode, int x, int y, int w, int h) {
		super(c, pNode, x, y, w, h);
	}

	/**
	 * Do not allow names to be changed directly from text box on nodes.
	 */
	@Override
	public void createTextBox() {
		if (textInput != null) {
			remove(textInput);
		}
		setState(STATE_SELECTED, null);
		return;
	}

}
