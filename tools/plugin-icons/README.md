# Plug-in icon inventory

`inventory.py` lists the icons every plug-in module under `modules/` shows, for the move from bitmap icons
to SVG icons that follow the light and dark themes ([#478](https://github.com/UnBBayes/unbbayes/issues/478),
split into #1804-#1810).

```bash
python3 tools/plugin-icons/inventory.py          # Markdown table, one row per module
python3 tools/plugin-icons/inventory.py --json   # the full lists, not cut to six items per cell
```

Columns:

| Column | What it counts |
|---|---|
| plugin.xml icons | files named by `<parameter id="icon">`: the plug-in's toolbar button, menu item or tab. An `.svg` there already follows the theme (the core loads it with `SvgIcons.fromUrl`). |
| Bundled bitmaps, bundled SVGs | image files the module ships, outside tests, examples, docs and help pages |
| Image paths in code | image paths written in the module's Java code: icons the plug-in loads itself |
| Core icons, bitmap in core | `IconController` getters the plug-in calls that the core still serves as a bitmap |
| Core icons, SVG in core | the same, already SVG in the core: nothing to do in the plug-in |
| Own IconController getters | getters the plug-in's own `IconController` subclass overrides (UMP-ST, MEBN) |

A plug-in loads its own SVG with `unbbayes.gui.SvgIcons.forPlugin(getClass(), "icons/svg/<name>.svg")`
(core 4.50.0 and later); see "Icons that follow the theme" in `docs/wiki/my-first-plug-in.md`.

Tests: `uv run --no-project --python 3.12 python -m unittest discover -s tools/plugin-icons`.
