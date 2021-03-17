package unbbayes.util;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 *
 * Class that implements a Map based on ArrayList.
 * 
 * @author Paulo Fernando Barbosa Duarte
 * @version 2002-04-03 : initial version
 * 
 * @author cardialfly
 * @version 2021-03-16 : translated to English, deprecated the class, and added
 *          a default implementation of #entrySet()
 * 
 * @deprecated use {@link LinkedHashMap} instead.
 */
@Deprecated(forRemoval = true, since = "4.22.19")
public class ArrayMap<K, V> extends AbstractMap<K, V>
		implements java.io.Serializable {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private ArrayList<K> keys = new ArrayList<K>();

	private ArrayList<V> values = new ArrayList<V>();

	/**
	 * Inserts a key/value pair.
	 *
	 * @param key
	 *            : key to be inserted.
	 * @param value
	 *            : value to be inserted.
	 * @return null if the key did not exist in the collection, otherwise the
	 *         old value.
	 */
	public V put(K key, V value) {
		V result = get(key);
		if (result == null) {
			keys.add(key);
			values.add(value);
		} else
			values.set(keys.indexOf(key), value);
		return result;
	}

	/**
	 * Retrieves the value associated with a key.
	 *
	 * @param key
	 *            key to retrieve the value.
	 * @return the value.
	 */
	public V get(Object key) {
		return keys.contains(key) ? values.get(keys.indexOf(key)) : null;
	}

	/**
	 * Returns an new ArrayList containing the keys.
	 *
	 * @return the keys.
	 */
	public ArrayList<K> getKeys() {
		ArrayList<K> keysArrayList = new ArrayList<K>();
		keysArrayList.addAll(keys);
		return keysArrayList;
	}

	/**
	 *
	 * @return the number of key/value pairs stored in this collection.
	 */
	public int size() {
		return keys.size();
	}

	/**
	 * Removes an entry
	 *
	 * @param key
	 * @return old value associated with the key.
	 */
	public V remove(Object key) {
		V value = get(key);
		if (value != null) {
			keys.remove(key);
			values.remove(value);
		}
		return value;
	}

	/**
	 * Removes all elements in this collection.
	 */
	public void clear() {
		keys.clear();
		values.clear();
	}

	/**
	 * Uses a {@link LinkedHashMap} to instantiate {@link Entry}
	 * 
	 * @deprecated use {@link LinkedHashMap} instead.
	 */
	public Set<Map.Entry<K, V>> entrySet() {
		Map<K, V> ret = new LinkedHashMap<>();
		int size = this.size();
		for (int i = 0; i < size; i++) {
			ret.put(keys.get(i), values.get(i));
		}
		return ret.entrySet();
	}
}