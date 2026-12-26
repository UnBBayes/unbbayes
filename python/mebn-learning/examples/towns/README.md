# Towns and their houses

The tables of [part 7](../../../../docs/tutorials/mebn-learning-own-data-window.md#7-when-most-of-the-rows-matter) of the tutorial *Learn an MTheory from your own data in the UnBBayes window*:
what the most common value of many linked rows is for.

They are made up, and the rule is known: in a cold climate, a town's style is the paint that most of its houses have, and of equally common ones the first by name.
In a hot climate, it is white. In 8 towns of 100 the style is drawn at random instead. [`make_towns.py`](../make_towns.py) makes the files again.
[`towns-choices.json`](../towns-choices.json) has the choices for the command line: the keys, the link, and the paint first in the order.

```sh
uv run mebn-learning learn-data examples/towns towns-model --choices examples/towns-choices.json
```
