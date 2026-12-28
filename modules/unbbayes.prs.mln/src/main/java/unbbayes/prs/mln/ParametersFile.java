package unbbayes.prs.mln;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes {@value #NAME}, the values of the MLN window's Parameters tab, in the plug-in's folder. Each line is
 * {@code label;attribute;description;type;value}; the value may be empty, and lines that start with {@code //} are comments.
 */
final class ParametersFile {

	/** The file's name in the plug-in's folder. */
	static final String NAME = "parameters.txt";

	private static final int FIELDS = 5;

	private ParametersFile() {
	}

	/**
	 * @param file the file
	 * @return its parameters, in their order. A line in another form is left out: versions up to 1.0.8 saved the file as
	 *         {@code name = value}, and then the window didn't open any more (#3096).
	 * @throws IOException if the file can't be read
	 */
	static List<Parameter> read(File file) throws IOException {
		List<Parameter> parameters = new ArrayList<Parameter>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			String[] fields = line.split(";", FIELDS);
			if (line.startsWith("//") || fields.length < FIELDS) {
				continue;
			}
			Parameter parameter = new Parameter();
			parameter.setLabel(fields[0]);
			parameter.setAttribute(fields[1]);
			parameter.setDescription(fields[2]);
			try {
				parameter.setVariableType(Parameter.VariableType.valueOf(fields[3]));
			} catch (IllegalArgumentException e) {
				continue; // not a type
			}
			parameter.setDefaultValue(fields[4]);
			parameters.add(parameter);
		}
		return parameters;
	}

	/**
	 * Writes the parameters so that {@link #read(File)} gives them back.
	 * @param file the file, which is replaced
	 * @param parameters the parameters, with their values as {@link Parameter#getDefaultValue()}
	 * @throws IOException if the file can't be written
	 */
	static void write(File file, List<Parameter> parameters) throws IOException {
		List<String> lines = new ArrayList<String>();
		for (Parameter p : parameters) {
			lines.add(p.getLabel() + ";" + p.getAttribute() + ";" + p.getDescription() + ";" + p.getVariableType() + ";"
					+ p.getDefaultValue());
		}
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
	}
}
