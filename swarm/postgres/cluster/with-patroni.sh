#!/bin/bash
# Runs a program of Patroni with the names of this node and the passwords from the Docker secrets.
#   with-patroni patroni /etc/patroni.yml        the database (command of the image)
#   with-patroni patronictl list                 state of the three databases, in a running container (docker exec)
set -euo pipefail

export PATRONI_NAME="${ANDY_POSTGRES_NAME:?set ANDY_POSTGRES_NAME to the name of the service, e.g. postgres-1}"
export PATRONI_RESTAPI_CONNECT_ADDRESS="$PATRONI_NAME:8008"
export PATRONI_POSTGRESQL_CONNECT_ADDRESS="$PATRONI_NAME:5432"
PATRONI_SUPERUSER_PASSWORD="$(< /run/secrets/postgres_password)"
PATRONI_REPLICATION_PASSWORD="$(< /run/secrets/postgres_replication_password)"
PATRONI_RESTAPI_PASSWORD="$PATRONI_REPLICATION_PASSWORD"
export PATRONI_SUPERUSER_PASSWORD PATRONI_REPLICATION_PASSWORD PATRONI_RESTAPI_PASSWORD
export PATRONICTL_CONFIG_FILE=/etc/patroni.yml
# create-databases.sh expects the variable of the PostgreSQL image.
export POSTGRES_USER=postgres

program=$1
shift
exec "/opt/python/bin/python3" "/opt/python/bin/$program" "$@"
