# Proxy images: Caddy plus the modules the configuration needs.
#   local (target)  rate limit module only; used by infra/local/compose.yaml and test/compose.yaml.
#   default         also the ACME DNS provider module that issues the wildcard certificate
#                   (*.<root domain>) through the DNS-01 challenge; pruebas and producción.
# Build: docker build --build-arg DNS_PROVIDER_MODULE=github.com/caddy-dns/<provider> -t platodo-proxy infra/proxy
ARG CADDY_VERSION=2.11.9
# Rate limit of the public endpoints (routes.caddy). Pinned to a commit because the last tag (v0.1.0)
# silently ignores ipv6_prefix.
ARG RATE_LIMIT_MODULE=github.com/mholt/caddy-ratelimit@5625512f24f6f59d6f64fb3aafe5eecff0b286db

FROM caddy:${CADDY_VERSION}-builder-alpine AS local-builder
ARG RATE_LIMIT_MODULE
RUN xcaddy build --with "${RATE_LIMIT_MODULE}"

FROM caddy:${CADDY_VERSION}-alpine AS local
COPY --from=local-builder /usr/bin/caddy /usr/bin/caddy

FROM caddy:${CADDY_VERSION}-builder-alpine AS builder
ARG RATE_LIMIT_MODULE
ARG DNS_PROVIDER_MODULE
RUN test -n "${DNS_PROVIDER_MODULE}" || { echo "DNS_PROVIDER_MODULE build arg is required" >&2; exit 1; } \
    && xcaddy build --with "${RATE_LIMIT_MODULE}" --with "${DNS_PROVIDER_MODULE}"

FROM caddy:${CADDY_VERSION}-alpine
COPY --from=builder /usr/bin/caddy /usr/bin/caddy
COPY Caddyfile routes.caddy /etc/caddy/
