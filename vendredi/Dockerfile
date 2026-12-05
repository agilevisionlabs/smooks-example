# Vendredi, the EDI trading-partner simulator (https://vendredi.app), running headless.
FROM ubuntu:24.04
ARG VENDREDI_VERSION=0.2.0
ARG TARGETARCH
RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl \
    && rm -rf /var/lib/apt/lists/*
RUN case "${TARGETARCH}" in \
        amd64) arch=x64;   sha256=44bb8088592945c159dbf05a7424f4a61cb7916f211935da37b40c1ec3492750 ;; \
        arm64) arch=arm64; sha256=6e991bb0e48a83696be74eded3530a7f1a6da6915598923035cf23714a21c625 ;; \
        *) echo "Unsupported architecture: ${TARGETARCH}" >&2; exit 1 ;; \
    esac \
    && curl -fsSL "https://github.com/agilevisionlabs/vendredi/releases/download/v${VENDREDI_VERSION}/vendredi-linux-${arch}.tar.gz" -o /tmp/vendredi.tar.gz \
    && echo "${sha256}  /tmp/vendredi.tar.gz" | sha256sum -c - \
    && tar -xzf /tmp/vendredi.tar.gz -C /usr/local/bin vendredi \
    && rm /tmp/vendredi.tar.gz
COPY workspace /workspace
EXPOSE 8180
HEALTHCHECK --interval=2s --timeout=2s --retries=15 CMD curl -so /dev/null http://127.0.0.1:8180/ || exit 1
CMD ["vendredi", "run", "--headless", "/workspace"]
