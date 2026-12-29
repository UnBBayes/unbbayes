package unbbayes.prs.mln;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.kohsuke.args4j.Option;

import tuffy.parse.CommandOptions;

/**
 * Reads and writes {@value #NAME}, the values of the MLN window's Parameters tab, in the plug-in's folder. Each line is
 * {@code label;attribute;description;type;value}; the value may be empty, and lines that start with {@code //} are comments.
 */
final class ParametersFile {

	/** The file's name in the plug-in's folder. */
	static final String NAME = "parameters.txt";

	private static final int FIELDS = 5;

	/**
	 * Fields that earlier files have and that never had an effect, so the tab doesn't show them (#4572). Tuffy's limit of
	 * flips stays its own, 10 for each atom: the 100 of those files is far too few for a large network (#4411). Tuffy
	 * calls the other option {@code -activateAll}, so {@code -ActivateAll} never matched.
	 * It has no option for {@code Qualquer}.
	 */
	private static final List<String> REMOVED = Arrays.asList("-ActivateAll", "-maxFlips", "Qualquer");

	private ParametersFile() {
	}

	/**
	 * @param file the file
	 * @return its parameters, in their order. A line in another form is left out: versions up to 1.0.8 saved the file as
	 *         {@code name = value}, and then the window didn't open any more (#3096). The fields that did nothing are left
	 *         out too.
	 * @throws IOException if the file can't be read
	 */
	static List<Parameter> read(File file) throws IOException {
		List<Parameter> parameters = new ArrayList<Parameter>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			String[] fields = line.split(";", FIELDS);
			if (line.startsWith("//") || fields.length < FIELDS || REMOVED.contains(fields[0])) {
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

	/**
	 * Sets Tuffy's options from the parameters: each parameter goes to the option of the same name, such as
	 * {@code -maxTries}. A name that Tuffy doesn't have is left out. An empty text gives nothing: a number keeps
	 * Tuffy's own, and a text is null, because with an empty text Tuffy looked for a predicate without a name (#3096).
	 * @param parameters the parameters, with their values as {@link Parameter#getDefaultValue()}
	 * @param options the options to set
	 * @return the names of the parameters whose value isn't a number although Tuffy needs one; empty if all were taken
	 */
	static List<String> apply(List<Parameter> parameters, CommandOptions options) {
		List<String> wrong = new ArrayList<String>();
		CommandOptions defaults = new CommandOptions();
		for (Parameter parameter : parameters) {
			for (Field field : CommandOptions.class.getFields()) {
				Option option = field.getAnnotation(Option.class);
				if (option == null || !option.name().equals(parameter.getLabel())) {
					continue;
				}
				String given = parameter.getDefaultValue().trim();
				Class<?> type = field.getType();
				try {
					if (type == boolean.class) {
						field.set(options, Boolean.parseBoolean(given));
					} else if (type == String.class) {
						field.set(options, given.isEmpty() ? null : given);
					} else if (given.isEmpty()) {
						field.set(options, field.get(defaults));
					} else if (type == int.class || type == Integer.class) {
						field.set(options, new BigDecimal(given).intValueExact());
					} else if (type == double.class) {
						field.set(options, Double.parseDouble(given));
					}
				} catch (NumberFormatException | ArithmeticException e) {
					wrong.add(parameter.getLabel());
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e); // getFields() gives only public ones
				}
			}
		}
		return wrong;
	}
}
