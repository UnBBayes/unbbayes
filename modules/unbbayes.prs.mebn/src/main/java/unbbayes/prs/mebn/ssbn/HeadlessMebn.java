package unbbayes.prs.mebn.ssbn;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ScriptException;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.FindingsFile;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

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
 * wait for {@link EngineLock}: safe to repeat in one JVM, not to run in parallel.</p>
 *
 * <p>Only the MEBN module is needed: this class does not use Swing or AWT. PR-OWL 2 files are step 2 of #358.</p>
 */
public final class HeadlessMebn {

	/** Who has the engine during a call: PowerLoom is one engine per JVM, shared with the editors' windows (#2959). */
	private static final String HOLDER = ResourceController.newInstance()
			.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName()).getString("engineHolderHeadless");

	/** The junction tree propagates in 32-bit floats; the marginals are those floats. */
	static final String PRECISION = "float32";
	/** What builds the SSBN: the same pieces {@link unbbayes.TextModeRunner} uses by default. */
	/** The label of the optional double-precision posterior, written in the JSON when it was asked for. */
	static final String DOUBLE_LABEL = "float64 re-summation on the SSBN's junction tree (record only; the answer is each answer's marginals)";

	/** The precision of an answer that the junction tree's floats could not give, answered from the double-precision pass (#2792). */
	static final String PRECISION_DOUBLE = "float64";
	static final String ALGORITHM = "Laskey SSBN generator (BuilderStructureImpl), exact junction-tree inference";

	private HeadlessMebn() {
	}

	/** @return the module's version from its jar manifest, or "unknown" when run from a class folder */
	static String engineVersion() {
		String v = HeadlessMebn.class.getPackage() == null ? null : HeadlessMebn.class.getPackage().getImplementationVersion();
		return v == null ? "unknown" : v;
	}

	/** @return the core's build id as stamped by Maven, or "unknown" when it is still the raw placeholder */
	static String buildId() {
		String id = ApplicationPropertyHolder.getProperty().getProperty("buildId", "");
		return id.isEmpty() || id.startsWith("${") ? "unknown" : id;
	}

	/** @return the SHA-256 of the bytes, as 64 lowercase hex digits */
	static String sha256(byte[] bytes) {
		try {
			byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
			StringBuilder sb = new StringBuilder();
			for (byte b : d) {
				sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
			}
			return sb.toString();
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // every JRE has SHA-256
		}
	}

	/** A loaded model: the MTheory read from a UBF file and, optionally, a PowerLoom module with its facts. */
	public static final class Model {
		private final MultiEntityBayesianNetwork mebn;
		private final File knowledgeBaseFile;
		private final String modelSha256;
		private final String knowledgeBaseSha256;
		/** The hashes of the findings of calls that can be true together, so that they are checked once. */
		private final java.util.Set<String> findingsTrueTogether = java.util.concurrent.ConcurrentHashMap.newKeySet();

		Model(MultiEntityBayesianNetwork mebn, File knowledgeBaseFile, String modelSha256, String knowledgeBaseSha256) {
			this.mebn = mebn;
			this.knowledgeBaseFile = knowledgeBaseFile;
			this.modelSha256 = modelSha256;
			this.knowledgeBaseSha256 = knowledgeBaseSha256;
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
		 * @param arguments  entity instance names, in argument order. Each must be an instance of the model (the UBF file)
		 *                   or one of the call's own entities ({@link HeadlessMebn#query(Model, Map, List, List, Options)}).
		 *                   An entity known only to the PowerLoom module ({@code .plm}) is an {@link ErrorCode#UNKNOWN_ENTITY}
		 *                   error here, unlike in a {@link Question}: the finding is checked before the module is loaded.
		 * @param state      name of one of the node's states, e.g. {@code true}, or an entity name; for a node that stands for a
		 *                   number, the number with a decimal point, e.g. {@code 28.4}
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
		 * @param arguments  entity instance names, in argument order. Each must be an instance of the model (the UBF file),
		 *                   one of the call's own entities, or an entity of the PowerLoom module ({@code .plm}) given to
		 *                   {@link HeadlessMebn#load(File, File)}; anything else is an {@link ErrorCode#UNKNOWN_ENTITY} error.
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
		private final double[] doubleMarginals;
		private final String doubleError;
		private final String precision;
		private String label;
		private String labelReason;
		private Double average;
		private double[] nineOfTen;
		private double[] wideStep;

		Answer(String node, String[] arguments, String ssbnNode, List<String> states, double[] marginals, double[] doubleMarginals,
				String doubleError, String precision) {
			this.node = node;
			this.arguments = arguments;
			this.ssbnNode = ssbnNode;
			this.states = Collections.unmodifiableList(states);
			this.marginals = marginals;
			this.doubleMarginals = doubleMarginals;
			this.doubleError = doubleError;
			this.precision = precision;
		}

		/**
		 * @return the precision of {@link #getMarginals()}: {@code float32}, the junction tree's, for nearly every answer, or
		 *         {@code float64} when the floats were more than 1e-5 away from the double-precision pass, gave 0 for a state that
		 *         it finds possible, or gave no posterior, and the answer is that pass's (#2792, #2926, #3190)
		 */
		public String getPrecision() {
			return precision;
		}

		/**
		 * @return the posterior summed out again in double precision on the SSBN's own junction tree, same order as
		 *         {@link #getStates()}; null when {@link Options#doublePosterior(boolean)} was off or the pass failed
		 *         ({@link #getDoubleError()}). A record beside {@link #getMarginals()}, never a replacement.
		 */
		public double[] getDoubleMarginals() {
			return doubleMarginals == null ? null : doubleMarginals.clone();
		}

		/** @return why the double-precision pass gave no posterior (soft evidence, a clique too big for one array), or null */
		public String getDoubleError() {
			return doubleError;
		}

		/**
		 * @return {@code exact}, or {@code approximate} if a table uses the value of a number that nobody observed, because the steps of that number
		 *         stand for all their values; null if the network has no number (#2595)
		 */
		public String getLabel() {
			return label;
		}

		/** @return why the answer is approximate, such as {@code Reading(M1) uses the value of Room(R1)}; null if it isn't */
		public String getLabelReason() {
			return labelReason;
		}

		/** @return the average of a number; null for a node with states, or if its table gives only the probabilities of {@code bins} */
		public Double getAverage() {
			return average;
		}

		/** @return two values with 9 of 10 of the probability between them, and as much below as above; null when {@link #getAverage()} is */
		public double[] getNineOfTen() {
			return nineOfTen == null ? null : nineOfTen.clone();
		}

		/**
		 * @return where the step begins and ends that holds nearly all of the answer about a number, so that the answer is coarse. More steps help;
		 *         null if no step does
		 */
		public double[] getWideStep() {
			return wideStep == null ? null : wideStep.clone();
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

	/** The answers to the questions of one call, how they were computed, the size of the SSBN and where they came from. */
	/**
	 * The table of one SSBN node, as the LPD compiler filled it (#2012): the golden-table test stores these and compares them
	 * after every change to the compiler.
	 */
	public static final class NodeTable {
		private final String node;
		private final List<String> variables;
		private final float[] cells;
		private final boolean helper;

		NodeTable(String node, List<String> variables, float[] cells, boolean helper) {
			this.node = node;
			this.variables = Collections.unmodifiableList(variables);
			this.cells = cells;
			this.helper = helper;
		}

		/** @return whether this is a helper node, which the model does not have: see {@link Result#getHelperNodes()} */
		public boolean isHelper() {
			return helper;
		}

		/** @return the SSBN node's name, such as {@code DangerToSelf__ST0_T0} */
		public String getNode() {
			return node;
		}

		/**
		 * @return the table's variables in the table's own order: the node first, then its parents; the first variable
		 *         varies fastest in {@link #getValues()}
		 */
		public List<String> getVariables() {
			return variables;
		}

		/** @return the table's cells (float32 values written in their shortest decimal form, as the answers are) */
		public double[] getValues() {
			double[] values = new double[cells.length];
			for (int i = 0; i < values.length; i++) {
				values[i] = Double.parseDouble(Float.toString(cells[i]));
			}
			return values;
		}

		/** @return the table's cells as the network keeps them, in float32, without the decimal round trip of {@link #getValues()} */
		public float[] getCells() {
			return cells.clone();
		}
	}

	public static final class Result {
		private final List<Answer> answers;
		private final boolean pruningRan;
		private final boolean doublePosterior;
		private final int ssbnNodes;
		private final int helperNodes;
		private final int largestClique;
		private final long largestCliqueCells;
		private final long totalCells;
		private final String buildId;
		private final String modelSha256;
		private final String knowledgeBaseSha256;
		private final String findingsSha256;
		private List<String> warnings = Collections.emptyList();
		private SortedMap<String, NodeTable> nodeTables = Collections.unmodifiableSortedMap(new TreeMap<String, NodeTable>());

		private List<String> knowledgeBaseProblems = Collections.emptyList();

		Result(List<Answer> answers, boolean pruningRan, boolean doublePosterior, int ssbnNodes, int helperNodes, int largestClique,
				long largestCliqueCells, long totalCells, Model model, String findingsSha256) {
			this.answers = Collections.unmodifiableList(answers);
			this.pruningRan = pruningRan;
			this.doublePosterior = doublePosterior;
			this.ssbnNodes = ssbnNodes;
			this.helperNodes = helperNodes;
			this.largestClique = largestClique;
			this.largestCliqueCells = largestCliqueCells;
			this.totalCells = totalCells;
			this.buildId = buildId();
			this.modelSha256 = model.modelSha256;
			this.knowledgeBaseSha256 = model.knowledgeBaseSha256;
			this.findingsSha256 = findingsSha256;
		}

		/** @return one answer per question, in the order the questions were given */
		public List<Answer> getAnswers() {
			return answers;
		}

		/**
		 * @return the table of every node of the SSBN, by node name, when {@link Options#nodeTables(boolean)} asked for them;
		 *         otherwise empty
		 */
		public SortedMap<String, NodeTable> getNodeTables() {
			return nodeTables;
		}

		/** @return the precision the posteriors were computed in: the junction tree propagates in 32-bit floats */
		public String getPrecision() {
			return PRECISION;
		}

		/** @return the name of the algorithm that built the SSBN */
		public String getAlgorithm() {
			return ALGORITHM;
		}

		/** @return whether the SSBN step pruned (d-separated and barren nodes): the {@link Options#prune(boolean)} of the call */
		public boolean isPruningRan() {
			return pruningRan;
		}

		/** @return whether each answer also carries a double-precision posterior ({@link Options#doublePosterior(boolean)}) */
		public boolean isDoublePosterior() {
			return doublePosterior;
		}

		/**
		 * @return what the PowerLoom file has that isn't in the answers as the file says it, one line each with the reason; empty if
		 *         everything was used (#3388)
		 */
		public List<String> getKnowledgeBaseProblems() {
			return knowledgeBaseProblems;
		}

		/** @return the number of nodes of the SSBN, without the {@link #getHelperNodes() helper nodes} */
		public int getSsbnNodes() {
			return ssbnNodes;
		}

		/**
		 * @return the number of helper nodes that the network has besides the nodes of the model, because a node's table would have been
		 *         over the budget (#2593); 0 for most SSBNs
		 */
		public int getHelperNodes() {
			return helperNodes;
		}

		/**
		 * @return what may make the answers wrong although they were computed, in the user's language: such as a table that names a variable
		 *         its MFrag doesn't have (#3472); usually empty
		 */
		public List<String> getWarnings() {
			return warnings;
		}

		/** @return the number of variables in the largest clique of the SSBN's junction tree */
		public int getLargestClique() {
			return largestClique;
		}

		/** @return the number of cells of the largest clique table (the product of its variables' state counts) */
		public long getLargestCliqueCells() {
			return largestCliqueCells;
		}

		/** @return the number of cells of all clique tables together (separators not counted) */
		public long getTotalCells() {
			return totalCells;
		}

		/** @return the core's build id (UTC build time and git commit), or "unknown" when run from a class folder */
		public String getBuildId() {
			return buildId;
		}

		/** @return SHA-256 (hex) of the UBF file's bytes */
		public String getModelSha256() {
			return modelSha256;
		}

		/** @return SHA-256 (hex) of the PowerLoom file's bytes, or "none" */
		public String getKnowledgeBaseSha256() {
			return knowledgeBaseSha256;
		}

		/** @return SHA-256 (hex) of the findings of the call, one {@code node(arg,...)=state} line each, in the order given */
		public String getFindingsSha256() {
			return findingsSha256;
		}

		/**
		 * @return the result as JSON: {@code {"precision":..,"algorithm":..,"pruningRan":..,"ssbn":{"nodes":n,"largestClique":c,
		 *         "largestCliqueCells":..,"totalCells":..},"provenance":{"engineVersion":..,"buildId":..,"modelSha256":..,
		 *         "knowledgeBaseSha256":..,"findingsSha256":..},"answers":[{"node":..,"arguments":[..],"ssbnNode":..,
		 *         "states":[..],"marginals":[..],"precision":..}]}}; marginals are the float32 values written in their shortest
		 *         decimal form, unless the answer's own precision is float64 (#2792). A network with helper nodes (#2593) also has
		 *         {@code "helperNodes":h} after {@code "nodes"}. If there are {@link #getWarnings() warnings}, {@code "warnings":[..]}
		 *         comes before "answers". If the network has a number (#2595), each answer also has {@code "label"} and {@code "labelReason"},
		 *         and the answer about a number {@code "average"}, {@code "nineOfTen":[low,high]} and {@code "wideStep"}, null or two ends
		 */
		public String toJson() {
			StringBuilder sb = new StringBuilder();
			sb.append("{\"precision\":").append(quote(PRECISION)).append(",\"algorithm\":").append(quote(ALGORITHM))
					.append(",\"pruningRan\":").append(pruningRan)
					.append(",\"doublePosterior\":").append(doublePosterior ? quote(DOUBLE_LABEL) : "null")
					.append(",\"ssbn\":{\"nodes\":").append(ssbnNodes)
					.append(helperNodes > 0 ? ",\"helperNodes\":" + helperNodes : "").append(",\"largestClique\":").append(largestClique)
					.append(",\"largestCliqueCells\":").append(largestCliqueCells).append(",\"totalCells\":").append(totalCells)
					.append("},\"provenance\":{\"engineVersion\":").append(quote(engineVersion()))
					.append(",\"buildId\":").append(quote(buildId)).append(",\"modelSha256\":").append(quote(modelSha256))
					.append(",\"knowledgeBaseSha256\":").append(quote(knowledgeBaseSha256))
					.append(",\"findingsSha256\":").append(quote(findingsSha256)).append('}');
			for (int i = 0; i < warnings.size(); i++) {
				sb.append(i == 0 ? ",\"warnings\":[" : ",").append(quote(warnings.get(i))).append(i == warnings.size() - 1 ? "]" : "");
			}
			sb.append(",\"answers\":[");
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
				sb.append("],\"precision\":").append(quote(a.precision));
				if (a.label != null) {
					sb.append(",\"label\":").append(quote(a.label)).append(",\"labelReason\":").append(a.labelReason == null ? "null" : quote(a.labelReason));
				}
				if (a.average != null) {
					sb.append(",\"average\":").append(a.average).append(",\"nineOfTen\":").append(ends(a.nineOfTen)).append(",\"wideStep\":")
							.append(ends(a.wideStep));
				}
				if (doublePosterior) {
					sb.append(",\"doubleMarginals\":");
					if (a.doubleMarginals == null) {
						sb.append("null,\"doubleError\":").append(quote(a.doubleError));
					} else {
						sb.append('[');
						for (int j = 0; j < a.doubleMarginals.length; j++) {
							sb.append(j > 0 ? "," : "").append(a.doubleMarginals[j]);
						}
						sb.append(']');
					}
				}
				sb.append('}');
			}
			sb.append(']');
			if (!knowledgeBaseProblems.isEmpty()) {
				sb.append(",\"knowledgeBaseProblems\":[");
				for (int i = 0; i < knowledgeBaseProblems.size(); i++) {
					sb.append(i > 0 ? "," : "").append(quote(knowledgeBaseProblems.get(i)));
				}
				sb.append(']');
			}
			return sb.append('}').toString();
		}

		/** JSON has no infinity: an open end is null. */
		private static String ends(double[] ends) {
			return ends == null ? "null" : "[" + (Double.isInfinite(ends[0]) ? "null" : ends[0]) + "," + (Double.isInfinite(ends[1]) ? "null" : ends[1]) + "]";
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

	/** Why a call could not be answered: the caller can tell a bad input from a limit that was hit from an engine failure. */
	public enum ErrorCode {
		/** a file is missing, a model is missing, or no question was given */
		BAD_INPUT,
		/** the UBF file could not be read */
		LOAD_FAILED,
		/** a finding or question names a resident node that is not in the MTheory */
		UNKNOWN_NODE,
		/** a finding or question gives a wrong number of arguments, or the call's entities list a name the model has under another type */
		BAD_ARGUMENTS,
		/** a finding or question names an entity that is not in the model, its knowledge base or the call's entities */
		UNKNOWN_ENTITY,
		/** the call's entities name an entity type that is not in the MTheory */
		UNKNOWN_TYPE,
		/** a finding names a state the node does not have */
		UNKNOWN_STATE,
		/** a node's table, or the largest clique, has more cells than {@link Options#maxCells(long)} allows */
		CELL_CAP_EXCEEDED,
		/** the call took longer than {@link Options#timeoutMillis(long)} */
		TIMEOUT,
		/** the SSBN could not be built or has no node for a question (context nodes failed, contradicting finding, engine error) */
		SSBN_FAILED,
		/**
		 * findings have probability zero under the model: the model rules out the values they give, alone or together, so no
		 * posterior exists. All the findings are checked, also those that don't bear on the question (#4652); when that check is
		 * too large to compute, the question is answered with a warning. The message names the question and the findings (#2731). Checked
		 * in double precision, in logarithms, so a probability that is only too small for floats, or for doubles, is not
		 * reported as zero.
		 */
		IMPOSSIBLE_EVIDENCE,
		/**
		 * the question has findings, or its marginals sum to zero or are not numbers, and the double-precision check of the junction
		 * tree's floats could not run (a clique too large for one array, out of memory). Without it the floats can be wrong with no sign
		 * of it, so there is no answer; whether the findings are only improbable or impossible is not known (#2792, #2926). When the
		 * check runs, the question is answered, or fails with {@link #IMPOSSIBLE_EVIDENCE}.
		 */
		EVIDENCE_UNDERFLOW
	}

	/** The call could not be answered: {@link #getCode()} says why, the message says which input or limit. */
	public static final class HeadlessMebnException extends Exception {
		private static final long serialVersionUID = 1L;
		private final ErrorCode code;

		HeadlessMebnException(ErrorCode code, String message) {
			super(message);
			this.code = code;
		}

		HeadlessMebnException(ErrorCode code, String message, Throwable cause) {
			super(message, cause);
			this.code = code;
		}

		/** @return why the call failed */
		public ErrorCode getCode() {
			return code;
		}
	}

	/** Limits and switches of one call; the defaults are no cap, no time limit and pruning on. */
	public static final class Options {
		private boolean prune = true;
		private long maxCells = 0;
		private long timeoutMillis = 0;
		private boolean doublePosterior = false;
		private boolean nodeTables = false;
		private Runnable whenReady;

		/**
		 * @param whenReady runs once in the call, when the entities of the call and of the knowledge base file are on the model and before
		 *                  the network is built; null (default) for nothing. A script can name an entity that only they have, so what
		 *                  checks or translates the scripts has to run here (#3164). They are off the model again after the call.
		 */
		public Options whenReady(Runnable whenReady) {
			this.whenReady = whenReady;
			return this;
		}

		/**
		 * @param nodeTables also return the table of every SSBN node ({@link Result#getNodeTables()}); default false. The
		 *                   golden-table test of the LPD compiler uses it (#2012).
		 */
		public Options nodeTables(boolean nodeTables) {
			this.nodeTables = nodeTables;
			return this;
		}

		/**
		 * @param doublePosterior also sum each answer out in double precision on the SSBN's own junction tree (the method of
		 *                        #2391), recorded beside the float32 posterior and labelled; default false
		 */
		public Options doublePosterior(boolean doublePosterior) {
			this.doublePosterior = doublePosterior;
			return this;
		}

		/** @param prune whether the SSBN step prunes (d-separated and barren nodes); default true */
		public Options prune(boolean prune) {
			this.prune = prune;
			return this;
		}

		/**
		 * @param maxCells largest number of cells a clique table may have; more is a {@link ErrorCode#CELL_CAP_EXCEEDED} error
		 *                 that gives the clique's size. It is checked twice. Before the node tables are filled, a node whose
		 *                 own table (its states times its parents' states) passes the cap is refused at once, with its name
		 *                 and size (#2477): that step cannot be stopped and is where a model with many parents spends its
		 *                 time. After the build, once the junction tree exists, the largest clique is checked. The cap does
		 *                 not bound the time or the memory of the junction tree step itself: use {@link #timeoutMillis(long)}
		 *                 and the JVM's heap size for those. A cap replaces the engine's own table budget, and 0 (default)
		 *                 leaves that budget in place: {@link SSBNTableBudget}, the heap over 2048 bytes a cell (at least 1,048,576) a table and an estimated
		 *                 100,000,000 for the junction tree, checked before any table is built and also reported as
		 *                 {@link ErrorCode#CELL_CAP_EXCEEDED} (#2592).
		 */
		public Options maxCells(long maxCells) {
			this.maxCells = maxCells;
			return this;
		}

		/**
		 * @param timeoutMillis time limit of the call; more is a {@link ErrorCode#TIMEOUT} error. The engine's thread cannot be
		 *                      killed, so it may run on, and the next call waits for it. 0 (default) for no limit.
		 */
		public Options timeoutMillis(long timeoutMillis) {
			this.timeoutMillis = timeoutMillis;
			return this;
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
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "No such UBF file: " + ubfFile);
		}
		if (knowledgeBaseFile != null && !knowledgeBaseFile.isFile()) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "No such PowerLoom file: " + knowledgeBaseFile);
		}
		try {
			String modelHash = sha256(Files.readAllBytes(ubfFile.toPath()));
			String kbHash = knowledgeBaseFile == null ? "none" : sha256(Files.readAllBytes(knowledgeBaseFile.toPath()));
			try (EngineLock.Hold hold = EngineLock.getInstance().acquire(HOLDER)) {
				return new Model((MultiEntityBayesianNetwork) UbfIO.getInstance().load(ubfFile), knowledgeBaseFile, modelHash, kbHash);
			}
		} catch (Exception e) {
			throw new HeadlessMebnException(ErrorCode.LOAD_FAILED, "Cannot load " + ubfFile + ": " + e, e);
		}
	}

	/** {@link #query(Model, List, List, Options)} with the default options (pruning on, no cap, no time limit). */
	public static Result query(Model model, List<Finding> findings, List<Question> questions) throws HeadlessMebnException {
		return query(model, findings, questions, new Options());
	}

	/**
	 * Answers the questions on one SSBN built with the given findings added to the model's own.
	 *
	 * @param model      from {@link #load}
	 * @param findings   extra findings (may be empty or null); not kept after the call
	 * @param questions  the queries (at least one)
	 * @param options    pruning, cell cap and time limit (null for the defaults)
	 * @return one answer per question, the SSBN size and the provenance
	 * @throws HeadlessMebnException see {@link ErrorCode}: an input that is not in the model, a limit that was hit, or an
	 *                               SSBN that could not be built; never a partial answer
	 */
	public static Result query(Model model, List<Finding> findings, List<Question> questions, Options options)
			throws HeadlessMebnException {
		return query(model, null, findings, questions, options);
	}

	/**
	 * Like {@link #query(Model, List, List, Options)}, with entities of the call: instances added to the model for this call
	 * only (a learned MTheory has none of its own), by type name. The new entities of an ordered type, such as time steps, come
	 * after those the model and its PowerLoom file have, in the order given; a call that gives the model's own in another order is
	 * a {@link ErrorCode#BAD_ARGUMENTS} error (they used to have no order, which gave wrong answers, #3550). A name the model already has under the
	 * same type is used as is; a name it has under another type is a {@link ErrorCode#BAD_ARGUMENTS} error that names both
	 * types (it used to be reused silently under its own type, #2437).
	 *
	 * @param entities type name to entity names, or null
	 */
	public static Result query(final Model model, final Map<String, List<String>> entities, final List<Finding> findings,
			final List<Question> questions, Options options) throws HeadlessMebnException {
		if (model == null) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "No model");
		}
		if (questions == null || questions.isEmpty()) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "No question was given");
		}
		final Options opt = options == null ? new Options() : options;
		if (opt.timeoutMillis <= 0) {
			return run(model, entities, findings, questions, opt);
		}
		// With a time limit the call runs on a thread of its own, so this one can give up; the engine cannot be stopped.
		ExecutorService executor = Executors.newSingleThreadExecutor(new ThreadFactory() {
			public Thread newThread(Runnable r) {
				Thread t = new Thread(r, "HeadlessMebn");
				t.setDaemon(true);
				return t;
			}
		});
		Future<Result> future = executor.submit(new Callable<Result>() {
			public Result call() throws Exception {
				return run(model, entities, findings, questions, opt);
			}
		});
		try {
			return future.get(opt.timeoutMillis, TimeUnit.MILLISECONDS);
		} catch (TimeoutException e) {
			future.cancel(true);
			throw new HeadlessMebnException(ErrorCode.TIMEOUT, "The query took more than " + opt.timeoutMillis
					+ " ms; the engine may still be running it, and the next call waits for it");
		} catch (ExecutionException e) {
			if (e.getCause() instanceof HeadlessMebnException) {
				throw (HeadlessMebnException) e.getCause();
			}
			throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "The SSBN could not be built: " + e.getCause(), e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new HeadlessMebnException(ErrorCode.TIMEOUT, "The call was interrupted");
		} finally {
			executor.shutdown();
		}
	}

	/**
	 * The model before a call puts its entities, and the entities and findings of the knowledge-base file, on it: the findings on
	 * each resident node, the entity instances and the order of the steps. So each call leaves the model as it found it (calls are
	 * repeatable, #358).
	 */
	private static final class ModelSnapshot {
		private final MultiEntityBayesianNetwork mebn;
		private final Map<ResidentNode, List<RandomVariableFinding>> findings = new LinkedHashMap<ResidentNode, List<RandomVariableFinding>>();
		private final Set<ObjectEntityInstance> instances = Collections.newSetFromMap(new IdentityHashMap<ObjectEntityInstance, Boolean>());
		private final Set<String> names;
		/** each step with the ones before and after it */
		private final Map<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]> links =
				new IdentityHashMap<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]>();

		/** @param withFindings whether the call may copy a file's findings to the model */
		ModelSnapshot(MultiEntityBayesianNetwork mebn, boolean withFindings) {
			this.mebn = mebn;
			if (withFindings) {
				for (ResidentNode r : mebn.getDomainResidentNodes()) {
					findings.put(r, new ArrayList<RandomVariableFinding>(r.getRandomVariableFindingList()));
				}
			}
			instances.addAll(mebn.getObjectEntityContainer().getListEntityInstances());
			names = new HashSet<String>(mebn.getNamesUsed());
			for (ObjectEntity type : mebn.getObjectEntityContainer().getListEntity()) {
				for (ObjectEntityInstance i : type.getInstanceList()) {
					if (i instanceof ObjectEntityInstanceOrdereable) {
						ObjectEntityInstanceOrdereable step = (ObjectEntityInstanceOrdereable) i;
						links.put(step, new ObjectEntityInstanceOrdereable[] { step.getPrev(), step.getProc() });
					}
				}
			}
		}

		/** Puts back the findings and the order of the steps, and removes the instances that were added since the snapshot. */
		void restore() {
			for (Map.Entry<ResidentNode, List<RandomVariableFinding>> e : findings.entrySet()) {
				e.getKey().getRandomVariableFindingList().retainAll(e.getValue());
			}
			for (ObjectEntityInstance i : new ArrayList<ObjectEntityInstance>(mebn.getObjectEntityContainer().getListEntityInstances())) {
				if (!instances.contains(i)) {
					i.getInstanceOf().removeInstance(i);
					mebn.getObjectEntityContainer().removeEntityInstance(i);
				}
			}
			mebn.getNamesUsed().retainAll(names);
			for (Map.Entry<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]> e : links.entrySet()) {
				e.getKey().setPrev(e.getValue()[0]);
				e.getKey().setProc(e.getValue()[1]);
			}
		}
	}

	/**
	 * The order of an ordered type's steps in a call (#3550): the model's, then those of its facts file, then the call's own new
	 * ones, as the call gives them.
	 *
	 * @param type  the type, before the call's steps are added to it
	 * @param facts the model's facts file, or null
	 * @param given the names in the call
	 * @return the names; null if the model has steps without an order, unless the call names all of them and there is no file
	 * @throws HeadlessMebnException {@link ErrorCode#BAD_ARGUMENTS} if the call has them in another order than the model
	 */
	private static List<String> orderOfSteps(ObjectEntity type, File facts, List<String> given) throws HeadlessMebnException, UBIOException {
		List<String> known = PowerLoomKB.orderWithFile(type, facts);
		boolean ordered = known != null;
		if (!ordered) {
			known = new ArrayList<String>();
			for (ObjectEntityInstanceOrdereable step : ObjectEntityInstanceOrdereable.inOrder(type)) {
				known.add(step.getName());
			}
		}
		// names are compared without case, as the model looks them up
		List<String> inModel = new ArrayList<String>();
		for (String name : known) {
			inModel.add(name.toLowerCase(Locale.ROOT));
		}
		Set<String> inCall = new LinkedHashSet<String>();
		for (String name : given) {
			inCall.add(name.toLowerCase(Locale.ROOT));
		}
		if (!ordered) {
			if (facts != null || !inCall.containsAll(inModel)) {
				return null;
			}
			List<String> order = new ArrayList<String>(inCall);
			for (ObjectEntityInstanceOrdereable step : ObjectEntityInstanceOrdereable.inOrder(type)) { // some may be linked
				ObjectEntityInstanceOrdereable before = step.getPrev();
				if (before != null && order.indexOf(before.getName().toLowerCase(Locale.ROOT)) > order.indexOf(step.getName().toLowerCase(Locale.ROOT))) {
					throw otherOrder(type, given, before.getName() + ", " + step.getName());
				}
			}
			return order;
		}
		int last = -1;
		for (String name : inCall) {
			int at = inModel.indexOf(name);
			int now = at < 0 ? inModel.size() : at; // a new one comes after all of them
			if (now < last) {
				throw otherOrder(type, given, String.join(", ", known) + (last == inModel.size() ? ", and then the new ones" : ""));
			}
			last = now;
		}
		Set<String> order = new LinkedHashSet<String>(inModel);
		order.addAll(inCall);
		return new ArrayList<String>(order);
	}

	private static HeadlessMebnException otherOrder(ObjectEntity type, List<String> given, String known) {
		return new HeadlessMebnException(ErrorCode.BAD_ARGUMENTS, "The call gives the steps of " + type.getName() + " as "
				+ String.join(", ", given) + ", but the model has them in another order: " + known
				+ ". Give the model's steps in its order, or leave them out of the call.");
	}

	/**
	 * Fails the call, naming the nodes, when a resident node of the MTheory declares no states: an unfinished model. The
	 * generator refuses such a model as a whole ({@code LaskeySSBNGenerator.sanityCheck}: one node with no states stops every
	 * query, whatever it asks), and with a knowledge base the failure came first from PowerLoom as "Can't evaluate the term
	 * null", because the node's state concept is an empty {@code (SETOF)} (#2480). A node whose states are the entities of a
	 * type declares that type, so it passes here: its instances may still come from the knowledge base, and the generator
	 * checks it once they are loaded.
	 *
	 * @param mebn the MTheory
	 * @throws HeadlessMebnException {@link ErrorCode#SSBN_FAILED} naming each node that declares no states
	 */
	static void checkEveryNodeHasStates(MultiEntityBayesianNetwork mebn) throws HeadlessMebnException {
		try {
			NumberNotAnsweredException.checkTypes(mebn);
		} catch (NumberNotAnsweredException e) {
			throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, e.getMessage());
		}
		List<String> names = new ArrayList<String>();
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			if (node.getNumber() != null) {
				continue;
			}
			if (node.getPossibleValueLinkList() == null || node.getPossibleValueLinkList().isEmpty()) {
				names.add(node.getName());
			}
		}
		if (!names.isEmpty()) {
			throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "The SSBN could not be built: the model is unfinished, "
					+ names.size() + " resident node(s) declare no states, and the generator refuses a model with any: "
					+ String.join(", ", names));
		}
	}

	/**
	 * Loads the PowerLoom file into the model and the knowledge base.
	 *
	 * @param problems gets the lines that couldn't be used, with their reasons (#3388)
	 * @throws HeadlessMebnException if the file stops making sense, says something else than the model, or can't be read
	 */
	private static void loadFile(MultiEntityBayesianNetwork mebn, KnowledgeBase kb, File file, List<String> problems)
			throws HeadlessMebnException, UBIOException {
		FindingsLoad load;
		try {
			load = FindingsLoad.read(mebn, kb, file);
		} catch (FindingsFile.UnreadableException e) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, e.getMessage(), e);
		}
		if (!load.getDifferences().isEmpty()) {
			// a call can't be asked which values win, so it doesn't choose in silence
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, file.getName() + " has another value than the model: "
					+ load.getDifferences());
		}
		load.apply(null);
		load.complete(kb); // the model can have findings of its own: getMebn() gives it to a script
		if (!load.getUnread().isEmpty()) {
			throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "The findings of these nodes couldn't be read: " + load.getUnread());
		}
		for (FindingsLoad.Problem problem : load.getProblems()) {
			problems.add(problem.getLines().isEmpty() ? problem.toString() : "Line "
					+ problem.getLines().toString().replaceAll("[\\[\\]]", "") + ": " + problem);
		}
	}

	/** The call itself, without a time limit. */
	private static Result run(Model model, Map<String, List<String>> entities, List<Finding> findings, List<Question> questions,
			Options opt) throws HeadlessMebnException {
		MultiEntityBayesianNetwork mebn = model.mebn;
		// the hash covers what the call adds: its entities, then its findings, one line each, in the order given
		StringBuilder callText = new StringBuilder();
		if (entities != null) {
			for (Map.Entry<String, List<String>> e : entities.entrySet()) {
				for (String name : e.getValue()) {
					callText.append("entity ").append(e.getKey()).append(' ').append(name).append('\n');
				}
			}
		}
		if (findings != null) {
			for (Finding f : findings) {
				callText.append(f.node).append('(').append(String.join(",", f.arguments)).append(")=").append(f.state).append('\n');
			}
		}
		// the model keeps the networks that were made from it, to be saved with it; this call's own one would only fill the memory (#4183)
		java.util.Set<SSBN> networksBefore = new java.util.HashSet<SSBN>(mebn.getGeneratedSSBNs());
		String findingsHash = sha256(callText.toString().getBytes(StandardCharsets.UTF_8));
		MEBNQueryService service = new MEBNQueryService();
		List<Query> queries = new ArrayList<Query>();
		for (Question q : questions) {
			ResidentNode node = mebn.getDomainResidentNode(q.node);
			if (node == null) {
				throw new HeadlessMebnException(ErrorCode.UNKNOWN_NODE, "Query on unknown resident node " + q.node);
			}
			if (node.getArgumentList().size() != q.arguments.length) {
				throw new HeadlessMebnException(ErrorCode.BAD_ARGUMENTS, "Query on " + q.node + ": " + node.getArgumentList().size()
						+ " arguments expected, " + q.arguments.length + " given");
			}
			queries.add(service.createQuery(mebn, q.node, q.arguments));
		}
		try (EngineLock.Hold hold = EngineLock.getInstance().acquire(HOLDER)) {
			// The call's entities and findings are put on the model for this call and taken off in the end (finally): the
			// generator reads evidence from the findings kept on the model's resident nodes (as the GUI's findings are), and
			// fillKnowledgeBase copies the model's instances to PowerLoom. The extra findings go into PowerLoom after the file's
			// own facts, so one that contradicts a fact makes PowerLoom raise a clash: an error, not a silent choice.
			List<RandomVariableFinding> added = new ArrayList<RandomVariableFinding>();
			ModelSnapshot snapshot = new ModelSnapshot(mebn, model.knowledgeBaseFile != null);
			Map<ObjectEntity, List<String>> steps = new LinkedHashMap<ObjectEntity, List<String>>(); // the order of each ordered type in the call
			KnowledgeBase kb = null;
			try {
				if (entities != null) {
					for (Map.Entry<String, List<String>> e : entities.entrySet()) {
						ObjectEntity type = mebn.getObjectEntityContainer().getObjectEntityByName(e.getKey());
						if (type == null) {
							throw new HeadlessMebnException(ErrorCode.UNKNOWN_TYPE, "Unknown entity type " + e.getKey());
						}
						if (type.isOrdereable()) {
							steps.put(type, orderOfSteps(type, model.knowledgeBaseFile, e.getValue()));
						}
						for (String name : e.getValue()) {
							ObjectEntityInstance existing = mebn.getObjectEntityContainer().getEntityInstanceByName(name);
							if (existing == null) {
								ObjectEntityInstance instance = type.addInstance(name);
								mebn.getObjectEntityContainer().addEntityInstance(instance);
							} else if (existing.getInstanceOf() != type) {
								// reusing it would query an entity of the wrong type without a word (#2437)
								throw new HeadlessMebnException(ErrorCode.BAD_ARGUMENTS, "Entity " + name + " of the call is given as "
										+ type.getName() + ", but the model has it as " + existing.getInstanceOf().getName());
							}
						}
					}
				}
				List<RandomVariableFinding> extra = new ArrayList<RandomVariableFinding>();
				if (findings != null) {
					for (Finding f : findings) {
						extra.add(toFinding(mebn, f));
					}
				}
				checkEveryNodeHasStates(mebn);
				kb = PowerLoomKB.getNewInstanceKB();
				List<String> problems = new ArrayList<String>();
				if (model.knowledgeBaseFile == null) {
					service.fillKnowledgeBase(mebn, kb);
				} else {
					// The file's findings go onto the resident nodes, which is where the generator reads evidence, as the editors do. Without
					// it a fact of the file such as StarshipClass(ST1) = Freighter never reaches the SSBN (#2406 review). What it adds is
					// taken off in finally. The model's own findings go into the knowledge base too, which the context nodes ask.
					loadFile(mebn, kb, model.knowledgeBaseFile, problems);
				}
				// after the file, which may bring steps that come before the call's own (#3550)
				for (Map.Entry<ObjectEntity, List<String>> e : steps.entrySet()) {
					if (e.getValue() != null) {
						PowerLoomKB.linkInOrder(e.getKey(), e.getValue());
					}
				}
				// an entity the question names must exist, in the model or in the PowerLoom facts: no silent empty answer
				for (Question q : questions) {
					for (String entity : q.arguments) {
						if (mebn.getObjectEntityContainer().getEntityInstanceByName(entity) == null && !kb.existEntity(entity)) {
							throw new HeadlessMebnException(ErrorCode.UNKNOWN_ENTITY, "Query on " + q.node + ": unknown entity " + entity);
						}
					}
				}
				for (RandomVariableFinding f : extra) {
					f.getNode().addRandomVariableFinding(f);
					added.add(f);
					kb.insertRandomVariableFinding(f);
				}
				if (opt.whenReady != null) {
					opt.whenReady.run();
				}
				LaskeySSBNGenerator generator = newGenerator(opt.prune, opt.maxCells);
				SSBN ssbn = service.generateSSBN(queries, kb, generator);
				// a call that changes the model before it asks (whenReady) can't use what another one found
				if (opt.whenReady != null || !model.findingsTrueTogether.contains(findingsHash)) {
					service.checkFindingsTogether(ssbn, kb, generator, null); // before the answers, which take its warning
					if (opt.whenReady == null && ssbn != null && !ssbn.isFindingsImpossible() && !isNotChecked(ssbn)) {
						model.findingsTrueTogether.add(findingsHash);
					}
				}
				Result result = answers(ssbn, questions, opt, model, findingsHash);
				refuseContradictions(ssbn, mebn, questions.get(0)); // after the answers, whose own message is closer to the question
				result.knowledgeBaseProblems = Collections.unmodifiableList(problems);
				return result;
			} catch (HeadlessMebnException e) {
				throw e;
			} catch (Exception e) {
				// the engine may wrap the early cell cap of newGenerator: give it its own code, not SSBN_FAILED
				for (Throwable t = e; t != null; t = t.getCause()) {
					if (t instanceof FamilyTooLarge || t instanceof SSBNTableTooLargeException) {
						throw new HeadlessMebnException(ErrorCode.CELL_CAP_EXCEEDED, t.getMessage(), t);
					}
					if (t instanceof ImpossibleNumbersException || t instanceof ImpossibleEvidenceException) {
						throw new HeadlessMebnException(ErrorCode.IMPOSSIBLE_EVIDENCE, t.getMessage(), t);
					}
				}
				// these say what is wrong
				boolean forTheUser = (e instanceof ImplementationRestrictionException || e instanceof ScriptException || e instanceof SSBNNodeGeneralException) && e.getMessage() != null;
				throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "The SSBN could not be built: " + (forTheUser ? e.getMessage() : e), e);
			} finally {
				// Take the call's PowerLoom modules out of the engine, whether the call worked or not. PowerLoom is one engine per JVM
				// and finalises the definitions it still holds on every later call: a definition left over from a call whose SSBN
				// failed (a context node that cannot be evaluated, a node with no states) made every later call fail too, on any
				// model ("Can't evaluate the term null"), or hang (#1771, found by the golden tests). Modules that stay, even
				// emptied, pile up call after call and slow every later one (#2617). Destroying a module removes what it holds, so
				// it is not emptied first: that was a fifth of a query. Another kind of knowledge base is emptied, as before.
				if (kb != null) {
					try {
						if (kb instanceof PowerLoomKB) {
							((PowerLoomKB) kb).destroy();
						} else {
							kb.clearKnowledgeBase();
						}
					} catch (RuntimeException e) {
						Debug.println(HeadlessMebn.class, "Could not remove the call's PowerLoom modules", e);
						// the modules are still in the engine with what the call put in them: empty them at least, which is what
						// kept calls apart before destroy() existed (#1771). A knowledge base whose destroy() failed still allows it.
						try {
							kb.clearKnowledgeBase();
						} catch (RuntimeException e2) {
							Debug.println(HeadlessMebn.class, "Could not empty the call's PowerLoom modules either", e2);
						}
					}
				}
				for (RandomVariableFinding f : added) {
					f.getNode().removeRandomVariableFinding(f);
				}
				mebn.getGeneratedSSBNs().retainAll(networksBefore);
				snapshot.restore();
			}
		}
	}

	/** Fails when the model's findings can't all be true, also those that the SSBN of the question lacks (#4652). */
	private static void refuseContradictions(SSBN ssbn, MultiEntityBayesianNetwork mebn, Question q) throws HeadlessMebnException {
		if (ssbn == null || !ssbn.isFindingsImpossible()) {
			return;
		}
		List<String> findings = new ArrayList<String>();
		for (RandomVariableFinding f : FindingsTogether.findings(mebn)) {
			List<String> arguments = new ArrayList<String>();
			for (unbbayes.prs.mebn.entity.ObjectEntityInstance entity : f.getArguments()) {
				arguments.add(entity.getName());
			}
			findings.add(f.getNode().getName() + "(" + String.join(",", arguments) + ") = " + f.getState().getName());
		}
		throw new HeadlessMebnException(ErrorCode.IMPOSSIBLE_EVIDENCE, "The findings have probability zero under the model, so "
				+ q.node + "(" + String.join(",", q.arguments) + ") has no posterior: the model rules out "
				+ (findings.size() == 1 ? "the finding " : "these findings, alone or together: ") + String.join("; ", findings));
	}

	private static boolean isNotChecked(SSBN ssbn) {
		return ssbn != null && ssbn.getWarningList() != null
				&& ssbn.getWarningList().stream().anyMatch(w -> w.getCode() == SSBNWarning.FINDINGS_NOT_CHECKED);
	}

	/**
	 * The Laskey generator with the parameters of the GUI's query: initialise, build, prune (unless switched off), generate the
	 * tables. With a cell cap, the tables are not generated when one of them alone would pass the cap (#2477): see
	 * {@link #largestFamily(SSBN, long, CountingChains)}.
	 *
	 * @param prune    whether the SSBN step prunes
	 * @param maxCells the call's {@link Options#maxCells(long)}; 0 for no cap
	 */
	private static LaskeySSBNGenerator newGenerator(boolean prune, final long maxCells) {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, prune ? "true" : "false");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters) {
			@Override
			protected void checkTables(SSBN ssbn, CountingChains chains) throws SSBNTableTooLargeException {
				// Filling the tables is the step that cannot be stopped and may run for hours: a node whose own table would
				// pass the cap is refused before it starts, since the clique that holds that table would pass it anyway.
				// A node with a counting chain (#2593) never gets that table.
				if (maxCells > 0) {
					String refused = largestFamily(ssbn, maxCells, chains);
					if (refused != null) {
						throw new FamilyTooLarge(refused);
					}
				}
				super.checkTables(ssbn, chains);
			}

			@Override
			protected boolean isAbleToUseCountingChains() {
				return isUsingOwnTableStep(); // only the check above differs from the generator itself
			}
		};
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		if (maxCells > 0) {
			// the call's cap replaces the engine's default table budget (#2592), so a cap above it is honoured
			generator.setMaxTableCells(maxCells);
		}
		// No step-by-step log: nothing here reads it, and with a log the generator also saves every SSBN as an XMLBIF file under
		// examples/MEBN/SSBN of the working folder (SSBNDebugInformationUtil), which was 28% of the time of a query (#2617); that save
		// is off by default since #2778, and the log is still not needed here.
		generator.setLogEnabled(false);
		return generator;
	}

	/**
	 * Looks for a node of the built (and pruned) SSBN whose table, the node's states times the states of each of its parents,
	 * has more cells than {@code maxCells}, before the tables are generated (#2477).
	 *
	 * <p>A node's table is part of a clique of the junction tree (moralisation joins a node and its parents), so a node over
	 * the cap means a clique over the cap: the call would be refused by {@link Options#maxCells(long)} anyway, after the
	 * engine spent minutes or hours filling the table (LahoreBombing33 to 35: an "any" over every agent and venue gives
	 * {@code IsAgentOf} 17 parents, about 3.9e8 cells). Parents the table step adds later (context fathers) only make tables
	 * larger, so the count here never refuses a call the cap would let through.</p>
	 *
	 * @param ssbn     the SSBN after the structure step, with its simple nodes
	 * @param maxCells the cap, more than 0
	 * @param chains   the chains of the SSBN: a node with one never gets its full table (#2593); null for none
	 * @return a message that names the first node over the cap, its size and why it has no chain, or null when every table fits
	 */
	static String largestFamily(SSBN ssbn, long maxCells, CountingChains chains) {
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			long cells = states(node);
			for (SimpleSSBNNode parent : node.getParents()) {
				cells = saturatedProduct(cells, states(parent));
			}
			if (cells > maxCells && (chains == null || chains.getChain(node) == null)) {
				String reason = chains == null ? null : chains.getReason(node);
				// the same words as the clique check of answers(), "N cells (V variables)": the node and its parents
				return "The table of SSBN node " + node + " has "
						+ (cells == Long.MAX_VALUE ? "more than " + Long.MAX_VALUE : String.valueOf(cells))
						+ " cells (" + (node.getParents().size() + 1) + " variables), more than the cap of " + maxCells
						+ "; it was refused before it was built"
						+ (reason == null ? "" : "." + SSBNTableBudget.noChain(reason));
			}
		}
		return null;
	}

	/** @return the number of states the node's table gives it: its resident node's states, entity states included */
	private static long states(SimpleSSBNNode node) {
		return Math.max(1, node.getResidentNode().getPossibleValueListIncludingEntityInstances().size());
	}

	/** @return a times b, or {@link Long#MAX_VALUE} when that does not fit in a long (a and b are at least 1) */
	private static long saturatedProduct(long a, long b) {
		return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
	}

	/**
	 * The double-precision pass that checks a question's float marginals; a field so that a test can make it fail.
	 * For tests only: production code never assigns it (the module runs no tests in parallel in one JVM).
	 */
	static java.util.function.BiFunction<ProbabilisticNetwork, ProbabilisticNode, double[]> exactPass = (net, node) -> LogPosterior.of(net, node).posterior;

	/**
	 * How far a float marginal may be from the double-precision pass before the pass gives the answer (#2926). The ordinary rounding of
	 * the junction tree's floats stays well below it.
	 */
	static final double FLOAT_TOLERANCE = 1e-5;

	/** @return whether a node of the propagated network has a finding; the core makes likelihood evidence a finding on a virtual node */
	private static boolean hasFindings(ProbabilisticNetwork net) {
		for (Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode && ((ProbabilisticNode) n).hasEvidence()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @return whether the double-precision pass must give the answer: a float marginal is more than {@link #FLOAT_TOLERANCE} from the
	 *         pass's, or not a number, or 0 for a state that the pass says is possible (#3190). Such a zero is within the tolerance, but
	 *         it says "impossible", and its logarithm is minus infinity
	 */
	private static boolean differs(double[] marginals, double[] exact) {
		for (int i = 0; i < marginals.length; i++) {
			if (!(Math.abs(marginals[i] - exact[i]) <= FLOAT_TOLERANCE) || marginals[i] == 0 && exact[i] > 0) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The double-precision posterior of a question whose float marginals need a check: every question of a network with findings
	 * (#2926), because many findings that contradict each other can push a state out of the range of floats for good, and what is left
	 * still adds up to 1; and any marginals that sum to zero or are not numbers (#2731, #2792).
	 * <ul>
	 * <li>The findings are possible: this is the posterior, and the caller answers with it where the floats differ from it.</li>
	 * <li>The findings have probability exactly zero: the call fails with {@link ErrorCode#IMPOSSIBLE_EVIDENCE}, naming the question
	 * and the findings of its SSBN.</li>
	 * <li>The pass cannot run: the call fails with {@link ErrorCode#EVIDENCE_UNDERFLOW}. The floats are not returned unchecked, even if
	 * they look normal.</li>
	 * </ul>
	 *
	 * @return the posterior, in the node's state order
	 */
	private static double[] exactOrRefuse(SSBN ssbn, ProbabilisticNetwork net, ProbabilisticNode node, Question q)
			throws HeadlessMebnException {
		String name = q.node + "(" + String.join(",", q.arguments) + ")";
		double[] exact;
		try {
			exact = exactPass.apply(net, node);
		} catch (RuntimeException e) {
			throw underflow(name, String.valueOf(e.getMessage()), e);
		} catch (OutOfMemoryError e) {
			throw underflow(name, "out of memory", null);
		}
		double sum = 0;
		boolean numbers = exact != null;
		if (numbers) {
			for (double d : exact) {
				numbers &= !Double.isNaN(d) && !Double.isInfinite(d) && d >= 0;
				sum += d;
			}
		}
		if (numbers && sum > 0) {
			return exact;
		}
		if (exact != null && !numbers && !allNaN(exact)) {
			throw underflow(name, "the double-precision pass gave " + java.util.Arrays.toString(exact), null);
		}
		List<String> findings = new ArrayList<String>();
		for (SimpleSSBNNode f : ssbn.getFindingList()) {
			if (f.getProbNode() != null && f.getState() != null) {
				findings.add(f.getShortName() + " = " + f.getState().getName());
			}
		}
		throw new HeadlessMebnException(ErrorCode.IMPOSSIBLE_EVIDENCE, "The findings have probability zero under the model, so "
				+ name + " has no posterior: the model rules out "
				+ (findings.isEmpty() ? "the evidence of its SSBN" : (findings.size() == 1 ? "the finding " : "these findings, alone or together: ")
						+ String.join("; ", findings)));
	}

	private static boolean allNaN(double[] x) {
		for (double d : x) {
			if (!Double.isNaN(d)) {
				return false;
			}
		}
		return true;
	}

	private static HeadlessMebnException underflow(String question, String why, Throwable cause) {
		return new HeadlessMebnException(ErrorCode.EVIDENCE_UNDERFLOW, "No safe answer for " + question + ": with findings, the junction "
				+ "tree's floats can be wrong without a sign, so they are checked in double precision, and that check could not run: "
				+ why, cause);
	}

	/** The early cell cap of {@link #newGenerator(boolean, long)}: thrown inside the engine, read back as {@link ErrorCode#CELL_CAP_EXCEEDED}. */
	private static final class FamilyTooLarge extends RuntimeException {
		private static final long serialVersionUID = 1L;

		FamilyTooLarge(String message) {
			super(message);
		}
	}

	/** Resolves the names of a finding against the MTheory, without changing it. */
	static RandomVariableFinding toFinding(MultiEntityBayesianNetwork mebn, Finding f) throws HeadlessMebnException {
		ResidentNode node = mebn.getDomainResidentNode(f.node);
		if (node == null) {
			throw new HeadlessMebnException(ErrorCode.UNKNOWN_NODE, "Finding on unknown resident node " + f.node);
		}
		if (node.getArgumentList().size() != f.arguments.length) {
			throw new HeadlessMebnException(ErrorCode.BAD_ARGUMENTS, "Finding on " + f.node + ": " + node.getArgumentList().size()
					+ " arguments expected, " + f.arguments.length + " given");
		}
		ObjectEntityInstance[] arguments = new ObjectEntityInstance[f.arguments.length];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = mebn.getObjectEntityContainer().getEntityInstanceByName(f.arguments[i]);
			if (arguments[i] == null) {
				throw new HeadlessMebnException(ErrorCode.UNKNOWN_ENTITY, "Finding on " + f.node + ": unknown entity " + f.arguments[i]);
			}
		}
		if (NumberFindings.isNumber(node)) {
			NumberEntity number = NumberEntity.read(f.state);
			if (number == null || !NumberFindings.fits(node, number.getValue())) {
				throw new HeadlessMebnException(ErrorCode.UNKNOWN_STATE, "Finding on " + f.node + ": " + f.state
						+ (number == null ? " isn't a number" : " doesn't fit " + NumberFindings.typeOf(node)));
			}
			return new RandomVariableFinding(node, arguments, number, mebn);
		}
		StateLink state = node.getPossibleValueByName(f.state);
		if (state == null) {
			throw new HeadlessMebnException(ErrorCode.UNKNOWN_STATE, "Finding on " + f.node + ": unknown state " + f.state);
		}
		Entity value = state.getState();
		return new RandomVariableFinding(node, arguments, value, mebn);
	}

	/** Reads the posteriors of the questions off the SSBN, after the size checks. */
	private static Result answers(SSBN ssbn, List<Question> questions, Options opt, Model model, String findingsHash)
			throws HeadlessMebnException {

		ProbabilisticNetwork net = ssbn == null ? null : ssbn.getProbabilisticNetwork();
		if (net == null) {
			throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "The SSBN is empty: no network was built");
		}
		int largest = 0;
		long largestCells = 0;
		long totalCells = 0;
		if (net.getJunctionTree() != null) {
			for (Clique clique : net.getJunctionTree().getCliques()) {
				largest = Math.max(largest, clique.getNodes().size());
				long cells = clique.getProbabilityFunction().tableSize();
				largestCells = Math.max(largestCells, cells);
				totalCells += cells;
			}
		}
		if (opt.maxCells > 0 && largestCells > opt.maxCells) {
			throw new HeadlessMebnException(ErrorCode.CELL_CAP_EXCEEDED, "The largest clique has " + largestCells + " cells ("
					+ largest + " variables), more than the cap of " + opt.maxCells);
		}
		NumberNetwork numbers = ssbn.getNumbers();
		// the core has checked the findings then, and it can keep weights that the tables, which the pass reads, have no room for
		boolean observed = numbers != null && numbers.hasObservedNumber();
		boolean findings = !observed && hasFindings(net);
		List<Answer> answers = new ArrayList<Answer>();
		for (Question q : questions) {
			StringBuilder name = new StringBuilder(q.node).append("__");
			for (int i = 0; i < q.arguments.length; i++) {
				name.append(i > 0 ? "_" : "").append(q.arguments[i]);
			}
			ProbabilisticNode node = find(net, name.toString());
			if (node == null) {
				throw new HeadlessMebnException(ErrorCode.SSBN_FAILED, "No SSBN node was built for " + q.node + "("
						+ String.join(",", q.arguments) + "): its context nodes failed or the model has no distribution for it");
			}
			List<String> states = new ArrayList<String>();
			double[] marginals = new double[node.getStatesSize()];
			double sum = 0;
			for (int i = 0; i < marginals.length; i++) {
				states.add(node.getStateAt(i));
				// the network keeps floats: go through the float's own decimal form, so 0.1f is written 0.1
				marginals[i] = Double.parseDouble(Float.toString(node.getMarginalAt(i)));
				sum += marginals[i];
			}
			boolean value = observed && numbers.isObserved(node);
			if (value) { // the network has only the value and "other"
				states = numbers.getStates(node);
				marginals = numbers.getBeliefs(node);
			}
			String precision = PRECISION;
			double[] exact = findings || !(sum > 0) ? exactOrRefuse(ssbn, net, node, q) : null;
			if (exact != null && differs(marginals, exact)) {
				marginals = exact;
				precision = PRECISION_DOUBLE;
			}
			double[] doubleMarginals = null;
			String doubleError = null;
			if (opt.doublePosterior && observed) {
				doubleError = "a number was observed, and the double-precision pass can't read the weights of its value";
			} else if (opt.doublePosterior) {
				try {
					doubleMarginals = LogPosterior.of(net, node).posterior;
				} catch (RuntimeException e) {
					doubleError = e.getMessage();
				} catch (OutOfMemoryError e) {
					doubleError = "out of memory in the double-precision pass";
				}
			}
			Answer answer = new Answer(q.node, q.arguments, node.getName(), states, marginals, doubleMarginals, doubleError, precision);
			if (numbers != null) {
				about(answer, numbers, node);
			}
			answers.add(answer);
		}
		Result result = new Result(answers, opt.prune, opt.doublePosterior, net.getNodeCount() - ssbn.getHelperNodes().size(),
				ssbn.getHelperNodes().size(), largest, largestCells, totalCells, model,
				findingsHash);
		List<String> warnings = new ArrayList<String>();
		for (SSBNWarning warning : ssbn.getWarningList() == null ? new ArrayList<SSBNWarning>() : ssbn.getWarningList()) {
			warnings.add(warning.getExplanation() + "\n" + warning.getDetalhedExplanation());
			for (Answer answer : answers) {
				if (warning.isLeavingOut() && "exact".equals(answer.label)) {
					answer.label = "approximate";
					answer.labelReason = warning.getExplanation();
				}
			}
		}
		result.warnings = Collections.unmodifiableList(warnings);
		if (opt.nodeTables) {
			result.nodeTables = Collections.unmodifiableSortedMap(nodeTables(net, ssbn.getHelperNodes()));
		}
		return result;
	}

	/** What the core knows about the answer, in a network with a number (#2595). */
	private static void about(Answer answer, NumberNetwork numbers, ProbabilisticNode node) {
		AnswerPrecision label = numbers.getPrecision(node);
		if (numbers.isNumber(node)) {
			NumericSummary summary = numbers.getSummary(node);
			label = summary.getPrecision();
			if (summary.isKnownInside()) {
				answer.average = summary.average();
				NumericSummary.End[] ends = summary.between(.9);
				answer.nineOfTen = new double[] { ends[0].getValue(), ends[1].getValue() };
				answer.wideStep = summary.getWideStep();
			}
		}
		answer.label = label.isExact() ? "exact" : "approximate";
		answer.labelReason = numbers.getReason(label);
	}

	/** The table of every probabilistic node of the network, by node name (#2012). */
	private static SortedMap<String, NodeTable> nodeTables(ProbabilisticNetwork net, java.util.Set<Node> helpers) {
		SortedMap<String, NodeTable> tables = new TreeMap<String, NodeTable>();
		for (Node n : net.getNodes()) {
			if (!(n instanceof ProbabilisticNode)) {
				continue;	// decision and utility nodes have no table the LPD compiler fills
			}
			PotentialTable cpt = ((ProbabilisticNode) n).getProbabilityFunction();
			List<String> variables = new ArrayList<String>();
			for (int i = 0; i < cpt.getVariablesSize(); i++) {
				variables.add(cpt.getVariableAt(i).getName());
			}
			// the float cells as they are: the decimal form is made only when asked (getValues), since a table can have 400,000
			// cells and the golden run reads every table of every SSBN (#2012)
			float[] cells = new float[cpt.tableSize()];
			for (int i = 0; i < cells.length; i++) {
				cells[i] = cpt.getValue(i);
			}
			tables.put(n.getName(), new NodeTable(n.getName(), variables, cells, helpers.contains(n)));
		}
		return tables;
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
