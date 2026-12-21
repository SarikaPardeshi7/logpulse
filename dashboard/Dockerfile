# ---- Build the React app ----
FROM node:22-slim AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# The browser calls the same address that served the page; nginx forwards these paths.
ENV VITE_ALERT_URL=/alert-api
ENV VITE_PROCESSOR_URL=/processor-api
RUN npm run build

# ---- Serve it with nginx ----
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html