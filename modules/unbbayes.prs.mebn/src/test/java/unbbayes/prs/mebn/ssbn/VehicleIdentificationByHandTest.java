package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

/**
 * The derivation of the VehicleIdentification goldens of {@link HeadlessMebnTest} (#358, #2406 review), in plain Java with no
 * UnBBayes code: an exact enumeration of one object's SSBN, with every table typed from the declarations in
 * {@code examples/mebn/VehicleIdentification/VehicleIdentification.owl} and the evidence of {@code VehicleIdentification.plm}.
 * The test checks the constants of {@link HeadlessMebnTest} against it, so the "derived without UnBBayes" claim is re-run on
 * every build.
 *
 * <p>One object's SSBN: TerrainType(rgn) (evidence), ObjectType(obj) | TerrainType, Weather(rgn), Speed(obj, T0) | ObjectType,
 * TerrainType, Speed(obj, T1) | ObjectType, Speed(obj, T0), TerrainType, MTI(rpt, T0) | Speed(obj, T0) and MTI(rpt, T1) |
 * Speed(obj, T1) (evidence), ImageTypeReport(rpt) | ObjectType, Weather (evidence when given). Until #2419
 * was fixed, the engine had time the other way round (T1 the parent of T0); {@link #posterior} takes the direction as a
 * flag, so that a test can show what the reversed chain gives. With Slow at both times (Obj1) the ObjectType posteriors
 * are the same either way; with Medium then Fast (Obj2) they are not.</p>
 *
 * <p>Index orders: object types {NonVehicle, Tracked, Wheeled} (the engine's order of states), speeds {Stationary, Slow,
 * Medium, Fast, VeryFast}, weather {Clear, Cloudy}.</p>
 */
public class VehicleIdentificationByHandTest {

	static final int NON_VEHICLE = 0, TRACKED = 1, WHEELED = 2;
	static final int STATIONARY = 0, SLOW = 1, MEDIUM = 2, FAST = 3, VERY_FAST = 4;

	private static final double[] WEATHER = { 0.75, 0.25 }; // Clear, Cloudy

	/** ImageTypeReport given [objectType][weather], over {NonVehicle, Tracked, Wheeled}. */
	private static final double[][][] IMAGE = {
			{ { 0.9, 0.05, 0.05 }, { 0.7, 0.15, 0.15 } }, // NonVehicle: clear, cloudy
			{ { 0.05, 0.8, 0.15 }, { 0.1, 0.6, 0.3 } }, // Tracked
			{ { 0.1, 0.1, 0.8 }, { 0.2, 0.2, 0.6 } } }; // Wheeled

	/** MTI = reported, given the speed: P(Slow | speed), P(Medium | speed), P(Fast | speed). */
	static final double[] MTI_SLOW = { 0.01, 0.7, 0.1, 0.05, 0.01 };
	static final double[] MTI_MEDIUM = { 0.01, 0.19, 0.7, 0.2, 0.05 };
	static final double[] MTI_FAST = { 0.01, 0.01, 0.12, 0.7, 0.89 };

	/** The tables of one terrain branch of the declarations. */
	static final class Terrain {
		final double[] objectType; // over {NonVehicle, Tracked, Wheeled}
		final double[][] firstSpeed; // [objectType][speed]: no previous speed
		final double[][][] speed; // [objectType][previous speed][speed]

		Terrain(double[] objectType, double[][] firstSpeed, double[][][] speed) {
			this.objectType = objectType;
			this.firstSpeed = firstSpeed;
			this.speed = speed;
		}
	}

	/** The "else" branches (TerrainType = VeryRough), Rgn1. */
	static final Terrain VERY_ROUGH = new Terrain(new double[] { 0.1, 0.8, 0.1 },
			new double[][] { { 0, 0.2, 0.8, 0, 0 }, { 0.1, 0.85, 0.05, 0, 0 }, { 0, 0.1, 0.8, 0.05, 0.05 } },
			new double[][][] {
					{ { 0.9, 0.1, 0, 0, 0 }, { 0.05, 0.9, 0.05, 0, 0 }, { 0, 0.05, 0.9, 0.05, 0 }, { 0, 0, 0.05, 0.9, 0.05 },
							{ 0, 0, 0, 0.1, 0.9 } }, // NonVehicle (VeryFast: the "Speed = VeryFast" clause)
					{ { 0.9, 0.1, 0, 0, 0 }, { 0.1, 0.85, 0.05, 0, 0 }, { 0.05, 0.1, 0.8, 0.05, 0 }, { 0, 0.05, 0.1, 0.8, 0.05 },
							{ 0, 0.05, 0.05, 0.1, 0.8 } }, // Tracked
					{ { 0.8, 0.2, 0, 0, 0 }, { 0.05, 0.85, 0.05, 0.05, 0 }, { 0, 0.1, 0.8, 0.05, 0.05 }, { 0, 0, 0.15, 0.8, 0.05 },
							{ 0, 0, 0.05, 0.15, 0.8 } } }); // Wheeled

