package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A parent as the text names it: a bare name in a plain network, a name with its arguments in a MEBN script. */
public final class ParentReference {

	private final String name;
	private final List<String> arguments;

	/** @param arguments null for a bare name */
	public ParentReference(String name, List<String> arguments) {
		this.name = name;
		this.arguments = arguments == null ? null : Collections.unmodifiableList(new ArrayList<String>(arguments));
	}

	public String getName() {
		return name;
	}

	/** @return the arguments, or null for a bare name */
	public List<String> getArguments() {
		return arguments;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ParentReference && toString().equals(other.toString());
	}

	@Override
	public int hashCode() {
		return toString().hashCode();
	}

	/** @return the text, with names in back-quotes where they need them */
	@Override
	public String toString() {
		if (arguments == null) {
			return Tokens.quoted(name);
		}
		StringBuilder text = new StringBuilder(Tokens.quoted(name)).append('(');
		for (String argument : arguments) {
			text.append(text.charAt(text.length() - 1) == '(' ? "" : ", ").append(Tokens.quoted(argument));
		}
		return text.append(')').toString();
	}
}
