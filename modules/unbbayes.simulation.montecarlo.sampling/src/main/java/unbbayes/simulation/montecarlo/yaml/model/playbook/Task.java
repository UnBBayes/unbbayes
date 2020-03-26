package unbbayes.simulation.montecarlo.yaml.model.playbook;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;

/**
* This class represents a Task which compound a Playbook.
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class Task {

	private String name;
	private String description;
	private String uri;
	
	private boolean goalTask=false;

	private List<?> parameters;
	private List<?> resources;
	private List<?> capabilities;
	private List<?> preconditions;
	private List<?> properties;
	private List<?> effects;


	private Map<?, ?> subtasks;

	private Hashtable<String, String> nameMap;

	private String subtaskType;

	private List<Task> subtasksT;

	protected List<Task> parentTasks;

	private boolean taskDefined = false;
	
	private String domain;

	/**
	 * @param name defines the name of task
	 * @param description defines a description uses to explain about the task
	 * @param domain defines the domain where this task is related
	 */
	public Task(String name, String description, String domain) {
		this.name = name;
		this.domain=domain;

		if (description != null)
			this.description = description;
		else
			this.description = "";

		this.parameters = new ArrayList<String>();
		this.resources = new ArrayList<String>();
		this.capabilities = new ArrayList<String>();
		this.preconditions = new ArrayList<String>();
		this.properties = new ArrayList<String>();
		this.effects = new ArrayList<String>();

		this.nameMap = new Hashtable<String, String>();

		this.subtasksT = new ArrayList<Task>();
		this.parentTasks = new ArrayList<Task>();

	}

	/**
	 * @return the domain of playbook
	 */
	public String getDomain() {
		return this.domain;
	}
	
	/**
	 * @return return true if task is completely defined
	 */
	public boolean isTaskdefined() {
		return taskDefined;
	}

	/**
	 * @param isdefined defines if task is completely defined
	 */
	public void setIsTaskDefined(boolean isdefined) {
		this.taskDefined = isdefined;
	}

	/**
	 * @param name is the name of Task
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return the URI of task
	 */
	public String getUri() {
		return uri;
	}

	/**
	 * @param uri defines the URI of Task
	 */
	public void setUri(String uri) {
		this.uri = uri;
	}

	/**
	 * @return the description of Task
	 */
	public String getDescription() {
		return description;
	}

	/**
	 * @return the name of task
	 */
	public String getName() {
		return name;
	}
	
	/**
	 * @return a list of parameters (@see HTN definition) that compounds a Task 
	 */
	public List<?> getParameters() {
		return parameters;
	}

	/**
	 * @param parameters a list of parameters (@see HTN definition) that compounds a Task
	 */
	public void setParameters(List<?> parameters) {
		this.parameters = parameters;
	}

	/**
	 * @param key
	 * @param map
	 */
	public void addNMap(String key, String map) {
		this.nameMap.put(key, map);
	}

	/**
	 * @param key
	 * @return
	 */
	public String getNMap(String key) {
		return this.nameMap.get(key);
	}

	/**
	 * @return a hashtables which contains a set of names (alias) related with the current Task
	 */
	public Hashtable<String, String> getNameMap() {
		return nameMap;
	}

	/**
	 * @param nameMap defines a set of alias related with Task
	 */
	public void setNameMap(Hashtable<String, String> nameMap) {
		this.nameMap = nameMap;
	}

	/**
	 * @return a list of capabilities of Task (@see HTN definition).
	 */
	public List<?> getCapabilities() {
		return capabilities;
	}

	/**
	 * @param capabilities defines a list of capabilities of Task (@see HTN definition).
	 */
	public void setCapabilities(List<?> capabilities) {
		this.capabilities = capabilities;
	}

	/**
	 * @return a list of preconditions of Task (@see HTN definition).
	 */
	public List<?> getPreconditions() {
		return preconditions;
	}

	/**
	 * @param preconditions defines a list that contains a set of preconditions of Task (@see HTN definition).
	 */
	public void setPreconditions(List<?> preconditions) {
		this.preconditions = preconditions;
	}

	/**
	 * @return a list of properties of Task (@see HTN definition).
	 */
	public List<?> getProperties() {
		return properties;
	}

	/**
	 * @param properties represents a list of properties of Task (@see HTN definition).
	 */
	public void setProperties(List<?> properties) {
		this.properties = properties;
	}

	/**
	 * @return list of effects of Task (@see HTN definition).
	 */
	public List<?> getEffects() {
		return effects;
	}

	/**
	 * @param effects defines a list of effects of Task (@see HTN definition).
	 */
	public void setEffects(List<?> effects) {
		this.effects = effects;
	}

	/**
	 * @return a  list of resources of Task (@see HTN definition).
	 */
	public List<?> getResources() {
		return resources;
	}

	/**
	 * @param resources defines a list of effects of Task (@see HTN definition).
	 */
	public void setResources(List<?> resources) {
		this.resources = resources;
	}

	/**
	 * @return a map with the subtasks in no structure format (@see HTN definition)
	 */
	public Map<?, ?> getSubtasks() {
		return subtasks;
	}

	/**
	 * @param subtasks set a map with the subtasks in no structure format (@see HTN definition)
	 */
	public void setSubtasks(Map<?, ?> subtasks) {
		this.subtasks = subtasks;
	}

	/**
	 * @param task defines a subtasks
	 */
	public void addSubTask(Task task) {
		this.subtasksT.add(task);
	}

	/**
	 * @return a list of subtasks 
	 */
	public List<Task> getSubTasksList() {
		return this.subtasksT;
	}

	/**
	 * @param type defines the type of subtasks is (Ex.: sequential, parallel, etc.)
	 */
	public void setSubtaskType(String type) {
		this.subtaskType = type;
	}

	/**
	 * @return the type of subtasks is (Ex.: sequential, parallel, etc.)
	 */
	public String getSubtaskType() {
		return this.subtaskType;
	}

	

	/**
	 * @return true if task is a goal achievement task
	 */
	public boolean isGoalTask() {
		return goalTask;
	}

	/**
	 * @param goalTask defines a task is a goal achievement task
	 */
	public void setGoalTask(boolean goalTask) {
		this.goalTask = goalTask;
	}

	
}
