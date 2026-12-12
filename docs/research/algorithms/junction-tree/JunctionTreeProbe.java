import java.io.File;
import java.util.*;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.*;

/**
 * Prints what UnBBayes's junction tree algorithm builds for a network: the elimination order, the
 * moral and fill-in edges, the cliques and separators, where each CPT and each finding goes, the
 * clique and separator tables, the running intersection property, and the marginals after evidence.
 * <p>
 * Written for the algorithm note docs/research/algorithms/junction-tree.md (issue #805). It only
 * reads the algorithm's public state; the one override, of
 * {@link JunctionTreeAlgorithm#triangulate(ProbabilisticNetwork)}, keeps the elimination order that
 * {@link JunctionTreeAlgorithm#run()} otherwise throws away.
 * <p>
 * Usage: {@code java -cp <classpath> JunctionTreeProbe NET.net [--equal-weight] [NODE=STATE ...] [NODE~l1,l2,...]}
 * <br>{@code NODE=STATE} is a hard finding (state name); {@code NODE~l1,l2} is likelihood evidence.
 * {@code --equal-weight} uses {@link EqualWeightHeuristicsJunctionTreeAlgorithm} instead.
 */
public class JunctionTreeProbe {

    /** Elimination order captured from triangulate(). */
    private static List<INode> eliminationOrder;

    public static void main(String[] args) throws Exception {
        ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
        boolean equalWeight = Arrays.asList(args).contains("--equal-weight");
        JunctionTreeAlgorithm algorithm = equalWeight
                ? new EqualWeightHeuristicsJunctionTreeAlgorithm() {
                    @Override
                    public List<INode> triangulate(ProbabilisticNetwork n) {
                        eliminationOrder = super.triangulate(n);
                        return eliminationOrder;
                    }
                }
                : new JunctionTreeAlgorithm() {
                    @Override
                    public List<INode> triangulate(ProbabilisticNetwork n) {
                        eliminationOrder = super.triangulate(n);
                        return eliminationOrder;
                    }
                };
        algorithm.setNetwork(net);
        algorithm.run(); // moralise, triangulate, build cliques and tree, initialise potentials

        System.out.println("elimination order: " + names(eliminationOrder));
        StringBuilder arcs = new StringBuilder();
        for (Edge e : net.getMarkovArcs()) {
            arcs.append(' ').append(e.getOriginNode().getName()).append('-').append(e.getDestinationNode().getName());
        }
        System.out.println("undirected edges added (moral + fill-in):" + arcs);

        IJunctionTree tree = net.getJunctionTree();
        long cliqueCells = 0, separatorCells = 0, utilityCells = 0;
        int largest = 0;
        for (Clique c : tree.getCliques()) {
            int size = c.getProbabilityFunction().tableSize();
            cliqueCells += size;
            utilityCells += c.getUtilityTable().tableSize();
            largest = Math.max(largest, size);
            System.out.println("clique " + names(c.getNodes()) + " cells=" + size
                    + " parent=" + (c.getParent() == null ? "(root)" : names(c.getParent().getNodes()))
                    + " CPTs=" + names(c.getAssociatedProbabilisticNodes()));
        }
        for (Separator s : tree.getSeparators()) {
            separatorCells += s.getProbabilityFunction().tableSize();
            System.out.println("separator " + names(s.getNodes()) + " between " + names(s.getClique1().getNodes())
                    + " and " + names(s.getClique2().getNodes()));
        }
        System.out.println("cliques=" + tree.getCliques().size() + " largest clique table=" + largest
                + " clique cells=" + cliqueCells + " separator cells=" + separatorCells
                + " utility cells in cliques=" + utilityCells);
        System.out.println("running intersection property violated by " + ripViolations(net, tree) + " node(s)");
        for (Node n : net.getNodes()) {
            if (n instanceof TreeVariable) {
                Object where = ((TreeVariable) n).getAssociatedClique();
                System.out.println("finding on " + n.getName() + " is multiplied into "
                        + (where instanceof Separator ? "separator " + names(((Separator) where).getNodes())
                                : "clique " + names(((Clique) where).getNodes())));
            }
        }

        // evidence
        boolean hasEvidence = false;
        for (int i = 1; i < args.length; i++) {
            String arg = args[i];
            if (arg.contains("=")) {
                String[] p = arg.split("=");
                Node node = net.getNode(p[0]);
                for (int s = 0; s < node.getStatesSize(); s++) {
                    if (node.getStateAt(s).equals(p[1])) {
                        ((TreeVariable) node).addFinding(s);
                    }
                }
                hasEvidence = true;
            } else if (arg.contains("~")) {
                String[] p = arg.split("~");
                String[] v = p[1].split(",");
                float[] likelihood = new float[v.length];
                for (int k = 0; k < v.length; k++) {
                    likelihood[k] = Float.parseFloat(v[k]);
                }
                ((TreeVariable) net.getNode(p[0])).addLikeliHood(likelihood);
                hasEvidence = true;
            }
        }
        if (hasEvidence) {
            algorithm.propagate(); // reset, enter findings, collect and distribute
            System.out.println("product of normalisation constants (P(e) for hard findings) = " + tree.getN());
        }

        for (Separator s : tree.getSeparators()) {
            System.out.println("separator table " + table(s.getProbabilityFunction()));
        }
        for (Clique c : tree.getCliques()) {
            System.out.println("clique table " + table(c.getProbabilityFunction()));
        }
        for (Node n : net.getNodes()) {
            if (n instanceof TreeVariable && n.getStatesSize() > 0) {
                StringBuilder sb = new StringBuilder(n.getName()).append('=');
                for (int i = 0; i < n.getStatesSize(); i++) {
                    sb.append(i == 0 ? "" : ",").append(((TreeVariable) n).getMarginalAt(i));
                }
                System.out.println(sb);
            }
        }
    }

