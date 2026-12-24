package unbbayes.datamining.discretize.sample;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;

import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.datamanipulation.InstanceSet;
import unbbayes.util.IStateIntervalParser;

/**
 * Implementation of {@link ISamplerStateListener}
 * to be used to sample from a delegated object
 * if we are sampling from the last (largest) bins
 * in the attribute.
 * @author Shou Matsumoto
 */
public class LastBinSamplerListener implements ISamplerStateListener {

	private int lastIndexToSample = -1;	// negative is counted from end
	private int firstIndexToSample = -3;	// negative is counted from end
	private String attributeNamePattern = ".*";	
	/** {@link #getAttributeNamePattern()} as last compiled: it is checked once per row (#2617). */
	private Pattern compiledNamePattern;
	
	private Map<Attribute, String> otherAttributeConstraints = new HashMap<Attribute, String>();
	
	private Map<Attribute, List<String>> sortedStatesCache = new HashMap<Attribute, List<String>>();

	private ISampler samplerDelegator = null;

	private Logger logger = Logger.getLogger(getClass());
	
	/**
	 * Default constructor kept protected for easy extension
	 */
	protected LastBinSamplerListener() {}
	
	/**
	 * Constructor initializing fields
	 * @param delegator : calls to {@link #generateSample(String)} 
	 * and {@link #getStateIntervalParser()}
	 * will be delegated to this object
	 */
	public LastBinSamplerListener(ISampler delegator) {
		this.samplerDelegator = delegator;
	}

	/** 
	 * Supports state if it is the last bins 
	 * (when sorted in increasing order of numeric values of the upper bound of bins) 
	 * in the attribute.
	 * @see unbbayes.datamining.discretize.sample.ISamplerStateListener#supportsState(unbbayes.datamining.datamanipulation.Attribute, java.lang.String)
	 * @see #getSortedStates(Attribute)
	 */
	public boolean supportsState(Attribute attribute, String stateLabel, int dataIndex) {
		
		// extract float value of stateLabel
//		Entry<Float, Float> binStateLabel = getStateIntervalParser().parseLowerUpperBin(stateLabel);
//		if (binStateLabel == null) {
//			return false;
//		}
//		// use upper bin as numeric value of stateLabel
//		float stateLabelAsFloat = binStateLabel.getValue();
		
		// check if name of attribute is expected
		Pattern namePattern = compiledNamePattern;
		if (namePattern == null || !namePattern.pattern().equals(getAttributeNamePattern())) {
			namePattern = Pattern.compile(getAttributeNamePattern());
			compiledNamePattern = namePattern;
		}
		if (!namePattern.matcher(attribute.getAttributeName()).matches()) {
			return false;
		}
		
		// sort states
		List<String> sortedStates = getSortedStates(attribute);
		if (sortedStates == null || sortedStates.isEmpty()) {
			getLogger().warn("Could not sort nominal states/labels in attribute " + attribute);
			return false;
		}
		
		
		// search for 1st element in sorted state which is 
//		int stateIndex = -1;
//		for (int i = 0; i < sortedStates.size(); i++) {
//			String currentBin = sortedStates.get(i);
//			float currentLabelAsFloat = getStateIntervalParser().parseLowerUpperBin(currentBin).getValue();
//			
//		}
		
		// retrieve index of label
		int stateIndex = sortedStates.indexOf(stateLabel);
		if (stateIndex < 0) {
			getLogger().warn("Could not find state " + stateLabel + " in attribute " + attribute);
			return false;
		}
		
		// extract interval to consider 
		int indexBegin = getFirstIndexToSample();
		if (indexBegin < 0) {
			// if negative, count from end
			indexBegin += sortedStates.size();
		}
		int indexEnd = getLastIndexToSample();
		if (indexEnd < 0) {
			// if negative, count from end
			indexEnd += sortedStates.size();
		}
		
		if (indexBegin < 0 || indexBegin >= sortedStates.size()) {
			getLogger().warn("Invalid state index " + indexBegin + " to begin.");
			return false;
		}
		if (indexEnd < 0 || indexEnd >= sortedStates.size()) {
			getLogger().warn("Invalid state index " + indexEnd + " to end.");
			return false;
		}
		
		// check conditions on other attributes
		Map<Attribute, String> otherAttributeConstraints = getOtherAttributeConstraints();
		if (otherAttributeConstraints != null) {
			// extract data
			InstanceSet data = attribute.getInstanceSet();
			
			for (Entry<Attribute, String> entry : otherAttributeConstraints.entrySet()) {
				Attribute otherAttrib = entry.getKey();
				String expectedValue = entry.getValue();
				
				if (otherAttrib.isNominal() ) {
					if (!expectedValue.equalsIgnoreCase(data.getInstance(dataIndex).stringValue(otherAttrib))) {
						// current row does not match with expected value of this attribute
						return false;
					}
				} else if (otherAttrib.isNumeric()) {
					// compare number
					Float numericExpectedValue = null;
					try {
						numericExpectedValue = Float.parseFloat(expectedValue);
					} catch (Exception e) {
						// if expected value is not numeric, then it's different from data
						getLogger().warn(otherAttrib + " expected to be numeric, but found " + expectedValue, e);
						return false;
					}
					
					// if expected number is close enough, then consider them equal
					if (Math.abs(numericExpectedValue.floatValue() - data.getInstance(dataIndex).getValue(otherAttrib)) > 0.00005) {
						// current row does not match with expected value of this attribute
						return false;
					}
				} else {
					getLogger().warn("Unknown data found: " + otherAttrib + " expected to be " + expectedValue);
				}
				
			}
		}
		
		// return true if index is between the specified (inclusive)
		return indexBegin <= stateIndex && stateIndex <= indexEnd;
		
	}

