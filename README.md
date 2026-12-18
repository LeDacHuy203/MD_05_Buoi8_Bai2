# Bài 2: Hoàn thiện Dockerfile Multi-stage Build — QuickBite `cart-service`

## 1. Đáp án hoàn thiện đoạn mã Dockerfile

Đề bài yêu cầu hoàn thiện các phần khuyết `[___]` ở **Stage 2 (Runtime)** để thu nhỏ dung lượng image của `cart-service` và bảo mật mã nguồn thô:

### Đáp án rút gọn (đúng nguyên mẫu khung đề bài)
```dockerfile
# Stage 1: Build mã nguồn
FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /app
COPY . .
RUN ./gradlew bootJar

# Stage 2: Runtime
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Giải thích 2 lệnh điền vào chỗ trống
1. **`FROM eclipse-temurin:17-jre-alpine`**:
   - Thay vì dùng lại `17-jdk-alpine` (chứa đầy đủ bộ công cụ phát triển như `javac`, `javadoc`, `jdb`, `jar`...), Stage 2 chỉ sử dụng **JRE (Java Runtime Environment)** trên nền **Alpine Linux** — đủ để chạy bytecode `.jar` mà loại bỏ hoàn toàn compiler và công cụ build.
2. **`COPY --from=builder /app/build/libs/*.jar app.jar`**:
   - Dùng cú pháp `COPY --from=<stage-name>` để trích xuất **duy nhất tệp thành phẩm `.jar`** từ Stage 1 (`AS builder`) sang Stage 2 và đổi tên thành `app.jar`.
   - Toàn bộ mã nguồn thô (`src/`), Gradle Wrapper, thư mục `.gradle` cache và các file trung gian trong Stage 1 bị bỏ lại hoàn toàn, không tồn tại trong Production image.

### Nâng cấp chuẩn Production trong [`Dockerfile`](./Dockerfile)
Ngoài việc điền đúng 2 chỗ trống trên, tệp [`Dockerfile`](./Dockerfile) chính thức của dự án áp dụng thêm các tiêu chuẩn vận hành Production (SRE best practices):
- **Tối ưu Docker Layer Caching**: Copy `gradlew`, `gradle/`, `build.gradle`, `settings.gradle` và tải dependencies trước khi `COPY src ./src` để tránh tải lại thư viện mỗi khi sửa code.
- **Tắt `plain.jar` trong [`build.gradle`](./build.gradle)**: Spring Boot Gradle Plugin mặc định sinh ra cả `cart-service.jar` và `cart-service-plain.jar`. Nếu không đặt `tasks.named('jar') { enabled = false }`, lệnh `COPY --from=builder /app/build/libs/*.jar app.jar` sẽ gặp lỗi khớp nhiều tệp.
- **Non-root User (`appuser`)**: Tạo user không có quyền root (`addgroup -S appgroup && adduser -S appuser -G appgroup`) và dùng `COPY --from=builder --chown=appuser:appgroup ...` để hạn chế leo thang đặc quyền nếu container bị tấn công.
- **Container-aware JVM Memory**: Thêm `-XX:MaxRAMPercentage=75.0` vào `ENTRYPOINT` để JVM tính heap theo cgroup limit của container và chừa headroom cho Metaspace/off-heap, tránh bị Kubernetes/Docker tiêu diệt với lỗi `OOMKilled`.
- **`.dockerignore`**: Loại trừ `.git`, `build/`, `.gradle/`, tài liệu và ảnh chụp màn hình khỏi build context.

---

## 2. Kết quả tự build & So sánh dung lượng thực tế

Dự án đã build thực tế 3 phiên bản image của `quickbite/cart-service` trên cùng mã nguồn Spring Boot 3.4.5 (Java 17, Gradle 8.12.1) để đo đạc hiệu quả:

| Phương án đóng gói | Dockerfile | Base Image (Runtime) | Disk Usage (Uncompressed) | Content Size (Compressed OCI) | Mức giảm so với Single-stage |
|---|---|---|---:|---:|---|
| **Single-stage** *(Chưa tối ưu)* | [`Dockerfile.single-stage`](./Dockerfile.single-stage) | `eclipse-temurin:17-jdk-alpine` | **981 MB** | **374 MB** | Baseline (0%) |
| **Multi-stage JRE** *(Chuẩn đề bài)* | [`Dockerfile`](./Dockerfile) | `eclipse-temurin:17-jre-alpine` | **313 MB** | **92.9 MB** | **-68.1%** Disk / **-75.2%** Content |
| **Multi-stage + `jlink`** *(Tối ưu nâng cao)* | [`Dockerfile.jlink`](./Dockerfile.jlink) | `alpine:3.21` + Custom JRE | **149 MB** | **60.3 MB** | **-84.8%** Disk / **-83.9%** Content |

> **Lưu ý về 2 cột dung lượng trên Docker Engine 29+ (containerd image store):**
> - **CONTENT SIZE** (`92.9 MB` / `60.3 MB`): Dung lượng thực tế truyền tải qua mạng khi `docker push` / `docker pull` từ Container Registry (ảnh hưởng trực tiếp tới tốc độ scale-out pod trên Production).
> - **DISK USAGE** (`313 MB` / `149 MB`): Tổng dung lượng chiếm dụng trên ổ đĩa cục bộ sau khi giải nén toàn bộ các layer.
> - Với phiên bản chuẩn [`Dockerfile`](./Dockerfile), Content Size đạt **92.9 MB (< 150 MB)**; và với phiên bản nâng cao [`Dockerfile.jlink`](./Dockerfile.jlink), **cả Disk Usage (149 MB) lẫn Content Size (60.3 MB) đều dưới 150 MB**.

### Ảnh chụp kết quả lệnh `docker images`

![So sánh dung lượng Docker images của cart-service](./screenshots/docker-images-comparison.png)

---

## 3. Tự đánh giá & Kiểm chứng bảo mật / vận hành

Kiểm tra thực tế container khởi chạy từ image `quickbite/cart-service:multi-stage`:

1. **Bảo mật mã nguồn & quyền tiến trình**:
   ```bash
   docker run --rm --entrypoint sh quickbite/cart-service:multi-stage \
     -c "whoami && ls -lh /app && (which javac || echo 'javac: not found (JRE only)')"
   ```
   Kết quả:
   ```text
   appuser
   total 24M
   -rw-r--r-- 1 appuser appgroup 24M Dec 18 23:27 app.jar
   javac: not found (JRE only)
   ```
   - Không còn mã nguồn Java (`src/`), không còn `build.gradle` hay cache Gradle trong image cuối cùng.
   - Không có `javac` trong container runtime; tiến trình chạy dưới user non-root `appuser`.

2. **Kiểm chứng ứng dụng hoạt động bình thường**:
   - Container khởi động và sẵn sàng nhận traffic trong **~5 giây**.
   - Health Probe (`GET /actuator/health`): trả về `200 OK` (`{"status":"UP","groups":["liveness","readiness"]}`).
   - Nghiệp vụ giỏ hàng (`POST /api/v1/carts/user-101/items` & `GET /api/v1/carts/user-101`): trả về đúng dữ liệu tổng số lượng và tổng tiền.

3. **Tác động lên Production của QuickBite**:
   - Giảm **75.2%** dung lượng kéo image từ Registry (`374 MB` → `92.9 MB`), giúp rút ngắn đáng kể thời gian khởi tạo pod khi autoscaling (HPA) lúc cao điểm đặt đồ ăn.
   - Giảm bề mặt tấn công (attack surface) và loại bỏ nguy cơ rò rỉ source code nếu image bị lộ.

---

## 4. Cấu trúc dự án

```text
.
├── Dockerfile                          # Multi-stage Build chuẩn Production (eclipse-temurin:17-jre-alpine)
├── Dockerfile.single-stage             # Single-stage đối chứng để so sánh dung lượng
├── Dockerfile.jlink                    # Multi-stage nâng cao dùng jlink custom JRE (< 150MB Disk Usage)
├── .dockerignore                       # Loại trừ file không cần thiết khỏi Docker build context
├── build.gradle / settings.gradle      # Cấu hình Gradle (Spring Boot 3.4.5, Java 17, tắt plain jar)
├── gradlew / gradlew.bat / gradle/     # Gradle Wrapper 8.12.1
├── src/                                # Mã nguồn cart-service (REST API + Actuator + Unit Test)
├── screenshots/
│   └── docker-images-comparison.png    # Ảnh chụp kết quả lệnh docker images
└── README.md                           # Báo cáo phân tích & đối chiếu kết quả
```

---

## 5. Hướng dẫn tự build & kiểm chứng tại máy cục bộ

```bash
# 1. Build image Multi-stage (bản chính thức)
docker build -t quickbite/cart-service:multi-stage -f Dockerfile .

# 2. Build image Single-stage (bản đối chứng chưa tối ưu)
docker build -t quickbite/cart-service:single-stage -f Dockerfile.single-stage .

# 3. (Tùy chọn) Build image Multi-stage + jlink (tối ưu cực đại)
docker build -t quickbite/cart-service:multi-stage-jlink -f Dockerfile.jlink .

# 4. So sánh dung lượng thực tế
docker images quickbite/cart-service

# 5. Chạy thử container Multi-stage và kiểm tra API
docker run -d --name cart-service -p 8080:8080 quickbite/cart-service:multi-stage
curl http://localhost:8080/actuator/health
curl -X POST http://localhost:8080/api/v1/carts/user-101/items \
  -H "Content-Type: application/json" \
  -d '{"menuItemId":"pho-bo-01","name":"Pho Bo Tai Chin","unitPrice":55000,"quantity":2}'
docker rm -f cart-service
```
