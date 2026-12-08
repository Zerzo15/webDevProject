# Stage 1: Build React/Vite frontend
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontEnd
COPY frontEnd/package.json frontEnd/package-lock.json ./
RUN npm ci
COPY frontEnd/ ./
RUN npm run build

# Stage 2: Package Spring Boot backend with embedded static frontend (single-origin)
FROM eclipse-temurin:21-jdk-alpine AS backend-build
WORKDIR /app/backend
COPY backend/webApplication/mvnw backend/webApplication/pom.xml ./
COPY backend/webApplication/.mvn ./.mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY backend/webApplication/src ./src
COPY --from=frontend-build /app/frontEnd/dist ./src/main/resources/static
RUN ./mvnw -q -DskipTests package

# Stage 3: Minimal runtime image
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend-build /app/backend/target/webApplication-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENV PORT=8080
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT} -jar /app/app.jar"]
