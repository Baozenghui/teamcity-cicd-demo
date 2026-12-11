# 多阶段构建：先在容器里跑一次 build + test，再把产物放进运行镜像
# 对齐参考视频里的 "docker build" + "docker run -p 8080:8080" 两步

FROM node:20-alpine AS build
WORKDIR /app
COPY package.json build.js test.js server.js ./
COPY src ./src
RUN node build.js && node test.js

FROM node:20-alpine
WORKDIR /app
COPY --from=build /app/dist ./dist
COPY server.js ./
EXPOSE 8080
CMD ["node", "server.js", "8080", "dist"]
