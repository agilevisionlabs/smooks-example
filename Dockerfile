FROM amazoncorretto:27 AS dev
ARG MAVEN_VERSION=3.10.2
ARG MAVEN_SHA512=57d2db6b37e7582119137ade544557bba741b29e62109ef81539a2bdfd6d0e641fdd5d8edb014af1816d0510deac6fac8f347433b3a1aa36316ba85aa77b8119
RUN dnf install -y git gzip shadow-utils tar && dnf clean all
RUN curl -fsSL "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MAVEN_VERSION}/apache-maven-${MAVEN_VERSION}-bin.tar.gz" -o /tmp/maven.tar.gz \
    && echo "${MAVEN_SHA512}  /tmp/maven.tar.gz" | sha512sum -c - \
    && mkdir /opt/maven \
    && tar -xzf /tmp/maven.tar.gz --strip-components=1 -C /opt/maven \
    && rm /tmp/maven.tar.gz
ENV PATH="/opt/maven/bin:${PATH}"
RUN useradd --uid 1000 --create-home --shell /bin/bash developer
USER developer
# A named volume mounted here inherits the developer's ownership.
RUN mkdir -p /home/developer/.m2
WORKDIR /home/developer/project

FROM dev AS build
COPY --chown=developer:developer pom.xml .
# Keep dependencies in the image and reuse this layer across source edits.
RUN mvn --batch-mode --no-transfer-progress test-compile
COPY --chown=developer:developer . .
RUN mvn --batch-mode --no-transfer-progress verify
