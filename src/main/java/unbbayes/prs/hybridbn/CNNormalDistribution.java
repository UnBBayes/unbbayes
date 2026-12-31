package unbbayes.prs.hybridbn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.util.SortUtil;

/**
 * This class represents the continuous node normal distribution. 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
 */
public class CNNormalDistribution {
	
	protected ContinuousNode cNode;
	protected NormalDistributionFunction[] ndfList;
	
	protected List<Node> discreteParentList;
	
	public List<Node> getDiscreteParentList() {
		return discreteParentList;
	}

	protected List<Node> continuousParentList;
	
	public List<Node> getContinuousParentList() {
		return continuousParentList;
	}

	protected int[] factors;
	
	public CNNormalDistribution(ContinuousNode cNode) {
		this.cNode = cNode;
		refreshParents();
	}
	
	/**
	 * Must be called when there is some change in the parents.
	 * The order of discrete parents list and continuous parents list is
	 * always ascendent by its name. This is important to know to which parent 
	 * the respective index refers. 
	 */
	public void refreshParents() {
		discreteParentList = new ArrayList<Node>();
		continuousParentList = new ArrayList<Node>();
		for (Node node : cNode.getParents()) {
			if (node.getType() == Node.CONTINUOUS_NODE_TYPE) {
				continuousParentList.add(node);
			} else {
				discreteParentList.add(node);
			}
		} 
		SortUtil.sortNodeListByName(discreteParentList);
		SortUtil.sortNodeListByName(continuousParentList);
		
		calculateFactors();
		if (discreteParentList.size() > 0) {
			int lastNode = factors.length - 1;
			int ndfListSize = factors[lastNode] * discreteParentList.get(lastNode).getStatesSize();
			ndfList = new NormalDistributionFunction[ndfListSize];
			for (int i = 0; i < ndfList.length; i++) {
				ndfList[i] = new NormalDistributionFunction();
			}
		} else {
			// There is just one normal distribution
			ndfList = new NormalDistributionFunction[1];
			ndfList[0] = new NormalDistributionFunction();
		}
	}
	
	/**
	 * Set the constant that multiplies the continuous parent node at index to the 
	 * given value for the given combination of discrete parent node's states, 
	 * which is the multidimensional coordinate.
	 * @param constantIndex The continuous parent node index.
	 * @param value The new value for the constant.
	 * @param multidimensionalCoord The multidimensional coordinate which is the 
	 * state associated with each possible discrete parent node.
	 */
	public void setConstantAt(int constantIndex, double value, int[] multidimensionalCoord) {
		ndfList[getLinearCoord(multidimensionalCoord)].setConstantAt(constantIndex, value);
	}
	
	/**
	 * Set the constant that multiplies the continuous parent node at index to the 
	 * given value for the given combination of discrete parent node's states, 
	 * which is the multidimensional coordinate.
	 * @param constantIndex The continuous parent node index.
	 * @param value The new value for the constant.
	 * @param index The index which is the state associated with each possible 
	 * discrete parent node.
	 */
	public void setConstantAt(int constantIndex, double value, int index) {
		ndfList[index].setConstantAt(constantIndex, value);
	}
	
	public double getConstantAt(int constantIndex, int[] multidimensionalCoord) {
		return ndfList[getLinearCoord(multidimensionalCoord)].getConstantAt(constantIndex);
	}
	
	public double getConstantAt(int constantIndex, int index) {
		return ndfList[index].getConstantAt(constantIndex);
	}
	
	public int getConstantListSize() {
		return continuousParentList.size();
	}
	
	/**
	 * Set the normal distribution mean for the given combination of discrete 
	 * parent node's states, which is the multidimensional coordinate.
	 * @param mean The normal distribution mean.
	 * @param multidimensionalCoord The multidimensional coordinate which is the 
	 * state associated with each possible discrete parent node.
	 */
	public void setMean(double mean, int[] multidimensionalCoord) {
		ndfList[getLinearCoord(multidimensionalCoord)].setMean(mean);
	}
	
	/**
	 * Set the normal distribution mean for the given combination of discrete 
	 * parent node's states, which is represented by the given index.
	 * @param mean The normal distribution mean.
	 * @param index The index which is the state associated with each possible 
	 * discrete parent node.
	 */
	public void setMean(double mean, int index) {
		ndfList[index].setMean(mean);
	}
	
