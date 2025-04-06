package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm.ProbabilisticNetworkClone;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * Reads a tab-separated data file (by adapting a csv reader), but the 1st
 * column will be read as the individual's ID.
 * 
 * This class will create a virtual node called 'ID' so that it behaves just
 * like the Network has such a node.
 * 
 * @version 2025/04/06
 * @author cardialfly
 */
public class IdAwareCSVMultiEvidenceIO extends CSVMultiEvidenceIO implements IEvidenceIO {

	/** Default value of {@link #getIdColumnName()} */
	public static final String DEFAULT_ID_COLUMN_NAME = "ID";

	/** Default format used to read evidence. It's a tab separated value file */
	public static final CSVFormat TABSEPARATED_EVIDENCE_FILE_FORMAT = CSVFormat.DEFAULT.withFirstRecordAsHeader()
			.withIgnoreHeaderCase().withTrim()
			// Force tab-separated
			.withDelimiter('\t');

	private String idColumnName = DEFAULT_ID_COLUMN_NAME;

	/**
	 * Creates default instance, but sets {@link #TABSEPARATED_EVIDENCE_FILE_FORMAT}
	 * as default file format.
	 * 
	 * Use {@link #getInstance()} for public access.
	 */
	protected IdAwareCSVMultiEvidenceIO() {
		try {
			// Force tab-separated evidence file format
			setCsvFormat(TABSEPARATED_EVIDENCE_FILE_FORMAT);
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to force file format to tab-separated file format. Using default: " + getCsvFormat(), e);
		}
	}

	/**
	 * @return a new instance of {@link IdAwareCSVMultiEvidenceIO}
	 */
	public static IdAwareCSVMultiEvidenceIO getInstance() {
		return new IdAwareCSVMultiEvidenceIO();
	}

	/**
	 * Extends the superclass method by creating a virtual node to store/represent
	 * the IDs. This new virtual node relies on
	 * {@link #getEvidenceState(CSVRecord, Node)} in order to add new IDs each time
	 * a new ID is found in the input data file.
	 * 
	 * @see #getEvidenceState(CSVRecord, Node)
	 * @see JunctionTreeAlgorithm.ProbabilisticNetworkClone
	 * @see #getIdColumnName()
	 */
	@Override
	public void loadEvidences(File file, Graph g) throws IOException {
		if (g.getNodes().stream().noneMatch(node -> node.getName().equalsIgnoreCase(getIdColumnName()))) {
			// There is no node with name "ID".
			// Create an empty node with name "ID" to store/hold the instance identifiers.
			ProbabilisticNode idNode = new ProbabilisticNode();
			idNode.setName(getIdColumnName());
			// force node to be empty
			if (idNode.getStatesSize() > 0) {
				idNode.removeStates();
			}
			// Add itself in the associated CPT if it was empty
			// (just for backward compatibility).
			if (idNode.getProbabilityFunction().variableCount() < 1) {
				idNode.getProbabilityFunction().addVariable(idNode);
			}

			// Clone it as a probabilistic network
			// Note: only probabilistic networks are currently supported
			ProbabilisticNetworkClone clone = new JunctionTreeAlgorithm().new ProbabilisticNetworkClone(
					(ProbabilisticNetwork) g);

			// insert node to the clone
			clone.addNode(idNode);

			// call supermethod with the clone instead
			super.loadEvidences(file, clone);
		} else {
			Debug.println(getClass(), "[WARN] There is already a node with name '" + getIdColumnName()
					+ "'. The program will continue, but this may cause undesired results...");
			super.loadEvidences(file, g);
		}

	}

	/**
	 * A new state will be inserted to a node with name {@link #getIdColumnName()}
	 * each time a new ID is found in the input data file.
	 * 
	 * @see #loadEvidences(File, Graph)
	 * @see #getIdColumnName()
	 */
	@Override
	protected int getEvidenceState(CSVRecord record, Node node) {

		if (node.getName().equalsIgnoreCase(getIdColumnName())) {
			// this column should be interpreted as instance ID instead of an actual node

			// Retrieve the ID.
			String valueInRecord = record.get(
					// Header of record is supposedly equal to name of node ("ID")
					node.getName());

			// Ignore null or missing values (represented with '?')
			if (valueInRecord != null && !valueInRecord.equals("?")
			// no need to append new state if state is already there
					&& !node.hasState(valueInRecord)) {
				// append the ID
				node.appendState(valueInRecord);
			}
		}

		return super.getEvidenceState(record, node);
	}

	/**
	 * @param net : same network/graph used in {@link #loadEvidences(File, Graph)}
	 * @return the network's property identified with
	 *         {@link CSVMultiEvidenceIO#MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME}
	 */
	@SuppressWarnings("unchecked")
	public List<Map<String, Integer>> getLastEvidenceRead(Graph net) {

		try {
			return ((List<Map<String, Integer>>) ((Network) net).getProperty(MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to extract property '" + MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME
					+ "' from the network: " + net, e);
		}

		return Collections.emptyList();
	}

	/**
	 * @return The column with this name should be interpreted as instance
	 *         identifier.
	 * @see #DEFAULT_ID_COLUMN_NAME
	 */
	public String getIdColumnName() {
		return idColumnName;
	}

	/**
	 * @param idColumnName : The column with this name should be interpreted as
	 *                     instance identifier.
	 * @see #DEFAULT_ID_COLUMN_NAME
	 */
	public void setIdColumnName(String idColumnName) {
		this.idColumnName = idColumnName;
	}

}
