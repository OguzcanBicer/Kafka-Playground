#!/usr/bin/env bash
# Postgres init script — runs ONCE on a fresh data volume.
# Creates one database + dedicated role per service, plus a 'debezium' role
# with REPLICATION privilege for Day 2+ CDC.
#
# To re-run after schema changes here: `make down-clean && make up`.

set -euo pipefail

create_db_and_role() {
  local db_name="$1"
  local user_name="$2"
  local user_pwd="$3"

  echo "==> Creating role '${user_name}' and database '${db_name}'"

  psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER}" --dbname "postgres" <<-EOSQL
    CREATE ROLE "${user_name}" WITH LOGIN PASSWORD '${user_pwd}';
    CREATE DATABASE "${db_name}" OWNER "${user_name}";
    GRANT ALL PRIVILEGES ON DATABASE "${db_name}" TO "${user_name}";
EOSQL
}

create_db_and_role "order_db"        "order_svc"        "order_svc_pwd"
create_db_and_role "inventory_db"    "inventory_svc"    "inventory_svc_pwd"
create_db_and_role "payment_db"      "payment_svc"      "payment_svc_pwd"
create_db_and_role "shipping_db"     "shipping_svc"     "shipping_svc_pwd"
create_db_and_role "notification_db" "notification_svc" "notification_svc_pwd"
create_db_and_role "analytics_db"    "analytics_svc"    "analytics_svc_pwd"

# Debezium connector login role with REPLICATION privilege.
# Created upfront so Day 2 doesn't need a volume wipe.
echo "==> Creating 'debezium' replication role"
psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER}" --dbname "postgres" <<-EOSQL
  CREATE ROLE debezium WITH LOGIN REPLICATION PASSWORD 'debezium_pwd';
EOSQL

# Grant Debezium read access on each service database (CDC needs SELECT on monitored tables).
for db in order_db inventory_db payment_db shipping_db notification_db analytics_db; do
  echo "==> Granting Debezium read access on ${db}"
  psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER}" --dbname "${db}" <<-EOSQL
    GRANT CONNECT ON DATABASE "${db}" TO debezium;
    GRANT USAGE ON SCHEMA public TO debezium;
    GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
    ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
EOSQL
done

echo "==> Postgres init complete."
