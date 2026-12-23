/**
 * 
 */
package unbbayes.simulation.montecarlo.io;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;

import unbbayes.simulation.montecarlo.sampling.IRealSampler;

/**
 * Samples real number data
 * @author Shou Matsumoto
 * @see IRealSampler
 */
public class NumberMonteCarloIO {


	private File file = null;
	
	private IRealSampler sampler;

	
	/**
	 * @param sampler : data from {@link IRealSampler#getSampledNumbersMatrix()}
	 * will be stored. Attribute names will be extracted from
	 * {@link IRealSampler#getAttributeNames()}
	 * @@param sampledAttributeOrder
	 *            The order the nodes were sampled.
	 * @throws IOException
	 */
	public NumberMonteCarloIO(IRealSampler sampler) {
		this.sampler = sampler;
	}

	/**
	 * Creates a txt file with the sampled states from the simulation.
	 * @see #getSampler()
	 * @see #getFile()
	 */
	public void makeFile(boolean writeHeader) {
		
		// get the order of nodes that were used for sampling
		List<String> sampledAttributeOrder = getSampler().getAttributeNames();
		
		// prepare print stream
		PrintStream ps;
		try {
			ps = new PrintStream(new java.io.BufferedOutputStream(new FileOutputStream(getFile())));	// buffered: one write per row was most of a sampling test's time (#2694)
		} catch (FileNotFoundException e) {
			throw new RuntimeException(e);
		}
		
		if (writeHeader) {
			// print header
			makeFirstLine(ps, sampledAttributeOrder);
		}
		
		// print data matrix
		float[][] matrix = getSampler().getSampledNumbersMatrix();
		for (int row = 0; row < matrix.length; row++) {
			for (int attribIndex = 0; attribIndex < matrix[row].length; attribIndex++) {
				ps.print(matrix[row][attribIndex]);
				if (attribIndex != matrix[row].length - 1) {
					ps.print('\t');
				} else {
					ps.println();
				}
			}
		}
		
		ps.close();
	}

	/**
	 * Template method for printing the header
	 * @param ps
	 * @param desiredAttributeOrder
	 */
	protected void makeFirstLine(PrintStream ps, List<String> desiredAttributeOrder) {
		for (int i = 0; i < desiredAttributeOrder.size(); i++) {
			String attrib = desiredAttributeOrder.get(i);
			ps.print(attrib);
			if (i != desiredAttributeOrder.size() - 1) {
				ps.print('\t');
			} else {
				ps.println();
			}
		}
	}

	/**
	 * @return file the file to set
	 */
	public File getFile() {
		return file;
	}


	/**
	 * @param file the file to set
	 */
	public void setFile(File file) {
		this.file = file;
	}


	/**
	 * @return the sampler
	 */
	public IRealSampler getSampler() {
		return sampler;
	}

	/**
	 * @param sampler the sampler to set
	 */
	public void setSampler(IRealSampler sampler) {
		this.sampler = sampler;
	}

}
