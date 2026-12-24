import pytest


@pytest.fixture(scope="session", autouse=True)
def no_settings_of_the_user(tmp_path_factory):
    """UnBBayes' settings folder is a new one: the user's own must not change, nor change a result. Also for fixtures of a whole module."""
    with pytest.MonkeyPatch.context() as m:
        m.setenv("UNBBAYES_CONFIG_DIR", str(tmp_path_factory.mktemp("settings")))
        yield


@pytest.fixture(autouse=True)
def settings_folder(no_settings_of_the_user, tmp_path_factory, monkeypatch):
    """And another one in every test."""
    folder = tmp_path_factory.mktemp("settings")
    monkeypatch.setenv("UNBBAYES_CONFIG_DIR", str(folder))
    return folder
