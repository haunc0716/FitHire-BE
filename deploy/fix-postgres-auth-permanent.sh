#!/bin/bash
set -e

cd /opt/fithire

TARGET_PASSWORD="12345"

echo "=== Restore pg_hba.conf from backup if present ==="
docker exec fithire-postgres sh -lc '
if [ -f /var/lib/postgresql/data/pg_hba.conf.bak ]; then
  cp /var/lib/postgresql/data/pg_hba.conf.bak /var/lib/postgresql/data/pg_hba.conf
fi
'

echo
echo "=== Reset postgres password using local trusted connection ==="
docker exec -u postgres fithire-postgres psql -d postgres -c "ALTER USER postgres WITH PASSWORD '${TARGET_PASSWORD}';"

echo
echo "=== Reload postgres config ==="
docker exec -u postgres fithire-postgres psql -d postgres -c "SELECT pg_reload_conf();"

echo
echo "=== Effective pg_hba.conf rules ==="
docker exec fithire-postgres sh -lc "grep -v '^[[:space:]]*#' /var/lib/postgresql/data/pg_hba.conf | sed '/^[[:space:]]*$/d'"

echo
echo "=== Verify TCP login with configured password ==="
docker run --rm --network fithire-net -e PGPASSWORD=${TARGET_PASSWORD} postgres:16-alpine \
  psql -h postgres -U postgres -d fithire -c "select current_user, current_database();"

echo
echo "=== Restart backend ==="
docker compose --env-file .env.docker restart backend

echo
echo "=== Wait backend 25s ==="
sleep 25

echo
echo "=== Backend status ==="
docker compose --env-file .env.docker ps

echo
echo "=== Backend logs tail ==="
docker compose --env-file .env.docker logs --tail=80 backend

echo
echo "=== Plans endpoint ==="
curl -i --max-time 20 http://127.0.0.1:8080/api/subscriptions/plans | head -40