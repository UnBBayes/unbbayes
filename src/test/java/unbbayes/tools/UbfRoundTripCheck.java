package unbbayes.tools;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

import unbbayes.io.BaseIO;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.prs.Graph;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Checks that an installed UnBBayes opens and saves a MEBN file with the standard UBF reader (issue #2974).
 * <p>
 * The reader is a plug-in of its own, {@code unbbayes.io.mebn.UbfIO}, that comes inside the MEBN plug-in's ZIP. The
 * desktop app left it out, and a check of the plug-ins that are there cannot notice one that is not. This one asks
 * MEBN's extension point for its readers, as the MEBN window does, and uses the standard one.
 * <p>
 * Run by {@code tools/release/desktop/smoke-test.sh} on the packaged app, with {@code unbbayes.home} set to it.
 */
public final class UbfRoundTripCheck {

	/** The class of the standard reader; other plug-ins add UBF readers of their own. */
	private static final String STANDARD_READER = "unbbayes.io.mebn.UbfIO";

	private UbfRoundTripCheck() {
	}

	/**
	 * Opens the file, saves it, opens the saved copy and compares the two.
	 *
	 * @param args the {@code .ubf} file, with its {@code .owl} next to it
	 * @throws Exception if the file cannot be opened or saved
	 */
	public static void main(String[] args) throws Exception {
		UnBBayesPluginContextHolder.newInstance().publishPlugins();
		BaseIO reader = standardReader();
		Graph opened = reader.load(new File(args[0]));
		// the real path: macOS' temporary folder is behind a link, and there the saved file does not open again (#1996)
		Path folder = Files.createTempDirectory("ubf-check").toRealPath();
		File saved = folder.resolve("saved.ubf").toFile();
		reader.save(saved, opened);
		// a new reader: one that has opened a file fails on a different one, #2997
		Graph again = standardReader().load(saved);

		int before = mfrags(opened);
		int after = mfrags(again);
		if (before == 0 || before != after || opened.getNodeCount() != again.getNodeCount()) {
			System.err.println("UbfRoundTripCheck: " + args[0] + " had " + before + " MFrags and " + opened.getNodeCount()
					+ " nodes, its saved copy has " + after + " and " + again.getNodeCount());
			System.exit(1);
		}
		System.out.println("UbfRoundTripCheck: OK, " + args[0] + " opened and saved with " + before + " MFrags");
		System.exit(0);
	}

	private static BaseIO standardReader() {
		PluginAwareFileExtensionIODelegator readers = PluginAwareFileExtensionIODelegator.newInstance(false);
		readers.setCorePluginID("unbbayes.prs.mebn");
		readers.setExtensionPointID("MEBNIO");
		readers.reloadPlugins();
		Collection<BaseIO> found = readers.getDelegators();
		for (BaseIO reader : found) {
			if (reader.getClass().getName().equals(STANDARD_READER)) {
				return reader;
			}
		}
		throw new IllegalStateException("the standard UBF reader " + STANDARD_READER + " is not installed; found " + found);
	}

	/** The number of MFrags. By reflection: the core, where this class lives, does not know the MEBN classes. */
	private static int mfrags(Graph mebn) throws ReflectiveOperationException {
		return ((Collection<?>) mebn.getClass().getMethod("getMFragList").invoke(mebn)).size();
	}
}
