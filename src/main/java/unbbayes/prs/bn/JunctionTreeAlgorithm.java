package unbbayes.prs.bn;

import java.util.LinkedHashSet;
import java.awt.Color;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Map.Entry;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.BooleanSupplier;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.prs.bn.cpt.impl.InCliqueConditionalProbabilityExtractor;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.id.IInfluenceDiagramInferenceAlgorithm;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;
import unbbayes.util.dseparation.impl.MSeparationUtility;
import unbbayes.util.extension.bn.inference.IAlgorithmChainEntry;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import unbbayes.util.extension.bn.inference.IMutualInformationAlgorithm;
import unbbayes.util.extension.bn.inference.IPermanentEvidenceInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IRandomVariableAwareInferenceAlgorithm;

/**
 * Class for junction tree compiling algorithm. It includes basic consistency
 * check for single entity networks.
 * 
 * By now, this is still a wrapper for {@link ProbabilisticNetwork#compile()}.
 * 
 * TODO gradually migrate attributes in {@link SingleEntityNetwork} and
 * {@link ProbabilisticNetwork} related to compilation routine to this class.
 * <br/>
 * This class does not update the GUI by itself (issue #40), so it can be used headless
 * (e.g. as a library or in a server). The GUI registers an
 * {@link IInferenceAlgorithmListener} (unbbayes.gui.option.JunctionTreeAlgorithmGUIListener)
 * which, when it has a window, makes sure the compilation pane is present
 * after {@link #run()} and updates the status label after {@link #reset()} and {@link #propagate()}.
 * 
 * @author Shou Matsumoto
 *
 */
public class JunctionTreeAlgorithm implements INetworkTranslationAlgorithm,
		IRandomVariableAwareInferenceAlgorithm,
		IPermanentEvidenceInferenceAlgorithm,
		IInfluenceDiagramInferenceAlgorithm, IAlgorithmChainEntry,
		IMutualInformationAlgorithm {

	private ProbabilisticNetwork net;

	/**
	 * This is the default instance of a builder for instantiating new
	 * {@link JunctionTree}
	 */
	public static final IJunctionTreeBuilder DEFAULT_JUNCTION_TREE_BUILDER = new DefaultJunctionTreeBuilder();

	private IJunctionTreeBuilder junctionTreeBuilder = DEFAULT_JUNCTION_TREE_BUILDER;

	/** Restarts of the triangulation (#2109): seeded orders tried after the first one when its largest clique is above the threshold. */
	public static final int DEFAULT_TRIANGULATION_RESTARTS = 150;
	/** Cells of the largest clique of the first order above which {@link #triangulate(ProbabilisticNetwork)} runs the restarts. */
	public static final long DEFAULT_TRIANGULATION_RESTART_THRESHOLD_CELLS = 1L << 20;
	/** Seed of the first restart; restart <code>i</code> uses this plus <code>i</code>. */
	public static final long DEFAULT_TRIANGULATION_RESTART_SEED = 2109L;
	/** The restarts end once this many in a row bring no improvement (a count, so the result does not depend on the machine). */
	public static final int DEFAULT_TRIANGULATION_PATIENCE = 40;
	/**
	 * Safety net only: the restarts stop after this many milliseconds, keeping the best order found, and
	 * {@link TriangulationReport#isSafetyNetFired()} says so. The result must not depend on the speed of the machine, so the limit
	 * that counts is the number of restarts; with the defaults the networks of the tests and of H9 finish far below this.
	 */
	public static final long DEFAULT_TRIANGULATION_SAFETY_NET_MILLIS = 300000L;

	private int triangulationRestarts = DEFAULT_TRIANGULATION_RESTARTS;
	private long triangulationRestartThresholdCells = DEFAULT_TRIANGULATION_RESTART_THRESHOLD_CELLS;
	private long triangulationRestartSeed = DEFAULT_TRIANGULATION_RESTART_SEED;
	private int triangulationPatience = DEFAULT_TRIANGULATION_PATIENCE;
	private long triangulationSafetyNetMillis = DEFAULT_TRIANGULATION_SAFETY_NET_MILLIS;
	private TriangulationReport lastTriangulationReport = null;
	/** Random ties for {@link #getEliminationNode(List)} during a restart; null in the first, deterministic order. */
	private Random tieBreaker = null;
	private boolean tieBreakerUsed = false;

	/** @return how many seeded orders {@link #triangulate(ProbabilisticNetwork)} may try after the first one; 0 turns the restarts off. */
	public int getTriangulationRestarts() { return triangulationRestarts; }
	public void setTriangulationRestarts(int restarts) { this.triangulationRestarts = restarts; }
	public long getTriangulationRestartThresholdCells() { return triangulationRestartThresholdCells; }
	public void setTriangulationRestartThresholdCells(long cells) { this.triangulationRestartThresholdCells = cells; }
	public long getTriangulationRestartSeed() { return triangulationRestartSeed; }
	public void setTriangulationRestartSeed(long seed) { this.triangulationRestartSeed = seed; }
	public int getTriangulationPatience() { return triangulationPatience; }
	public void setTriangulationPatience(int restarts) { this.triangulationPatience = restarts; }
	public long getTriangulationSafetyNetMillis() { return triangulationSafetyNetMillis; }
	public void setTriangulationSafetyNetMillis(long millis) { this.triangulationSafetyNetMillis = millis; }

	/** @return what the last {@link #triangulate(ProbabilisticNetwork)} did, or null if it has not run. */
	public TriangulationReport getLastTriangulationReport() { return lastTriangulationReport; }

	/**
	 * What one {@link JunctionTreeAlgorithm#triangulate(ProbabilisticNetwork)} did (#2109): the largest clique of the first, deterministic
	 * min-fill order and of the order that was kept, so a caller can report both with no per-network tuning.
	 */
	public static final class TriangulationReport {
		private final long firstLargestCliqueCells;
		private final long firstTotalCells;
		private final long chosenLargestCliqueCells;
		private final long chosenTotalCells;
		private final int restartsRun;
		private final int chosenRestart;
		private final boolean safetyNetFired;
		private final int restartsAllowed;
		private final int patience;
		private final long seed;
		private final long thresholdCells;

		TriangulationReport(long[] first, long[] chosen, int restartsRun, int chosenRestart, boolean safetyNetFired,
				JunctionTreeAlgorithm settings) {
			this.restartsAllowed = settings.triangulationRestarts;
			this.patience = settings.triangulationPatience;
			this.seed = settings.triangulationRestartSeed;
			this.thresholdCells = settings.triangulationRestartThresholdCells;
			this.firstTotalCells = first[0];
			this.firstLargestCliqueCells = first[1];
			this.chosenTotalCells = chosen[0];
			this.chosenLargestCliqueCells = chosen[1];
			this.restartsRun = restartsRun;
			this.chosenRestart = chosenRestart;
			this.safetyNetFired = safetyNetFired;
		}

		/** @return cells of the largest clique of the plain deterministic order. */
		public long getFirstLargestCliqueCells() { return firstLargestCliqueCells; }
		public long getFirstTotalCells() { return firstTotalCells; }
		/** @return cells of the largest clique of the order that was kept (equal to the first one when no restart was better). */
		public long getChosenLargestCliqueCells() { return chosenLargestCliqueCells; }
		public long getChosenTotalCells() { return chosenTotalCells; }
		/** @return how many restarts were run (0 when the first order was under the threshold). */
		public int getRestartsRun() { return restartsRun; }
		/** @return the index of the restart that was kept, or -1 when the first order was kept. */
		public int getChosenRestart() { return chosenRestart; }
		/** @return the settings this triangulation ran with: the most restarts allowed (150 by default), the patience, the seed and the threshold. */
		public int getRestartsAllowed() { return restartsAllowed; }
		public int getPatience() { return patience; }
		public long getSeed() { return seed; }
		public long getThresholdCells() { return thresholdCells; }
		/** @return true if the wall-clock safety net stopped the restarts before the planned number: the result then depends on the machine. */
		public boolean isSafetyNetFired() { return safetyNetFired; }
	}

	/** Load resource file from util */
	private static ResourceBundle utilResource = unbbayes.util.ResourceController
			.newInstance()
			.getBundle(unbbayes.util.resources.UtilResources.class.getName());

	/** Load resource file from this package */
	protected static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance()
			.getBundle(unbbayes.prs.bn.resources.BnResources.class.getName());

	private List<IJunctionTreeCommand> verifyConsistencyCommandList;

	private List<INode> sortedDecisionNodes = new ArrayList<INode>(0);

//	private List<Edge> markovArc = new ArrayList<Edge>(0);
//
//	private List<Edge> markovArcCpy = new ArrayList<Edge>(0);

	private List<IInferenceAlgorithmListener> inferenceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>(
			0);

	private String virtualNodePrefix = "V_";

	/** Only for an algorithm without a network; see {@link #getVirtualNodesToCliquesAndSeparatorsMap()}. */
	private Map<INode, Collection<IRandomVariable>> virtualNodesToCliquesAndSeparatorsMap = new LinkedHashMap<INode, Collection<IRandomVariable>>();

	/**
	 * Greater than zero while the listeners' {@link IInferenceAlgorithmListener#onBeforePropagate(IInferenceAlgorithm)}
	 * run in {@link #propagate(Clique, boolean)}. {@link #DEFAULT_INFERENCE_ALGORITHM_LISTENER} creates the
	 * virtual nodes of likelihood evidence and then calls {@link #reset()} to re-enter the findings, so
	 * {@link #reset()} must keep the virtual nodes in that case (issue #142).
	 */
	private int beforePropagateDepth = 0;

	private float virtualNodePositionRandomness = 400;

	/** Default value of {@link #getLikelihoodExtractor()} */
	public static final ILikelihoodExtractor DEFAULT_LIKELIHOOD_EXTRACTOR = LikelihoodExtractor
			.newInstance();

	private ILikelihoodExtractor likelihoodExtractor = DEFAULT_LIKELIHOOD_EXTRACTOR;

	private boolean isToCalculateJointProbabilityLocally = true;

	private boolean isToUseEstimatedTotalProbability = true;

	private boolean isToConnectParentsWhenAbsorbingNode = true;

	/** This is a default instance of {@link #getMSeparationUtility()} */
	public static final MSeparationUtility DEFAULT_MSEPARATION_UTILITY = MSeparationUtility
			.newInstance();

	private MSeparationUtility mseparationUtility = DEFAULT_MSEPARATION_UTILITY;

	private boolean isToDeleteEmptyCliques = false;

	private boolean isDecisionTotalOrderRequired = true;

	private boolean isToUsePotentialTableEntropy = true;

	private boolean isPrintNetDebugMetrics = Debug.isDebugMode();

//	/**
//	 * Joint probability calculation with up to this amount of nodes will use optimization.
//	 */
//	private int numNodesJointProbabilityOptimizationThreshold = 3;

//	/** Set of nodes detected when {@link #run()} was executed the previous time */
//	private Collection<INode> nodesPreviousRun = new HashSet<INode>();
//	
//	/** Set of arcs (edges) detected when {@link #run()} was executed the previous time */
//	private Collection<Edge> edgesPreviousRun  = new HashSet<Edge>();

	/** This is the error margin used when comparing probabilities */
	public static final float ERROR_MARGIN = 0.00005f;

	/**
	 * Probability to be considered effectively as zero in
	 * {@link #FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER}
	 */
	public static final float VIRTUAL_ZERO_PROBABILITY = 1E-20f;

	/**
	 * This is a default instance of a node with only 1 state. Use this instance
	 * if you want to have nodes with 1 state not to occupy too much space in
	 * memory
	 */
	public static final ProbabilisticNode ONE_STATE_PROBNODE = new ProbabilisticNode() {
		private static final long serialVersionUID = -433609923386089166L;

		// TODO do not allow edit

		/*
		 * (non-Javadoc)
		 * 
		 * @see unbbayes.prs.bn.ProbabilisticNode#clone(double)
		 */
		public ProbabilisticNode clone(double radius) {
			return this;
		}

		/*
		 * (non-Javadoc)
		 * 
		 * @see unbbayes.prs.bn.ProbabilisticNode#clone()
		 */
		public Object clone() {
			return this;
		}

		/*
		 * (non-Javadoc)
		 * 
		 * @see unbbayes.prs.bn.ProbabilisticNode#basicClone()
		 */
		public ProbabilisticNode basicClone() {
			return this;
		}
	};
	static {
//		ONE_STATE_PROBNODE = new ProbabilisticNode();
		ONE_STATE_PROBNODE.setName("PROB_NODE_WITH_SINGLE_STATE");
		// copy states
		ONE_STATE_PROBNODE.appendState("VIRTUAL_STATE");
		ONE_STATE_PROBNODE.initMarginalList(); // guarantee that marginal list
												// is initialized
		ONE_STATE_PROBNODE.setMarginalAt(0, 1f); // set the only state to 100%
	}

	/**
	 * This listener can be used if you want the junction tree algorithm not to
	 * reset the clique potentials before each propagation. This listener also
	 * clears all virtual nodes automatically at the end of the propagation.
	 * 
	 * @see #DEFAULT_INFERENCE_ALGORITHM_LISTENER
	 * @see #clearVirtualNodes()
	 */
	public static final IInferenceAlgorithmListener CLEAR_VIRTUAL_NODES_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}
			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork net = (SingleEntityNetwork) algorithm
						.getNetwork();

				if (net.isHybridBN()) {
					// TODO use resource file instead
					throw new IllegalArgumentException(algorithm.getName()
							+ " cannot handle continuous nodes. \n\n Please, go to the Global Options and choose another inference algorithm.");
				}
			}

		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Add virtual nodes. This code was added here (before propagation)
		 * because we need current marginal (i.e. prior probabilities) to
		 * calculate likelihood ratio of soft evidence by using Jeffrey's rule.
		 */
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			// we will iterate on all nodes and check whether they have
			// soft/likelihood evidences. If so, create virtual nodes
			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork net = (SingleEntityNetwork) algorithm
						.getNetwork();
				// iterate in a new list, because net.getNodes may suffer
				// concurrent changes because of virtual nodes.
				for (Node n : new ArrayList<Node>(net.getNodes())) {
					if (n instanceof TreeVariable) {
						TreeVariable node = (TreeVariable) n;
						if (node.hasEvidence()) {
							if (node.hasLikelihood()) {
								if (algorithm instanceof JunctionTreeAlgorithm) {
									JunctionTreeAlgorithm jt = (JunctionTreeAlgorithm) algorithm;
									// Enter the likelihood as virtual nodes
									try {
										// prepare list of nodes to add
										// soft/likelihood evidence
										List<INode> evidenceNodes = new ArrayList<INode>();
										evidenceNodes.add(node); // the main
																	// node is
																	// the one
																	// carrying
																	// the
																	// likelihood
																	// ratio
										// if conditional soft evidence, add all
										// condition nodes (if non-conditional,
										// then this will add an empty list)
										evidenceNodes.addAll(jt
												.getLikelihoodExtractor()
												.extractLikelihoodParents(
														algorithm.getNetwork(),
														node));
										// create the virtual node
										jt.addVirtualNode(
												algorithm.getNetwork(),
												evidenceNodes);
									} catch (Exception e) {
										throw new RuntimeException(e);
									}
								}
							}
						}
					}
				}
			}

			// Finally propagate evidence
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Guarantee that each clique is normalized, if the network is
		 * disconnected and clear virtual nodes
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}

			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork network = (SingleEntityNetwork) algorithm
						.getNetwork();
				if (!network.isConnected()) {
					// network is disconnected.
					if (network.getJunctionTree() != null) {
						// extract all cliques and normalize them
						for (Clique clique : network.getJunctionTree()
								.getCliques()) {
							try {
								clique.normalizeTogether();
								for (Node node : clique
										.getAssociatedProbabilisticNodes()) {
									if (node instanceof TreeVariable) {
										((TreeVariable) node).updateMarginal();
									}
								}
							} catch (Exception e) {
								throw new RuntimeException(e);
							}
						}
					}
				}
			}

			// clear virtual nodes if this is using junction tree algorithm or
			// algorithms related to it
			if (algorithm instanceof JunctionTreeAlgorithm) {
				((JunctionTreeAlgorithm) algorithm).clearVirtualNodes();
			}
		}

	};

	/**
	 * This is the default inference algorithm listener. Note that this listener
	 * resets the clique potentials before propagation, so that hard evidences
	 * can overwrite conflicting hard evidences which was added previously, so
	 * it is not suitable for absorbing virtual evidence.
	 * 
	 * @see #CLEAR_VIRTUAL_NODES_ALGORITHM_LISTENER
	 */
	public static final IInferenceAlgorithmListener DEFAULT_INFERENCE_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {
//			private Map<String, Float[]> likelihoodMap;

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}
			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork net = (SingleEntityNetwork) algorithm
						.getNetwork();

				if (net.isHybridBN()) {
					// TODO use resource file instead
					throw new IllegalArgumentException(algorithm.getName()
							+ " cannot handle continuous nodes. \n\n Please, go to the Global Options and choose another inference algorithm.");
				}
			}

		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Store findings and reset network before propagation, so that we can
		 * overwrite previous findings if we add new findings to nodes already
		 * having findings.
		 */
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			// The change bellow is to adhere to feature request #3314855
			// Save the list of evidence entered
			Map<String, Integer> evidenceMap = new HashMap<String, Integer>();
			/*
			 * Name of nodes in evidenceMap whose evidences are negative
			 * (indicate evidence NOT in a given state)
			 */
			Set<String> negativeEvidenceNodeNames = new HashSet<String>();
			/*
			 * backup plan for cases when we could not create virtual nodes
			 */
			Map<String, float[]> likelihoodMap = new HashMap<String, float[]>();

			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork net = (SingleEntityNetwork) algorithm
						.getNetwork();
				if (algorithm instanceof JunctionTreeAlgorithm) {
					// new probabilities on several nodes: all of them end on their numbers (#3494)
					boolean isAlways = ((JunctionTreeAlgorithm) algorithm).fitNewProbabilities();
					// a new likelihood on a node replaces the one entered before (#921)
					if (isAlways) {
						((JunctionTreeAlgorithm) algorithm).retractOldLikelihoodEvidence(true);
					} else {
						((JunctionTreeAlgorithm) algorithm).retractOldLikelihoodEvidence();
					}
				}
				/*
				 * Iterate in a new list, because net.getNodes may suffer
				 * concurrent changes because of virtual nodes.
				 */
				for (Node n : new ArrayList<Node>(net.getNodes())) {
					if (n instanceof TreeVariable) {
						TreeVariable node = (TreeVariable) n;
						if (node.hasEvidence()) {
							if (node.hasLikelihood()) {
//									Float[] likelihood = new Float[node.getStatesSize()];
//									for (int i = 0; i < node.getStatesSize(); i++) {
//										likelihood[i] = node.getMarginalAt(i);
//									}
//									likelihoodMap.put(node.getName(), likelihood);

//									Float[] likelihood = new Float[node.getLikelihood().length];
//									for (int i = 0; i < likelihood.length; i++) {
//										likelihood[i] = node.getLikelihood()[i];
//									}
//									likelihoodMap.put(node.getName(), likelihood);
								// the following code was added here because we
								// need current marginal to calculate soft
								// evidence
								if (algorithm instanceof JunctionTreeAlgorithm) {
									JunctionTreeAlgorithm jt = (JunctionTreeAlgorithm) algorithm;
									// Enter the likelihood as virtual nodes
									try {
										// prepare list of nodes to add
										// soft/likelihood evidence
										List<INode> evidenceNodes = new ArrayList<INode>();
										/*
										 * The main node is the one carrying the
										 * likelihood ratio
										 */
										evidenceNodes.add(node);
										// if conditional soft evidence, add all
										// condition nodes (if non-conditional,
										// then this will add an empty list)
										evidenceNodes.addAll(jt
												.getLikelihoodExtractor()
												.extractLikelihoodParents(
														algorithm.getNetwork(),
														node));
										// create the virtual node
										INode virtual = null;
										try {
											virtual = jt.addVirtualNode(
													algorithm.getNetwork(),
													evidenceNodes);
											if (virtual != null) {
												/*
												 * Store the hard evidence of
												 * the new virtual node, so that
												 * it can be retrieved after
												 * reset hard evidence of
												 * virtual node is never a "NOT"
												 * evidence (evidence is always
												 * about a given particular
												 * state, and never about values
												 * "NOT" in a given state)
												 */
												evidenceMap.put(
														virtual.getName(),
														((TreeVariable) virtual)
																.getEvidence());
											}
										} catch (Exception e) {
											Debug.println(getClass(),
													"Could not create virtual node for "
															+ node,
													e);
											/*
											 * The backup plan below cannot handle conditional
											 * likelihood (it has no table of that size), and
											 * would fail with an obscure NullPointerException.
											 * Report the real cause instead.
											 */
											if (evidenceNodes.size() > 1) {
												throw e;
											}
											/*
											 * backup plan: use old routine
											 * (although it is not entirely
											 * correct) backup the likelihood
											 * values
											 */
											likelihoodMap.put(node.getName(),
													node.getFittedVector() != null ? node.getFittedVector()
															: node.getLikelihood());
											/*
											 * Putting in evidenceMap will mark
											 * this node as evidence (no matter
											 * what kind of evidence it is
											 * actually)
											 */
											evidenceMap.put(node.getName(), 0);
										}
									} catch (Exception e) {
										throw new RuntimeException(e);
									}
								}
							} else {
								// store hard evidence, so that it can be
								// retrieved after reset
								int evidenceIndex = node.getEvidence();
								if (node.getVectorFinding() != null) {
									// a likelihood that was propagated without a virtual node: enter it again (#3049)
									likelihoodMap.put(node.getName(), node.getVectorFinding());
								} else if (node.isNegativeFinding()) {
									// this is a "NOT" evidence (evidence about
									// "NOT" in a given state)
									negativeEvidenceNodeNames
											.add(node.getName());
								}
								evidenceMap.put(node.getName(), evidenceIndex);
							}
						}
					}
				}
				// Reset evidence in order to allow changes in node which
				// already had a different evidence set
				algorithm.reset();
				// Enter the list of evidence again
				for (String name : evidenceMap.keySet()) {
					// if name is in negativeEvidenceNodeNames, add as negative
					// finding. Add as normal finding otherwise
					((TreeVariable) net.getNode(name)).addFinding(
							evidenceMap.get(name),
							negativeEvidenceNodeNames.contains(name));

					if (likelihoodMap.containsKey(name)) {
						// if name is in likelihoodMap, this was a
						// likelihood/soft evidence with no virtual node (the
						// virtual node has failed)
						// so, use old routine for likelihood evidence
						((TreeVariable) net.getNode(name))
								.addVectorFinding(likelihoodMap.get(name));
					}
				}

				// the following code is not necessary anymore, because
				// likelihood evidences are now virtual nodes and hard evidences
				// (so, we only need to store hard evidences)
