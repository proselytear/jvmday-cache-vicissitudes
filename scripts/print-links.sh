#!/usr/bin/env sh
set -eu

cat <<'EOF'
App:        http://localhost:8080
Health:     http://localhost:8080/actuator/health
Metrics:    http://localhost:8080/actuator/prometheus
Grafana:    http://localhost:3000  admin / admin
Mimir:      http://localhost:9009
Loki:       http://localhost:3100
Tempo:      http://localhost:3200
Alloy:      http://localhost:12345
EOF

