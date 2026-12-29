package unbbayes.learning;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JOptionPane;

import unbbayes.controller.MainController;
import unbbayes.gui.LearningPNEditionDialog;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;


/**
 * The last steps of Tools &gt; Learning (and of TAN, BAN and incremental learning): the structure step, where the
 * user sees and may change the learned arcs (the core's Edit the Learned Network dialog), then the probability
 * tables, and the network window.
 * <p>
 * Edges the learner leaves undirected (GES, PC-stable and CBL-B return them as mutual parents) are given a
 * direction before the dialog opens, the same one the Java API gives them
 * ({@link ClassOrientation#orientMutualParents}, #1672), so the learned structure is a DAG of its equivalence
 * class and the dialog shows every arc with an arrow; it used to refuse to continue until the user clicked each
 * undirected line ("All arcs must be directed.", #1906). Those arcs are drawn dashed
 * ({@link ReversibleArcMarker}): the data cannot tell their direction, and a click reverses one, as for any arc of
 * the dialog. If the user's reversals take the network out of the class, a warning says so
 * ({@link #warnLeftTheClass()}); the tables are learned anyway.
 */
public class ProbabilisticController extends LearningToolkit{

    //private boolean ok; 

    /** The edges of the learned network whose direction the class leaves open; see {@link #getReversibleEdges()}. */
    private final Set<Edge> reversibleEdges = Collections.newSetFromMap(new IdentityHashMap<Edge, Boolean>());

    /**
     * Shows the structure step, then learns the tables and opens the network. Blocks while the structure dialog
     * is shown (it is modal).
     *
     * @param variables the learned variables, with their parents
     * @param matrix the data, one row per case
     * @param vector how many times each row repeats, if compacted
     * @param caseNumber the number of cases
     * @param controller builds the network and shows it
     * @param compacted whether {@code vector} holds row counts
     */
    public ProbabilisticController(ArrayList<Node> variables,int[][] matrix,
                       int[] vector,long caseNumber, MainController controller, boolean compacted){
    	this(variables, matrix, vector, caseNumber, controller, compacted, namesInFileOrder(variables));
    }

    /**
     * As {@link #ProbabilisticController(ArrayList, int[][], int[], long, MainController, boolean)}, with the names
     * of the columns as the file writes them, for the network's note {@link LearnedFromFileNote} (#3409): a variable
     * read from a CSV file can have another name, {@code My_column} for {@code My column}.
     *
     * @param columns the columns that the variables were read from, in the file's order
     */
    ProbabilisticController(ArrayList<Node> variables, int[][] matrix, int[] vector, long caseNumber,
    		MainController controller, boolean compacted, List<String> columns) {
        this.compacted = compacted;
        this.dataBase = matrix;
        this.vector = vector;
        this.caseNumber = caseNumber;
    	LearningNode variable;
    	int parentsLength;
    	float[][] arrayNijk;
    	PotentialTable table;
    	//ProbabilisticNetwork net    = controller.makeNetwork(variables);
    	//BaseIO base = new NetIO();
    	// a DAG of the class, as the Java API gives (#1672): no mutual parents are left, so every arc of the
    	// dialog has an arrow and it does not ask the user to orient them (#1906)
    	List<Node[]> reversible = ClassOrientation.orientMutualParents(variables);
    	Pdag proposed = ClassOrientation.graphOf(variables);
    	ProbabilisticNetwork net = controller.makeProbabilisticNetwork(variables);
    	if (net != null) {
    		setLearnedNet(net);
    	}
        int length  = variables.size();    	
        for(int i = 0; i < length; i++) {
            variable  = (LearningNode)variables.get(i);
            table     = variable.getProbabilityFunction();
            table.addVariable(variable);
        }
    	if (net != null) {
    		reversibleEdges.addAll(edgesFor(net, reversible));
    	}
    	//LearningPNEditionDialog window = new LearningPNEditionDialog(net);
    	// the arcs the class leaves undirected are drawn dashed in the dialog, which reverses any arc on a click
    	ReversibleArcMarker marker = new ReversibleArcMarker(reversibleEdges);
    	marker.install();
    	// wide enough for their names in the dialog, then back to their sizes for the network window (#1857)
    	Map<Node, double[]> sizes = net == null ? null : LearnedNodeWidths.fit(net.getNodes());
    	try {
    		new LearningPNEditionDialog(net);
    	} finally {
    		marker.uninstall();
    		if (sizes != null) {
    			LearnedNodeWidths.restore(sizes);
    		}
    	}
    	if (ClassOrientation.leftTheClass(proposed, ClassOrientation.graphOf(variables))) {
    		warnLeftTheClass();
    	}
        // EM over the whole network when a family has missing values; null when it has none (#803)
        Map<LearningNode, float[][]> expected = getExpectedCounts(variables);
        for(int i = 0; i < length; i++) {
            variable  = (LearningNode)variables.get(i);
            arrayNijk = getFrequencies(variable, variable.getParents(), expected);                        
            table     = variable.getProbabilityFunction();
            parentsLength = variable.getParentsSize();
for2:       for (int j = 0; j < parentsLength; j++) {
            	Node pai = variable.getParents().get(j);
            	for (int k = 0; k < table.variableCount(); k++) {
            		if (pai == table.getVariableAt(k)) {
            			continue for2;
            		}            		
            	}
                table.addVariable(pai);
            }
            getProbability(arrayNijk, variable); 
        }                
        
        
        this.normalizeCPTs(net); // normalize the CPT of all nodes in the network
        
        LearnedFromFileNote.write(net, columns); // last, when all arcs and tables are there (#3409)
        controller.showProbabilisticNetwork(net);
    }

