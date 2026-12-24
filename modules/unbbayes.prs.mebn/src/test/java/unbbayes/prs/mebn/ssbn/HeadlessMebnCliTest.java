package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

/**
 * Issue #358: the command line of {@link HeadlessMebn}, and the research lead's point 6: the same model, findings and query give
 * bit-identical output (marginals written in full, clique sizes, hashes) in two fresh JVMs and in this one.
 */
public class HeadlessMebnCliTest {

	private static final String VEHICLES = "../../examples/mebn/VehicleIdentification/";
	private static final String STAR_TREK = "../../examples/mebn/StarTrek/";

	private static File input(String json) throws Exception {
		File f = File.createTempFile("headless-mebn", ".json");
		f.deleteOnExit();
		Files.write(f.toPath(), json.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	/** Runs the command line in this JVM: exit code and standard output. */
	private static String[] inProcess(String... args) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
		int code = HeadlessMebnCli.run(args, new PrintStream(out, true), new PrintStream(err, true));
		return new String[] { String.valueOf(code), new String(out.toByteArray(), StandardCharsets.UTF_8).trim() };
	}

	/** Runs the command line in a fresh JVM with this test's class path. */
	private static String[] freshJvm(String... args) throws Exception {
		List<String> cmd = new ArrayList<String>();
		cmd.add(new File(System.getProperty("java.home"), "bin/java").getPath());
		cmd.add("-cp");
		cmd.add(System.getProperty("java.class.path"));
		cmd.add(HeadlessMebnCli.class.getName());
		cmd.addAll(Arrays.asList(args));
		Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		byte[] out = readAll(p.getInputStream());
		assertTrue("fresh JVM finished", p.waitFor(120, TimeUnit.SECONDS));
		String text = new String(out, StandardCharsets.UTF_8).trim();
		// the JVM may print "Picked up JAVA_TOOL_OPTIONS" on standard error only; keep the last line of standard output
		String[] lines = text.split("\n");
		return new String[] { String.valueOf(p.exitValue()), lines[lines.length - 1].trim() };
	}

	private static byte[] readAll(java.io.InputStream in) throws Exception {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		byte[] buf = new byte[8192];
		for (int n; (n = in.read(buf)) > 0;) {
			b.write(buf, 0, n);
		}
		return b.toByteArray();
	}

	private static final String VEHICLE_CALL = "{\"findings\":[{\"node\":\"ImageTypeReport\",\"arguments\":[\"Rpt1\"],\"state\":\"Wheeled\"}],"
			+ "\"queries\":[{\"node\":\"ObjectType\",\"arguments\":[\"Obj1\"]},{\"node\":\"Speed\",\"arguments\":[\"Obj1\",\"T1\"]}]}";

	/** The command line gives what the API gives. */
	@Test
	public void cliMatchesTheApi() throws Exception {
		String[] r = inProcess("--model", VEHICLES + "VehicleIdentification.ubf", "--kb", VEHICLES + "VehicleIdentification.plm",
				"--input", input(VEHICLE_CALL).getPath(), "--double");
		assertEquals(r[1], "0", r[0]);
		HeadlessMebn.Model m = HeadlessMebn.load(new File(VEHICLES + "VehicleIdentification.ubf"), new File(VEHICLES + "VehicleIdentification.plm"));
		String api = HeadlessMebn.query(m, null,
				Arrays.asList(new HeadlessMebn.Finding("ImageTypeReport", new String[] { "Rpt1" }, "Wheeled")),
				Arrays.asList(new HeadlessMebn.Question("ObjectType", "Obj1"), new HeadlessMebn.Question("Speed", "Obj1", "T1")),
				new HeadlessMebn.Options().doublePosterior(true)).toJson();
		assertEquals(api, r[1]);
	}

	/** Errors come out as JSON with their code and exit code 2; a bad command line gives exit code 1. */
	@Test
	public void errors() throws Exception {
		String[] r = inProcess("--model", VEHICLES + "VehicleIdentification.ubf", "--input",
				input("{\"queries\":[{\"node\":\"ObjectType\",\"arguments\":[\"Obj9\"]}]}").getPath());
		assertEquals("2", r[0]);
		assertTrue(r[1], r[1].contains("\"code\":\"UNKNOWN_ENTITY\""));
		r = inProcess("--model", VEHICLES + "VehicleIdentification.ubf", "--input", input("{}").getPath());
		assertEquals("2", r[0]);
		assertTrue(r[1], r[1].contains("\"code\":\"BAD_INPUT\""));
		r = inProcess("--model", VEHICLES + "VehicleIdentification.ubf", "--input", input("not json").getPath());
		assertEquals("2", r[0]);
		assertTrue(r[1], r[1].contains("\"code\":\"BAD_INPUT\""));
		assertEquals("1", inProcess("--input")[0]);
		assertEquals("1", inProcess("--what")[0]);
	}

	/** Point 6 of the research lead: two fresh JVMs and this one give the same bytes, on both examples, with the double pass on. */
	@Test
	public void bitIdenticalAcrossFreshJvms() throws Exception {
		String vehicles = input(VEHICLE_CALL).getPath();
		String starTrek = input("{\"queries\":[{\"node\":\"OperatorSpecies\",\"arguments\":[\"ST1\"]},"
				+ "{\"node\":\"DangerToSelf\",\"arguments\":[\"ST1\",\"ST0\"]}]}").getPath();
		String[][] calls = {
				{ "--model", VEHICLES + "VehicleIdentification.ubf", "--kb", VEHICLES + "VehicleIdentification.plm", "--input", vehicles, "--double" },
				{ "--model", STAR_TREK + "StarTrek.ubf", "--kb", STAR_TREK + "KnowledgeBase_Situation1.plm", "--input", starTrek, "--double" } };
		// the four fresh JVMs do not depend on each other: start them together, and run this JVM's own pass
		// while they start up (#2684: JVM start-up was most of this test's 6.6 s)
		ExecutorService pool = Executors.newFixedThreadPool(calls.length * 2);
		try {
			List<Future<String[]>> fresh = new ArrayList<Future<String[]>>();
			for (final String[] call : calls) {
				for (int i = 0; i < 2; i++) {
					fresh.add(pool.submit(new Callable<String[]>() {
						public String[] call() throws Exception {
							return freshJvm(call);
						}
					}));
				}
			}
			for (int c = 0; c < calls.length; c++) {
				String[] here = inProcess(calls[c]);
				String[] first = fresh.get(2 * c).get();
				String[] second = fresh.get(2 * c + 1).get();
				assertEquals(first[1], "0", first[0]);
				assertEquals("two fresh JVMs", first[1], second[1]);
				assertEquals("fresh JVM and this one", first[1], here[1]);
			}
		} finally {
			pool.shutdownNow();
		}
	}

	/** --to-lpd2 (#3164): the copy has the scripts in LPD 2 and gives the same answer, and the model's own file is untouched. */
	@Test
	public void translatesTheScripts() throws Exception {
		File folder = Files.createTempDirectory("to-lpd2").toFile();
		File copy = new File(folder, "vehicles.ubf");
		File model = new File(VEHICLES + "VehicleIdentification.ubf");
		byte[] before = Files.readAllBytes(model.toPath());
		String[] call = { "--model", model.getPath(), "--kb", VEHICLES + "VehicleIdentification.plm", "--input", input(VEHICLE_CALL).getPath() };
		String[] translating = Arrays.copyOf(call, call.length + 2);
		translating[call.length] = "--to-lpd2";
		translating[call.length + 1] = copy.getPath();
		try {
			String[] r = inProcess(translating);
			assertEquals(r[1], "0", r[0]);
			org.json.JSONArray scripts = new org.json.JSONObject(r[1]).getJSONArray("scripts");
			int compared = 0;
			for (int i = 0; i < scripts.length(); i++) {
				org.json.JSONObject script = scripts.getJSONObject(i);
				assertTrue(script.toString(), script.getBoolean("translated"));
				compared += script.getInt("tablesCompared") > 0 ? 1 : 0;
				assertEquals(script.getString("script"),
						HeadlessMebn.load(copy).getMebn().getDomainResidentNode(script.getString("node")).getTableFunction());
			}
			assertTrue("compared: " + compared, compared > 3);
			org.junit.Assert.assertArrayEquals(before, Files.readAllBytes(model.toPath()));
			String[] old = inProcess(call);
			call[1] = copy.getPath();
			org.json.JSONArray expected = new org.json.JSONObject(old[1]).getJSONArray("answers");
			org.json.JSONArray answers = new org.json.JSONObject(inProcess(call)[1]).getJSONArray("answers");
			assertEquals(expected.length(), answers.length());
			for (int i = 0; i < expected.length(); i++) {
				org.json.JSONArray want = expected.getJSONObject(i).getJSONArray("marginals");
				for (int k = 0; k < want.length(); k++) {
					assertEquals(want.getDouble(k), answers.getJSONObject(i).getJSONArray("marginals").getDouble(k), 1e-6);
				}
			}
			assertEquals("it doesn't write over a file", "1", inProcess(translating)[0]);
		} finally {
			for (File file : folder.listFiles()) {
				file.delete();
			}
			folder.delete();
		}
	}
}