	public double getMean(int[] multidimensionalCoord) {
		return ndfList[getLinearCoord(multidimensionalCoord)].getMean();
	}
	
	public double getMean(int index) {
		return ndfList[index].getMean();
	}

	/**
	 * Set the normal distribution variance for the given combination of discrete 
	 * parent node's states, which is the multidimensional coordinate.
	 * @param variance The normal distribution variance.
	 * @param multidimensionalCoord The multidimensional coordinate which is the 
	 * state associated with each possible discrete parent node.
	 */
	public void setVariance(double variance, int[] multidimensionalCoord) {
		ndfList[getLinearCoord(multidimensionalCoord)].setVariance(variance);
	}
	
	/**
	 * Set the normal distribution variance for the given combination of discrete 
	 * parent node's states, which is represented by the given index.
	 * @param variance The normal distribution variance.
	 * @param index The index which is the state associated with each possible 
	 * discrete parent node.
	 */
	public void setVariance(double variance, int index) {
		ndfList[index].setVariance(variance);
	}
	
	public double getVariance(int[] multidimensionalCoord) {
		return ndfList[getLinearCoord(multidimensionalCoord)].getVariance();
	}
	
	public double getVariance(int index) {
		return ndfList[index].getVariance();
	}
	
	/**
	 * Calculate the factors necessary to transform the linear coordinate into a multidimensional 
	 * one (which is the the state for each possible discrete parent node).
	 * FactorForNode[i + 1] = ProductOf(NumberOfStates[i]), for all previous discrete 
	 * parent nodes (i).
	 */
	protected void calculateFactors() {
		int size = discreteParentList.size();
		if (factors == null || factors.length != size) {
		   factors = new int[size];
		}
		// If there is no discrete parent, then there is only one normal distribution
		if (size == 0) {
			factors = new int[1];
		}
	
		factors[0] = 1;
		Node node;
		for (int i = 1; i < size; i++) {
			node = discreteParentList.get(i-1);
			factors[i] = factors[i-1] * node.getStatesSize();
		}
	}
	
	/**
	 * Get the linear coordinate from the multidimensional one.
	 * LinearCoord = SumOf(StateOf[i] * FactorOf[i]), for all 
	 * possible discrete parent nodes (i).
	 * 
	 * @param multidimensionalCoord Multidimensional coordinate (represented by the state for
	 * each discrete parent node).
	 * @return The corresponding linear coordinate.
	 */
	public  int getLinearCoord(int multidimensionalCoord[]) {
		calculateFactors();
		int coordLinear = 0;
		int size = discreteParentList.size();
		for (int v = 0; v < size; v++) {
			coordLinear += multidimensionalCoord[v] * factors[v];
		}
		return coordLinear;
	}

	/**
	 * Get the multidimensional coordinate from the linear one.
	 * 
	 * @param linearCoord The linear coordinate.
	 * @return The corresponding multidimensional coordinate.
	 */
	public  int[] getMultidimensionalCoord(int linearCoord) {
		calculateFactors();
		int factorI;
		int size = discreteParentList.size();
		int multidimensionalCoord[] = new int[size];
		int i = size - 1;
		while (linearCoord != 0) {
			factorI = factors[i];
			multidimensionalCoord[i--] = linearCoord / factorI;
			linearCoord %= factorI;
		}
		return multidimensionalCoord;
	}
	
	/**
	 * Returns the number of normal distribution functions.
	 * @return The number of normal distribution functions.
	 */
	public int functionSize() {
		return ndfList.length;
	}
	
	/** The normal distributions of all combinations of the parents' states, to put back later (issues #3483 and #4974). */
	public static final class Functions {
		private final NormalDistributionFunction[] list;
		/** The parents in the order by which {@link #list} is laid out, and the number of states of the discrete ones. */
		private final List<Node> discrete;
		private final List<Node> continuous;
		private final int[] states;

		private Functions(NormalDistributionFunction[] list, List<Node> discrete, List<Node> continuous) {
			this.list = list;
			this.discrete = new ArrayList<Node>(discrete);
			this.continuous = new ArrayList<Node>(continuous);
			this.states = new int[discrete.size()];
			for (int i = 0; i < states.length; i++) {
				states[i] = discrete.get(i).getStatesSize();
			}
		}

