/*
 * $RCSfile$
 * $Revision: 1670 $
 * $Date: 2009-09-14 11:43:29 -0300 (月, 14 9 2009) $
 *
 * This file is part of NeuralNetworkToolkit.
 *
 */
package unbbayes.datamining.distance;


/**
 * Defines methods for calculating the distance between two vectors.
 * 
 * @version $Revision: 1670 $ $Date: 2009-09-14 11:43:29 -0300 (月, 14 9 2009) $
 * 
 * @author <a href="mailto:hugoiver@yahoo.com.br">Hugo Iver V. Gon&ccedil;alves</a>
 * @author <a href="mailto:rodbra@pop.com.br">Rodrigo C. M. Coimbra</a>
 */
public interface IDistance {
	/**
	 * Calculates the distance between two vectors.
	 * 
	 * @param vector1 First vector.
	 * @param vector2 Second vector.
	 * 
	 * @return The distance between first and second vectors.
	 */
	public float distanceValue(float[] vector1, float[] vector2);

} // IDistance()