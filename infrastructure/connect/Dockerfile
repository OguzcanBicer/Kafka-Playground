# Kafka Connect with Debezium Postgres connector pre-installed.
#
# We pull the connector plugin tarball directly from Maven Central rather than
# via `confluent-hub install` — Confluent Hub lags Debezium releases and some
# patch versions are simply absent there. Maven Central is authoritative for
# Debezium artifacts and the plugin tar.gz is the project's official release
# distribution.
#
# /usr/share/confluent-hub-components is on the default CONNECT_PLUGIN_PATH;
# extracting here means no plugin-path env wiring is needed.
FROM confluentinc/cp-kafka-connect:7.8.3

USER root

ARG DEBEZIUM_VERSION=3.5.0.Final
ARG PLUGIN_DIR=/usr/share/confluent-hub-components

RUN curl -fsSL "https://repo1.maven.org/maven2/io/debezium/debezium-connector-postgres/${DEBEZIUM_VERSION}/debezium-connector-postgres-${DEBEZIUM_VERSION}-plugin.tar.gz" \
        -o /tmp/debezium-pg.tar.gz \
    && tar xzf /tmp/debezium-pg.tar.gz -C "${PLUGIN_DIR}" \
    && rm /tmp/debezium-pg.tar.gz

# jq is handy for inspecting Connect REST responses from inside the container.
# curl is already present in the base image.
RUN microdnf install -y jq && microdnf clean all

USER appuser