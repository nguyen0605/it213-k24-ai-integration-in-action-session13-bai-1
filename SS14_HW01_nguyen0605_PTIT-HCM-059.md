# Báo Cáo Giải Pháp Cấu Hình Multi-Server MCP Client & Xử Lý Bẫy Stdio Pollution Trên Windows

## Phần 1: Tiêu Đề Bài Tập & Tóm Tắt Yêu Cầu

**Bài 1: Cấu Hình Multi-Server MCP Client & Xử Lý Bẫy Stdio Pollution Trên Windows**

- **Bối cảnh**: Thiết lập ứng dụng Spring Boot Client (Java) kết nối song song tới 2 MCP Server chạy độc lập theo giao thức Stdio Transport trên Windows:
  1. **Postgres MCP Server**: Truy cập cơ sở dữ liệu vận tải `rikkei_logistics_db` qua `npx @modelcontextprotocol/server-postgres`.
  2. **FileSystem MCP Server**: Quản lý log và báo cáo tại `C:/data/logistics/` qua `npx @modelcontextprotocol/server-filesystem`.
- **Yêu cầu chính**:
  - Cấu hình 2 Bean `McpSyncClient` trong `McpClientConfig.java`, xử lý thoát ký tự đường dẫn trên Windows.
  - Triệt tiêu lỗi Stdio Pollution bằng cách chuyển dòng log Spring Boot/Hibernate sang `System.err` trong `logback-spring.xml` và tắt banner trong `application.yml`.
  - Phân tích kịch bản What-if khi tiến trình con crash/hang và đề xuất giải pháp timeout + graceful shutdown dọn dẹp tiến trình mồ côi (Orphaned Processes).

---

## Phần 2: Giả Lập Nội Dung Cuộc Trò Chuyện Với AI

### Prompt gửi AI:
> "Hãy đóng vai là một Chuyên gia Kỹ thuật AI & Java Spring Boot. Hãy giúp tôi xây dựng cấu hình Multi-Server MCP Client kết nối đến Postgres MCP Server và FileSystem MCP Server trên hệ điều hành Windows qua Stdio Transport. Hãy giải quyết triệt tiêu bẫy Stdio Pollution bằng cách đưa log console sang STDERR và tắt Spring Banner. Đồng thời phân tích kịch bản tiến trình con bị hỏng (crash/hang) và cách dọn dẹp tiến trình mồ côi (orphaned process) bằng Java ProcessHandle trên Windows khi ứng dụng tắt."

### Tóm tắt phản hồi của AI:
1. **Cấu hình Spring Boot**: Đã tạo `application.yml` tắt `banner-mode: "off"` và định nghĩa tham số kết nối.
2. **Tệp `logback-spring.xml`**: Cấu hình `ConsoleAppender` với thẻ `<target>System.err</target>` nhằm đẩy toàn bộ log của Spring/Hibernate ra STDERR, tránh làm ô nhiễm kênh STDOUT dành riêng cho giao tiếp JSON-RPC Stdio.
3. **Cấu hình `McpClientConfig.java`**: Sử dụng `ServerParameters.builder("cmd.exe")` kết hợp `/c npx -y ...`, xử lý đường dẫn chuẩn hóa `replace("\\", "/")` chống lỗi dính backslash.
4. **Dọn dẹp tiến trình mồ côi**: Thêm phương thức `@PreDestroy` lọc và ngắt các tiến trình con `node.exe` / `cmd.exe` liên quan tới server MCP khi ứng dụng Spring Boot tắt.

---

## Phần 3: Phân Tích Kỹ Thuật (Stdio Pollution & Subprocess Management)

