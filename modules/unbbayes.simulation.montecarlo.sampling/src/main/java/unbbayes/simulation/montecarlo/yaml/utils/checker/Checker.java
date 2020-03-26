package unbbayes.simulation.montecarlo.yaml.utils.checker;

import java.util.ArrayList;
import java.util.List;

import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Task;

/**
* This class is responsible to receive a Playbook 
* and check if exists any inconsistency and missing in its definition.
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/public class Checker {
	
	/**
	 * @param pbDB list of playbooks that wants to check
	 * @return a list of errors founded in the list passed
	 */
	public static List<String> checkPlaybookReport(List<Playbook>pbDB) {
		List<String> errorL = new ArrayList<String>();
		
		for (int i=0; i<pbDB.size();i++) {
			Playbook pb = pbDB.get(i);
			String pbName = pb.getName();
			String fileName = pb.getFileName();
			
			System.out.println("Playbook "+pbName+ " domain = "+pb.getDomain()+ " src="+fileName);
			List<Task> taskL = pb.getTaskList();
			for (int j=0; j<taskL.size();j++) {
				Task task = taskL.get(j);
				List<Task> subtaskL = task.getSubTasksList();
				if (task.isTaskdefined()) {
					if (subtaskL.size()==0) {
						System.out.println("\t - "+task.getName()+" is defined = "+task.isTaskdefined()+" domain = "+task.getDomain()+ " and does not have subtasks");
					}
					
					else {
						System.out.println("\t - "+task.getName()+" is defined = "+task.isTaskdefined()+" domain = "+task.getDomain()+  " and it is this subtask list:");
					}
				}
				else {
					String errors = task.getName()+" is defined = "+task.isTaskdefined();
					errorL.add(errors);
					System.out.println("\t - "+task.getName()+" domain = "+task.getDomain()+  " is not defined");
				}
				
				if (subtaskL!=null) {
					for (int z=0; z<subtaskL.size(); z++) {
						Task ntask = subtaskL.get(z);
						if (ntask.isTaskdefined()==false) {
							String errors = task.getName()+" is defined = "+task.isTaskdefined();
							errorL.add(errors);
						}
						System.out.println("\t\t\t * "+ ntask.getName()+ " is defined = "+ntask.isTaskdefined()+" domain = "+ntask.getDomain() );
					}	
				}
				
				
			}
		}
		
		System.out.println("*********************************************");
		
		return errorL;
		
	}
	
		
	
}
