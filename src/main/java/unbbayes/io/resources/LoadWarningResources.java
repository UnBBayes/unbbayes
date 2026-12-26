package unbbayes.io.resources;

import java.util.ListResourceBundle;

/**
 * Messages of the non-fatal problems found while loading a file ({@link unbbayes.io.LoadWarning},
 * issues #116 and #120), in English. The keys are the codes of the warnings, and the values are
 * {@link java.text.MessageFormat} patterns whose arguments are described at each code (so a quote
 * that is part of the text is written as two quotes, ''). The Portuguese messages are in
 * {@link LoadWarningResources_pt}, with the same keys.
 * <br/><br/>
 * Swing-free: part of the core.
 */
public class LoadWarningResources extends ListResourceBundle {

	/*
	 * (non-Javadoc)
	 * @see java.util.ListResourceBundle#getContents()
	 */
	protected Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		// the line of a warning, before its message: {0} line
		{"line", "Line {0}: "},

		// .dne
		{"dne.stateTitles.mismatch", "Node {0} has {1} states and {2} state titles: the titles were ignored"
				+ " and the states keep their identifiers."},
		{"dne.stateTitles.duplicate", "The state titles of node {0} are not unique ({1}): the titles were"
				+ " ignored and the states keep their identifiers."},
		{"dne.block.ignored", "UnBBayes does not read the {3,choice,0#\"{0}\" blocks|1#user-defined fields"
				+ " (\"user\" blocks)} of nodes, which were ignored in {1,choice,1#1 node|1<{1} nodes}: {2}."
				+ " Saving the file does not write them."},
		{"dne.decisionPolicy.ignored", "The policy of decision node {0} (its \"{1}\", from a network solved"
				+ " by Netica) was ignored: UnBBayes computes the policy when it compiles the network."},
		{"dne.kind.readAsChance", "Node {0} has kind = {1}, which UnBBayes does not know (older versions of"
				+ " Netica write ASSUME): it was loaded as a chance node, and saving the file writes it as one"
				+ " (kind = NATURE)."},
		{"dne.probs.missing", "The file has no probability table for {0,choice,1#node {1}|1<{0} nodes: {1}}. As in Netica, all"
				+ " states of such a node are equally likely."},
		{"dne.probs.undefined", "The {0,choice,1#table of node {1} has|1<tables of {0} nodes have} cases without probabilities (@undef){0,choice,1#|1<: {1}}."
				+ " UnBBayes made all states equally likely there. Please fill them in."},
		{"dne.equation.only", "{0,choice,1#Node {1} has an equation and no table|1<{0} nodes have an equation and no table: {1}}."
				+ " UnBBayes does not read equations and gave all states the same probability, which is not what Netica calculates."
				+ " Fill in {0,choice,1#its table|1<their tables} before you use the answers."},
		{"dne.ranges.leftOut", "{0,choice,1#Node {1} has names for its states and also number ranges.|1<{0} nodes have names for"
				+ " their states and also number ranges: {1}.} UnBBayes uses the names and leaves the ranges out. Saving the file does"
				+ " not write them.{2,choice,0#|0< The number of names and the number of ranges differ in: {3}.}"},
		{"dne.evidence.leftOut", "The file has evidence for {0,choice,1#node {1}|1<{0} nodes: {1}}. Opening the file does not enter"
				+ " it, so the answers do not count it. Saving the file does not write it."},
		{"dne.evidence.entered", "The file has evidence for {0,choice,1#node {1}|1<{0} nodes: {1}}. UnBBayes enters it when the network"
				+ " is compiled for the first time, so the answers count it. Saving the file does not write it."},
		{"dne.evidence.notUsed", "UnBBayes cannot use this evidence of the file: {1}. It is not a state of the node, the number of a state"
				+ " (counted from 0), a measured value in one of its ranges, or a likelihood for each state, so the answers do not count it."
				+ " Saving the file does not write it."},

		// .net
		{"net.hierarchyLabels.repaired", "The node hierarchy was written by an older version without escapes:"
				+ " {0,choice,1#1 label was read as a folder|1<{0} labels were read as folders} and repaired ({1})."
				+ " Saving the file writes them escaped."},
		{"net.unescapedQuote", "The {1,choice,0#explanation description|1#explanation phrase for {2}} of node"
				+ " {0} has a quote that is not escaped (a file written by an older version): only \"{3}\" was"
				+ " read, and the rest of the line was ignored: {4}"},
		{"net.huginDeclarations.ignored", "HUGIN-specific declarations ({2}) of {0,choice,1#1 node|1<{0} nodes}"
				+ " were ignored: {1}. Saving the file does not write them."},
		{"net.potential.empty", "The potential of node {0} is empty: its table was left empty, please fill it"
				+ " in before compiling the network."},

		// numbers, in .net and XMLBIF
		{"numeric.leftOut", "The distribution of node {0} could not be read: {1} The node was opened with the states"
				+ " and the table that the file has. Saving the file does not write the distribution."},
		{"numeric.calculatedAgain", "The table of node {0} was not the one that its distribution gives, so it was"
				+ " calculated again."},
		{"numeric.notCalculated", "The tables could not be calculated from the distributions. The network was opened"
				+ " with the tables that the file has. The reason: {0}"},

		// XMLBIF
		{"numeric.notRead", "The distributions in the file could not be read. The network was opened with the states and"
				+ " the tables that the file has. Saving the file does not write the distributions."},
		{"numeric.noNode", "The file has a distribution for node {0}, but no node with this name, so the distribution was"
				+ " not opened. Saving the file does not write it."},
		{"xmlbif.version.fallback", "The file declares XMLBIF version {0}, but it was read as XMLBIF {1} (the"
				+ " version whose format it has): please check the network. Saving the file writes XMLBIF 0.6."},
	};
}
