package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Collectors;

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
 * This class also serves an adapter to {@link CSVMultiEvidenceIO} so that it
 * generates the evidence data as List<Map<String, String>> (a list of mappings
 * from node name to state name) instead of List<Map<String, Integer>> (list of
 * mappings from node name to state's index).
 * 
 * @version 2025/04/06
 * @author cardialfly
 */
public class IdAwareCSVMultiEvidenceIO extends CSVMultiEvidenceIO implements IEvidenceIO {

	public static final String MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME = IdAwareCSVMultiEvidenceIO.class.getName()
			+ ".MULTI_EVIDENCE_LIST_MAP";

	/** Default value of {@link #getIdColumnName()} */
	public static final String DEFAULT_ID_COLUMN_NAME = "ID";

	/** Default value of {@link #getClassColumnName()} */
	public static final String DEFAULT_CLASS_COLUMN_NAME = "CLASS";

	/** Default format used to read evidence. It's a tab separated value file */
	public static final CSVFormat TABSEPARATED_EVIDENCE_FILE_FORMAT = CSVFormat.DEFAULT.withFirstRecordAsHeader()
			.withIgnoreHeaderCase().withTrim()
			// Force tab-separated
			.withDelimiter('\t');

	private String idColumnName = DEFAULT_ID_COLUMN_NAME;

	private String classColumnName = DEFAULT_CLASS_COLUMN_NAME;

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
	 * the IDs/Classes. This new virtual node relies on
	 * {@link #getEvidenceState(CSVRecord, Node)} in order to add new IDs each time
	 * a new ID is found in the input data file.
	 * 
	 * @see #getEvidenceState(CSVRecord, Node)
	 * @see JunctionTreeAlgorithm.ProbabilisticNetworkClone
	 * @see #getIdColumnName()
	 */
	@SuppressWarnings("unchecked")
	@Override
	public void loadEvidences(File file, Graph g) throws IOException {
		if (g.getNodes().stream().noneMatch(node -> node.getName().equalsIgnoreCase(getIdColumnName())
				|| node.getName().equalsIgnoreCase(getClassColumnName()))) {
			// There is no node with name "ID" nor "CLASS".
			// Create empty node with name "CLASS" to store/hold the instance type/class.
			ProbabilisticNode classNode = new ProbabilisticNode();
			classNode.setName(getClassColumnName());
			// force node to be empty
			if (classNode.getStatesSize() > 0) {
				classNode.removeStates();
			}
			// Add itself in the associated CPT if it was empty
			// (just for backward compatibility).
			if (classNode.getProbabilityFunction().variableCount() < 1) {
				classNode.getProbabilityFunction().addVariable(classNode);
			}

			// Create empty node with name "ID" to store/hold the instance identifiers.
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

			// insert nodes to the clone
			clone.addNode(idNode);
			clone.addNode(classNode);

			// call supermethod with the clone instead
			super.loadEvidences(file, clone);

			// copy the mapping of evidence from the clone to the original net
			g.addProperty(

					// Using new property name for the mapping: node name -> state name.
					// (i.e., List<Map<String, String>>)
					IdAwareCSVMultiEvidenceIO.MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME,

					// Extract list of mappings generated by super.loadEvidences (in clone)
					// so that we can copy its content to new List<Map<String, String>>
					((List<Map<String, Integer>>) clone
							.getProperty(CSVMultiEvidenceIO.MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME))
									// Using stream framework to translate the map:
									// from [node->stateIndex] to [node->stateName]
									.stream().map(evidence -> {
										// "evidence" here is a mapping from node name to state index,
										// generated by super.loadEvidences.
										// Convert "evidence" to appropriate map type...
										return evidence
												// Convert state indexes to state names.
												.entrySet().stream().collect(Collectors.toMap(
														// the key remains the same
														Entry::getKey,
														// the value should be the state's name instead of index.
														entry ->
										// extract the node object
										clone.getNode(entry.getKey())
												// obtain the name of the state at the specified index
												.getStateAt(
														// value in the original map is an int index
														entry.getValue().intValue())) // end of Collectors.toMap
										); // end of .entrySet().stream().collect
									}) // end of .stream().map(evidence ->
									.collect(Collectors.toList())
			// end of g.addProperty
			);

		} else {
			Debug.println(getClass(), "[WARN] There is already a node with name '" + getIdColumnName() + "' or '"
					+ getClassColumnName() + "'. The program will continue, but this may cause undesired results...");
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
	protected int getEvidenceState(CSVRecord currentRecord, Node node) {

		if (node.getName().equalsIgnoreCase(getIdColumnName())
				|| node.getName().equalsIgnoreCase(getClassColumnName())) {
			// this column should be interpreted as instance ID or CLASS instead of an
			// actual node

			// Retrieve the ID/CLASS.
			String valueInRecord = currentRecord.get(
					// Header of record is supposedly equal to name of node ("ID" or "CLASS")
					node.getName());

			// Ignore null or missing values (represented with '?')
			if (valueInRecord != null && !valueInRecord.equals("?")
			// no need to append new state if state is already there
					&& !node.hasState(valueInRecord)) {
				// append the ID
				node.appendState(valueInRecord);
			}
		}

		return super.getEvidenceState(currentRecord, node);
	}

	/**
	 * @param net : same network/graph used in {@link #loadEvidences(File, Graph)}
	 * @return the network's property identified with
	 *         {@link CSVMultiEvidenceIO#MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME}
	 */
	@SuppressWarnings("unchecked")
	public List<Map<String, String>> getLastEvidenceRead(Graph net) {

		try {
			List<Map<String, String>> ret = ((List<Map<String, String>>) ((Network) net)
					.getProperty(MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME));
			if (ret == null) {
				// return empty list instead
				return Collections.emptyList();
			}
			return ret;
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to extract property '" + MULTI_EVIDENCE_LIST_MAP_PROPERTY_NAME
					+ "' from the network: " + net, e);
		}

		return Collections.emptyList();
	}

	/**
	 * Just saves the content of {@link #getLastEvidenceRead(Graph)} as a
	 * tab-separated text file.
	 */
	@Override
	public void saveEvidence(File out, Graph graph) throws IOException {

		// extract the evidence
		List<Map<String, String>> evidenceList = getLastEvidenceRead(graph);
		if (evidenceList == null || evidenceList.isEmpty()) {
			throw new IOException("There is no evidence in the network to save. Net = '" + graph + "'; File: " + out);
		}

		// start printing to file
		try (PrintWriter writer = new PrintWriter(out)) {

			// Prepare the header. Use the 1st map to retrieve the attribute names.
			// Use a list so that the order of attributes remains constant.
			List<String> attribNames = new ArrayList<>(evidenceList.get(0).keySet());

			// Sort by alphabetic order, but make sure "ID" is always the 1st column
			attribNames.sort((name1, name2) -> {
				if (name1.equalsIgnoreCase("ID")) {
					return -1;
				} else if (name2.equalsIgnoreCase("ID")) {
					return 1;
				}
				// alphabetic order
				return name1.compareTo(name2);
			});

			// Print the header.

			// Print the "ID" column...
			writer.print(attribNames.get(0));

			// ...Then, print the remaining columns (tab-separated)
			for (int i = 1; i < attribNames.size(); i++) {
				writer.print("\t" + attribNames.get(i));
			}

			writer.println();

			// Print the body.
			for (Map<String, String> evidence : evidenceList) {

				// Print the "ID" column...
				writer.print(evidence.get(
						// Make sure all columns are in sync with the header.
						attribNames.get(0)));

				// ...Then, print the remaining columns (tab-separated).
				for (int i = 1; i < attribNames.size(); i++) {

					// Extract state name of current evidence
					String stateName = evidence.get(
							// Make sure all columns are in sync with the header.
							attribNames.get(i));

					// write the name of the state
					writer.print("\t" + stateName);
				}

				// Go to next row...
				writer.println();

			} // end of iteration to print the body

		} // close the PrintWriter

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

	/**
	 * @return the classColumnName
	 */
	public String getClassColumnName() {
		return classColumnName;
	}

	/**
	 * @param classColumnName the classColumnName to set
	 */
	public void setClassColumnName(String classColumnName) {
		this.classColumnName = classColumnName;
	}

}
