FROM node:24-alpine
RUN apk add --no-cache openssl
WORKDIR /app
COPY package.json ./
COPY src ./src
RUN mkdir /data && chown node /data && chmod 700 /data
USER node
ENV DATA_DIR=/data GAME_PORT=25565 LINK_PORT=6468 NODE_ENV=production
VOLUME /data
EXPOSE 25565 6468
CMD ["node", "src/main.js"]