		/** @return whether both hold the same means, variances and constants, for the same parents */
		public boolean sameAs(Functions other) {
			if (other == null || other.list.length != list.length || !discrete.equals(other.discrete)
					|| !continuous.equals(other.continuous) || !Arrays.equals(states, other.states)) {
				return false;
			}
			for (int i = 0; i < list.length; i++) {
				// by bits, so that a value that is not a number is the same as itself
				if (Double.compare(list[i].getMean(), other.list[i].getMean()) != 0
						|| Double.compare(list[i].getVariance(), other.list[i].getVariance()) != 0
						|| !Arrays.equals(list[i].constantList, other.list[i].constantList)) {
					return false;
				}
			}
			return true;
		}
	}

	/** @return a copy of the functions as they are now, which later changes of this distribution don't touch */
	public Functions getFunctions() {
		NormalDistributionFunction[] copies = new NormalDistributionFunction[ndfList.length];
		for (int i = 0; i < copies.length; i++) {
			copies[i] = new NormalDistributionFunction();
			copy(ndfList[i], copies[i]);
			copies[i].constantList = ndfList[i].constantList.clone();
		}
		return new Functions(copies, discreteParentList, continuousParentList);
	}

	/**
	 * Puts functions back that a change of the parents had replaced. Each number goes to the same combination of parent states, and
	 * each constant to the same parent, also if a parent was renamed, which changes the order in which they are laid out. Nothing is
	 * written if the node has other parents now, or one of them another number of states: better the numbers of a new distribution
	 * than numbers in the wrong places.
	 * @param functions from {@link #getFunctions()}
	 */
	public void setFunctions(Functions functions) {
		if (!sameNodes(discreteParentList, functions.discrete) || !sameNodes(continuousParentList, functions.continuous)) {
			return;
		}
		for (int i = 0; i < functions.states.length; i++) {
			if (functions.discrete.get(i).getStatesSize() != functions.states[i]) {
				return;
			}
		}
		for (int index = 0; index < ndfList.length; index++) {
			// the same states of the same parents, in the order the saved ones were laid out
			int rest = index;
			int[] states = new int[discreteParentList.size()];
			for (int i = 0; i < states.length; i++) {
				int count = discreteParentList.get(i).getStatesSize();
				states[i] = rest % count;
				rest /= count;
			}
			int from = 0;
			int factor = 1;
			for (int i = 0; i < functions.states.length; i++) {
				from += factor * states[discreteParentList.indexOf(functions.discrete.get(i))];
				factor *= functions.states[i];
			}
			NormalDistributionFunction saved = functions.list[from];
			copy(saved, ndfList[index]);
			for (int i = 0; i < continuousParentList.size(); i++) {
				ndfList[index].constantList[i] = saved.constantList[functions.continuous.indexOf(continuousParentList.get(i))];
			}
		}
	}

	private static boolean sameNodes(List<Node> now, List<Node> saved) {
		return now.size() == saved.size() && now.containsAll(saved);
	}

	/** Copies the mean and the variance. */
	private static void copy(NormalDistributionFunction from, NormalDistributionFunction to) {
		to.setMean(from.getMean());
		to.setVariance(from.getVariance());
	}

	/**
	 * Follows SumOf(k[i] * CPND[i]) + N(mean, variance), for all continuous node (i). 
	 * CPND is the continuous parent node distribution. 
	 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
	 *
	 */
	protected class NormalDistributionFunction {
		// Constant used to multiply the continuous parent distribution.
		protected double[] constantList;
		// The normal distribution associated with this function.
		protected NormalDistribution normalDistribution;
		
		public NormalDistributionFunction() {
			constantList = new double[continuousParentList.size()];
			for (int i = 0; i < constantList.length; i++) {
				constantList[i] = 0;
			}
			normalDistribution = new NormalDistribution();
		}
		
		/**
		 * Set the normal distribution mean.
		 * @param mean The normal distribution mean.
		 */
		public void setMean(double mean) {
			normalDistribution.setMean(mean);
		}
		
		public double getMean() {
			return normalDistribution.getMean();
		}
		
		/**
		 * Set the normal distribution variance.
		 * @param variance The normal distribution variance.
		 */
		public void setVariance(double variance) {
			normalDistribution.setVariance(variance);
		}
		
		public double getVariance() {
			return normalDistribution.getVariance();
		}
		
		/**
		 * Set the given constant for the given value. 
		 * @param index The constant index.
		 * @param value The new constant value. 
		 */
		public void setConstantAt(int index, double value) {
			constantList[index] = value;
		}
		
		public double getConstantAt(int index) {
			return constantList[index];
		}
		
	}

}
