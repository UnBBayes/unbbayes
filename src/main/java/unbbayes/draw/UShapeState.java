package unbbayes.draw;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Rectangle2D;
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
	
	public void InitShape() 
	{
		rect = new Rectangle2D.Double(0, 0,getWidth()-1,getHeight()-1);
	} 
	
	public void paintComponent(Graphics g) 
	{
		InitShape();
		
        Graphics2D g2 = (Graphics2D)g;
  
	    CanvasPalette palette = CanvasPalette.current();
	    int barX = (int) rectTextArea.getWidth();
	    int barWidth = getWidth() - barX;
	    int marginalWidth = (int)(barWidth * marginal);

	    // Marginal bar: the azul -> verde gradient spans the whole bar area, so the colour
	    // at the bar's end tells the probability at a glance (as on unbbayes.github.io).
	    // A state colour set by a plug-in (anything but the legacy blue) is kept.
	    Color stateColor = getBackColor();
	    if (stateColor == null || CanvasPalette.LEGACY_LINE.equals(stateColor)) {
	    	g2.setPaint(new GradientPaint(barX, 0, palette.barLow(), barX + barWidth, 0, palette.barHigh(), false));
	    } else {
	    	g2.setPaint(stateColor);
	    }
	    
	    g2.fillRect( (int)rectTextArea.getWidth(), 0,marginalWidth, getHeight());
	     
	    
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
		int upperIntervalWidth = (int)((getWidth() -rectTextArea.getWidth()) * upperBoundDiff );
	    int lowerIntervalWidth = (int)((getWidth() -rectTextArea.getWidth()) * lowerBoundDiff );
	    if (lowerIntervalWidth > marginalWidth) {
	    	lowerIntervalWidth = marginalWidth;
	    }
	    
	    // print the upper interval
	    // confidence interval: fades in from the marginal towards the bound
	    Color intervalFaded = new Color(palette.interval().getRed(), palette.interval().getGreen(), palette.interval().getBlue(), 0);
	    g2.setPaint( new GradientPaint( (int)(rectTextArea.getWidth()) + marginalWidth, 
	    		(int)(getHeight()/2), 
	    		intervalFaded, 
	    		(int)(rectTextArea.getWidth()) + marginalWidth + upperIntervalWidth,  // (int)((getWidth())) - upperIntervalWidth,
	    		(int)(getHeight()/2), 
	    		palette.interval(), 
	    		false));
		g2.fillRect( (int)rectTextArea.getWidth() + marginalWidth, 
	    			 0,
	    			 upperIntervalWidth, 
	    			 getHeight());
		
		// print the lower interval
		g2.setPaint( new GradientPaint( (int)(rectTextArea.getWidth()) + marginalWidth - lowerIntervalWidth, 
				(int)(getHeight()/2), 
				palette.interval(), 
				(int)(rectTextArea.getWidth()) + marginalWidth, // (int)((getWidth())) - lowerIntervalWidth,
				(int)(getHeight()/2), 
				intervalFaded, 
				false));
		g2.fillRect( (int)rectTextArea.getWidth() + (marginalWidth - lowerIntervalWidth), 
				0,
				lowerIntervalWidth, 
				getHeight());
	    
	    g2.setPaint( palette.divider() );
	    	
	    g2.drawLine( (int)rectTextArea.getWidth(), (int)0, (int)rectTextArea.getWidth(), (int)getHeight());
	    g2.drawLine( (int)0, (int)0, (int)rect.getWidth(), (int)0);
  	 
	    g2.setPaint( getDrawColor() );
  	  	drawText(g, rectTextArea, getName(), TTYPE_LEFT);
	 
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
  	  	
  	  	// print the label
		drawText(g, rectTextArea, probValueLabel  + "%", TTYPE_RIGHT);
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
	 * @return the labelColor, with the legacy blue mapped to the theme's text colour
	 */
	public Color getLabelColor() {
		return CanvasPalette.current().themed(labelColor, CanvasPalette.Role.TEXT);
	}

	/**
	 * @param labelColor the labelColor to set
	 */
	public void setLabelColor(Color labelColor) {
		this.labelColor = labelColor;
	}


 
}

