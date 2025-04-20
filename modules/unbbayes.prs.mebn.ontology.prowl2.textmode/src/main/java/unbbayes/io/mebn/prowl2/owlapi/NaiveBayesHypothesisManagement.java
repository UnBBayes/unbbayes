package unbbayes.io.mebn.prowl2.owlapi;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Random;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.GZIPNetIO;
import unbbayes.io.IdAwareCSVMultiEvidenceIO;
import unbbayes.io.LibDAIFactorGraphIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IOntologyIndividualGenerator;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.RandomEvidenceCSVGenerator;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * 
 * <h1>Naive-Bayes hypothesis management to keep the N most likely individuals
 * in an OWL file:</h1>
 * <p>
 * The program under test reads a tab/whitespace separated data file that
 * represents findings. This file has the names of nodes (features) of the naive
 * Bayes model (a classic BN model stored in the supported formats like: .net,
 * .xml, .dne, .gzip, etc.) in the 1st row, and the data/evidence in the other
 * rows. The 1st column indicate the instance/case ID. For example:
 * </p>
 * 
 * <pre>
 * ID	attrib1	attrib2	attrib3	attrib4
 * obj1	state1	true	state2	false
 * obj2	state2	false	state1	true
 * obj3	state4	false	state3	false
 * </pre>
 * <p>
 * The rows in the above file will be read individually as evidence to the
 * naiveBayes model and the probability of the non-evidence node (it's usually
 * the target/root node) will be considered in the next step.
 * </p>
 * <p>
 * This will also also read a separate OWL file and filter out the N
 * (user-specified number) top most probable individuals represented with the
 * IDs in the above tab/whitespace separated file. In other words, the
 * naive-bayes classifier will classify an ID with a give likelihood, and the
 * instances whose identifiers do not match with the N likely IDs will be
 * removed from the given OWL file. A new filtered OWL file will be generated as
 * a consequence.
 * </p>
 * 
 * @version 2025/04/06
 * @author cardialfly
 */
public class NaiveBayesHypothesisManagement implements Runnable {

	private IdAwareCSVMultiEvidenceIO idAwareEvidenceIO;

	private BaseIO netIO;

	private String pathOntologyToFilter;

	private String outputPath;

	private String pathNaiveBayes;

	private int stateToRead = 1;

	private int numIdsToPick = 10;

	private String rankingClass = ".*";

	private float probThreshold = 0f;

	private IOntologyIndividualGenerator individualGenerator;

	/**
	 * Use {@link #getInstance()} for public access.
	 */
	protected NaiveBayesHypothesisManagement() {
		// Auto-generated constructor stub
	}

	/**
	 * Invokes
	 * {@link #getInstance(String, String, String, String, int, int, String, float)}
	 * with some default values.
	 * 
	 * @param pathNaiveBayes       : path to the naive bayes model
	 * @param pathOntologyToFilter : path to the ontology containing individuals to
	 *                             filter by top 'N' IDs.
	 * @return
	 */
	public static NaiveBayesHypothesisManagement getInstance(String pathNaiveBayes, String pathEvidenceData,
			String pathOntologyToFilter) {
		return NaiveBayesHypothesisManagement.getInstance(pathNaiveBayes, pathOntologyToFilter, "./output.owl", 1, 10,
				".*", 0f);
	}

