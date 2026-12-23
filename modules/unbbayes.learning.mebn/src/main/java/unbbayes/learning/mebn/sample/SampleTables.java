package unbbayes.learning.mebn.sample;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Samples relational tables from an MTheory and a population, headless (#1911):
 *
 * <pre>
 * java -cp ... unbbayes.learning.mebn.sample.SampleTables MTHEORY.ubf POPULATION.json SEED WORLDS OUT
 * </pre>
 *
 * UnBBayes grounds the whole MTheory for the population ({@link Grounder}), {@link ForwardSampler} draws {@code WORLDS} worlds from the seed,
 * and {@link TableWriter} writes them into {@code OUT}. Two more files go there:
 * <ul>
 * <li>{@code sample.json}, the run record: the inputs' SHA-256, the seed, the number of worlds, the ground network's size and the given
 * relations that no ground node holds (harmless when no context reads them, and reported so that any other miss is seen). It depends only on
 * the inputs, like every other file of the folder;</li>
 * <li>{@code cost.json}: the time taken and the JVM's peak heap (#1841). These change from run to run, so they are kept apart.</li>
 * </ul>
 * Exit status: 0 written, 2 bad arguments or input, 3 a file could not be written.
 */
public final class SampleTables {

	private SampleTables() {
	}

	/**
	 * Runs the command.
	 *
	 * @param args MTHEORY POPULATION SEED WORLDS OUT
	 */
	public static void main(String[] args) {
		System.exit(run(args));
	}

	/**
	 * The command without {@link System#exit}, for tests.
	 *
	 * @param args MTHEORY POPULATION SEED WORLDS OUT
	 * @return the exit status
	 */
	static int run(String[] args) {
		if (args.length != 5) {
			System.err.println("usage: SampleTables MTHEORY.ubf POPULATION.json SEED WORLDS OUT");
			return 2;
		}
		long start = System.nanoTime();
		File mtheory = new File(args[0]);
		File populationFile = new File(args[1]);
		File out = new File(args[4]);
		long seed;
		int worlds;
		Population population;
		MultiEntityBayesianNetwork mebn;
		GroundWorld ground;
		Map<String, String> given;
		List<Map<String, String>> sampled;
		try {
			seed = Long.parseLong(args[2]);
			worlds = Integer.parseInt(args[3]);
			if (worlds < 1) {
				throw new IllegalArgumentException("WORLDS must be at least 1");
			}
			population = Population.fromJson(new JSONObject(new String(Files.readAllBytes(populationFile.toPath()), StandardCharsets.UTF_8)));
			mebn = UbfIO.getInstance().loadMebn(mtheory.getCanonicalFile());
			ground = Grounder.groundWorld(mebn, population);
			given = Grounder.givenStates(ground, population);
			sampled = ForwardSampler.sample(ground.getNetwork(), given, seed, worlds);
		} catch (Exception e) {
			System.err.println("SampleTables: " + e.getMessage());
			return 2;
		}
		try {
			TableWriter.write(ground, population, sampled, given, out);
			JSONObject record = new JSONObject();
			record.put("mtheory", mtheory.getName());
			record.put("mtheory_sha256", sha256(mtheory));
			record.put("population_sha256", sha256(populationFile));
			record.put("seed", seed);
			record.put("worlds", worlds);
			record.put("ground_nodes", ground.getNetwork().getNodes().size());
			record.put("sampled_nodes", TableWriter.sampledNodes(ground.getNetwork(), given).size());
			record.put("ungrounded_given", Grounder.ungrounded(ground, population));
			Files.write(new File(out, "sample.json").toPath(), (record.toString(2) + "\n").getBytes(StandardCharsets.UTF_8));
			JSONObject cost = new JSONObject();
			cost.put("seconds", Double.parseDouble(String.format(Locale.ROOT, "%.3f", (System.nanoTime() - start) / 1e9)));
			cost.put("peak_heap_mb", Double.parseDouble(String.format(Locale.ROOT, "%.1f", peakHeapBytes() / 1048576.0)));
			Files.write(new File(out, "cost.json").toPath(), (cost.toString(2) + "\n").getBytes(StandardCharsets.UTF_8));
		} catch (IllegalArgumentException | IllegalStateException e) {
			System.err.println("SampleTables: " + e.getMessage());
			return 2;
		} catch (Exception e) {
			System.err.println("SampleTables: cannot write " + out + ": " + e.getMessage());
			return 3;
		}
		return 0;
	}

	/** The sum of the heap pools' peak usage since the JVM started: an upper bound of what the run held at once. */
	static long peakHeapBytes() {
		long sum = 0;
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP && pool.getPeakUsage() != null) {
				sum += pool.getPeakUsage().getUsed();
			}
		}
		return sum;
	}

	/** The SHA-256 of a file, in hexadecimal. */
	static String sha256(File file) throws Exception {
		byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file.toPath()));
		StringBuilder b = new StringBuilder();
		for (byte x : digest) {
			b.append(String.format("%02x", x & 0xff));
		}
		return b.toString();
	}
}
