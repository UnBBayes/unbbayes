package unbbayes.prs.msbn;

import unbbayes.prs.SameName;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import unbbayes.gui.msbn.resources.Resources;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.util.ResourceController;
import unbbayes.util.SetToolkit;

/**
 * @author michael
 *
 * To change this generated comment edit the template variable "typecomment":
 * Window>Preferences>Java>Templates.
 * To enable and disable the creation of type comments go to
 * Window>Preferences>Java>Code Generation.
 */
public abstract class AbstractMSBN extends Network {
	protected List<SubNetwork> nets;
	protected List<Linkage> links;
	protected String id;
	
	/**
	 * Creates a new multi-sectioned network with the specified id.
	 * @param id	the id of this multi-sectioned network
	 */
	public AbstractMSBN(String id) {
		super(id);
		this.id = id;
		nets = new ArrayList<SubNetwork>();
		links = new ArrayList<Linkage>();				
	}
	
	/**
	 * Returns the number of subnetworks.
	 * @return the number of subnetworks.
	 */
	public int getNetCount() {
		return nets.size();				
	}
	
	/**
	 * Gets the subnetwork of the specified index.
	 * @param index 		the index of subnetwork to get
	 * @return SubNetwork	the subnetwork of the specified index.
	 */
	public SubNetwork getNetAt(int index) {
		return nets.get(index);		
	}
	
	/**
	 * Adds the specified subnetwork to this multi-sectioned network.
	 * @param net	the subnetwork to add.
	 */
	public void addNetwork(SubNetwork net) {
		nets.add(net);
	}
	
	/**
	 * Removes the subnetwork in the specified index.
	 * @param index	the index of the subnetwork to remove.
	 */
	public void remove(int index) {
		nets.remove(index);		
	}
	
	/**
	 * Compile this multi-sectioned network. 
	 * The active Network is the root of the hyper-tree.
	 * @throws Exception
	 */
	public void compile() throws Exception {
		compile(nets.get(0));		
	}
	

	/**
	 * Compile this multi-sectioned network. The active Network is
	 * specified by the user.
	 * @param activeNet the active network after compilation
	 * @throws Exception	if a compilation error occurs.
	 */
	public void compile(SubNetwork activeNet) throws Exception {		
		refuseDecisions();
		links.clear();
	
		for (int i = nets.size()-1; i>=0; i--) {
			SubNetwork net = nets.get(i);
			net.adjacents.clear();
			net.parent = null;
			
			net.verifyConsistency();		
		}
		
		hyperTree();
		
		verifyCycles();
		
		distributedMoralization();
				
		cooperativeTriangulation();
		
		for (int i = nets.size()-1; i>=0; i--) {
			SubNetwork net = nets.get(i);
			net.compileJunctionTree();
		}
		
		for (int i = links.size()-1; i>=0; i--) {
			Linkage link = links.get(i);
			link.makeLinkageTree();			
		}
		
		initBeliefs();
	}
	
