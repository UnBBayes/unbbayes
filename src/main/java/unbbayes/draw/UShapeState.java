package unbbayes.draw;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.text.NumberFormat;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.apache.commons.math3.stat.descriptive.StatisticalSummaryValues;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;

import unbbayes.prs.Node;
import unbbayes.util.Debug;

/**
 * @author Cheol Young Park
 * @author Shou Matsumoto
 */
public class UShapeState extends UShape implements MouseMotionListener, MouseListener, Cloneable {
	
	private static final long serialVersionUID = -6856101647287130364L;
	
	protected Rectangle2D rect;
	protected Rectangle   rectTextArea;
	protected float marginal;
//	private float standardDeviation = 0f;
	private NumberFormat nf;
	
	private StatisticalSummary stateStatistics = null;

	private float stdevConfidenceIntervalMultiplier = 1.96f;
	
	private Color labelColor = Color.BLUE;

	/** True for the observed state of a node with evidence, see {@link #setObserved(boolean)}. */
	private boolean observed = false;
	
	/** See {@link #setWithoutAnswer(boolean)}. */
	private boolean withoutAnswer = false;
	
	public UShapeState(UCanvas s, Node pNode, int x, int y, int w, int h) 
	{
		super(s, pNode, x, y, w, h);
        
		setOpaque(false);
  
		
		nf = NumberFormat.getInstance();
		nf.setMaximumFractionDigits(2);
		
		rectTextArea = new Rectangle(0,0,(int)(w*(0.70)), h );
		 
		InitShape() ;
    }    
	  
	public void	setMarginal( float d )
	{
		marginal = d;
	}
	
	/** Shows "?" and no bar, because an empty bar is how 0% looks: the algorithm has no answer for the evidence (#4153). */
	public void setWithoutAnswer(boolean withoutAnswer) {
		this.withoutAnswer = withoutAnswer;
	}
	
	public void InitShape() 
	{
		rect = new Rectangle2D.Double(0, 0,getWidth()-1,getHeight()-1);
	} 
	
