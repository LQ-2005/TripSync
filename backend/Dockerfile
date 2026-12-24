# Build the WAR with Maven, then run it on Open Liberty with the MySQL driver in the server library.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests -DskipITs=true package \
 && mvn -B -q dependency:copy \
      -Dartifact=com.mysql:mysql-connector-j:9.7.0 \
      -DoutputDirectory=target/driver

FROM icr.io/appcafe/open-liberty:full-java17-openj9-ubi
COPY --from=build /build/target/tripsync.war /config/dropins/tripsync.war
COPY --from=build /build/target/driver/mysql-connector-j-9.7.0.jar /config/lib/
COPY src/main/liberty/config/server.xml /config/server.xml
