package unbbayes.simulation.montecarlo.yaml.utils;

import java.awt.Dimension;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
* This class is responsible to receive a BN and adjust the graph to be presented nicely.
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/public class BNPaintUtils {
	private List<ProbabilisticNode> taskL;
	private List<ProbabilisticNode> propL;
	private List<ProbabilisticNode> effL;
	private int screenHeight = 0;
	private int screenWidth = 0;

	public void adjustPaintBN(ProbabilisticNetwork bn) {
		config();
		load(bn);
		adjustPositions();
	}

	/**
	 * This method configure the class environment and get the dimensions of screen 
	 */
	private void config() {
		taskL = new ArrayList<ProbabilisticNode>();
		propL = new ArrayList<ProbabilisticNode>();
		effL = new ArrayList<ProbabilisticNode>();

		try {
			Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
			screenHeight = screenSize.height;
			screenWidth = screenSize.width;
		} catch (HeadlessException e) {
			Debug.println(getClass(), "Could not get screen size: " + e.getMessage() + ". Using default 800x600");
			screenWidth = 800;
			screenHeight = 600;
		}
	}

	/**
	 * this method is responsible to load the probabilistic nodes in the BN and save them in 
	 * a new list, where each node is put in a categorized list
	 * @param bn 
	 */
	private void load(ProbabilisticNetwork bn) {
		List<Node> nodeL = bn.getNodes();
		for (Node nodeReg : nodeL) {
			ProbabilisticNode node = (ProbabilisticNode) nodeReg;
			String desc = node.getAlternativeLabel();
//			String desc = node.getDescription();
			if (desc.equals("task")) {
				taskL.add(node);
			}

			else if (desc.equals("property")) {
				propL.add(node);
			}

			else if (desc.equals("effect")) {
				effL.add(node);
			} else if (desc.equals("goal")) {
				node.setPosition(((double) screenWidth) / 2, ((double) screenHeight) / 2);
			}

		}
	}
	
	/**
	 * this method is responsible to call the adjust method
	 */
	private void adjustPositions() {
		if (taskL.size()>0)
			adjustTaskPositions();
		if (propL.size()>0)
			adjustPropertyPositions();
		if (effL.size()>0)
			adjustEffectPositions();
	}
	
	
	/**
	 * this method adjust effect position.
	 * The x and y positions are adjusted.
	 */
	private void adjustPropertyPositions() {
		double unit = screenWidth/(propL.size());
		double centralX = ((double) screenWidth) / 2;
		double centralY =((double) screenHeight) / 2;
		
		for (int i=0; i<propL.size();i++) {
			ProbabilisticNode node = propL.get(i);
			if (i%2==0) {
				node.setPosition(centralX+(unit*(i+1)), ((-2)*unit)+centralY);
			}
				
			else
				node.setPosition(centralX-(unit*(i)), ((-2)*unit)+centralY);
		}
	}
	
	/**
	 * this method adjust effect position.
	 * The x and y positions are adjusted.
	 */
	private void adjustEffectPositions() {
		double unit = screenWidth/(effL.size());
		double centralX = ((double) screenWidth) / 2;
		double centralY =((double) screenHeight) / 2;
		
		for (int i=0; i<effL.size();i++) {
			ProbabilisticNode node = effL.get(i);
			if (i%2==0) {
				node.setPosition(centralX+(unit*(i+1)), ((2)*unit)+centralY);
			}
				
			else
				node.setPosition(centralX-(unit*(i)), ((2)*unit)+centralY);
		}
	}

	
	/**
	 * this method adjust task position.
	 * The x position is fixed and y is adjusted.
	 */
	private void adjustTaskPositions() {
		double xUnit = screenWidth/(taskL.size()); 
		double centralX = ((double) screenWidth) / 2;
		double centralY =((double) screenHeight) / 2;
		for (int i=0; i<taskL.size();i++) {
			ProbabilisticNode node = taskL.get(i);
			if (i%2==0) {
				node.setPosition(centralX+(xUnit*(i+1)), centralY);
			}
				
			else
				node.setPosition(centralX-(xUnit*(i)), centralY);
		}
	}

}
