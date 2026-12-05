FROM eclipse-temurin:25-jre

WORKDIR /app
RUN mkdir /app/data && chown 10001:10001 /app/data
COPY --chown=10001:10001 target/*.jar /app/app.jar

USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