	/** The "TerrainType = Road" branches, Rgn2. */
	static final Terrain ROAD = new Terrain(new double[] { 0.1, 0.1, 0.8 },
			new double[][] { { 0, 0, 0.2, 0.8, 0 }, { 0.1, 0.8, 0.1, 0, 0 }, { 0, 0.05, 0.85, 0.05, 0.05 } },
			new double[][][] {
					{ { 0.9, 0.1, 0, 0, 0 }, { 0.05, 0.9, 0.05, 0, 0 }, { 0, 0.05, 0.9, 0.05, 0 }, { 0, 0, 0.05, 0.9, 0.05 },
							{ 0, 0, 0, 0.05, 0.95 } }, // NonVehicle (VeryFast: the "Speed = VeryFast" clause)
					{ { 0.85, 0.1, 0.05, 0, 0 }, { 0.05, 0.85, 0.1, 0, 0 }, { 0, 0.1, 0.85, 0.05, 0 }, { 0, 0.05, 0.1, 0.8, 0.05 },
							{ 0, 0, 0.05, 0.15, 0.8 } }, // Tracked
					{ { 0.8, 0.1, 0.1, 0, 0 }, { 0, 0.85, 0.1, 0.05, 0 }, { 0, 0.05, 0.85, 0.05, 0.05 }, { 0, 0, 0.1, 0.8, 0.1 },
							{ 0, 0, 0, 0.1, 0.9 } } }); // Wheeled

	/**
	 * The posterior of ObjectType(obj), by summing the joint over every combination of the hidden nodes.
	 *
	 * @param image    the observed image type (an object-type index), or -1 for no image report
	 * @param reversed false for the declared chain (Speed(T0) first, Speed(T1) given it), true for the one the engine had
	 *                 before #2419 was fixed (Speed(T1) first, Speed(T0) given it)
	 */
	static double[] objectType(Terrain t, double[] mtiT0, double[] mtiT1, int image, boolean reversed) {
		return posterior(t, mtiT0, mtiT1, image, reversed, false);
	}

	/** The posterior of ObjectType(obj), or of Speed(obj, T1) if {@code speedT1}; the other parameters as {@link #objectType}'s. */
	private static double[] posterior(Terrain t, double[] mtiT0, double[] mtiT1, int image, boolean reversed, boolean speedT1) {
		double[] p = new double[speedT1 ? 5 : 3];
		double z = 0;
		for (int o = 0; o < 3; o++) {
			for (int w = 0; w < 2; w++) {
				for (int s0 = 0; s0 < 5; s0++) {
					for (int s1 = 0; s1 < 5; s1++) {
						double chain = reversed ? t.firstSpeed[o][s1] * t.speed[o][s1][s0] : t.firstSpeed[o][s0] * t.speed[o][s0][s1];
						double x = t.objectType[o] * WEATHER[w] * chain * mtiT0[s0] * mtiT1[s1];
						if (image >= 0) {
							x *= IMAGE[o][w][image];
						}
						p[speedT1 ? s1 : o] += x;
						z += x;
					}
				}
			}
		}
		for (int k = 0; k < p.length; k++) {
			p[k] /= z;
		}
		return p;
	}

	/** The constants of {@link HeadlessMebnTest} are the enumeration's, to 1e-9. */
	@Test
	public void goldensOfHeadlessMebnTestAreThisDerivation() {
		double tol = 1e-9;
		assertArrayEquals(HeadlessMebnTest.OBJ1, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, -1, false), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ2, objectType(ROAD, MTI_MEDIUM, MTI_FAST, -1, false), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ1_WHEELED_IMAGE, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, WHEELED, false), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ1_TRACKED_IMAGE, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, TRACKED, false), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ2_TRACKED_IMAGE, objectType(ROAD, MTI_MEDIUM, MTI_FAST, TRACKED, false), tol);
		double[] s = posterior(VERY_ROUGH, MTI_SLOW, MTI_SLOW, WHEELED, false, true);
		// from this class's order of the speeds to the engine's: Fast, Medium, Slow, Stationary, VeryFast
		assertArrayEquals(HeadlessMebnTest.OBJ1_SPEED_T1_WHEELED_IMAGE, new double[] { s[3], s[2], s[1], s[0], s[4] }, tol);
	}

	/**
	 * What the engine gave while time ran backwards (#2419): the same for Obj1 (Slow at both times), other values for Obj2.
	 */
	@Test
	public void timeDirectionMattersForObj2Only() {
		double tol = 1e-9;
		assertArrayEquals(HeadlessMebnTest.OBJ1, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, -1, true), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ1_WHEELED_IMAGE, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, WHEELED, true), tol);
		assertArrayEquals(HeadlessMebnTest.OBJ1_TRACKED_IMAGE, objectType(VERY_ROUGH, MTI_SLOW, MTI_SLOW, TRACKED, true), tol);
		assertArrayEquals(new double[] { 0.185616191, 0.012708524, 0.801675285 }, objectType(ROAD, MTI_MEDIUM, MTI_FAST, -1, true), tol);
		assertArrayEquals(new double[] { 0.112574698, 0.0770761563, 0.810349146 },
				objectType(ROAD, MTI_MEDIUM, MTI_FAST, TRACKED, true), tol);
	}
}
