# ==============================================================================
# Stage 1: Build mã nguồn (Builder Stage)
# Sử dụng JDK đầy đủ để biên dịch Java 17 và đóng gói Spring Boot fat JAR
# ==============================================================================
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app

# Tối ưu Docker layer caching: copy Gradle Wrapper và build config trước
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

# Copy mã nguồn và đóng gói executable JAR (tắt plain jar trong build.gradle)
COPY src ./src
RUN ./gradlew bootJar --no-daemon

# ==============================================================================
# Stage 2: Runtime (Production Stage)
# Chỉ dùng JRE gọn nhẹ trên Alpine, không chứa JDK, Gradle hay mã nguồn thô
# ==============================================================================
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Chạy ứng dụng dưới quyền non-root user để giảm bề mặt tấn công trên Production
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Chuyển giao duy nhất tệp JAR thành phẩm từ Stage 1 (builder) sang Stage 2
COPY --from=builder --chown=appuser:appgroup /app/build/libs/*.jar app.jar

USER appuser

EXPOSE 8080

# Cấu hình JVM nhận diện giới hạn bộ nhớ container để tránh OOMKilled
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
