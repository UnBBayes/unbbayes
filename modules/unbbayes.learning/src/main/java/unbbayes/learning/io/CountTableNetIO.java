package unbbayes.learning.io;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Pattern;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.CountCompatibleNetIOPluginWrapper;
import unbbayes.util.Debug;

/**
 * The "NET (Dirichlet dist.)" reader that the Learning plug-in registers at the core's PNIO extension point
 * (plug-in {@code unbbayes.io.CountCompatibleNetIO}): a {@link CountCompatibleNetIO} that only offers to
 * <em>open</em> a {@code .net} file that holds count tables.
 * <p>
 * The core asks the user to choose a reader ("I/O extension conflict") whenever two readers claim a file.
 * The plug-in used to register {@link CountCompatibleNetIOPluginWrapper}, which claims every {@code .net}
 * file, next to the core's {@code NetIO}, so with the Learning plug-in installed File &gt; Open asked
 * "NET or NET (Dirichlet dist.)?" for every {@code .net} (issue #1852, a regression of #565). For a file
 * without count tables the two readers give the same network (the wrapper does not force count tables),
 * so the question had no right answer to ask about.
 * <p>
 * This reader claims a {@code .net} for loading only when the file declares count tables, i.e. has the
 * {@value #COUNT_TABLES_PROPERTY} property that {@link CountCompatibleNetIO} writes in the {@code net}
 * block when a network has count tables (for example after incremental or second-order learning). For
 * those files the question still appears, because the core's NET reader also claims them and only the
 * user knows whether the counts matter; choosing "NET (Dirichlet dist.)" keeps them.
 * <p>
 * Saving is unchanged: the reader still offers to save any {@code .net}, because the core does not tell a
 * reader which network is being saved, and a network with count tables must be able to keep them.
 *
 * @author Learning team (issue #1852)
 * @see CountCompatibleNetIO
 */
public class CountTableNetIO extends CountCompatibleNetIOPluginWrapper {

	/**
	 * Name of the {@code net} block property that lists the nodes with count tables. It is the value of
	 * {@code CountCompatibleNetIO.UNBBAYES_COUNT_TABLE_NET_PROPERTY}, which is private in the core;
	 * {@code CountTableNetIOTest} checks that a file the core writes is recognised.
	 */
	public static final String COUNT_TABLES_PROPERTY = "UnBBayes_Count_Tables";

	/** A line that assigns {@link #COUNT_TABLES_PROPERTY}, e.g. {@code UnBBayes_Count_Tables = "A,B";}. */
	private static final Pattern COUNT_TABLES_LINE = Pattern
			.compile("^\\s*" + COUNT_TABLES_PROPERTY + "\\s*=");

	/**
	 * Public default constructor, as the plug-in infrastructure requires. Count tables are not forced (see
	 * {@link CountCompatibleNetIOPluginWrapper#CountCompatibleNetIOPluginWrapper()}).
	 */
	public CountTableNetIO() {
		super();
	}

	/**
	 * Claims a {@code .net} file for loading only if it has count tables; for saving, claims what
	 * {@link CountCompatibleNetIO} claims.
	 *
	 * @param file       the file to open or save
	 * @param isLoadOnly true when the file is being opened, false when it is being saved
	 * @return true if this reader should be offered for the file
	 * @see #hasCountTables(File)
	 */
	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		if (!super.supports(file, isLoadOnly)) {
			return false;
		}
		if (!isLoadOnly) {
			// the network being saved is unknown here; keep offering so that count tables can be saved
			return true;
		}
		return hasCountTables(file);
	}

	/**
	 * Tells whether a NET file declares count tables, by looking for a line that assigns
	 * {@link #COUNT_TABLES_PROPERTY}. The property is a line of its own in files
	 * {@link CountCompatibleNetIO} writes; a node label that mentions the name is inside quotes after
	 * {@code label =}, so it does not match.
	 *
	 * @param file a NET file
	 * @return true if the file declares count tables; false if it does not, or cannot be read (the core's
	 *         reader then reports the problem)
	 */
	public static boolean hasCountTables(File file) {
		if (file == null || !file.isFile()) {
			return false;
		}
		// ISO-8859-1 maps every byte to a character, so no file fails to decode; the property name is ASCII
		try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.ISO_8859_1)) {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				if (COUNT_TABLES_LINE.matcher(line).find()) {
					return true;
				}
			}
		} catch (IOException e) {
			Debug.println(CountTableNetIO.class, "Could not read " + file, e);
		}
		return false;
	}
}
