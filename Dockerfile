FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /workspace
COPY . .
RUN ./gradlew :bootstrap:installDist --no-daemon

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=builder /workspace/bootstrap/build/install/bootstrap/ ./
USER app
EXPOSE 8081
ENTRYPOINT ["./bin/bootstrap"]
