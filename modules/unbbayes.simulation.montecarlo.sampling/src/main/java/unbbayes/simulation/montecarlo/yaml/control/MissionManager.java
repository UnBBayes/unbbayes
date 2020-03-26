package unbbayes.simulation.montecarlo.yaml.control;

import java.util.Hashtable;

import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.utils.parser.HTNParser;
/**
* This class is responsible to control works like a proxy between all classes in the 
* system.
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class MissionManager {
	
	private Hashtable<String, Playbook> pbDB;
	
	/**
	 * This method load a playbook using a folder passed by the user as a param
	 * 
	 * @param defines the source folder where the playbooks in yaml format is.
	 * @author Alexandre B Barreto (adebarro@gmu.edu)
	 */
	public void loadPlaybooks(String playbookFolder) {
		pbDB = HTNParser.loadYamlFile(playbookFolder);
	}
	
	
	/**
	 * @return the playbook database
	 */
	public Hashtable<String, Playbook> getPlaybookDatabase(){
		return pbDB;
	}
	
	/**
	 * @param name of playbook
	 * @return the correspondent Playbook or null with the playbook name does not exists in local database
	 */
	public Playbook getPlaybook(String name) {
		return pbDB.get(name);
	}
	
}