    /** @return the variables' names in the order of their columns; the algorithm window can change the list's order */
    static List<String> namesInFileOrder(List<Node> variables) {
    	List<Node> inFileOrder = new ArrayList<Node>(variables);
    	Collections.sort(inFileOrder, Comparator.comparingInt((Node node) -> ((LearningNode) node).getPos()));
    	List<String> names = new ArrayList<String>();
    	for (Node node : inFileOrder) {
    		names.add(node.getName());
    	}
    	return names;
    }

    /**
     * @param net the network built from the variables
     * @param arcs {@code {parent, child}} pairs, from {@link ClassOrientation#orientMutualParents}
     * @return the edges of {@code net} that draw those arcs
     */
    static List<Edge> edgesFor(ProbabilisticNetwork net, List<Node[]> arcs) {
    	List<Edge> edges = new ArrayList<Edge>();
    	for (Node[] arc : arcs) {
    		for (Edge edge : net.getEdges()) {
    			if (edge.getOriginNode() == arc[0] && edge.getDestinationNode() == arc[1]) {
    				edges.add(edge);
    			}
    		}
    	}
    	return edges;
    }

    /**
     * @return the edges of the learned network (see {@link #getLearnedNet()}) that the learned equivalence class
     *         leaves undirected: the dashed arcs of the structure step (#1906). Empty when the learner oriented
     *         every arc. The edges keep any reversal the user made in the dialog.
     */
    public Set<Edge> getReversibleEdges() {
    	return Collections.unmodifiableSet(reversibleEdges);
    }

    /**
     * Says that the arcs the user reversed in the structure step took the network out of the learned equivalence
     * class (#1906), in a message box; without a display, in the log. The tables are learned anyway.
     */
    protected void warnLeftTheClass() {
    	String message = LearningWindows.text("classLeftWarning");
    	if (GraphicsEnvironment.isHeadless()) {
    		Debug.println(getClass(), message);
    		return;
    	}
    	JOptionPane.showMessageDialog(LearningWindows.owner(), message, LearningWindows.title(),
    			JOptionPane.WARNING_MESSAGE);
    }

    /**
     * This method normalizes the Conditional Probability Table (CPT) of all nodes in a probabilistic network.
     * <br/>
     * <br/>
     * TODO create this method in {@link MainController}, and this method should simply delegate to it.
     * 
     * @param net : the network whose 
     * @see #ProbabilisticController(ArrayList, int[][], int[], long, MainController, boolean)
     * @see NormalizeTableFunction
     */
	protected void normalizeCPTs(ProbabilisticNetwork net) {
		
		if (net == null || net.getNodes() == null) {
			return;	// ignore null networks
		}
		
		// use this table normalizer in order to normalize table
		NormalizeTableFunction normalizer = new NormalizeTableFunction();
		
		// iterate on all nodes
		for (Node node : net.getNodes()) {
			if (node == null) {
				continue;	// ignore invalid nodes
			}
			if (node instanceof ProbabilisticNode) {
				// extract the CPT of this node
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				if (table != null 
						&& (table instanceof ProbabilisticTable)) { // ignore nodes with unknown or invalid CPTs
					// this should normalize the CPT
					normalizer.applyFunction((ProbabilisticTable) table);
				}
				
			}
		}
		
	}
}