	/**
	 * Paints one state row of a compiled-view card (see {@link NodeStyle}): the state name
	 * on the left, the probability right-aligned before the bar column, and a rounded
	 * probability bar on a track. The bar colour follows the azul→verde ramp of
	 * {@link CanvasPalette#barColor(double)}; a state colour set by a plug-in (anything but
	 * the legacy blue) is kept. A confidence interval, when there are statistics, is a
	 * translucent band fading in from the marginal towards each bound, as before. The
	 * observed state of a node with evidence gets a tinted row and a bold name.
	 */
	public void paintComponent(Graphics g) 
	{
		InitShape();
		
        Graphics2D g2 = (Graphics2D)g;
  
	    CanvasPalette palette = CanvasPalette.current();
	    int pad = NodeStyle.CARD_PADDING_X - 1; // the row starts inside the card's border
	    int barX = (int) Math.round(getWidth() * NodeStyle.BAR_COLUMN);
	    int barWidth = Math.max(0, getWidth() - pad - barX);
	    int barY = (getHeight() - NodeStyle.BAR_HEIGHT) / 2;
	    // the text column, kept in rectTextArea for subclasses
	    rectTextArea = new Rectangle(0, 0, Math.max(0, barX - NodeStyle.BAR_TEXT_GAP), getHeight());

	    if (isObserved()) {
	    	g2.setColor(NodeStyle.withAlpha(palette.evidence(), palette.isDarkPalette() ? 40 : 30));
	    	g2.fill(new RoundRectangle2D.Double(3, 1, getWidth() - 6, getHeight() - 2, 8, 8));
	    }

	    // track, then the filled part, both rounded; the bands below are clipped to the track
	    Shape track = new RoundRectangle2D.Double(barX, barY, barWidth, NodeStyle.BAR_HEIGHT,
	    		NodeStyle.BAR_HEIGHT, NodeStyle.BAR_HEIGHT);
	    if (!withoutAnswer) {
	    	g2.setColor(palette.divider());
	    	g2.fill(track);
	    }
	    int marginalWidth = NodeStyle.barFill(marginal, barWidth);
	    Color stateColor = getBackColor();
	    if (stateColor == null || CanvasPalette.LEGACY_LINE.equals(stateColor)) {
	    	g2.setColor(palette.barColor(marginal));
	    } else {
	    	g2.setColor(stateColor);
	    }
	    if (marginalWidth > 0) {
	    	g2.fill(new RoundRectangle2D.Double(barX, barY, marginalWidth, NodeStyle.BAR_HEIGHT,
	    			NodeStyle.BAR_HEIGHT, NodeStyle.BAR_HEIGHT));
	    }
	    
	    // half of the confidence interval, assuming that marginals are normally distributed 
	    // interval is +- this value
	 	// (this is technically wrong, but it's reasonable quick'n'dirty approximation)
	    float upperBoundDiff = getStdevConfidenceIntervalMultiplier()*getStandardDeviation();
	    float lowerBoundDiff = upperBoundDiff;
	    if (!isAssumingNormalDistMarginal()) {
	    	// check if we can get information about prob interval from statistics
	    	StatisticalSummary stateStatistics = getStateStatistics();
	    	if (stateStatistics != null) {
	    		if (stateStatistics instanceof DescriptiveStatistics) {
	    			DescriptiveStatistics desc = (DescriptiveStatistics) stateStatistics;
	    			// use percentiles instead
	    			upperBoundDiff = (float) (desc.getPercentile(getUpperPercentile()) - marginal);
	    			lowerBoundDiff = (float) (marginal - desc.getPercentile(getLowerPercentile()));
	    		} else {
	    			// use min/max instead
	    			upperBoundDiff = (float) (stateStatistics.getMax() - marginal);
	    			lowerBoundDiff = (float) (marginal - stateStatistics.getMin());
	    		}
	    	}
	    }
	    if (upperBoundDiff < 0) {
	    	upperBoundDiff = 0;
	    }
	    if (lowerBoundDiff < 0) {
	    	lowerBoundDiff = 0;
	    }
	    
	    // calculate width of the intervals before&after marginal (pixels in canvas)
		int upperIntervalWidth = (int)(barWidth * upperBoundDiff );
	    int lowerIntervalWidth = (int)(barWidth * lowerBoundDiff );
	    if (lowerIntervalWidth > marginalWidth) {
	    	lowerIntervalWidth = marginalWidth;
	    }
	    
	    Shape oldClip = g2.getClip();
	    g2.clip(track);
	    // confidence interval: fades in from the marginal towards the bound
	    Color intervalFaded = NodeStyle.withAlpha(palette.interval(), 0);
	    if (upperIntervalWidth > 0) {
	    	g2.setPaint(new GradientPaint(barX + marginalWidth, 0, intervalFaded,
	    			barX + marginalWidth + upperIntervalWidth, 0, palette.interval(), false));
	    	g2.fillRect(barX + marginalWidth, barY, upperIntervalWidth, NodeStyle.BAR_HEIGHT);
	    }
	    if (lowerIntervalWidth > 0) {
	    	g2.setPaint(new GradientPaint(barX + marginalWidth - lowerIntervalWidth, 0, palette.interval(),
	    			barX + marginalWidth, 0, intervalFaded, false));
	    	g2.fillRect(barX + marginalWidth - lowerIntervalWidth, barY, lowerIntervalWidth, NodeStyle.BAR_HEIGHT);
	    }
	    g2.setClip(oldClip);
	 
  	  	// the label which shows the probability value
  	  	String probValueLabel = nf.format(marginal * 100.0);
  	  	
  	  	// interval shall be printed in the label too, when applicable
  	  	if (upperBoundDiff > 0f || lowerBoundDiff > 0f) {
  	  		if ( upperIntervalWidth == lowerIntervalWidth
  	  				&& !((marginal + upperBoundDiff) > 1f || (marginal - lowerBoundDiff) < 0f)) {	// not "touching" the 0% or 100%
  	  			// append "±", because marginal is at the center of interval
  	  			probValueLabel += " ± " + nf.format(upperBoundDiff * 100f);
  	  		} else {
  	  			// Just show "marginal [lower - upper]"
  	  			probValueLabel += "% ( " 
  	  					+ nf.format(Math.max(0f, marginal - lowerBoundDiff) * 100f) 
  	  					+ " — "
  	  					+ nf.format(Math.min(1f, marginal + upperBoundDiff) * 100f) 
  	  					+ " )";
  	  		}
		}
  	  	probValueLabel += "%";
  	  	if (withoutAnswer) {
  	  		probValueLabel = "?";
  	  	}

  	  	// texts: probability right-aligned against the bar, name in the space left of it
  	  	Font font = NodeStyle.stateFont();
  	  	Font nameFont = isObserved() ? font.deriveFont(Font.BOLD) : font;
  	  	g2.setFont(font);
  	  	FontMetrics fm = g2.getFontMetrics();
  	  	int baseline = (int) Math.round(getHeight() / 2.0 + (fm.getAscent() - fm.getDescent()) / 2.0);
  	  	Color text = getLabelColor();
  	  	Color muted = CanvasPalette.LEGACY_LINE.equals(labelColor) ? getMutedLabelColor(palette) : text;
  	  	int probWidth = fm.stringWidth(probValueLabel);
  	  	int probX = rectTextArea.width - probWidth;
  	  	g2.setColor(withoutAnswer ? text : muted); // as in the list, only numbers are muted
  	  	g2.drawString(probValueLabel, probX, baseline);

  	  	String name = getName();
  	  	if (name != null && !name.isEmpty()) {
  	  		int nameWidth = Math.max(0, probX - 8 - pad);
  	  		g2.setFont(nameFont);
  	  		name = NodeStyle.fit(g2.getFontMetrics(), name, nameWidth);
  	  		g2.setColor(text);
  	  		g2.drawString(name, pad, baseline);
  	  	}
  	}

