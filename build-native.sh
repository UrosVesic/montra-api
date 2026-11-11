#!/usr/bin/env bash
# Builds the GraalVM native binary for Lambda (provided.al2023, arm64) inside a linux/arm64
# GraalVM container and packages target/function.zip (bootstrap + binary).
set -euo pipefail
cd "$(dirname "$0")"

IMAGE=ghcr.io/graalvm/native-image-community:25
ARGS=(--rm --platform linux/arm64 -v "$PWD":/work -v "$HOME/.m2":/root/.m2 -w /work)

# Corporate TLS inspection: reuse the local truststore inside the container if there is one
if [[ -f "$HOME/truststore.jks" ]]; then
  ARGS+=(-v "$HOME/truststore.jks":/truststore.jks:ro
         -e "JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/truststore.jks -Djavax.net.ssl.trustStorePassword=changeit")
fi

docker run "${ARGS[@]}" --entrypoint ./mvnw "$IMAGE" -B -q -Pnative -DskipTests clean native:compile

rm -rf target/lambda && mkdir -p target/lambda
cp target/montra-api target/lambda/
cp target/*.so target/lambda/ 2>/dev/null || true
cat > target/lambda/bootstrap <<'SH'
#!/bin/sh
# Lambda custom runtime entry: the Spring app polls the Runtime API itself
exec ./montra-api -Xmx384m
SH
chmod +x target/lambda/bootstrap target/lambda/montra-api
(cd target/lambda && rm -f ../function.zip && zip -q -9 ../function.zip bootstrap montra-api *.so)
ls -lh target/function.zip
