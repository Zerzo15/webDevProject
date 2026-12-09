#!/bin/sh
set -eu

if [ -z "${BACKEND_URL:-}" ]; then
  echo "ERROR: BACKEND_URL environment variable must be set and non-empty." >&2
  exit 1
fi

if [ -z "${NGINX_RESOLVER:-}" ]; then
  ns=$(awk '/^nameserver[ \t]+/{print $2; exit}' /etc/resolv.conf 2>/dev/null || true)
  if [ -z "$ns" ]; then
    ns="127.0.0.11"
  fi
  case "$ns" in
    *:*) NGINX_RESOLVER="[$ns]" ;;
    *) NGINX_RESOLVER="$ns" ;;
  esac
  export NGINX_RESOLVER
fi
