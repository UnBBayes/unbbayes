package unbbayes.simulation.montecarlo.yaml.utils.parser;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.esotericsoftware.yamlbeans.YamlException;
import com.esotericsoftware.yamlbeans.YamlReader;

import unbbayes.simulation.montecarlo.yaml.model.playbook.Playbook;
import unbbayes.simulation.montecarlo.yaml.model.playbook.Task;
import unbbayes.simulation.montecarlo.yaml.utils.tools.StringUtils;

/**
* This class is responsible to parse a HTN file received in yaml format 
* and transform it in a Playbook concept (class).
* 
* 
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/public class HTNParser {
	
	public static String[] DOMAIN_VAR = {"air","maritime","space", "cyber"," all"};

	/**
	 * 
	 * load the Playbooks from a set of yaml files 
	 * @param missionFolder => source folder where the playbooks is defined using yaml format
	 * @return a hashtable with the playbooks
	 */
	public static Hashtable<String, Playbook> loadYamlFile(String missionFolder) {
		Hashtable<String, Playbook> pbDB = new Hashtable<String, Playbook>();

		List<String> yamlFileNameList = loadListOfYamlFile(missionFolder);

		for (int i = 0; i < yamlFileNameList.size(); i++) {
			String fileName = yamlFileNameList.get(i);
			Playbook pb = parserYamlFile(fileName);
			pbDB.put(pb.getName(), pb);
		}

		List<Playbook> pbList = new ArrayList<Playbook>(pbDB.values());

		for (int i = 0; i < pbList.size(); i++) {
			Playbook pb = pbList.get(i);
			// System.out.println(pb.getFileName());
			List<Task> taskL = pb.getTaskList();
			for (int j = 0; j < taskL.size(); j++) {
				Task task = taskL.get(j);
				adjustSubTask(task, pb, pbDB);
			}
		}

		return pbDB;
	}

	/**
	 * It is a helpe method used to adjust the Task structured, looking for the subtasks.
	 * This method build the task list (== subtasks).
	 * @param task - Task which I want to see that exists more information
	 * @param pb - Playbook database
	 * @param pbDB - Playbook where task is first defined
	 */
	private static void adjustSubTask(Task task, Playbook pb, Hashtable<String, Playbook> pbDB) {
		Map<?, ?> subtasks = task.getSubtasks();
		if ((subtasks == null)) {
			return;
		}

		if ((subtasks.size() <= 0))
			return;

		Set<?> subtasksSet = subtasks.entrySet();
		
		// Obtaining an iterator for the entry set
		Iterator<?> it = subtasksSet.iterator();

		String ordering = null;

		while (it.hasNext()) {
			@SuppressWarnings("rawtypes")
			Map.Entry me = (Map.Entry) it.next();
			String key = (String) me.getKey();
			if (key.equals("ordering")) {
				ordering = (String) me.getValue();
				task.setSubtaskType(ordering);
			}

			else if (key.equals("tasks")) {
				Task ntask = null;
				List<?> taskList = (List<?>) me.getValue();
				for (int i = 0; i < taskList.size(); i++) {
					Map<?, ?> taskMap = (Map<?, ?>) taskList.get(i);
					String taskName = (String) taskMap.get("name");
					// System.out.println(taskName);

					boolean hasTask = pb.containsTask(taskName);
					if (hasTask) {
						ntask = pb.getTask(taskName);
					}

					else {
						String completeTaskName[] = StringUtils.separateNameURI(taskName);
						if (completeTaskName.length == 2) {
							// has parent
							Playbook parentPB = pbDB.get(completeTaskName[0] + ".yaml");
							if (parentPB == null) {
								ntask = Playbook.findTask(pbDB, completeTaskName[1]);
							} else {
								ntask = parentPB.getTask(completeTaskName[1]);
							}

							if (ntask == null) {
								ntask = new Task(taskName, "", pb.getDomain());
								ntask.setIsTaskDefined(false);
							}
						}
					}
					task.addSubTask(ntask);
				}

			}
		}
	}

	/**
	 * Method responsible to parse yaml file and return a Playbook
	 * @param fileName where the Playbook is defined
	 * @return a Playbook with the information that exists in the yaml file.
	 */
	private static Playbook parserYamlFile(String fileName) {
		List<Map<?, ?>> yamlObjL = converterYamlFile(fileName);

		String pbName = StringUtils.getFileName(fileName);
		String pbName_without_type = StringUtils.removeTypeFile(pbName, "yaml");
		String domain = checkDomain(pbName_without_type);
		
		Playbook pb = new Playbook(fileName, pbName, domain);

		for (int i = 0; i < yamlObjL.size(); i++) {
			Map<?, ?> yamlObj = yamlObjL.get(i);
			Task task = converterTask(yamlObj, fileName, domain);
			String taskName = task.getName();
			task.setName(taskName);
			if (i==0)
				task.setGoalTask(true);
			pb.addTask(taskName, task);
		}

		return pb;
	}

	/**
	 * It is a help method that build a temp structure of yaml file
	 * @param yamlFileName name of yaml file
	 * @return a list of components which exits in the yaml file
	 */
	private static List<Map<?, ?>> converterYamlFile(String yamlFileName) {
		List<Map<?, ?>> objMap = new ArrayList<Map<?, ?>>();
		Map<?, ?> yamlObj = null;
		try {
			YamlReader reader = new YamlReader(new FileReader(yamlFileName));
			while (true) {
				yamlObj = (Map<?, ?>) reader.read();
				objMap.add(yamlObj);
				if (yamlObj == null)
					break;
			}
		} catch (FileNotFoundException | YamlException e) {
			e.printStackTrace();
		}

		// clean
		objMap.remove(objMap.size() - 1);

		return objMap;
	}

	/**
	 * Help method that transform the Task formated in a temp format to the final format
	 * @param yamlObj set of generic objects that exists in the yaml file
	 * @param srcFileName	source folder where the yaml files is
	 * @param domain related with the Task
	 * @return a Task or null with some problems in the conversion helps.
	 */
	private static Task converterTask(Map<?, ?> yamlObj, String srcFileName, String domain) {
		Task task = null;
		String name = (String) yamlObj.get("name");

		String description = (String) yamlObj.get("description");
		if (description == null)
			description = "";

		task = new Task(name, description,domain);

		String uri = (String) yamlObj.get("uri");
		if (uri != null)
			task.setUri(uri);

		Object parameters = yamlObj.get("parameters");
		if (parameters != null) {
			if (parameters.equals("") == false) {
				List<?> parametersL = (List<?>) parameters;
				task.setParameters(parametersL);
			}
		}

		Object resources = yamlObj.get("resources");
		if (resources != null) {
			if (resources.equals("") == false) {
				List<?> resourcesL = (List<?>) resources;
				task.setResources(resourcesL);
			}
		}

		Object resourceCapabilities = yamlObj.get("resourceCapabilities");
		if (resourceCapabilities != null) {
			if (resourceCapabilities.equals("") == false) {
				List<?> resourceCapabilitiesL = (List<?>) resourceCapabilities;
				task.setCapabilities(resourceCapabilitiesL);
			}
		}

		Object preconditions = yamlObj.get("preconditions");
		if (preconditions != null) {
			if (preconditions.equals("") == false) {
				List<?> preconditionsL = (List<?>) preconditions;
				task.setPreconditions(preconditionsL);
			}
		}

		Object properties = yamlObj.get("properties");
		if (properties != null) {
			if (properties.equals("") == false) {
				List<?> propertiesL = (List<?>) properties;
				task.setProperties(propertiesL);
			}
		}
		Object effects = yamlObj.get("effects");
		if (effects != null) {
			if (effects.equals("") == false) {
				List<?> effectsL = (List<?>) effects;
				task.setEffects(effectsL);
			}
		}

		Object subtasks = yamlObj.get("subtasks");
		if (subtasks != null) {
			if (subtasks.equals("") == false) {
				Map<?, ?> subtasksMap = (Map<?, ?>) subtasks;
				task.setSubtasks(subtasksMap);
			}
		}

		Object namemap = yamlObj.get("nameMap");
		if (namemap != null) {
			if (namemap.equals("") == false) {
				Map<?, ?> nMap = (Map<?, ?>) namemap;
				// Getting a Set of Key-value pairs
				Set<?> nmapSet = nMap.entrySet();
				// Obtaining an iterator for the entry set
				Iterator<?> it = nmapSet.iterator();
				while (it.hasNext()) {
					@SuppressWarnings("rawtypes")
					Map.Entry me = (Map.Entry) it.next();
					String key = (String) me.getKey();
					String value = (String) me.getValue();
					task.addNMap(key, value);
				}
			}
		}

		task.setIsTaskDefined(true);

		return task;
	}

	/**
	 * @param yamlFolder - folder where the yaml files is
	 * @return a list of name of files that exists in source folder
	 */
	public static List<String> loadListOfYamlFile(String yamlFolder) {
		List<String> yamFileNameList = new ArrayList<String>();
		File folder = new File(yamlFolder);
		String pattern = ".*\\.yaml";

		for (final File f : folder.listFiles()) {
			if (f.isFile()) {
				if (f.getName().matches(pattern)) {
					yamFileNameList.add(f.getAbsolutePath());
				}
			}
		}
		return yamFileNameList;

	}
	
	/**
	 * @param value defines a name to be check if is a possible domain or not
	 * @return the correct name of domain
	 */
	private static String checkDomain (String value) {
		for (int i=0; i<DOMAIN_VAR.length;i++) {
			String domain_param = DOMAIN_VAR[i];
			boolean isDomain = value.contains(domain_param);
			if (isDomain)
				return DOMAIN_VAR[i];
		}
		
		return "all";
	}

}
