package unbbayes.datamining.discretize.sample;

import java.util.List;

import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.discretize.IDiscretization;
import unbbayes.util.IStateIntervalParser;

/**
 * Common interface of classes that will undo discretization
 * @author Shou Matsumoto
 */
public interface ISampler extends IDiscretization {
	
	/**
	 * @return
	 * Object to parse a state label into 2 numbers
	 * (interval).
	 */
	public IStateIntervalParser getStateIntervalParser();
	
	/**
	 * @param parser
	 * Object to parse a state label into 2 numbers
	 * (interval).
	 */
	public void setStateIntervalParser(IStateIntervalParser parser);
	

	/**
	 * @return listeners to be checked one-by-one in order
	 * (aka chain of responsibility) at
	 * {@link #transformAttribute(Attribute, int)}
	 * in order to generate a sample a float number
	 * from a state label.
	 * If nothing is specified, then implementations should
	 * specify a default.
	 */
	public List<ISamplerStateListener> getSamplerStateListeners();
	

	/**
	 * Template method to sample a value from a bin
	 * within the context of {@link #transformAttribute(Attribute, int)}.
	 * Subclasses may extend this method to customize
	 * the actual samplng method used in {@link #transformAttribute(Attribute, int)}
	 * @param stateLabel
	 * @return a numeric sample from state
	 */
	public float generateSample(String stateLabel);
	
}
