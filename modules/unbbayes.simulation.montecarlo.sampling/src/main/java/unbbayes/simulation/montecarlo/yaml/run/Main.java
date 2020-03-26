package unbbayes.simulation.montecarlo.yaml.run;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.yaml.control.MissionManager;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Task;
import unbbayes.simulation.montecarlo.yaml.utils.checker.Checker;
import unbbayes.simulation.montecarlo.yaml.utils.tools.BNUtils;
import unbbayes.simulation.montecarlo.yaml.utils.tools.MonteCarloSamplesUtils;

/**
* This class represents the entry point of implementation.
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/public class Main {

	/**
	 * represent the entry point method
	 * @param args[0] = mode ["all" or "any other value"]
	 * @param args[1] = source where playbooks is located
	 * @param args[2] = output folder where the results (BN or samples) are saved
	 * @param args[3] = playbookName 
	 * @param args[4] = playbookGoal
	 * @param args[5] = number of interactions (Monte Carlo algorithms to generate the samples)
	 */
	public static void main(String[] args) {
		String mode = args[0];
		String playbooksFolder = args[1];
		String outputFolder = args[2];
		int numberOfMCInteraction = Integer.parseInt(args[3]);
		boolean autoarrange = Boolean.parseBoolean(args[4]);
		String playbookName = args[5];
		String playbookGoal = args[6];
		

		if (mode.equals("all")) {
			runAllPlaybooks(playbooksFolder, outputFolder, numberOfMCInteraction, autoarrange);
		}

		else {
			runPlaybook(playbooksFolder, playbookName, playbookGoal, outputFolder, 
					numberOfMCInteraction,autoarrange);
		}

	}

	/**
	 * @param playbooksFolder = source where playbooks is located
	 * @param outputFolder = output folder where the results (BN or samples) are saved
	 * @param numberOfMCInteraction = number of interactions (Monte Carlo algorithms to generate the samples)
	 * @return true if all process works, or false if any problem happens
	 */
	public static boolean runAllPlaybooks(String playbooksFolder, String outputFolder, int numberOfMCInteraction, 
			boolean autoarrange) {
		MissionManager missionMan = new MissionManager();
		missionMan.loadPlaybooks(playbooksFolder);
		Hashtable<String, Playbook> pbDB = missionMan.getPlaybookDatabase();
		if (pbDB.isEmpty())
			return false;
		
		List<Playbook> pbDBList = new ArrayList<Playbook>(pbDB.values());
		List<String> errorL = Checker.checkPlaybookReport(pbDBList);
		if (errorL.size()>0)
			return false;
		
		for (int i=0; i<pbDBList.size();i++) {
			Playbook pb = pbDBList.get(i);
			for (Task task : pb.getTaskList()) {
				if (task.isGoalTask()) {
					String taskName = task.getName();
					ProbabilisticNetwork bn = BNUtils.generateBN(pb, taskName);
					if (bn==null)
						return false;
					
					boolean result = BNUtils.saveBN(outputFolder, taskName, bn, autoarrange);
					if (result==false)
						return result;
					
					result = MonteCarloSamplesUtils.generateSamples(bn, taskName, outputFolder, numberOfMCInteraction);
					if (result==false)
						return result;
				}
			}
		}
		
		
		
		return true;
	}

	/**
	 * @param playbooksFolder = source where playbooks is located
	 * @param playbookName = name of playbook
	 * @param playbookGoal - name of playbook goal
	 * @param outputFolder = output folder where the results (BN or samples) are saved
	 * @param numberOfMCInteraction = number of interactions (Monte Carlo algorithms to generate the samples)
	 * @return true if all process works, or false if any problem happens
	 */
	public static boolean runPlaybook(String playbooksFolder, String playbookName, String playbookGoal,
			String outputFolder, int numberOfMCInteraction, boolean autoarrange) {
		MissionManager missionMan = new MissionManager();
		missionMan.loadPlaybooks(playbooksFolder);
		Hashtable<String, Playbook> pbDB = missionMan.getPlaybookDatabase();
		if (pbDB.isEmpty())
			return false;
		
		List<Playbook> pbDBList = new ArrayList<Playbook>(pbDB.values());
		List<String> errorL = Checker.checkPlaybookReport(pbDBList);
		if (errorL.size()>0)
			return false;
		
		Playbook pb = missionMan.getPlaybook(playbookName);
		if (pb==null)
			return false;
		
		ProbabilisticNetwork bn = BNUtils.generateBN(pb, playbookGoal);
		if (bn==null)
			return false;
		
		boolean result = BNUtils.saveBN(outputFolder, playbookGoal, bn, autoarrange);
		if (result==false)
			return result;
		
		result = MonteCarloSamplesUtils.generateSamples(bn, playbookGoal, outputFolder, numberOfMCInteraction);
		return result;

	}

}
