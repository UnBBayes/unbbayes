# The web version in one image: the service with the editor inside its jar (design D11, issue #825).
# Built from the repository root, because the service needs the core:
#   docker build -f web/Dockerfile .
# Most people use web/compose.yaml instead, which also starts PostgreSQL.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# A local Maven repository inside the image, so the core installed here is still there in the
# next layer, and the core's layer is reused when only web/ changes.
ENV MAVEN_OPTS="-Dmaven.repo.local=/m2"

COPY pom.xml ./
COPY lib lib
COPY src src
RUN mvn -B -q -DskipTests install

# the server depends on the MCP module's artifact (#851); installed after the core, before web/
COPY mcp mcp
RUN mvn -B -q -DskipTests install -f mcp/pom.xml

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
