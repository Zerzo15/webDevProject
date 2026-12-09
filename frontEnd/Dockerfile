# Stage 1: Build React + Vite SPA
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . ./
RUN npm run build

# Stage 2: Serve SPA & reverse-proxy /api to backend
FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY docker-entrypoint.d/15-backend-resolver.sh /docker-entrypoint.d/15-backend-resolver.sh
RUN chmod +x /docker-entrypoint.d/15-backend-resolver.sh

ENV PORT=80
ENV BACKEND_URL=http://backend:8080
ENV NGINX_ENVSUBST_FILTER=^(PORT|BACKEND_URL|NGINX_RESOLVER)$

EXPOSE 80
