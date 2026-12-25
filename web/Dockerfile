# The web version in one image: the service with the editor inside its jar (design D11, issue #825).
# Built from the repository root, because the service needs the core:
#   docker build -f web/Dockerfile .
# Most people use web/compose.yaml instead, which also starts PostgreSQL.

# The jar is plain Java, so it is built once, on the machine that runs the build, whatever platforms the image
# is for (#2180): no emulation of the Maven build. Only the runtime stage below is made per platform.
# Base images come from the official images' mirror on Amazon ECR Public, not Docker Hub, pinned by digest (#2257),
# so a Docker Hub outage does not break the build. Update a digest in the PR that bumps its tag.
# They are build arguments so that the CI check of this image (web.yml, job `image`) and the release (web-release.yml) can
# name the registry that served them, when ECR Public refuses with "Too Many Requests" (#2376, #3202). Every other build uses
# these defaults.
ARG BUILD_BASE=public.ecr.aws/docker/library/maven:3.9-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320
ARG RUNTIME_BASE=public.ecr.aws/docker/library/eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b
FROM --platform=$BUILDPLATFORM $BUILD_BASE AS build
WORKDIR /src
# The released versions this build is made from (Web 1.2.0, versioning.md section 8): the core and the MCP
# module are built from their release tags, not from this branch's tree. Each tag is pinned to its commit
# too, because a tag can move: the build fails if a tag no longer points at CORE_SHA / MCP_SHA.
# tools/release/web/install-pinned.sh reads these same lines, so CI and the image use one source.
ARG CORE_REF=v4.52.1
ARG CORE_SHA=138e3fb4808bde0d62f2a16ca1b917ff1d07a003
ARG MCP_REF=mcp-v1.3.0
ARG MCP_SHA=59aa5149fa2e54396d005f0e53b3894fb3da9726
# A local Maven repository inside the image, so the core installed here is still there in the
# next layer, and the core's layer is reused when only web/ changes.
ENV MAVEN_OPTS="-Dmaven.repo.local=/m2"
# Extra Maven arguments, empty unless the build passes some. Only the CI check of this image does (web.yml, job
# `image`): it points Maven at Google's mirror of Maven Central with checksums enforced (tools/ci/settings.xml, put in
# the seed below), because Central answers 429 to the shared CI runners and that failed the check (#1508). Your own
# builds and the release (web-release.yml) pass nothing and download from Central itself, as before.
ARG MAVEN_ARGS=""
ENV MAVEN_ARGS="$MAVEN_ARGS"

# The core and the MCP module come from tools/release/web/install-pinned.sh, the one place that decides
# whether each is built from this checkout (main: -SNAPSHOTs) or from its release tag (a release branch
# that pins released versions, versioning.md section 8), and that installs the core the MCP module pins.
# It needs python3 (to read the poms) and git (to fetch a tag), which this image lacks or has: python3 is added.
RUN apt-get update && apt-get install -y --no-install-recommends python3 && rm -rf /var/lib/apt/lists/*
# A Maven repository to start from (#1606). Empty in git and for every build you run yourself or the release
# (web-release.yml), which resolve from Maven Central as before. The CI job `image` (web.yml) puts the
# repository of its restored Actions cache in web/m2-seed first, so the build asks Central only for what
# is not cached. The core, the MCP module and the plug-ins are installed again below (and the jpf jar comes
# from lib/repository), so everything of ours is dropped from the seed: org/unbbayes since the groupId
# change (#1483), br/unb/cic for older caches.
COPY web/m2-seed /seed
RUN mkdir -p /m2 && cp -a /seed/. /m2/ && rm -rf /seed /m2/org/unbbayes /m2/br/unb/cic /m2/.keep && find /m2 -type f | wc -l > /seed.count \
    && echo "Maven repository seeded with $(cat /seed.count) files; org/unbbayes files left in it: $(find /m2/org/unbbayes -type f 2>/dev/null | wc -l)"
COPY pom.xml ./
COPY lib lib
COPY src src
COPY mcp mcp
COPY web/server/pom.xml web/server/pom.xml
# web/Dockerfile and web/pins.env (release branches only; the [v] keeps the COPY valid when it is absent)
COPY web/Dockerfile web/pins.en[v] web/
COPY tools/release/web tools/release/web
RUN tools/release/web/install-pinned.sh

# the home page's examples (#904) are bundled from examples/bn, and the gallery's shared models (#1800) from both
COPY examples/bn examples/bn
COPY examples/gallery/bnlearn examples/gallery/bnlearn
COPY web web
# -Pclient builds the editor (it downloads its own Node) and puts it in the jar under static/.
# COMMIT is the short git sha shown by /api/info (#1392). The build context has no .git, so it comes in as a
# build argument: docker build --build-arg COMMIT=$(git rev-parse --short HEAD) ...; "unknown" without it.
ARG COMMIT=unknown
RUN cd web/server \
    && mvn -B -q -DskipTests -Pclient -Dunbbayes.commit="$COMMIT" package \
    && cp target/unbbayes-web-server-*.jar /unbbayes-web.jar
# how many files the build added to the seeded repository (the installed core and MCP module are about 40)
RUN echo "Maven files added by this build: $(( $(find /m2 -type f | wc -l) - $(cat /seed.count) ))"

FROM $RUNTIME_BASE
RUN useradd --system --create-home unbbayes
USER unbbayes
COPY --from=build /unbbayes-web.jar /opt/unbbayes/unbbayes-web.jar
# inside the container the service must listen on every interface; compose.yaml publishes it on
# 127.0.0.1 only (the jar alone listens on 127.0.0.1, #973)
ENV SERVER_ADDRESS=0.0.0.0
# inside the container only: compose.yaml publishes the port on 127.0.0.1 (#1263)
ENV UNBBAYES_WEB_ALLOW_REMOTE=true
# Says the published port is limited by whoever runs the container (compose: 127.0.0.1 only), so the
# "no sign-in" warning is an INFO line (#2181). Remove it if you publish the port beyond this computer.
ENV UNBBAYES_WEB_EXPOSURE_ACK=container
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/unbbayes/unbbayes-web.jar"]
