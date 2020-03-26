package unbbayes.simulation.montecarlo.yaml.utils.parser;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Hashtable;
import java.util.List;
import java.util.StringTokenizer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import unbbayes.simulation.montecarlo.yaml.model.scenarios.Actor;
import unbbayes.simulation.montecarlo.yaml.model.scenarios.IExeElement;
import unbbayes.simulation.montecarlo.yaml.model.scenarios.Location;
import unbbayes.simulation.montecarlo.yaml.model.scenarios.Region;

public class ExerciseParser {
	
	public static Hashtable<String, IExeElement> loadExerciseDB(String initialScenarioFile,
			String blueTeamInfo, String redTeamInfo, String otherTeamInfo){
		Hashtable<String, IExeElement> exeDB = loadActorList(initialScenarioFile);
		loadParams(blueTeamInfo, exeDB, "BlueTeam");
		loadParams(redTeamInfo, exeDB, "RedTeam");
		loadParams(otherTeamInfo, exeDB, "OtherTeam");
		return exeDB; 
	}

	private static Hashtable<String, IExeElement> loadActorList(String filePath) {
		Hashtable<String, IExeElement> actorL = new Hashtable<String, IExeElement>();
		try {
			File file = new File(filePath);
			FileInputStream fis = null;
			fis = new FileInputStream(file);
			Reader in = new InputStreamReader(fis);
			Iterable<CSVRecord> records;

			records = CSVFormat.EXCEL.parse(in);

			int i = 0;
			for (CSVRecord record : records) {
				if (i == 0)
					i++;
				else {
					// Actor UUID,Name,Type,Domain,Consumer?,Supplier?,VL Command
					// Authority,Instantiate?,Notes
					String uuid = record.get(0);
					if ((uuid.contains("#") == false)) {
						String name = record.get(1);
						String type = record.get(2);
						String domain = record.get(3);
						Actor actor = new Actor(uuid, name);
						actor.setDomain(domain);
						actor.setType(type);
						if (uuid.equals("") == false)
							actorL.put(uuid, actor);

					}
				}
			}
		} catch (IOException e) {
			e.printStackTrace();
		}

		return actorL;
	}

	private static void loadParams(String filePath, Hashtable<String, IExeElement> exeDB, String team) {
		try {
			List<String> allLines = Files.readAllLines(Paths.get(filePath));
			for (String line : allLines) {
				int id = 0;
				// (type Region1 RectangleArea)
				// triple (JF01 up:location 32.3,-119.2)
				// remove triple keyword
				String[] result = null;
				IExeElement elem = null;
				if (line.equals("") == false) {
					if (line.contains("triple")) {
						result = parseTriple(line);
						String entityID = result[0];
						String property = result[1];
						String value = result[2];

						elem = exeDB.get(entityID);
						if (elem == null) {
							elem = new Actor(entityID, entityID);
							((Actor) elem).setTeam(team);
						}

						Location loc = ((Actor) elem).getLocation();
						if (loc == null) {
							loc = new Location(Integer.toString(id));
							id++;
						}

						if (property.contains("location")) {
							int returned = loc.setLocation(value);
							if (returned == -1) {
								loc = new Location(value);
								loc.setOrbitalParams(true);
							}

							((Actor) elem).setLocation(loc);
							((Actor) elem).setTeam(team);
						}

						else if (property.contains("altitude")) {
							loc.setAltitude(value);
							((Actor) elem).setLocation(loc);
							((Actor) elem).setTeam(team);
						}

						else if (property.contains("orbitalParams")) {
							loc = new Location(value);
							loc.setOrbitalParams(true);
							((Actor) elem).setLocation(loc);
							((Actor) elem).setTeam(team);
						}

						else if (property.contains("condition")) {
							((Actor) elem).setAvailable(value);
							;
							((Actor) elem).setTeam(team);
						}

						exeDB.put(entityID, elem);

					} else {
						result = parseNoTriple(line);

						String property = result[0];
						String entityID = result[1];
						String value = result[2];

						if (property.contains("type")) {
							elem = exeDB.get(entityID);

							if (value.contains("Area")) {
								if (elem == null) {
									Region region = new Region(entityID);
									exeDB.put(entityID, region);
								}
							}

							else {
								if (elem == null) {
									elem = new Actor(entityID, entityID);

								}
								((Actor) elem).setType(value);
								((Actor) elem).setTeam(team);
								exeDB.put(entityID, elem);

							}

						}

						else if (property.contains("location")) {
							elem = exeDB.get(entityID);

							if (elem == null) {
								elem = new Actor(entityID, entityID);
							}

							Location loc = ((Actor) elem).getLocation();
							if (loc == null) {
								loc = new Location(Integer.toString(id));
								id++;
							}
							int returned = loc.setLocation(value);
							if (returned == -1) {
								loc = new Location(value);
							}

							((Actor) elem).setLocation(loc);
							((Actor) elem).setTeam(team);

							exeDB.put(entityID, elem);

						}

						else {
							elem = exeDB.get(entityID);
							if (elem == null) {
								elem = new Actor(entityID, entityID);
							}
							((Region) elem).setDimension(Integer.toString(id), property, value);
							// ((Actor) elem).setTeam(team);
							exeDB.put(entityID, elem);
						}

					}

				}
			}

		} catch (IOException e) {
			e.printStackTrace();
		}

	}

	private static String[] parseTriple(String line) {
		// triple (JF01 up:location 32.3,-119.2)
		String tripleLine = line.replace("triple ", "");

		String triple[] = new String[3];
		StringTokenizer str = new StringTokenizer(tripleLine, "(");
		String value = str.nextToken();
		str = new StringTokenizer(value, ")");
		value = str.nextToken();
		str = new StringTokenizer(value, " ");

		String elemID = str.nextToken();
		String property = str.nextToken();
		value = str.nextToken();

		triple[0] = elemID;
		triple[1] = property;
		triple[2] = value;

		return triple;

	}

	private static String[] parseNoTriple(String line) {
		String triple[] = new String[3];
		StringTokenizer str = new StringTokenizer(line, "(");
		String value = str.nextToken();
		str = new StringTokenizer(value, ")");
		value = str.nextToken();
		str = new StringTokenizer(value, " ");

		String property = str.nextToken();
		String elemID = str.nextToken();
		value = str.nextToken();

		triple[0] = property;
		triple[1] = elemID;
		triple[2] = value;

		return triple;
	}

}
