"""UnBBayes for Python: a thin client over the UnBBayes web server's REST API v1.

This is the package's skeleton (issue #1354). The client itself, with names that mirror the MCP
tools and the REST v1 actions (``open_network``, ``set_evidence``, ``query``...), comes with
python-0.1.0 (#1320), once the REST v1 design (#1329) is accepted.
"""

__all__ = ["__version__"]

#: The package version, kept in step with ``pyproject.toml`` (checked by the tests).
__version__ = "0.1.0.dev0"
