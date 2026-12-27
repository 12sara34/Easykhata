FROM node:20 AS ui
WORKDIR /ui
COPY frontend/ .
RUN npm install && npm run build

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/ .
COPY --from=ui /ui/dist src/main/resources/static
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
COPY --from=build /app/target/easykhata-1.0.jar app.jar
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