//					// Enter the likelihood as virtual nodes
//					if (algorithm instanceof JunctionTreeAlgorithm) {
//						JunctionTreeAlgorithm jt = (JunctionTreeAlgorithm) algorithm;
//						for (String name : likelihoodMap.keySet()) {
//							float[] likelihood = new float[likelihoodMap.get(name).length];
//							for (int i = 0; i < likelihood.length; i++) {
//								likelihood[i] = likelihoodMap.get(name)[i];
//							}
//							TreeVariable var = ((TreeVariable)net.getNode(name));
//							try {
//								// restore likelihood
//								var.addLikeliHood(likelihood);
//								// prepare list of nodes to add soft/likelihood evidence
//								List<INode> evidenceNodes = new ArrayList<INode>();
//								evidenceNodes.add(var);	// the main node is the one carrying the likelihood ratio
//								// if conditional soft evidence, add all condition nodes (if non-conditional, then this will add an empty list)
//								evidenceNodes.addAll(jt.getLikelihoodExtractor().extractLikelihoodParents(getNetwork(), var));
//								// create the virtual node
//								jt.addVirtualNode(getNetwork(), evidenceNodes);
//							} catch (Exception e) {
//								throw new RuntimeException(e);
//							}
//						}
//					}
			}

			// Finally propagate evidence
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		/**
		 * Guarantee that each clique is normalized, if the network is
		 * disconnected
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}

			if ((algorithm.getNetwork() != null) && (algorithm
					.getNetwork() instanceof SingleEntityNetwork)) {
				SingleEntityNetwork network = (SingleEntityNetwork) algorithm
						.getNetwork();
				if (!network.isConnected()) {
					// network is disconnected.
					if (network.getJunctionTree() != null) {
						// extract all cliques and normalize them
						for (Clique clique : network.getJunctionTree()
								.getCliques()) {
							try {
								clique.normalizeTogether();
								for (Node node : clique
										.getAssociatedProbabilisticNodes()) {
									if (node instanceof TreeVariable) {
										((TreeVariable) node).updateMarginal();
									}
								}
							} catch (Exception e) {
								throw new RuntimeException(e);
							}
						}
					}
				}
			}
		}
	};

	/**
	 * This listener can be used to print marginals to console after
	 * {@link #propagate()}. Invoke
	 * {@link #addInferencceAlgorithmListener(IInferenceAlgorithmListener)} to
	 * include this feature.
	 */
	public static final IInferenceAlgorithmListener PRINT_MARGINALS_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			if (algorithm == null || algorithm.getNetwork() == null) {
				return;
			}
			try {
				System.out.println(new java.util.Date().toString());
				for (Node node : algorithm.getNetwork().getNodes()) {
					if (node instanceof TreeVariable) {
						System.out.println(node + ": ");
						TreeVariable treeVariable = (TreeVariable) node;
						for (int i = 0; i < treeVariable.getStatesSize(); i++) {
							System.out.println("\t" + treeVariable.getStateAt(i)
									+ " = " + treeVariable.getMarginalAt(i));
						}
					}
					System.out.println();
				}
			} catch (Throwable e) {
				Debug.println(getClass(), "Could not print marginal", e);
			}
		}

	};

	public static final IInferenceAlgorithmListener BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN = new IInferenceAlgorithmListener() {

		/** Backup of hard evidences */
		private Map<String, Integer> evidenceMap = new HashMap<String, Integer>();

		/**
		 * name of nodes in evidenceMap whose evidences are negative (indicate
		 * evidence NOT in a given state)
		 */
		private Set<String> negativeEvidenceNodeNames = new HashSet<String>();

		/** backup plan for cases when we could not create virtual nodes */
		private Map<String, float[]> likelihoodMap = new HashMap<String, float[]>();

		/**
		 * Backup evidences before run, because they will be lost on
		 * initialization of algorithm
		 */
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(),
						"Attempted to run listener for null algorithm");
				return;
			}

			if (!(algorithm instanceof JunctionTreeAlgorithm)) {
				Debug.println(getClass(),
						"This inference algorithm listener only supports JunctionTreeAlgorithm: "
								+ algorithm.getClass());
				return;
			}

			evidenceMap.clear();
			negativeEvidenceNodeNames.clear();
			likelihoodMap.clear();
			// their findings are entered again in onAfterRun
			((JunctionTreeAlgorithm) algorithm).getNet().setToKeepVirtualNodes(true);

			// in a new list, because a virtual node may be added below
			for (Node node : new ArrayList<Node>(algorithm.getNetwork().getNodes())) {
				if (node == null || !(node instanceof ProbabilisticNode)) {
					continue; // ignore null or non-probabilistic nodes
				}

				// keep track of evidences (note: at this point we know node is
				// a ProbabilisticNode)
				if (((ProbabilisticNode) node).hasEvidence()) {
					if (((ProbabilisticNode) node).hasLikelihood()) {
						// the following code was added here because we need
						// current marginal to calculate soft evidence
						// Enter the likelihood as virtual nodes
						try {
							// prepare list of nodes to add soft/likelihood
							// evidence
							List<INode> evidenceNodes = new ArrayList<INode>();
							evidenceNodes.add(node); // the main node is the one
														// carrying the
														// likelihood ratio
							// if conditional soft evidence, add all condition
							// nodes (if non-conditional, then this will add an
							// empty list)
							evidenceNodes
									.addAll(((JunctionTreeAlgorithm) algorithm)
											.getLikelihoodExtractor()
											.extractLikelihoodParents(
													algorithm.getNetwork(),
													node));
							// create the virtual node
							INode virtual = null;
							try {
								virtual = ((JunctionTreeAlgorithm) algorithm)
										.addVirtualNode(algorithm.getNetwork(),
												evidenceNodes);
								if (virtual != null) {
									// store the hard evidence of the new
									// virtual node, so that it can be retrieved
									// after reset
									// hard evidence of virtual node is never a
									// "NOT" evidence (evidence is always about
									// a given particular state, and never about
									// values "NOT" in a given state)
									evidenceMap.put(virtual.getName(),
											((TreeVariable) virtual)
													.getEvidence());
								}
							} catch (Exception e) {
								Debug.println(getClass(),
										"Could not create virtual node for "
												+ node,
										e);
								// backup plan: use old routine (although it is
								// not entirely correct)
								// backup the likelihood values
								likelihoodMap.put(node.getName(),
										((ProbabilisticNode) node)
												.getLikelihood());
								// putting in evidenceMap will mark this node as
								// evidence (no matter what kind of evidence it
								// is actually)
								evidenceMap.put(node.getName(), 0);
							}
						} catch (Exception e) {
							throw new RuntimeException(e);
						}

					} else {
						// store hard evidence, so that it can be retrieved
						// after reset
						int evidenceIndex = ((ProbabilisticNode) node)
								.getEvidence();
						if (((ProbabilisticNode) node).getVectorFinding() != null) {
							// a likelihood that was propagated without a virtual node: enter it again (#3049)
							likelihoodMap.put(node.getName(), ((ProbabilisticNode) node).getVectorFinding());
						} else if (((ProbabilisticNode) node).isNegativeFinding()) {
							// this is a "NOT" evidence (evidence about "NOT" in
							// a given state)
							negativeEvidenceNodeNames.add(node.getName());
						}
						evidenceMap.put(node.getName(), evidenceIndex);
					}
				}

			}
		}

		/**
		 * Restore evidences backed up in
		 * {@link #onBeforeRun(IInferenceAlgorithm)}
		 */
		public void onAfterRun(IInferenceAlgorithm algorithm) {

			if (algorithm == null) {
				Debug.println(getClass(),
						"Attempted to run listener for null algorithm");
				return;
			}

			if (!(algorithm instanceof JunctionTreeAlgorithm)) {
				Debug.println(getClass(),
						"This inference algorithm listener only supports JunctionTreeAlgorithm: "
								+ algorithm.getClass());
				return;
			}

			// Enter the list of evidence again
			for (String name : evidenceMap.keySet()) {
				if (((JunctionTreeAlgorithm) algorithm).getNet().getNodeIndex(name) < 0) {
					continue; // a virtual node whose own node was deleted
				}
				// if name is in negativeEvidenceNodeNames, add as negative
				// finding. Add as normal finding otherwise
				((TreeVariable) ((JunctionTreeAlgorithm) algorithm).getNet()
						.getNode(name)).addFinding(evidenceMap.get(name),
								negativeEvidenceNodeNames.contains(name));

				if (likelihoodMap.containsKey(name)) {
					// if name is in likelihoodMap, this was a likelihood/soft
					// evidence with no virtual node (the virtual node has
					// failed)
					// so, use old routine for likelihood evidence
					((TreeVariable) ((JunctionTreeAlgorithm) algorithm).getNet()
							.getNode(name)).addVectorFinding(
									likelihoodMap.get(name));
				}
			}
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
		}
	};

	/**
	 * Use this listener if you need to allow hard evidence to states with 0%
	 * probabilities. This is performed by adding a small probability to states
	 * with 0% (so that they become a very unlikely, but still possible state).
	 * 
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public static final IInferenceAlgorithmListener FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER = new IInferenceAlgorithmListener() {
		@Override
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		@Override
		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		@Override
		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		@Override
		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		@Override
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
		}

		@Override
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			try {
				// force 0% marginals to become low, non-zero probs.
//				for (Node node : algorithm.getNetwork().getNodes()) {
//					if (node == null) {
//						continue;
//					}
//					if (node instanceof TreeVariable) {
//						TreeVariable var = (TreeVariable) node;
//						if (var.hasEvidence()) {
//							for (int state = 0; state < var.getStatesSize(); state++) {
//								if (var.getMarginalAt(state) <= 0f) {
//									var.setMarginalAt(state, Float.MIN_VALUE);
//								}
//							}
//						}
//					}
//				}

				// force 0% in cliques to become low, non-zero probability
				if (algorithm instanceof JunctionTreeAlgorithm) {
					IJunctionTree junctionTree = ((JunctionTreeAlgorithm) algorithm)
							.getJunctionTree();
					for (Clique clique : junctionTree.getCliques()) {
						PotentialTable table = clique.getProbabilityFunction();
						boolean hasChanged = false;
						for (int cell = 0; cell < table.tableSize(); cell++) {
							if (table.getValue(cell) <= 0f) {
								table.setValue(cell, VIRTUAL_ZERO_PROBABILITY);
								hasChanged = true;
							}
						}
						if (hasChanged) {
							table.normalize();
						}
					}
					for (Separator sep : junctionTree.getSeparators()) {
						PotentialTable table = sep.getProbabilityFunction();
						boolean hasChanged = false;
						for (int cell = 0; cell < table.tableSize(); cell++) {
							if (table.getValue(cell) <= 0f) {
								table.setValue(cell, VIRTUAL_ZERO_PROBABILITY);
								hasChanged = true;
							}
						}
						if (hasChanged) {
							table.normalize();
						}
					}
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"Could not force impossible states to have non-zero probabilities",
						e);
			}
		}
	};

	/**
	 * Positive hard evidence will be automatically absorbed with this listener.
	 * Note: virtual nodes supposedly have positive hard evidence, so this can
	 * be used to absorb virtual evidence too.
	 * 
	 * @see #addInferencceAlgorithmListener(IInferenceAlgorithmListener)
	 */
	public static final IInferenceAlgorithmListener AUTOMATIC_POSITIVE_HARD_EVIDENCE_ABSORTION_LISTENER = new IInferenceAlgorithmListener() {

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
			/* Empty method */}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
			/* Empty method */}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
			/* Empty method */}

		/** Explicitly disallow hybrid networks */
		public void onBeforeRun(IInferenceAlgorithm algorithm) {

			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}

			if (algorithm.getNetwork() instanceof SingleEntityNetwork) {
				SingleEntityNetwork sen = (SingleEntityNetwork) algorithm
						.getNetwork();

				if (sen.isHybridBN()) {
					// TODO use resource file instead
					throw new IllegalArgumentException(algorithm.getName()
							+ " cannot handle continuous nodes. \n\n Please, go to the Global Options and choose another inference algorithm.");
				}
			}
		}

		/**
		 * Add virtual nodes. This code was added here (before propagation)
		 * because we need current marginal (i.e. prior probabilities) to
		 * calculate likelihood ratio of soft evidence by using Jeffrey's rule.
		 */
		public void onBeforePropagate(IInferenceAlgorithm algorithm) {

			// we will iterate on all nodes and check whether they have
			// soft/likelihood evidences. If so, create virtual nodes
			if (algorithm.getNetwork() instanceof SingleEntityNetwork) {

				SingleEntityNetwork singleEntNet = (SingleEntityNetwork) algorithm
						.getNetwork();

				// iterate in a new list, because net.getNodes may suffer
				// concurrent changes because of virtual nodes.
				for (Node n : new ArrayList<Node>(singleEntNet.getNodes())) {
					if (n instanceof TreeVariable) {

						TreeVariable node = (TreeVariable) n;

						if (node.hasEvidence() && node.hasLikelihood()
								&& (algorithm instanceof JunctionTreeAlgorithm)) {

							JunctionTreeAlgorithm jt = (JunctionTreeAlgorithm) algorithm;

							// Enter the likelihood as virtual nodes
							try {
								// prepare list of nodes to add
								// soft/likelihood evidence
								List<INode> evidenceNodes = new ArrayList<INode>();

								// the main node is the one carrying the
								// likelihood ratio
								evidenceNodes.add(node);

								// if conditional soft evidence, add all
								// condition nodes (if non-conditional,
								// then this will add an empty list)
								evidenceNodes.addAll(jt.getLikelihoodExtractor()
										.extractLikelihoodParents(
												algorithm.getNetwork(), node));

								// create the virtual node
								jt.addVirtualNode(algorithm.getNetwork(),
										evidenceNodes);

							} catch (Exception e) {
								throw new UnsupportedOperationException(
										"Failed to create virtual nodes for "
												+ node,
										e);
							}
						}
					}
				}
			}
			// Finally propagate evidence
		}

		/**
		 * Guarantee that each clique is normalized if the network is
		 * disconnected, and clear/absorb virtual nodes
		 */
		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			if (algorithm == null) {
				Debug.println(getClass(), "Algorithm == null");
				return;
			}

			if (algorithm.getNetwork() instanceof SingleEntityNetwork) {

				SingleEntityNetwork network = (SingleEntityNetwork) algorithm
						.getNetwork();

				if (!network.isConnected()
						&& network.getJunctionTree() != null) {
					// network is disconnected.
					// extract all cliques and normalize them
					for (Clique clique : network.getJunctionTree()
							.getCliques()) {
						try {
							clique.normalizeTogether();
							for (Node node : clique
									.getAssociatedProbabilisticNodes()) {
								if (node instanceof TreeVariable) {
									((TreeVariable) node).updateMarginal();
								}
							}
						} catch (Exception e) {
							throw new UnsupportedOperationException(
									"Failed to normalize and update marginals of nodes in clique "
											+ clique,
									e);
						}
					}
				}
			}

			// clear virtual nodes if this is using junction tree algorithm or
			// algorithms related to it
			if (algorithm instanceof JunctionTreeAlgorithm) {
				((JunctionTreeAlgorithm) algorithm).clearVirtualNodes();
				// Update CPTs regarding current clique potentials
				((JunctionTreeAlgorithm) algorithm).updateCPTBasedOnCliques();
			}
		}
	};

	/**
	 * Default constructor for plugin support
	 */
	public JunctionTreeAlgorithm() {
		super();
		// initialize commands for checkConsistency
		try {
			this.setVerifyConsistencyCommandList(
					this.initConsistencyCommandList());
		} catch (Exception e) {
			e.printStackTrace();
		}

		// add dynamically changeable behavior (i.e. routines that are not
		// "mandatory", so it is interesting to be able to disable them when
		// needed)
		try {
			this.addInferencceAlgorithmListener(
					DEFAULT_INFERENCE_ALGORITHM_LISTENER);
		} catch (Exception e) {
			e.printStackTrace();
		}

		// allow evidence to impossible states forcefully
//		try {
//			this.addInferencceAlgorithmListener(FORCE_IMPOSSIBLE_EVIDENCE_ALGORITHM_LISTENER);
//		} catch (Exception e) {
//			e.printStackTrace();
//		}
	}

	/**
	 * Initializes the values of
	 * {@link IRandomVariable#getInternalIdentificator()} of the nodes in
	 * {@link #getNet()}. By default, the internal id will be the index of the
	 * node within the network.
	 * 
	 * @see IInferenceAlgorithmListener#onBeforeRun(IInferenceAlgorithm)
	 * @see #updateCliqueAndSeparatorInternalIdentificators(IJunctionTree)
	 */
	public void initInternalIdentificators() {
		// the network to be considered is the current network
		ProbabilisticNetwork probabilisticNetwork = getNet();
		if (probabilisticNetwork != null) {

			// update ids of nodes (mainly prob nodes and utility nodes)
			int nodeCount = probabilisticNetwork.getNodeCount();
			for (int i = 0; i < nodeCount; i++) {
				Node node = probabilisticNetwork.getNodeAt(i);
				if (node instanceof IRandomVariable) {
					// by default, the internal identificator will be the index
					// of the node within the network.
					((IRandomVariable) node).setInternalIdentificator(i);
				}
			}

			// the following are updated at JunctionTree#initBelief
//			// update variables in junction tree (i.e. cliques and separators)
//			IJunctionTree junctionTree = probabilisticNetwork.getJunctionTree();
//			if (junctionTree != null) {
//				// update ids of cliques. Note: Clique#getIndex() is not actually enough to identificate a clique, as it claims
//				List<Clique> cliques = junctionTree.getCliques();
//				if (cliques != null) {
//					// cliques have non-negative ids
//					int index = 0;
//					for (Clique clique : cliques) {
//						clique.setInternalIdentificator(index);
//						index++;
//					}
//				}
//				// update ids of separators
//				Collection<Separator> separators = junctionTree.getSeparators();
//				if (separators != null) {
//					// separators have negative ids, in order to distinguish from cliques
//					int index = -1;
//					for (Separator separator : separators) {
//						separator.setInternalIdentificator(index);
//						index--;
//					}
//				}
//			}

		}
	}

	/**
	 * @return Instantiates and initializes a list which can be used by
	 *         {@link #getVerifyConsistencyCommandList()}.
	 */
	protected List<IJunctionTreeCommand> initConsistencyCommandList() {
		List<IJunctionTreeCommand> ret = new ArrayList<JunctionTreeAlgorithm.IJunctionTreeCommand>();

		// initialization
		ret.add(new IJunctionTreeCommand() {
			public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
					throws UndoableJTCommandException {
				throw new UndoableJTCommandException();
			}

			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
				if (graph == null || graph.getNodeCount() == 0) {
					throw new RuntimeException(
							resource.getString("EmptyNetException"));
				}
				if (graph instanceof ProbabilisticNetwork) {
					ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
					if (net.getNodeIndexes() == null) {
						net.setNodeIndexes(new HashMap<String, Integer>());
					} else {
						net.getNodeIndexes().clear();
					}
					for (int i = net.getNodes().size() - 1; i >= 0; i--) {
						net.getNodeIndexes().put(
								net.getNodes().get(i).getName(),
								new Integer(i));
					}
				}
			}
		});

		// check utility nodes
		ret.add(new IJunctionTreeCommand() {
			public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
					throws UndoableJTCommandException {
				throw new UndoableJTCommandException();
			}

			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
				if (graph.getNodeCount() > 0) {
					try {
						verifyUtility(graph);
					} catch (Exception e) {
						throw new RuntimeException(e);
					}
				}
			}
		});

		// check cycles
		ret.add(new IJunctionTreeCommand() {
			public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
					throws UndoableJTCommandException {
				throw new UndoableJTCommandException();
			}

			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
				if (graph instanceof ProbabilisticNetwork
						&& graph.getNodeCount() > 0) {
					ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
					try {
						// TODO move the content of net.verifyCycles() to this
						// class
						net.verifyCycles();
					} catch (Exception e) {
						throw new RuntimeException(e);
					}
				}
			}
		});

		// check if there is no disconnected node
		// there is no need for this check anymore, because we can compile
		// disconnected subnets now.
