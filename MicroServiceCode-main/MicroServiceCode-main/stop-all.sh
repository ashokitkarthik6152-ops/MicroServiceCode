#!/usr/bin/env bash
# Stops the Spring Boot services and the docker infra.
cd "$(dirname "$0")"
if [ -f logs/pids.txt ]; then
  while read -r pid; do kill "$pid" 2>/dev/null || true; done < logs/pids.txt
  rm -f logs/pids.txt
fi
docker compose down
echo "Stopped."
