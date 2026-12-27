package unbbayes.io.mebn.prowl2.owlapi;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collector;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;
import org.semanticweb.owlapi.model.parameters.ChangeApplied;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerFactory;
import org.semanticweb.owlapi.util.OWLEntityRemover;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.GZIPNetIO;
import unbbayes.io.IdAwareCSVMultiEvidenceIO;
import unbbayes.io.LibDAIFactorGraphIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IOntologyIndividualGenerator;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.RandomEvidenceCSVGenerator;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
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
 * instances that it has classified, but that are not among the N likely ones of
 * their class, will be removed from the given OWL file. Instances that it hasn't
 * classified stay. A new filtered OWL file will be generated as a consequence.
 * </p>
 * <p>
 * An individual whose findings contradict each other has no probability, so it
 * takes no place in the ranking. It stays in the ontology, and a message on the
 * error output names it at the end. The new ontology can therefore have more than
 * N individuals of a class: the N ranked ones and those without a probability
 * (#4240).
 * </p>
 * <p>
 * Each individual is judged once, in the class that its row of the data names. The
 * ranking of another class never removes it, neither that of a class above nor
 * that of a second class of the individual. So a class can have more than N
 * individuals when those of the classes below it are counted. An individual without
 * a row isn't judged at all: it stays, and the message names it (#4253).
 * </p>
 * 
 * @version 2025/04/06
 * @author cardialfly
 */
public class NaiveBayesHypothesisManagement implements Runnable {

	/** How many individuals without evidence the message names. The others are only counted. */
	private static final int MAX_NAMES_WITHOUT_EVIDENCE = 20;

	private IdAwareCSVMultiEvidenceIO idAwareEvidenceIO;

	private BaseIO netIO;

	private String pathOntologyToFilter;

	private String outputPath;

	private String pathNaiveBayes;

	/** Default: 1 means "true" in boolean variables. */
	private int stateToRead = 1;

	private int numIdsToPick = 10;

	private String rankingClassNameRegex = null;

	private float probThreshold = 0f;

	private IOntologyIndividualGenerator individualGenerator;

	private OWLReasonerFactory reasonerFactory;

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
	public static NaiveBayesHypothesisManagement getInstance(String pathNaiveBayes, String pathOntologyToFilter) {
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
		ret.setRankingClassNameRegex(rankingClass);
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
	 * its marginal probability is {@link #getStateToRead()}. An individual whose
	 * findings can't all be true, or are too improbable to calculate with, has no
	 * such probability: it isn't ranked, and it is never removed. That isn't the same
	 * as a probability of 0, which is ranked like any other.</li>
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
	 * <li>Remove the individuals not in the top N in the ranking of their own class,
	 * the one in the evidence. If nobody in a class reaches the threshold, all its
	 * individuals with a probability are removed. Only those individuals of the OWL
	 * class whose names match with {@link #getRankingClassNameRegex()} will be
	 * considered.</li>
	 * 
	 * <li>Save the resulting ontology in {@link #getOutputPath()}</li>
	 * 
	 * <li>Write one message on the error output, if there is something to say. It names
	 * the individuals without a probability, those without evidence, and the classes in
	 * which nobody reached the threshold.</li>
	 * 
	 * </ol>
	 * 
	 * @throws IllegalStateException if there are individuals to rank, but none of them
	 *                               has a probability. No file is written then.
	 * 
	 * @see #getOWLOntology(String)
	 * @see #getReasonerFactory()
	 * @see #loadSimpleBayesNetModel(String)
	 * @see #getIndividualGenerator()
	 * @see #getIdAwareEvidenceIO()
	 * @see JunctionTreeAlgorithm
	 * @see #insertAllEvidence(ProbabilisticNetwork, Map)
	 * @see #getCurrentTargetNode(ProbabilisticNetwork)
	 * @see #generateClassNameToIDRanking(Map, Map, String, float, int)
	 * @see #describeUnrankedIndividuals(Map)
	 * @see #getOWLOntology(String)
	 */
	@Override
	public void run() {

		// Load the Naive Bayes file getPathNaiveBayes()
		ProbabilisticNetwork net = null;
		try {
			net = this.loadSimpleBayesNetModel(getPathNaiveBayes());
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to load network at: " + getPathNaiveBayes(), e);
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

		// Keep track of posterior marginal probabilities for each ID.
		Map<String, Float> idToProbMap = new HashMap<>();

		// The individuals without a probability, in the order of the evidence, and why they have none (#4240).
		Map<String, ImpossibleEvidenceException> unranked = new LinkedHashMap<>();

		// Keep track of the class name of each individual's ID.
		Map<String, String> idToClassNameMap = new HashMap<>();

		// 2.For each evidence, read the ID and the evidence.
		for (Map<String, String> evidence : getIdAwareEvidenceIO().getLastEvidenceRead(net)) {

			// extract the ID and the class
			String id = evidence.get("ID");
			String className = evidence.get("CLASS");
			// keep track of ID and its class...
			idToClassNameMap.put(id, className);

			// Insert all the evidence at once
			// (hard evidence can be inserted all at once).
			this.insertAllEvidence(net, evidence);

			// 3. Propagate the evidence
			algorithm.propagate();

			try {
				// propagate() leaves zeros when there is no answer for the findings. Without this check
				// they would be read as a real probability of 0 (#4240).
				JunctionTreeAlgorithm.checkEvidence(algorithm);

				// Extract and store the posterior probability of the target node.

				// Find the target node (non-evidence root node).
				ProbabilisticNode target = this.getCurrentTargetNode(net);

				// Keep track of posterior marginal probability of target node (and its ID).
				idToProbMap.put(id,
						// The state to read for its marginal probability is getStateToRead().
						target.getMarginalAt(getStateToRead()));
			} catch (ImpossibleEvidenceException e) {
				unranked.put(id, e);
			}

			// Remove evidence, to prepare for next iteration.
			algorithm.reset();
		}

		// Without any probability there is no ranking, and the output would only be a copy of the input.
		if (!unranked.isEmpty() && idToProbMap.keySet().stream()
				.noneMatch(id -> isClassToRank(idToClassNameMap.get(id), getRankingClassNameRegex()))
				&& unranked.keySet().stream()
						.anyMatch(id -> isClassToRank(idToClassNameMap.get(id), getRankingClassNameRegex()))) {
			throw new IllegalStateException("No individual can be ranked, so no ontology was written to '"
					+ getOutputPath() + "'. " + (isOldOutputThere() ? "The file that is there is from an earlier run. " : "")
					+ describeUnrankedIndividuals(unranked));
		}

		// 4.Generate a ranking of IDs...
		// This ranking will be organized by class/category

		Map<String, List<String>> classNameToIDRanking = this.generateClassNameToIDRanking(
				// Mapping from ID to its posterior marginal probability (to rank)
				idToProbMap,
				// Mapping from ID to its class name.
				idToClassNameMap,
				// Only those individuals of the OWL class whose names match with
				// getRankingClassNameRegex() will be considered.
				// Empty/null shall disable this filter.
				getRankingClassNameRegex(),
				// Probabilities below this threshold will be ignored.
				getProbThreshold(),
				// Pick the top N (getNumIdsToPick()) IDs to retain:
				getNumIdsToPick());

		// 6.Read the base ontology to filter(getPathOntologyToFilter())
		OWLOntology ontology = this.getOWLOntology(getPathOntologyToFilter());

		// 7.Remove the individuals not in the ranking of their own class. The other classes
		// of an individual don't count (#4253).
		Set<String> idsToRemove = idToProbMap.keySet().stream()
				// An ID can have two rows in the evidence. If one of them is a contradiction, it stays (#4240).
				.filter(id -> !unranked.containsKey(id))
				.filter(id -> isClassToRank(idToClassNameMap.get(id), getRankingClassNameRegex()))
				.filter(id -> !classNameToIDRanking.getOrDefault(idToClassNameMap.get(id), Collections.emptyList()).contains(id))
				.collect(Collectors.toSet());
		this.removeIndividuals(ontology, idsToRemove);

		// 8.Save the resulting ontology in getOutputPath()
		this.saveOntology(ontology, getOutputPath());

		// 9.Say what the user can't see in the output.
		List<String> messages = new ArrayList<>();
		if (!unranked.isEmpty()) {
			messages.add("These individuals have no place in the ranking and stay in the ontology '" + getOutputPath()
					+ "', in addition to the " + getNumIdsToPick() + " best of each class. "
					+ describeUnrankedIndividuals(unranked));
		}
		Set<String> withoutEvidence = this.getIndividualsWithoutEvidence(ontology, idToClassNameMap.keySet());
		if (!withoutEvidence.isEmpty()) {
			// With evidence for a part of a large ontology there can be thousands: name only the first ones.
			int more = withoutEvidence.size() - MAX_NAMES_WITHOUT_EVIDENCE;
			messages.add("Individuals without evidence: " + withoutEvidence.size()
					+ ". Their class is ranked, but the evidence has no row for them. They stay in the ontology:"
					+ toLines(withoutEvidence.stream().limit(MAX_NAMES_WITHOUT_EVIDENCE).collect(Collectors.toList()))
					+ (more > 0 ? System.lineSeparator() + "  and " + more + " more" : ""));
		}
		// A class with a probability but without a ranking: everybody was below the threshold.
		Set<String> belowThreshold = idToProbMap.keySet().stream().map(idToClassNameMap::get)
				.filter(name -> isClassToRank(name, getRankingClassNameRegex()) && !classNameToIDRanking.containsKey(name))
				.collect(Collectors.toCollection(TreeSet::new));
		if (!belowThreshold.isEmpty()) {
			messages.add("Nobody in these classes reaches the threshold of " + getProbThreshold()
					+ ", so all their individuals with a probability were removed:" + toLines(belowThreshold));
		}
		// Not with Debug: the user must see this whatever the debug setting is.
		if (!messages.isEmpty()) {
			System.err.println(String.join(System.lineSeparator(), messages));
		}

	}

	/** One indented line for each name. */
	private static String toLines(Collection<String> names) {
		return names.stream().map(name -> System.lineSeparator() + "  " + name).collect(Collectors.joining());
	}

	/**
	 * @return whether there is a file at {@link #getOutputPath()} that isn't the input
	 *         ontology itself.
	 */
	private boolean isOldOutputThere() {
		File output = new File(getOutputPath());
		try {
			return output.exists() && !Files.isSameFile(output.toPath(), new File(getPathOntologyToFilter()).toPath());
		} catch (IOException e) {
			return true; // it exists, and only the comparison failed
		}
	}

	/**
	 * Finds the individuals that nobody calculated anything for.
	 * 
	 * @param ontology     : the ontology with the individuals.
	 * @param idsInTheData : the individuals that have a row in the evidence.
	 * 
	 * @return the names of the other individuals of the classes to rank, sorted.
	 * 
	 * @see #getRankingClassNameRegex()
	 */
	protected Set<String> getIndividualsWithoutEvidence(OWLOntology ontology, Set<String> idsInTheData) {
		OWLReasoner reasoner = getReasonerFactory().createReasoner(ontology);
		return ontology.individualsInSignature().filter(ind -> !idsInTheData.contains(ind.getIRI().getFragment()))
				.filter(ind -> reasoner.getTypes(ind, true).entities()
						.anyMatch(owlClass -> isClassToRank(owlClass.getIRI().getFragment(), getRankingClassNameRegex())))
				// Without a name at the end of the address, only the whole address tells who it is.
				.map(ind -> ind.getIRI().getFragment() == null || ind.getIRI().getFragment().isEmpty()
						? ind.getIRI().toString()
						: ind.getIRI().getFragment())
				.collect(Collectors.toCollection(TreeSet::new));
	}

	/**
	 * Says how many individuals have no probability, names each of them, and says
	 * why.
	 * 
	 * @param unranked : from the individual's ID to the reason why there is no
	 *                 probability.
	 * 
	 * @return the text for the user, with one individual per line.
	 * 
	 * @see #run()
	 */
	protected String describeUnrankedIndividuals(Map<String, ImpossibleEvidenceException> unranked) {
		StringBuilder text = new StringBuilder("Individuals without a probability: " + unranked.size() + ".");
		// The two reasons are different for the user: only the first is surely an error in the findings.
		for (boolean tooImprobable : new boolean[] { false, true }) {
			String names = toLines(unranked.keySet().stream()
					.filter(id -> unranked.get(id).isTooImprobable() == tooImprobable).collect(Collectors.toList()));
			if (!names.isEmpty()) {
				text.append(System.lineSeparator())
						.append(tooImprobable ? "Their findings are too improbable to calculate with:"
								: "Their findings can't all be true:")
						.append(names);
			}
		}
		return text.toString();
	}

	/**
	 * @param className  : the name of an individual's class.
	 * @param classRegex : see {@link #getRankingClassNameRegex()}.
	 * 
	 * @return whether the individuals of this class are ranked. Null or empty regex
	 *         means all classes.
	 */
	private static boolean isClassToRank(String className, String classRegex) {
		return classRegex == null || classRegex.trim().isEmpty() || className.matches(classRegex);
	}

	/**
	 * Save the ontology to the specified output path.
	 * 
	 * @param ontology   : the ontology to save
	 * @param outputPath : the path to the location to save.
	 * 
	 * @return the saved ontology (reloaded).
	 * 
	 * @see #run()
	 * @see #getOutputPath()
	 */
	protected OWLOntology saveOntology(OWLOntology ontology, String outputPath) {

		try (BufferedOutputStream stream = new BufferedOutputStream(new FileOutputStream(new File(outputPath)))) {

			Debug.println(getClass(), "Saving the ontology to path: " + outputPath);
			ontology.getOWLOntologyManager().saveOntology(ontology, stream);

//			Debug.println(getClass(), "Cleaning old ontology...");
//			ontology.getOWLOntologyManager().getOntologyStorers().clear();
//			ontology.getOWLOntologyManager().getIRIMappers().clear();
//			ontology.getOWLOntologyManager().clearOntologies();
//
//			// reload owl ontology
//			// (so that ontology.saveOntology() saves to new path)
//			Debug.println(getClass(), "Reloading saved ontology...");
//			return getOWLOntology(outputPath);

			return ontology;

		} catch (OWLOntologyStorageException | IOException e) {
			throw new UnsupportedOperationException(
					"Failed to save ontology to path '" + outputPath + "'. Ontology: " + ontology, e);
		}

	}

	/**
	 * Remove individuals and everything that the ontology says about them.
	 * 
	 * @param ontology    : the ontology whose individuals shall be removed.
	 * 
	 * @param idsToRemove : the individuals to remove. We assume the IRI fragment is
	 *                    the individual's "name".
	 */
	protected void removeIndividuals(OWLOntology ontology, Set<String> idsToRemove) {

		// A class responsible for removing individuals from the ontology.
		OWLEntityRemover remover = new OWLEntityRemover(ontology);

		Debug.println(getClass(), "Applying the OWL entity remover to individuals...");
		ontology.individualsInSignature().filter(ind -> idsToRemove.contains(ind.getIRI().getFragment()))
				.forEach(ind -> ind.accept(remover));

		if (remover.getChanges().isEmpty()) {
			// Everybody stays. Applying no changes isn't reported as a success, so it would look like a failure below.
			return;
		}

		// Apply the changes to the ontology.
		ChangeApplied status = ontology.getOWLOntologyManager().applyChanges(remover.getChanges());
		Debug.println(getClass(), "Changes applied. Status: " + status);

		if (!ChangeApplied.SUCCESSFULLY.equals(status)) {
			throw new UnsupportedOperationException(
					"Failed to remove instances in ontology '" + ontology.getOntologyID().getOntologyIRI()
							+ "'. Status = " + status + "; individuals = " + idsToRemove);
		}
	}

	/**
	 * Reads an ontology from the specified path.
	 * 
	 * @param path : the path to the input ontology.
	 * 
	 * @return a new instance of {@link OWLOntology} read from the stream.
	 * 
	 * @throws IOException : if the ontology could not be loaded
	 */
	protected OWLOntology getOWLOntology(String path) {

		try (BufferedInputStream stream = new BufferedInputStream(new FileInputStream(new File(path)))) {

			OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
			return manager.loadOntologyFromOntologyDocument(stream);

		} catch (OWLOntologyCreationException | IOException e) {

			throw new IllegalArgumentException("Failed to load ontology in path: " + getPathOntologyToFilter(), e);

		}

	}

	/**
	 * Generate a ranking of IDs sorted by the marginal probabilities. This ranking
	 * will be organized by class/category Pick the top N IDs to retain.
	 * 
	 * @param idToProbMap      : mapping from ID to its posterior marginal
	 *                         probability (to be used for the ranking). The ranking
	 *                         will organize IDs by this value in descendant order.
	 * @param idToClassNameMap : mapping from ID to its class name.
	 * @param classRegex       : only classes with names matching with this regular
	 *                         expression will be considered.
	 * @param probThreshold    : marginal probabilities below this threshold will be
	 *                         ignored.
	 * @param limitIDs         : limit of number of IDs per class to retain.
	 * 
	 * @return a mapping from class name to list of IDs (sorted by marginal
	 *         probabilities, in descendant order).
	 * 
	 * @see #run()
	 * @see #getProbThreshold()
	 * @see #getNumIdsToPick()
	 * @see #getRankingClassNameRegex()
	 * @see #getLimitedSizeListCollector(int)
	 */
	protected Map<String, List<String>> generateClassNameToIDRanking(Map<String, Float> idToProbMap,
			Map<String, String> idToClassNameMap, String classRegex, float probThreshold, int limitIDs) {

		return idToProbMap.entrySet().stream()
				// Apply threshold.
				.filter(entry -> entry.getValue() >= probThreshold)
				// Apply regex filter related to name of class.
				// Do not apply filter if regex was null or empty...
				.filter(entry -> isClassToRank(idToClassNameMap.get(entry.getKey()), classRegex))
				// Sorted by marginal probability, in *descendant* order.
				.sorted((o1, o2) -> o2.getValue().compareTo(o1.getValue()))
				// Convert to a mapping from class name to ID,
				// preserving the order of IDs...
				.collect(Collectors.groupingBy(
						// New key is the class name.
						entry -> idToClassNameMap.get(entry.getKey()),
						// New value is a list of IDs
						Collectors.mapping(Map.Entry::getKey,
								// Add the IDs of same class to a list,
								// but the list shall have limited size.
								getLimitedSizeListCollector(limitIDs))));

	}

	/**
	 * Creates an efficient collector (compared to
	 * {@link Collectors#collectingAndThen(Collector, java.util.function.Function)})
	 * to perform an operation similar to {@link Collectors#toList()}, but with a
	 * limit on the size of the generated list.
	 * 
	 * @param <T>   : the type of the content of the list.
	 * @param limit : a number specifying the maximum size of the list.
	 * 
	 * @return a {@link Collector} instance that will create a list with limited
	 *         size for a java stream.
	 */
	protected <T> Collector<T, ?, List<T>> getLimitedSizeListCollector(int limit) {
		return Collector.of(ArrayList::new, (l, e) -> {
			if (l.size() < limit)
				l.add(e);
		}, (l1, l2) -> {
			l1.addAll(l2.subList(0, Math.min(l2.size(), Math.max(0, limit - l1.size()))));
			return l1;
		});
	}

	/**
	 * Loads a Naive Bayes model (or just a simple Bayes net model).
	 * 
	 * @param netPath : path to the network model to load. The format is specified
	 *                by the object in {@link #getNetIO()}.
	 * 
	 * @return the loaded Bayes net model.
	 * 
	 * @throws IOException : when no model could be read, or the loaded model is
	 *                     invalid (e.g., empty network).
	 * 
	 * @see #run()
	 * @see #getNetIO()
	 * @see #getPathNaiveBayes()
	 */
	protected ProbabilisticNetwork loadSimpleBayesNetModel(String netPath) throws IOException {

		File bnFile = new File(netPath);
		if (!bnFile.exists()) {
			// wrap to an unchecked exception
			throw new IOException("File not found: " + getPathNaiveBayes());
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
			throw new IOException("Failed to load Naive Bayes model at: " + bnFile, e);
		}
		if (net == null || net.getNodes().isEmpty()) {
			throw new IOException("The model specified in the file must be a non-empty "
					+ ProbabilisticNetwork.class.getSimpleName() + ". File = " + bnFile);
		}

		return net;
	}

	/**
	 * Reads evidence specification and inserts all of them to the specified Bayes
	 * net.
	 * 
	 * @param net      : Bayes net to add evidence with
	 *                 {@link ProbabilisticNode#addFinding(int)}
	 * @param evidence : evidence specification: map from node name (who to add
	 *                 evidence) to state name (evidence's value).
	 * 
	 * @see JunctionTreeAlgorithm#getNet()
	 * @see #run()
	 */
	protected void insertAllEvidence(ProbabilisticNetwork net, Map<String, String> evidence) {

		// iterate on all evidence
		for (Entry<String, String> entry : evidence.entrySet()) {

			// Search for the node by its name
			Node node = net.getNode(entry.getKey());

			// Make sure it's a probabilistic node.
			// The "instanceof" returns false for null.
			if (node instanceof ProbabilisticNode) {
				ProbabilisticNode nodeToAddEvidence = (ProbabilisticNode) node;

				// find the state (to add evidence) by its name
				int stateIndex = nodeToAddEvidence.getStateIndex(entry.getValue());

				// make sure we found the state with such name
				if (stateIndex >= 0 && stateIndex < nodeToAddEvidence.getStatesSize()) {
					Debug.println(getClass(), "Adding evidence: node = " + nodeToAddEvidence + "; state index = "
							+ stateIndex + ". Original evidence specification: " + entry);

					// Insert evidence to this node.
					nodeToAddEvidence.addFinding(stateIndex);

				} else {
					Debug.println(getClass(), "State not found in node. Evidence = " + entry);
				}
			} else {
				Debug.println(getClass(), "Skipping evidence: " + entry);
			}
		}
	}

	/**
	 * The target node will be the 1st non-evidence root node. If no such root node
	 * was provided, then it's the 1st non-evidence node. If all nodes were evidence
	 * nodes, then it will simply return the 1st root node (Note: its probability
	 * will be either 0% or 100% due to hard evidence). If even this condition
	 * fails, simply get the 1st probabilistic node...
	 * 
	 * @param net : the network to search. Nodes in it should have
	 *            {@link ProbabilisticNode#hasEvidence()} enabled to detect nodes
	 *            with evidence.
	 * 
	 * @return the target node for the current network with current evidence set.
	 * 
	 * @throws ClassCastException : if no instance of {@link ProbabilisticNode} was
	 *                            found.
	 * 
	 * @see ProbabilisticNode#getParentNodes()
	 * @see JunctionTreeAlgorithm#getNet()
	 * @see #run()
	 */
	protected ProbabilisticNode getCurrentTargetNode(ProbabilisticNetwork net) {

		// The target node will be the 1st non-evidence root node.
		return net.getNodes().stream()
				// Get the root nodes
				.filter(n -> n.getParentNodes().isEmpty())
				// Make sure we only access probabilistic nodes
				// (those containing marginal probabilities)
				.filter(ProbabilisticNode.class::isInstance).map(ProbabilisticNode.class::cast)
				// Get nodes with no evidence
				.filter(n -> !n.hasEvidence())
				// Get the 1st one found.
				.findFirst()
				// If no such root node was provided, then it's the 1st non-evidence node.
				.orElse(net.getNodes().stream()
						// Again, make sure we only access probabilistic nodes
						// (those containing marginal probabilities)
						.filter(ProbabilisticNode.class::isInstance).map(ProbabilisticNode.class::cast)
						// Get nodes with no evidence
						.filter(n -> !n.hasEvidence())
						// Get the 1st one found.
						.findFirst()
						// If all nodes were evidence nodes,
						// then it will simply return the 1st root node
						// (Note: its probability will be either 0% or 100% due to hard evidence).
						.orElse(net.getNodes().stream()
								// Get the root nodes
								.filter(n -> n.getParentNodes().isEmpty())
								// Make sure we only access probabilistic nodes
								// (those containing marginal probabilities)
								.filter(ProbabilisticNode.class::isInstance).map(ProbabilisticNode.class::cast)
								// Get the 1st one found.
								.findFirst()
								// If even this condition fails, simply get the 1st probabilistic node...
								.orElse(net.getNodes().stream()
										// Get the root nodes
										.filter(n -> n.getParentNodes().isEmpty())
										// Make sure we only access probabilistic nodes
										// (those containing marginal probabilities)
										.filter(ProbabilisticNode.class::isInstance).map(ProbabilisticNode.class::cast)
										// Get the 1st one found.
										.findFirst()
										// Throw exception if no probabilistic node was found...
										.orElseThrow(() -> new ClassCastException(
												"No instance of '" + ProbabilisticNode.class.getSimpleName()
														+ "' was found in the network...")))));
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

			// Add support for .net (Hugin NET specification) format:
			// CountCompatibleNetIO extends NetIO (for NET format)
			// and also supports CPT of Dirichlet parameters as well.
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
	 *         ranking of likelihood. Default is 1 (i.e., "true" in boolean
	 *         variables).
	 */
	public int getStateToRead() {
		return stateToRead;
	}

	/**
	 * @param stateToRead : the index of the state to read the probabilities to
	 *                    generate a ranking of likelihood. Default is 1 (i.e.,
	 *                    "true" in boolean variables).
	 */
	public void setStateToRead(int stateToRead) {
		this.stateToRead = stateToRead;
	}

	/**
	 * @return the top N IDs in the probability ranking will be kept and the others
	 *         will be filtered out at {@link #run()}. This method returns N.
	 *         Individuals without a probability are kept too and don't count for N.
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
	 * @return a regular expression specifying the category (OWL class) in which the
	 *         ranking of IDs of individuals will be created and separated. So,
	 *         {@link #run()} will not create a ranking of all individuals, but only
	 *         those matching with the OWL class specified by this attribute.
	 *         Null/empty shall disable this filter.
	 * 
	 * @see #generateClassNameToIDRanking(Map, Map, String, float, int)
	 */
	public String getRankingClassNameRegex() {
		return rankingClassNameRegex;
	}

	/**
	 * @param classNameRegex : a regular expression specifying the category (OWL
	 *                       class) in which the ranking of IDs of individuals will
	 *                       be created and separated. So, {@link #run()} will not
	 *                       create a ranking of all individuals, but only those
	 *                       matching with the OWL class specified by this
	 *                       attribute. Null/empty shall disable this filter.
	 * 
	 * @see #generateClassNameToIDRanking(Map, Map, String, float, int)
	 */
	public void setRankingClassNameRegex(String classNameRegex) {
		this.rankingClassNameRegex = classNameRegex;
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

	/**
	 * @return the factory to be used so that {@link #run()} can access OWL
	 *         reasoners to retrieve OWL individuals.
	 */
	public synchronized OWLReasonerFactory getReasonerFactory() {
		if (reasonerFactory == null) {
			reasonerFactory = new StructuralDecompositionReasonerFactory();
		}
		return reasonerFactory;
	}

	/**
	 * @param factory : the factory to be used so that {@link #run()} can access OWL
	 *                reasoners to retrieve OWL individuals.
	 */
	public synchronized void setReasonerFactory(OWLReasonerFactory factory) {
		this.reasonerFactory = factory;
	}

}