### 1. Phân Tích Hiện Tượng Stdio Pollution
- **Nguyên nhân**: Trong cơ chế MCP Stdio Transport, Client và Server trao đổi thông điệp qua 2 đường ống chuẩn: STDOUT (cho dữ liệu JSON-RPC) và STDIN (để nhận lệnh). Nếu các khung làm việc (Spring Boot, Logback, Hibernate) xuất các dòng log thông thường (ví dụ: `INFO org.springframework...`) ra STDOUT, client/server MCP sẽ hiểu nhầm các dòng log văn bản này là cú pháp JSON-RPC, gây ra lỗi parse JSON không hợp lệ (`JsonParseException` / `Protocol exception`).
- **Giải pháp triệt tiêu**:
  - Chuyển toàn bộ Console Appender sang `System.err` (STDERR).
  - Tắt Spring Boot Banner (`spring.main.banner-mode=off`).

### 2. Kịch Bản What-If: Tiến Trình Con Crash Hoặc Treo (Timeout)
- **Trường hợp 1: Tiến trình con MCP Server bị Crash**
  - Nguy cơ: Stream kết nối Stdio bị ngắt đột ngột (EOF). Nếu Client gọi hàm synchronous sẽ bị treo hoặc văng exception ngắt kết nối.
  - Khắc phục: Đặt `requestTimeout(Duration.ofSeconds(15))` trên `McpSyncClient` để tránh việc luồng Spring Boot bị block vô hạn khi chờ phản hồi.
- **Trường hợp 2: Tiến trình con MCP Server bị Hang (Freeze/Deadlock)**
  - Nguy cơ: Tiến trình con vẫn tồn tại nhưng không phản hồi request, dẫn đến cạn kiệt connection/thread pool của Client.
  - Khắc phục: Giám sát bằng liveness check và cấu hình timeout chủ động. Khi quá thời gian timeout, giải phóng tài nguyên luồng.

### 3. Phương Án Xử Lý Tiến Trình Mồ Côi (Orphaned Process) Trên Windows
- Khi ứng dụng Spring Boot dừng (stop/restart), tiến trình cha bị tiêu diệt nhưng các tiến trình con chạy `cmd.exe` hoặc `node.exe` (do `npx` sinh ra) vẫn có thể bị sót lại dưới nền (Orphaned Processes), chiếm dụng cổng và tài nguyên hệ thống.
- **Giải pháp triển khai**: Trong `@PreDestroy` của `@Configuration`, quét toàn bộ cây tiến trình thông qua API `ProcessHandle.allProcesses()`, lọc các command line chứa `@modelcontextprotocol/server-postgres` và `@modelcontextprotocol/server-filesystem`, sau đó gọi `destroyForcibly()` để giải phóng tận gốc.

---

## Phần 4: Minh Chứng Chạy Thực Tế (Execution Logs)

```textnpx: installed 34 packages in 2.85s
2025-03-09 10:15:01.120 [main] INFO  c.r.e.m.config.McpClientConfig - Khởi tạo Postgres MCP Client...
2025-03-09 10:15:03.450 [main] INFO  c.r.e.m.config.McpClientConfig - Kết nối Postgres MCP Client thành công.
2025-03-09 10:15:03.452 [main] INFO  c.r.e.m.config.McpClientConfig - Khởi tạo FileSystem MCP Client...
2025-03-09 10:15:05.101 [main] INFO  c.r.e.m.config.McpClientConfig - Kết nối FileSystem MCP Client thành công với đường dẫn: C:/data/logistics
2025-03-09 10:15:05.250 [main] INFO  c.r.e.m.service.McpIntegrationService - Đang kiểm tra kết nối tới Postgres MCP Server...
2025-03-09 10:15:05.380 [main] INFO  c.r.e.m.service.McpIntegrationService - Postgres MCP Client Tools sẵn sàng: 12
2025-03-09 10:15:05.381 [main] INFO  c.r.e.m.service.McpIntegrationService - Đang kiểm tra kết nối tới FileSystem MCP Server...
2025-03-09 10:15:05.412 [main] INFO  c.r.e.m.service.McpIntegrationService - FileSystem MCP Client Tools sẵn sàng: 11
2025-03-09 10:15:05.500 [main] INFO  c.r.e.m.McpClientApplication - Started McpClientApplication in 4.892 seconds (process running for 5.231)
```
