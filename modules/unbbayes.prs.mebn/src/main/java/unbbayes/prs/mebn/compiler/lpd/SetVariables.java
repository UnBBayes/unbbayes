package unbbayes.prs.mebn.compiler.lpd;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;

/** How many variables a script's sets have, whichever language it is in (#4192). */
public final class SetVariables {

	private final Set<String> own;
	private int most;

	private SetVariables(Set<String> own) {
		this.own = own;
	}

	/**
	 * @param script a node's script; null for none
	 * @param own    the node's own arguments, in lower case; they don't count, because they have a single entity
	 * @return the largest number of variables that a set has together with the sets around it; 0 if there is no set, or if the script has errors
	 */
	public static int most(String script, Set<String> own) {
		SetVariables all = new SetVariables(own);
		if (Lpd2Parser.isLpd2(script)) {
			Lpd2Tree.Script tree = Lpd2Parser.parse(script).getScript();
			if (tree != null) {
				all.in(tree.body, new HashSet<String>());
			}
		} else if (script != null && !script.trim().isEmpty()) {
			LpdTree.Script tree = LpdParser.parse(script).getScript();
			if (tree != null) {
				all.in(tree.body);
			}
		}
		return all.most;
	}

	private void in(LpdTree.Body body) {
		if (body instanceof LpdTree.Let) {
			in(((LpdTree.Let) body).body);
		} else if (body instanceof LpdTree.Case) {
			for (LpdTree.Arm arm : ((LpdTree.Case) body).arms) {
				Set<String> variables = new HashSet<String>();
				for (String name : arm.guard.varset) {
					add(name, variables);
				}
				most = Math.max(most, variables.size());
				in(arm.body);
			}
			in(((LpdTree.Case) body).otherwise);
		}
	}

	private void add(String name, Set<String> variables) {
		String lower = name.toLowerCase(Locale.ROOT);
		if (!own.contains(lower)) {
			variables.add(lower);
		}
	}

	/** @param around the variables of the sets around this part */
	private void in(LpdTree.Node at, Set<String> around) {
		if (at instanceof Lpd2Tree.Block) {
			for (Lpd2Tree.Let let : ((Lpd2Tree.Block) at).lets) {
				in(let.value, around);
			}
			in(((Lpd2Tree.Block) at).distribution, around);
		} else if (at instanceof Lpd2Tree.Case) {
			for (Lpd2Tree.Arm arm : ((Lpd2Tree.Case) at).arms) {
				in(arm.guard, around);
				in(arm.body, around);
			}
			in(((Lpd2Tree.Case) at).otherwise, around);
		} else if (at instanceof Lpd2Tree.Row) {
			for (Lpd2Tree.Entry entry : ((Lpd2Tree.Row) at).entries) {
				in(entry.value, around);
			}
		} else if (at instanceof Lpd2Tree.Noisy) {
			in(((Lpd2Tree.Noisy) at).leak, around);
			for (Lpd2Tree.Cause cause : ((Lpd2Tree.Noisy) at).causes) {
				set(cause.variables, around, cause.where, cause.guard, cause.effect);
			}
		} else if (at instanceof Lpd2Tree.Bins) {
			for (Lpd2Tree.Bin bin : ((Lpd2Tree.Bins) at).bins) {
				in(bin.probability, around);
			}
		} else if (at instanceof Lpd2Tree.Value) {
			in(((Lpd2Tree.Value) at).expression, around);
		} else if (at instanceof Lpd2Tree.Quantified) {
			Lpd2Tree.Set set = ((Lpd2Tree.Quantified) at).set;
			set(set.variables, around, set.where, set.head);
		} else if (at instanceof Aggregated) {
			Lpd2Tree.Set set = ((Aggregated) at).set;
			set(set.variables, around, set.where, set.head);
		} else if (at instanceof LpdTree.And) {
			for (LpdTree.Node operand : ((LpdTree.And) at).operands) {
				in(operand, around);
			}
		} else if (at instanceof LpdTree.Or) {
			for (LpdTree.Node operand : ((LpdTree.Or) at).operands) {
				in(operand, around);
			}
		} else if (at instanceof LpdTree.Not) {
			in(((LpdTree.Not) at).operand, around);
		} else if (at instanceof Lpd2Tree.Compare) {
			in(((Lpd2Tree.Compare) at).left, around);
			in(((Lpd2Tree.Compare) at).right, around);
		} else if (at instanceof LpdTree.Negate) {
			in(((LpdTree.Negate) at).operand, around);
		} else if (at instanceof LpdTree.Binary) {
			in(((LpdTree.Binary) at).left, around);
			in(((LpdTree.Binary) at).right, around);
		} else if (at instanceof Application) {
			for (Argument argument : ((Application) at).args) {
				in(argument == null ? null : argument.value, around);
			}
		} else if (at instanceof Lpd2Tree.ListLiteral) {
			for (LpdTree.Node item : ((Lpd2Tree.ListLiteral) at).items) {
				in(item, around);
			}
		}
	}

	private void set(List<Variable> variables, Set<String> around, LpdTree.Node... parts) {
		Set<String> all = new HashSet<String>(around);
		for (Variable variable : variables) {
			add(variable.name, all);
		}
		most = Math.max(most, all.size());
		for (LpdTree.Node part : parts) {
			in(part, all);
		}
	}
}
