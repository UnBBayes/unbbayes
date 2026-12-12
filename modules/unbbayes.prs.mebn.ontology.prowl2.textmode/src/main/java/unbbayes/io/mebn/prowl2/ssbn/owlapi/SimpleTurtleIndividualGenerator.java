package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import unbbayes.prs.Graph;
import unbbayes.util.Debug;

/**
 * <p>
 * This class can be used to run a process that will generate multiple OWL
 * instances (with similar names) of a given OWL class. The result will be a
 * String that specifies the OWL individuals in turtle format.
 * </p>
 * 
 * <p>
 * This class expects a specification like the following:
 * </p>
 * 
 * <h1>CSV specification</h1>
 * 
 * <p>
 * The specification is a comma-separated text specifying what individuals to
 * create. Each row follows the following pattern:
 * </p>
 * 
 * <pre>
 * [OWL CLASS NAME],[NUMBER OF INDIVIDUALS TO CREATE],[OPTIONAL: PREFIX TO USE FOR THE NAMES OF INDIVIDUALS]
 * </pre>
 * 
 * Example of a specification:
 * 
 * <pre>
 * MEO_Defender,1, 
 * BLUEFOR,2,blue_
 * REDFOR,3,red_
 * </pre>
 * 
 * The above specification will generate the following OWL individuals:
 * 
 * <ul>
 * <li>"MEO_Defender1(MEO_Defender)"</li>
 * <li>blue_1(BLUEFOR)</li>
 * <li>blue_2(BLUEFOR)</li>
 * <li>red_1(REDFOR)</li>
 * <li>red_2(REDFOR)</li>
 * </ul>
 * 
 * @author cardialfly
 * @version 2025/04/07
 *
 */
public class SimpleTurtleIndividualGenerator implements IOntologyIndividualGenerator {

	private String specification = String.join("\n", "MEO_Defender,1,", "BLUEFOR,2,blue_", "REDFOR,3,red_");

	private CSVFormat csvFormat = CSVFormat.DEFAULT.withTrim();

	private String ontologyURI;

	private String preamble = "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
			+ "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .\n";

	/**
	 * Default constructor is protected to limit access but to allow extension. Use
	 * {@link #getInstance()} for public access.
	 */
	protected SimpleTurtleIndividualGenerator() {
		// Auto-generated constructor stub
	}

	public static SimpleTurtleIndividualGenerator getInstance() {
		return new SimpleTurtleIndividualGenerator();
	}

	@Override
	public String call() throws Exception {

		// header

		// initialize with preamble
		StringBuilder builder = new StringBuilder(getPreamble());
		builder.append("\n");

		// Declare the base prefix '.' with splitter "#"
		builder.append("@prefix : <" + getOntologyURI() + "#> .");
		builder.append("\n");

		// Declare the @base
		builder.append("@base <" + getOntologyURI() + "> .");
		builder.append("\n");

		// Indicate that this is an OWL ontology
		builder.append("<" + getOntologyURI() + "> rdf:type owl:Ontology .");
		builder.append("\n");

		// body
		try (CSVParser csvParser = new CSVParser(
				new InputStreamReader(new ByteArrayInputStream(getSpecification().getBytes())), getCSVFormat())) {

			for (CSVRecord rowRecord : csvParser) {

				if (rowRecord.size() < 2) {
					Debug.println(getClass(),
							"Both class name and number of individuals are required. Got: " + rowRecord.toString());
					continue;
				}

				// extract the configuration
				String className = rowRecord.get(0);
				int numIndividuals = Integer.parseInt(rowRecord.get(1));
				// if record has 3 or more elements, use the 3rd element as prefix
				String prefix = ((rowRecord.size() >= 2) ? rowRecord.get(2) : "");

				// If no prefix was obtained (or if it was blank),
				// use the "[CLASS NAME]_" as default prefix.
				if (prefix.trim().isEmpty()) {
					prefix = className + "_";
				}

				// write the individuals (start index from 1)
				for (int i = 1; i <= numIndividuals; i++) {
					builder.append("\n");
					// :blue1 rdf:type owl:NamedIndividual , :BLUEFOR .
					builder.append(":" + prefix + i + " rdf:type owl:NamedIndividual , :" + className + " .");
				}

			} // end of iteration on the specification CSV rows

		} // finish reading the specification csv

		// add last linebreak just in case...
		builder.append("\n");

		// return the turtle string
		return builder.toString();
	}

	/**
	 * @return the URI of the ontology to generate.
	 */
	@Override
	public synchronized String getOntologyURI() {
		if (ontologyURI == null || ontologyURI.trim().isEmpty()) {
			// lazy load
			ontologyURI = "http://www.pr-owl.org/samples/" + System.currentTimeMillis()
					+ "/SimpleTurtleIndividualGenerator.owl";
		}
		return ontologyURI;
	}

	/**
	 * @param ontologyURI : the URI of the ontology to generate.
	 */
	@Override
	public synchronized void setOntologyURI(String ontologyURI) {
		this.ontologyURI = ontologyURI;
	}

	/**
	 * @return the static preamble (e.g., declaration of owl and rdf prefixes).
	 */
	public String getPreamble() {
		return preamble;
	}

	/**
	 * @param preamble : the static preamble (e.g., declaration of owl and rdf
	 *                 prefixes).
	 */
	public void setPreamble(String preamble) {
		this.preamble = preamble;
	}

	/**
	 * @return CSV specifying what individuals to create. Each row follows the
	 *         following pattern:
	 * 
	 *         <pre>
	 * [OWL CLASS NAME],[NUMBER OF INDIVIDUALS TO CREATE],[OPTIONAL: PREFIX TO USE FOR THE NAMES OF INDIVIDUALS]
	 *         </pre>
	 * 
	 *         Example of a specification:
	 * 
	 *         <pre>
	 * MEO_Defender,1, 
	 * BLUEFOR,2,blue_
	 * REDFOR,3,red_
	 *         </pre>
	 * 
	 *         The above specification will result in the individuals:
	 *         "MEO_Defender1(MEO_Defender)", blue_1(BLUEFOR), blue_2(BLUEFOR),
	 *         red_1(REDFOR), red_2(REDFOR).
	 * 
	 */
	public String getSpecification() {
		return specification;
	}

	/**
	 * @param specification the specification to set
	 */
	public void setSpecification(String specification) {
		this.specification = specification;
	}

	/**
	 * @return Default csv format to read {@link #getSpecification()}
	 */
	public CSVFormat getCSVFormat() {
		return csvFormat;
	}

	/**
	 * @param csvFormat : default csv format to read {@link #getSpecification()}
	 */
	public void setCSVFormat(CSVFormat csvFormat) {
		this.csvFormat = csvFormat;
	}

	/**
	 * Reads an input stream and sets that as {@link #setSpecification(String)}.
	 */
	@Override
	public void setInputSpecification(InputStream input) throws IOException {
		// Just read the input stream as a text
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
			this.setSpecification(
					// read all lines and append to a single string.
					reader.lines().collect(Collectors.joining("\n")));
		}
	}

	@Override
	public void setNet(Graph net) {
		Debug.println(getClass(), "setNet is not supported by: " + getClass());
	}

}
