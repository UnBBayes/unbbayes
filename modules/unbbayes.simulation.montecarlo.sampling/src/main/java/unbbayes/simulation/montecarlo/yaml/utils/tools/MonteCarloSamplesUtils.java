package unbbayes.simulation.montecarlo.yaml.utils.tools;

import java.io.File;
import java.io.IOException;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.io.MonteCarloIO;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
* This class is responsible to receive a Bayesian Network and
* generate a set of samples using Monte Carlo algorithm.
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class MonteCarloSamplesUtils {

	/**
	 * This method generate a set of samples using a BN as input and the number of iterations
	 * @param net BN
	 * @param samplesName name of sample file (output)
	 * @param sampleDestFolder folder where the sample file will be saved
	 * @param numberOfTrials - number of trials (@see MV algorithm)
	 * @return true if the file was generated.
	 */
	public static boolean generateSamples(ProbabilisticNetwork net, String samplesName, String sampleDestFolder,
			int numberOfTrials) {
		MatrixMonteCarloSampling sampler = new MatrixMonteCarloSampling();
		sampler.start(net, numberOfTrials, Long.MAX_VALUE);

		String directory = sampleDestFolder + samplesName + "/";
		File dir = new File(directory);
		if (dir.exists() == false) {
			dir.mkdirs();
		}

		String fullName = directory + samplesName + ".txt";

		File outFile = new File(fullName);

		try {
			outFile.createNewFile();
			@SuppressWarnings("deprecation")
			MonteCarloIO io = new MonteCarloIO(sampler.getSampledStatesMatrix());
			io.setFile(outFile);
			io.makeFile(sampler.getSamplingNodeOrderQueue());
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}

		if (outFile.exists()) {
			System.out.println("Generated samples in :" + fullName);
			return true;
		}

		else
			return false;

	}

}
