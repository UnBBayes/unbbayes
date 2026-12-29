package unbbayes.prm.controller.prm;

import unbbayes.prm.model.AggregateFunctionName;
import unbbayes.prm.view.resources.Texts;

/**
 * 
 * @author David Saldaña
 * 
 */
public class AggregateFunction {

	/**
	 * Combines the values of all the parents of one dependency at once. Two at a time, as before #4648, a mean of three
	 * or more was not their average: the last one weighed a half.
	 *
	 * @param af the aggregate function
	 * @param values one value for each parent, in no particular order
	 * @return the mean, minimum, maximum or sum of the values; the only value, if there is one
	 * @throws Exception if there are several values to subtract: the parents have no order, so the difference would
	 *                   have none of its own
	 */
	public static float combine(AggregateFunctionName af, float[] values) throws Exception {
		if (values.length == 1) {
			return values[0];
		}
		if (af == AggregateFunctionName.subtract) {
			throw new Exception(Texts.get("subtractManyParents"));
		}
		float value = values[0];
		for (int i = 1; i < values.length; i++) {
			// the mean is the sum, divided at the end
			value = calculate(af == AggregateFunctionName.mean ? AggregateFunctionName.add : af, value, values[i]);
		}
		return af == AggregateFunctionName.mean ? value / values.length : value;
	}

	public static float calculate(AggregateFunctionName af, float num1,
			float num2) throws Exception {			
		
		switch (af) {
		// case mode:
		// break;
		case min:
			return Math.min(num1, num2);
		case max:
			return Math.max(num1, num2);
		case mean:
			return (num1 + num2) / 2;
			// case median:
			// return (num1 + num2) / 2;
		case add:
			return num1 + num2;
		case subtract:
			return num1 - num2;
		default:
			throw new Exception("Unsupported aggregate function");
		}
	}
}
