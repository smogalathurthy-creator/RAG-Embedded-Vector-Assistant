#!/bin/sh
# Writes the runtime UI configuration (12-factor) so one image works in every environment.
set -eu
API_BASE_URL="${API_BASE_URL:-}"
case "$API_BASE_URL" in
  ""|http://*|https://*) ;;
  *) echo "Invalid API_BASE_URL: must be empty or start with http(s)://" >&2; exit 1 ;;
esac
printf '{\n  "apiBaseUrl": "%s"\n}\n' "$API_BASE_URL" > /usr/share/nginx/html/config.json
echo "runtime-config: apiBaseUrl='${API_BASE_URL:-<same-origin>}'"