	/**
	 * Sorts String states/labels ({@link Attribute#getDistinticNominalValues()}) 
	 * in attribute 
	 * @param attribute
	 * @return sorted String states/labels
	 * @see #getStateIntervalParser()
	 */
	@SuppressWarnings("unchecked")
	public List<String> getSortedStates(Attribute attribute) {
		
		// basic assertion
		if (attribute == null) {
			return Collections.EMPTY_LIST;
		}
		
		// the list to return
		List<String> ret = null;
		
		// retrieve from cache if present
		try {
			ret = getSortedStatesCache().get(attribute);
		} catch (Exception e) {
			getLogger().warn("Failed to retrieve cache", e);
			ret = null;
		}
		if (ret != null) {
			return ret;
		}
		
		// not in cache.
		
		// Check if we can sample this nominal attribute
		// BTW, subclasses can pre-populate cache if they want to customize for non-nominal attributes
		if (!attribute.isNominal()) {
			throw new IllegalArgumentException("This sampler cannot sample non-nominal attribute.");
		}
		
		// retrieve the values
		String[] nominalValues = attribute.getDistinticNominalValues();
		if (nominalValues == null) {
			throw new NullPointerException("Could not retrieve nominal values from attribute " + attribute);
		}
		
		// convert array to list and sort it
		ret = Arrays.asList(nominalValues);
		Collections.sort(ret, new Comparator<String>() {
			/**
			 * Returns a negative integer,
			 * zero, or a positive integer as the first argument is less than, equal
			 * to, or greater than the second.
			 */
			public int compare(String o1, String o2) {
				return Math.round(
						samplerDelegator.getStateIntervalParser().parseLowerUpperBin(o1).getValue().floatValue() 
						- samplerDelegator.getStateIntervalParser().parseLowerUpperBin(o2).getValue().floatValue()
					);
			}
		});
		
		
		// update cache
		try {
			getSortedStatesCache().put(attribute, ret);
		} catch (Exception e) {
			getLogger().warn("Failed to update cache", e);
		}
		
		return ret;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.datamining.discretize.sample.ISamplerStateListener#generateSample(java.lang.String)
	 */
	public float generateSample(String stateLabel) {
		ISampler samplerDelegator = getSamplerDelegator();
		if (samplerDelegator == null) {
			throw new IllegalStateException("Sampler was not properly initialized.");
		}
		return samplerDelegator.generateSample(stateLabel);
	}


	/**
	 * @return index in {@link #getSortedStates(Attribute)}
	 * to be considered in {@link #supportsState(Attribute, String)}.
	 * If the state/label is lower than or equal to this index,
	 * then {@link #getSortedStates(Attribute)} will return true.
	 * Negative values can be used to indicate 
	 * {@link List#size()} - index
	 * @see #getFirstIndexToSample()
	 */
	public int getLastIndexToSample() {
		return lastIndexToSample;
	}

	/**
	 * @param lastIndexToSample :
	 * index in {@link #getSortedStates(Attribute)}
	 * to be considered in {@link #supportsState(Attribute, String)}.
	 * If the state/label is lower than or equal to this index,
	 * then {@link #getSortedStates(Attribute)} will return true.
	 * Negative values can be used to indicate 
	 * {@link List#size()} - index
	 * @see #getFirstIndexToSample()
	 */
	public void setLastIndexToSample(int lastIndexToSample) {
		this.lastIndexToSample = lastIndexToSample;
	}

	/**
	 * @return index in {@link #getSortedStates(Attribute)}
	 * to be considered in {@link #supportsState(Attribute, String)}.
	 * If the state/label is greater than or equal to this index,
	 * then {@link #getSortedStates(Attribute)} will return true.
	 * Negative values can be used to indicate 
	 * {@link List#size()} - index
	 * @see #getLastIndexToSample()
	 */
	public int getFirstIndexToSample() {
		return firstIndexToSample;
	}

	/**
	 * @param firstIndexToSample :
	 * index in {@link #getSortedStates(Attribute)}
	 * to be considered in {@link #supportsState(Attribute, String)}.
	 * If the state/label is greater than or equal to this index,
	 * then {@link #getSortedStates(Attribute)} will return true.
	 * Negative values can be used to indicate 
	 * {@link List#size()} - index
	 * @see #getLastIndexToSample()
	 */
	public void setFirstIndexToSample(int firstIndexToSample) {
		this.firstIndexToSample = firstIndexToSample;
	}

	/**
	 * @return cache used in {@link #getSortedStates(Attribute)}
	 */
	public Map<Attribute, List<String>> getSortedStatesCache() {
		return sortedStatesCache;
	}

	/**
	 * @param sortedStatesCache :
	 * cache used in {@link #getSortedStates(Attribute)}
	 */
	protected void setSortedStatesCache(Map<Attribute, List<String>> sortedStatesCache) {
		this.sortedStatesCache = sortedStatesCache;
	}

	/**
	 * @return pattern of the states/labels to be considered
	 * in {@link #supportsState(Attribute, String)}
	 */
	public String getAttributeNamePattern() {
		return attributeNamePattern;
	}

	/**
	 * @param attributeNamePattern : pattern of the states/labels to be considered
	 * in {@link #supportsState(Attribute, String)}
	 */
	public void setAttributeNamePattern(String attributeNamePattern) {
		this.attributeNamePattern = attributeNamePattern;
	}


	/**
	 * @return the samplerDelegator
	 */
	public ISampler getSamplerDelegator() {
		return samplerDelegator;
	}

	/**
	 * @param samplerDelegator the samplerDelegator to set.
	 * Invokers should make sure 
	 */
	public void setSamplerDelegator(ISampler samplerDelegator) {
		this.samplerDelegator = samplerDelegator;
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
	 * @return trigger that will cause {@link #supportsState(Attribute, String, int)}
	 * to return false if an attribute specified  with this map
	 * does NOT have the specified state at current data index/row.
	 */
	public Map<Attribute, String> getOtherAttributeConstraints() {
		return otherAttributeConstraints;
	}

	/**
	 * @param otherAttributeConstraints :
	 * trigger that will cause {@link #supportsState(Attribute, String, int)}
	 * to return false if an attribute specified  with this map
	 * does NOT have the specified state at current data index/row.
	 */
	public void setOtherAttributeConstraints(
			Map<Attribute, String> otherAttributeConstraints) {
		this.otherAttributeConstraints = otherAttributeConstraints;
	}
	




}
