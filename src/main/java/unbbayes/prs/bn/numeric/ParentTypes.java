package unbbayes.prs.bn.numeric;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the parser asks about the parents of a node, to tell a numeric parent from a discrete one and to check state names. */
public interface ParentTypes {

	/** @return the type of a numeric parent, or null if there is no numeric parent of this name */
	NumericType numericType(ParentReference parent);

	/** @return the states of a discrete parent, or null if there is no discrete parent of this name */
	List<String> states(ParentReference parent);

	/**
	 * @return whether this is a parent that is written with arguments, as in a MEBN script. It then wins over a function or
	 *         a family with the same name
	 */
	default boolean takesArguments(String name) {
		return false;
	}

	/** The parents of a node in a plain network, by name. */
	static ParentTypes of(Map<String, NumericType> numeric, Map<String, List<String>> discrete) {
		Map<String, NumericType> types = new HashMap<String, NumericType>(numeric);
		Map<String, List<String>> states = new HashMap<String, List<String>>(discrete);
		return new ParentTypes() {
			@Override
			public NumericType numericType(ParentReference parent) {
				return parent.getArguments() == null ? types.get(parent.getName()) : null;
			}

			@Override
			public List<String> states(ParentReference parent) {
				return parent.getArguments() == null ? states.get(parent.getName()) : null;
			}
		};
	}
}
