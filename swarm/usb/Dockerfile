# Tools to change the Debian installer; build.sh builds and uses it on any architecture.
FROM debian:trixie-slim
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl xorriso && rm -rf /var/lib/apt/lists/*
COPY remaster.sh /usr/local/bin/remaster
ENTRYPOINT ["bash", "/usr/local/bin/remaster"]
