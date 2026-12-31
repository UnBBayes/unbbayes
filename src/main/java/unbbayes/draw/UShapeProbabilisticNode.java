package unbbayes.draw;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.gui.WindowStyle;
import unbbayes.actions.NumericNodes;
import unbbayes.controller.NetworkController;
import unbbayes.controller.WindowAnswer;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NumberTexts;
import unbbayes.prs.Network;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * @author Cheol Young Park
 * @author Shou Matsumoto
 */
public class UShapeProbabilisticNode extends UShape  implements INodeHolderShape
{       
	/**
	 * 
	 */
	private static final long serialVersionUID = 1848727135580831185L;
	
	protected Ellipse2D ellipse;  
	protected Rectangle2D rect; 
	protected UShapeState stateShape; 
	/** Height of one state row in the bar (compiled) view, see {@link NodeStyle#STATE_ROW_HEIGHT}. */
	protected int stateHeight = NodeStyle.STATE_ROW_HEIGHT;
	protected String finding;
	
	
	protected Color stateColor[] = {Color.BLUE, Color.RED, Color.GREEN, Color.ORANGE, Color.CYAN, Color.DARK_GRAY, Color.MAGENTA, Color.ORANGE, Color.PINK, Color.YELLOW };

	private boolean resizeToShowLongStateNames = true;

	private boolean enableUpdateNodeInformation = true;
	 
	public static final String STYPE_BAR  = "Bar";
 
	public UShapeProbabilisticNode(UCanvas c, Node pNode, int x, int y, int w, int h)
	{
		super(c, pNode, x, y, w, h);  
		 		
		if( pNode != null )
		{
			if( (pNode).getDisplayMode() == Node.DISPLAY_MODE_ELLIPSE )
			{
				shapeTypeChange(STYPE_NONE);
			}
			else
			if( (pNode).getDisplayMode() == Node.DISPLAY_MODE_BAR )
			{
				shapeTypeChange(STYPE_BAR);
			}
		}
		
		InitShape();		 
    }    
	 
	public void InitShape() 
	{
		rect = new Rectangle2D.Double(GAP ,GAP,getWidth()-GAP*2-1,getHeight()-GAP*2-1 );
		ellipse = new Ellipse2D.Double(GAP,GAP,getWidth()-GAP*2-1,getHeight()-GAP*2-1); 
	} 

	public void shapeTypeChange(String s) {
		if (STYPE_BAR.equals(s)) {
			drawAt(getOwnBounds()); // a card has a size of its own, made from the node's
		} else if (STYPE_NONE.equals(s) && STYPE_BAR.equals(getShapeType()) && getCanvas().isNamesPreferred()) {
			// and a box has the node's again. The card's would go into the node; today's window resizes every node here (#2985)
			setBounds(getX(), getY(), node.getWidth(), node.getHeight());
		}
		super.setShapeType(s);

		if (STYPE_NONE.equals(s)) {
			setBounds(getX(), getY(), getWidth(), getHeight());
			node.setDisplayMode(Node.DISPLAY_MODE_ELLIPSE);
		} else if (STYPE_BAR.equals(s)) {
			node.setDisplayMode(Node.DISPLAY_MODE_BAR);
			if (isResizeToShowLongStateNames()) {
				// resize to a width that can show long state names
				setSize(calculateExpectedStateBarWidth(), getHeight());
			}
		}

		update();
	}
	 	 
	public void removeShapeState()
	{	
	 	List<UShape> temp;
	 	
	 	temp = new ArrayList<UShape>();
	 	
		int n = this.getComponentCount();
    	for( int i = 0; i < n; i++ )
    	{
    		UShape shape = (UShape)this.getComponent(i);
    		
    		if (shape instanceof UShapeState)
    		{
    			temp.add(shape);
    		}
    	}
    	
    	Iterator it = temp.iterator();

		while (it.hasNext())			 
    	{
			UShape shape = (UShape) it.next();
    		remove(shape);
    	}
    }
	
	public void update(String strFinding) 
	{ 
		finding = strFinding;
		update();
	}
	
