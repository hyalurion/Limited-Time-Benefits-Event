# syntax=docker/dockerfile:1

FROM golang:1.26-alpine AS build
WORKDIR /src
COPY server-go/go.mod ./
COPY server-go/*.go ./
RUN CGO_ENABLED=0 GOOS=linux go build -trimpath -ldflags="-s -w" -o /out/gift-server .

FROM alpine:3.21
RUN apk add --no-cache ca-certificates tzdata wget

WORKDIR /app/server-go
COPY --from=build /out/gift-server /usr/local/bin/gift-server
COPY server/ /app/server/

ENV PORT=3002 \
    DATA_DIR=/app/server/data \
    APK_DIR=/app/server/apk \
    MINIPROGRAMS_DIR=/app/server/miniprograms \
    STATIC_ROOT=/app \
    FINANCE_API_BASE_URL=http://host.docker.internal:3010 \
    TZ=Asia/Shanghai

EXPOSE 3002

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
    CMD wget -qO- http://127.0.0.1:${PORT}/api/health || exit 1

ENTRYPOINT ["/usr/local/bin/gift-server"]
