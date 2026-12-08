# =====================================================================
# Mandi backend - container image (used by Render for the test server).
#
# Build from backend/ (Render: Root Directory = backend):
#
#   docker build -t mandi-backend .
#
# The image holds only the backend. sql/v1 is outside backend/, so the
# jar has no table scripts and cannot run the "db-init" profile: the
# server only uses tables that already exist (create them from a
# developer machine, see application-db-init.yaml).
#
# Settings (database, cookies, OTP) come from environment variables;
# see .env.example. The image holds no secrets.
# =====================================================================

# ---- Build: compile and package the jar -----------------------------
FROM eclipse-temurin:23-jdk AS build
WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src src
# Tests need a database; they run locally, not in the image build.
RUN ./mvnw -B -q -DskipTests package

# ---- Run: only the Java runtime and the jar -------------------------
FROM eclipse-temurin:23-jre
WORKDIR /app
RUN useradd --system --no-create-home mandi
COPY --from=build /app/target/mandi-backend-*.jar app.jar
USER mandi

# Render's free plan has 512 MB of memory for the whole process, not
# just the heap. Fixed limits for every large JVM area (heap, class
# metadata, compiled code, thread stacks); measured locally at about
# 310 MB peak after start-up and requests. TieredStopAtLevel=1 uses only
# the quick compiler: less memory and a faster start on a small CPU.
ENV JAVA_TOOL_OPTIONS="-Xmx200m -Xss256k -XX:MaxMetaspaceSize=150m -XX:ReservedCodeCacheSize=40m -XX:MaxDirectMemorySize=16m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"

# Render sets PORT; application.yaml reads it (default 8080).
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