	/** Sections pass on probabilities, not utilities, so a plan would be wrong (#201). */
	private void refuseDecisions() throws Exception {
		for (SubNetwork net : nets) {
			for (Node node : net.getNodes()) {
				if (node.getType() == Node.DECISION_NODE_TYPE || node.getType() == Node.UTILITY_NODE_TYPE) {
					throw new Exception(MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
							.getString("decisionInSection"), node.getName(), net.getName()));
				}
			}
		}
	}
	
	protected abstract void initBeliefs() throws Exception;
	
	protected void coletBeliefs(SubNetwork net) throws Exception {
		for (int i = net.adjacents.size()-1; i>=0; i--) {
			SubNetwork netAdj = (SubNetwork) net.adjacents.get(i);
			if (netAdj.getAdjacentsSize() > 0) { 
				coletBeliefs(netAdj);
			}			
			updateBelief(net, netAdj);
		}
	}
	
	protected void distributeBelief(SubNetwork net) throws Exception {
		for (int i = net.adjacents.size()-1; i>=0; i--) {
			SubNetwork netAdj = (SubNetwork) net.adjacents.get(i);
			updateBelief(netAdj, net);
			if (netAdj.getAdjacentsSize() > 0) { 
				distributeBelief(netAdj);
			}
		}
	}
	

	protected void updateBelief(SubNetwork net1, SubNetwork net2) throws Exception {				
		for (int i = links.size()-1; i>=0; i--) {
			Linkage l = links.get(i);
			if (l.getNet1() == net1 && l.getNet2() == net2) {
				l.absorb(true);
				return;											
			}
			
			if (l.getNet2() == net1 && l.getNet1() == net2) {
				l.absorb(false);
				return;
			}
		}
//		assert false : "N�o podia chegar aqui";
	}
	
	/**
	 * Moralizes this multi-sectioned network.
	 */
	protected void distributedMoralization() {		
		for (int i = nets.size()-1; i >= 0; i--) {
			SubNetwork net = nets.get(i);			
			net.localMoralize();			
		}
		
		SubNetwork raiz = nets.get(0);
		raiz.distributeArcs();
	}
	
	/**
	 * Makes a hypertree structure from this multi-sectioned network.
	 * @throws Exception	if this multi-sectioned network can't construct a hypertree structure.
	 */	
	protected void hyperTree() throws Exception {
		int netsSize = nets.size();
		
		if (netsSize < 2) {
			return;			
		}
		
		ArrayList<Node> inters[][] = makeIntersection();
				
		boolean naArvore[] = new boolean[netsSize];	
		naArvore[0] = true;		
		for (int i = 0; i < netsSize-1; i++) {
			insertLink(inters, naArvore);						
		}
		refuseCircles();
	}

	/**
	 * What is known about a shared node goes from one section to the next only if both have the node. So all sections between two that
	 * have it need it too. If the sections share their nodes in a circle, no tree of sections can do that, and the probabilities would
	 * be wrong (#4407). {@link #insertLink} takes the largest intersections first, so it finds such a tree if there is one.
	 */
	private void refuseCircles() throws Exception {
		for (int i = 0; i < nets.size(); i++) {
			for (int k = i + 1; k < nets.size(); k++) {
				SubNetwork one = nets.get(i);
				SubNetwork other = nets.get(k);
				List<SubNetwork> between = getSectionsBetween(one, other);
				for (Node node : SetToolkit.intersection(one.getNodes(), other.getNodes())) {
					List<SubNetwork> without = new ArrayList<SubNetwork>();
					for (SubNetwork each : between) {
						if (!SameName.contains(each.getNodes(), node)) {
							without.add(each);
						}
					}
					if (!without.isEmpty()) {
						throw new Exception(getCircleMessage(node, one, other, without));
					}
				}
			}
		}
	}

	/** @return the sections on the way from one to the other in the tree, without these two */
	private static List<SubNetwork> getSectionsBetween(SubNetwork one, SubNetwork other) {
		List<SubNetwork> above = new ArrayList<SubNetwork>();
		for (SubNetwork each = one; each != null; each = each.parent) {
			above.add(each);
		}
		List<SubNetwork> ret = new ArrayList<SubNetwork>();
		SubNetwork meeting = other;
		while (!above.contains(meeting)) {
			ret.add(meeting);
			meeting = meeting.parent;
		}
		ret.addAll(above.subList(0, above.indexOf(meeting) + 1));
		ret.remove(one);
		ret.remove(other);
		return ret;
	}

	/**
	 * The message if sections share their nodes in a circle. A subclass whose user doesn't know the sections can say it in other words.
	 * @param node a node that is in two sections
	 * @param one	a section with this node
	 * @param other	another section with this node
	 * @param without	the sections between the two that don't have the node; at least one
	 */
	protected String getCircleMessage(Node node, SubNetwork one, SubNetwork other, List<SubNetwork> without) {
		StringBuilder names = new StringBuilder();
		for (SubNetwork each : without) {
			names.append(names.length() == 0 ? "" : ", ").append(each.getName());
		}
		return MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
				.getString("sectionsInCircle"), node.getName(), one.getName(), other.getName(), names);
	}
	
	/**
	 * The message if some sections share no node with the others. A subclass whose user doesn't know the sections can say it in other
	 * words.
	 * @param one	a section
	 * @param other	a section that isn't connected with the first one, not even through other sections
	 */
	protected String getUnconnectedMessage(SubNetwork one, SubNetwork other) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
				.getString("sectionsNotConnected"), one.getName(), other.getName());
	}

	private ArrayList<Node>[][] makeIntersection() {
		int netsSize = nets.size();
		ArrayList<Node> interseccoes[][] = new ArrayList[netsSize][netsSize];			
		
		for (int i = 0; i < netsSize - 1; i++) {
			SubNetwork n1 = nets.get(i);
			for (int j = i+1; j < netsSize; j++) {
				SubNetwork n2 = nets.get(j);
				ArrayList<Node> inter = SetToolkit.intersection(n1.getNodes(), n2.getNodes());				
				interseccoes[i][j] = interseccoes[j][i] = inter;				
			}
		}
		return interseccoes;
	}
	
	private void insertLink(ArrayList<Node> inters[][], boolean naArvore[]) throws Exception {
		int netsSize = nets.size();
		int max = 0;
		int iMax, kMax;
		iMax = kMax = -1;
		
		for (int i = 0; i < netsSize; i++) {
			if (! naArvore[i]) {
				continue;					
			}			
			for (int k = 1; k < netsSize; k++) {
				if (naArvore[k]) {
					continue;						
				}
				
				if (inters[i][k].size() > max) {
					iMax = i;
					kMax = k;
					max = inters[iMax][kMax].size();
				}
			}
		}
		
		if (max == 0) {
			// no section outside of the tree shares a node with one inside: name the first of them
			int outside = 1;
			while (naArvore[outside]) {
				outside++;
			}
			throw new Exception(getUnconnectedMessage(nets.get(0), nets.get(outside)));
		}
		
	 	for (int j = 0; j < netsSize; j++) {
			if (naArvore[j] && ! isDSepSet(j, kMax, inters[j][kMax])) {
				throw new Exception("Erro na contru��o da Hyper�rvore");					
			}
		}
		
		SubNetwork ni = nets.get(iMax);
		SubNetwork nk = nets.get(kMax);
		naArvore[kMax] = true;
		links.add(new Linkage(ni,nk));
	}
	
	private boolean isDSepSet(int j, int k, ArrayList<Node> inter) {
		SubNetwork nj = nets.get(j);
		SubNetwork nk = nets.get(k);
		for (int i = 0; i < inter.size(); i++) {
			ArrayList<Node> pais = inter.get(i).getParents();			
			if (! SameName.containsAll(nj.getNodes(), pais) &&
				! SameName.containsAll(nk.getNodes(), pais)) {
				
				return false;
			}
		}
		return true;
	}
	
	
	
	/**
     *  Verify if this multi-sectioned network has cycle.
     *
     *@throws Exception If this multi-sectioned network has a cycle.
     */
    protected final void verifyCycles() throws Exception {
    	
    	for (int i = nets.size()-1; i>=0; i--) {
    		SubNetwork net = nets.get(i);    		
    		net.initVisited();	
    	}
    	
    	for (int i = nets.size()-1; i>=0; i--) {
    		SubNetwork net = nets.get(i);    		
    		net.distributedCycle();    		
    	}
    }
	
	/**
	 * Triangulates this multi-sectioned network.
	 * Must be called after the distributedMoralization method. 
	 */
	protected void cooperativeTriangulation() {
		initTriangulation();
		int before;
		do {
			// When a pass adds no arc, each section is triangulated together with the arcs of its neighbors. Only then does each
			// part of a linkage fit into a clique on both sides (#201).
			before = getAddedArcsSize();
			coTriag();
		} while (getAddedArcsSize() > before);
	}

	private int getAddedArcsSize() {
		int size = 0;
		for (SubNetwork net : nets) {
			size += net.getAddedArcsSize();
		}
		return size;
	}
	
	private void coTriag() {
		System.out.println("coTriag");
		
		SubNetwork a1 = nets.get(0);
		a1.elimineProfundidade(null);		
		a1.distributeArcs();
	}
	
	private void initTriangulation() {
		for (int i = nets.size()-1; i>=0; i--) {
			SubNetwork net = nets.get(i);
			net.initTriangulation();
		}
	}
	
	/**
	 * Returns the id of this multi-sectioned network.
	 * @return the id of this multi-sectioned network.
	 */
	public String getId() {
		return id;
	}
}
