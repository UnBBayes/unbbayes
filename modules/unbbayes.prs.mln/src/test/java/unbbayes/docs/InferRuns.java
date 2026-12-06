package unbbayes.docs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The stored text of several Infer runs on the smoke example ({@link MlnInferRecorder}), read back (issue #511):
 * per run, who smokes in the MAP answer and Tuffy's marginal estimate (in percent) for each person it lists.
 */
final class InferRuns {

	private static final Pattern MAP_ATOM = Pattern.compile("^Smokes\\(\"(\\w+)\"\\)$");
	private static final Pattern MARGINAL = Pattern.compile("^(\\d+(?:\\.\\d+)?)%\\s+Smokes\\(\"(\\w+)\"\\)$");

	private final List<Set<String>> mapSmokers = new ArrayList<Set<String>>();
	private final List<Map<String, Double>> marginals = new ArrayList<Map<String, Double>>();

	/**
	 * @param record the stored runs
	 * @return them, read
	 * @throws IOException if the file can't be read
	 */
	static InferRuns read(File record) throws IOException {
		InferRuns runs = new InferRuns();
		boolean inMarginals = false;
		for (String raw : Files.readAllLines(record.toPath(), StandardCharsets.UTF_8)) {
			String line = raw.trim();
			if (line.startsWith(MlnInferRecorder.RUN_HEADER.trim())) {
				runs.mapSmokers.add(new HashSet<String>());
				runs.marginals.add(new HashMap<String, Double>());
				inMarginals = false;
			} else if (line.equals("Marginal:")) {
				inMarginals = true;
			} else if (!runs.mapSmokers.isEmpty()) {
				Matcher map = MAP_ATOM.matcher(line);
				Matcher marginal = MARGINAL.matcher(line);
				if (!inMarginals && map.matches()) {
					runs.mapSmokers.get(runs.mapSmokers.size() - 1).add(map.group(1));
				} else if (inMarginals && marginal.matches()) {
					runs.marginals.get(runs.marginals.size() - 1).put(marginal.group(2),
							Double.valueOf(marginal.group(1)));
				}
			}
		}
		return runs;
	}

	/** @return how many runs */
	int count() {
		return mapSmokers.size();
	}

	/** @return in how many runs the MAP answer says that this person smokes ({@code smokes}) or doesn't */
	int mapAgrees(String person, boolean smokes) {
		int n = 0;
		for (Set<String> smokers : mapSmokers) {
			if (smokers.contains(person) == smokes) {
				n++;
			}
		}
		return n;
	}

	/** @return Tuffy's estimates (percent) that this person smokes, one per run that lists the person */
	List<Double> marginals(String person) {
		List<Double> found = new ArrayList<Double>();
		for (Map<String, Double> run : marginals) {
			if (run.containsKey(person)) {
				found.add(run.get(person));
			}
		}
		return found;
	}
}
