package unbbayes.datamining.discretize.sample;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map.Entry;
import java.util.Random;

import org.apache.log4j.Logger;

import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.util.DefaultStateIntervalParser;
import unbbayes.util.IStateIntervalParser;

/**
 *  Performs the inverse of discretization
 * (i.e. generates numeric samples from discretized states),
 * based on uniform distribution.
 * @author Shou Matsumoto
 */
public class UniformDistributionSampler implements ISampler, ISamplerStateListener {

	private IStateIntervalParser stateIntervalParser = new DefaultStateIntervalParser();
	
	private InstanceSet inst;

	private Logger logger = Logger.getLogger(getClass());
	
	private List<ISamplerStateListener> samplerStateListeners = new ArrayList<ISamplerStateListener>();

	/**
	 * Default constructor kept protected for easy extension
	 */
	protected UniformDistributionSampler() {}
	
	/**
	 * Constructor initializing fields
	 * @param inst
	 */
	public UniformDistributionSampler(InstanceSet inst) {
		this();
		this.inst = new InstanceSet(inst);
	}
	


	/* (non-Javadoc)
	 * @see unbbayes.datamining.discretize.IDiscretization#discretizeAttribute(unbbayes.datamining.datamanipulation.Attribute, int)
	 */
	public void transformAttribute(Attribute originalAttribute, int numThresholds) throws Exception {
		
		// nothing to do if no attribute was specified
		if (originalAttribute == null) {
			return;
		}
		
		// this is the data set
		InstanceSet dataSet = getInstances();
		if (dataSet == null) {
			throw new NullPointerException("Failed to extract instance set associated with attribute " + originalAttribute.getAttributeName());
		}
		
		// basic assetions
		if (!originalAttribute.isNominal()) { 
			throw new IllegalArgumentException("Attribute not nominal");
		}
		
		// do nothing if there is no data
		if (dataSet.numInstances() == 0) {	
			return;
		}
		

		// backup values from old attribute
		List<String> dataBackup = new ArrayList<String>(dataSet.numInstances());
      	@SuppressWarnings("rawtypes")
		Enumeration enumInst = dataSet.enumerateInstances();
      	while (enumInst.hasMoreElements()) {
      		Instance instance = (Instance)enumInst.nextElement();
      		// data contains index of nominal values
      		// extract the string value and add to backup; null where the row has no value (#3108)
      		String value = instance.isMissing(originalAttribute) ? null
      				: originalAttribute.getDistinticNominalValues()[(int) instance.getValue(originalAttribute)];
			dataBackup.add(value);
		}
		
		
		// create new attribute which will substitute the one we're sampling
		Attribute newAttribute = new Attribute(
				originalAttribute.getAttributeName(), // reuse same name
				Attribute.NUMERIC, 					  // samples will be numbers
				false, 								  // not string
				dataBackup.size(), 					  // same number of data
				originalAttribute.getIndex()		  // insert to same index
			);
		
		// insert new attribute
		dataSet.setAttributeAt( newAttribute, newAttribute.getIndex() );
		
		
		// sample the numeric values accordingly to original data
		for (int dataIndex = 0; dataIndex < dataBackup.size(); dataIndex++) {
			
			// extract the original data value
      		String stateLabel = dataBackup.get(dataIndex);
      		if (stateLabel == null) {
      			// a gap stays a gap
      			dataSet.getInstance(dataIndex).setValue(newAttribute.getIndex(), Instance.MISSING_VALUE);
      			continue;
      		}
      		
      		Float sample = null;
      		
      		// sample from listener if present
      		List<ISamplerStateListener> samplerStateListeners = getSamplerStateListeners();
      		if (samplerStateListeners != null) {
      			for (ISamplerStateListener stateListener : samplerStateListeners) {
					if (stateListener.supportsState(originalAttribute, stateLabel, dataIndex)) {
						getLogger().debug("Sampling " + stateLabel + " of attribute " + originalAttribute + " from state listener " + stateListener.getClass());
						sample = stateListener.generateSample(stateLabel);
						break;
					}
				}
      		}
      		
      		if (sample == null) {
      			// use default behavior
      			getLogger().debug("Sampling " + stateLabel + " from default sampler.");
      			sample = generateSample(stateLabel);
      		}
      		
      		getLogger().trace(newAttribute.getAttributeName() + ", sample = " + sample);
      		
      		// add the sample to data set
			dataSet.getInstance(dataIndex).setValue( newAttribute.getIndex(), sample.floatValue());
      		
		}	// end loop for sampling
		
	}
	
