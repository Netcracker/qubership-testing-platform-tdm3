FROM bellsoft/liberica-openjdk-alpine-musl:21.0.13.1

LABEL maintainer="opensourcegroup@netcracker.com"
LABEL atp.service="atp3-tdm-be"

ENV HOME_EX=/atp-tdm
ENV TDM_DB_USER=tdmadmin
ENV TDM_DB_PASSWORD=tdmadmin
ENV JDBC_URL=jdbc:h2:file:./database/atptdm;

WORKDIR $HOME_EX

RUN echo "https://dl-cdn.alpinelinux.org/alpine/v3.23/community/" >/etc/apk/repositories && \
    echo "https://dl-cdn.alpinelinux.org/alpine/v3.23/main/" >>/etc/apk/repositories && \
    apk add --update --no-cache --no-check-certificate \
        bash \
        curl \
        font-dejavu \
        fontconfig \
        gcompat \
        gettext \
        git \
        htop \
        jq \
        libpng \
        libcrypto3 \
        libexpat \
        libssl3 \
        musl \
        musl-utils \
        net-tools \
        nss_wrapper \
        pcre2 \
        procps-ng \
        sysstat \
        tcpdump \
        wget \
        xz-libs \
        zip \
        zlib && \
      rm -rf /var/cache/apk/*

# Alpine's sops package is capped at 3.11.0-r6 and ships a binary with known
# vulnerabilities, so the binary comes from the upstream release instead. The
# image is built for linux/amd64 only (.github/docker-build-config.json); add
# an arm64 asset and a per-arch checksum before adding another platform.
ARG SOPS_VERSION=3.13.3
ARG SOPS_AMD64_SHA256=e5bec3346a873ae91d871550f3e698c1aad962aff462a080e40f25fde17fef6b
RUN curl -fsSLo /usr/bin/sops "https://github.com/getsops/sops/releases/download/v${SOPS_VERSION}/sops-v${SOPS_VERSION}.linux.amd64" && \
    ( echo "${SOPS_AMD64_SHA256}  /usr/bin/sops" | sha256sum -c - || \
      { echo "checksum mismatch: expected ${SOPS_AMD64_SHA256}, got $(sha256sum /usr/bin/sops | cut -d' ' -f1)" >&2; exit 1; } ) && \
    chmod +x /usr/bin/sops && \
    sops --version >/dev/null

COPY build-context/qubership-atp-tdm-distribution/target/ /tmp/

RUN adduser -D -H -h /atp -s /bin/bash -u 1007 atp && \
    mkdir -p /etc/env /etc/alternatives /tmp/log/diagnostic /tmp/cert && \
    ln -s ${JAVA_HOME}/bin/java /etc/alternatives/java && \
    echo "${JAVA_HOME}/bin/java \$@" >/usr/bin/java && \
    chmod a+x /usr/bin/java

RUN unzip /tmp/qubership-atp-tdm-distribution-*.zip -d $HOME_EX/ && \
    chown -R atp:root $HOME_EX/ && \
    find $HOME_EX -type f -name '*.sh' -exec chmod a+x {} + && \
    find $HOME_EX -type d -exec chmod 777 {} \;

RUN find atp-tdm -mindepth 1 -maxdepth 1 -exec mv -t . {} + || true

EXPOSE 8080 9000

USER atp

CMD ["./run.sh"]