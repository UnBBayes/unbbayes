package unbbayes.io.umpst;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.ParserConfigurationException;

import org.xml.sax.SAXException;

import unbbayes.io.BaseIO;
import unbbayes.io.exception.LoadException;
import unbbayes.model.umpst.project.UMPSTProject;
import unbbayes.prs.Graph;

/**
 * {@link BaseIO} for UMP-ST projects ({@code .ump} files), so that the UnBBayes File menu can
 * open and save them (issue #372). It wraps {@link FileLoad#loadAsNewFormat(File, UMPSTProject)}
 * and {@link FileSave#saveAsNewFormat(File, UMPSTProject)}, the same routines the UMP-ST
 * window's own File menu uses.
 */
public class UmpIO implements BaseIO {

	/** File extension of UMP-ST projects, without the dot. */
	public static final String FILE_EXTENSION = "ump";

	/** First words of the pre-XML text format, e.g. examples/procurement.ump. */
	static final String OLD_TEXT_FORMAT_START = "Number of goals";

	private String name = "UMP-ST";

	/**
	 * Loads a UMP-ST project.
	 *
	 * @return the {@link UMPSTProject} read from the file, with its file name set.
	 */
	public Graph load(File input) throws LoadException, IOException {
		if (input == null || !input.isFile()) {
			throw new LoadException("UMP-ST project not found: " + input);
		}
		if (isOldTextFormat(input)) {
			throw new LoadException(input + " is in an older text format of UMP-ST (it starts with"
					+ " \"" + OLD_TEXT_FORMAT_START + "\"), which this version cannot read.");
		}
		UMPSTProject project;
		try {
			project = new FileLoad().loadAsNewFormat(input, null);
		} catch (ParserConfigurationException | SAXException | ClassNotFoundException e) {
			throw new LoadException(input + ": " + e.getMessage());
		} catch (RuntimeException e) {
			// FileLoad assumes a well-formed project (e.g. a header element); a different XML
			// document fails with NullPointerException or ClassCastException.
			throw new LoadException(input + " is not a UMP-ST project: " + e);
		}
		project.setFileName(input.getAbsolutePath());
		return project;
	}

	private static boolean isOldTextFormat(File file) throws IOException {
		byte[] start = new byte[OLD_TEXT_FORMAT_START.length()];
		try (InputStream in = new FileInputStream(file)) {
			int read = 0;
			while (read < start.length) {
				int n = in.read(start, read, start.length - read);
				if (n < 0) {
					return false;
				}
				read += n;
			}
			return true
					&& OLD_TEXT_FORMAT_START.equals(new String(start, StandardCharsets.US_ASCII));
		}
	}

	/**
	 * Saves a UMP-ST project. {@link FileSave} adds the {@code .ump} extension when it is missing.
	 *
	 * @throws IOException if the graph is not a {@link UMPSTProject} or the file cannot be written.
	 */
	public void save(File output, Graph net) throws IOException {
		if (!(net instanceof UMPSTProject)) {
			throw new IOException("Not a UMP-ST project: " + (net == null ? null : net.getClass().getName()));
		}
		new FileSave().saveAsNewFormat(output, (UMPSTProject) net);
	}

	public boolean supports(File file, boolean isLoadOnly) {
		if (file == null) {
			return false;
		}
		String fileName = file.getName().toLowerCase();
		return fileName.endsWith("." + FILE_EXTENSION);
	}

	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return new String[] { FILE_EXTENSION };
	}

	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "UMP-ST project (*." + FILE_EXTENSION + ")";
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getName() {
		return name;
	}
}
