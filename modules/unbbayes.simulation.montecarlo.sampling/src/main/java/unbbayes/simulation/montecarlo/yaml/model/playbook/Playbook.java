package unbbayes.simulation.montecarlo.yaml.model.playbook;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

/**
* This class represents the content of a Playbook in a HTN (format in YAML).
* A Playbook is composed by a set of Tasks, which needs to be performed to achieve its goal.
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class Playbook {
	private String name;
	private String fileName;
	private String domain;
	private Hashtable<String, Task> taskList;

	/**
	 * @param fileName name  of file which playbook is defined.
	 * @param name of Playbook 
	 * @param domain which playbooks is relate (ex.: air, maritime, land, space, cyber, etc.). 
	 */
	public Playbook(String fileName, String name, String domain) {
		this.name = name;
		this.fileName = fileName;
		this.domain=domain;
		taskList = new Hashtable<String, Task>();
	}

	/**
	 * @return the name of playbook
	 */
	public String getName() {
		return name;
	}

	/**
	 * @return the file name where playbook is defined
	 */
	public String getFileName() {
		return fileName;
	}
	
	/**
	 * @return the domain which playbook is related.
	 */
	public String getDomain() {
		return domain;
	}
	
	/**
	 * @return the subtasks defined to accomplish the goal of playbook in hashtable format 
	 */
	public Hashtable<String, Task> getTaskDB() {
		return taskList;
	}

	/**
	 * @return the subtasks defined to accomplish the goal of playbook in List format 
	 */
	public List<Task> getTaskList() {
		return new ArrayList<Task>(taskList.values());
	}

	/**
	 * @param taskName represents the name of subtask
	 * @param task is the subtasks that is required to be performed to accomplish the playbook goal 
	 */
	public void addTask(String taskName, Task task) {
		this.taskList.put(taskName, task);
	}

	/**
	 * @param taskName represents the name of subtask
	 * @return true if the Tasks exists in subtask database
	 */
	public boolean containsTask(String taskName) {
		return taskList.containsKey(taskName);
	}

	/**
	 * @param name represents the name of subtask
	 * @return a Tasks if exists in subtask database, or null if does not exist
	 */
	public Task getTask(String name) {
		return taskList.get(name);
	}

	/**
	 * @param taskName is the name of task which aims to update in the subtask database
	 * @param ntask is the new instance Task which aims to update  
	 * @return true if the update works well
	 */
	public boolean replaceTask(String taskName, Task ntask) {
		Task oldTask = this.taskList.get(taskName);
		return this.taskList.replace(taskName, oldTask, ntask);
	}

	/**
	 * @param pbDB represents the Playbook database
	 * @param taskName	represents the name of which aims to find if exists or not in the database
	 * @return the Task if exists in the database or null if is not exists.
	 */
	public static Task findTask(Hashtable<String, Playbook> pbDB, String taskName) {
		List<Playbook> pbList = new ArrayList<Playbook>(pbDB.values());
		for (int i = 0; i < pbList.size(); i++) {
			Playbook pb = pbList.get(i);
			if (pb.containsTask(taskName))
				return pb.getTask(taskName);
		}
		return null;
	}

}
