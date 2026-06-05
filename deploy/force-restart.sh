#!/bin/bash
# Force recreate container with verified env
echo "=== Stopping all BE containers ==="
docker compose --env-file .env.docker down backend 2>&1
docker rm -f fithire-backend 2>&1

echo ""
echo "=== Force recreate with explicit env ==="
cd /opt/fithire
docker compose --env-file .env.docker up -d --force-recreate backend 2>&1

echo ""
echo "=== Wait 60s ==="
sleep 60

echo ""
echo "=== Verify container env ==="
docker exec fithire-backend env | grep -E "CORS|PAYOS|EXPIRATION"

echo ""
echo "=== Test webhook localhost ==="
curl -sS -i -X POST http://127.0.0.1:8080/api/payments/payos/webhook \
  -H 'Content-Type: application/json' \
  -d '{"test":"data"}' 2>&1 | head -15

echo ""
echo "=== Test webhook qua CF ==="
curl -sS -i -X POST https://mission-gratuit-frequency-subscribers.trycloudflare.com/api/payments/payos/webhook \
  -H 'Content-Type: application/json' \
  -d '{"test":"data"}' 2>&1 | head -15

echo ""
echo "=== Test API plans ==="
curl -sS -o /dev/null -w 'HTTP: %{http_code}\n' \
  https://mission-gratuit-frequency-subscribers.trycloudflare.com/api/subscriptions/plans