	/**
	 * Returns true if {@link #getStateIntervalParser()} can parse this state.
	 * @see unbbayes.datamining.discretize.sample.ISamplerStateListener#supportsState(Attribute, String)
	 */
	public boolean supportsState(Attribute attribute, String stateLabel, int dataIndex) {
		if (getStateIntervalParser() == null) {
			return false;
		}
		return  getStateIntervalParser().parseLowerUpperBin(stateLabel) != null;
	}

	/**
	 * Template method to be extended by implementations
	 * that samples from distributions other than uniform
	 * @param stateLabel
	 * @return a sample from state, based on {@link IStateIntervalParser#parseLowerUpperBin(String)}
	 * @see unbbayes.datamining.discretize.sample.ISamplerStateListener#generateSample(java.lang.String)
	 */
	public float generateSample(String stateLabel) {
		// parse the label in order to extract range (lower and upper bounds);
  		Entry<Float, Float> lowerUpperBin = getStateIntervalParser().parseLowerUpperBin(stateLabel);
  		
  		// sample from triangular dist based on extracted range
  		if (lowerUpperBin != null ) {
  			if (lowerUpperBin.getKey() >= lowerUpperBin.getValue()) {
  				// this should also handle interval [0,0]
  				return lowerUpperBin.getKey();
  			}
  			// use uniform distribution if lower/upper bins are consistent
  			getLogger().debug("Sampling from uniform distribution. Lower = " 
  					+ lowerUpperBin.getKey() 
  					+ ", upper = " + lowerUpperBin.getValue());
  			
  			// sample uniformly from lower to upper bounds
  			float range = lowerUpperBin.getValue() - lowerUpperBin.getKey();
  			
  			return lowerUpperBin.getKey() + (new Random().nextFloat() * range);
  		}
  		
  		throw new RuntimeException("Could not extract reasonable upper/lower bounds from " + stateLabel + ". Extracted: " + lowerUpperBin);
  		
	}
	

	/* (non-Javadoc)
	 * @see unbbayes.datamining.discretize.IDiscretization#getName()
	 */
	public String getName() {
		return "Uniform distribution";
	}

	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.datamining.discretize.IDiscretization#getInstances()
	 */
	public InstanceSet getInstances() {
		return inst;
	}
	
	/**
	 * Set the instance set
	 * @param inst
	 * @see #getInstances()
	 */
	protected void setInstances(InstanceSet inst) {
		this.inst = inst;
	}

	/**
	 * @return the logger
	 */
	public Logger getLogger() {
		return logger;
	}

	/**
	 * @param logger the logger to set
	 */
	public void setLogger(Logger logger) {
		this.logger = logger;
	}

	/**
	 * @return the stateIntervalParser
	 */
	public IStateIntervalParser getStateIntervalParser() {
		return this.stateIntervalParser;
	}

	/**
	 * @param stateIntervalParser the stateIntervalParser to set
	 */
	public void setStateIntervalParser(IStateIntervalParser stateIntervalParser) {
		this.stateIntervalParser = stateIntervalParser;
	}

	/**
	 * @return listeners to be checked one-by-one in order
	 * (aka chain of responsibility) at
	 * {@link #transformAttribute(Attribute, int)}
	 * in order to generate a sample a float number
	 * from a state label.
	 * If nothing is specified, then {@link #generateSample(String)}
	 * will be used by default.
	 * @see unbbayes.datamining.discretize.sample.ISampler#getSamplerStateListeners()
	 */
	public List<ISamplerStateListener> getSamplerStateListeners() {
		return samplerStateListeners;
	}

	/**
	 * @param samplerStateListeners : 
	 * listeners to be checked one-by-one in order
	 * (aka chain of responsibility) at
	 * {@link #transformAttribute(Attribute, int)}
	 * in order to generate a sample a float number
	 * from a state label.
	 * If nothing is specified, then {@link #generateSample(String)}
	 * will be used by default.
	 * @see unbbayes.datamining.discretize.sample.ISampler#getSamplerStateListeners()
	 */
	public void setSamplerStateListeners(List<ISamplerStateListener> samplerStateListeners) {
		this.samplerStateListeners = samplerStateListeners;
	}

}
