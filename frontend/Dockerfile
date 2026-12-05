# Étape 1 : construire l'application Angular
FROM node:25-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npx ng build

# Étape 2 : servir les fichiers avec Nginx (sans root)
FROM nginx/nginx-unprivileged:1.30-alpine-slim
USER root
RUN apk upgrade --no-cache
USER 101
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/taskmanager-ui/browser /usr/share/nginx/html
EXPOSE 8080