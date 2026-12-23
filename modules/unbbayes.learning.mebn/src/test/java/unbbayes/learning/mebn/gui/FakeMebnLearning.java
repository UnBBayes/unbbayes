package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/**
 * A fake {@code mebn-learning} for the plug-in's tests (#2582, Uber TL's condition 4): it echoes its arguments and
 * behaves as its first argument says, then reads the e2e arguments that follow it.
 * <ul>
 * <li>{@code ok}: writes original.ubf, learned/learned.ubf and report.md into --out, exit 0. With the system
 * properties {@code fake.original} and {@code fake.learned} it copies those files; else it writes placeholders.</li>
 * <li>{@code fail}: a line on standard error, exit 3.</li>
 * <li>{@code partial}: writes only original.ubf, exit 0.</li>
 * <li>{@code tree}: starts a child JVM ({@code sleep}), prints both process ids, then waits.</li>
 * <li>{@code sleep}: prints its process id and waits.</li>
 * </ul>
 */
public final class FakeMebnLearning {

	private FakeMebnLearning() {
	}

	public static void main(String[] args) throws Exception {
		String mode = args[0];
		String[] rest = Arrays.copyOfRange(args, 1, args.length);
		System.out.println("fake mebn-learning " + String.join(" ", rest));
		System.out.flush();
		if ("sleep".equals(mode)) {
			System.out.println("pid " + pid());
			System.out.flush();
			Thread.sleep(600000L);
			return;
		}
		if ("tree".equals(mode)) {
			ProcessBuilder pb = new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
					FakeMebnLearning.class.getName(), "sleep");
			pb.redirectErrorStream(true);
			pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
			pb.start();
			System.out.println("parent " + pid());
			System.out.flush();
			Thread.sleep(600000L);
			return;
		}
		File out = new File(arg(rest, "--out"));
		if ("fail".equals(mode)) {
			System.err.println("error: the fake failed on purpose");
			System.exit(3);
		}
		out.mkdirs();
		write(new File(out, "original.ubf"), System.getProperty("fake.original"), "original");
		if ("partial".equals(mode)) {
			System.exit(0);
		}
		File learned = new File(out, "learned");
		learned.mkdirs();
		write(new File(learned, "learned.ubf"), System.getProperty("fake.learned"), "learned");
		write(new File(out, "report.md"), System.getProperty("fake.report"),
				"# Comparison report\n\n| arcs | in both |\n|---|---|\n| 3 | 3 |\n");
		System.out.println("wrote " + out);
		System.exit(0);
	}

	static String java() {
		return new File(new File(System.getProperty("java.home"), "bin"), "java").getPath();
	}

	private static String pid() {
		String name = ManagementFactory.getRuntimeMXBean().getName();
		return name.substring(0, name.indexOf('@'));
	}

	private static String arg(String[] args, String flag) {
		for (int i = 0; i + 1 < args.length; i++) {
			if (flag.equals(args[i])) {
				return args[i + 1];
			}
		}
		throw new IllegalArgumentException("missing " + flag);
	}

	private static void write(File to, String copyFrom, String text) throws IOException {
		if (copyFrom != null) {
			Files.copy(new File(copyFrom).toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
			return;
		}
		OutputStream os = new FileOutputStream(to);
		try {
			os.write(text.getBytes(StandardCharsets.UTF_8));
		} finally {
			os.close();
		}
	}
}
