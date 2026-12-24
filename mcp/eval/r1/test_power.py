"""Tests for the made-up studies behind the power figures (#2853). Needs numpy and scipy (pgmpy's).
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_power)"""
import os
import unittest

try:
    import numpy as np
    import power
except ImportError:
    power = None

HERE = os.path.dirname(os.path.abspath(__file__))


@unittest.skipIf(power is None, "needs numpy and scipy")
class Power(unittest.TestCase):

    def setUp(self):
        self.asked = power.questions(os.path.join(HERE, "t1-manifest.json"))

    def test_an_accuracy_is_an_average_over_networks_and_questions(self):
        ids, networks, width = self.asked
        x = np.log(width) - np.log(width).mean()
        a, b = power.line_for(0.6, 0.2, x, width <= 4, width >= 8)
        code = np.unique(networks, return_inverse=True)[1]
        rng = np.random.default_rng(1)
        chance = np.mean([power.special.expit(a + b * x + power.effects(rng, code)) for _ in range(4000)], axis=0)
        self.assertAlmostEqual(chance[width <= 4].mean(), 0.6, delta=0.01)
        self.assertAlmostEqual(chance[width >= 8].mean(), 0.2, delta=0.01)

    def test_clear_cases_and_a_fixed_seed(self):
        clear = power.h2_power((.8, .1, 1., 1.), self.asked, 5)
        self.assertEqual(list(clear), [1, 1, 1])
        self.assertEqual(list(power.h2_power((.5, .5, .95, .6), self.asked, 5)[1:]), [0, 0])
        case = (.6, .4, .95, .95)
        self.assertEqual(list(power.h2_power(case, self.asked, 4)), list(power.h2_power(case, self.asked, 4)))


if __name__ == "__main__":
    unittest.main()
