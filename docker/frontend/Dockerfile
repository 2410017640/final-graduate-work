# 前端镜像：Node 构建 + nginx 托管（多阶段）
FROM node:20-alpine AS build
WORKDIR /app

COPY smart-rent-frontend/package*.json ./
RUN npm install --registry=https://registry.npmmirror.com

COPY smart-rent-frontend/ .
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