	/**
	 * The colour of the probability text: the palette's muted text colour when it reads on
	 * the card behind this row, else the full label colour.
	 */
	private Color getMutedLabelColor(CanvasPalette palette) {
		Color card = cardFill(palette);
		if (CanvasPalette.contrast(palette.mutedText(), card) >= 4.5) {
			return palette.mutedText();
		}
		return getLabelColor();
	}

	/** The fill of the node card this row is painted on (the surface if unknown). */
	private Color cardFill(CanvasPalette palette) {
		if (getParent() instanceof UShape) {
			Color c = ((UShape) getParent()).getPaintBackColor();
			if (c != null) {
				return c;
			}
		}
		return palette.nodeFill();
	}
	

	public void drawText(Graphics g, Rectangle rect, String strName,
			String strType) {
		Color backup = g.getColor();
		try {
			g.setColor(getLabelColor());
			super.drawText(g, rect, strName, strType);
		} catch (RuntimeException e) {
			throw e;
		} finally {
			g.setColor(backup);
		}
	}
	
	public void mouseDragged(MouseEvent arg0) 
	{
//		Debug.println("UShapeSizeBtn_mouseDragged"); 
	}

	public void mouseMoved(MouseEvent arg0) 
	{
		setCursor(new Cursor(getCursorStyle()));
	}


	public void mouseClicked(MouseEvent arg0) { 
		getCanvas().onShapeChanged(this);
	}
 

	public void mousePressed(MouseEvent arg0) {

	}

	/**
	 * @return multiplier to be multiplied to standard deviation
	 * in order to calculate upper and lower bounds of confidence interval
	 * of marginal probabilities.
	 * For instance, 1.96 is used for 95% confidence interval of normal distributions.
	 * @see #paintComponent(Graphics)
	 */
	public float getStdevConfidenceIntervalMultiplier() {
		return stdevConfidenceIntervalMultiplier;
	}

	/**
	 * @param stdevConfidenceIntervalMultiplier :
	 * multiplier to be multiplied to standard deviation
	 * in order to calculate upper and lower bounds of confidence interval
	 * of marginal probabilities.
	 * For instance, 1.96 is used for 95% confidence interval of normal distributions.
	 */
	public void setStdevConfidenceIntervalMultiplier(
			float stdevConfidenceIntervalMultiplier) {
		this.stdevConfidenceIntervalMultiplier = stdevConfidenceIntervalMultiplier;
	}

	/**
	 * @return the standard deviation of this marginal probability
	 * @deprecated use {@link #getStateStatistics()} 
	 * and then {@link SummaryStatistics#getStandardDeviation()}
	 * instead.
	 */
	@Deprecated
	public float getStandardDeviation() {
		StatisticalSummary stat = getStateStatistics();
		if (stat == null) {
			return 0f;
		}
		return (float) stat.getStandardDeviation();
	}

