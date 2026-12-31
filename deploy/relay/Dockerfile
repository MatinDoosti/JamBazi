FROM eclipse-temurin:21.0.6_7-jre-alpine

RUN addgroup -S jambazi && adduser -S jambazi -G jambazi
WORKDIR /app

COPY jambazi-relay-server.jar /app/jambazi-relay-server.jar
RUN chown -R jambazi:jambazi /app

USER jambazi

ENV RELAY_HOST=0.0.0.0 \
    RELAY_PORT=7443 \
    RELAY_MAX_ROOMS=256

EXPOSE 7443

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD nc -z 127.0.0.1 "${RELAY_PORT}" || exit 1

ENTRYPOINT ["java", "-Xmx256m", "-jar", "/app/jambazi-relay-server.jar"]
