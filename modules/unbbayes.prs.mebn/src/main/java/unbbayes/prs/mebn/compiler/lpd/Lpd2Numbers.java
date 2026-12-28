package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ScriptException;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * The script of one node of a network that stands for a number, or that has a parent which does (#2595). It is made ground, as
 * {@link Lpd2Compiler} does it: a set becomes its members, and an observed number becomes its value. What is left goes to the core as a distribution,
 * if it needs the value of a number, or else in a table.
 */
public final class Lpd2Numbers {

	private final SSBNNode node;
	private final Lpd2Compiler compiler;

	private Lpd2Numbers(SSBNNode node, Lpd2Compiler compiler) {
		this.node = node;
		this.compiler = compiler;
	}

	/**
	 * @param node the node of the network, with its parents, which have their names in the node's MFrag
	 * @throws ScriptException if the script is wrong, or gives no distribution in this network; the message is for the user
	 */
	public static Lpd2Numbers of(SSBNNode node) throws ScriptException {
		String source = node.getTableFunction();
		Lpd2Checker.Result script = Lpd2Compiler.check(source, node.getResident());
		if (!script.getErrors().isEmpty()) {
			throw new ScriptException(LpdDiagnostic.inTable(node.getResident().getName(), script.getErrors().get(0).getMessage()));
		}
		try {
			return new Lpd2Numbers(node, Lpd2Compiler.forNumbers(source, script, node));
		} catch (Lpd2Compiler.Stop e) {
			throw new ScriptException(e.getMessage());
		} catch (MEBNException e) {
			throw new IllegalStateException(e); // each parent has its names
		}
	}

	/** @return whether the core has to calculate the node: it stands for a number, or needs the value of one */
	public boolean isForCore() {
		return node.getResident().getNumber() != null || !getValued().isEmpty();
	}

	/** @return the parents whose value the script needs, and that nobody observed; these have to be parents in the network */
	public List<SSBNNode> getValued() {
		return compiler.getValued();
	}

	/** @return the parents that were observed and that the script uses */
	public List<SSBNNode> getObserved() {
		return compiler.getObserved();
	}

	/**
	 * @return for each parent that the script only compares, the ranges that make a difference. In the network, a helper node with a state for each
	 *         range is the parent instead
	 */
	public Map<SSBNNode, BinEdges> getRanges() {
		return compiler.getRanges();
	}

	/** @param helper the helper node for a number of {@link #getRanges()} */
	public void setHelper(SSBNNode number, ProbabilisticNode helper) {
		compiler.setHelper(number, helper);
	}

	/** @return the distribution as the core reads it, with the names of the parents in the network */
	public String write() throws ScriptException {
		return run(compiler::write);
	}

	/** Fills the table, which has all parents of the node as variables. Only if {@link #isForCore()} is false. */
	public void fill(PotentialTable table, BooleanSupplier cancelled) throws ScriptException {
		run(() -> {
			compiler.fillWithHelpers(table, cancelled);
			return null;
		});
	}

	private <T> T run(Supplier<T> step) throws ScriptException {
		try {
			return step.get();
		} catch (Lpd2Compiler.Stop e) {
			throw new ScriptException(e.calculated ? withFindings(e.getMessage()) : e.getMessage());
		}
	}

	/** @return the reason why this node can't be calculated, with the findings that it uses, because one of them can be the reason */
	public String withFindings(String reason) {
		List<String> findings = new ArrayList<String>();
		for (SSBNNode each : getObserved()) {
			findings.add(label(each) + " = " + each.getValue().getName());
		}
		return findings.isEmpty() ? reason : reason + " "
				+ MessageFormat.format(LpdDiagnostic.text("FindingsInFormula"), getLabel(), String.join(", ", findings));
	}

	/** @return what the user should know about the table; complete only when it is written or filled */
	public List<LpdTableWarning> getWarnings() {
		return compiler.getWarnings();
	}

	/** @return the node with its entities, as in {@code Room(R1)} */
	public String getLabel() {
		return label(node);
	}

	/** @return a node with its entities, as in {@code Room(R1)} */
	public static String label(SSBNNode node) {
		List<String> entities = new ArrayList<String>();
		node.getArguments().forEach(each -> entities.add(each.getEntity().getInstanceName()));
		return node.getResident().getName() + "(" + String.join(", ", entities) + ")";
	}
}
