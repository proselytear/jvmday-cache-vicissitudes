#!/usr/bin/env sh
set -eu

# shellcheck source=scripts/local-stack.sh
. "$(dirname "$0")/local-stack.sh"
post_all_running "/api/admin/cache/clear"
