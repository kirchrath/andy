# PostgreSQL with Patroni for the operation on three nodes (swarm/postgres-cluster.yml): the image of PostgreSQL that a single
# node uses, plus Patroni in its own Python installation.
# Build: docker build --platform linux/amd64 -t andy-postgres:<version> swarm/postgres/cluster

FROM python:3.13.11-slim-trixie AS python
RUN pip install --no-cache-dir "patroni[etcd3]==4.1.6" "psycopg[binary]==3.3.11"

FROM postgres:18.7-trixie
COPY --from=python /usr/local /opt/python
RUN echo /opt/python/lib > /etc/ld.so.conf.d/andy-python.conf \
  && ldconfig \
  && install -d -o postgres -g postgres -m 0700 /run/patroni
COPY patroni.yml /etc/patroni.yml
COPY --chmod=0555 with-patroni.sh /usr/local/bin/with-patroni
USER postgres
ENTRYPOINT ["with-patroni"]
CMD ["patroni", "/etc/patroni.yml"]
