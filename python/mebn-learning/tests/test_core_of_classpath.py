"""The helper of test_query_findings_java.py that looks for a class of the core; it needs no Java, so it runs in the usual suite (#1438)."""

import os
import zipfile

import pytest
import test_query_findings_java as java

CLASS = "unbbayes/prs/bn/ImpossibleEvidenceException.class"


@pytest.mark.parametrize("where", ["folder", "jar", None])
def test_the_class_path_may_have_folders_and_jars(tmp_path, monkeypatch, where):
    """docs/export-mtheory.md gives a folder of classes, then jars; an entry that isn't there does no harm."""
    folder, jar = tmp_path / "classes", tmp_path / "core.jar"
    (folder / CLASS).parent.mkdir(parents=True)
    if where == "folder":
        (folder / CLASS).write_bytes(b"x")
    with zipfile.ZipFile(jar, "w") as zf:
        zf.writestr(CLASS if where == "jar" else "other", b"x")
    monkeypatch.setenv("MEBN_LEARNING_CLASSPATH", os.pathsep.join(map(str, (folder, tmp_path / "none.jar", jar))))
    assert java.core_repeats_the_calculation() is (where is not None)