	public void update() 
	{  		 
		//by young4
		super.update();
		
		//by young3
		updateNodeInformation();
		
		// uncertain evidence whose state is gone waits for the next evaluation to take it back (#2986)
		if( node instanceof ProbabilisticNode && ((ProbabilisticNode)node).hasEvidence()
				&& ((ProbabilisticNode)node).getEvidence() < node.getStatesSize() ) {
			finding = node.getStateAt(((ProbabilisticNode)node).getEvidence());
		} else {
			finding = "";
		}
			
		
		if( STYPE_BAR == getShapeType() )
		{	
			
			removeShapeState();
					
			int size = node.getStatesSize(); 
						
			if (NumericNodes.isNumber(node)) {
				// a picture instead of one row for each calculation step (#4031), see paintNumber
				setBounds(getX(), getY(), NodeStyle.cardWidth(getWidth()), NodeCardSize.NUMBER_HEIGHT);
				InitShape();
				removeTextBox();
				setBackColor(getNode().getColor());
				rectTitle.width = getWidth();
				rectTitle.height = GAP + NodeStyle.HEADER_HEIGHT;
			} else if( size > 0 ) 
			{ 
				// card: GAP margin, title row, one row per state, bottom padding; it grows from
				// its top-left corner. layout_network reserves the same size (NodeStyle, #2046).
				setBounds(getX(), getY(), NodeStyle.cardWidth(getWidth()), NodeStyle.cardHeight(size, stateHeight));
				
				InitShape(); 
				//by young4
			//	createResizeBtn();
				removeTextBox();
				
				TreeVariable treeVariable = (TreeVariable) node;
				 
			// 	double[] mean = node.getMean();
			// 	double[] stdDev = node.getStandardDeviation();
				
			//	table.setValueAt(parent.getName(), 0, 0);
			//	table.setValueAt(resource.getString("mean"), 1, 0);
			//	table.setValueAt(resource.getString("stdDev"), 2, 0);
	
				setBackColor(getNode().getColor());
				
				/* Other columns */
				for (int i = 0; i < size; i++) 
				{ 
					// rows sit under the title, inside the card's 1 px border
					stateShape = new UShapeState( getCanvas(), 
												  null, 
												  GAP+1, 
												  GAP + NodeStyle.HEADER_HEIGHT + stateHeight*i, 
												  getWidth() - GAP*2 - 2, 
												  stateHeight);
					stateShape.setName(node.getStateAt(i));
					stateShape.setMarginal(treeVariable.getMarginalAt(i));
					stateShape.setWithoutAnswer(treeVariable.isWithoutAnswer());
					
					if (finding.isEmpty()) {
						// we shall retrieve statistics for each state
						List<StatisticalSummary> statPerState = null;
						// attempt to extract network from canvas
						// so that we can access its special properties (e.g., statistics of snodes)
						UCanvas canvas = getCanvas();
						if (canvas instanceof GraphPane) {
							// a GraphPane is a canvas containing a graph/net
							GraphPane graphPanel = (GraphPane) canvas;
							Network net = null;
							try {
								// the network referenced by GraphPane
								net = (Network) graphPanel.getGraph();
							} catch (Exception e) {
								Debug.println(getClass(), "Could not extract base network from canvas... This will disable state statistics in GUI.", e);
							}
							if (net != null) {
								// extract calculated statistics about node
								@SuppressWarnings({ "unchecked", "rawtypes" })
								Map<ProbabilisticNode, List<StatisticalSummary>> statMap = (Map) net
										.getProperty(
												IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
								if (statMap != null) {
									// retrieve statistics for each state
									// make sure we query for the node in retrieved net
									// (if they have same name, they should be equivalent, 
									// even though they may be different objects)
									statPerState = statMap.get(net.getNode(node.getName()));
								}
							}
						}
						
						// if we found state statistics, fill shape with it
						if (statPerState != null) {
							stateShape.setStateStatistics(statPerState.get(i));
						} else {
							// fill standard deviation, for backward compatibility
							double[] stdev = node.getStandardDeviation();
							if (stdev != null) {
								stateShape.setStandardDeviation((float)stdev[i]);
							}
						}
						
					} else {
						// disable statistics completely if there is a finding/evidence
						stateShape.setStateStatistics(null);
					}
					
					if( finding == node.getStateAt(i) ) {
						// The card used to turn light grey; now the observed row is tinted
						// and the card gets the evidence border and check (see paintComponent).
						stateShape.setObserved(true);
						stateShape.setBackColor(stateColor[0]);
						
					//	stateShape.setBackColor(Color.GRAY);
					} else {						
						stateShape.setBackColor(stateColor[0]);
					}
					
					add(stateShape); 
					
					
					//Using Table, but we will use marginal distribution
					/*
					PotentialTable potTab;
					
					potTab = ((IRandomVariable) node).getPotentialTable();
					stateShape.setMarginal(potTab.getValue(i));
					//stateShape.setMarginal((float)(1/(float)(size-1))*(float)i);
					//stateShape.setMarginal(treeVariable.getMarginalAt(i));
					*/			
										
				}
				//Set Text Area: the title row of the card
				rectTitle.width = getWidth();
				rectTitle.height = GAP + NodeStyle.HEADER_HEIGHT;				
			}
		}
		else
		if( STYPE_NONE == getShapeType() )
		{
			removeShapeState();
			
		//	setBounds(getX(), getY(), defaultWidth, defaultHeight);
			
			InitShape();
			//by young4
		//	createResizeBtn();
			removeTextBox();
		}
		
		repaint();
		
//		getCanvas().onShapeChanged(this);
	}
	   
	/**
	 * Overrides {@link UShape#updateNodeInformation()}
	 * so that it is only invoked when {@link #isEnableUpdateNodeInformation()}
	 * is true.
	 */
	@Override
	public void updateNodeInformation() {
		if (isEnableUpdateNodeInformation()) {
			super.updateNodeInformation();
		}
	}
	   
	@Override
	public void resizeToFitText() {
		super.resizeToFitText();
		if (isResizeToShowLongStateNames()) {
			// resize to a width that can show long state names
			setSize(calculateExpectedStateBarWidth(), getHeight());
			update();
		}
	}

	/**
	 * @return width that is likely to show the
	 * whole state name when names are long.
	 */
	protected int calculateExpectedStateBarWidth() {
		int currentWidth = getWidth();
		float expectedWidth = 0f;
		
		String labelToConsider = "";	// width shall fit to this label
		if (node != null && node.getStandardDeviation() != null) {
			// find state with largest name
			for (int i = 0; i < node.getStatesSize(); i++) {
				String state = node.getStateAt(i);
				try {
					float marginal = ((TreeVariable)node).getMarginalAt(i);
					if ((marginal + 1.96*node.getStandardDeviation()[i]) > 1
							|| (marginal - 1.96*node.getStandardDeviation()[i]) < 0) {
						// consider label like: state marginal% ( lower - upper s)%
						state += "\t 99.99% ( 99.99 -- 99.99)%";
					} else {
						// consider label like: state marginal ± diff%
						state += "\t 99.99 ± 99.99%";
					}
				} catch (Exception e) {
					// consider largest possible label
					state += "\t 99.99% ( 99.99 -- 99.99)%";
				}
				if (state.length() >= labelToConsider.length()) {
					labelToConsider = state;
				}
			}
		}
		
		
		expectedWidth = (float) getTextRect(labelToConsider).getWidth();
		// the text takes the row up to the bar column, plus the card's margins and padding
		expectedWidth = (float) (expectedWidth / NodeStyle.BAR_COLUMN) + 2 * (GAP + NodeStyle.CARD_PADDING_X);
		
		return Math.max(currentWidth, Math.round(expectedWidth));
	}

	/**
	 * Paints the node in the modern style (see {@link NodeStyle}): a pill in the default
	 * form, or a card with a title row and one row per state in the bar (belief) form.
	 * The state rows themselves are {@link UShapeState} children.
	 */
	public void paintComponent(Graphics g) 
	{
		super.paintComponent(g); 
		
		InitShape();
		
		if( STYPE_NONE == getShapeType() )
		{  
			paintNodeCard(g, NodeStyle.Kind.CHANCE);
		}
		else
		if( STYPE_BAR == getShapeType() )
		{
			paintBeliefCard((Graphics2D) g);
			if (NumericNodes.isNumber(node)) {
				paintNumber((Graphics2D) g);
			}
		}
	}

	/** @return the present answer of the window that this is in, or null */
	private WindowAnswer answer() {
		NetworkController controller = getCanvas() == null ? null : getCanvas().getController();
		return controller == null || controller.getSENController() == null ? null : controller.getSENController().getAnswer();
	}

	/** Paints what is believed about a number below the title. It asks for it each time, because a curve can take a while. */
	private void paintNumber(Graphics2D g2) {
		WindowAnswer answer = answer();
		Color fill = getPaintBackColor();
		CanvasPalette palette = CanvasPalette.current();
		int left = (int) rect.getX() + NodeStyle.CARD_PADDING_X;
		int top = (int) rect.getY() + NodeStyle.HEADER_HEIGHT;
		NumericFinding observed = answer == null ? null : answer.getObserved(node);
		NumberPicture.paint(g2, answer == null ? null : observed == null ? answer.getNumber(node) : answer.getNumberBefore(node), observed,
				((ProbabilisticNode) node).getNumericPart().getType(), new Rectangle(left, top,
				(int) rect.getWidth() - 2 * NodeStyle.CARD_PADDING_X, (int) rect.getMaxY() - NodeStyle.CARD_BOTTOM_PADDING - top),
				palette, fill == null ? palette.nodeFill() : fill);
	}

	/**
	 * Paints the card behind the state rows: shadow, body, border (accent if hovered or
	 * selected, evidence colour if the node has a finding), the type badge and title, a
	 * check mark for evidence and the divider under the title.
	 */
	protected void paintBeliefCard(Graphics2D g2) {
		CanvasPalette p = CanvasPalette.current();
		Shape card = NodeStyle.card(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight());
		boolean selected = isShownSelected();
		boolean hovered = isHovered();
		WindowAnswer answer = answer();
		boolean observed = answer != null && answer.getObserved(node) != null;
		boolean evidence = finding != null && !finding.isEmpty() || observed;
		Color fill = getPaintBackColor();
		if (fill == null) {
			fill = p.nodeFill();
		}
		NodeStyle.paintBody(g2, card, p, fill,
				NodeStyle.borderColor(p, getLineColor(), hovered, selected, evidence),
				NodeStyle.borderWidth(hovered, selected, evidence), selected);

		int left = (int) rect.getX() + NodeStyle.CARD_PADDING_X;
		int right = (int) (rect.getX() + rect.getWidth()) - NodeStyle.CARD_PADDING_X;
		int headerTop = (int) rect.getY();
		double headerMid = headerTop + NodeStyle.HEADER_HEIGHT / 2.0;

		NodeStyle.paintBadge(g2, left + NodeStyle.BADGE_SIZE / 2, headerMid, p.badge(NodeStyle.Kind.CHANCE));

		int checkSize = 12;
		if (evidence) {
			NodeStyle.paintCheck(g2, right - checkSize, headerMid - checkSize / 2.0, checkSize, p.evidence(), fill);
			right -= checkSize + 6;
		}
		if (answer != null && answer.isApproximate(node) && !observed) { // close, not exact (#4031)
			g2.setFont(NodeStyle.stateFont());
			FontMetrics fm = g2.getFontMetrics();
			String wide = NumberTexts.wideStep(answer.getNumber(node)); // then it can be far off
			String sign = wide == null ? NumberTexts.CLOSE : wide;
			right -= fm.stringWidth(sign);
			g2.setColor(wide != null && CanvasPalette.contrast(p.warning(), fill) >= 4.5 ? p.warning() : p.textOn(fill));
			g2.drawString(sign, right, (int) Math.round(headerMid + (fm.getAscent() - fm.getDescent()) / 2.0));
			right -= 6;
		}

		// title: bold, left-aligned after the badge, vertically centred in the title row
		String title = getShownName();
		if (title == null || title.isEmpty()) {
			title = getName();
		}
		Font font = NodeStyle.titleFont();
		int textLeft = left + (int) NodeStyle.BADGE_SIZE + 7;
		if (title != null && !title.isEmpty()) {
			g2.setFont(font);
			FontMetrics fm = g2.getFontMetrics();
			title = NodeStyle.fit(fm, title, right - textLeft);
			int baseline = (int) Math.round(headerMid + (fm.getAscent() - fm.getDescent()) / 2.0);
			g2.setColor(p.textOn(fill));
			g2.drawString(title, textLeft, baseline);
		}

		// hairline between the title and the states
		g2.setColor(p.divider());
		int dividerY = headerTop + NodeStyle.HEADER_HEIGHT - 1;
		g2.drawLine((int) rect.getX() + 1, dividerY, (int) (rect.getX() + rect.getWidth()) - 1, dividerY);
	}

	/** Labels use the modern UI font. */
	@Override
	protected Font getLabelFont() {
		return NodeStyle.labelFont();
	}

	/** Selection is drawn with the node (accent border and halo), not as a separate frame. */
	@Override
	protected void paintSelectionFrame(Graphics g) {
	}
	
	/**
	 * Hit-testing (and where arcs meet the node) follows the painted outline: the card in
	 * the bar form, the pill otherwise.
	 */
	public boolean contain(double x, double y) 
	{
		if (rect == null) {
			return false;
		}
		Shape outline;
		if( STYPE_BAR == getShapeType() || getCanvas() != null && getCanvas().isModelStyle() ) {
			outline = NodeStyle.card(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight());
		} else {
			outline = NodeStyle.outline(NodeStyle.Kind.CHANCE, rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight());
		}
		return outline.contains((double)(x-getGlobalX()), (double)(y-getGlobalY()));
	}
	
	public void mouseClicked(MouseEvent arg0) 
	{  
		if (SwingUtilities.isLeftMouseButton(arg0)) 
	    {
			
	        if (arg0.getClickCount() == 2 && !arg0.isConsumed()) 
	        { 
	        	if (getCanvas() != null && getCanvas().onShapeOpened(this)) {
	        		arg0.consume();
	        		return;
	        	}
	        	//by young4
	        	if( STYPE_NONE == getShapeType() )
	    		{  
	        		arg0.consume();	        	
	         		setState( STATE_WAIT_EDIT, null );
	    		}
	        	 
	        }
	    }
	        
	    if (SwingUtilities.isMiddleMouseButton(arg0)) 
	    {
//	    	Debug.println("Middle button released.");
	    }
	        
	    if (SwingUtilities.isRightMouseButton(arg0)) 
	    {
//	    	Debug.println("Right button released.");
	       	
	       	createPopupMenu();
	       	
	     	JMenuItem item;
	     	
	     	// in the Core 5.0 window this choice is in Beliefs only, and Model shows shapes (#2986)
	     	boolean choosesShape = WindowStyle.current() != WindowStyle.NEW;
	     	if( choosesShape && STYPE_NONE == getShapeType() )
	     	{
	     		item = new JMenuItem(resource.getString("popupBeliefBar"));
	     		     		
				item.addActionListener
				(	
					new ActionListener() 
					{
						public void actionPerformed(ActionEvent ae)
						{   
							getCanvas().onShapeTypeChanged(STYPE_BAR);
							node.setDisplayMode(Node.DISPLAY_MODE_BAR );
						}
					}
				);		 

				popup.add(item);
	     	}
	     	else
	     	if( choosesShape && STYPE_BAR == getShapeType() )
	     	{
	     		item = new JMenuItem(resource.getString("popupDefaultShape"));
		     		
				item.addActionListener
				(	
					new ActionListener() 
					{
						public void actionPerformed(ActionEvent ae)
						{   
							getCanvas().onShapeTypeChanged(STYPE_NONE);
							node.setDisplayMode(ProbabilisticNode.DISPLAY_MODE_ELLIPSE );
						}
					}
				);		 
				
				popup.add(item);
	     	}
	     	 
	     	// the if below was added because it was trying to open "properties"
	     	// even to Continuous Node or learning nodes, which had no implementation of "properties"
	     	// and was not even a probabilistic node (why?)
			// in the new window the explanation text is in Notes, so only an explanation node has something else: its phrases (#4973)
			boolean newWindow = !choosesShape;
			if (getNode() instanceof ProbabilisticNode && getCanvas().controller != null
					&& (!newWindow || ((ProbabilisticNode) getNode()).getInformationType() == Node.EXPLANATION_TYPE)) {
				item = new JMenuItem(resource.getString(newWindow ? "explanationPhrases" : "properties"));
				item.addActionListener
				(	
					new ActionListener() 
					{
						public void actionPerformed(ActionEvent ae)
						{   
							getCanvas().controller.showExplanationProperties((ProbabilisticNode)getNode());
						}
					}
				);
				
				popup.add(item);
			}
			
	     	
	       	popup.setEnabled(true);
			// under the pointer at any zoom (#59)
			getCanvas().showPopup(popup, arg0.getComponent(), arg0.getX(), arg0.getY());
	    }
	}

	/**
	 * The belief card ({@link #STYPE_BAR}, compiled mode) is a view of its own: its size
	 * is not the node's size, so it is not stored in the node (issue #104).
	 */
	@Override
	protected boolean isSizeStoredInNode() {
		return !STYPE_BAR.equals(getShapeType());
	}

	/**
	 * @return if true, {@link #update()} will attempt to fit the component's width
	 * to show long state names when showing probability bars
	 * (i.e. when {@link #getShapeType()} is {@link #STYPE_BAR})
	 */
	public boolean isResizeToShowLongStateNames() {
		return resizeToShowLongStateNames;
	}

	/**
	 * @param resizeToShowLongStateNames
	 * if true, {@link #update()} will attempt to fit the component's width
	 * to show long state names when showing probability bars
	 * (i.e. when {@link #getShapeType()} is {@link #STYPE_BAR})
	 */
	public void setResizeToShowLongStateNames(boolean resizeToShowLongStateNames) {
		this.resizeToShowLongStateNames = resizeToShowLongStateNames;
	}

	/**
	 * @return if false, {@link #updateNodeInformation()} will be disabled.
	 */
	public boolean isEnableUpdateNodeInformation() {
		return enableUpdateNodeInformation;
	}

	/**
	 * @param enable
	 *            : if false, {@link #updateNodeInformation()} will be disabled.
	 */
	public void setEnableUpdateNodeInformation(boolean enable) {
		this.enableUpdateNodeInformation = enable;
	}

}

