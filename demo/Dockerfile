# Adapter demo image: attestation-driven reachability, one container.
#
# Build (from a checkout of this branch, repo root as context; docker or
# podman — the commands are identical):
#   docker build -f demo/Dockerfile -t adapter-demo .
#   podman build -f demo/Dockerfile -t adapter-demo .
#
# Run:
#   docker run --rm adapter-demo
#   podman run --rm adapter-demo
#
# The run prints the reachability answer (per attested symbol, per-edge
# certainty) to stdout. Mount a volume on /out to keep the artifacts:
#   docker run --rm -v "$PWD/out":/out adapter-demo

# ---- Build stage: compile the adapter and the demo fixture ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /adapter
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp -q package -DskipTests \
 && mvn -B -ntp -q dependency:copy-dependencies \
      -DoutputDirectory=target/libs -DincludeScope=runtime

# Compile the fixture: minimal Spring stubs first (from OUTSIDE the
# scanned source root — the #83 test recipe), then the demo sources.
COPY demo/fixture /fixture
RUN mkdir -p /compiled/stub-classes /compiled/classes \
 && javac --release 17 -d /compiled/stub-classes \
      $(find /fixture/stubs/org -name '*.java' | sort) \
 && javac --release 17 -cp /compiled/stub-classes -d /compiled/classes \
      $(find /fixture/src/main/java/demo -name '*.java' | sort)

# ---- Runtime stage: run the analysis and print the answer ----
# A JDK (not JRE) is required: the javac symbol index loads
# jdk.compiler's com.sun.source.* APIs at analysis time.
FROM eclipse-temurin:17-jdk
WORKDIR /work
COPY --from=build /adapter/target/classes ./adapter-classes
COPY --from=build /adapter/target/libs ./libs
COPY --from=build /compiled/classes ./fixture-classes
COPY demo/fixture/src ./fixture/src
COPY demo/attestation-manifest.json demo/context.template.json ./
COPY demo/run-in-container.sh ./
RUN chmod +x run-in-container.sh && mkdir -p /out
ENTRYPOINT ["./run-in-container.sh"]
