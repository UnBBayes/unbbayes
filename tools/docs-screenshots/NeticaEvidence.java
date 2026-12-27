import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.bn.TreeVariable;

/**
 * The picture of What's new in 4.54.0 (#4119): a Netica file that was saved with evidence, after its first Compile. It writes
 * the small file itself, because the names of the nodes are in the language of the page. The network file of capture.sh
 * isn't used.
 */
public class NeticaEvidence {

	private static final boolean PT = "pt".equals(System.getProperty("user.language"));
	private static final String SICK = PT ? "Gripe" : "Sick";
	private static final String TEST = PT ? "Exame" : "Test";
	private static final String YES_NO = PT ? "(presente, ausente)" : "(yes, no)";
	private static final String POS_NEG = PT ? "(positivo, negativo)" : "(positive, negative)";

	/** @param args the folder for the picture */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File folder = Files.createTempDirectory("netica").toFile();
		File file = new File(folder, PT ? "exame.dne" : "test.dne");
		Files.write(file.toPath(), ("// ~->[DNET-1]->~\nbnet " + TEST + "_net {\n"
				+ "node " + SICK + " {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = " + YES_NO + ";\n\tparents = ();\n"
				+ "\tprobs = (0.01, 0.99);\n\tvisual V1 {\n\t\tcenter = (200, 90);\n\t\t};\n\t};\n"
				+ "node " + TEST + " {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = " + POS_NEG + ";\n\tparents = (" + SICK
				+ ");\n\tprobs = ((0.9, 0.1), (0.05, 0.95));\n\tevidence = " + (PT ? "positivo" : "positive")
				+ ";\n\tvisual V1 {\n\t\tcenter = (200, 270);\n\t\t};\n\t};\n};\n").getBytes(StandardCharsets.UTF_8));
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, file);
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		float sick = ((TreeVariable) window.getNet().getNode(SICK)).getMarginalAt(0);
		if (Math.abs(sick - 0.1538) > 0.001) { // 0.009 / 0.0585: the evidence of the file is in
			throw new IllegalStateException("the picture would show a wrong number: " + sick);
		}
		Shots.shoot(frame, out, "netica-evidence.png");
		Shots.quit();
	}
}
