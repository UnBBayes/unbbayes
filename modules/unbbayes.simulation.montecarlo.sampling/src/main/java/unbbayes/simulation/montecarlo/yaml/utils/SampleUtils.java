package unbbayes.simulation.montecarlo.yaml.utils;

import java.security.SecureRandom;
import java.util.Arrays;


/**
 * This class is responsible to perform a set of statistical data generator
 * operations.
 * 
 * @author Alexandre B Barreto (adebarro@gmu.edu)
 * 
 * @deprecated use {@link unbbayes.util.distributions.samples.SampleUtils} instead.
 */
@Deprecated
public class SampleUtils {

	
	/**
	 * method @author Matti Virkkunen Generate N-1 random numbers between 0 and 1,
	 * add the numbers 0 and 1 themselves to the list, sort them, and take the
	 * differences of adjacent numbers.
	 *  * @param samplesSize defines a number of samples that method needs to return
	 * @return a float array with the samples generated using Normal Distribution
	 * @author Alexandre B Barreto (adebarro@gmu.edu)
	 * 
	 ****/
	public static float[] generateSamplesMV(int number_samples) {
		float[] result = new float[number_samples];
		float nresult[] = new float[number_samples];
		
		SecureRandom rand = new SecureRandom();
		
		if (number_samples==2) {
			nresult[0]=Math.abs(rand.nextFloat());
			nresult[1]=1-nresult[0];
		}
		
		else if (number_samples==3) {
			nresult[0]=Math.abs(rand.nextFloat());
			nresult[1]=Math.abs(rand.nextFloat())%(1-nresult[0]);
			nresult[2]=1-(nresult[0]+nresult[1]);
		}
		
		
		
		else {
			result[0] = 0;
			result[1] = 1;

			for (int i = 2; i < number_samples - 1; i++) {
				result[i] = Math.abs(rand.nextFloat());

			}

			Arrays.sort(result);

			
			float count = 0;
			for (int i = 0; i < number_samples - 1; i++) {
				nresult[i] = Math.abs(result[i] - result[i + 1]);
				count = count + nresult[i];
			}

			nresult[number_samples - 1] = 0;
		}

	

		

		return nresult;

	}

	public static String parseToString(float[] value) {
		String result = "";
		for (int i = 0; i < value.length; i++) {
			result = result + value[i] + ";";
		}

		return result.substring(0, result.length() - 1);
	}

	
}
