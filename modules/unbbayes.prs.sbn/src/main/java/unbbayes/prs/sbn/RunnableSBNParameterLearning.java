package unbbayes.prs.sbn;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * This is a class that runs the {@link TextModeLearningToolkit} and
 * {@link TextModeConstructionController}
 * 
 * @author Shou Matsumoto
 *
 */
public class RunnableSBNParameterLearning implements Runnable {

	private static Logger logger = LoggerFactory.getLogger(RunnableSBNParameterLearning.class);

	private NetworkStructureDataTransferObject netStructure;
	private TrainingDataTransferObject trainingData;

	private Graph trainedNet = null;

	/**
	 * Default constructor.
	 * 
	 * Use {@link #getInstance()} for public access.
	 */
	protected RunnableSBNParameterLearning() {
	}

	/**
	 * Default constructor method initializing fields
	 * 
	 * @param netStructure : a data transfer object that represents the network
	 *                     structure to be used as input for the SBN parameter
	 *                     learning.
	 * @param trainingData : a tab-separated training data. The 1st row should be
	 *                     the header (names of random variables), and the other
	 *                     rows should be the data entries (names of states of
	 *                     nodes).
	 * 
	 * @return a new instance of {@link RunnableSBNParameterLearning}
	 */
	public static RunnableSBNParameterLearning getInstance(NetworkStructureDataTransferObject netStructure,
			TrainingDataTransferObject trainingData) {
		RunnableSBNParameterLearning ret = new RunnableSBNParameterLearning();
		ret.setNetStructure(netStructure);
		ret.setTrainingData(trainingData);
		return ret;
	}

	@Override
	public void run() {

		logger.debug("Starting the parameter learning...");
		setTrainedNet(null);

		logger.debug("Retrieving the network structure to use in the parameter learning...");
		NetworkStructureDataTransferObject netStructureDTO = getNetStructure();
		if (netStructureDTO == null) {
			throw new IllegalStateException(
					"No network structure was provided. Please call #setNetStructure(NetworkStructureDataTransferObject)");
		}
		Graph graph = netStructureDTO.getNetwork();
		if (!(graph instanceof ProbabilisticNetwork)) {
			throw new IllegalArgumentException("Current implementation requires the network to be a subclass of '"
					+ ProbabilisticNetwork.class + "'. Obtained: " + ((graph == null) ? null : (graph.getClass())));
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		logger.debug("Obtained the network structure: {}", net);

		logger.debug("Retrieving the training data...");
		TrainingDataTransferObject trainingDTO = getTrainingData();
		if (trainingDTO == null) {
			throw new IllegalStateException(
					"No training data was provided. Please call #setTrainingData(TrainingDataTransferObject)");
		}

		logger.debug("Starting the training process");
		try (InputStream data = trainingDTO.getData()) {

			// intantiate controller and learning toolkit
			TextModeConstructionController controller = new TextModeConstructionController(data,
					(ProbabilisticNetwork) graph);
			TextModeLearningToolkit learningKit = new TextModeLearningToolkit((ProbabilisticNetwork) graph,
					controller.getVariablesList());

			// initialize data in learning toolkit
			learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
					controller.getCaseNumber(), controller.isCompacted());

			// do not perform structure learning
			learningKit.buildNet(false);

			// perform parameter learning
			learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
					controller.getRepeatingRows(), controller.getCaseNumber());

			// retrieve the learned model
			ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();
			setTrainedNet(learnedNet);

		} catch (IOException e) {
			throw new UncheckedIOException("The parameter learning has failed...", e);
		}
	}

	/**
	 * @return a data transfer object that represents the network structure to be
	 *         used as input for the SBN parameter learning.
	 */
	public NetworkStructureDataTransferObject getNetStructure() {
		return netStructure;
	}

	/**
	 * @param netStructure : a data transfer object that represents the network
	 *                     structure to be used as input for the SBN parameter
	 *                     learning.
	 */
	public void setNetStructure(NetworkStructureDataTransferObject netStructure) {
		this.netStructure = netStructure;
	}

	/**
	 * @return a tab-separated training data. The 1st row should be the header
	 *         (names of random variables), and the other rows should be the data
	 *         entries (names of states of nodes).
	 */
	public TrainingDataTransferObject getTrainingData() {
		return trainingData;
	}

	/**
	 * @param trainingData : a tab-separated training data. The 1st row should be
	 *                     the header (names of random variables), and the other
	 *                     rows should be the data entries (names of states of
	 *                     nodes).
	 */
	public void setTrainingData(TrainingDataTransferObject trainingData) {
		this.trainingData = trainingData;
	}

	/**
	 * @return the trained network
	 * @see #run()
	 */
	public Graph getTrainedNet() {
		return trainedNet;
	}

	/**
	 * @param trainedNet : the trained network
	 * @see #run()
	 */
	protected void setTrainedNet(Graph trainedNet) {
		this.trainedNet = trainedNet;
	}

	/**
	 * Common interface for retrieving the network structure to
	 * {@link RunnableSBNParameterLearning}
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	public interface NetworkStructureDataTransferObject {

		/**
		 * @return a {@link Graph} object containing the nodes and arcs that specifies
		 *         the network structure to be used as an input for the parameter
		 *         learning.
		 */
		public Graph getNetwork();
	}

	/**
	 * Common interface for retrieving the training data for
	 * {@link RunnableSBNParameterLearning}
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	public interface TrainingDataTransferObject {

		/**
		 * @return the training data file.
		 * 
		 * @see TextModeConstructionController#TextModeConstructionController(java.io.InputStream,
		 *      unbbayes.prs.bn.ProbabilisticNetwork)
		 */
		public InputStream getData();
	}

}
