/*
 *  UnBBayes
 *  Copyright (C) 2002, 2009 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */ 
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
  
	    g2.setPaint( new GradientPaint( (int)(rectTextArea.getWidth()), 
	    								(int)(getHeight()/2), 
	    								Color.white, 
	    								(int)((getWidth())),
	    								(int)(getHeight()/2), 
	    								getBackColor(), 
	    								false));
	    
	    int marginalWidth = (int)((getWidth() -rectTextArea.getWidth())*marginal);
	    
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
	    g2.setPaint( new GradientPaint( (int)(rectTextArea.getWidth()) + marginalWidth, 
	    		(int)(getHeight()/2), 
	    		Color.white, 
	    		(int)(rectTextArea.getWidth()) + marginalWidth + upperIntervalWidth,  // (int)((getWidth())) - upperIntervalWidth,
	    		(int)(getHeight()/2), 
	    		Color.RED, 
	    		false));
		g2.fillRect( (int)rectTextArea.getWidth() + marginalWidth, 
	    			 0,
	    			 upperIntervalWidth, 
	    			 getHeight());
		
		// print the lower interval
		g2.setPaint( new GradientPaint( (int)(rectTextArea.getWidth()) + marginalWidth - lowerIntervalWidth, 
				(int)(getHeight()/2), 
				Color.RED, 
				(int)(rectTextArea.getWidth()) + marginalWidth, // (int)((getWidth())) - lowerIntervalWidth,
				(int)(getHeight()/2), 
				Color.white, 
				false));
		g2.fillRect( (int)rectTextArea.getWidth() + (marginalWidth - lowerIntervalWidth), 
				0,
				lowerIntervalWidth, 
				getHeight());
	    
	    g2.setPaint( Color.BLUE );
	    	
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


 
}

