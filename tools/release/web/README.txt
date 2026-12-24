UnBBayes Web
============

The UnBBayes network editor in your browser, running on your own computer.

Start it (Docker Desktop or Docker Engine with Compose):

    docker compose up

then open http://localhost:8080/ . Networks are kept in the "db" volume between runs;
"docker compose down -v" deletes them.

Without Docker, with Java 21 or later:

    java -jar unbbayes-web-<version>.jar

and open http://localhost:8080/ . Networks then live in memory until you stop it.

Sign-in is off, so the editor listens on this computer only (127.0.0.1). Do not expose it to a
network like this. To let others in, turn sign-in on first:
https://unbbayes.org/unbbayes/developer/web-hosting/#sign-in-on-your-own-server

Documentation: https://unbbayes.org/unbbayes/
Changes: web/CHANGELOG.md in https://github.com/UnBBayes/unbbayes


UnBBayes Web (português)
========================

O editor de redes do UnBBayes no navegador, rodando no seu computador.

Para iniciar (Docker Desktop ou Docker Engine com Compose):

    docker compose up

e abra http://localhost:8080/ . As redes ficam no volume "db" entre execuções;
"docker compose down -v" apaga todas.

Sem Docker, com Java 21 ou mais novo:

    java -jar unbbayes-web-<versão>.jar

e abra http://localhost:8080/ . Nesse caso as redes ficam na memória até você parar o serviço.

O login vem desligado, por isso o editor só aceita conexões deste computador (127.0.0.1). Não o
exponha em uma rede assim. Para outras pessoas usarem, ligue o login antes:
https://unbbayes.org/unbbayes/pt/web-hosting/#login-no-seu-próprio-servidor

RELEASED DEPENDENCIES ONLY (docs/design/versioning.md section 8)
A final release (no -rc, -alpha or -beta in the tag) builds only against released versions: the core,
the MCP module and every other dependency, with no -SNAPSHOT anywhere. Set them on the release branch in
a release commit; main keeps its development versions. The release workflow runs with -Prelease and
fails on a snapshot. A release candidate may use snapshots; its notes must say which.

install-pinned.sh (used by web.yml and web-release.yml): installs the core and the MCP module web/server
names. -SNAPSHOT versions are built from the checkout (main); released versions are built from their tags
(v<core>, mcp-v<mcp>), pinned to commits in web/pins.env on a release branch (versioning.md section 8).