	/**
	 * @param standardDeviation :
	 * the standard deviation of this marginal probability
	 * @deprecated use {@link #getStateStatistics()} 
	 * and then {@link SummaryStatistics#getStandardDeviation()}
	 * instead.
	 */
	@Deprecated
	public void setStandardDeviation(final float standardDeviation) {
		
		if (standardDeviation <= 0f) {
			// disable statistics if standard deviation is zero (single point)
			Debug.println(getClass(), "Disabling statistics, because standard deviation was set to " + standardDeviation);
			setStateStatistics(null);
			return;
		}
		
		StatisticalSummary stat = getStateStatistics();
		if (stat != null) {
			Debug.println(getClass(), "Partially reusing existing statistics: " + stat);
			if (stat instanceof DescriptiveStatistics) {
				// create a in-deep copy, but override standard deviation (and variance)
				DescriptiveStatistics orig = (DescriptiveStatistics) stat;
				stat = new DescriptiveStatistics(orig) {
					private static final long serialVersionUID = -4979963207194280229L;
					@Override
					public double getVariance() {
						return getStandardDeviation() * getStandardDeviation();
					}
					@Override
					public double getStandardDeviation() {
						return standardDeviation;
					}
				};
			// uncomment code below to support apache commons math3 SummaryStatistics
//			} else if (stat instanceof SummaryStatistics) {
//				// create a in-deep copy, but override standard deviation (and variance)
//				SummaryStatistics orig = (SummaryStatistics) stat;
//				stat = new SummaryStatistics(orig) {
//					@Override
//					public double getVariance() {
//						return getStandardDeviation() * getStandardDeviation();
//					}
//					@Override
//					public double getStandardDeviation() {
//						return standardDeviation;
//					}
//				};
			} else {
				// use a simple minimal copy by default
				stat = new StatisticalSummaryValues(stat.getMean(),
						standardDeviation * standardDeviation, stat.getN(),
						stat.getMax(), stat.getMin(), stat.getSum());
			}
		} else {
			// a stub statistics containing only the standard deviation (the rest are default values)
			stat = new StatisticalSummaryValues(marginal,
					standardDeviation * standardDeviation, 
					0,
					Math.min(1d, marginal + getStdevConfidenceIntervalMultiplier() * standardDeviation),
					Math.max(0d, marginal - getStdevConfidenceIntervalMultiplier() * standardDeviation), 
					marginal);
		}
		Debug.println(getClass(), "Called setStandardDeviation(" + standardDeviation + "). Changing statistics of marginal to " + stat);
		this.setStateStatistics(stat);
	}

	/**
	 * @return statistics object to be used to access miscellaneous information
	 *         about the marginal probability of this node, besides the
	 *         {@link #marginal}.
	 */
	public StatisticalSummary getStateStatistics() {
		return stateStatistics;
	}

	/**
	 * @param stateStatistics
	 *            : statistics object to be used to access miscellaneous
	 *            information about the marginal probability of this node,
	 *            besides the {@link #marginal}.
	 */
	public void setStateStatistics(StatisticalSummary stateStatistics) {
		this.stateStatistics = stateStatistics;
	}

	/**
	 * @return the p-th percentile to use for upper bound of
	 *         {@link #paintComponent(Graphics)}. For instance, use .975 for
	 *         this and .025 for {@link #getLowerPercentile()} for a 95%
	 *         interval.
	 * @see #getStateStatistics()
	 * @see UCanvas#getConfidenceIntervalSpecification()
	 */
	public float getUpperPercentile() {
		return 1f - ( (1f - getCanvas().getConfidenceIntervalSpecification()) / 2f );
	}


	/**
	 * @return the p-th percentile to use for lower bound of
	 *         {@link #paintComponent(Graphics)}. For instance, use .975 for
	 *         {@link #getUpperPercentile()} and .025 for this for a 95%
	 *         interval.
	 * @see #getStateStatistics()
	 * @see UCanvas#getConfidenceIntervalSpecification()
	 */
	public float getLowerPercentile() {
		return (1f - getCanvas().getConfidenceIntervalSpecification()) / 2f;
	}

	

	/**
	 * @return if true, {@link #paintComponent(Graphics)}
	 * will assume that marginal probabilities of hierarchical (second order)
	 * BN are near normally distributed, so interval will have
	 * the mean at the center, and half of its length
	 * will be a multiple of the standard deviation
	 * (just like normal distribution).
	 * If false, then {@link StatisticalSummary#getMax()}
	 * and {@link StatisticalSummary#getMin()} shall
	 * be used instead.
	 * @see #getStdevConfidenceIntervalMultiplier()
	 * @see #getUpperPercentile()
	 * @see #getLowerPercentile()
	 * @see #getCanvas()
	 * @see UCanvas#isAssumingNormalDistMarginal()
	 */
	public boolean isAssumingNormalDistMarginal() {
		return getCanvas().isAssumingNormalDistMarginal();
	}

	/**
	 * @return the labelColor, with the legacy blue mapped to a text colour that reads on
	 * the node card behind this row (the theme's text colour on the default card)
	 */
	public Color getLabelColor() {
		if (CanvasPalette.LEGACY_LINE.equals(labelColor)) {
			CanvasPalette palette = CanvasPalette.current();
			return palette.textOn(cardFill(palette));
		}
		return CanvasPalette.current().themed(labelColor, CanvasPalette.Role.TEXT);
	}

	/**
	 * @return true if this row is the observed state of a node with evidence; it is then
	 * painted tinted with {@link CanvasPalette#evidence()} and its name in bold
	 */
	public boolean isObserved() {
		return observed;
	}

	/**
	 * @param observed whether this row is the observed state of a node with evidence
	 */
	public void setObserved(boolean observed) {
		this.observed = observed;
	}

	/**
	 * @param labelColor the labelColor to set
	 */
	public void setLabelColor(Color labelColor) {
		this.labelColor = labelColor;
	}


 
}

