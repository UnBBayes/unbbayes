package unbbayes.learning.preprocessor;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;

/**
 * This is a {@link DataPreprocessor} that will remove attributes from the data
 * that are not present in a network.
 * 
 * @author Shou Matsumoto
 *
 */
public class NodeNamePreprocessor implements DataPreprocessor {

	private static Logger logger = LoggerFactory.getLogger(NodeNamePreprocessor.class);

	/** This is lazily loaded in the getter */
	private BaseIO netLoader = null;

	/**
	 * Default csv format used to store evidence. It's comma separated values.
	 */
	public static final CSVFormat DEFAULT_CSV_FILE_FORMAT = CSVFormat.DEFAULT
			// trim whitespaces
			.withIgnoreSurroundingSpaces().withTrim()
			// use tab as delimiter
			.withDelimiter('\t')
			// do not auto-process headers
			// .withFirstRecordAsHeader(false)
			// do not allow missing column names
			.withAllowMissingColumnNames(false);

	private CSVFormat dataFormat = DEFAULT_CSV_FILE_FORMAT;

	/**
	 * Empty constructor required for instantiation by reflection.
	 */
	public NodeNamePreprocessor() {
		// Default constructor is empty
	}

	/**
	 * @see #getNetLoader()
	 */
	@Override
	public void process(Path networkPath, Path inputDataPath, Path outputPath) throws IOException {

		logger.info("Pre-processing data: {}", inputDataPath);
		logger.info("The network path was: {}", networkPath);

		// load the network
		Graph network = getNetLoader().load(networkPath.toFile());

		// extract set of node names found in the network
		Set<String> nodeNamesInNet = network.getNodes().stream().map(Node::getName).collect(Collectors.toSet());

		// load the input data as tab-separated text
		Iterator<CSVRecord> records = getDataFormat().parse(Files.newBufferedReader(inputDataPath)).iterator();
		if (!records.hasNext()) {
			logger.warn("No data to be processed...");
			return;
		}

		// get the node/attribute names (1st row)
		CSVRecord header = records.next();
		int totalColumns = header.size();
		// extract the columns to be written (i.e., skip those not in here)
		List<Integer> columnsToConsider = new ArrayList<>(totalColumns);
		for (int column = 0; column < totalColumns; column++) {
			String attribName = header.get(column);
			if (nodeNamesInNet.contains(attribName)) {
				columnsToConsider.add(column);
			}
		}

		// prepare the file to write
		if (outputPath == null) {
			outputPath = Files.createTempFile("output_", ".txt");
		}
		logger.info("Writing to: {}", outputPath);

		// iterate on the input records and write to the output
		try (Writer outputWriter = Files.newBufferedWriter(outputPath,
				// create if it does not exist
				StandardOpenOption.CREATE,
				// make sure it's in write mode
				StandardOpenOption.WRITE,
				// overwrite (delete) existing
				StandardOpenOption.TRUNCATE_EXISTING)) {

			// write the header in output, but ignore node that is not in network
			for (Iterator<Integer> columnNumberIterator = columnsToConsider.iterator(); columnNumberIterator
					.hasNext();) {
				int column = columnNumberIterator.next().intValue();
				outputWriter.write(header.get(column));
				if (columnNumberIterator.hasNext()) {
					// output is tab-separated
					outputWriter.write('\t');
				}
			} // end of iteration on columns

			// header is over. Start writing the data
			while (records.hasNext()) {
				outputWriter.write('\n');
				CSVRecord currentRowRecord = records.next();
				for (Iterator<Integer> columnNumberIterator = columnsToConsider.iterator(); columnNumberIterator
						.hasNext();) {
					int column = columnNumberIterator.next().intValue();
					outputWriter.write(currentRowRecord.get(column));
					if (columnNumberIterator.hasNext()) {
						// output is tab-separated
						outputWriter.write('\t');
					}
				} // end of iteration on columns

			} // end of iteration on input data

		} // close outputWriter

		logger.info("Preprocessing is complete");
	}

	/**
	 * @return the loader of network files. Lazy-loaded default is
	 *         {@link CountCompatibleNetIO}.
	 */
	public synchronized BaseIO getNetLoader() {
		if (netLoader == null) {
			logger.debug("Instantiating network loader...");
			netLoader = new CountCompatibleNetIO();
		}
		return netLoader;
	}

	/**
	 * @param netLoader : the loader of network files. Lazy-loaded default is
	 *                  {@link CountCompatibleNetIO}.
	 */
	public synchronized void setNetLoader(BaseIO netLoader) {
		this.netLoader = netLoader;
	}

	/**
	 * @return the descriptor of the iniput data format
	 */
	public CSVFormat getDataFormat() {
		return dataFormat;
	}

	/**
	 * @param dataFormat : the descriptor of the iniput data format
	 */
	public void setDataFormat(CSVFormat dataFormat) {
		this.dataFormat = dataFormat;
	}

}
