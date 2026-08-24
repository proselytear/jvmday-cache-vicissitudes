#!/usr/bin/env sh
set -eu

# shellcheck source=scripts/local-stack.sh
. "$(dirname "$0")/local-stack.sh"
post_primary "/api/admin/demo/seed"
