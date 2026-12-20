FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
ENV VITE_DEFAULT_MODE=live
RUN npm run build

FROM maven:3.9.11-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
COPY .mvn/ .mvn/
COPY domain/ domain/
COPY application/ application/
COPY adapters/ adapters/
COPY bootstrap/ bootstrap/
COPY --from=frontend /app/dist/ frontend/dist/
RUN mvn -B -s .mvn/settings.xml -Pui -Dmaven.test.skip=false package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=backend /app/bootstrap/target/app.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
