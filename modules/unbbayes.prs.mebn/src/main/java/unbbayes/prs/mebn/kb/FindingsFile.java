package unbbayes.prs.mebn.kb;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import unbbayes.io.exception.UBIOException;

/**
 * A file of findings as its lines say it, before any knowledge base has read it (#3388). A knowledge base can drop or accept a
 * line without a word, so {@link FindingsLoad} compares these statements with the model first.
 *
 * @see KnowledgeBase#readFindings(File)
 */
public abstract class FindingsFile {

	/** One statement of the file. */
	public static final class Statement {

		private final int line;
		private final String name;
		private final List<String> arguments;
		private final String value;
		private boolean variable;

		/**
		 * A statement that is neither an entity nor an observation, such as a rule. It is loaded without being checked.
		 *
		 * @param line the line where it starts, from 1
		 */
		public Statement(int line) {
			this(line, null, Collections.<String>emptyList(), null);
		}

		/**
		 * @param line      the line where it starts, from 1
		 * @param name      the name of a node, or of a type for a line that declares an entity
		 * @param arguments the names of the entities
		 * @param value     what the file says it is; "true" or "false" for a relation
		 */
		public Statement(int line, String name, List<String> arguments, String value) {
			this.line = line;
			this.name = name;
			this.arguments = arguments;
			this.value = value;
		}

		/**
		 * A finding or an entity with a name that starts with {@code ?}, which the knowledge base reads as a variable: it would say the same of every
		 * entity (#4424). Such a line isn't loaded.
		 */
		public static Statement variable(int line, String name, List<String> arguments, String value) {
			Statement statement = new Statement(line, name, arguments, value);
			statement.variable = true;
			return statement;
		}

		/** @return whether this was made by {@link #variable(int, String, List, String)} */
		public boolean isVariable() {
			return variable;
		}

		/** @return the line where it starts, from 1 */
		public int getLine() {
			return line;
		}

		/** @return the name of the node or the type; null for a statement that isn't checked */
		public String getName() {
			return name;
		}

		/** @return the names of the entities, in the file's order */
		public List<String> getArguments() {
			return arguments;
		}

		/** @return the value, "true" or "false" for a relation */
		public String getValue() {
			return value;
		}

		/** @return the observation as the lists show it, such as "StarshipClass(ST1) = Freighter" */
		@Override
		public String toString() {
			return name + "(" + String.join(", ", arguments) + ") = " + value;
		}
	}

	/** The file stops making sense, so nothing of it can be used. */
	public static class UnreadableException extends UBIOException {

		private static final long serialVersionUID = 1L;

		private final int line;

		/**
		 * @param file the file
		 * @param line the line where it stops making sense, from 1
		 */
		public UnreadableException(File file, int line) {
			super(file.getName() + " couldn't be read: it stops making sense at line " + line + ". Nothing was loaded.");
			this.line = line;
		}

		/** @return the line where the file stops making sense, from 1 */
		public int getLine() {
			return line;
		}
	}

	/** @return the statements, in the file's order */
	public abstract List<Statement> getStatements();

	/**
	 * Whether two names are one entity in the file. The model doesn't tell capitals apart, but a file can (#3498).
	 *
	 * @param one   a name in the file
	 * @param other another one
	 * @return by default, whether they are the same without regard to capitals
	 */
	public boolean isSameEntity(String one, String other) {
		return one.equalsIgnoreCase(other);
	}

	/**
	 * Writes a file with the same statements, for the knowledge base to load.
	 *
	 * @param target  the file to write
	 * @param leftOut the statements that it doesn't get
	 */
	public abstract void write(File target, Collection<Statement> leftOut) throws IOException;
}
