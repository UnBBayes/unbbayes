package unbbayes.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * This is an iterator of List<List<T>>
 * 
 * @param <T>
 */
public class Combination<T> implements Iterator<List<T>> {

	final List<List<T>> listContent;
	final int[] coord;

	/**
	 * This is an iterator of List<List<T>>
	 * 
	 * @param combination
	 */
	public Combination(List<List<T>> combination) {
		this.listContent = combination;
		// arrays in java are initialized with zeros
		this.coord = new int[combination.size()];
	}

	@Override
	public List<T> next() {

		// double-checking, for defensive programming
		// and by contract of iterators...
		if (!hasNext()) {
			throw new NoSuchElementException();
		}

		// obtain the next element in the iteration
		List<T> result = new ArrayList<T>(coord.length);
		for (int i = 0; i < coord.length; i++) {
			result.add(listContent.get(i).get(coord[i]));
		}

		// The last index increases quickly, and 1st index increases slowly
		for (int i = coord.length - 1; i >= 0; i--) {
			coord[i]++;
			if (coord[i] >= listContent.get(i).size() && i > 0) {
				coord[i] %= listContent.get(i).size();
			} else {
				break;
			}
		}

		return result;
	}

	/**
	 * The last index increases quickly, and 1st index increases slowly. The
	 * iteration will finish when the 1st index is at the end.
	 */
	@Override
	public boolean hasNext() {
		return coord[0] < listContent.get(0).size();
	}
}