//		ret.add(new IJunctionTreeCommand() {
//			public void undoAction(IInferenceAlgorithm algorithm, Graph graph) throws UndoableJTCommandException {throw new UndoableJTCommandException();}
//			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
//				if (graph instanceof ProbabilisticNetwork  && graph.getNodeCount() > 0) {
//					ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
//					try {
//						net.verifyConectivity();
//					} catch (Exception e) {
//						throw new RuntimeException(e);
//					}
//				}
//			}
//		});

		// verify CPT consistency
		ret.add(new IJunctionTreeCommand() {
			public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
					throws UndoableJTCommandException {
				throw new UndoableJTCommandException();
			}

			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
				try {
					verifyPotentialTables(graph);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		});

		// check decision node consistency and fill list of decision nodes
		ret.add(new IJunctionTreeCommand() {
			public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
					throws UndoableJTCommandException {
				throw new UndoableJTCommandException();
			}

			public void doAction(IInferenceAlgorithm algorithm, Graph graph) {
				try {
					// this should throw exception if the order of the decision nodes
					// can matter and isn't given by arcs
					setSortedDecisionNodes(orderDecisionNodes(graph));
				} catch (IllegalStateException e) {
					throw e; // its message is for the user, so nothing comes before it
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		});

		return ret;
	}

	/**
	 * The order in which the calculation takes the decisions. Where the arcs leave it open and it makes no difference,
	 * {@link DecisionOrder} chooses one (#4120). {@link #sortDecisionNodes(Graph)} still accepts only an order given by arcs, for those
	 * who check that themselves.
	 * @param graph the network; no arc is added to it
	 * @return the decision nodes in their order
	 * @throws Exception if the order can matter and the arcs don't give it
	 */
	private List<INode> orderDecisionNodes(Graph graph) throws Exception {
		if (isDecisionTotalOrderRequired() && graph instanceof ProbabilisticNetwork) {
			DecisionOrder order = DecisionOrder.of(((ProbabilisticNetwork) graph).getNodes());
			if (!order.isFound()) {
				throw new IllegalStateException(order.getMissingText(Locale.getDefault()));
			}
			if (order.isChosen()) {
				return new ArrayList<INode>(order.getDecisions());
			}
		}
		return sortDecisionNodes(graph);
	}

	/**
	 * Accepts only decisions whose order is given by arcs. This method will initialize {@link #getSortedDecisionNodes()}
	 * 
	 * @param graph
	 * @throws Exception
	 *             : if the ordering of decision nodes could not be established.
	 * @returns decision nodes properly ordered
	 */
	public List<INode> sortDecisionNodes(Graph graph) throws Exception {
		if (!(graph instanceof ProbabilisticNetwork)) {
			return null;
		}

		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		List<Node> nodeList = net.getNodes();

		// clear adjacency mapping, because we'll use it in this method (and it
		// needs to be clean)
		for (Node node : nodeList) {
			node.clearAdjacents();
		}

		// collect decision nodes
		List<INode> decisionNodes = new ArrayList<INode>();
		int numNodes = nodeList.size();
		for (int i = 0; i < numNodes; i++) {
			if (nodeList.get(i).getType() == Node.DECISION_NODE_TYPE) {
				decisionNodes.add(nodeList.get(i));
			}
		}

		// start ordering the decision nodes
		int numDecisionNodes = decisionNodes.size();
		if (numDecisionNodes > 0) {
			// a queue to check
			ArrayList<INode> queue = new ArrayList<INode>();
			queue.ensureCapacity(nodeList.size());

			for (int i = 0; i < numDecisionNodes; i++) {
				boolean isVisited[] = new boolean[nodeList.size()];
				Node firstInQueue = (Node) decisionNodes.get(i);
				queue.clear();
				queue.add(firstInQueue);

				while (queue.size() != 0) {
					INode currentInQueue = queue.remove(0);
					isVisited[nodeList.indexOf(currentInQueue)] = true;

					int numChildren = currentInQueue.getChildNodes().size();
					for (int k = 0; k < numChildren; k++) {
						Node child = (Node) currentInQueue.getChildNodes()
								.get(k);
						if (!isVisited[nodeList.indexOf(child)]) {
							if (child.getType() == Node.DECISION_NODE_TYPE
									&& !firstInQueue.getAdjacents()
											.contains(child)) {
								firstInQueue.getAdjacents().add(child);
							}
							queue.add(child);
						}
					}
				}
			}
		}

		boolean hasSwap = true;
		while (hasSwap) {
			hasSwap = false;
			for (int i = 0; i < decisionNodes.size() - 1; i++) {
				Node node1 = (Node) decisionNodes.get(i);
				Node node2 = (Node) decisionNodes.get(i + 1);
				try {
					node1 = (Node) decisionNodes.get(i);
					node2 = (Node) decisionNodes.get(i + 1);
				} catch (ClassCastException e) {
					try {
						Debug.println(getClass(), e.getMessage(), e);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				if (node1 != null && node2 != null && (node1.getAdjacents()
						.size() < node2.getAdjacents().size())) {
					decisionNodes.set(i + 1, node1);
					decisionNodes.set(i, node2);
					hasSwap = true;
				}
			}
		}

		final boolean isTotalOrderRequired = isDecisionTotalOrderRequired();
		for (int i = 0; i < decisionNodes.size(); i++) {
			Node decisionNode = null;
			try {
				decisionNode = (Node) decisionNodes.get(i);
			} catch (ClassCastException e) {
				try {
					Debug.println(getClass(), e.getMessage(), e);
				} catch (Throwable t) {
					t.printStackTrace();
				}
				continue;
			}
			if (decisionNode != null && (decisionNode.getAdjacents()
					.size() != decisionNodes.size() - i - 1)) {
				if (isTotalOrderRequired) {
					throw new Exception(
							resource.getString("DecisionOrderException"));
				} else {
					// TODO check if JT algorithm really requires total order.
					// If so, then guarantee total order here by connecting
					// decision nodes with arc.
				}
			}
		}

		for (Node node : nodeList) {
			node.clearAdjacents();
		}

		return decisionNodes;
	}

	/**
	 * This method is used in {@link #verifyConsistency(ProbabilisticNetwork)}
	 * in order to check consistency of conditional probability tables
	 * 
	 * @param graph
	 * @throws Exception
	 * @see {@link ProbabilisticTable#verifyConsistency()}
	 */
	protected void verifyPotentialTables(Graph graph) throws Exception {
		if (graph instanceof ProbabilisticNetwork) {
			// just call ProbabilisticTable#verifyConsistency() for CPT of each
			// node
			for (Node node : ((ProbabilisticNetwork) graph).getNodes()) {
				if (node instanceof ProbabilisticNode) {
					PotentialTable probabilityFunction = ((ProbabilisticNode) node)
							.getProbabilityFunction();
					if (probabilityFunction instanceof ProbabilisticTable) {
						((ProbabilisticTable) probabilityFunction)
								.verifyConsistency();
					}
				}
			}
		}
	}

	/**
	 * Constructor using fields
	 */
	public JunctionTreeAlgorithm(ProbabilisticNetwork net) {
		this();
		this.setNet(net);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getDescription()
	 */
	public String getDescription() {
		return this.utilResource.getString("junctionTreeAlgorithmDescription");
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getName()
	 */
	public String getName() {
		return this.utilResource.getString("junctionTreeAlgorithmName");
	}

	/** @return true for this class only: plug-ins extend it, and theirs calculate something else (#3847) */
	@Override
	public boolean canCalculateDistributions() {
		return getClass() == JunctionTreeAlgorithm.class;
	}

	/**
	 * Compiles the network, without any evidence: all findings are taken back, and the virtual nodes of likelihood evidence are
	 * removed, whichever algorithm object added them. They used to stay as if they were nodes of the user, while
	 * {@link #getVirtualNodesToCliquesAndSeparatorsMap()} still named their cliques in the old junction tree, and likelihood
	 * evidence entered later could then give wrong answers (#3967).
	 * <p>
	 * Whoever enters the findings again after the compilation keeps the virtual nodes: see {@link #isToKeepVirtualNodes()}.
	 * <p>
	 * A column of a table that doesn't add up to 1, but for rounding, is refused (#4250). The network then keeps its numbers. A
	 * program that builds tables divides its columns by their sums itself, with {@link NormalizeTableFunction}.
	 * @throws TablesRefusedException if a column of a table isn't a distribution
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#run()
	 */
	public void run() throws IllegalStateException {

		if (Debug.isDebugMode() && isPrintNetDebugMetrics()) {
			this.printNetworkMetrics(getNet());
		}

		if (this.getNet() != null) {
			// before the listeners: one of a plug-in may change the network until it is compiled
			TableCheck.check(this.getNet());
		}

		// make sure all internal IDs were initialized
		this.initInternalIdentificators();

		for (IInferenceAlgorithmListener listener : this
				.getInferenceAlgorithmListeners()) {
			listener.onBeforeRun(this);
		}
		if (this.getNet() == null || this.getNet().getNodes().isEmpty()) {
			throw new IllegalStateException(
					resource.getString("EmptyNetException"));
		}

		// make sure all nodes have at least 1 state
		ensureState(this.getNet());

		// the tree is made of the network's own nodes: the nodes of likelihood evidence stay out of it (#3967)
		List<VirtualNode> kept = takeOutVirtualNodes();
		Collection<Edge> forcedArcs = getNet().getMarkovArcsToBeForced();

		try {
			getNet().setMarkovArcsToBeForced(withArcsBetweenParents(kept, forcedArcs));

			// the following code should be equivalent to "getNet().compile()",
			// but without filling getNet() with garbage related to compilation
			// process
			this.verifyConsistency(getNet());
			this.moralize(getNet());
			List<INode> nodeEliminationOrder = this.triangulate(getNet());
			IJunctionTree junctionTree = this.buildJunctionTree(getNet(),
					nodeEliminationOrder);
			getNet().setJunctionTree(junctionTree);
			getNet().forgetRemovedParent(); // also if the builder gave the tree it gave before (#4482)
			setSortedDecisionNodes(null); // clear this list, just to make sure
											// it is rebuild at next compilation
			putBackVirtualNodes(kept);
			keepProbabilitiesWithoutFindings();

			// No GUI code here (issue #40): the GUI makes sure the compilation
			// pane is present by registering a listener whose onAfterRun is
			// called below (see unbbayes.gui.option.JunctionTreeAlgorithmGUIListener).
		} catch (Exception e) {
			restoreVirtualNodes(kept, e);
			// another one around it would put the name of a Java class before a message that is for the user (#4120)
			throw e instanceof IllegalStateException ? (IllegalStateException) e : new IllegalStateException(e);
		} finally {
			getNet().setMarkovArcsToBeForced(forcedArcs);
		}

		for (IInferenceAlgorithmListener listener : this
				.getInferenceAlgorithmListeners()) {
			listener.onAfterRun(this);
		}
	}
	

	/** The end of a compilation that worked (#3365). An algorithm that compiles random tables for a while keeps nothing of them. */
	void keepProbabilitiesWithoutFindings() {
		getNet().keepProbabilitiesWithoutFindings();
	}

	/** A virtual node while it is out of the network: what {@link #addToNetwork} needs to put it back. */
	private static final class VirtualNode {
		private final ProbabilisticNode node;
		private final List<INode> parents;
		private final float[] likelihood;
		private final int finding;

		VirtualNode(ProbabilisticNode node) {
			this.node = node;
			this.parents = new ArrayList<INode>(node.getParentNodes());
			PotentialTable table = node.getProbabilityFunction();
			this.likelihood = new float[table.tableSize() / 2];
			for (int i = 0; i < likelihood.length; i++) {
				likelihood[i] = table.getValue(2 * i);
			}
			this.finding = node.getEvidence();
		}
	}

	/**
	 * @return whether {@link #run()} keeps the virtual nodes of likelihood evidence, without their findings. True if someone
	 *         enters these findings again after it: {@link #BACKUP_EVIDENCES_BEFORE_RUN_RESTORE_AFTER_RUN}, or an algorithm
	 *         that compiles in the middle of a propagation.
	 */
	protected boolean isToKeepVirtualNodes() {
		return getNet().isToKeepVirtualNodes();
	}

	/**
	 * Removes all virtual nodes before a compilation.
	 * @return the ones to put back after it
	 */
	private List<VirtualNode> takeOutVirtualNodes() {
		List<VirtualNode> kept = new ArrayList<VirtualNode>();
		boolean isToKeep = isToKeepVirtualNodes();
		getNet().setToKeepVirtualNodes(false); // it was for this compilation only, also if it fails
		Set<INode> virtualNodes = getVirtualNodesToCliquesAndSeparatorsMap().keySet();
		if (virtualNodes.isEmpty()) {
			return kept;
		}
		if (isToKeep) {
			for (Node node : getNet().getNodes()) {
				if (virtualNodes.contains(node) && hasAllParents(node)) {
					kept.add(new VirtualNode((ProbabilisticNode) node));
				}
			}
		}
		clearVirtualNodes();
		initInternalIdentificators(); // they follow the order of the nodes
		return kept;
	}

	/** @return false if the node that the evidence was on, or one of its condition, was deleted: the evidence is gone with it */
	private boolean hasAllParents(INode virtualNode) {
		Collection<IRandomVariable> parts = getVirtualNodesToCliquesAndSeparatorsMap().get(virtualNode);
		int parents = virtualNode.getParentNodes().size();
		return parts instanceof PartsOfVirtualNode ? parents == ((PartsOfVirtualNode) parts).parents : parents > 0;
	}

	/** The clique and the separator of a virtual node, and how many parents it had when it was added. */
	private static final class PartsOfVirtualNode extends HashSet<IRandomVariable> {
		private static final long serialVersionUID = 1L;
		private final int parents;

		PartsOfVirtualNode(Collection<IRandomVariable> cliqueAndSeparator, int parents) {
			super(cliqueAndSeparator);
			this.parents = parents;
		}
	}

	/**
	 * Evidence with a condition needs a clique with all its nodes. The user may have deleted the arc between them, and the virtual
	 * node isn't there to join them, so they get an arc for the compilation, as the parents of any other node.
	 * @param forcedArcs the arcs that are forced already; may be null, and isn't changed
	 */
	private Collection<Edge> withArcsBetweenParents(List<VirtualNode> kept, Collection<Edge> forcedArcs) {
		List<Edge> arcs = new ArrayList<Edge>();
		if (forcedArcs != null) {
			arcs.addAll(forcedArcs);
		}
		for (VirtualNode each : kept) {
			for (int i = 1; i < each.parents.size(); i++) {
				for (int j = 0; j < i; j++) {
					Node one = (Node) each.parents.get(j);
					Node other = (Node) each.parents.get(i);
					if (getNet().hasEdge(one, other) < 0 && getNet().hasEdge(one, other, arcs) < 0) {
						arcs.add(new Edge(one, other));
					}
				}
			}
		}
		return arcs.isEmpty() ? forcedArcs : arcs;
	}

	/** Adds the virtual nodes to the new junction tree, each in a clique of its own. Like all findings, theirs are gone. */
	private void putBackVirtualNodes(List<VirtualNode> kept) throws Exception {
		for (VirtualNode each : kept) {
			addToNetwork(each.node, each.parents, each.likelihood);
			each.node.resetEvidence();
		}
	}

	/** After a compilation that failed, the findings are still there, so the ones of the virtual nodes must be too. */
	private void restoreVirtualNodes(List<VirtualNode> kept, Exception failure) {
		try {
			for (VirtualNode each : kept) {
				if (getNet().getNodeIndex(each.node.getName()) < 0) {
					addToNetwork(each.node, each.parents, each.likelihood);
				}
				if (each.finding >= 0) {
					each.node.addFinding(each.finding);
				} else {
					each.node.resetEvidence();
				}
			}
		} catch (Exception e) {
			failure.addSuppressed(e); // the reason of the failure matters more
		}
	}

	/**
	 * Similarly to {@link #printNetworkMetrics(ProbabilisticNetwork)},
	 * this method will print to {@link Debug} some metrics relevant to junction tree algorithm.
	 * @param junctionTree
	 */
	public void printJunctionTreeMetrics(IJunctionTree junctionTree) {

		Debug.println(getClass(), "====================================");
		if (junctionTree == null) {
			Debug.println(getClass(), "No junction tree was provided...");
		} else {
			Debug.println(getClass(), "Number of nodes per clique: ");
			int maxNumNodes = -1;
			long maxStateProduct = -1;
			for (Clique clique : junctionTree.getCliques()) {
				// calculate product of states
				long stateProduct = 1;
				try {
					for (Node node : clique.getNodesList()) {
						stateProduct *= node.getStatesSize();
					}
				} catch (Exception e) {
					Debug.println(getClass(),
							"Failed to calculate product space...", e);
				}
				Debug.println(getClass(),
						"\t [" + clique.toString() + "] : number of nodes = "
								+ clique.getNodesList().size()
								+ " ; estimated table size = " + stateProduct);
				if (clique.getNodesList().size() > maxNumNodes) {
					maxNumNodes = clique.getNodesList().size();
				}
				if (stateProduct > maxStateProduct) {
					maxStateProduct = stateProduct;
				}
			}
			Debug.println(getClass(), "Max number of nodes: " + maxNumNodes);
			Debug.println(getClass(), "Max table size: " + maxStateProduct);
		}

		Debug.println(getClass(), "====================================");

	}

	/**
	 * Just prints to the {@link Debug} some metrics relevant to junction tree
	 * algorithm.
	 * 
	 * @param net
	 *            : the network to extract the metrics
	 */
	public void printNetworkMetrics(ProbabilisticNetwork net) {

		Debug.println(getClass(), "============== " + getClass().getSimpleName()
				+ " ==============");
		Debug.println(getClass(), "Number of nodes: " + net.getNodeCount());
		Debug.println(getClass(), "Number of arcs: " + net.getEdges().size());
		Debug.println(getClass(), "Number of parents per node: ");
		int maxParentSize = -1;
		int maxTableSize = -1;
		for (Node node : net.getNodes()) {
			int tableSize = -1;
			if (node instanceof ProbabilisticNode) {
				tableSize = ((ProbabilisticNode) node).getProbabilityFunction()
						.tableSize();
			}
			Debug.println(getClass(),
					"\t " + node.getName() + " : Num parents = "
							+ node.getParentNodes().size() + " ; CPT size = "
							+ ((tableSize >= 0) ? tableSize : "unknown"));
			if (node.getParentNodes().size() > maxParentSize) {
				maxParentSize = node.getParentNodes().size();
			}
			if (tableSize > maxTableSize) {
				maxTableSize = tableSize;
			}
		}
		Debug.println(getClass(),
				"Max number of parents per node: " + ((maxParentSize >= 0)?maxParentSize:"N/A"));
		Debug.println(getClass(), "Max CPT size: " + ((maxTableSize >= 0)?maxTableSize:"N/A"));
		Debug.println(getClass(), "============== " + getClass().getSimpleName()
				+ " ==============");
	}

	/**
	 * Make sure the nodes in provided network have a state. A state with name
	 * extracted from {@link BnResources#getString(String)} with
	 * ("absurdStateName" as argument) will be added to nodes with no states. Also takes rounding away from the tables.
	 * 
	 * @param net
	 * @throws TablesRefusedException if a column of a table isn't a distribution
	 */
	public void ensureState(Graph net) {

		if (net == null) {
			return;
		}

		List<Node> nodes = net.getNodes();
		if (nodes == null) {
			return;
		}

		// use a state with this name if node has no state
		String stubState = resource.getString("absurdStateName");

		List<Node> withoutNumbers = new ArrayList<Node>();
		for (Node node : nodes) {
			// don't handle null entries
			if (node == null) {
				continue;
			}

			// run "while (node.getStatesSize() <= 0)" without infinite loop
			for (int i = 0; i < Byte.MAX_VALUE; i++) {
				if (node.getStatesSize() > 0) {
					break;
				}
				// include the stub state, because node.getStatesSize() <= 0
				Debug.println(getClass(), node
						+ " has no states. Adding stub state " + stubState);
				node.appendState(stubState);
				// its table and those of its children had no cells until now
				withoutNumbers.add(node);
				withoutNumbers.addAll(node.getChildren());
			}

		}
		for (Node node : withoutNumbers) {
			if (node instanceof ProbabilisticNode) {
				new NormalizeTableFunction().applyFunction(((ProbabilisticNode) node).getProbabilityFunction());
			}
		}
		TableCheck.prepare(net);
	}

	/**
	 * This method moves the root clique to 1st index, and then updates
	 * {@link IRandomVariable#getInternalIdentificator()} accordingly to its
	 * order of appearance in {@link IJunctionTree#getCliques()} and
	 * {@link IJunctionTree#getSeparators()}. This is necessary because some
	 * implementations assumes that
	 * {@link IRandomVariable#getInternalIdentificator()} is synchronized with
	 * indexes. This is different from {@link #initInternalIdentificators()},
	 * because this one only updates {@link Clique} and {@link Separator}.
	 * 
	 * @param junctionTree
	 *            : where separators and cliques will be accessed
	 * @see JunctionTree#updateCliqueAndSeparatorInternalIdentificators()
	 */
	public void updateCliqueAndSeparatorInternalIdentificators(
			IJunctionTree junctionTree) {
		if (junctionTree == null) {
			return; // nothing to do
		}

		// check if we can simply delegate
		if (junctionTree instanceof JunctionTree) {
			// just delegate to junction tree
			((JunctionTree) junctionTree)
					.updateCliqueAndSeparatorInternalIdentificators();
			return;
		}

		// do it manually
		if (junctionTree.getCliques() != null
				&& !junctionTree.getCliques().isEmpty()) {
			// move the new root clique to the 1st entry in the list of cliques
			// in junction tree, because some algorithms assume the 1st element
			// is the root;
			Clique root = junctionTree.getCliques().get(0);
			while (root.getParent() != null) {
				root = root.getParent(); // go up in hierarchy until we find the
											// root
			}
			int indexOfRoot = junctionTree.getCliques().indexOf(root);
			if (indexOfRoot > 0) {
				// move root to the beginning (index 0) of the list
				Collections.swap(junctionTree.getCliques(), 0, indexOfRoot);
			}

			// redistribute internal identifications accordingly to indexes
			for (int i = 0; i < junctionTree.getCliques().size(); i++) {
				junctionTree.getCliques().get(i).setIndex(i);
				junctionTree.getCliques().get(i).setInternalIdentificator(i);
			}
		}
		// do the same for separators
		int separatorIndex = -1;
		for (Separator sep : junctionTree.getSeparators()) {
			sep.setInternalIdentificator(separatorIndex--);
		}
	}

	/**
	 * Performs moralization (for each node, link its parents with arcs) of the
	 * network.
	 * 
	 * @param net
	 */
	public void moralize(ProbabilisticNetwork net) {

		// reset adjacency info
		for (Node node : net.getNodes()) {
			node.clearAdjacents();
		}

		if (net.isCreateLog()) {
			net.getLogManager().append(resource.getString("moralizeLabel"));
		}

		net.getMarkovArcs().clear();

		Collection<Edge> markovArcsToBeForced = net.getMarkovArcsToBeForced();
		if (markovArcsToBeForced != null && !markovArcsToBeForced.isEmpty()) {
			net.getMarkovArcs().addAll(markovArcsToBeForced);
		}

		net.setEdgesCopy(SetToolkit.clone(net.getEdges()));

		// remove the list of edges for information
		for (int i = net.getEdgesCopy().size() - 1; i >= 0; i--) {
			if (net.getEdgesCopy().get(i).getDestinationNode().getType() == Node.DECISION_NODE_TYPE) {
				net.getEdgesCopy().remove(i);
			}
		}

		int sizeNos = net.getNodes().size();
		for (int n = 0; n < sizeNos; n++) {
			Node currentNode = net.getNodes().get(n);
			if (!(currentNode.getType() == Node.DECISION_NODE_TYPE)
					&& currentNode.getParents().size() > 1) {
				int sizePais = currentNode.getParents().size();
				for (int j = 0; j < sizePais - 1; j++) {
					Node parent1 = currentNode.getParents().get(j);
					for (int k = j + 1; k < sizePais; k++) {
						Node parent2 = currentNode.getParents().get(k);
						if ((net.hasEdge(parent1, parent2,
								net.getEdgesCopy()) < 0)
								&& (net.hasEdge(parent1, parent2,
										net.getMarkovArcs()) < 0)) {
							Edge moralizationEdge = new Edge(parent1, parent2);
							if (net.isCreateLog()) {
								net.getLogManager().append(parent1.getName()
										+ " - " + parent2.getName() + "\n");
							}
							net.getMarkovArcs().add(moralizationEdge);
						}
					}
				}
			}
		}

		makeAdjacents(net);

		if (net.isCreateLog()) {
			net.getLogManager().append("\n");
		}
	}

	/**
	 * Starts the triangularization process of the junction tree algorithm.
	 * <br/>
	 * The first order is the deterministic min-fill one ({@link #getEliminationNode(List)}). When its largest clique is
	 * above {@link #getTriangulationRestartThresholdCells()} cells, {@link #getTriangulationRestarts()} more orders
	 * are tried: min-fill with random ties, the <code>i</code>-th from the seed <code>getTriangulationRestartSeed() + i</code>,
	 * so the same network always gives the same tree. The order with the fewest cells in all is kept (ties: the smaller
	 * largest clique), and the number of restarts, the patience (the restarts end after {@link #getTriangulationPatience()} in a row without
	 * an improvement, or when the largest clique is down to the threshold), the seed and the threshold are constants of the code, so the tree depends
	 * on the network only. A wall-clock safety net ({@link #getTriangulationSafetyNetMillis()}) stops the restarts with the best order found
	 * so far; {@link TriangulationReport#isSafetyNetFired()} says when it did, because that result depends on the machine. Networks whose
	 * first order is small run no restarts. {@link #getLastTriangulationReport()} gives the largest clique of the first order and of the
	 * kept one. The posteriors do not depend
	 * on the order.
	 * <br/>
	 * One instance keeps per-run state (the random tie breaker and {@link #getLastTriangulationReport()}), so do not
	 * triangulate on one instance from two threads at once; use one instance for each thread.
	 * 
	 * @param net
	 * @return a list specifying the order of elimination of nodes used in this
	 *         triangulation process.
	 * @see #minimumWeightElimination(List, ProbabilisticNetwork, List)
	 */
	public List<INode> triangulate(ProbabilisticNetwork net) {
		int markovArcsBefore = net.getMarkovArcs().size();
		tieBreaker = null;
		List<INode> order = triangulateOnce(net);
		if (triangulationRestarts <= 0) {
			return order;
		}
		long[] first = eliminationCliqueCells(order);
		long[] best = first;
		if (first[1] <= triangulationRestartThresholdCells) {
			lastTriangulationReport = new TriangulationReport(first, first, 0, -1, false, this);
			return order; // small network: the deterministic order is kept, no restarts are run
		}
		long deadline = System.nanoTime() + triangulationSafetyNetMillis * 1000000L;
		int bestRestart = -1;
		int run = 0;
		int lastImprovement = -1; // index of the restart that last improved the order; -1 is the first order
		boolean safetyNetFired = false;
		try {
			for (int i = 0; i < triangulationRestarts; i++) {
				if (best[1] <= triangulationRestartThresholdCells || (triangulationPatience > 0 && i - lastImprovement > triangulationPatience)) {
					break; // good enough, or no gain for a while: both counts, so the same on every machine
				}
				if (System.nanoTime() >= deadline) {
					safetyNetFired = true;
					break;
				}
				removeMarkovArcsFrom(net, markovArcsBefore);
				tieBreaker = new Random(triangulationRestartSeed + i);
				tieBreakerUsed = false;
				List<INode> candidate = triangulateOnce(net);
				if (!tieBreakerUsed) {
					break; // getEliminationNode was overridden: random ties are not used, so every restart would be the same
				}
				run++;
				long[] cells = eliminationCliqueCells(candidate);
				if (cells[0] < best[0] || (cells[0] == best[0] && cells[1] < best[1])) {
					best = cells;
					bestRestart = i;
					lastImprovement = i;
				}
			}
		} finally {
			tieBreaker = null;
		}
		// the last candidate tried is not always the best one: build the chosen order again
		removeMarkovArcsFrom(net, markovArcsBefore);
		if (bestRestart >= 0) {
			tieBreaker = new Random(triangulationRestartSeed + bestRestart);
		}
		try {
			order = triangulateOnce(net);
		} finally {
			tieBreaker = null;
		}
		lastTriangulationReport = new TriangulationReport(first, best, run, bestRestart, safetyNetFired, this);
		return order;
	}

	/** Removes the arcs that a triangulation added to {@link ProbabilisticNetwork#getMarkovArcs()} after the first <code>size</code> ones, and rebuilds the adjacents. */
	private void removeMarkovArcsFrom(ProbabilisticNetwork net, int size) {
		List<Edge> arcs = net.getMarkovArcs();
		while (arcs.size() > size) {
			arcs.remove(arcs.size() - 1);
		}
		makeAdjacents(net); // the graph before the triangulation again: a triangulation leaves its fill-in arcs in the adjacents
	}

	/**
	 * The cells of the cliques of an elimination order (each node with the adjacents that come after it, in the triangulated graph, which
	 * {@link #makeAdjacents(ProbabilisticNetwork)} has just rebuilt).
	 *
	 * @return {total cells, largest clique cells}, each at most {@link Long#MAX_VALUE}
	 */
	private static long[] eliminationCliqueCells(List<INode> order) {
		Map<INode, Integer> position = new LinkedHashMap<INode, Integer>();
		for (int i = 0; i < order.size(); i++) {
			position.put(order.get(i), i);
		}
		long total = 0;
		long largest = 0;
		for (int i = 0; i < order.size(); i++) {
			Node node = (Node) order.get(i);
			long cells = node.getStatesSize();
			for (Node adjacent : node.getAdjacents()) {
				Integer later = position.get(adjacent);
				if (later != null && later > i) {
					cells = (cells > Long.MAX_VALUE / adjacent.getStatesSize()) ? Long.MAX_VALUE : cells * adjacent.getStatesSize();
				}
			}
			largest = Math.max(largest, cells);
			total = (total > Long.MAX_VALUE - cells) ? Long.MAX_VALUE : total + cells;
		}
		return new long[] { total, largest };
	}

	/**
	 * One triangulation by the heuristic of {@link #getEliminationNode(List)}: what {@link #triangulate(ProbabilisticNetwork)} runs once, and
	 * again for each restart.
	 *
	 * @see #triangulate(ProbabilisticNetwork)
	 */
	protected List<INode> triangulateOnce(ProbabilisticNetwork net) {

//		Node aux;
		List<Node> auxNodes;
		List<Node> nodeList = net.getNodes();

		if (net.isCreateLog()) {
			net.getLogManager().append(resource.getString("triangulateLabel"));
		}
		auxNodes = SetToolkit.clone(nodeList);

		// remove utility nodes from auxNodes
		{
			Set<Node> nodesToRemove = new LinkedHashSet<Node>();
			for (Node node : auxNodes) {
				if (node.getType() == Node.UTILITY_NODE_TYPE) {
					nodesToRemove.add(node);
				}
			}
			auxNodes.removeAll(nodesToRemove);
		}

		// reset copy of nodes
		net.getNodesCopy().clear();
		net.getNodesCopy().addAll(SetToolkit.clone(auxNodes));
		List<Node> nodesCopy = net.getNodesCopy();

		List<INode> decisionNodes = getSortedDecisionNodes();
		if (decisionNodes == null) {
			// double-checking decision nodes.
			try {
				decisionNodes = orderDecisionNodes(net);
			} catch (IllegalStateException e) {
				throw e; // its message is for the user, so nothing comes before it
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
		for (INode node : decisionNodes) {
			auxNodes.remove(node);
			auxNodes.removeAll(node.getParentNodes());
		}

		List<INode> nodeEliminationOrder = new ArrayList<INode>(
				nodesCopy.size());

		// fill nodeEliminationOrder until there is no more nodes that can be
		// eliminated in triangulation process
		while (minimumWeightElimination(auxNodes, net, nodeEliminationOrder))
			;

		// consider elimination of decision nodes as well
		for (int i = decisionNodes.size() - 1; i >= 0; i--) {
			Node decisionNode = (Node) decisionNodes.get(i);
			nodeEliminationOrder.add(decisionNode);
			// its neighbours are linked, as for a chance node: without these links the tree can fall apart, and a utility gets lost (#3531)
			addChordAndEliminateNode(decisionNode, new ArrayList<Node>(), net);
			if (net.isCreateLog()) {
				net.getLogManager().append("\t" + nodeEliminationOrder.size()
						+ " " + decisionNode.getName() + "\n");
			}

			auxNodes = SetToolkit.clone(decisionNode.getParents());
			auxNodes.removeAll(decisionNodes);
			auxNodes.removeAll(nodeEliminationOrder);
			for (int j = 0; j < i; j++) {
				Node decision = (Node) decisionNodes.get(j);
				auxNodes.removeAll(decision.getParents());
			}

			while (minimumWeightElimination(auxNodes, net,
					nodeEliminationOrder))
				;
		}

		makeAdjacents(net);

		return nodeEliminationOrder;
	}

	/**
	 * Calls {@link TreeVariable#resetEvidence()} for all nodes in
	 * {@link SingleEntityNetwork#getNodesCopy()}.
	 * 
	 * @param net
	 */
	public void resetEvidences(SingleEntityNetwork net) {
		for (Node node : net.getNodesCopy()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).resetEvidence();
				// OBS utility nodes are not tree variables, so this method will
				// ignore them
			}
		}
	}

	/**
	 * Builds a junction tree from a consistent markov net. It is expected that
	 * {@link #moralize(ProbabilisticNetwork)} and
	 * {@link #triangulate(ProbabilisticNetwork)} were executed prior to this
	 * method.
	 * 
	 * @param net
	 *            : the markov net to compile junction tree from.
	 * @param nodeEliminationOrder
	 *            : the ordering of elimination of nodes used in
	 *            {@link #triangulate(ProbabilisticNetwork)}
	 * @return the junction tree generated by {@link #getJunctionTreeBuilder()}
	 *         and then filled accordingly to the specified probabilistic
	 *         network.
	 * @throws InstantiationException
	 *             : if a junction tree could not be instantiated.
	 * @throws IllegalAccessException
	 *             : if a junction tree could not be instantiated because of
	 *             access issues.
	 * @see ProbabilisticNetwork#compileJT(IJunctionTree)
	 * @see #verifyConsistency(Graph)
	 * @see #moralize(ProbabilisticNetwork)
	 * @see #triangulate(ProbabilisticNetwork)
	 */
	protected IJunctionTree buildJunctionTree(final ProbabilisticNetwork net,
			List<INode> nodeEliminationOrder)
			throws InstantiationException, IllegalAccessException {

		IJunctionTreeBuilder jtBuilder = getJunctionTreeBuilder();
		if (jtBuilder == null) {
			jtBuilder = new DefaultJunctionTreeBuilder();
			this.setJunctionTreeBuilder(jtBuilder);
		}
		IJunctionTree junctionTree = jtBuilder.buildJunctionTree(getNet());

		resetEvidences(net);

		this.cliques(net, nodeEliminationOrder, junctionTree);
		this.strongTreeMethod(net, nodeEliminationOrder, junctionTree);
		this.sortCliqueNodes(net, nodeEliminationOrder, junctionTree);
		
		// At this point, cliques were created, 
		// but their potential tables are not created yet.
		if (Debug.isDebugMode() && isPrintNetDebugMetrics()) {
			printJunctionTreeMetrics(junctionTree);
		}
		
		this.addVariablesToCliqueAndSeparatorTables(net, junctionTree);
		this.associateCliques(net, junctionTree);
		try {
			junctionTree.initBeliefs();
		} catch (Exception e) {
			// TODO exception translation is not recommended
			throw new RuntimeException(e);
		}

		updateMarginals(net);

		// with writeLogToDisk off (the action layer, #965) the caller finishes the log itself,
		// once the junction tree is set on the network
		if (net.isCreateLog() && net.isWriteLogToDisk()) {
			// the log needs this tree, which run() only sets on the network after this returns (#996)
			final IJunctionTree tree = junctionTree;
			Thread t = new Thread(new Runnable() {
				public void run() {
					net.makeLog(tree);
					System.out.println("**Log ended**");
				}
			});
			t.setPriority(Thread.MIN_PRIORITY);
			t.start();
		}

		return junctionTree;
	}

	/**
	 * This method iterates over nodes in
	 * {@link ProbabilisticNetwork#getNodesCopy()} and updates the cache of
	 * marginal probabilities of all such nodes.
	 * 
	 * @param net
	 *            : marginals will be updated for all nodes in the list
	 *            {@link ProbabilisticNetwork#getNodesCopy()} of this instance.
	 * @see TreeVariable#marginal()
	 */
	public void updateMarginals(ProbabilisticNetwork net) {
		List<Node> nodesCopy = net.getNodesCopy();
		if (nodesCopy != null) {
			for (Node node : nodesCopy) {
				/* Check if the node represents a numeric attribute */
				if (node.getStatesSize() == 0) {
					/*
					 * The node represents a numeric attribute which has no
					 * potential table. Just skip it.
					 */
					continue;
				}
				((TreeVariable) node).marginal();
			}
		}
	}

	/**
	 * Adds nodes in {@link Clique#getNodesList()} and
	 * {@link Separator#getNodesList()} to their respective clique/separator
	 * tables by using {@link PotentialTable#addVariable(INode)}.
	 * 
	 * @param net
	 *            : net whose junctionTree was generated from
	 * @param junctionTree
	 *            : junction tree where cliques and separators belong.
	 */
	protected void addVariablesToCliqueAndSeparatorTables(
			ProbabilisticNetwork net, IJunctionTree junctionTree) {
		// TODO clean the code and stop using auxiliary variables reused along
		// the entire method for different purposes.
		IProbabilityFunction auxTable, auxUtilTab;
		Clique auxClique;

		for (int i = junctionTree.getCliques().size() - 1; i >= 0; i--) {
			auxClique = (Clique) junctionTree.getCliques().get(i);
			auxTable = auxClique.getProbabilityFunction();
			auxUtilTab = auxClique.getUtilityTable();

			int numNodes = auxClique.getNodesList().size();
			for (int c = 0; c < numNodes; c++) {
				auxTable.addVariable(auxClique.getNodesList().get(c));
				auxUtilTab.addVariable(auxClique.getNodesList().get(c));
			}
		}

		for (Separator auxSep : junctionTree.getSeparators()) {
			auxTable = auxSep.getProbabilityFunction();
			auxUtilTab = auxSep.getUtilityTable();
			int numNodes = auxSep.getNodesList().size();
			for (int c = 0; c < numNodes; c++) {
				auxTable.addVariable(auxSep.getNodesList().get(c));
				auxUtilTab.addVariable(auxSep.getNodesList().get(c));
			}
		}
	}

	/**
	 * Updates the links {@link Clique#getAssociatedProbabilisticNodesList()}
	 * and {@link Clique#getAssociatedUtilityNodesList()}, which are inverse
	 * links associating nodes to smallest clique/separator containing such
	 * node. This will also build the
	 * {@link TreeVariable#getAssociatedClique()}, which is the link from node
	 * to smallest clique/separator containing the node (this is used in order
	 * to make marginalization faster, because marginalization in smaller
	 * clique/separator tables are faster).
	 * 
	 * @param net
	 *            : net whose junctionTree was generated from
	 * @param junctionTree
	 *            : junction tree where cliques and separators belong.
	 */
	protected void associateCliques(ProbabilisticNetwork net,
			IJunctionTree junctionTree) {

		// TODO clean the code and stop using auxiliary variables reused along
		// the entire method for different purposes.
		int min;
		Node auxNode;
		Clique auxClique;
		Clique smallestClique = null;

		// reset the lists {@link Clique#getAssociatedUtilityNodesList()} and
		// {@link Clique#getAssociatedProbabilisticNodesList()}
		for (Clique clique : junctionTree.getCliques()) {
			clique.getAssociatedProbabilisticNodesList().clear();
			clique.getAssociatedUtilityNodesList().clear();
		}

		// #2693: this method runs after every change of a dynamically compiled net, and it used to scan every clique's
		// list of nodes for every node: most of the time of a large net's compilation. Each node now looks only at the
		// cliques (and separators) that hold it, from an index built once, in the same order as before, with the same
		// tests. A clique that does not hold a probabilistic node, or a utility node's first parent, could never be
		// chosen for it, so the choices are exactly the old ones.
		List<Clique> cliqueList = junctionTree.getCliques();
		int numCliques = cliqueList.size();
		List<Integer> allCliques = new ArrayList<Integer>(numCliques);
		for (int c = 0; c < numCliques; c++) {
			allCliques.add(c);
		}
		// by identity, as SetToolkit.containsAllExact and containsExact compare (==)
		List<Set<Node>> cliqueNodesByIdentity = new ArrayList<Set<Node>>(numCliques);
		Map<Node, List<Integer>> cliquesByIdentity = new IdentityHashMap<Node, List<Integer>>();
		for (int c = 0; c < numCliques; c++) {
			Set<Node> nodes = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
			nodes.addAll(cliqueList.get(c).getNodesList());
			cliqueNodesByIdentity.add(nodes);
			for (Node node : nodes) {
				List<Integer> holders = cliquesByIdentity.get(node);
				if (holders == null) {
					holders = new ArrayList<Integer>();
					cliquesByIdentity.put(node, holders);
				}
				holders.add(c);
			}
		}

		int numNodes = net.getNodeCount();
		for (int n = 0; n < numNodes; n++) {
			if (net.getNodes().get(n).getType() == Node.DECISION_NODE_TYPE) {
				continue;
			}

			min = Integer.MAX_VALUE;
			auxNode = net.getNodes().get(n);

			List<Integer> candidates;
			if (auxNode.getType() == Node.PROBABILISTIC_NODE_TYPE) {
				candidates = cliquesByIdentity.get(auxNode);
			} else if (!auxNode.getParents().isEmpty()) {
				candidates = cliquesByIdentity.get(auxNode.getParents().get(0));
			} else {
				candidates = allCliques;
			}
			if (candidates == null) {
				candidates = Collections.emptyList();
			}
			for (int c : candidates) {
				auxClique = (Clique) cliqueList.get(c);

				if (auxClique.getProbabilityFunction().tableSize() < min
						&& cliqueNodesByIdentity.get(c).containsAll(auxNode.getParents())) {
					if (auxNode.getType() == Node.PROBABILISTIC_NODE_TYPE
							&& !cliqueNodesByIdentity.get(c).contains(auxNode)) {
						continue;
					}
					smallestClique = auxClique;
					min = smallestClique.getProbabilityFunction().tableSize();
				}
			}
			// insert to proper list
			if (auxNode instanceof ProbabilisticNode) {
				smallestClique.getAssociatedProbabilisticNodesList()
						.add(auxNode);
			} else {
				smallestClique.getAssociatedUtilityNodesList().add(auxNode);
			}
		}

		// The inverse link tests membership with List.contains, that is, Node.equals. Node.equals requires equal name
		// hashes (Node.hashCode), so a hash index gives the same answers, but only while every node uses Node's own
		// equals: a subclass may override it (ProbabilisticNodeWrapper does), and then the old scans run unchanged.
		List<Separator> separatorList = new ArrayList<Separator>(junctionTree.getSeparators());
		List<Integer> allSeparators = new ArrayList<Integer>(separatorList.size());
		for (int s = 0; s < separatorList.size(); s++) {
			allSeparators.add(s);
		}
		Map<Node, List<Integer>> separatorsByEquality = null;
		Map<Node, List<Integer>> cliquesByEquality = null;
		if (usesNodeEquality(net.getNodes(), cliqueList, separatorList)) {
			separatorsByEquality = new LinkedHashMap<Node, List<Integer>>();
			for (int s = 0; s < separatorList.size(); s++) {
				index(separatorsByEquality, separatorList.get(s).getNodesList(), s);
			}
			cliquesByEquality = new LinkedHashMap<Node, List<Integer>>();
			for (int c = 0; c < numCliques; c++) {
				index(cliquesByEquality, cliqueList.get(c).getNodesList(), c);
			}
		}

		// also build the inverse link (from node to cliques)
		for (Node node : net.getNodesCopy()) {
			// this code will associate nodes with clique/separator with
			// smallest table size.
			int smallestTableSize = Integer.MAX_VALUE;

			// find smallest separator containing the node (because separators
			// are likely to have smaller table size than cliques)
			if (node instanceof ProbabilisticNode) {
				for (int s : holders(separatorsByEquality, node, allSeparators)) {
					Separator separator = separatorList.get(s);
					if ((separatorsByEquality != null || separator.getNodesList().contains(node))
							&& (separator.getProbabilityFunction()
									.tableSize() < smallestTableSize)) {
						if (!separator.getClique1().getNodesList()
								.contains(node)
								|| !separator.getClique2().getNodesList()
										.contains(node)) {
//							throw new IllegalStateException("Separator " + separator + " is not an intersection between the cliques it connects.");
							Debug.println(getClass(), "Separator " + separator
									+ " is not an intersection between the cliques it connects.");
							// ignore this separator, because it is in some
							// inconsistent state
							continue;
						}
						((ProbabilisticNode) node)
								.setAssociatedClique(separator);
						smallestTableSize = separator.getProbabilityFunction()
								.tableSize();
					}
				}
			}

			// if node was not present in any separator, then associate it with
			// smallest clique.
			if (smallestTableSize == Integer.MAX_VALUE) {
				for (int c : holders(cliquesByEquality, node, allCliques)) {
					Clique clique = cliqueList.get(c);
					if ((cliquesByEquality != null || clique.getNodesList().contains(node))
							&& (clique.getProbabilityFunction()
									.tableSize() < smallestTableSize)) {
						if (node instanceof ProbabilisticNode) {
							((ProbabilisticNode) node)
									.setAssociatedClique(clique);
						} else {
							// note: decision nodes should only be associated
							// with cliques, not separators
							((DecisionNode) node).setAssociatedClique(clique);
							// the first one is nearest to the root, and it has to be: a smaller one
							// further out gives wrong expected utilities (see OptionValues, #3531)
							break;
						}
						smallestTableSize = clique.getProbabilityFunction()
								.tableSize();
					}
				}
			}

		} // end of for each node

	}

	/** Adds {@code position} to the positions of each of {@code nodes} in {@code index}, once (#2693). */
	private static void index(Map<Node, List<Integer>> index, List<Node> nodes, int position) {
		for (Node node : nodes) {
			List<Integer> positions = index.get(node);
			if (positions == null) {
				positions = new ArrayList<Integer>();
				index.put(node, positions);
			}
			if (positions.isEmpty() || positions.get(positions.size() - 1) != position) {
				positions.add(position);
			}
		}
	}

	/**
	 * The positions, in ascending order, of the cliques or separators that may hold {@code node}: from {@code index},
	 * or all of them when there is no index (#2693).
	 */
	private static List<Integer> holders(Map<Node, List<Integer>> index, Node node, List<Integer> all) {
		if (index == null) {
			return all;
		}
		List<Integer> positions = index.get(node);
		return positions == null ? Collections.<Integer>emptyList() : positions;
	}

	/**
	 * True if every node of the net, the cliques and the separators uses {@link Node#equals(Object)} itself, so that
	 * {@link Node#hashCode()} agrees with it and a hash index answers as {@link List#contains(Object)} does (#2693).
	 */
	private static boolean usesNodeEquality(List<Node> netNodes, List<Clique> cliques, List<Separator> separators) {
		Map<Class<?>, Boolean> checked = new HashMap<Class<?>, Boolean>();
		List<List<Node>> lists = new ArrayList<List<Node>>();
		lists.add(netNodes);
		for (Clique clique : cliques) {
			lists.add(clique.getNodesList());
		}
		for (Separator separator : separators) {
			lists.add(separator.getNodesList());
		}
		for (List<Node> nodes : lists) {
			for (Node node : nodes) {
				if (node == null) {
					return false;
				}
				Boolean plain = checked.get(node.getClass());
				if (plain == null) {
					try {
						plain = node.getClass().getMethod("equals", Object.class).getDeclaringClass() == Node.class
								&& node.getClass().getMethod("hashCode").getDeclaringClass() == Node.class;
					} catch (NoSuchMethodException e) {
						plain = false;
					}
					checked.put(node.getClass(), plain);
				}
				if (!plain) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Sort nodes in cliques and separators accordingly to the provided
	 * elimination order.
	 * 
	 * @param net
	 *            : net whose junctionTree was generated from
	 * @param nodeEliminationOrder
	 *            : ordering to be considered to sort nodes in cliques.
	 * @param junctionTree
	 *            : junction tree where cliques and separators belong.
	 */
	protected void sortCliqueNodes(ProbabilisticNetwork net,
			List<INode> nodeEliminationOrder, IJunctionTree junctionTree) {
		List cliqueList = junctionTree.getCliques();
		boolean isID = net.isID();
		for (int k = 0; k < cliqueList.size(); k++) {
			Clique clique = (Clique) cliqueList.get(k);
			ArrayList<Node> nodesInClique = clique.getNodes();
			boolean hasSwapped = true;
			// In general, cliques are expected to be small (much less than 100
			// nodes), so bubble sort should be OK for most of cases.
			while (hasSwapped) {
				hasSwapped = false;
				for (int i = 0; i < nodesInClique.size() - 1; i++) {
					Node node1 = nodesInClique.get(i);
					Node node2 = nodesInClique.get(i + 1);
					// Note: cliques and separators must follow same node
					// ordering patterns, so if you change something here,
					// make sure to make the same changes for the block of code
					// which treats separators.
					if (isID) {
						// TODO verify why ID and BN needs to use different
						// ordering schemes
						if (nodeEliminationOrder.indexOf(
								node1) > nodeEliminationOrder.indexOf(node2)) {
							nodesInClique.set(i + 1, node1);
							nodesInClique.set(i, node2);
							hasSwapped = true;
						}
					} else {
						if (node1.getName()
								.compareToIgnoreCase(node2.getName()) > 0) {
							nodesInClique.set(i + 1, node1);
							nodesInClique.set(i, node2);
							hasSwapped = true;
						}
					}
				}
			}
		}

		for (Separator separator : junctionTree.getSeparators()) {
			ArrayList<Node> nodesInSeparator = separator.getNodes();
			// In general, separators are expected to be small (even smaller
			// than cliques -- less than 100 nodes), so bubble sort should be OK
			// for most of cases.
			boolean hasSwapped = true;
			while (hasSwapped) {
				hasSwapped = false;
				for (int i = 0; i < nodesInSeparator.size() - 1; i++) {
					Node node1 = nodesInSeparator.get(i);
					Node node2 = nodesInSeparator.get(i + 1);
					// Note: cliques and separators must follow same node
					// ordering patterns, so if you make any change here, make
					// sure the cliques are also following the same scheme.
					if (isID) {
						if (nodeEliminationOrder.indexOf(
								node1) > nodeEliminationOrder.indexOf(node2)) {
							nodesInSeparator.set(i + 1, node1);
							nodesInSeparator.set(i, node2);
							hasSwapped = true;
						}
					} else if (node1.getName()
							.compareToIgnoreCase(node2.getName()) > 0) {
						nodesInSeparator.set(i + 1, node1);
						nodesInSeparator.set(i, node2);
						hasSwapped = true;
					}
				}
			}
		}
	}

	/**
	 * Sub-method of strong-tree method which uses an alpha-ordering in order to
	 * establish some partial ordering of cliques
	 * 
	 * @param nodesInClique
	 *            : list of nodes pertaining to current clique
	 * @param ordering
	 *            : list specifying the alpha ordering of nodes. Nodes in
	 *            smaller indexes in this list has smaller order. Alpha-ordering
	 *            is usually the inverse of elimination order returned by
	 *            {@link #triangulate(ProbabilisticNetwork)}
	 */
	protected int getCliqueIndexFromAlphaOrder(List<Node> nodesInClique,
			List<Node> ordering) {

		// get the maximum index node
		int maxIndex = -1;
		Node nodeWithMaxIndex = null;
		for (Node node : nodesInClique) {
			int currentIndex = ordering.indexOf(node);
			if (maxIndex < currentIndex) {
				maxIndex = currentIndex;
				nodeWithMaxIndex = node;
			}
		}

		// disconsider the max node
		nodesInClique.remove(nodeWithMaxIndex);
		if (nodesInClique.isEmpty()) {
			return maxIndex;
		}

		// Build list of common neighbors of nodes in clique
		List<Node> neighbors = SetToolkit
				.clone(nodesInClique.get(0).getAdjacents());
		int numNodes = nodesInClique.size();
		for (int i = 1; i < numNodes; i++) {
			List<Node> adjacents = nodesInClique.get(i).getAdjacents();
			// neighbors is our own copy; a long list is searched as a set, or this takes most of a wide network's compilation (#2617)
			neighbors.retainAll(adjacents.size() > 16 ? new LinkedHashSet<Node>(adjacents) : adjacents);
		}
		neighbors.remove(nodeWithMaxIndex);

		// return 0 if all neighbors out of this clique has higher index
		int neighborIndex = 0;
		for (Node neighbor : neighbors) {
			if (nodesInClique.contains(neighbor)
					|| (ordering.indexOf(neighbor) > maxIndex)) {
				continue;
			}
			neighborIndex = maxIndex;
			break;
		}

		return neighborIndex;
	}

	/**
	 * An ordering of nodes that finds a node's position in a map instead of by walking the list: the strong tree method asks
	 * for the position of every node of every clique and of their neighbours (#2617). {@link #indexOf(Object)} returns what
	 * {@link ArrayList#indexOf(Object)} does, the first position. It must not be changed after it is made.
	 */
	static final class IndexedOrder extends AbstractList<INode> {
		private final List<INode> nodes;
		private final Map<INode, Integer> positions;

		IndexedOrder(List<INode> nodes) {
			this.nodes = nodes;
			this.positions = new LinkedHashMap<INode, Integer>(nodes.size() * 2);
			for (int i = 0; i < nodes.size(); i++) {
				positions.putIfAbsent(nodes.get(i), i);
			}
		}

		@Override
		public INode get(int index) {
			return nodes.get(index);
		}

		@Override
		public int size() {
			return nodes.size();
		}

		@Override
		public int indexOf(Object node) {
			Integer position = positions.get(node);
			return position == null ? -1 : position;
		}
	}

	/**
	 * Assembles the junction tree by using Frank Jensen's strong tree method
	 * 
	 * @param net
	 *            : net containing the nodes and the arcs. Nodes in
	 *            {@link SingleEntityNetwork#getNodesCopy()} will be referenced
	 *            by this method.
	 * @param nodeEliminationOrder
	 *            : ordering used in {@link #triangulate(ProbabilisticNetwork)}
	 * @param junctionTree
	 *            : junction tree to be modified.
	 *            {@link IJunctionTree#getCliques()} must be already filled by
	 *            {@link #cliques(ProbabilisticNetwork, List, IJunctionTree)}.
	 */
	protected void strongTreeMethod(ProbabilisticNetwork net,
			List<INode> nodeEliminationOrder, IJunctionTree junctionTree) {
		int ndx;
		Clique auxClique;
		Clique auxClique2;
		List<Node> uni;
		List<Node> inter;
		List<Node> auxList;
		List<Node> listaNos;
		Separator sep;
		List<INode> alpha = new ArrayList<INode>();

		for (int i = nodeEliminationOrder.size() - 1; i >= 0; i--) {
			alpha.add(nodeEliminationOrder.get(i));
		}
		alpha = new IndexedOrder(alpha);

		if (net.getNodesCopy().size() > 1) {
			int sizeCliques = junctionTree.getCliques().size();
			for (int i = 0; i < sizeCliques; i++) {
				auxClique = (Clique) junctionTree.getCliques().get(i);
				listaNos = SetToolkit.clone(auxClique.getNodesList());
				// calculate index
				while ((ndx = getCliqueIndexFromAlphaOrder(listaNos,
						(List) alpha)) <= 0 && listaNos.size() > 1)
					;
				if (ndx < 0) {
					ndx = 0;
				}
				auxClique.setIndex(ndx);
				listaNos.clear();
			}

			Comparator<Clique> comparador = new Comparator<Clique>() {
				public int compare(Clique o1, Clique o2) {
					Clique c1 = o1;
					Clique c2 = o2;
					if (c1.getIndex() > c2.getIndex()) {
						return 1;
					}
					if (c1.getIndex() < c2.getIndex()) {
						return -1;
					}
					return 0;
				}
			};

			Collections.sort(junctionTree.getCliques(), comparador);

			auxClique = (Clique) junctionTree.getCliques().get(0);
			uni = SetToolkit.clone(auxClique.getNodesList());

			int sizeCliques1 = junctionTree.getCliques().size();
			for (int i = 1; i < sizeCliques1; i++) {
				auxClique = (Clique) junctionTree.getCliques().get(i);
				inter = SetToolkit.intersection(auxClique.getNodesList(), uni);
				for (int j = 0; j < i; j++) {
					auxClique2 = (Clique) junctionTree.getCliques().get(j);

					if (!auxClique2.getNodesList().containsAll(inter)) {
						continue;
					}

					sep = new Separator(auxClique2, auxClique);
					sep.setNodes(inter);
					junctionTree.addSeparator(sep);

					auxList = SetToolkit.union(auxClique.getNodes(), uni);
					uni.clear();
					uni = auxList;
					break;
				}
			}
		}
	}

	/**
	 * This method will generate cliques for the provided junction tree
	 * 
	 * @param net
	 *            : markov net to be compiled to a junction tree. A bayes net
	 *            can be converted to markov net by calling
	 *            {@link #moralize(ProbabilisticNetwork)} and
	 *            {@link #triangulate(ProbabilisticNetwork)}. Nodes in
	 *            {@link SingleEntityNetwork#getNodesCopy()} will be referenced
	 *            by this method.
	 * @param nodeEliminationOrder
	 *            : ordering used in {@link #triangulate(ProbabilisticNetwork)}
	 * @param junctionTree
	 *            : junction tree to be modified. This method will fill
	 *            {@link IJunctionTree#getCliques()}.
	 */
	protected void cliques(ProbabilisticNetwork net,
			List<INode> nodeEliminationOrder, IJunctionTree junctionTree) {

		// this will be filled with cliques instantiated so far
		List<Clique> generatedCliques = new ArrayList<Clique>();

		for (Node node : net.getNodesCopy()) {
			int eliminationOrderIndex = nodeEliminationOrder.indexOf(node);
			Clique newClique = new Clique();
			newClique.getNodesList().add(node);

			for (Node adjacentNode : node.getAdjacents()) {
				if (nodeEliminationOrder
						.indexOf(adjacentNode) > eliminationOrderIndex) {
					newClique.getNodesList().add(adjacentNode);
				}
			}
			generatedCliques.add(newClique);
		}

		if (!generatedCliques.isEmpty()) {
//			boolean hasSwapped = true; 
//			while (hasSwapped) {
//				hasSwapped = false;
//				for (int i = 0; i < generatedCliques.size() - 1; i++) {
//					Clique clique1 = generatedCliques.get(i);
//					Clique clique2 = generatedCliques.get(i + 1);
//					if (clique1.getNodesList().size() > clique2.getNodesList().size()) {
//						generatedCliques.set(i + 1, clique1);
//						generatedCliques.set(i, clique2);
//						hasSwapped = true;
//					}
//				}
//			}
			// the above code was an sub-optimal bubble sort, so it was
			// substituted by the sorting method below (which is supposedly a
			// modified merge sort)
			Collections.sort(generatedCliques, new Comparator<Clique>() {
				/**
				 * This shall sort by clique size (larger cliques at the end)
				 */
				public int compare(Clique clique1, Clique clique2) {
					return clique1.getNodesList().size()
							- clique2.getNodesList().size();
				}
			});
		}

		int numCliques = generatedCliques.size();

		// only consider cliques that are not entirely contained in another
		// clique (e.g. if there are clique {A,B} and {A,B,C}, consider only
		// {A,B,C} and discard {A,B})
		// #2693: a later clique can contain clique1 only if it holds clique1's first node, so with Node's own equality
		// (see usesNodeEquality) only those cliques are tested, in the same order, with the same containsAll; this
		// pairwise test was most of the time of a large net's compilation once associateCliques was fast.
		Map<Node, List<Integer>> cliquesByEquality = null;
		if (usesNodeEquality(net.getNodes(), generatedCliques, Collections.<Separator>emptyList())) {
			cliquesByEquality = new LinkedHashMap<Node, List<Integer>>();
			for (int j = 0; j < numCliques; j++) {
				index(cliquesByEquality, generatedCliques.get(j).getNodesList(), j);
			}
		}
		List<Integer> allCliques = new ArrayList<Integer>(numCliques);
		for (int j = 0; j < numCliques; j++) {
			allCliques.add(j);
		}
		for1: for (int i = 0; i < numCliques; i++) {
			Clique clique1 = generatedCliques.get(i);
			// every clique above starts with its own node, so the list is never empty; if it were (a subclass), the
			// old scan of every later clique runs, as containsAll of an empty list is true
			List<Integer> candidates = clique1.getNodesList().isEmpty() ? allCliques
					: holders(cliquesByEquality, clique1.getNodesList().get(0), allCliques);
			int from = Collections.binarySearch(candidates, i + 1);
			for (int k = (from >= 0) ? from : -from - 1; k < candidates.size(); k++) {
				int j = candidates.get(k);
				Clique clique2 = generatedCliques.get(j);

				if (clique2.getNodesList()
						.containsAll(clique1.getNodesList())) {
					continue for1;
				}
			}
			junctionTree.getCliques().add(clique1);
		}

		// dispose the list
//		generatedCliques.clear();
	}

	/**
	 * Sets up node adjacency
	 * 
	 * @param net
	 */
	public void makeAdjacents(ProbabilisticNetwork net) {
		// resets the adjacency information
		for (Node node : net.getNodes()) {
			node.clearAdjacents();
		}
		for (int z = net.getMarkovArcs().size() - 1; z >= 0; z--) {
			Edge arc = net.getMarkovArcs().get(z);
			arc.getOriginNode().getAdjacents().add(arc.getDestinationNode());
			arc.getDestinationNode().getAdjacents().add(arc.getOriginNode());
		}

		List<Edge> edgesCopy = net.getEdgesCopy();
		for (int z = edgesCopy.size() - 1; z >= 0; z--) {
			Edge auxArco = edgesCopy.get(z);
			if (auxArco.getDestinationNode()
					.getType() == Node.UTILITY_NODE_TYPE) {
				edgesCopy.remove(z);
			} else {
				auxArco.getOriginNode().getAdjacents()
						.add(auxArco.getDestinationNode());
				auxArco.getDestinationNode().getAdjacents()
						.add(auxArco.getOriginNode());
			}
		}
	}

	/**
	 * Sub-routine for {@link #triangulate(ProbabilisticNetwork)}. It eliminates
	 * the nodes in the graph by using minimum weight heuristics. First, it
	 * eliminates nodes whose adjacent nodes are pairwise connected. After that,
	 * if there are more nodes in the graph, it eliminates them using the
	 * minimum weight heuristic.
	 *
	 * @param nodes
	 *            collection of nodes considered here.
	 * @param nodeEliminationOrder
	 *            : this is an output argument that will be filled with nodes
	 *            ordered by the order of elimination used by this algorithm for
	 *            triangulation. This list may be referenced later as a
	 *            heuristic for ordering cliques.
	 * 
	 */
	protected boolean minimumWeightElimination(List<Node> nodes,
			ProbabilisticNetwork net, List<INode> nodeEliminationOrder) {
		if (nodeEliminationOrder == null) {
			nodeEliminationOrder = new ArrayList<INode>();
		}
		boolean hasSome = true;

		while (hasSome) {
			hasSome = false;

			for (int i = nodes.size() - 1; i >= 0; i--) {
				Node auxNode = nodes.get(i);

				if (isNeedingMoreArc(auxNode, net)) {
					continue;
				}

				for (int j = auxNode.getAdjacents().size() - 1; j >= 0; j--) {
					Node v = auxNode.getAdjacents().get(j);
					// boolean removed = v.getAdjacents().remove(auxNo);
					// assert removed;
					v.getAdjacents().remove(auxNode);
				}
				nodes.remove(auxNode);
				hasSome = true;
				nodeEliminationOrder.add(auxNode);
				if (net.isCreateLog()) {
					net.getLogManager()
							.append("\t" + nodeEliminationOrder.size() + " "
									+ auxNode.getName() + "\n");
				}
			}
		}

		if (nodes.size() > 0) {
			Node auxNo = getEliminationNode(nodes); // auxNo: node to eliminate next;
													// weight.
			nodeEliminationOrder.add(auxNo);
			if (net.isCreateLog()) {
				net.getLogManager().append("\t" + nodeEliminationOrder.size()
						+ " " + auxNo.getName() + "\n");
			}
			addChordAndEliminateNode(auxNo, nodes, net); // Eliminate node and
															// reduce the scope
															// to be considered.
			return true;
		}

		return false;
	}

	/**
	 * Chooses the next node to eliminate when no node can be eliminated
	 * without adding an arc. The default is {@link #getMinFillNode(List)}
	 * (min-fill, ties broken by the weight of the clique); subclasses that
	 * want another rule override this method (for example, by returning
	 * {@link #getMinWeightNode(List)}).
	 *
	 * @param nodes
	 *            available nodes. {@link Node#getAdjacents()} must be filled
	 *            already.
	 * @return the node to eliminate, or null if nodes is empty
	 * @see #getMinFillNode(List)
	 */
	protected Node getEliminationNode(List<Node> nodes) {
		if (tieBreaker == null) {
			return getMinFillNode(nodes);
		}
		tieBreakerUsed = true;
		return getMinFillNodeRandomTies(nodes, tieBreaker);
	}

	/**
	 * Min-fill with random ties: among the nodes whose elimination adds the fewest arcs, one picked by <code>random</code>
	 * (the weight of {@link #getMinFillNode(List)} is not used). Used by the restarts of
	 * {@link #triangulate(ProbabilisticNetwork)}.
	 *
	 * @param nodes available nodes; {@link Node#getAdjacents()} must be filled already.
	 * @return the node to eliminate, or null if nodes is empty
	 */
	protected Node getMinFillNodeRandomTies(List<Node> nodes, Random random) {
		List<Node> ties = new ArrayList<Node>();
		int bestFill = Integer.MAX_VALUE;
		for (Node node : nodes) {
			List<Node> adj = node.getAdjacents();
			int fill = 0;
			for (int a = adj.size() - 1; a > 0 && fill <= bestFill; a--) {
				List<Node> adjOfA = adj.get(a).getAdjacents();
				for (int b = a - 1; b >= 0; b--) {
					if (!adjOfA.contains(adj.get(b))) {
						fill++;
					}
				}
			}
			if (fill < bestFill) {
				bestFill = fill;
				ties.clear();
			}
			if (fill == bestFill) {
				ties.add(node);
			}
		}
		return ties.isEmpty() ? null : ties.get(random.nextInt(ties.size()));
	}

	/**
	 * Min-fill heuristic: picks the node whose elimination adds the fewest
	 * arcs (pairs of adjacent nodes that are not adjacent to each other).
	 * Ties are broken by the smaller weight (the product of the state counts
	 * of the node and its adjacents, as in {@link #getMinWeightNode(List)}),
	 * then by the smaller number of adjacents, then by the position in the
	 * list (the last one wins, like {@link #getMinWeightNode(List)}).
	 * <br/>
	 * Min-fill ignores the state counts when it counts arcs, but the weight
	 * tie-break keeps the cliques small when many nodes add the same number of
	 * arcs. On the SSBNs (ground Bayesian networks) of one MEBN study it gave
	 * a largest clique 17 times smaller than {@link #getMinWeightNode(List)}
	 * (143,327,232 against 8,388,608 cells; measured offline by the MEBN Learning
	 * team, reported in UnBBayes issue 2109, not reproduced by this project's tests).
	 * On other networks the total size can go either way. The
	 * posteriors do not depend on the elimination order.
	 *
	 * @param nodes
	 *            available nodes. {@link Node#getAdjacents()} must be filled
	 *            already.
	 * @return the node to eliminate, or null if nodes is empty
	 */
	protected Node getMinFillNode(List<Node> nodes) {
		Node best = null;
		int bestFill = Integer.MAX_VALUE;
		double bestWeight = Double.MAX_VALUE;
		int bestDegree = Integer.MAX_VALUE;

		for (int i = nodes.size() - 1; i >= 0; i--) {
			Node node = nodes.get(i);
			List<Node> adj = node.getAdjacents();
			int degree = adj.size();

			// count the missing arcs among the adjacents; stop early when this
			// node can no longer beat the best one on fill
			int fill = 0;
			for (int a = degree - 1; a > 0 && fill <= bestFill; a--) {
				List<Node> adjOfA = adj.get(a).getAdjacents();
				for (int b = a - 1; b >= 0; b--) {
					if (!adjOfA.contains(adj.get(b))) {
						fill++;
					}
				}
			}
			if (fill > bestFill) {
				continue;
			}

			double weight = Math.log(node.getStatesSize());
			for (int j = degree - 1; j >= 0; j--) {
				weight += Math.log(adj.get(j).getStatesSize());
			}

			if (fill < bestFill
					|| weight < bestWeight
					|| (weight == bestWeight && degree < bestDegree)) {
				best = node;
				bestFill = fill;
				bestWeight = weight;
				bestDegree = degree;
			}
		}
		return best;
	}

	/**
	 * Method used inside {@link #triangulate(ProbabilisticNetwork)} in order to
	 * use the minimum weight heuristic.
	 * 
	 * @param nodes
	 *            available nodes. {@link Node#getAdjacents()} must be filled
	 *            already.
	 * @return a node having the set of adjacent nodes with a minimum weight
	 */
	protected Node getMinWeightNode(List<Node> nodes) {
		Node v;
		Node auxNode;
		double p;

		Node noMin = null;
		double pmin = Double.MAX_VALUE;

		for (int i = nodes.size() - 1; i >= 0; i--) {
			auxNode = nodes.get(i);
			p = Math.log(auxNode.getStatesSize());

			for (int j = auxNode.getAdjacents().size() - 1; j >= 0; j--) {
				v = auxNode.getAdjacents().get(j);
				p += Math.log(v.getStatesSize());
			}
			if (p < pmin) {
				pmin = p;
				noMin = auxNode;
			}
		}

//		assert noMin != null;
		return noMin;
	}

	/**
	 * Method used inside {@link #triangulate(ProbabilisticNetwork)} in order to
	 * eliminate nodes and reduce the graph after adding a new arc to result in
	 * a new chord. The new arcs are included in
	 * {@link SingleEntityNetwork#getMarkovArcs()} of {@link #getNet()}.
	 * {@link Node#getAdjacents()} is also updated accordingly to the new arcs.
	 * 
	 * @param node
	 *            node to be eliminated
	 * @param nodes
	 *            available nodes
	 * @see #minimumWeightElimination(List, ProbabilisticNetwork, List)
	 * @see ProbabilisticNetwork#getMarkovArcs()
	 * @see Node#getAdjacents()
	 */
	protected void addChordAndEliminateNode(Node node, List<Node> nodes,
			ProbabilisticNetwork net) {
		for (int i = node.getAdjacents().size() - 1; i > 0; i--) {
			Node auxNode1 = node.getAdjacents().get(i);

			for (int j = i - 1; j >= 0; j--) {
				Node auxNode2 = node.getAdjacents().get(j);
				if (!auxNode2.getAdjacents().contains(auxNode1)) {
					Edge auxArco = new Edge(auxNode1, auxNode2);
					if (net.isCreateLog()) {
						net.getLogManager()
								.append(auxNode1.getName()
										+ resource.getString("linkedName")
										+ auxNode2.getName() + "\n");
					}
					net.getMarkovArcs().add(auxArco);
					auxNode1.getAdjacents().add(auxNode2);
					auxNode2.getAdjacents().add(auxNode1);
				}
			}
		}

		for (int i = node.getAdjacents().size() - 1; i >= 0; i--) {
			Node auxNo1 = node.getAdjacents().get(i);
			auxNo1.getAdjacents().remove(node);
		}
		nodes.remove(node);
	}

	/**
	 * This method is used inside {@link #triangulate(ProbabilisticNetwork)} in
	 * order to verify whether we need to insert another arc in order to
	 * eliminate a node.
	 * 
	 * @param auxNo
	 * @return
	 */
	protected boolean isNeedingMoreArc(Node node, ProbabilisticNetwork net) {
		if (node.getAdjacents().size() < 2) {
			return false;
		}

		for (int i = node.getAdjacents().size() - 1; i > 0; i--) {
			Node auxNo1 = node.getAdjacents().get(i);

			for (int j = i - 1; j >= 0; j--) {
				Node auxNo2 = node.getAdjacents().get(j);
				if (!auxNo2.getAdjacents().contains(auxNo1)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Checks the consistency of junction tree and network.
	 * 
	 * @param net
	 * @see #run()
	 */
	protected void verifyConsistency(Graph net) {
		if (this.getVerifyConsistencyCommandList() != null) {
			for (IJunctionTreeCommand command : this
					.getVerifyConsistencyCommandList()) {
				command.doAction(this, net);
			}
		}
	}

	/**
	 * Template method for {@link #verifyConsistency(ProbabilisticNetwork)}
	 * 
	 * @param net
	 * @throws Exception
	 */
	protected void verifyUtility(Graph graph) throws Exception {
		if (graph instanceof ProbabilisticNetwork) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
			// just check that all utility nodes don't have children
			for (Node node : net.getNodes()) {
				if (node.getType() == Node.UTILITY_NODE_TYPE
						&& node.getChildren().size() != 0) {
					throw new Exception(resource.getString("variableName")
							+ node + resource.getString("hasChildName"));
				}
			}
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#setNetwork(
	 * unbbayes.prs.Graph)
	 */
	public void setNetwork(Graph g) throws IllegalArgumentException {
		this.setNet((ProbabilisticNetwork) g);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.util.extension.bn.inference.IInferenceAlgorithm#getNetwork()
	 */
	public Graph getNetwork() {
		return this.getNet();
	}

	/**
	 * @return the net
	 */
	public ProbabilisticNetwork getNet() {
		return net;
	}

	/**
	 * @param net
	 *            the net to set
	 */
	public void setNet(ProbabilisticNetwork net) {
		this.net = net;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#reset()
	 */
	/**
	 * Retracts all evidence and restores the prior probabilities.<br/>
	 * This also removes, by {@link #clearVirtualNodes()}, the virtual nodes that likelihood (soft)
	 * evidence added to the network (issue #142): retracting all evidence retracts likelihood
	 * evidence too, so the network is left with its original nodes only. The only exception is the
	 * reset that {@link #DEFAULT_INFERENCE_ALGORITHM_LISTENER} itself does right before a propagation
	 * (in {@link IInferenceAlgorithmListener#onBeforePropagate(IInferenceAlgorithm)}), which re-enters
	 * the findings of the virtual nodes it has just created.
	 * @see #removeVirtualNodes(INode)
	 */
	public void reset() {
		for (IInferenceAlgorithmListener listener : this
				.getInferenceAlgorithmListeners()) {
			listener.onBeforeReset(this);
		}
		if (beforePropagateDepth <= 0) {
			this.clearVirtualNodes();
		}
		try {
			this.getNet().initialize();
			// the status label of the GUI is updated by a listener registered by the GUI
			// (unbbayes.gui.option.JunctionTreeAlgorithmGUIListener#onAfterReset), see issue #40
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		for (IInferenceAlgorithmListener listener : this
				.getInferenceAlgorithmListeners()) {
			listener.onAfterReset(this);
		}
	}

	/**
	 * Just delegates to {@link #propagate(Clique, boolean)} passing null and
	 * true as its argument.
	 * <p>
	 * It returns without a warning when there is no answer for the findings: every
	 * probability is then 0 or NaN. If you show or use the numbers, call
	 * {@link #checkEvidence(IInferenceAlgorithm)} after it (#2923).
	 * <p>
	 * A probability of 0 can also mean a possible state whose probability is
	 * below about 1e-11.
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#propagate()
	 */
	public void propagate() {
		this.propagate(null, true);
	}

	/** A decision isn't more or less probable: the likelihood has no meaning there, and every number would be wrong (#3675). */
	private void refuseLikelihoodOnADecision() {
		if (getNet() == null) {
			return;
		}
		for (Node node : getNet().getNodes()) {
			if (node instanceof DecisionNode && (((DecisionNode) node).hasLikelihood() || ((DecisionNode) node).getVectorFinding() != null)) {
				throw new IllegalArgumentException(java.text.MessageFormat.format(unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.prs.bn.resources.BnResources.class.getName()).getString("likelihoodOnDecision"), node.getName()));
			}
		}
	}

	/**
	 * Whether the node is in more than one table of the model: then taking it out of each table by itself is not exact.
	 * Cliques of uncertain evidence don't count. Nor does a clique whose nodes are all in another one, such as the one
	 * left when a child of the node is absorbed: after a propagation it says nothing that the other one doesn't.
	 */
	private boolean isInSeveralCliques(Node node) {
		List<List<Node>> tables = new ArrayList<List<Node>>();
		for (Clique clique : getNet().getJunctionTree().getCliquesContainingAllNodes(Collections.singletonList((INode) node), Integer.MAX_VALUE)) {
			List<Node> members = clique.getNodesList();
			boolean adds = true;
			for (Node member : members) {
				adds &= !getNet().isEvidenceNode(member);
			}
			for (Iterator<List<Node>> iterator = tables.iterator(); adds && iterator.hasNext();) {
				List<Node> table = iterator.next();
				if (table.containsAll(members)) {
					adds = false;
				} else if (members.containsAll(table)) {
					iterator.remove();
				}
			}
			if (adds) {
				tables.add(members);
			}
		}
		return tables.size() > 1;
	}

	/** Removing a node with children changes the tables of the children, which the tree doesn't know (#4482). */
	private void refuseTreeWithoutAParent() {
		if (getNet() == null) {
			return;
		}
		String removed = getNet().getParentRemovedSinceCompile();
		if (removed != null) {
			throw new IllegalStateException(java.text.MessageFormat.format(unbbayes.util.ResourceController.newInstance()
					.getBundle(unbbayes.prs.bn.resources.BnResources.class.getName()).getString("compileAfterRemoval"), removed));
		}
	}

	/**
	 * Performs a junction tree algorithm propagation, but only for the subtree
	 * of the junction tree which is rooted by the clique passed as the
	 * argument. This is particularly useful if only 1 clique has evidence and
	 * such clique is part of a disconnected subnet (thus, the nodes in the
	 * subnet are part of a sub-tree in the junction tree which is connected
	 * with some empty separator).
	 * 
	 * @param rootOfSubtree:
	 *            only this clique and its descendants will be considered in the
	 *            propagation.
	 * @param isToUpdateMarginals
	 *            : if this is false and rootOfSubtree != null, then marginal
	 *            probabilities of all nodes will not be updated at the end of
	 *            execution of this method. Otherwise, the marginal
	 *            probabilities will be updated with no problem. Use this
	 *            feature in order to avoid marginal updating when several
	 *            propagations are expected to be executed in a sequence, and
	 *            the marginals are not required to be updated at each
	 *            propagation (so that we won't run the marginal updating
	 *            several times unnecessarily).
	 */
	public void propagate(Clique rootOfSubtree, boolean isToUpdateMarginals) {
		refuseLikelihoodOnADecision();
		refuseTreeWithoutAParent();
		beforePropagateDepth++;
		try {
			for (IInferenceAlgorithmListener listener : this
					.getInferenceAlgorithmListeners()) {
				listener.onBeforePropagate(this);
			}
		} finally {
			beforePropagateDepth--;
		}
		try {
			if (rootOfSubtree != null) {
				this.getNet().updateEvidences(rootOfSubtree,
						isToUpdateMarginals);
			} else {
				this.getNet().updateEvidences();
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		// the status label of the GUI (probability of evidence) is updated by a listener
		// registered by the GUI (unbbayes.gui.option.JunctionTreeAlgorithmGUIListener#onAfterPropagate),
		// so that this class does not depend on Swing (issue #40)

		for (IInferenceAlgorithmListener listener : this
				.getInferenceAlgorithmListeners()) {
			listener.onAfterPropagate(this);
		}
	}

	/**
	 * To call after {@link #propagate()}, by a program that can tell its user: throws if there is no answer for the
	 * findings, because they can't all be true or are too improbable to compute with. The tables then hold only zeros or
	 * NaN, so this first puts back the probabilities that the nodes had before the propagation. The findings stay (#2923).
	 * <p>
	 * {@link #propagate()} itself doesn't throw: MEBN's headless queries, for one, answer such findings on their own.
	 * 
	 * @param algorithm : the algorithm that has just propagated. Nothing happens if it didn't use a junction tree, such as
	 *            a sampling algorithm: the network may still have the tree of an earlier one. Nor if a plug-in uses the
	 *            tree for other numbers than probabilities.
	 * @throws ImpossibleEvidenceException if there is no answer for these findings
	 */
	public static void checkEvidence(IInferenceAlgorithm algorithm) {
		if (algorithm instanceof ApproximateMutualInformationAlgorithmWrapper) {
			algorithm = ((ApproximateMutualInformationAlgorithmWrapper) algorithm).getWrappedAlgorithm();
		} else if (algorithm instanceof CPTMutualInformationAlgorithm) {
			algorithm = ((CPTMutualInformationAlgorithm) algorithm).getWrappedObject();
		}
		if (!(algorithm instanceof JunctionTreeAlgorithm)) {
			return;
		}
		Graph network = algorithm.getNetwork();
		if (!(network instanceof SingleEntityNetwork)
				|| !(((SingleEntityNetwork) network).getJunctionTree() instanceof JunctionTree)) {
			return;
		}
		JunctionTree tree = (JunctionTree) ((SingleEntityNetwork) network).getJunctionTree();
		boolean tooImprobable = tree.isEvidenceTooImprobable();
		if (!tooImprobable && !tree.isEvidenceImpossible()) {
			return;
		}
		if (!tooImprobable) {
			// a product of small numbers can become 0 too: say "can't all be true" only if that is certain
			tooImprobable = EvidenceSupport.isPossible((SingleEntityNetwork) network, tree);
		}
		for (Node node : ((SingleEntityNetwork) network).getNodesCopy()) {
			if (!(node instanceof TreeVariable)) {
				continue; // utility nodes have no probabilities
			}
			TreeVariable variable = (TreeVariable) node;
			showWithoutFindings(variable);
		}
		throw new ImpossibleEvidenceException(
				unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.bn.resources.BnResources.class.getName())
						.getString(tooImprobable ? "tooImprobableEvidence" : "impossibleEvidence"),
				tooImprobable);
	}

	/** Puts back the probabilities that a node had before any evidence. Its own finding stays. */
	private static void showWithoutFindings(TreeVariable variable) {
		variable.restoreMarginal();
		if (variable.hasLikelihood()) {
			return; // not propagated yet, and it isn't shown before
		}
		if (variable.getVectorFinding() != null) {
			variable.addVectorFinding(variable.getVectorFinding());
		} else if (variable.hasEvidence()) {
			variable.addFinding(variable.getEvidence(), variable.isNegativeFinding());
		}
	}

	/** New probabilities that were propagated, as they were given. The virtual nodes only have vectors (#3494). */
	private final Map<TreeVariable, float[]> newProbabilities = new LinkedHashMap<TreeVariable, float[]>();

	/** The same for new probabilities that depend on other nodes: a table, as it was given. */
	private final Map<TreeVariable, NumbersWithCondition> numbersWithCondition = new LinkedHashMap<TreeVariable, NumbersWithCondition>();

	/** New probabilities of a node for each state of other nodes. */
	private static final class NumbersWithCondition {
		private final float[] numbers;
		private final List<INode> conditions;

		private NumbersWithCondition(float[] numbers, List<INode> conditions) {
			this.numbers = numbers.clone(); // the extractor changes the node's own array
			this.conditions = new ArrayList<INode>(conditions);
		}
	}

	/** See {@link #getSoftEvidenceFit()}. */
	private SoftEvidenceFit softEvidenceFit;

	/**
	 * True while {@link #getJointProbability(Map)} adds findings to a copy of the network, to multiply conditional probabilities of
	 * the answer that is shown. The vectors in the copy must then stay as they are: that answer is not to be fitted again.
	 */
	private boolean isConditioning;

	/** See {@link #setFitCanceled(BooleanSupplier)}. */
	private BooleanSupplier fitCanceled;

	/**
	 * @return how the new probabilities (soft evidence by Jeffrey's rule) of the last propagation were fitted: exactly or not,
	 *         and the probability of the other evidence, because new probabilities have none of their own. Null if there were none,
	 *         or only such that depend on another node (#3494)
	 */
	public SoftEvidenceFit getSoftEvidenceFit() {
		return softEvidenceFit;
	}

	/**
	 * For a program that calculates on a copy of the network with the same evidence (#4031). The added node, or in a network with
	 * decisions the vector, holds only what followed from the numbers and the other evidence.
	 * <p>
	 * <b>Not yet public API.</b>
	 *
	 * @param node a node that this algorithm added for evidence, or one with a {@link TreeVariable#getVectorFinding()}
	 * @return the new probabilities that were given, for each state of the node, and of its conditions if it has any; null if the
	 *         evidence is a likelihood, or no such evidence
	 */
	@Override
	public float[] getNewProbabilities(INode node) {
		if (!getVirtualNodesToCliquesAndSeparatorsMap().containsKey(node)) {
			return newProbabilities.containsKey(node) ? newProbabilities.get(node).clone() : null;
		}
		INode about = node.getParentNodes().get(0);
		if (node.getParentNodes().size() == 1) {
			return newProbabilities.containsKey(about) ? newProbabilities.get(about).clone() : null;
		}
		return numbersWithCondition.containsKey(about) ? numbersWithCondition.get(about).numbers.clone() : null;
	}

	/**
	 * @return true if the next propagation has to fit new probabilities on more than one node, which can take a while (#3494):
	 *         ask {@link #setFitCanceled(BooleanSupplier)} for a way out
	 */
	public boolean isFitOfSeveralNodes() {
		if (!(getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor) || getNet() == null) {
			return false;
		}
		Set<Node> nodes = new LinkedHashSet<Node>(newProbabilities.keySet());
		for (Node node : getNet().getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood()) {
				nodes.add(node);
			}
		}
		return nodes.size() > 1;
	}

	/**
	 * Fitting new probabilities on several nodes can take many propagations (#3494).
	 * @param canceled asked before each of them. When it says true, {@link #propagate()} throws a
	 *                 {@link java.util.concurrent.CancellationException} and leaves the evidence and all numbers as they were.
	 *                 Null if it can't be canceled
	 */
	public void setFitCanceled(BooleanSupplier canceled) {
		this.fitCanceled = canceled;
	}

	/**
	 * If so, a window propagates on another thread and, after a second, shows a dialog with <i>Cancel</i>, which is told
	 * through {@link #setFitCanceled(BooleanSupplier)}. An algorithm that says so throws
	 * {@link java.util.concurrent.CancellationException} when canceled.
	 *
	 * @return true if the next propagation can take long; here, when new probabilities on several nodes are fitted
	 */
	public boolean isPropagationLong() {
		return isFitOfSeveralNodes();
	}

	/** @return the key, in the controller's texts, of what the dialog of a long propagation says; {0} is the seconds */
	public String getLongPropagationText() {
		return "fitting";
	}

	/**
	 * With {@link JeffreyRuleLikelihoodExtractor}, before a propagation: finds the vectors that put every node with new
	 * probabilities on its numbers, those propagated earlier included. They then wait in the nodes, as if all of them had just
	 * been entered. So the order in which evidence was entered doesn't change the answer (#3494), and an answer never keeps
	 * something of a finding that was taken back (#3804).
	 * <p>
	 * New probabilities that depend on other nodes work for one node at a time. {@link #retractOldLikelihoodEvidence(boolean)}
	 * then works out their vector.
	 *
	 * @return true if a node with such probabilities waits for its vector
	 * @throws NewProbabilitiesException if there is no answer. The findings stay, and the nodes show their probabilities
	 *             without any findings, as after {@link #checkEvidence(IInferenceAlgorithm)}
	 */
	private boolean fitNewProbabilities() {
		if (isConditioning) {
			return false;
		}
		softEvidenceFit = null;
		if (!(getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor) || getNet().getJunctionTree() == null) {
			newProbabilities.clear();
			numbersWithCondition.clear();
			return false;
		}
		Map<TreeVariable, double[]> given = new LinkedHashMap<TreeVariable, double[]>();
		List<TreeVariable> dependent = new ArrayList<TreeVariable>();
		// first those that were propagated before, then the new ones, so that the last one in the list was entered last
		Set<INode> virtualNodes = getVirtualNodesToCliquesAndSeparatorsMap().keySet();
		Map<TreeVariable, List<INode>> dependsOn = new LinkedHashMap<TreeVariable, List<INode>>();
		Set<INode> withVirtualNode = new LinkedHashSet<INode>();
		// a state chosen later on the same node takes the place of the numbers
		Set<TreeVariable> withState = new LinkedHashSet<TreeVariable>();
		for (INode virtualNode : virtualNodes) {
			List<INode> parents = virtualNode.getParentNodes();
			TreeVariable node = (TreeVariable) parents.get(0);
			Map<TreeVariable, ?> numbers = parents.size() > 1 ? numbersWithCondition : newProbabilities;
			if (numbers.containsKey(node) && node.hasEvidence() && !node.hasLikelihood() && node.getVectorFinding() == null) {
				withState.add(node);
			} else if (parents.size() == 1) {
				withVirtualNode.add(node);
			} else if (!node.hasLikelihood()) { // else the new one replaces it
				dependent.add(node);
				dependsOn.put(node, new ArrayList<INode>(parents.subList(1, parents.size())));
			}
		}
		for (Map.Entry<TreeVariable, float[]> each : newProbabilities.entrySet()) {
			TreeVariable node = each.getKey();
			if (node.getVectorFinding() != null || withVirtualNode.contains(node) && !node.hasEvidence()) {
				given.put(node, toDouble(each.getValue()));
			} // else removed, or something newer on the node takes its place
		}
		for (Node each : getNet().getNodes()) {
			if (each instanceof TreeVariable && ((TreeVariable) each).hasLikelihood()) {
				TreeVariable node = (TreeVariable) each;
				if (node.getLikelihoodParents().isEmpty()) {
					given.put(node, toDouble(node.getLikelihood()));
				} else {
					given.remove(node);
					dependent.add(node);
					dependsOn.put(node, new ArrayList<INode>(node.getLikelihoodParents()));
				}
			}
		}
		if (!dependent.isEmpty() && dependent.size() + given.size() > 1) {
			TreeVariable last = dependent.get(dependent.size() - 1);
			List<String> others = new ArrayList<String>();
			for (Node each : getNet().getNodes()) {
				if (each != last && (given.containsKey(each) || dependent.contains(each))) {
					others.add(each.getName());
				}
			}
			List<String> names = new ArrayList<String>();
			for (INode each : dependsOn.get(last)) {
				names.add(each.getName());
			}
			showWithoutFindings();
			throw NewProbabilitiesException.dependsOnOther(last.getName(), names, others);
		}
		if (!dependent.isEmpty()) {
			forgetNumbers(given.keySet(), dependent, withState);
			TreeVariable node = dependent.get(0);
			if (node.hasLikelihood()) {
				numbersWithCondition.put(node, new NumbersWithCondition(node.getLikelihood(), node.getLikelihoodParents()));
				return true;
			}
			NumbersWithCondition before = numbersWithCondition.get(node);
			if (before != null) {
				node.addLikeliHood(before.numbers.clone(), before.conditions);
			}
			return before != null;
		}
		if (given.isEmpty()) {
			forgetNumbers(given.keySet(), dependent, withState);
			return false;
		}
		// the fit works out new vectors for these nodes, so none of their old ones may count as other evidence
		List<INode> replaced = new ArrayList<INode>();
		for (INode virtualNode : virtualNodes) {
			INode node = virtualNode.getParentNodes().get(0);
			if (given.containsKey(node) || withState.contains(node)) {
				replaced.add(virtualNode);
			}
		}
		SoftEvidenceFit fit;
		try {
			fit = SoftEvidenceFit.of(getNet(), given, replaced, fitCanceled);
		} catch (NewProbabilitiesException e) {
			showWithoutFindings();
			throw e;
		}
		forgetNumbers(given.keySet(), dependent, withState);
		for (Map.Entry<TreeVariable, double[]> each : given.entrySet()) {
			TreeVariable node = each.getKey();
			float[] numbers = new float[each.getValue().length];
			float[] same = new float[numbers.length];
			for (int i = 0; i < numbers.length; i++) {
				numbers[i] = (float) each.getValue()[i];
				same[i] = 1f / numbers.length;
			}
			removeVirtualNodes(node);
			node.addLikeliHood(numbers);
			// without a fit, the other findings have no answer: these numbers then change nothing about that
			node.setFittedVector(fit == null ? same : fit.getVector(node));
			newProbabilities.put(node, numbers.clone());
		}
		softEvidenceFit = fit;
		return false; // the vectors are there, and nothing old is left in the network
	}

	/**
	 * Forgets the numbers that no longer count. Only call it once nothing can be refused or canceled any more: until then the
	 * old virtual nodes are still there, and the next attempt has to know whose they are.
	 * @param withState nodes on which a state was chosen after their numbers were propagated
	 */
	private void forgetNumbers(Collection<TreeVariable> given, Collection<TreeVariable> dependent, Collection<TreeVariable> withState) {
		newProbabilities.keySet().retainAll(given);
		numbersWithCondition.keySet().retainAll(dependent);
		for (TreeVariable node : withState) {
			removeVirtualNodes(node);
		}
	}

	private void showWithoutFindings() {
		if (getNet().firstInitialization) {
			// nothing was calculated since the compilation, so the nodes have no copy to go back to yet, and the junction tree
			// still has the probabilities without findings (#3883)
			getNet().updateMarginals();
			getNet().copyMarginal();
		}
		for (Node node : getNet().getNodesCopy()) {
			if (node instanceof TreeVariable) {
				showWithoutFindings((TreeVariable) node);
			}
		}
	}

	private static double[] toDouble(float[] values) {
		double[] ret = new double[values.length];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = values[i];
		}
		return ret;
	}

	/**
	 * Add a virtual node with 2 states. This is the main mechanism used in
	 * likelihood evidence and soft evidence. The new virtual node is just a
	 * child of parentNode. It assumes parentNodes are all within
	 * {@link #getNet()} and {@link #getLikelihoodExtractor()} can extract the
	 * likelihood from parentNodes.<br/>
	 * It will fill the table of the virtual node as follows:<br/>
	 * <var> Parent2State0 Parent2State0 Parent2State0 <br/>
	 * ParentState0 ParentState1 ParentState2 ... <br/>
	 * virtState1 likelihood[0] likelihood[1] likelihood[2] <br/>
	 * virtState2 1-likelihood[0] 1-likelihood[1] 1-likelihood[2] <br/>
	 * <var/>
	 * 
	 * @param parentNodes
	 *            : all nodes to become parents of the virtual evidence.
	 *            Usually, this is a list with 1 element, but if you want to add
	 *            conditional soft evidence, then the first node of this list
	 *            will be the node whose soft evidence will be added, and the
	 *            other nodes are the nodes assumed to be true in the
	 *            conditional evidence. The first node in this list will be the
	 *            main parent of the new virtual node.
	 * @param graph
	 *            : the network containing parentNodes
	 * @return the generated virtual node
	 * @throws Exception
	 * @author Shou Matsumoto
	 * @author Alexandre Martins
	 */
	public INode addVirtualNode(Graph graph, List<INode> parentNodes)
			throws Exception {

		// assertion
		if (parentNodes == null || parentNodes.size() <= 0) {
			throw new IllegalArgumentException("parentNodes == null");
		}

		// extract network
		SingleEntityNetwork net = this.getNet();
		if (net == null) {
			throw new IllegalStateException("Network == null");
		}

		if (net.isID()) {
			throw new IllegalArgumentException(
					"Virtual nodes for influence diagrams not supported yet.");
		}

		// extract likelihood value from extractor
		float[] likelihood = this.getLikelihoodExtractor()
				.extractLikelihoodRatio(graph, parentNodes.get(0));
		// reset any finding of the main parent (the parent with the likelihood
		// evidence)
		((TreeVariable) parentNodes.get(0)).resetLikelihood();

		// this is going to be the virtual node for propagation of likelihood
		// evidence
		ProbabilisticNode virtualNode = new ProbabilisticNode();

		// set the position of the virtual node to be close to the node (1st
		// element of the list) that we are adding evidence
		java.awt.geom.Point2D.Double position = ((Node) parentNodes.get(0))
				.getPosition();
		virtualNode.setPosition(
				position.getX() + virtualNodePositionRandomness * Math.random(),
				position.getY()
						+ virtualNodePositionRandomness * Math.random());

		// generate name of virtual node
		String newName = getVirtualNodePrefix();
		for (INode node : parentNodes) {
			newName += node.getName();
		}
		// append the likelihood value to the name of the node
		if (likelihood.length <= parentNodes.get(0).getStatesSize()) {
			for (float f : likelihood) {
				newName += "_" + f;
			}
		}
		if (net.getNodeIndex(newName) >= 0) {
			// guarantee a unique name
			for (int i = 1; i < Integer.MAX_VALUE; i++) { // We assume
															// Integer.MAX_VALUE
															// is enough...
				if (net.getNodeIndex(newName + "_" + i) < 0) {
					// Supposedly, there is no node with the same name. Use it
					newName = newName + "_" + i;
					break;
				}
			}
		}
		virtualNode.setName(newName);
		// we need to add only 2 states (one will be set as a finding)
		// TODO change the names of default states
		virtualNode
				.appendState(resource.getString("softEvidenceState"));
		virtualNode.appendState(resource.getString("dummyState"));

		addToNetwork(virtualNode, parentNodes, likelihood);
		return virtualNode;
	}

	/**
	 * Adds a virtual node, which has its name and its two states already, to the network and to its junction tree, and enters its
	 * finding.
	 * @param likelihood for each combination of the parents' states
	 */
	private void addToNetwork(ProbabilisticNode virtualNode, List<INode> parentNodes, float[] likelihood) throws Exception {
		SingleEntityNetwork net = this.getNet();
		virtualNode.setInternalIdentificator(net.getNodeCount());
		net.addNode(virtualNode);

		// init potential table for virtual node
		PotentialTable virtualNodeCPT = virtualNode.getProbabilityFunction();
		if (virtualNodeCPT.getVariablesSize() <= 0) {
			// if virtualNode itself is not registered as a variable in
			// virtualNodeCPT, add it
			virtualNodeCPT.addVariable(virtualNode);
		}

		// add edge from parentNodes to the virtual node
		for (INode parentNode : parentNodes) {
			net.addEdge(new Edge((Node) parentNode, virtualNode));
		}

		/*
		 * Fill virtualNodeCPT like the following table:
		 * 
		 * Parent2State0 Parent2State0 Parent2State0 ParentState0 ParentState1
		 * ParentState2 ... virtState1 likelihood[0] likelihood[1] likelihood[2]
		 * virtState2 1-likelihood[0] 1-likelihood[1] 1-likelihood[2]
		 * 
		 * 
		 */
		try {
			for (int i = 0; i < virtualNodeCPT.tableSize() / 2; i++) {
				virtualNodeCPT.setValue(2 * i, likelihood[i]);
				virtualNodeCPT.setValue(2 * i + 1, 1 - likelihood[i]);
			}
		} catch (ArrayIndexOutOfBoundsException e) {
			throw new IllegalArgumentException(
					resource.getString("sizeOfLikelihoodException")
							+ resource.getString("expectedSize")
							+ virtualNodeCPT.tableSize() / 2,
					e);
		}

		// this is not necessary for ProbabilisticNode, but other types of nodes
		// may need explicit initialization of the marginals
		virtualNode.initMarginalList();

		// update the marginal values (we only updated clique/separator
		// potentials, thus, the marginals still have the old values if we do
		// not update)
//		virtualNode.updateMarginal();
//		virtualNode.copyMarginal();

		// set finding always to the first state (because the second state is
		// just a dummy state)
		virtualNode.addFinding(0);

		// create clique and separator for the virtual node
		Collection<IRandomVariable> sepAndCliqueSet;
		try {
			sepAndCliqueSet = createCliqueAndSeparatorForVirtualNode(virtualNode, parentNodes, net);
		} catch (RuntimeException e) {
			getNet().removeNode(virtualNode, false); // a node without a clique would make every later propagation fail (#3686)
			throw e;
		}

		// register new virtual node (so that it can be removed later)
		this.getVirtualNodesToCliquesAndSeparatorsMap().put(virtualNode,
				new PartsOfVirtualNode(sepAndCliqueSet, parentNodes.size()));
	}

	/**
	 * This is used in {@link #addVirtualNode(Graph, List)} in order to
	 * instantiate cliques and separators related to the virtual node, add such
	 * cliques/separators to the junction tree, and link
	 * {@link Clique#getAssociatedProbabilisticNodesList()} and
	 * {@link TreeVariable#getAssociatedClique()}. <br/>
	 * Subclasses may overwrite this method in order to customize how cliques
	 * and separators related to the virtual node (of soft/likelihood evidences)
	 * will be handled by the algorithm. For instance, algorithms not actually
	 * using junction trees can simply overwrite this method so that it does not
	 * do anything. <br/>
	 * Each virtual node can be removed on its own, in any order (issue #3686). So its clique is never attached to
	 * the clique of another virtual node, and its clique and separator get numbers that no other one has:
	 * {@link #removeVirtualNodeFromNetwork(INode)} and {@link JunctionTree#getSeparator(Clique, Clique)} find them by number.
	 * 
	 * @param virtualNode
	 *            : the virtual node generated in
	 *            {@link #addVirtualNode(Graph, List)}
	 * @param parentNodes
	 *            : the same arguments of {@link #addVirtualNode(Graph, List)}
	 * @param net
	 *            : the net containing the junction tree where cliques and
	 *            separators generated by this method will be included.
	 * @return : the cliques and separators generated (and included to junction
	 *         tree) by this method.
	 */
	protected Collection<IRandomVariable> createCliqueAndSeparatorForVirtualNode(
			ProbabilisticNode virtualNode, List<INode> parentNodes,
			SingleEntityNetwork net) {
		// prepare junction tree so that we can manipulate cliques
		IJunctionTree junctionTree = net.getJunctionTree();

		// find the smallest clique containing all the parents
		int smallestSize = Integer.MAX_VALUE;
		Clique smallestCliqueContainingAllParents = null;
		for (Clique clique : junctionTree
				.getCliquesContainingAllNodes(parentNodes, Integer.MAX_VALUE)) {
			// the clique of another virtual node may be the smallest, but it goes away with that node's evidence (#3686)
			if (!clique.getNodesList().contains(virtualNode)
					&& Collections.disjoint(clique.getNodesList(), getVirtualNodesToCliquesAndSeparatorsMap().keySet())
					&& (clique
					.getProbabilityFunction().tableSize() < smallestSize)) {
				smallestCliqueContainingAllParents = clique;
				smallestSize = clique.getProbabilityFunction().tableSize();
			}
		}

		// if could not find smallest clique, the arguments are inconsistent
		if (smallestCliqueContainingAllParents == null) {
			throw new IllegalArgumentException(
					resource.getString("noCliqueForNodes") + parentNodes);
		}

		// reorder parent nodes, so that the order matches the nodes in clique
		// potential.
		List<INode> orderedParentNodes = new ArrayList<INode>(
				parentNodes.size());
//		for (INode parent : smallestCliqueContainingAllParents.getNodes()) {
		for (INode parent : smallestCliqueContainingAllParents
				.getProbabilityFunction().variableList) { // use the ordering of
															// variables in
															// clique table
															// instead
			if (parentNodes.contains(parent)) {
				orderedParentNodes.add(parent);
			}
		}

		// create clique for the virtual node and parents
		Clique cliqueOfVirtualNode = new Clique();
		cliqueOfVirtualNode.getNodesList().add(virtualNode);
		cliqueOfVirtualNode.getNodesList().addAll((List) orderedParentNodes); // TODO
																				// check
																				// if
																				// clique#getNodes()
																				// is
																				// sensitive
																				// to
																				// ordering
																				// (clique
																				// tables
																				// are,
																				// but
																				// this
																				// is
																				// usually
																				// not
																				// so
																				// sensitive).
		cliqueOfVirtualNode.getProbabilityFunction().addVariable(virtualNode);
		for (INode parentNode : orderedParentNodes) { // use same ordering of
														// variables in clique
														// table, because some
														// algorithms may
														// require same
														// ordering.
			cliqueOfVirtualNode.getProbabilityFunction()
					.addVariable(parentNode);
		}
		// not the number of cliques: after a virtual node was removed, another clique may have that number (#3686)
		int cliqueNumber = 0;
		for (Clique clique : junctionTree.getCliques()) {
			cliqueNumber = Math.max(cliqueNumber, clique.getInternalIdentificator() + 1);
		}
		cliqueOfVirtualNode.setInternalIdentificator(cliqueNumber);

		// add clique to junction tree, so that the algorithm can handle the
		// clique correctly
		junctionTree.getCliques().add(cliqueOfVirtualNode);

		// create separator between the clique of parent nodes and virtual node
		// (the separator should contain all parents)
		Separator separatorOfVirtualCliqueAndParents = new Separator(
				smallestCliqueContainingAllParents, cliqueOfVirtualNode);
		separatorOfVirtualCliqueAndParents
				.setNodes(new ArrayList<Node>((List) orderedParentNodes));
		for (INode parentNode : orderedParentNodes) { // again, use the same
														// ordering of variables
														// in clique table
			separatorOfVirtualCliqueAndParents.getProbabilityFunction()
					.addVariable(parentNode);
		}
		// separators count down from -1, and theirs has to be a new number too (#3686)
		int separatorNumber = -1;
		for (Separator separator : junctionTree.getSeparators()) {
			separatorNumber = Math.min(separatorNumber, separator.getInternalIdentificator() - 1);
		}
		junctionTree.addSeparator(separatorOfVirtualCliqueAndParents);
		separatorOfVirtualCliqueAndParents.setInternalIdentificator(separatorNumber);

		// just to guarantee that the network is fresh
		net.resetNodesCopy();

		// now, let's link the nodes with the cliques
		cliqueOfVirtualNode.getAssociatedProbabilisticNodesList()
				.add(virtualNode);
		virtualNode.setAssociatedClique(cliqueOfVirtualNode);

		// initialize the probabilities of clique and separator
		net.getJunctionTree().initBelief(cliqueOfVirtualNode);
		net.getJunctionTree().initBelief(separatorOfVirtualCliqueAndParents); // this
																				// one
																				// sets
																				// all
																				// separator
																				// potentials
																				// to
																				// 1

//		cliqueOfVirtualNode.normalize();
//		((JunctionTree) junctionTree).absorb(cliqueOfVirtualNode, smallestCliqueContainingAllParents);
//		cliqueOfVirtualNode.normalize();

		// propagation (make sure the probabilities of the new clique and
		// separator becomes globally consistent)
//		junctionTree.consistency();
		// the above propagation doesn't seem to be necessary

		// store the potentials after propagation, so that the "reset" will
		// restore these values
		cliqueOfVirtualNode.getProbabilityFunction().copyData();
		separatorOfVirtualCliqueAndParents.getProbabilityFunction().copyData();

		// prepare a collection containing the clique of virtual node and
		// respective separator, so that we can store them and delete them from
		// JT when prompted
		Set<IRandomVariable> sepAndCliqueSet = new LinkedHashSet<IRandomVariable>();
		sepAndCliqueSet.add(cliqueOfVirtualNode);
		sepAndCliqueSet.add(separatorOfVirtualCliqueAndParents);

		return sepAndCliqueSet;
	}

	/**
	 * This method just removes all virtual nodes created in
	 * {@link #addVirtualNode(List)} from {@link #getNetwork()} by accessing
	 * #getVirtualNodes(). #getVirtualNodes() will be cleared after execution of
	 * this method.<br/>
	 * {@link #reset()} calls this method, so retracting all evidence also removes the virtual nodes
	 * of likelihood evidence (issue #142).
	 * @see #removeVirtualNodes(INode)
	 */
	public void clearVirtualNodes() {
		for (INode virtualNode : getVirtualNodesToCliquesAndSeparatorsMap()
				.keySet()) {
			removeVirtualNodeFromNetwork(virtualNode);
		}
		getVirtualNodesToCliquesAndSeparatorsMap().clear();
	}

	/**
	 * Removes the virtual nodes that carry an older likelihood (soft) evidence of the nodes
	 * which have a new likelihood, so that the new one replaces the old one (issue #921), as
	 * the new finding of a node replaces its older finding in other tools. If something was
	 * removed, the clique potentials are rebuilt from the prior, with the hard findings and the
	 * virtual nodes that remain, so that a conditional (Jeffrey) soft evidence computed afterwards
	 * is relative to a posterior which does not contain the evidence being replaced.
	 */
	protected void retractOldLikelihoodEvidence() {
		retractOldLikelihoodEvidence(false);
	}

	/**
	 * @param isAlways true to propagate the other findings also if nothing is replaced: new probabilities with a condition are
	 *                 worked out from them, and some may not be propagated yet (#3804)
	 */
	private void retractOldLikelihoodEvidence(boolean isAlways) {
		if (getNet() == null) {
			return;
		}
		List<TreeVariable> pending = new ArrayList<TreeVariable>();
		for (Node n : new ArrayList<Node>(getNet().getNodes())) {
			if (n instanceof TreeVariable && ((TreeVariable) n).hasLikelihood()) {
				pending.add((TreeVariable) n);
			}
		}
		int removed = 0;
		for (TreeVariable node : pending) {
			removed += removeVirtualNodes(node);
		}
		if (removed <= 0 && !isAlways) {
			return;
		}
		// stash the new likelihoods, because the reset retracts them
		Map<TreeVariable, float[]> likelihoods = new LinkedHashMap<TreeVariable, float[]>();
		Map<TreeVariable, List<INode>> likelihoodParents = new LinkedHashMap<TreeVariable, List<INode>>();
		for (TreeVariable node : pending) {
			likelihoods.put(node, node.getLikelihood());
			likelihoodParents.put(node, new ArrayList<INode>(node.getLikelihoodParents()));
		}
		// store the hard findings (virtual nodes included), as the listener does
		Map<String, Integer> evidenceMap = new HashMap<String, Integer>();
		Set<String> negative = new HashSet<String>();
		// likelihoods that were propagated without a virtual node (#3049)
		Map<String, float[]> vectors = new HashMap<String, float[]>();
		for (Node n : new ArrayList<Node>(getNet().getNodes())) {
			if (n instanceof TreeVariable && !pending.contains(n)) {
				TreeVariable var = (TreeVariable) n;
				if (var.hasEvidence() && !var.hasLikelihood()) {
					int index = var.getEvidence();
					if (var.getVectorFinding() != null) {
						vectors.put(var.getName(), var.getVectorFinding());
					} else if (var.isNegativeFinding()) {
						negative.add(var.getName());
					}
					evidenceMap.put(var.getName(), index);
				}
			}
		}
		beforePropagateDepth++;
		try {
			reset();
		} finally {
			beforePropagateDepth--;
		}
		for (String name : evidenceMap.keySet()) {
			TreeVariable var = (TreeVariable) getNet().getNode(name);
			if (vectors.containsKey(name)) {
				var.addVectorFinding(vectors.get(name));
			} else {
				var.addFinding(evidenceMap.get(name), negative.contains(name));
			}
		}
		try {
			getNet().updateEvidences();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		for (TreeVariable node : pending) {
			node.addLikeliHood(likelihoods.get(node), likelihoodParents.get(node));
			if (isAlways && ((JunctionTree) getNet().getJunctionTree()).isEvidenceImpossible()) {
				// the other findings have no answer: these numbers then change nothing about that
				float[] same = new float[likelihoods.get(node).length];
				Arrays.fill(same, 1f / same.length);
				node.setFittedVector(same);
			}
		}
	}

	/** Uncertain evidence lives in a virtual node once it is propagated (#142), so this removes it. */
	@Override
	public void evidenceRemoved(INode node) {
		removeVirtualNodes(node);
	}

	/**
	 * Removes the virtual nodes that carry the likelihood (soft) evidence of the given node, i.e.
	 * the virtual nodes created by {@link #addVirtualNode(Graph, List)} with the given node as
	 * the main (first) parent, or the given node itself if it is a virtual node. Use this to retract
	 * the likelihood evidence of one node (e.g. "remove evidence" of the selected node in the GUI):
	 * once the virtual node is created, the likelihood is no longer stored in the node itself
	 * ({@link TreeVariable#resetLikelihood()} is called on it), so
	 * {@link TreeVariable#resetEvidence()} alone does not retract it (issue #142).<br/>
	 * The clique potentials are not recomputed: call {@link #propagate()} (with
	 * {@link #DEFAULT_INFERENCE_ALGORITHM_LISTENER}, which resets the potentials before propagating)
	 * or {@link #reset()} afterwards.
	 * @param node : the node whose likelihood evidence is retracted, or a virtual node.
	 * @return the number of virtual nodes removed.
	 * @see #clearVirtualNodes()
	 */
	public int removeVirtualNodes(INode node) {
		if (node == null) {
			return 0;
		}
		List<INode> toRemove = new ArrayList<INode>();
		for (INode virtualNode : getVirtualNodesToCliquesAndSeparatorsMap()
				.keySet()) {
			if (virtualNode == node) {
				toRemove.add(virtualNode);
				continue;
			}
			List<INode> parents = virtualNode.getParentNodes();
			if (parents != null && !parents.isEmpty()
					&& parents.get(0) == node) {
				toRemove.add(virtualNode);
			}
		}
		for (INode virtualNode : toRemove) {
			removeVirtualNodeFromNetwork(virtualNode);
			getVirtualNodesToCliquesAndSeparatorsMap().remove(virtualNode);
		}
		return toRemove.size();
	}

	/**
	 * Removes a virtual node created by {@link #addVirtualNode(Graph, List)}, and its clique and
	 * separator, from {@link #getNet()} and its junction tree. It does not unregister it from
	 * {@link #getVirtualNodesToCliquesAndSeparatorsMap()}.
	 * @param virtualNode : a key of {@link #getVirtualNodesToCliquesAndSeparatorsMap()}
	 */
	protected void removeVirtualNodeFromNetwork(INode virtualNode) {

		// remove the node but does not update cliques
		getNet().removeNode((Node) virtualNode, false);

		// remove clique/separator from junction tree
		if (this.getNet().getJunctionTree() != null) {
			// store the separators to be deleted, and delete them later
			List<Separator> separatorsToRemove = new ArrayList<Separator>(
					getVirtualNodesToCliquesAndSeparatorsMap().size() / 2);
			for (IRandomVariable cliqueOrSep : getVirtualNodesToCliquesAndSeparatorsMap()
					.get(virtualNode)) {
				if (cliqueOrSep instanceof Clique) {
					// remove this clique from parent
					Clique clique = (Clique) cliqueOrSep;
					// this.getNet().getJunctionTree().removeSeparator((Separator)cliqueOrSep);
					// may have done this already, so check if there is a
					// reference to parent
					if (clique.getParent() != null) {
						// do not use List#remove() because it uses equals
						// internally
						int indexToRemove = -1;
						List<Clique> childrenOfParent = clique.getParent()
								.getChildren();
						for (int i = 0; i < childrenOfParent.size(); i++) {
							Clique child = childrenOfParent.get(i);
							// use this comparison, because it's faster than
							// equals()
							if (child.getInternalIdentificator() == clique
									.getInternalIdentificator()) {
								indexToRemove = i;
								break;
							}
						}
						// remove the clique containing the virtual node, if
						// found
						if (indexToRemove >= 0) {
							childrenOfParent.remove(indexToRemove);
						}
					}

					// remove the clique containing the virtual node
					List<Clique> cliques = this.getNet().getJunctionTree()
							.getCliques();
					int indexToRemove = -1;
					for (int i = 0; i < cliques.size(); i++) {
						Clique cliqueToCompare = cliques.get(i);
						// do this comparison instead of equals, which is a
						// name comparison
						if (cliqueToCompare
								.getInternalIdentificator() == cliqueOrSep
										.getInternalIdentificator()) {
							indexToRemove = i;
							break;
						}
					}
					// remove the clique containing the virtual node, if
					// found
					if (indexToRemove >= 0) {
						cliques.remove(indexToRemove);
					}
				} else {
					// keep track of separators, so that we can remove them
					// later.
					// don't remove now, because extensions of
					// JunctionTree#removeSeparator may disconnect cliques
					// by using comparisons with Object#equals, which is not
					// always precise
					separatorsToRemove.add((Separator) cliqueOrSep);
				}
			}
			// remove the separators at once, after the cliques
			for (Separator separator : separatorsToRemove) {
				this.getNet().getJunctionTree().removeSeparator(separator);
			}
		}
	}

	/**
	 * Obtains the joint probability of a set of node. For nodes [A,B,C] and
	 * states [a,b,c], the joint probability is basically the chain
	 * P(C=c)*P(B=b|C=c)*P(A|B=b,C=c).
	 * 
	 * @param nodesAndStatesToConsider
	 *            : the nodes to calculate joint probability. If negative states
	 *            are passed, then Math.abs(state + 1) will be set as 0%.
	 * @return the joint probability
	 */
	public float getJointProbability(
			Map<ProbabilisticNode, Integer> nodesAndStatesToConsider) {
		if (nodesAndStatesToConsider == null
				|| nodesAndStatesToConsider.isEmpty()) {
			throw new IllegalArgumentException(
					"This method cannot calculate joint probability without specifying the nodes && states");
		}

		// at this point, there are some values in nodesAndStatesToConsider.
		if (nodesAndStatesToConsider.size() == 1) {
			// we only need marginal probability
			ProbabilisticNode node = nodesAndStatesToConsider.keySet()
					.iterator().next();
			Integer state = nodesAndStatesToConsider.get(node);
			if (state < 0) {
				// what is the probability of "not" state
				return 1 - node.getMarginalAt(Math.abs(state + 1));
			}
			return node.getMarginalAt(state);
		}

		// check if there is a clique containing all the nodes. If so, we do not
		// need to propagate findings.
		if (isToCalculateJointProbabilityLocally()) {
			// extract 1 clique containing all nodes
			List<Clique> cliques = this.getNet().getJunctionTree()
					.getCliquesContainingAllNodes(
							(Collection) nodesAndStatesToConsider.keySet(), 1);
			if (cliques != null && !cliques.isEmpty()) {
				// obtain clone of the clique table (need clone, because we'll
				// marginalize-out some nodes)
				PotentialTable cliqueTable = (PotentialTable) cliques.get(0)
						.getProbabilityFunction().clone();
				// Obtain all nodes which are part of clique but not specified
				// in nodesAndStatesToConsider
				ArrayList<Node> nodesToMarginalizeOut = new ArrayList<Node>(
						cliques.get(0).getNodes());
				// by name: the nodes to consider can be of another network
				SameName.removeAll(nodesToMarginalizeOut,
						nodesAndStatesToConsider.keySet());
				// marginalize-out nodes that are not specified in
				// nodesAndStatesToConsider
				for (Node node : nodesToMarginalizeOut) {
					cliqueTable.removeVariable(node);
				}
				// obtain the index of the cell in cliqueTable related to the
				// states in nodesAndStatesToConsider
				int[] coordinate = new int[cliqueTable.getVariablesSize()];
				boolean hasNegativeState = false;
				for (ProbabilisticNode node : nodesAndStatesToConsider
						.keySet()) {
					int state = nodesAndStatesToConsider.get(node);
					if (state < 0) {
						hasNegativeState = true;
						break;
					}
					coordinate[cliqueTable.requireVariableIndex(node)] = state;
					// TODO check if all values were really filled
				}
				if (!hasNegativeState) {
					return cliqueTable.getValue(coordinate);
				} else {
					// sum clique potentials that matches the
					// nodesAndStatesToConsider
					double sum = 0.0;
					for (int i = 0; i < cliqueTable.tableSize(); i++) {
						// check if states related to the current cell matches
						// the states specified in nodesAndStatesToConsider
						coordinate = cliqueTable.getMultidimensionalCoord(i);
						boolean isExactMatch = true;
						for (ProbabilisticNode node : nodesAndStatesToConsider
								.keySet()) {
							Integer state = nodesAndStatesToConsider.get(node);
							if (state >= 0 && coordinate[cliqueTable
									.requireVariableIndex(node)] != state) {
								// this cell is not related to the state
								isExactMatch = false;
								break;
							} else if (state < 0
									&& coordinate[cliqueTable.requireVariableIndex(
											node)] == Math.abs(state + 1)) {
								// negative states indicates that we should not
								// consider that state. So, this cell should not
								// be used.
								isExactMatch = false;
								break;
							}
						}
						if (isExactMatch) {
							sum += cliqueTable.getValue(i);
						}
					}
					return (float) sum;
				}
			}
		}

		// if nodes are distributed across cliques, we may need to propagate
		// findings.

//		// but before that, check if the nodes are independent. If so, we can just return the product of marginals.
//		if (nodesAndStatesToConsider.size() < getNumNodesJointProbabilityOptimizationThreshold()) {
//			// this is used to check if nodes belong to disconnected subnets
//			MSeparationUtility utility = MSeparationUtility.newInstance();	
//			// convert the set of keys (nodes) to a list, so that we can quickly access them by index (we'll be picking pairs of nodes from it)
//			List<ProbabilisticNode> listOfNodesToCalculateJoint = new ArrayList<ProbabilisticNode>(nodesAndStatesToConsider.keySet());
//			// pairwise check if nodes are connected (directly or indirectly)
//			boolean isConnected = false;
//			for (int i = 0; i < listOfNodesToCalculateJoint.size()-1; i++) {
//				ProbabilisticNode node1 = listOfNodesToCalculateJoint.get(i);
//				for (int j = i+1; j < listOfNodesToCalculateJoint.size(); j++) {
//					ProbabilisticNode node2 = listOfNodesToCalculateJoint.get(j);
//					// check if there is a route between the two nodes
//					if (!utility.getRoutes(node1, node2).isEmpty() || !utility.getRoutes(node2, node1).isEmpty()) {
//						// found 1 dependent pair of nodes, so joint probability may be different from product of marginals.
//						isConnected = true;
//						break;
//					}
//				}
//			}
//			if (!isConnected) {	// no pair of nodes are connected (directly or indirectly)
//				Debug.println(getClass(), "Nodes " + listOfNodesToCalculateJoint + " belong to different disconnected subnets, so calculating joint as product of marginals...");
//				// all variables are pairwise independent, so return the product of marginals
//				float prod = 1f;	// initialize with the null value of multiplication
//				// iterate on all nodes/states in joint probability
//				for (Entry<ProbabilisticNode, Integer> nodeAndState : nodesAndStatesToConsider.entrySet()) {
//					// extract the marginal and multiply to prod
//					prod *= nodeAndState.getKey().getMarginalAt(nodeAndState.getValue());	// key is the node, and value is the state	
//				}
//				return prod;
//			}
//		}

		// some nodes are dependent each other, so we need to propagate findings

		// backup original network, so that we can revert to it later
		ProbabilisticNetwork originalNetwork = this.getNet();

		// clone net, so that we don't change the original
		ProbabilisticNetwork clonedNetwork = this
				.cloneProbabilisticNetwork(getNet());

		// we will use the cloned network from now
		this.setNet(clonedNetwork);

		// the value to return
		double ret = 1; // 1 is the identity value in multiplication
		isConditioning = true; // see there (#3494)
		try {
			// calculate P(C=c)*P(B=b|C=c)*P(A|B=b,C=c) in the cloned network
			for (ProbabilisticNode origNode : nodesAndStatesToConsider
					.keySet()) {
				// extract the state
				Integer stateIndex = nodesAndStatesToConsider.get(origNode);
				if (stateIndex == null) {
					continue; // ignore
				}
				// Extract cloned node. Original and cloned nodes have the same
				// name
				ProbabilisticNode clonedNode = (ProbabilisticNode) clonedNetwork
						.getNode(origNode.getName());

				// add evidences
				if (stateIndex < 0) {
					if (!isToUseEstimatedTotalProbability()) {
						// multiply marginal (or conditional prob) before adding
						// the finding (if we add finding, the marginals will
						// have only 0s and 1s)
						// P(not state k) is the sum of the other states' marginals
						double sumOfOthers = 0;
						for (int i = 0; i < clonedNode.getStatesSize(); i++) {
							if (i != Math.abs(stateIndex + 1)) {
								sumOfOthers += clonedNode.getMarginalAt(i);
							}
						}
						ret *= sumOfOthers;
					}
					// this is a finding for "not" this state (i.e. a finding
					// setting this state as 0%)
					clonedNode.addFinding(Math.abs(stateIndex + 1), true);
				} else {
					if (!isToUseEstimatedTotalProbability()) {
						// multiply marginal (or conditional prob) before adding
						// the finding (if we add finding, the marginals will
						// have only 0s and 1s)
						ret *= clonedNode.getMarginalAt(stateIndex);
					}
					clonedNode.addFinding(stateIndex);
				}

				// if isToUseEstimatedTotalProbability, then we shall propagate
				// all findings at once and then use
				// this.getJunctionTree().getN()
				if (!isToUseEstimatedTotalProbability()) {
					// propagate findings in the cloned network
					this.propagate();
				}
			}

			// if isToUseEstimatedTotalProbability, then we shall propagate all
			// findings at once and then use this.getJunctionTree().getN()
			if (isToUseEstimatedTotalProbability()) {
				this.propagate();
				ret = this.getJunctionTree().getN();
			}
		} catch (Throwable t) {
			this.setNet(originalNetwork);
			throw new RuntimeException(t.getMessage(), t);
		} finally {
			isConditioning = false;
		}

		// revert to original network
		this.setNet(originalNetwork);

		return (float) ret;
	}

	/**
	 * Indicates whether a given value must be considered as "unspecified" (so
	 * can assume either 0% or 100%)
	 * 
	 * @param value:
	 *            value to check
	 * @return value == null || Float.isInfinite(value) || Float.isNaN(value) ||
	 *         value < 0 || value > 1
	 */
	public boolean isUnspecifiedProb(Float value) {
		return value == null || Float.isInfinite(value) || Float.isNaN(value)
				|| value < 0 || value > 1;
	}

	/**
	 * Will attempt to obtain what is the index of hard evidence. Will return
	 * negative or null if this is not a hard evidence
	 * 
	 * @param prob
	 *            : list to check content.
	 * @return : positive value if hard evidence (it will be the index of the
	 *         state set to 100%), negative value if negative hard evidence, and
	 *         null if soft evidence. In case of negative hard evidence, then
	 *         (-RETURNED_VALUE-1) will be the index of the 1st state found to
	 *         be set to 0%.
	 * @see #getEvidenceType(List)
	 */
	public Integer getResolvedState(List<Float> prob) {
		// initial assertion
		if (prob == null || prob.isEmpty()) {
			throw new IllegalArgumentException(
					"Could not verify whether the specified probability is a hard evidence, soft evidence, or ; \"negative\" hard evidence; "
							+ "because nothing was provided.");
		}
		float sum = 0; // if the sum of specified probs is 1, then it is either
						// a positive hard evidence or a soft evidence. If not,
						// then it is negative hard evidence
		boolean hasSpecifiedProb = false; // if all probs were unspecified, then
											// this is false, and neither of the
											// three types of findings matches
											// our case
		boolean hasUnspecifiedProb = false; // if there is any unspecified
											// value, then this becomes true
		boolean hasSoftEvidence = false; // if 0 < value < 1, then it is a soft
											// evidence (not a hard evidence)
		boolean hasZeros = false; // if at least one state is specified as 0%,
									// then this flag will be turned on
		int index1stState0 = -1; // will hold the first state settled with 0%.
									// This will be used as a return if this is
									// a hard evidence
		int index1stState1 = -1; // will hold the first state settled with 100%.
									// This will be used as a return if this is
									// a negative hard evidence.
		for (int i = 0; i < prob.size(); i++) {
			Float value = prob.get(i);
			if (isUnspecifiedProb(value)) {
				hasUnspecifiedProb = true;
				continue; // ignore unspecified values for now
			}
			// at this point, value is supposedly between 0 and 1
			sum += value;
			if (value > ERROR_MARGIN && value < 1 - ERROR_MARGIN) {
				// 0 < value < 1 given error margin
				hasSoftEvidence = true;
			} else if (Math.abs(value) < ERROR_MARGIN) {
				// there is a state explicitly at 0%
				hasZeros = true;
				if (index1stState0 < 0) {
					index1stState0 = i;
				}
			} else {
				// this is a state explicitly at 100%
				if (index1stState1 < 0) {
					index1stState1 = i;
				}
			}
			hasSpecifiedProb = true; // turn on flag indicating that at least 1
										// prob was specified
		}
		if (!hasSpecifiedProb) {
			throw new IllegalArgumentException(
					"No probability was explicited in the argument. Please specify the probabability of at least 1 state");
		}
		// at this point, prob contains at least 1 state with valid probability
		// value (i.e. not all states are "unspecified")
		if (hasSoftEvidence) {
			// check if the specified soft evidence is normalized
			if (Math.abs(1f - sum) > ERROR_MARGIN) {
				throw new IllegalArgumentException("The soft evidence " + prob
						+ " does not seem to sum up to 1.");
			}
			if (hasUnspecifiedProb) {
				throw new IllegalArgumentException(
						"In a soft evidence, all values must be explicitly specified.");
			}
			// this is a valid soft evidence
//			return EvidenceType.SOFT_EVIDENCE;
			return null;
		}
		// at this point, can be considered as hard evidence. Check sum to see
		// if this is negative or positive hard evidence
		if (Math.abs(1f - sum) < ERROR_MARGIN) {
			// sum was 1 and was not soft evidence, so it was specifying only 1
			// state explicitly with 100%
			if (index1stState1 < 0) {
				throw new RuntimeException(prob
						+ " was detected to be a hard evidence, but no state settled to 1 was found.");
			}
//			return EvidenceType.HARD_EVIDENCE;
			return index1stState1;
		}
		// at this point, sum was not 1 and this is a hard evidence, so it was
		// either only specifying zeros (if sum < 1) or specifying 1 multiple
		// times (if sum > 1)
		if (hasZeros) {
			// at least one state was set at 0%, so this is a negative hard
			// evidence
			if (index1stState0 < 0) {
				throw new RuntimeException(prob
						+ " was detected to be a negative evidence, but no state settled to 0% was found.");
			}
//			return EvidenceType.NEGATIVE_HARD_EVIDENCE;
			return -index1stState0 - 1;
		}
		// if every specified probability was 1, then it is a negative hard
		// evidence, but we don't know which state to set to 0%
		throw new IllegalArgumentException("The specified list " + prob
				+ ", is likely to be specifying a negative finding, but could not infer from it which state to set to 0%.");
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * A node with uncertain evidence, or none, that is in more than one clique of the model stays in the network even
	 * if {@code isToDeleteNode} is true (#4482). A clique whose nodes are all in another one doesn't count.
	 */
	public void setAsPermanentEvidence(Map<INode, List<Float>> evidences,
			boolean isToDeleteNode) {
		// initial assertion
		if (evidences == null || evidences.isEmpty()) {
			return;
		}

		/*
		 * Fill the findings. Will store elements in evidences which were hard
		 * evidences
		 */
		Map<INode, List<Float>> hardEvidenceEntry = new LinkedHashMap<INode, List<Float>>();

		/*
		 * Will store elements in evidences which were not negative hard
		 * evidences (because negative evidences will set states to 0%, and
		 * shall not be delete node from net)
		 */
		Map<INode, List<Float>> entriesToBeDeleted = new LinkedHashMap<INode, List<Float>>();

		List<TreeVariable> nodesToResetEvidenceAtTheEnd = new ArrayList<TreeVariable>(
				evidences.size()); // TreeVariable#resetEvidence() will be
									// called for nodes in this list will
		boolean hasProbChange = false; // this will become true if at least one
										// node had its probability marked for
										// change.
		for (Entry<INode, List<Float>> entry : evidences.entrySet()) {
			INode node = entry.getKey();
			ProbabilisticNode probNode = (ProbabilisticNode) getNet()
					.getNode(node.getName());

			// ignore nodes which we did not find
			if (probNode == null) {
				throw new IllegalArgumentException("Probabilistic node " + node
						+ " was not found in probabilistic network.");
			}
			// extract state of evidence
			List<Float> prob = evidences.get(node);
			if (prob == null) {
				Debug.println(getClass(),
						"Evidence of node " + node + " was null");
				// ignore this value, but mark it to be deleted posteriorly
				entriesToBeDeleted.put(entry.getKey(), entry.getValue());
				continue;
			}

			// special treatment depending on type of evidence
			boolean isNegativeHardEvidence = true; // this will become false if
													// getEvidenceType(prob) ==
													// HARD_EVIDENCE
			// check if this is a soft evidence or hard evidence
			Integer resolvedState = getResolvedState(prob);
			if (resolvedState == null) {
				// soft evidence
				// this method does not support "permanent" soft evidence. Must
				// use trades instead.
				// check if it is normalized
				float sum = 0f;
				/*
				 * Also, use same loop to convert to an array of float instead
				 * of Float
				 */
				float[] likelihood = new float[prob.size()];

				for (int i = 0; i < prob.size(); i++) {
					Float value = prob.get(i);
					if (isUnspecifiedProb(value)) {
						// unspecified values in soft evidence shall be
						// considered as 0%
						value = 0f;
					}
					sum += value;
					likelihood[i] = value; // use same loop to fill array of
											// float instead of using list of
											// Float
				}
				// check if it was normalized
				if (Math.abs(sum - 1f) > ERROR_MARGIN) {
					throw new IllegalArgumentException(
							"Soft evidence of question " + node
									+ " doesn't look normalized, because its sum was "
									+ sum);
				}

				// at this point, it is normalized.

				// TODO we may need to propagate before adding soft evidence,
				// because soft evidence is sensitive to current state of
				// network.

				probNode.addLikeliHood(likelihood);
				hasProbChange = true; // indicate that at least one node was
										// marked for a change

				// soft evidences are to be deleted, so put in the mapping
				entriesToBeDeleted.put(entry.getKey(), entry.getValue());

				// by default, reset evidences of soft evidences
				nodesToResetEvidenceAtTheEnd.add(probNode);

			} else {
				// hard evidence (negative or positive)
				if (resolvedState >= 0) {
					// positive (i.e. "normal") hard evidence
					isNegativeHardEvidence = false;
					// also mark this entry as positive (actually, non-negative)
					// hard evidence.

					/*
					 * normal hard evidences will be deleted from net
					 */
					entriesToBeDeleted.put(entry.getKey(), entry.getValue());
				} else {
					isNegativeHardEvidence = true;
					resolvedState = -resolvedState - 1;

					// by default, reset evidences of all negative hard evidence
					nodesToResetEvidenceAtTheEnd.add(probNode);
				}

				// the following code is common to both types of evidence,
				// because they have similar treatment, differing only by
				// isNegativeHardEvidence

				// modify unspecified values to 0 or 1 depending on whether
				// caller was specifying negative hard evidences
				// (by indicating which states are 0%) or normal hard evidences
				// (by indicating which states are 100%)
				for (int i = 0; i < prob.size(); i++) {
					if (isUnspecifiedProb(prob.get(i))) {
						// change unspecified values to 1 if there were zeros,
						// and 0 if there were no zeros.
						prob.set(i, isNegativeHardEvidence ? 1f : 0f);
					}
				}

				/*
				 * By turning the flag of findings on and providing the desired
				 * marginal, we can add any type of hard evidence (either those
				 * which sets specified state to 1 or those which sets specified
				 * states to 0). Just set the flag indicating presence of a
				 * finding
				 */
				probNode.addFinding(resolvedState, isNegativeHardEvidence);

				hasProbChange = true; // indicate that at least one node was
										// marked for a change

				// set up the marginal which will set a specified state to 1 or
				// some specified states to 0
				float[] newMarginalToSet = new float[prob.size()];
				for (int i = 0; i < prob.size(); i++) {
					newMarginalToSet[i] = prob.get(i);
				}
				probNode.setMarginalProbabilities(newMarginalToSet);

				// mark this entry as a hard evidence
				hardEvidenceEntry.put(entry.getKey(), entry.getValue());
			}

		}

		// propagate only the probabilities of hard evidences
		if (hasProbChange) {
			try {
				this.propagate();
			} catch (RuntimeException e) {
				// reset evidences from all nodes, so that they are not
				// re-inserted
				for (Node node : getNet().getNodes()) {
					if (node instanceof TreeVariable) {
						((TreeVariable) node).resetEvidence();
					}
				}
				throw e;
			}
		}

		// delete resolved nodes
		if (isToDeleteNode) {
			// taking a node out of several cliques is exact only if it is certain: with uncertain or no evidence it stays
			for (Iterator<INode> iterator = entriesToBeDeleted.keySet().iterator(); iterator.hasNext();) {
				INode given = iterator.next();
				if (!hardEvidenceEntry.containsKey(given) && isInSeveralCliques(getNet().getNode(given.getName()))) {
					iterator.remove();
				}
			}
			// only delete nodes which are not negative hard evidence
			for (INode given : entriesToBeDeleted.keySet()) {
				// the evidence can name the nodes of another network, but what leaves is the node of this one
				INode node = getNet().getNode(given.getName());
				// connect the parents, because they shall be conditionally
				// dependent even after resolution
				if (isToConnectParentsWhenAbsorbingNode()) {
					// iterate over all pairs of parent nodes
					for (int i = 0; i < node.getParentNodes().size() - 1; i++) {
						for (int j = i + 1; j < node.getParentNodes()
								.size(); j++) {
							// extract the pair of nodes
							Node parent1 = (Node) node.getParentNodes().get(i);
							Node parent2 = (Node) node.getParentNodes().get(j);

							// check if there is an arc between these 2 nodes
							if (parent1.getParents().contains(parent2)
									|| parent2.getParents().contains(parent1)) {
								// ignore this combination of nodes, because
								// they are already connected
								continue;
							}

							if (getMSeparationUtility()
									.getRoutes(parent1, parent2, null, null, 1)
									.isEmpty()) {
								// there is no route from node1 to node2, so we
								// can create parent2->parent1 without
								// generating cycle
								Edge edge = new Edge(parent2, parent1);
								// add edge into the network
								try {
									getNet().addEdge(edge);
								} catch (Exception e) {
									throw new RuntimeException(
											"Could not add edge from " + parent2
													+ " to " + parent1
													+ " while absorbing "
													+ node,
											e);
								}
								// normalize table
								new NormalizeTableFunction().applyFunction(
										(ProbabilisticTable) ((ProbabilisticNode) parent1)
												.getProbabilityFunction());
							} else { // supposedly, we can always add edges in
										// one of the directions (i.e. there is
										// no way we add arc in each direction
										// and both result in cycle)
								// there is a route from node1 to node2, so we
								// cannot create parent2->parent1 (it will
								// create a cycle if we do so), so create
								// parent1->parent2
								Edge edge = new Edge(parent1, parent2);
								// add edge into the network
								try {
									getNet().addEdge(edge);
								} catch (Exception e) {
									throw new RuntimeException(
											"Could not add edge from " + parent1
													+ " to " + parent2
													+ " while absorbing "
													+ node,
											e);
								}
								// normalize table
								new NormalizeTableFunction().applyFunction(
										(ProbabilisticTable) ((ProbabilisticNode) parent2)
												.getProbabilityFunction());
							}
						}
					}
				}
				// this will supposedly delete the nodes from cliques as well
				getNet().removeNodeExactly((Node) node);
			}
			/*
			 * Special treatment if the node to remove makes the clique to
			 * become empty. Keep track of which cliques were detected to be
			 * empty
			 */
			List<Clique> emptyCliques = new ArrayList<Clique>();
			for (Clique clique : getNet().getJunctionTree().getCliques()) {
				// TODO update only the important clique
				if (clique.getProbabilityFunction().tableSize() <= 0) {
					clique.getProbabilityFunction()
							// this node has only 1 state
							.addVariable(ONE_STATE_PROBNODE);
					/*
					 * if there is only 1 possible state, it should have 100%
					 * probability4
					 */
					clique.getProbabilityFunction().setValue(0, 1f);
					// don't forget to keep track of empty cliques, so that we
					// can eventually remove them later if necessary
					emptyCliques.add(clique);
				}
			}
			if (isToDeleteEmptyCliques() && !emptyCliques.isEmpty()) {
				IJunctionTree jt = getNet().getJunctionTree();
				// if we are only using probabilities, then we don't need the
				// empty cliques anymore
				jt.removeCliques(emptyCliques);
//				this.deleteEmptyCliques(emptyCliques, getNet().getJunctionTree());
			}
		}
		/*
		 * Copy all clique/separator potentials, whether the nodes were deleted or not (#1224). The next
		 * propagate() starts from these copies; if they are not refreshed after deleting a node, they
		 * still have the shape and the values from before the evidence and give wrong posteriors.
		 */
		for (Clique clique : getNet().getJunctionTree().getCliques()) {
			clique.getProbabilityFunction().copyData();
		}
		for (Separator sep : getNet().getJunctionTree().getSeparators()) {
			sep.getProbabilityFunction().copyData();
		}
		if (getNet().getJunctionTree() instanceof JunctionTree) {
			((JunctionTree) getNet().getJunctionTree()).compiledTablesReplaced();
		}
		// reset() takes the numbers again from these copies, not from the ones the compilation saved (#4482)
		getNet().keepProbabilitiesWithoutFindings();

		// reset evidences from nodes that were handled already
		for (TreeVariable node : nodesToResetEvidenceAtTheEnd) {
			node.resetEvidence();
		}

	}

	/**
	 * Extract the junction tree from network.
	 * 
	 * @return
	 * @see SingleEntityNetwork#getJunctionTree()
	 */
	public IJunctionTree getJunctionTree() {
		return getNet().getJunctionTree();
	}

	/**
	 * @return the junctionTreeBuilder
	 * @see ProbabilisticNetwork#getJunctionTreeBuilder()
	 */
	public IJunctionTreeBuilder getJunctionTreeBuilder() {
		if (getNet() != null) {
			this.junctionTreeBuilder = getNet().getJunctionTreeBuilder();
		}
		return this.junctionTreeBuilder;
	}

	/**
	 * @param junctionTreeBuilder
	 *            the junctionTreeBuilder to set
	 * @see ProbabilisticNetwork#setJunctionTreeBuilder(IJunctionTreeBuilder)
	 */
	public void setJunctionTreeBuilder(
			IJunctionTreeBuilder junctionTreeBuilder) {
		this.junctionTreeBuilder = junctionTreeBuilder;
		if (getNet() != null) {
			getNet().setJunctionTreeBuilder(junctionTreeBuilder);
		}
	}

	/**
	 * Commands to be executed in
	 * {@link #verifyConsistency(ProbabilisticNetwork)}
	 * 
	 * @return the verifyConsistencyCommandList
	 */
	public List<IJunctionTreeCommand> getVerifyConsistencyCommandList() {
		return verifyConsistencyCommandList;
	}

	/**
	 * Commands to be executed in
	 * {@link #verifyConsistency(ProbabilisticNetwork)}
	 * 
	 * @param verifyConsistencyCommandList
	 *            the verifyConsistencyCommandList to set
	 */
	public void setVerifyConsistencyCommandList(
			List<IJunctionTreeCommand> verifyConsistencyCommandList) {
		this.verifyConsistencyCommandList = verifyConsistencyCommandList;
	}

	/**
	 * This method is used in {@link #sortDecisionNodes(Graph)} and
	 * {@link #triangulate(ProbabilisticNetwork)} in order to trace decision
	 * nodes and its order.
	 * 
	 * @return the sortedDecisionNodes
	 */
	public List<INode> getSortedDecisionNodes() {
		return sortedDecisionNodes;
	}

	/**
	 * This method is used in {@link #sortDecisionNodes(Graph)} and
	 * {@link #triangulate(ProbabilisticNetwork)} in order to trace decision
	 * nodes and its order.
	 * 
	 * @param sortedDecisionNodes
	 *            the sortedDecisionNodes to set
	 */
	public void setSortedDecisionNodes(List<INode> orderedDecisionNodes) {
		this.sortedDecisionNodes = orderedDecisionNodes;
	}

	/**
	 * Objects of this interface represents methods that will be executed by
	 * {@link JunctionTreeAlgorithm} in some methods, like
	 * {@link JunctionTreeAlgorithm#verifyConsistency(ProbabilisticNetwork)}
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	public interface IJunctionTreeCommand {
		/**
		 * Main method of command design pattern
		 * 
		 * @param algorithm
		 * @param graph
		 */
		public void doAction(IInferenceAlgorithm algorithm, Graph graph);

		/**
		 * If possible, this method will revert the
		 * {@link #doAction(IJunctionTree, IInferenceAlgorithm, Graph)}
		 * 
		 * @param algorithm
		 * @param graph
		 * @throws UndoableJTCommandException
		 *             when
		 *             {@link #doAction(IJunctionTree, IInferenceAlgorithm, Graph)}
		 *             is not undoable
		 */
		public void undoAction(IInferenceAlgorithm algorithm, Graph graph)
				throws UndoableJTCommandException;
	}

	/**
	 * This exception is thrown by
	 * {@link IJunctionTreeCommand#undoAction(IJunctionTree, IInferenceAlgorithm, Graph)}
	 * if command is not undoable
	 */
	public class UndoableJTCommandException extends Exception {
		/** @see Exception#Exception() */
		public UndoableJTCommandException() {
			super();
		}

		/** @see Exception#Exception(String, Throwable) */
		public UndoableJTCommandException(String message, Throwable cause) {
			super(message, cause);
		}

		/** @see Exception#Exception(String) */
		public UndoableJTCommandException(String message) {
			super(message);
		}

		/** @see Exception#Exception(Throwable) */
		public UndoableJTCommandException(Throwable cause) {
			super(cause);
		}
	}

//	/**
//	 * This is the edges of a moralized bayesian network
//	 * @see JunctionTreeAlgorithm#moralize(ProbabilisticNetwork)
//	 * @return the markovArc
//	 */
//	public List<Edge> getMarkovArc() {
//		return markovArc;
//	}
//
//	/**
//	 * This is the edges of a moralized bayesian network
//	 * @see JunctionTreeAlgorithm#moralize(ProbabilisticNetwork)
//	 * @param markovArc the markovArc to set
//	 */
//	public void setMarkovArc(List<Edge> markovArc) {
//		this.markovArc = markovArc;
//	}

//	/**
//	 * @return the markovArcCpy
//	 */
//	public List<Edge> getMarkovArcCpy() {
//		return markovArcCpy;
//	}
//
//	/**
//	 * @param markovArcCpy the markovArcCpy to set
//	 */
//	public void setMarkovArcCpy(List<Edge> markovArcCpy) {
//		this.markovArcCpy = markovArcCpy;
//	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#
	 * addInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.
	 * IInferenceAlgorithmListener)
	 */
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		this.getInferenceAlgorithmListeners().add(listener);
	}

	/**
	 * @return the inferenceAlgorithmListeners
	 */
	public List<IInferenceAlgorithmListener> getInferenceAlgorithmListeners() {
		return inferenceAlgorithmListeners;
	}

	/**
	 * @param inferenceAlgorithmListeners
	 *            the inferenceAlgorithmListeners to set
	 */
	public void setInferenceAlgorithmListeners(
			List<IInferenceAlgorithmListener> inferenceAlgorithmListeners) {
		this.inferenceAlgorithmListeners = inferenceAlgorithmListeners;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.util.extension.bn.inference.IInferenceAlgorithm#
	 * removeInferencceAlgorithmListener(unbbayes.util.extension.bn.inference.
	 * IInferenceAlgorithmListener)
	 */
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		if (listener == null) {
			if (this.getInferenceAlgorithmListeners() == null) {
				this.setInferenceAlgorithmListeners(
						new ArrayList<IInferenceAlgorithmListener>());
			} else {
				this.getInferenceAlgorithmListeners().clear();
			}
		} else if (this.getInferenceAlgorithmListeners() != null) {
			this.getInferenceAlgorithmListeners().remove(listener);
		}
	}

	/**
	 * This is going to be a prefix for names of virtual nodes created by
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}
	 * 
	 * @return the virtualNodePrefix
	 */
	public String getVirtualNodePrefix() {
		return virtualNodePrefix;
	}

	/**
	 * This is going to be a prefix for names of virtual nodes created by
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}
	 * 
	 * @param virtualNodePrefix
	 *            the virtualNodePrefix to set
	 */
	public void setVirtualNodePrefix(String virtualNodePrefix) {
		this.virtualNodePrefix = virtualNodePrefix;
	}

	/**
	 * This is a map whose the keys are storing all virtual nodes created in
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}, and the
	 * values are storing all cliques and separators created in
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}. This map is
	 * used in {@link #clearVirtualNodes()} in order to revert all changes
	 * related to virtual nodes.
	 * <p>
	 * It belongs to the network, as the nodes do: another algorithm object on the same network has the same map (#3967).
	 * 
	 * @return the virtualNodesToCliquesAndSeparatorsMap
	 */
	public Map<INode, Collection<IRandomVariable>> getVirtualNodesToCliquesAndSeparatorsMap() {
		ProbabilisticNetwork network = getNet();
		return network != null ? network.getVirtualNodes() : virtualNodesToCliquesAndSeparatorsMap;
	}

	/**
	 * This is a map whose the keys are storing all virtual nodes created in
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}, and the
	 * values are storing all cliques and separators created in
	 * {@link #addVirtualNode(SingleEntityNetwork, Node, float[])}. This map is
	 * used in {@link #clearVirtualNodes()} in order to revert all changes
	 * related to virtual nodes.
	 * 
	 * @param virtualNodesToCliquesAndSeparatorsMap
	 *            the virtualNodesToCliquesAndSeparatorsMap to set
	 */
	public void setVirtualNodesToCliquesAndSeparatorsMap(
			Map<INode, Collection<IRandomVariable>> virtualNodes) {
		ProbabilisticNetwork network = getNet();
		if (network != null) {
			network.setVirtualNodes(virtualNodes);
		} else {
			this.virtualNodesToCliquesAndSeparatorsMap = virtualNodes;
		}
	}

	/**
	 * @return Given that
	 *         {@link #addVirtualNode(SingleEntityNetwork, List, float[])} will
	 *         create a virtual node close to the node which we are adding the
	 *         soft/likelihood evidence, this method returns the maximum
	 *         distance from such node (which we add the evidence) to the
	 *         virtual node.
	 * @see #addVirtualNode(SingleEntityNetwork, List, float[])
	 */
	public float getVirtualNodePositionRandomness() {
		return virtualNodePositionRandomness;
	}

	/**
	 * 
	 * Given that {@link #addVirtualNode(SingleEntityNetwork, List, float[])}
	 * will create a virtual node close to the node which we are adding the
	 * soft/likelihood evidence, this method returns the maximum distance from
	 * such node (which we add the evidence) to the virtual node.
	 * 
	 * @see #addVirtualNode(SingleEntityNetwork, List, float[])
	 * @param virtualNodePositionRandomness
	 *            the virtualNodePositionRandomness to set
	 */
	public void setVirtualNodePositionRandomness(
			float virtualNodePositionRandomness) {
		this.virtualNodePositionRandomness = virtualNodePositionRandomness;
	}

	/**
	 * This object is used in {@link #addVirtualNode(List)} in order to extract
	 * the likelihood ratio from a list of nodes. Change this object if you want
	 * it to extract likelihood ratio in a different manner, or you want the
	 * likelihood ratio to be transformed before it is used in
	 * {@link #addVirtualNode(List)}.
	 * 
	 * @param likelihoodExtractor
	 *            the likelihoodExtractor to set
	 */
	public void setLikelihoodExtractor(
			ILikelihoodExtractor likelihoodExtractor) {
		this.likelihoodExtractor = likelihoodExtractor;
	}

	/**
	 * This object is used in {@link #addVirtualNode(List)} in order to extract
	 * the likelihood ratio from a list of nodes. Change this object if you want
	 * it to extract likelihood ratio in a different manner, or you want the
	 * likelihood ratio to be transformed before it is used in
	 * {@link #addVirtualNode(List)}.
	 * 
	 * @return the likelihoodExtractor
	 */
	public ILikelihoodExtractor getLikelihoodExtractor() {
		return likelihoodExtractor;
	}

	/** @return true with {@link JeffreyRuleLikelihoodExtractor}, the option for soft evidence (#4289) */
	@Override
	public boolean takesNewProbabilities() {
		return getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor;
	}

	/**
	 * @return if true, this indicates that this junction tree algorithm
	 *         performs normalization on clique tables in order to maintain
	 *         consistency. If false, this junction tree algorithm does not
	 *         perform normalization (e.g. it may be a junction tree algorithm
	 *         for explanation, instead of probability propagation). By default,
	 *         a junction tree algorithm return true here, because it is a
	 *         probability propagation algorithm.
	 */
	public boolean isAlgorithmWithNormalization() {
		return true;
	}

	/**
	 * @return for an algorithm for explanation, which is one without {@link #isAlgorithmWithNormalization()}: whether it marks
	 *         the least probable combination of states, and not the most probable one
	 */
	public boolean isLeastProbableExplanation() {
		return false;
	}

	/**
	 * This method clones a probabilistic network .
	 * 
	 * @param originalProbabilisticNetwork
	 *            : network to clone
	 * @return the clone of the originalProbabilisticNetwork
	 */
	public ProbabilisticNetwork cloneProbabilisticNetwork(
			ProbabilisticNetwork originalProbabilisticNetwork) {
		return new ProbabilisticNetworkClone(originalProbabilisticNetwork);
	}

	/**
	 * If true, {@link #getJointProbability(Map)} will attempt to check whether
	 * there is a clique containing all nodes simultaneously, and then it will
	 * attempt to calculate joint probability without doing propagation.
	 * 
	 * @param isToCalculateJointProbabilityLocally
	 *            the isToCalculateJointProbabilityLocally to set
	 */
	public void setToCalculateJointProbabilityLocally(
			boolean isToCalculateJointProbabilityLocally) {
		this.isToCalculateJointProbabilityLocally = isToCalculateJointProbabilityLocally;
	}

	/**
	 * If true, {@link #getJointProbability(Map)} will attempt to check whether
	 * there is a clique containing all nodes simultaneously, and then it will
	 * attempt to calculate joint probability without doing propagation.
	 * 
	 * @return the isToCalculateJointProbabilityLocally
	 */
	public boolean isToCalculateJointProbabilityLocally() {
		return isToCalculateJointProbabilityLocally;
	}

	/**
	 * If true, {@link #getJointProbability(Map)} will rely on
	 * {@link JunctionTree#getN()} to obtain joint probability. This is
	 * supposedly faster than calculating the joint normally. If you are using
	 * an unreliable implementation of {@link JunctionTree}, set this attribute
	 * to false.
	 * 
	 * @param isToUseEstimatedTotalProbability
	 *            the isToUseEstimatedTotalProbability to set
	 */
	public void setToUseEstimatedTotalProbability(
			boolean isToUseEstimatedTotalProbability) {
		this.isToUseEstimatedTotalProbability = isToUseEstimatedTotalProbability;
	}

	/**
	 * If true, {@link #getJointProbability(Map)} will rely on
	 * {@link JunctionTree#getN()} to obtain joint probability. This is
	 * supposedly faster than calculating the joint normally. If you are using
	 * an unreliable implementation of {@link JunctionTree}, set this attribute
	 * to false.
	 * 
	 * @return the isToUseEstimatedTotalProbability
	 */
	public boolean isToUseEstimatedTotalProbability() {
		return isToUseEstimatedTotalProbability;
	}

	/**
	 * This class represents a clone of a {@link ProbabilisticNetwork}, only in
	 * the context of the {@link JunctionTreeAlgorithm} context (i.e. it only
	 * clones attributes necessary for the correct functionality of
	 * {@link JunctionTreeAlgorithm}).
	 * 
	 * @author Shou Matsumoto
	 */
	public class ProbabilisticNetworkClone extends ProbabilisticNetwork {
		private static final long serialVersionUID = 2863527797831091610L;

		private final ProbabilisticNetwork originalNet;

		/**
		 * Instantiates a clone of a {@link ProbabilisticNetwork}
		 * 
		 * @param originalNet
		 *            : net to be cloned
		 */
		public ProbabilisticNetworkClone(ProbabilisticNetwork originalNet) {
			super(originalNet.getName());
			this.originalNet = originalNet;
			setCreateLog(originalNet.isCreateLog());
			setWriteLogToDisk(originalNet.isWriteLogToDisk());
			LearnedFromFile.setText(this, LearnedFromFile.textOf(originalNet)); // its numbers still come from the file (#3408)

			// copy nodes
			for (Node node : originalNet.getNodes()) {
				if (!(node instanceof ProbabilisticNode)) {
					// ignore unknown nodes
					Debug.println(getClass(), node
							+ " is not a ProbabilisticNode and will not be copied.");
					continue;
				}
				// ProbabilisticNode has a clone() method, but it keeps parents
				// and children pointing to old nodes (which may cause future
				// problems)
				ProbabilisticNode newNode = ((ProbabilisticNode) node)
						.basicClone(); // so, use basicClone, which does not
										// clone references
				if (newNode.getProbabilityFunction().getVariablesSize() <= 0) {
					newNode.getProbabilityFunction().addVariable(newNode);
				}
				this.addNode(newNode);
			}

			// copy edges, but accordingly to CPT
			for (Node node : originalNet.getNodes()) {
				if (!(node instanceof ProbabilisticNode)) {
					// ignore unknown nodes
					Debug.println(getClass(), node
							+ " is not a ProbabilisticNode and will not be copied.");
					continue;
				}
				ProbabilisticNode oldNode = (ProbabilisticNode) node;
				ProbabilisticNode newNode = ((ProbabilisticNode) this
						.getNode(oldNode.getName()));
				// variable at index 0 was supposedly handled already (it's the
				// node itself, so we don't have to handle it again), so handle
				// other nodes (which are parents)
				for (int i = 1, varSize = oldNode.getProbabilityFunction()
						.getVariablesSize(); i < varSize; i++) {
					Node newParent = this
							.getNode(oldNode.getProbabilityFunction()
									.getVariableAt(i).getName());
					Edge newEdge = new Edge(newParent, newNode);
					try {
						this.addEdge(newEdge);
					} catch (InvalidParentException e) {
						throw new RuntimeException("Could not clone edge from "
								+ oldNode.getProbabilityFunction()
										.getVariableAt(i)
								+ " to " + oldNode + " of network "
								+ originalNet, e);
					}
				}

			}

			// copy cpt
			for (Node node : originalNet.getNodes()) {
				if (node instanceof ProbabilisticNode) {
					PotentialTable oldCPT = ((ProbabilisticNode) node)
							.getProbabilityFunction();
					PotentialTable newCPT = ((ProbabilisticNode) this
							.getNode(node.getName())).getProbabilityFunction();
					// CAUTION: the following code will throw an
					// ArrayIndexOutouBoundException when oldCPT and newCPT have
					// different sizes.
					newCPT.setValues(oldCPT.getValues()); // they supposedly
															// have same size.
				}
			}

			// also clone the builder of Junction tree, so that the junction
			// trees generated from the clone are also instances of the same
			// class (useful when JT is customized for some purpose)
			this.setJunctionTreeBuilder(originalNet.getJunctionTreeBuilder());

			// instantiate junction tree and copy content
			if (originalNet.getJunctionTree() != null) {
				try {
					// use the builder, so that we instantiate JT from same
					// class when we copy its content.
					this.setJunctionTree(
							getJunctionTreeBuilder().buildJunctionTree(this));
					keepRemovedParentOf(originalNet);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}

			/*
			 * This is a mapping between original cliques/separator to copied
			 * clique/separator (cliques are needed posteriorly in order to copy
			 * separators, and seps are needed in order to copy relation from
			 * node to clique/separators). It cannot be a tree map, because
			 * cliques are not comparable.
			 */
			Map<IRandomVariable, IRandomVariable> oldCliqueToNewCliqueMap = new LinkedHashMap<>();

			// copy cliques if there are cliques to copy
			if (originalNet.getJunctionTree() != null
					&& originalNet.getJunctionTree().getCliques() != null) {
				for (Clique origClique : originalNet.getJunctionTree()
						.getCliques()) {
					Clique newClique = origClique.clone(this);

					// NOTE: this is ignoring utility table and nodes

					this.getJunctionTree().getCliques().add(newClique);
					oldCliqueToNewCliqueMap.put(origClique, newClique);
				}
			}

			// copy separators if there are separators to copy
			if (originalNet.getJunctionTree() != null
					&& originalNet.getJunctionTree().getSeparators() != null) {
				for (Separator origSeparator : originalNet.getJunctionTree()
						.getSeparators()) {
					boolean hasInvalidNode = false; // this will be true if a
													// clique contains a node
													// not in Network.

					// extract the cliques related to the two cliques that the
					// origSeparator connects
					Clique newClique1 = (Clique) oldCliqueToNewCliqueMap
							.get(origSeparator.getClique1());
					Clique newClique2 = (Clique) oldCliqueToNewCliqueMap
							.get(origSeparator.getClique2());
					if (newClique1 == null || newClique2 == null) {
						try {
							Debug.println(getClass(),
									"Could not clone separator between "
											+ origSeparator.getClique1()
											+ " and "
											+ origSeparator.getClique2());
						} catch (Throwable t) {
							t.printStackTrace();
						}
						continue;
					}

					Separator newSeparator = new Separator(newClique1,
							newClique2);
					newSeparator.setInternalIdentificator(
							origSeparator.getInternalIdentificator());

					// fill the separator's node list
					for (Node origNode : origSeparator.getNodes()) {
						Node newNode = this.getNode(origNode.getName());
						if (newNode == null) {
							hasInvalidNode = true;
							break;
						}
						newSeparator.getNodes().add(newNode);
					}
					if (hasInvalidNode) {
						// the original clique has a node not present in the net
						continue;
					}

					// copy separator potential
					PotentialTable origPotential = origSeparator
							.getProbabilityFunction();
					PotentialTable newPotential = newSeparator
							.getProbabilityFunction();
					for (int j = 0; j < origPotential.getVariablesSize(); j++) {
						Node newNode = this.getNode(
								origPotential.getVariableAt(j).getName());
						if (newNode == null) {
							hasInvalidNode = true;
							break;
						}
						newPotential.addVariable(newNode);
					}
					if (hasInvalidNode) {
						// the original clique has a node not present in the net
						continue;
					}

					// Copy potential.
					// They supposedly have the same size.
					newPotential.setValues(origPotential.getValues());

					// NOTE: this is ignoring utility table and nodes
					this.getJunctionTree().addSeparator(newSeparator);
					oldCliqueToNewCliqueMap.put(origSeparator, newSeparator);
				}
			}

			// copy relationship between cliques/separator and nodes
			for (Node origNode : originalNet.getNodes()) {
				ProbabilisticNode newNode = (ProbabilisticNode) this
						.getNode(origNode.getName());
				if (newNode == null) {
					try {
						Debug.println(getClass(),
								"Could not find node copied from " + origNode);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					continue;
				}
				newNode.setAssociatedClique(oldCliqueToNewCliqueMap
						.get(((TreeVariable) origNode).getAssociatedClique()));

				// force marginal to have some value
				newNode.initMarginalList();
				if (origNode instanceof TreeVariable) {
					// fill with original marginal
					try {
						// this is faster, but deprecated
						newNode.setMarginalProbabilities(
								((TreeVariable) origNode).marginalList);
					} catch (Throwable e) {
						// fill one-by-one (slower, but higher compatibility)
						int statesSize = newNode.getStatesSize();
						for (int i = 0; i < statesSize; i++) {
							newNode.setMarginalAt(i, newNode.getMarginalAt(i));
						}
					}
				}
			}
		}

		/**
		 * @return the network which was used as the basis for this cloned
		 *         network
		 */
		public ProbabilisticNetwork getOriginalNet() {
			return originalNet;
		}

		/*
		 * (non-Javadoc)
		 * 
		 * @see java.lang.Object#equals(java.lang.Object)
		 */
		public boolean equals(Object obj) {
			if (super.equals(obj)) {
				return true;
			}
			if (this.getOriginalNet().equals(obj)) {
				return true;
			}
			if (obj instanceof ProbabilisticNetworkClone) {
				ProbabilisticNetworkClone probabilisticNetworkClone = (ProbabilisticNetworkClone) obj;
				return this.getOriginalNet()
						.equals(probabilisticNetworkClone.getOriginalNet());
			}
			return false;
		}
	}

	/**
	 * This method updates the CPTs of each nodes based on what the clique
	 * potentials tells about conditional probabilities of nodes given parents.
	 * This is useful to permanently store cliques which have absorbed
	 * virtual/soft evidences.
	 * 
	 * @return the updated network.
	 */
	public ProbabilisticNetwork updateCPTBasedOnCliques() {
		InCliqueConditionalProbabilityExtractor cptExtractor = (InCliqueConditionalProbabilityExtractor) InCliqueConditionalProbabilityExtractor
				.newInstance();
		/*
		 * Force the extractor to join cliques when there is no clique
		 * containing all questions simultaneously.
		 */
		cptExtractor.setToJoinCliquesWhenNoCliqueFound(true);

		// responsible for normalizing the CPT
		NormalizeTableFunction normalizer = new NormalizeTableFunction();

		for (Node node : getNet().getNodes()) {
			if (node instanceof ProbabilisticNode) {

				PotentialTable oldCPT = ((ProbabilisticNode) node)
						.getProbabilityFunction();
				// needs to keep same ordering of variables in newCPT, so I'm
				// passing a sublist of oldCPT.variableList (sublist, because
				// the 1st variable in it is the node itself)
				PotentialTable newCPT = (PotentialTable) cptExtractor
						.buildCondicionalProbability(node,
								(List) oldCPT.variableList.subList(1,
										oldCPT.variableList.size()),
								getNet(),
								// null because the algorithm forces
								// the return to be
								// conditional probabilities
								null);

				// iterate over columns of the table, not over each cell
				for (int indexOf1stCellOfColumn = 0; indexOf1stCellOfColumn < oldCPT
						.tableSize(); indexOf1stCellOfColumn += oldCPT
								.getVariableAt(0).getStatesSize()) {

					// check if parent has hard evidence (in such case, this
					// column will have only 0% prob)
					boolean isImpossibleState = true;
					// iterate over cells in the current column
					for (int stateIndex = 0; stateIndex < oldCPT
							.getVariableAt(0).getStatesSize(); stateIndex++) {
						if (newCPT.getValue(indexOf1stCellOfColumn
								+ stateIndex) > ERROR_MARGIN) {
							isImpossibleState = false;
							break;
						}
					}

					/*
					 * If it is impossible state, then fill with uniform
					 * distribution. If it is a possible state, then update with
					 * new distribution. This is how many cells to fill in this
					 * iteration
					 */
					int statesSize = oldCPT.getVariableAt(0).getStatesSize();

					if (isImpossibleState) {
						// this is an invalid column in cpt (because parents are
						// impossible), so fill with uniform.
						float value = 1f / statesSize;
						for (int stateIndex = 0; stateIndex < statesSize; stateIndex++) {
							oldCPT.setValue(indexOf1stCellOfColumn + stateIndex,
									value);
						}
					} else {
						// fill with new CPT
						for (int stateIndex = 0; stateIndex < statesSize; stateIndex++) {
							oldCPT.setValue(indexOf1stCellOfColumn + stateIndex,
									newCPT.getValue(indexOf1stCellOfColumn
											+ stateIndex));
						}
					}
				}
				// force table to be normalized
				normalizer.applyFunction((ProbabilisticTable) oldCPT);
			}

		}
		return this.getNet();
	}

	/**
	 * Obtains the mutual information between two nodes. In probability theory
	 * and information theory, the mutual information (MI) or (formerly)
	 * transinformation of two random variables is a measure of the variables'
	 * mutual dependence. The mutual information for nodes X and Y is the
	 * expected value of log(P(X,Y) / P(X)P(Y)). In other words, it is the SUM [
	 * P(X,Y) * log(P(X,Y) / P(X)P(Y)) ] for all states of X and Y. It uses
	 * natural logarithm.
	 * 
	 * @param node1
	 *            : one of the {@link ProbabilisticNode} to estimate mutual
	 *            informatioan. It is assumed that
	 *            {@link ProbabilisticNode#getMarginalAt(int)} is correctly
	 *            initialized with its marginal probability.
	 * @param node2
	 *            : the other {@link ProbabilisticNode} to estimate mutual
	 *            information. It is assumed that
	 *            {@link ProbabilisticNode#getMarginalAt(int)} is correctly
	 *            initialized with its marginal probability.
	 * @return : the mutual information. In other words, the expected log(P(X,Y)
	 *         / P(X)P(Y)).
	 * @see #getJointProbability(Map)
	 * @see ProbabilisticNode#getMarginalAt(int)
	 * @see JunctionTree#getPath(Clique, Clique)
	 */
	@Override
	public double getMutualInformation(INode node1, INode node2) {
		// basic assertion
		if (node1 == null || node2 == null) {
			return Double.NaN; // there is no way to calculate mutual
								// information of null
		}

		// the mutual information of same node is its entropy
		if (SameName.same(node1, node2)) {
			return this.getEntropy(node1);
		}

		ProbabilisticNode probNode1 = (ProbabilisticNode) node1;
		ProbabilisticNode probNode2 = (ProbabilisticNode) node2;

		// try PotentialTable#getMutualInformation if two nodes are in same
		// clique
		if (isToUsePotentialTableEntropy()) {
			try {
				// extract a clique containing both nodes
				Collection<INode> nodes = new ArrayList<INode>(2);
				nodes.add(probNode1);
				nodes.add(probNode2);
				List<Clique> commonCliques = getJunctionTree()
						.getCliquesContainingAllNodes(nodes, 1);
				if (commonCliques != null) {
					// if there are common cliques, extract table of any of them
					Clique commonClique = null;
					// just use the 1st non-null clique
					for (Clique clique : commonCliques) {
						commonClique = clique;
						if (commonClique != null) {
							break;
						}
					}
					// make sure we found a common clique
					if (commonClique != null
							&& commonClique.getProbabilityFunction() != null
							&& (commonClique
									.getProbabilityFunction() instanceof PotentialTable)) {
						// extracting the clique table
						PotentialTable table = (PotentialTable) commonClique
								.getProbabilityFunction();
						int indexVar1 = table.indexOfVariable(probNode1);
						int indexVar2 = table.indexOfVariable(probNode2);
						// double checking that both nodes are present
						if (indexVar1 >= 0 && indexVar2 >= 0) {
							// will run this method if both nodes are in same
							// clique
							return table.getMutualInformation(indexVar1,
									indexVar2);
						}
					}
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"PotentialTable#getMutualInformation failed. Retrying with own implementation...",
						e);
			}
		}

		// Couldn't use PotentialTable#getMutualInformation. Run own
		// implementation

		// prepare the value to return
		double ret = 0; // this will be a sum, so initialize with 0.

		// prepare a map which will be used as an argument to the method to
		// calclulate the joint probability
		Map<ProbabilisticNode, Integer> nodesAndStatesForJointProb = new LinkedHashMap<ProbabilisticNode, Integer>();

		// keep track of how many states the nodes have
		int numStatesNode1 = probNode1.getStatesSize();
		int numStatesNode2 = probNode2.getStatesSize();

		// iterate on all state space
		for (int stateNode1 = 0; stateNode1 < numStatesNode1; stateNode1++) {

			// this map is going to be used to calculate joint prob
			nodesAndStatesForJointProb.put(probNode1, stateNode1);

			for (int stateNode2 = 0; stateNode2 < numStatesNode2; stateNode2++) {

				// this map is going to be used to calculate joint probability
				nodesAndStatesForJointProb.put(probNode2, stateNode2);

				// extract the joint probability of current combination of
				// states
				float joint = getJointProbability(nodesAndStatesForJointProb);
				// TODO optimize for sequential access of joint probabilities

				// ret will be the expected (across joint probabilities) of
				// log2(joint/productOfMarginals).
				// which is equal to sum of joint*
				// log2((joint/marginal1)/marginal2)) = log2(joint/marginal1)
				// -log2(marginal2) =
				// log2(joint)-log2(marginal1)-log2(marginal2)
//				ret += joint * (
//					// dividing by log(2) is equivalent of calculating log with base 2
//					(Math.log(joint) / Math.log(2)) 								
//					- (Math.log(node1.getMarginalAt(stateNode1)) / Math.log(2) ) 
//					- (Math.log(node2.getMarginalAt(stateNode2)) / Math.log(2) )
//				);
				double factorCurrentState = joint * (Math.log(joint)
						- Math.log(probNode1.getMarginalAt(stateNode1))
						- Math.log(probNode2.getMarginalAt(stateNode2)));
				if (!Double.isNaN(factorCurrentState)) {
					// ignore zero probabilities which will cause log to be NaN
					ret += factorCurrentState;
				}
			}
		}

		return Math.abs(ret);
	}

	/**
	 * This method calculates the entropy of a node, which is
	 * -SUM[P(x)*log(P(x))] for each state x of the variable.
	 * 
	 * @param node
	 *            : {@link ProbabilisticNode} to calculate entropy. It is
	 *            assumed that {@link ProbabilisticNode#getMarginalAt(int)} has
	 *            its correct marginal probability.
	 * @return the entropy of the node
	 */
	public double getEntropy(INode node) {
		if (node == null) {
			return Float.NaN;
		}

		ProbabilisticNode probNode = (ProbabilisticNode) node;

		// try PotentialTable#getEntropy first
		if (isToUsePotentialTableEntropy()) {
			try {
				IRandomVariable cliqueOrSep = probNode.getAssociatedClique();
				// check if PotentialTable is present
				if (cliqueOrSep != null
						&& cliqueOrSep.getProbabilityFunction() != null
						&& cliqueOrSep
								.getProbabilityFunction() instanceof PotentialTable) {
					// extract the PotentialTable
					PotentialTable table = ((PotentialTable) cliqueOrSep
							.getProbabilityFunction());
					// just double-checking that this table contains the node
					int varIndex = table.getVariableIndex(probNode);
					if (varIndex >= 0) {
						// return the PotentialTable#getEntropy instead
						return table.getEntropy(varIndex);
					}
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"PotentialTable#getEntropy failed. Retrying with own implementation...",
						e);
			}
		}

		// could not use PotentialTable#getEntropy. Run own implementation.

		// this will be the variable to be returned
		double sum = 0f;

		// calculate the SUM[P(x)*log(P(x))] for each state
		int numStates = probNode.getStatesSize();
		for (int state = 0; state < numStates; state++) {
			float marginal = probNode.getMarginalAt(state); // extract the
															// marginal
			// probability of
			// current state
			if (marginal > 0f) { // ignore impossible states
				sum += marginal * Math.log(marginal); // P(x)*log(P(x))
			}
		}

		// entropy is -SUM[P(x)*log(P(x))]
		return -sum;
	}

	/**
	 * If this is true, then {@link #setAsPermanentEvidence(Map, boolean)} will
	 * attempt to connect parent of resolved nodes when it is configured to
	 * remove/absorb resolved nodes.
	 * 
	 * @return the isToConnectParentsWhenAbsorbingNode
	 */
	public boolean isToConnectParentsWhenAbsorbingNode() {
		return isToConnectParentsWhenAbsorbingNode;
	}

	/**
	 * If this is true, then {@link #setAsPermanentEvidence(Map, boolean)} will
	 * attempt to connect parent of resolved nodes when it is configured to
	 * remove/absorb resolved nodes.
	 * 
	 * @param isToConnectParentsWhenAbsorbingNode
	 *            the isToConnectParentsWhenAbsorbingNode to set
	 */
	public void setToConnectParentsWhenAbsorbingNode(
			boolean isToConnectParentsWhenAbsorbingNode) {
		this.isToConnectParentsWhenAbsorbingNode = isToConnectParentsWhenAbsorbingNode;
	}

	/**
	 * This is used in
	 * {@link #removeInferencceAlgorithmListener(IInferenceAlgorithmListener)}
	 * while connecting parents of absorbed nodes, in order to check which
	 * direction of arcs will not cause cycles.
	 * 
	 * @return the mseparationUtility
	 */
	public MSeparationUtility getMSeparationUtility() {
		return mseparationUtility;
	}

	/**
	 * This is used in
	 * {@link #removeInferencceAlgorithmListener(IInferenceAlgorithmListener)}
	 * while connecting parents of absorbed nodes, in order to check which
	 * direction of arcs will not cause cycles.
	 * 
	 * @param mseparationUtility
	 *            the mseparationUtility to set
	 */
	public void setMSeparationUtility(MSeparationUtility mseparationUtility) {
		this.mseparationUtility = mseparationUtility;
	}

	/**
	 * @return the isToDeleteEmptyCliques : if true,
	 *         {@link #setAsPermanentEvidence(INode, List, boolean)} will also
	 *         delete cliques that became empty due to nodes being permanently
	 *         removed (i.e. absorbed after setting hard evidences). If false,
	 *         empty separators will be kept.
	 */
	public boolean isToDeleteEmptyCliques() {
		return isToDeleteEmptyCliques;
	}

	/**
	 * @param isToDeleteEmptyCliques
	 *            : if true,
	 *            {@link #setAsPermanentEvidence(INode, List, boolean)} will
	 *            also delete cliques that became empty due to nodes being
	 *            permanently removed (i.e. absorbed after setting hard
	 *            evidences). If false, empty separators will be kept.
	 */
	public void setToDeleteEmptyCliques(boolean isToDeleteEmptyCliques) {
		this.isToDeleteEmptyCliques = isToDeleteEmptyCliques;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.prs.id.IInfluenceDiagramInferenceAlgorithm#
	 * isDecisionTotalOrderRequired()
	 */
	public boolean isDecisionTotalOrderRequired() {
		return this.isDecisionTotalOrderRequired;
	}

	/**
	 * @param isDecisionTotalOrderRequired
	 *            the isDecisionTotalOrderRequired to set
	 *            : if true, {@link #run()} refuses decisions whose order can matter and
	 *            isn't given by arcs (see {@link DecisionOrder}). If false, nothing is checked.
	 * @see #isDecisionTotalOrderRequired()
	 * @see #sortDecisionNodes(Graph)
	 */
	public void setDecisionTotalOrderRequired(
			boolean isDecisionTotalOrderRequired) {
		this.isDecisionTotalOrderRequired = isDecisionTotalOrderRequired;
	}

	@Override
	public boolean supports(Graph g) {
		// make sure this is a BN or ID
		if (!(g instanceof ProbabilisticNetwork)) {
			return false;
		}

		// BN or ID can only contain these types of nodes
		for (Node node : g.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				if (node.getStatesSize() <= 0) {
					// no support for empty prob node
					return false;
				}
				PotentialTable cpt = ((ProbabilisticNode) node)
						.getProbabilityFunction();
				if (cpt == null || cpt.tableSize() <= 0) {
					// cannot support invalid cpts
					return false;
				}
			} else if (node instanceof DecisionNode) {
				if (node.getStatesSize() <= 0) {
					// no support for empty prob node
					return false;
				}
			} else if (node instanceof UtilityNode) {
				PotentialTable utilTable = ((UtilityNode) node)
						.getProbabilityFunction();
				if (utilTable == null || utilTable.tableSize() <= 0) {
					// cannot support invalid utility tables
					return false;
				}
			} else if (node instanceof IPluginNode) {
				// check wrapped node
				Node wrapped = ((IPluginNode) node).getNode();
				if (!((wrapped instanceof ProbabilisticNode)
						|| (wrapped instanceof DecisionNode)
						|| (wrapped instanceof UtilityNode))) {
					// cannot handle
					return false;
				}
			} else {
				// unknown node
				Debug.println(getClass(), "Unknown node type found: " + node
						+ "; " + node.getClass());
				return false;
			}
		}

		return true;
	}

	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return this;
	}

	/**
	 * @return if false,
	 *         {@link #getMutualInformation(ProbabilisticNode, ProbabilisticNode)}
	 *         and {@link #getEntropy(ProbabilisticNode)} will never use
	 *         {@link PotentialTable#getMutualInformation(int, int)} and
	 *         {@link PotentialTable#getEntropy(int)} respectively.
	 */
	public boolean isToUsePotentialTableEntropy() {
		return isToUsePotentialTableEntropy;
	}

	/**
	 * @param isToUsePotentialTableEntropy
	 *            : if false,
	 *            {@link #getMutualInformation(ProbabilisticNode, ProbabilisticNode)}
	 *            and {@link #getEntropy(ProbabilisticNode)} will never use
	 *            {@link PotentialTable#getMutualInformation(int, int)} and
	 *            {@link PotentialTable#getEntropy(int)} respectively.
	 */
	public void setToUsePotentialTableEntropy(
			boolean isToUsePotentialTableEntropy) {
		this.isToUsePotentialTableEntropy = isToUsePotentialTableEntropy;
	}

	/**
	 * Just returns a network instance representing a junction tree. The
	 * returned instance is just illustrative, so modifications to it may not
	 * modify original junction tree at {@link #getJunctionTree()}.
	 * 
	 * @see #run()
	 */
	@Override
	public Graph getTranslatedFormat() {

		// the junction tree to convert
		IJunctionTree junctionTree = getJunctionTree();

		// the network to return
		ProbabilisticNetwork ret = new ProbabilisticNetwork(
				"JunctionTree_" + getNetwork());

		if (junctionTree == null) {
			return ret;
		}
		LearnedFromFile.setText(ret, LearnedFromFile.textOf(getNetwork())); // the cliques' tables have the file's numbers (#3408)

		// create a node for each clique
		Map<Clique, ProbabilisticNode> cliqueToNodeMap = new LinkedHashMap<Clique, ProbabilisticNode>();
		for (Clique clique : junctionTree.getCliques()) {

			ProbabilisticNode node = new ProbabilisticNode();
			node.setColor(Color.WHITE);

			// name/description of node will be appended from nodes in clique
			// E.g., (X, Y, Z)
			StringBuilder nameBuilder = new StringBuilder("(");
			StringBuilder descriptionBuilder = new StringBuilder("(");
			List<Node> nodesList = clique.getNodesList();
			// use average position
			double sumX = 0;
			double sumY = 0;
			for (int i = 0; i < nodesList.size(); i++) {
				Node nodeInClique = nodesList.get(i);
				nameBuilder.append(nodeInClique.getName());
				descriptionBuilder.append(nodeInClique.getDescription());
				if (i + 1 < nodesList.size()) {
					nameBuilder.append(", ");
					descriptionBuilder.append(", ");
				}
				java.awt.geom.Point2D.Double pos = nodeInClique.getPosition();
				sumX += pos.getX();
				sumY += pos.getY();
			}
			nameBuilder.append(")");
			descriptionBuilder.append(")");
			node.setName(nameBuilder.toString());
			node.setDescription(descriptionBuilder.toString());
			nameBuilder = null;
			descriptionBuilder = null;

			// set to average position
			node.setPosition(sumX / nodesList.size(), sumY / nodesList.size());

			// state of node is the joint state (x, y, z)
			node.removeAllStates();
			PotentialTable cliqueTable = clique.getProbabilityFunction();
			for (int jointState = 0; jointState < cliqueTable
					.tableSize(); jointState++) {
				int[] states = cliqueTable.getMultidimensionalCoord(jointState);
				StringBuilder stateBuilder = new StringBuilder("(");
				for (int varIndex = 0; varIndex < states.length; varIndex++) {
					stateBuilder.append(cliqueTable.getVariableAt(varIndex)
							.getStateAt(states[varIndex]));
					if (varIndex + 1 < states.length) {
						stateBuilder.append(", ");
					}
				}
				stateBuilder.append(")");
				node.appendState(stateBuilder.toString());
			}

			// set CPT as clique table
			PotentialTable table = node.getProbabilityFunction();
			// make sure table does not contain the node itself
			table.removeVariable(node, false);
			// table has same variables of clique table
			for (int varIndex = 0; varIndex < cliqueTable
					.getVariablesSize(); varIndex++) {
				table.addVariable(cliqueTable.getVariableAt(varIndex));
			}
			// table has same cells of clique table
			table.setValues(cliqueTable.getValues());

			// keep track of which clique generated which node
			cliqueToNodeMap.put(clique, node);

			// also set marginals as the clique potential
			node.initMarginalList();
			node.setMarginalProbabilities(cliqueTable.getValues());
//			node.copyMarginal();

			ret.addNode(node);
		}

		// create an undirected arc for each separator
		for (Clique clique : junctionTree.getCliques()) {

			// extract the node generated from this clique
			ProbabilisticNode child = cliqueToNodeMap.get(clique);
			if (child == null) {
				continue;
			}

			// extract the nodes generated from parent clique
			ProbabilisticNode parent = cliqueToNodeMap.get(clique.getParent());
			if (parent == null) {
				child.setColor(Color.LIGHT_GRAY);
				continue;
			}

			// set parent/child relationship
			try {
				child.addParent(parent);
				parent.addChild(child);
			} catch (InvalidParentException e) {
				throw new RuntimeException(
						"Failed to add parent " + parent + " to child " + child,
						e);
			}

			// Create undirected arc.
			Edge edge = new Edge(parent, child);
			edge.setDirection(false);

			// do not use Network#addEdge because
			// it will automatically change the table
			ret.getEdges().add(edge);
		}

		// return the network
		return ret;
	}

	/**
	 * @return the isPrintNetDebugMetrics
	 */
	public boolean isPrintNetDebugMetrics() {
		return isPrintNetDebugMetrics;
	}

	/**
	 * @param isPrintNetDebugMetrics the isPrintNetDebugMetrics to set
	 */
	public void setPrintNetDebugMetrics(boolean isPrintNetDebugMetrics) {
		this.isPrintNetDebugMetrics = isPrintNetDebugMetrics;
	}

//	/**
//	 * @return the numNodesJointProbabilityOptimizationThreshold : Joint probability calculation with up to this amount of nodes will use optimization.
//	 * @see #getJointProbability(Map)
//	 */
//	public int getNumNodesJointProbabilityOptimizationThreshold() {
//		return numNodesJointProbabilityOptimizationThreshold;
//	}
//
//	/**
//	 * @param numNodesJointProbabilityOptimizationThreshold the numNodesJointProbabilityOptimizationThreshold to set : Joint probability calculation with up to this amount of nodes will use optimization.
//	 * @see #getJointProbability(Map)
//	 */
//	public void setNumNodesJointProbabilityOptimizationThreshold(
//			int numNodesJointProbabilityOptimizationThreshold) {
//		this.numNodesJointProbabilityOptimizationThreshold = numNodesJointProbabilityOptimizationThreshold;
//	}

}