    /** Counts nodes whose cliques do not form a connected subtree through separators that hold the node. */
    private static int ripViolations(ProbabilisticNetwork net, IJunctionTree tree) {
        int violations = 0;
        for (Node n : net.getNodes()) {
            List<Clique> holding = new ArrayList<Clique>();
            for (Clique c : tree.getCliques()) {
                if (c.getNodes().contains(n)) {
                    holding.add(c);
                }
            }
            if (holding.isEmpty()) {
                continue; // utility nodes are not in cliques
            }
            Set<Clique> reached = new HashSet<Clique>(Collections.singleton(holding.get(0)));
            Deque<Clique> queue = new ArrayDeque<Clique>(reached);
            while (!queue.isEmpty()) {
                Clique c = queue.poll();
                for (Separator s : tree.getSeparators()) {
                    if (!s.getNodes().contains(n)) {
                        continue;
                    }
                    Clique other = s.getClique1() == c ? s.getClique2() : s.getClique2() == c ? s.getClique1() : null;
                    if (other != null && reached.add(other)) {
                        queue.add(other);
                    }
                }
            }
            if (reached.size() != holding.size()) {
                violations++;
            }
        }
        return violations;
    }

    /** The table's variables in storage order (the first varies fastest), then its cells. */
    private static String table(PotentialTable t) {
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < t.variableCount(); i++) {
            sb.append(i == 0 ? "" : ",").append(t.getVariableAt(i).getName());
        }
        sb.append("):");
        for (int i = 0; i < t.tableSize(); i++) {
            sb.append(' ').append(t.getValue(i));
        }
        return sb.toString();
    }

    private static String names(Collection<? extends INode> nodes) {
        StringBuilder sb = new StringBuilder("{");
        for (INode n : nodes) {
            sb.append(sb.length() > 1 ? "," : "").append(n.getName());
        }
        return sb.append('}').toString();
    }
}
