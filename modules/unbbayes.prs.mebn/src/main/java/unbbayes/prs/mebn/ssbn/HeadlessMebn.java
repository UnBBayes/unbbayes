package unbbayes.prs.mebn.ssbn;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Headless query API for MEBN models in UBF files (PR-OWL 1) with the PowerLoom knowledge base (issue #358, step 1).
 *
 * <p>Two calls, no window and no static state kept between calls:</p>
 * <pre>
 * HeadlessMebn.Model model = HeadlessMebn.load(new File("VehicleIdentification.ubf"));
 * HeadlessMebn.Result result = HeadlessMebn.query(model,
 *         Arrays.asList(new HeadlessMebn.Finding("HasZone", new String[] {"z1"}, "true")),
 *         Arrays.asList(new HeadlessMebn.Question("ObjectType", "st1")));
 * String json = result.toJson();
 * </pre>
 *
 * <p>Each {@link #query} call clears the knowledge base, loads the file's own findings (and the optional
 * PowerLoom module given to {@link #load(File, File)}), adds the findings passed in (a finding that contradicts a fact of
 * the file is an error), and builds the SSBN with
 * the same Laskey algorithm and parameters the GUI uses, so the marginals are the GUI's. The model is not
 * changed, so one {@link Model} answers any number of calls, one after the other, with identical numbers.
 * Entity names are used as given in the file. PowerLoom keeps its modules in one process-wide engine, so calls
 * are serialised on a lock: safe to repeat in one JVM, not to run in parallel.</p>
 *
 * <p>Only the MEBN module is needed: this class does not use Swing or AWT. PR-OWL 2 files are step 2 of #358.</p>
 */
public final class HeadlessMebn {

	/** PowerLoom is one engine per JVM, so two calls must not interleave. */
	private static final Object LOCK = new Object();

	private HeadlessMebn() {
	}

	/** A loaded model: the MTheory read from a UBF file and, optionally, a PowerLoom module with its facts. */
	public static final class Model {
		private final MultiEntityBayesianNetwork mebn;
		private final File knowledgeBaseFile;

		Model(MultiEntityBayesianNetwork mebn, File knowledgeBaseFile) {
			this.mebn = mebn;
			this.knowledgeBaseFile = knowledgeBaseFile;
		}

		/** @return the MTheory (shared, do not change it while a query runs) */
		public MultiEntityBayesianNetwork getMebn() {
			return mebn;
		}
	}

	/** One finding: the random variable {@code node(arguments)} takes the state {@code state}. */
	public static final class Finding {
		private final String node;
		private final String[] arguments;
		private final String state;

		/**
		 * @param node       name of a resident node of the MTheory
		 * @param arguments  entity instance names, in argument order (they must exist in the model)
		 * @param state      name of one of the node's states, e.g. {@code true}, or an entity name
		 */
		public Finding(String node, String[] arguments, String state) {
			this.node = node;
			this.arguments = arguments == null ? new String[0] : arguments.clone();
			this.state = state;
		}
	}

	/** One query: the marginal of {@code node(arguments)}. */
	public static final class Question {
		private final String node;
		private final String[] arguments;

		/**
		 * @param node       name of a resident node of the MTheory
		 * @param arguments  entity instance names, in argument order
		 */
		public Question(String node, String... arguments) {
			this.node = node;
			this.arguments = arguments == null ? new String[0] : arguments.clone();
		}
	}

	/** The posterior of one query. */
	public static final class Answer {
		private final String node;
		private final String[] arguments;
		private final String ssbnNode;
		private final List<String> states;
		private final double[] marginals;

		Answer(String node, String[] arguments, String ssbnNode, List<String> states, double[] marginals) {
			this.node = node;
			this.arguments = arguments;
			this.ssbnNode = ssbnNode;
			this.states = Collections.unmodifiableList(states);
			this.marginals = marginals;
		}

		/** @return the resident node that was queried */
		public String getNode() {
			return node;
		}

		/** @return the arguments of the query, as given */
		public String[] getArguments() {
			return arguments.clone();
		}

		/** @return the name of the node in the SSBN, e.g. {@code ObjectType__st1} */
		public String getSsbnNode() {
			return ssbnNode;
		}

		/** @return the state names, in the order of {@link #getMarginals()} */
		public List<String> getStates() {
			return states;
		}

		/** @return the posterior probability of each state, same order as {@link #getStates()} */
		public double[] getMarginals() {
			return marginals.clone();
		}

		/** @return the posterior of the state with this name */
		public double getMarginal(String state) {
			int i = states.indexOf(state);
			if (i < 0) {
				throw new IllegalArgumentException("No state " + state + " in " + states);
			}
			return marginals[i];
		}
	}

	/** The answers to the questions of one call, and the size of the SSBN they came from. */
	public static final class Result {
		private final List<Answer> answers;
		private final int ssbnNodes;
		private final int largestClique;

		Result(List<Answer> answers, int ssbnNodes, int largestClique) {
			this.answers = Collections.unmodifiableList(answers);
			this.ssbnNodes = ssbnNodes;
			this.largestClique = largestClique;
		}

		/** @return one answer per question, in the order the questions were given */
		public List<Answer> getAnswers() {
			return answers;
		}

		/** @return the number of nodes of the SSBN */
		public int getSsbnNodes() {
			return ssbnNodes;
		}

		/** @return the number of variables in the largest clique of the SSBN's junction tree */
		public int getLargestClique() {
			return largestClique;
		}

		/**
		 * @return the result as JSON: {@code {"ssbn":{"nodes":n,"largestClique":c},"answers":[{"node":..,"arguments":[..],
		 *         "ssbnNode":..,"states":[..],"marginals":[..]}]}}; doubles are written with Java's shortest exact form
		 */
		public String toJson() {
			StringBuilder sb = new StringBuilder();
			sb.append("{\"ssbn\":{\"nodes\":").append(ssbnNodes).append(",\"largestClique\":").append(largestClique)
					.append("},\"answers\":[");
			for (int i = 0; i < answers.size(); i++) {
				Answer a = answers.get(i);
				if (i > 0) {
					sb.append(',');
				}
				sb.append("{\"node\":").append(quote(a.node)).append(",\"arguments\":[");
				for (int j = 0; j < a.arguments.length; j++) {
					sb.append(j > 0 ? "," : "").append(quote(a.arguments[j]));
				}
				sb.append("],\"ssbnNode\":").append(quote(a.ssbnNode)).append(",\"states\":[");
				for (int j = 0; j < a.states.size(); j++) {
					sb.append(j > 0 ? "," : "").append(quote(a.states.get(j)));
				}
				sb.append("],\"marginals\":[");
				for (int j = 0; j < a.marginals.length; j++) {
					sb.append(j > 0 ? "," : "").append(a.marginals[j]);
				}
				sb.append("]}");
			}
			return sb.append("]}").toString();
		}

		private static String quote(String s) {
			StringBuilder sb = new StringBuilder("\"");
			for (char c : s.toCharArray()) {
				switch (c) {
				case '"': sb.append("\\\""); break;
				case '\\': sb.append("\\\\"); break;
				case '\n': sb.append("\\n"); break;
				case '\r': sb.append("\\r"); break;
				case '\t': sb.append("\\t"); break;
				default:
					if (c < 0x20) {
						sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
					} else {
						sb.append(c);
					}
				}
			}
			return sb.append('"').toString();
		}
	}

	/** The call could not be answered: bad input (unknown node, entity or state) or an SSBN that could not be built. */
	public static final class HeadlessMebnException extends Exception {
		private static final long serialVersionUID = 1L;

		HeadlessMebnException(String message) {
			super(message);
		}

		HeadlessMebnException(String message, Throwable cause) {
			super(message, cause);
		}
	}

	/**
	 * Loads a UBF file (with its PR-OWL 1 ontology next to it). The findings and entity instances are the file's own.
	 *
	 * @throws HeadlessMebnException if the file cannot be read as a UBF
	 */
	public static Model load(File ubfFile) throws HeadlessMebnException {
		return load(ubfFile, null);
	}

	/**
	 * Like {@link #load(File)}, and adds a PowerLoom module ({@code .plm}) of facts, loaded as findings on every query.
	 *
	 * @param knowledgeBaseFile the PowerLoom module, or null for none
	 * @throws HeadlessMebnException if the file cannot be read as a UBF
	 */
	public static Model load(File ubfFile, File knowledgeBaseFile) throws HeadlessMebnException {
		if (ubfFile == null || !ubfFile.isFile()) {
			throw new HeadlessMebnException("No such UBF file: " + ubfFile);
		}
		if (knowledgeBaseFile != null && !knowledgeBaseFile.isFile()) {
			throw new HeadlessMebnException("No such PowerLoom file: " + knowledgeBaseFile);
		}
		try {
			synchronized (LOCK) {
				return new Model((MultiEntityBayesianNetwork) UbfIO.getInstance().load(ubfFile), knowledgeBaseFile);
			}
		} catch (Exception e) {
			throw new HeadlessMebnException("Cannot load " + ubfFile + ": " + e, e);
		}
	}

	/**
	 * Answers the questions on one SSBN built with the given findings added to the model's own.
	 *
	 * @param model      from {@link #load}
	 * @param findings   extra findings (may be empty); not kept after the call
	 * @param questions  the queries (at least one)
	 * @return one answer per question and the SSBN size
	 * @throws HeadlessMebnException an unknown node, entity or state, a wrong number of arguments, or a query for
	 *                               which no SSBN node was built (the message says which)
	 */
	public static Result query(Model model, List<Finding> findings, List<Question> questions) throws HeadlessMebnException {
		if (model == null) {
			throw new HeadlessMebnException("No model");
		}
		if (questions == null || questions.isEmpty()) {
			throw new HeadlessMebnException("No question was given");
		}
		MultiEntityBayesianNetwork mebn = model.mebn;
		List<RandomVariableFinding> extra = new ArrayList<RandomVariableFinding>();
		if (findings != null) {
			for (Finding f : findings) {
				extra.add(toFinding(mebn, f));
			}
		}
		MEBNQueryService service = new MEBNQueryService();
		List<Query> queries = new ArrayList<Query>();
		for (Question q : questions) {
			try {
				queries.add(service.createQuery(mebn, q.node, q.arguments));
			} catch (IllegalArgumentException e) {
				throw new HeadlessMebnException("Bad query " + q.node + ": " + e.getMessage(), e);
			}
		}
		synchronized (LOCK) {
			// The generator reads evidence from the findings kept on the model's resident nodes (as the GUI's findings are), and
			// PowerLoom needs them too. So after the file's own facts are in, put each extra finding on its node and in
			// PowerLoom for this call, and take it off the node in the end. A finding that contradicts a fact of the file
			// makes PowerLoom raise a clash: an error, not a silent choice.
			List<RandomVariableFinding> added = new ArrayList<RandomVariableFinding>();
			try {
				KnowledgeBase kb = service.fillKnowledgeBase(mebn, PowerLoomKB.getNewInstanceKB());
				if (model.knowledgeBaseFile != null) {
					kb.loadModule(model.knowledgeBaseFile, true);
				}
				for (RandomVariableFinding f : extra) {
					f.getNode().addRandomVariableFinding(f);
					added.add(f);
					kb.insertRandomVariableFinding(f);
				}
				SSBN ssbn = service.generateSSBN(queries, kb, newGenerator());
				return answers(ssbn, questions);
			} catch (HeadlessMebnException e) {
				throw e;
			} catch (Exception e) {
				throw new HeadlessMebnException("The SSBN could not be built: " + e, e);
			} finally {
				for (RandomVariableFinding f : added) {
					f.getNode().removeRandomVariableFinding(f);
				}
			}
		}
	}

	/** The Laskey generator with the parameters of the GUI's query: initialise, build, prune, generate the tables. */
	private static LaskeySSBNGenerator newGenerator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}

	/** Resolves the names of a finding against the MTheory, without changing it. */
	private static RandomVariableFinding toFinding(MultiEntityBayesianNetwork mebn, Finding f) throws HeadlessMebnException {
		ResidentNode node = mebn.getDomainResidentNode(f.node);
		if (node == null) {
			throw new HeadlessMebnException("Finding on unknown resident node " + f.node);
		}
		if (node.getArgumentList().size() != f.arguments.length) {
			throw new HeadlessMebnException("Finding on " + f.node + ": " + node.getArgumentList().size()
					+ " arguments expected, " + f.arguments.length + " given");
		}
		ObjectEntityInstance[] arguments = new ObjectEntityInstance[f.arguments.length];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = mebn.getObjectEntityContainer().getEntityInstanceByName(f.arguments[i]);
			if (arguments[i] == null) {
				throw new HeadlessMebnException("Finding on " + f.node + ": unknown entity " + f.arguments[i]);
			}
		}
		StateLink state = node.getPossibleValueByName(f.state);
		if (state == null) {
			throw new HeadlessMebnException("Finding on " + f.node + ": unknown state " + f.state);
		}
		Entity value = state.getState();
		return new RandomVariableFinding(node, arguments, value, mebn);
	}

	/** Reads the posteriors of the questions off the SSBN. */
	private static Result answers(SSBN ssbn, List<Question> questions) throws HeadlessMebnException {
		ProbabilisticNetwork net = ssbn == null ? null : ssbn.getProbabilisticNetwork();
		if (net == null) {
			throw new HeadlessMebnException("The SSBN is empty: no network was built");
		}
		List<Answer> answers = new ArrayList<Answer>();
		for (Question q : questions) {
			StringBuilder name = new StringBuilder(q.node).append("__");
			for (int i = 0; i < q.arguments.length; i++) {
				name.append(i > 0 ? "_" : "").append(q.arguments[i]);
			}
			ProbabilisticNode node = find(net, name.toString());
			if (node == null) {
				throw new HeadlessMebnException("No SSBN node was built for " + q.node + "(" + String.join(",", q.arguments)
						+ "): its context nodes failed or the model has no distribution for it");
			}
			List<String> states = new ArrayList<String>();
			double[] marginals = new double[node.getStatesSize()];
			for (int i = 0; i < marginals.length; i++) {
				states.add(node.getStateAt(i));
				// the network keeps floats: go through the float's own decimal form, so 0.1f is written 0.1
				marginals[i] = Double.parseDouble(Float.toString(node.getMarginalAt(i)));
			}
			answers.add(new Answer(q.node, q.arguments, node.getName(), states, marginals));
		}
		int largest = 0;
		if (net.getJunctionTree() != null) {
			for (Clique clique : net.getJunctionTree().getCliques()) {
				largest = Math.max(largest, clique.getNodes().size());
			}
		}
		return new Result(answers, net.getNodeCount(), largest);
	}

	/** The SSBN node with this name: the exact name first, else the one that differs only in case. */
	private static ProbabilisticNode find(ProbabilisticNetwork net, String name) {
		Node exact = net.getNode(name);
		if (exact instanceof ProbabilisticNode) {
			return (ProbabilisticNode) exact;
		}
		for (Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode && n.getName().equalsIgnoreCase(name)) {
				return (ProbabilisticNode) n;
			}
		}
		return null;
	}
}
