# === STAGE 1: Build ===
FROM node:22-alpine AS builder
WORKDIR /app

# dependencies first, so this layer stays cached until package files change
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npx ng build

# === STAGE 2: Run ===
FROM caddy:2.11.9-alpine
# pick up Alpine security patches (e.g. openssl) released after the base image was built
RUN apk upgrade --no-cache
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=builder /app/dist/front-YourAutoWarehouse/browser /srv

EXPOSE 80