	/**
	 * Main constructor method initializing fields.
	 * 
	 * @param pathNaiveBayes       : path to the naive bayes model
	 * @param pathOntologyToFilter : path to the ontology containing individuals to
	 *                             filter by top 'N' IDs.
	 * @param outputPath           : pathOntologyToFilter with individuals filtered
	 *                             out.
	 * @param stateToRead          : which state in the target node of the naive
	 *                             bayes model we should read for probabilities.
	 * @param numIdsToPick         : The 'N' (i.e., how many individuals to retain).
	 * @param rankingClass         : only the individuals in this owl class (regex)
	 *                             will be considered.
	 * @param probThreshold        : probabilities below this value won't be
	 *                             considered when ranking and picking the top N
	 *                             most probable individuals' IDs.
	 * 
	 * @return a new instance of {@link NaiveBayesHypothesisManagement},
	 *         initializing fields.
	 */
	public static NaiveBayesHypothesisManagement getInstance(String pathNaiveBayes, String pathOntologyToFilter,
			String outputPath, int stateToRead, int numIdsToPick, String rankingClass, float probThreshold) {
		NaiveBayesHypothesisManagement ret = new NaiveBayesHypothesisManagement();
		ret.setPathNaiveBayes(pathNaiveBayes);
		ret.setPathOntologyToFilter(pathOntologyToFilter);
		ret.setOutputPath(outputPath);
		ret.setStateToRead(stateToRead);
		ret.setNumIdsToPick(numIdsToPick);
		ret.setRankingClass(rankingClass);
		ret.setProbThreshold(probThreshold);
		return ret;
	}

