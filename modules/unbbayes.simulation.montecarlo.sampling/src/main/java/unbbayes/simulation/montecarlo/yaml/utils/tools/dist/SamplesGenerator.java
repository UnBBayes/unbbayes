package unbbayes.simulation.montecarlo.yaml.utils.tools.dist;


import org.apache.commons.math3.distribution.NormalDistribution;

/**
* This class is responsible to perform a set of statistical data generator operations.
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class SamplesGenerator {
	
	/**
	 * This method generate a set of float samples.
	 * @param samplesSize defines a number of samples that method needs to return 
	 * @return a float array with the samples generated using Normal Distribution
	 * @author Alexandre B Barreto (adebarro@gmu.edu)
	 */
	public static float [] getNormalSamples (int samplesSize) {
		float [] samples = new float[samplesSize];
		//long seed = System.currentTimeMillis(); 
		NormalDistribution dist = new NormalDistribution(0.5,0.4);
		double [] samplesD = dist.sample(samplesSize);
		float count_param =1.0f;
		float sum =0f;
		for (int i=0; i<samplesD.length-1;i++) {
			samples [i]=(float)(samplesD[i]%count_param);
			
			if (samples[i]<0)
				samples[i]=samples[i]*(-1);
			
			count_param  = count_param-samples[i];
			sum = sum + samples[i];
		}
		
		samples[samplesD.length-1]=1.0f - sum;
		
		return samples;

	}
	
	
}
