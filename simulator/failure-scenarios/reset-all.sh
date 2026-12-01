#!/usr/bin/env bash
set -euo pipefail

echo "Resetting all simulator services to healthy baseline..."
curl -sS -X POST http://localhost:8091/internal/simulator/failures/reset >/dev/null
curl -sS -X POST http://localhost:8092/internal/simulator/failures/reset >/dev/null
curl -sS -X POST http://localhost:8093/internal/simulator/failures/reset >/dev/null
echo "All simulator services reset."