	/**
	 * <p>
	 * The main procedure implemented by this {@link Runnable} instance.
	 * </p>
	 * 
	 * <ol>
	 * 
	 * <li>Run an instance of {@link IOntologyIndividualGenerator}</li>
	 * 
	 * <li>Load the Naive Bayes file {@link #getPathNaiveBayes()} and evidence
	 * {@link #getPathEvidenceData()}</li>
	 * 
	 * <li>For each evidence, read the ID and the evidence.</li>
	 * 
	 * <li>Propagate the evidence and stores the probability of the target node. The
	 * target node will be the 1st non-evidence root node. If no root node is
	 * provided, then it's the 1st non-evidence node. If all nodes are evidence
	 * nodes, then it will simply return the 1st root node. The state to read for
	 * its marginal probability is {@link #getStateToRead()}.</li>
	 * 
	 * <li>Generate a ranking of IDs by the marginal probability read (descendant
	 * order). Probabilities below a threshold {@link #getProbThreshold()} will be
	 * ignored in this ranking. This ranking will be organized by class/category
	 * </li>
	 * 
	 * <li>Pick the top N ({@link #getNumIdsToPick()}) IDs to retain</li>
	 * 
	 * <li>Read the base ontology to filter
	 * ({@link #getPathOntologyToFilter()})</li>
	 * 
	 * <li>Remove the individuals not in the top N in the ranking. Only those
	 * individuals of the OWL class whose names match with
	 * {@link #getRankingClass()} will be considered.</li>
	 * 
	 * <li>Save the resulting ontology in {@link #getOutputPath()}</li>
	 * 
	 * </ol>
	 */
	@Override
	public void run() {

		// Load the Naive Bayes file getPathNaiveBayes()

		File bnFile = new File(getPathNaiveBayes());
		if (!bnFile.exists()) {
			// wrap to an unchecked exception
			throw new UncheckedIOException(new IOException("File not found: " + getPathNaiveBayes()));
		}
		// the file must contain a valid probabilistic network (BN)
		ProbabilisticNetwork net = null;
		try {
			Graph graph = getNetIO().load(bnFile);
			if (graph instanceof ProbabilisticNetwork) {
				net = (ProbabilisticNetwork) graph;
			} else {
				Debug.println(getClass(), "Could not convert network to " + ProbabilisticNetwork.class.getSimpleName()
						+ ". Graph was '" + graph + "', I/O component was '" + getNetIO() + "', file was: " + bnFile);
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to load Naive Bayes model at: " + bnFile, e);
		}
		if (net == null) {
			throw new UncheckedIOException(new IOException("The model specified in the file must be a "
					+ ProbabilisticNetwork.class.getSimpleName() + ". File = " + bnFile));
		}

		// make sure the individuals generator can refer to the network we just loaded
		getIndividualGenerator().setNet(net);

		// load the input ontology for the generator
		try {
			getIndividualGenerator().setInputSpecification(new FileInputStream(new File(getPathOntologyToFilter())));
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to load input ontology: " + getPathOntologyToFilter(), e);
		}

		// generate the test evidence and store as temp file
		File tempEvidenceFile = null;
		try {
			tempEvidenceFile = File.createTempFile(getClass().getSimpleName(), ".evidence.txt");
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to create temp file for evidence...", e);
		}
		Debug.println(getClass(), "Generating individuals and saving to: " + tempEvidenceFile);
		try (FileWriter writer = new FileWriter(tempEvidenceFile)) {
			writer.write(getIndividualGenerator().call());
		} catch (Exception e) {
			throw new UnsupportedOperationException("Failed to write individuals in temp file: " + tempEvidenceFile, e);
		}

		// Parse the evidence
		try {
			getIdAwareEvidenceIO().loadEvidences(tempEvidenceFile, net);
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to load temporary evidence file: " + tempEvidenceFile, e);
		}
		
		// compile the network with Junction Tree
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNet(net);
		algorithm.run();

		// 2.For each evidence, read the ID and the evidence.
		for (Map<String, String> evidence : getIdAwareEvidenceIO().getLastEvidenceRead(net)) {
			String id = evidence.get("ID");
			String className = evidence.get("CLASS");

			// 3.Propagate the evidence and stores the probability of the target node.
			// The target node will be the 1st non-evidence root node. If no root node
			// is provided, then it's the 1st non-evidence node. If all nodes are
			// evidence nodes, then it will simply return the 1st root node. The state to
			// read for its marginal probability is getStateToRead().
			
			// TODO;
			
			// remove evidence (prepare for next iteration)
			algorithm.reset();
		}


		// 4.Generate a ranking of IDs by the marginal probability read
		// (descendant order). Probabilities below a threshold getProbThreshold() will
		// be ignored in this ranking. This ranking will be organized by class/category

		// 5.Pick the top N (getNumIdsToPick()) IDs to retain

		// 6.Read the base ontology to filter(getPathOntologyToFilter())

		// 7.Remove the individuals not in the top N in the ranking. Only
		// those individuals of the OWL class whose names match with getRankingClass()
		// will be considered.

		// 8.Save the resulting ontology in getOutputPath()

	}

	/**
	 * @return the object responsible for reading the evidence for the naive bayes
	 *         model.
	 */
	public synchronized IdAwareCSVMultiEvidenceIO getIdAwareEvidenceIO() {
		if (idAwareEvidenceIO == null) {
			// Lazy-loading
			try {
				idAwareEvidenceIO = IdAwareCSVMultiEvidenceIO.getInstance();
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to initialize 'IdAwareCSVMultiEvidenceIO'", e);
			}
		}
		return idAwareEvidenceIO;
	}

	/**
	 * @param idAwareEvidenceIO : the object responsible for reading the evidence
	 *                          for the naive bayes model.
	 */
	public synchronized void setIdAwareEvidenceIO(IdAwareCSVMultiEvidenceIO idAwareEvidenceIO) {
		this.idAwareEvidenceIO = idAwareEvidenceIO;
	}

	/**
	 * @return the netIO
	 */
	public synchronized BaseIO getNetIO() {

		if (netIO == null) {
			// Lazy-loading

			// prepare an I/O object which delegates to NetIO or DneIO or XMLBIFIO
			// accordingly to file extension
			FileExtensionIODelegator io = FileExtensionIODelegator.newInstance();

			// Add support for .net (Hugin NET specification) format
//			io.getDelegators().add(new NetIO());
			// CountCompatibleNetIO extends NetIO and supports CPT of dirichlet counts too.
			io.getDelegators().add(new CountCompatibleNetIO());
			// The following can read a GZIP-compressed NET format.
			io.getDelegators().add(new GZIPNetIO());

			// add support for other classic BN formats too
			io.getDelegators().add(new DneIO());
			io.getDelegators().add(new XMLBIFIO());
			io.getDelegators().add(new LibDAIFactorGraphIO());

			// set the I/O object
			netIO = io;
		}

		return netIO;

	}

	/**
	 * @param netIO the netIO to set
	 */
	public synchronized void setNetIO(BaseIO netIO) {
		this.netIO = netIO;
	}

	/**
	 * @return path to the ontology to filter.
	 */
	public String getPathOntologyToFilter() {
		return pathOntologyToFilter;
	}

	/**
	 * @param pathOntologyToFilter the pathOntologyToFilter to set
	 */
	public void setPathOntologyToFilter(String pathOntologyToFilter) {
		this.pathOntologyToFilter = pathOntologyToFilter;
	}

	/**
	 * @return the pathNaiveBayes
	 */
	public String getPathNaiveBayes() {
		return pathNaiveBayes;
	}

	/**
	 * @param pathNaiveBayes the pathNaiveBayes to set
	 */
	public void setPathNaiveBayes(String pathNaiveBayes) {
		this.pathNaiveBayes = pathNaiveBayes;
	}

	/**
	 * @return the outputPath
	 */
	public String getOutputPath() {
		return outputPath;
	}

	/**
	 * @param outputPath the outputPath to set
	 */
	public void setOutputPath(String outputPath) {
		this.outputPath = outputPath;
	}

	/**
	 * @return the index of the state to read the probabilities to generate a
	 *         ranking of likelihood.
	 */
	public int getStateToRead() {
		return stateToRead;
	}

	/**
	 * @param stateToRead : the index of the state to read the probabilities to
	 *                    generate a ranking of likelihood.
	 */
	public void setStateToRead(int stateToRead) {
		this.stateToRead = stateToRead;
	}

	/**
	 * @return the top N IDs in the probability ranking will be kept and the others
	 *         will be filtered out at {@link #run()}. This method returns N.
	 */
	public int getNumIdsToPick() {
		return numIdsToPick;
	}

	/**
	 * @param numIdsToPick : this is the 'N' in the top 'N' IDs in the probability
	 *                     ranking will be kept and the others will be filtered out
	 *                     at {@link #run()}.
	 */
	public void setNumIdsToPick(int numIdsToPick) {
		this.numIdsToPick = numIdsToPick;
	}

	/**
	 * @return probabilities below this threshold will be ignored in the ranking of
	 *         {@link #run()}.
	 */
	public float getProbThreshold() {
		return probThreshold;
	}

	/**
	 * @param probThreshold : probabilities below this threshold will be ignored in
	 *                      the ranking of {@link #run()}.
	 */
	public void setProbThreshold(float probThreshold) {
		this.probThreshold = probThreshold;
	}

	/**
	 * @return a regex specifying the category (OWL class) in which the ranking of
	 *         IDs of individuals will be created and separated. So, {@link #run()}
	 *         will not create a ranking of all individuals, but only those matching
	 *         with the OWL class specified by this attribute.
	 * 
	 */
	public String getRankingClass() {
		return rankingClass;
	}

	/**
	 * @param rankingClass : a regex specifying the category (OWL class) in which
	 *                     the ranking of IDs of individuals will be created and
	 *                     separated. So, {@link #run()} will not create a ranking
	 *                     of all individuals, but only those matching with the OWL
	 *                     class specified by this attribute.
	 */
	public void setRankingClass(String rankingClass) {
		this.rankingClass = rankingClass;
	}

	/**
	 * @return the generator responsible for automatically instantiating individuals
	 *         for the hypothesis test.
	 */
	public synchronized IOntologyIndividualGenerator getIndividualGenerator() {
		if (individualGenerator == null) {
			individualGenerator = RandomEvidenceCSVGenerator.getInstance(null, new Random(System.currentTimeMillis()));
		}
		return individualGenerator;
	}

	/**
	 * @param individualGenerator : the generator responsible for automatically
	 *                            instantiating individuals for the hypothesis test.
	 */
	public synchronized void setIndividualGenerator(IOntologyIndividualGenerator individualGenerator) {
		this.individualGenerator = individualGenerator;
	}

}
