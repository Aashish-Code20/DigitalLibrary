# Stage 1: Build the WAR file using Maven 3.9 and Java 17
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

# Copy pom.xml first and download dependencies (cached layer)
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Copy application source and package target/DigitalLibrary.war
COPY src ./src
RUN mvn -B clean package -DskipTests

# Stage 2: Run the application on Apache Tomcat 10.1 with Java 17
FROM tomcat:10.1-jdk17

# Remove default Tomcat webapps and deploy as ROOT.war so the app serves at "/"
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/DigitalLibrary.war /usr/local/tomcat/webapps/ROOT.war

# Default HTTP port (Railway injects PORT at runtime)
EXPOSE 8080

# Configure Tomcat's HTTP/1.1 connector to listen on Railway's $PORT (fallback 8080)
CMD ["sh", "-c", "sed -i -E \"s|<Connector port=\\\"[0-9]+\\\" protocol=\\\"HTTP/1\\.1\\\"|<Connector port=\\\"${PORT:-8080}\\\" protocol=\\\"HTTP/1.1\\\"|\" /usr/local/tomcat/conf/server.xml && exec catalina.sh run"]
