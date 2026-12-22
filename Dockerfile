FROM amazoncorretto:25.0.5-al2023-headless@sha256:2faeeb0fa7486821803a731aa5b80646a2a856437f22077216842447e7ae20c9 AS builder
WORKDIR /application
ARG JAR_FILE=target/user-settings-service-api-*.jar
COPY ${JAR_FILE} application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --launcher --destination extracted

FROM amazoncorretto:25.0.5-al2023-headless@sha256:2faeeb0fa7486821803a731aa5b80646a2a856437f22077216842447e7ae20c9

ARG AL2023_RELEASE=2023.12.20261211
ENV USER_UID=1001 \
    USER_NAME=user-settings-service-api

#hadolint ignore=DL3041
RUN dnf --releasever="${AL2023_RELEASE}" upgrade -y \
    && dnf --releasever="${AL2023_RELEASE}" install -y shadow-utils \
    && groupadd --gid ${USER_UID} ${USER_NAME} \
    && useradd --uid ${USER_UID} --gid ${USER_NAME} --shell /sbin/nologin --no-create-home ${USER_NAME} \
    && dnf remove -y shadow-utils \
    && dnf clean all \
    && rm -rf /var/cache/dnf

WORKDIR /application

COPY --from=builder /application/extracted/dependencies/ ./
COPY --from=builder /application/extracted/spring-boot-loader/ ./
COPY --from=builder /application/extracted/snapshot-dependencies/ ./
COPY --from=builder /application/extracted/application/ ./

USER ${USER_NAME}

ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS} org.springframework.boot.loader.launch.JarLauncher ${0} ${@}"]