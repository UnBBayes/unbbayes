package unbbayes.simulation.montecarlo.yaml.model;



/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 * */
public class Evidence {
	private Long id;
	private String nodeID;
	private int statusIndex;
	
	public Evidence(String nodeID, int statusIndex) {
		this.nodeID = nodeID;
		this.statusIndex = statusIndex;
	}

	public Long getId() {
		return id;
	}

	public String getNodeID() {
		return nodeID;
	}

	public int getStatusID() {
		return statusIndex;
	}

	
}
