package unbbayes.learning.preprocessor;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Common interface for preprocessors of data that runs before
 * {@link unbbayes.prs.sbn.Main}.
 * 
 * Empty constructor required by subclasses, for instantiation by reflection.
 * 
 * @author Shou Matsumoto
 * 
 * @see unbbayes.prs.sbn.Main#main(String[])
 */
public interface DataPreprocessor {

	/**
	 * Processes some input training data (given a network structure file -- .net)
	 * and writes to output path.
	 * 
	 * @param networkPath   : path to the network structure file (for
	 *                      verification/consistency). For instance, this can be a
	 *                      .net file.
	 * @param inputDataPath : the path to the data for parameter learning. It's the
	 *                      data that will be preprocessed.
	 * @param outputPath    : the path where the result will be written to.
	 * 
	 * @throws IOException
	 */
	public abstract void process(Path networkPath, Path inputDataPath, Path outputPath) throws IOException;

}
