package unbbayes.io;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.Reader;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.util.Debug;

/**
 * This is a {@link NetIO} that can save/load to a .net file compressed with
 * GZIP.
 * 
 * @author cardialfly
 */
public class GZIPNetIO extends NetIO {

	/** Single array containing "gz" */
	public static final String[] SUPPORTED_EXTENSIONS = { "gz" };

	/** 1MB buffer */
	private int defaultBufferSize = 1024 * 1024;

	/**
	 * Default constructor is kept public to allow instantiation from plg-ins.
	 */
	public GZIPNetIO() {
		setName("GZIPNetIO");
	}

	@Override
	public void save(File output, Graph graph) throws FileNotFoundException {

		// synchronize method, because we'll make backups
		synchronized (this) {

			// refuse the nodes that cannot be saved before the file is opened (#102)
			checkNetworkCanBeSaved((SingleEntityNetwork) graph);

			IPrintStreamBuilder backup = getPrintStreamBuilder();

			try {
				// the file to save
				FileOutputStream fileStream = new FileOutputStream(output);
				// put it in a buffer
				BufferedOutputStream buffer = new BufferedOutputStream(
						fileStream, getDefaultBufferSize());
				// compress to gzip and send to buffer
				final GZIPOutputStream zipStream = new GZIPOutputStream(buffer);

				// force IO to ignore files and just use the stream
				setPrintStreamBuilder(new IPrintStreamBuilder() {
					public PrintStream getPrintStreamFromFile(File file)
							throws FileNotFoundException {
						return new PrintStream(zipStream);
					}
				});

				super.save(output, graph);

				try {
					// make sure buffer is treated
					buffer.flush();
				} catch (Exception e) {
				}
				try {
					// force stream to be closed
					zipStream.close();
					buffer.close();
					fileStream.close();
				} catch (Exception e) {
				}

				// restore backup
				setPrintStreamBuilder(backup);

			} catch (Exception e) {
				// restore backup
				setPrintStreamBuilder(backup);
				throw new RuntimeException(e);
			}
		}
	}

	@Override
	public Graph load(File input) throws LoadException, IOException {

		// the file to load
		FileInputStream stream = new FileInputStream(input);

		// Use a buffer to read the file
		BufferedInputStream buffer = new BufferedInputStream(stream,
				getDefaultBufferSize());

		// Read the file header as gzip
		// (if this throws an exception, then header was not gzip)
		final GZIPInputStream zipStream = new GZIPInputStream(buffer);

		// Let's deserialize the gzip.
		// The following is the graph to return
		Graph ret = null;

		// synchronize method because we'll make backups
		synchronized (this) {
			IReaderBuilder backup = getReaderBuilder();
			try {
				// force IO to ignore files and just read the stream
				setReaderBuilder(new IReaderBuilder() {
					public Reader getReaderFromFile(File file)
							throws FileNotFoundException {
						return new InputStreamReader(zipStream);
					}
				});

				ret = super.load(input);

				// restore backup
				setReaderBuilder(backup);

			} catch (Exception e) {
				// restore backup
				setReaderBuilder(backup);
				throw new IOException(e);
			}
		}

		try {
			// force stream to be closed
			stream.close();
			zipStream.close();
			buffer.close();
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to close stream after loading compressed .net.gz file: "
							+ input,
					e);
		}

		return ret;
	}

	@Override
	public boolean supports(String extension, boolean isLoadOnly) {
		String[] extensions = getSupportedFileExtensions(isLoadOnly);
		if (extensions != null) {
			for (String ext : extensions) {
				if (ext.equalsIgnoreCase(extension)) {
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return SUPPORTED_EXTENSIONS;
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "NET in GZIP (.net.gz)";
	}

	/**
	 * @return the defaultBufferSize
	 */
	public int getDefaultBufferSize() {
		return defaultBufferSize;
	}

	/**
	 * @param defaultBufferSize
	 *            the defaultBufferSize to set
	 */
	public void setDefaultBufferSize(int defaultBufferSize) {
		this.defaultBufferSize = defaultBufferSize;
	}

	/** Unlike {@link NetIO}, this format writes to the name as it is, also when it has no extension. */
	@Override
	public java.util.List<File> getFilesWritten(File output, Graph graph) {
		return java.util.Collections.singletonList(output);
	}
}
