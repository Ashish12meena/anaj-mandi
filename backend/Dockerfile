# =====================================================================
# Mandi backend - container image (used by Render for the test server).
#
# Build from the REPOSITORY ROOT, not from backend/: the build also needs
# sql/v1, which is copied into the app as classpath:db/schema/*.sql.
#
#   docker build -f backend/Dockerfile -t mandi-backend .
#
# Settings (database, cookies, OTP) come from environment variables;
# see backend/.env.example. The image holds no secrets.
# =====================================================================

# ---- Build: compile and package the jar -----------------------------
FROM eclipse-temurin:23-jdk AS build
WORKDIR /app/backend

COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw

COPY sql /app/sql
COPY backend/src src
# Tests need a database; they run locally, not in the image build.
RUN ./mvnw -B -q -DskipTests package

# ---- Run: only the Java runtime and the jar -------------------------
FROM eclipse-temurin:23-jre
WORKDIR /app
RUN useradd --system --no-create-home mandi
COPY --from=build /app/backend/target/mandi-backend-*.jar app.jar
USER mandi

# Render's free plan has 512 MB of memory: cap the heap and keep the
# JVM's own overhead small.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k"

# Render sets PORT; application.yaml reads it (default 8080).
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
