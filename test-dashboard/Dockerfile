FROM node:20-alpine
WORKDIR /app
COPY server.js suites.js ./
COPY public ./public
EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=5s --retries=3 CMD wget -qO- http://localhost:8090/api/ping || exit 1
CMD ["node", "server.js"]
