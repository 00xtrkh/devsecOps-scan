FROM node:18 AS build
WORKDIR /lab
COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts
COPY . .
RUN npm run build
FROM nginx:1.18.0
# VULN-DOCKER-03 : ancienne base, processus nginx exécuté en root.
COPY --from=build /lab/dist /usr/share/nginx/html
EXPOSE 80
