FROM node:24-alpine
WORKDIR /srv
COPY market.mjs lookup.mjs ./
ENV HOST_BIND=0.0.0.0 PORT=8787
USER node
EXPOSE 8787
CMD ["node","market.mjs"]

