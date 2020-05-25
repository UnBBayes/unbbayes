package unbbayes.simulation.montecarlo.yaml.model;

import java.util.Hashtable;
import java.util.List;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 * */
public interface IBayesianNetwork {
	
	public void createNode(Node nNode);

	public void createEdge(Edge edgeAd);
	
	public Hashtable<String, Node> updateBN(List<Node> nodeL, List<Edge> edgeL);
	
	public  Hashtable<Node, String> checkInconsistencies(List<Node> nodeL) ;

	public boolean save(String path, String fileName);

	public boolean print(String path, String fileName, String fileFormat);

	public Hashtable<String, Node> compile();
	
	public Hashtable<String, Node> setEvidences(List<Evidence> evidences);

	public String getId();

	public String getName();

	public String getDescription();

	public void setAlgo(String algo);
	
	public void initAlgo();
	
	public JunctionTreeAlgorithm getAlgo();
	
	public ProbabilisticNetwork getProbabilisticNetwork();

	public void setProbabilisticNetwork (ProbabilisticNetwork net);
	
	public Hashtable<String, Node> getNodes();
	
	public Hashtable<String, Edge> getEdges();
	
	

}
