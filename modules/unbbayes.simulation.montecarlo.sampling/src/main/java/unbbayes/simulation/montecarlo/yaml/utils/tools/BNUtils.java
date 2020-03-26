package unbbayes.simulation.montecarlo.yaml.utils.tools;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Task;
import unbbayes.simulation.montecarlo.yaml.utils.tools.dist.SamplesGenerator;


/**
* This class is responsible to receive a Playbook and a goal achievement
* an transform it in a Bayesian Network
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class BNUtils {
	private static final String modelBN = "resources/bn/model.net";

	/**
	 * @param pb Playbook
	 * @param goalName name of goal achievement
	 * @return a ProbabilisticNetwork (Bayesian Network)
	 */
	public static ProbabilisticNetwork generateBN(Playbook pb, String goalName) {

		// create a empty bn
		ProbabilisticNetwork net = loadEmptyBN();

		Task task = pb.getTask(goalName);
		if (task != null) {
			buildBN(task, net,goalName);
		}

		return net;
	}

	/**
	 * @param bnPath  folder where the Bayesian Network will be saved
	 * @param bnName name of Bayesian Network file 
	 * @param net file ProbabilisticNetwork instance of Bayesian Network 
	 * @param autoadjust if true uses auto arrange provides by UNBBayes
	 * @return true if was possible to save the BN in XML and NET format 
	 */
	public static boolean saveBN(String bnPath, String bnName, ProbabilisticNetwork net, boolean autoadjust) {
		ArrayList<Node> nodes = net.getNodes();

		// adjust_values of cpt
		for (int i = 0; i < nodes.size(); i++) {
			ProbabilisticNode pnode = (ProbabilisticNode) nodes.get(i);

			PotentialTable cpt = pnode.getProbabilityFunction();
			float[] values = cpt.getValues();
			for (int j = 0; j < values.length;) {
				values[j + 1] = 1 - values[j];
				j = j + 2;
			}
			cpt.setValues(values);
		}
		
		if (autoadjust) {
			//PositionAdjustmentUtils.adjustPositionProbabilisticNetwork(net);
			GraphPaint paint = new GraphPaint();
			paint.adjustPaintBN(net);;
		}
			
			

		String directory = bnPath + bnName + "/";
		File dir = new File(directory);
		if (dir.exists() == false) {
			dir.mkdirs();
		}

		String bnName_net = directory + bnName + ".net";
		String bnName_xml = directory + bnName + ".xml";
		
		FileExtensionIODelegator netFormat = FileExtensionIODelegator.newInstance();
		netFormat.getDelegators().add(new NetIO());
		
		XMLBIFIO xmlFormat = new XMLBIFIO();
		
		
		File file_net = new File(bnName_net);
		File file_xml = new File(bnName_xml);
		
		try {
			netFormat.save(file_net, net);
			xmlFormat.save(file_xml, net);
			
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
		System.out.println("BN " + bnName_net + " and "+bnName_xml+ " is saved!!!");
		return true;
	}

	/**
	 * Method which creates a BN receiving a template BN and the main Tasks
	 * @param task - main task, or the Task which defines gial achievement of playbook
	 * @param net - template net
	 */
	private static void buildBN(Task task,  ProbabilisticNetwork net, String goalAchievment) {
		if (task.getName().equals(goalAchievment))
			createNode(net, task, true);
		else
			createNode(net, task, false);
		String type = task.getSubtaskType();
		List<Task> subTaskList = task.getSubTasksList();

		if (subTaskList.size() > 0) {
			if (type.equals("sequential")) {
				for (int i = 1; i < subTaskList.size(); i++) {
					Task pTask = subTaskList.get(i - 1);
					Task cTask = subTaskList.get(i);
					//createBNEdge(net, cTask.getName(), pTask.getName());
					createBNEdge(net, pTask.getName(),cTask.getName());
					buildBN(cTask,  net,goalAchievment);
				}

				Task firstNode = subTaskList.get(0);
				buildBN(firstNode,net,goalAchievment);

				Task lastNode = subTaskList.get(subTaskList.size() - 1);
				createBNEdge(net, lastNode.getName(),task.getName());
				//createBNEdge(net, task.getName(), lastNode.getName());
			}

			else {
				for (int i = 0; i < subTaskList.size(); i++) {
					Task parentTask = subTaskList.get(i);
					createNode(net, parentTask, false);
					createBNEdge(net, parentTask.getName(),task.getName());
					//createBNEdge(net, task.getName(), parentTask.getName());
					buildBN(parentTask,net,goalAchievment);
				}
			}
		}
	}

	/**
	 * Method that creates a graph node that will became a BN node
	 * @param net BN 
	 * @param task Tasks which I want to generate the BN node
	 */
	private static void createNode(ProbabilisticNetwork net, Task task, boolean isGoalAchievment) {

		// general states
		String states[] = { "true", "false" };
		// create root node
		
		if(isGoalAchievment==true)
			createBNNode(net, task.getName(), "goal", Color.BLACK, states);
		else 
			createBNNode(net, task.getName(), "task", Color.BLACK, states);
		
		// create properties
		List<?> propList = task.getProperties();
		for (int i = 0; i < propList.size(); i++) {
			String propertyName = (String) propList.get(i);
			propertyName = StringUtils.adjustParam(propertyName, task.getDomain());
			createBNNode(net, propertyName, "property", Color.BLUE, states);
			createBNEdge(net, propertyName, task.getName());
		}

		// create effects
		List<?> effectList = task.getEffects();
		for (int i = 0; i < effectList.size(); i++) {
			String effName = (String) effectList.get(i);
			effName = StringUtils.adjustParam(effName, task.getDomain());
			createBNNode(net, effName,"effect", Color.GREEN, states);
			createBNEdge(net, task.getName(), effName);
		}

		// adjust the task Table
		String taskNodeName = StringUtils.adjustName(task.getName());
		ProbabilisticNode taskNode = (ProbabilisticNode) net.getNode(taskNodeName);
		updateCPT(taskNode);
	}

	/**
	 * Method wich updates the CPT of a node
	 * @param TaskNode which I want to update the cpt.
	 */
	private static void updateCPT(ProbabilisticNode taskNode) {
		PotentialTable auxCPT = taskNode.getProbabilityFunction();
		int cptSize = auxCPT.tableSize();
		float [] cpt =new float[cptSize];
		//int interaction = cptSize/2;
		
		for (int i=0; i<cptSize;) {
			float[] values=SamplesGenerator.getNormalSamples(2);
			for (int j=0;j<2;j++,i++) {
				cpt[i]=values[j];
			}
		}
		
		auxCPT.setValues(cpt);

	}

	/**
	 * Method responsible to create a node in a BN
	 * @param net BN
	 * @param fullName full name of node (for example the properties and other informations of playbook
	 * can be a properties or functions which has space, comma, etc.  
	 * @param color defines a color to the node
	 * @param states defines a set of states to the node
	 */
	private static void createBNNode(ProbabilisticNetwork net, String fullName, String type, Color color, String[] states) {
		// receive a name in format parent:name, the method convert to parent_name
		String nodeName = StringUtils.adjustName(fullName);

		ProbabilisticNode node = (ProbabilisticNode) net.getNode(nodeName);
		
		Random rand = new Random();

		if (node == null) {
			node = new ProbabilisticNode();
			node.setName(nodeName);
			node.setLabel(fullName);
			node.setDescription(type);

//			int x = RandomUtils.nextInt(0, 500);
//			int y = RandomUtils.nextInt(0, 500);
			int x = rand.nextInt(500);
			int y = rand.nextInt(500);

			node.setPosition(x, y);
			node.setColor(color);
			for (int i = 0; i < states.length; i++) {
				node.appendState(states[i]);
			}

			PotentialTable auxCPT = node.getProbabilityFunction();

			auxCPT.addVariable(node);
			
			updateCPT(node);

			//auxCPT.normalize();

			net.addNode(node);

		}
	}

	/**
	 * Method responsible to create edge in a BN
	 * @param net BN
	 * @param fromFullNodeName name of src node
	 * @param toFullNodeName name of target node
	 */
	private static void createBNEdge(ProbabilisticNetwork net, String fromFullNodeName, String toFullNodeName) {
		// receive a name in format parent:name, the method convert to parent_name
		String fromNodeStrName = StringUtils.adjustName(fromFullNodeName);
		String toNodeStrName = StringUtils.adjustName(toFullNodeName);

		ProbabilisticNode fromNode = (ProbabilisticNode) net.getNode(fromNodeStrName);
		if (fromNode == null) {
			// general states
			String states[] = { "true", "false" };
			createBNNode(net, fromFullNodeName, "task", Color.RED, states);
			fromNode = (ProbabilisticNode) net.getNode(fromNodeStrName);
		}

		ProbabilisticNode toNode = (ProbabilisticNode) net.getNode(toNodeStrName);
		if (toNode == null) {
			// general states
			String states[] = { "true", "false" };
			// create root node
			createBNNode(net, toFullNodeName, "task", Color.RED, states);
			toNode = (ProbabilisticNode) net.getNode(toNodeStrName);
		}

		if (net.getEdge(fromNode, toNode) == null) {
			try {
				net.addEdge(new Edge(fromNode, toNode));
			} catch (InvalidParentException e) {
				e.printStackTrace();
			}
		}

	}

	/**
	 * @return return a empty (template) BN
	 */
	private static ProbabilisticNetwork loadEmptyBN() {
		ProbabilisticNetwork net = null;
		BaseIO io = new NetIO();
		try {
			net = (ProbabilisticNetwork) io.load(new File(modelBN));
		} catch (IOException e) {
			e.printStackTrace();
		}

		return net;

	}

}
