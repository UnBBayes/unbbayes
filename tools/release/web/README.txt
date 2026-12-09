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

There is no login yet, so the editor listens on this computer only (127.0.0.1). Do not expose
it to a network.

Documentation: https://unbbayes.github.io/unbbayes/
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

Ainda não há login, por isso o editor só aceita conexões deste computador (127.0.0.1). Não o
exponha em uma rede.
