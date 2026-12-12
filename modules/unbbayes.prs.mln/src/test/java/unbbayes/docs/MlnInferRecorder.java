package unbbayes.docs;

import java.io.File;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;

import tuffy.util.UIMan;
import unbbayes.prs.mln.DatabaseConfiguration;
import unbbayes.prs.mln.Janela;

/**
 * Records what Infer shows for the smoke example, run after run, into {@value #RECORD} (issue #511): the stored
 * Tuffy output that {@link MlnPageTest} checks the page's Infer tables against, so the page test needs no database.
 * <p>
 * Not a test: run it by hand, from the module's folder, with a PostgreSQL server set up as the MLN tutorial says
 * (the settings in {@code ~/.unbbayes/mln.properties}), e.g.
 * {@code mvn -q test-compile exec:java -Dexec.mainClass=unbbayes.docs.MlnInferRecorder -Dexec.classpathScope=test}
 * or from an IDE. It clicks Infer in an MLN window ({@link Janela}) with its defaults (Inference Type Dual), as a
 * reader does, {@value #RUNS} times, and writes each run's text from the Inference tab.
 */
public final class MlnInferRecorder {

	/** Where the runs go, from the module's folder. */
	static final String RECORD = "src/test/resources/unbbayes/docs/mln-smoke-infer-runs.txt";

	/** How many runs. */
	static final int RUNS = 10;

	/** Line that starts each run in the record. */
	static final String RUN_HEADER = "=== run ";

	private MlnInferRecorder() {
	}

	/**
	 * @param args not used
	 * @throws Exception if a run fails
	 */
	public static void main(String[] args) throws Exception {
		UIMan.setSilent(true);
		Janela window = new Janela();
		set(window, "MLNFile", "samples/smoke/prog.mln");
		set(window, "EvdFile", "samples/smoke/evidence.db");
		set(window, "QryFile", "samples/smoke/query.db");
		AbstractButton infer = (AbstractButton) get(window, "inferButton");
		JTextArea answer = (JTextArea) get(window, "jTAInfer");
		infer.setEnabled(true); // as the three Load buttons do
		File record = new File(RECORD);
		record.getParentFile().mkdirs();
		PrintWriter out = new PrintWriter(record, StandardCharsets.UTF_8.name());
		try {
			out.println("# What Infer shows in the MLN window (Inference Type Dual, Tuffy's defaults) for samples/smoke,");
			out.println("# " + RUNS + " runs, recorded by unbbayes.docs.MlnInferRecorder on "
					+ new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + " with the PostgreSQL server of "
					+ DatabaseConfiguration.userConfigurationFile().getName() + ". MlnPageTest reads it (#511).");
			for (int run = 1; run <= RUNS; run++) {
				infer.doClick();
				out.println(RUN_HEADER + run);
				out.println(answer.getText().trim());
			}
		} finally {
			out.close();
		}
		System.out.println("wrote " + record);
		System.exit(0);
	}

	private static void set(Object target, String name, Object value) throws Exception {
		Field field = Janela.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static Object get(Object target, String name) throws Exception {
		Field field = Janela.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(target);
	}
}
