#!/usr/bin/env bash
# Convenience launcher for the whole demo (macOS/Linux).
# Prereqs: Java 17, Maven, Docker.
set -e
cd "$(dirname "$0")"

echo "==> Starting infra (RabbitMQ, Zipkin, frontend) ..."
docker compose up -d

echo "==> Building all modules ..."
mvn -q -DskipTests package

# Start services in dependency order. Each runs in the background; logs go to logs/.
mkdir -p logs
start () {
  echo "==> Starting $1 ..."
  java -jar "$1/target/$1-1.0.0.jar" > "logs/$1.log" 2>&1 &
  echo $! >> logs/pids.txt
}

rm -f logs/pids.txt
start discovery-server;   sleep 15
start config-server;      sleep 10
start api-gateway
start auth-service
start product-service
start order-service
start notification-service

echo ""
echo "All services launching. Give it ~30s, then open:"
echo "  Frontend : http://localhost:3000"
echo "  Eureka   : http://localhost:8761"
echo "  Zipkin   : http://localhost:9411"
echo "  RabbitMQ : http://localhost:15672 (guest/guest)"
echo ""
echo "Stop everything with: ./stop-all.sh"
