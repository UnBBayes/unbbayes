# syntax=docker/dockerfile:1.7
# The web version in one image: the service with the editor inside its jar (design D11, issue #825).
# Built from the repository root (the pinned core and MCP come from their release tags, below):
#   docker build -f web/Dockerfile .
# Most people use web/compose.yaml instead, which also starts PostgreSQL.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# The released versions this build is made from (Web rc2, versioning.md section 8): the core and the MCP
# module are built from their release tags, not from this branch's tree. Each tag is pinned to its commit
# too, because a tag can move: the build fails if a tag no longer points at CORE_SHA / MCP_SHA.
# tools/release/web/install-pinned.sh reads these same lines, so CI and the image use one source.
ARG CORE_REF=v4.48.85
ARG CORE_SHA=2951ec437ea15c1b223bae35e20101f519474582
ARG MCP_REF=mcp-v1.0.0
ARG MCP_SHA=4bc0099977c975921e4219ed0f08762b38806bd9
# A local Maven repository inside the image, so the core installed here is still there in the
# next layer, and the core's layer is reused when only web/ changes.
ENV MAVEN_OPTS="-Dmaven.repo.local=/m2"

# The core and the MCP module come from tools/release/web/install-pinned.sh, the one place that decides
# whether each is built from this checkout (main: -SNAPSHOTs) or from its release tag (a release branch
# that pins released versions, versioning.md section 8), and that installs the core the MCP module pins.
# It needs python3 (to read the poms) and git (to fetch a tag), which this image lacks or has: python3 is added.
RUN apt-get update && apt-get install -y --no-install-recommends python3 && rm -rf /var/lib/apt/lists/*
COPY pom.xml ./
COPY lib lib
COPY src src
COPY mcp mcp
COPY web/server/pom.xml web/server/pom.xml
# web/Dockerfile and web/pins.env (release branches only; the [v] keeps the COPY valid when it is absent)
COPY web/Dockerfile web/pins.en[v] web/
COPY tools/release/web tools/release/web
RUN tools/release/web/install-pinned.sh

# the home page's examples (#904) are bundled from examples/bn
COPY examples/bn examples/bn
COPY web web
# -Pclient builds the editor (it downloads its own Node) and puts it in the jar under static/.
RUN cd web/server \
    && mvn -B -q -DskipTests -Pclient package \
    && cp target/unbbayes-web-server-*.jar /unbbayes-web.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --create-home unbbayes
USER unbbayes
COPY --from=build /unbbayes-web.jar /opt/unbbayes/unbbayes-web.jar
# inside the container the service must listen on every interface; compose.yaml publishes it on
# 127.0.0.1 only (the jar alone listens on 127.0.0.1, #973)
ENV SERVER_ADDRESS=0.0.0.0
# inside the container only: compose.yaml publishes the port on 127.0.0.1 (#1263)
ENV UNBBAYES_WEB_ALLOW_REMOTE=true
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/unbbayes/unbbayes-web.jar"]
