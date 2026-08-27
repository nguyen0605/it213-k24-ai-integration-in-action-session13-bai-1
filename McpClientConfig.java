package com.rikkei.express.mcp.config;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import jakarta.annotation.PreDestroy;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class McpClientConfig {

    private static final Logger log = LoggerFactory.getLogger(McpClientConfig.class);
    private final List<ProcessHandle> trackedProcesses = new ArrayList<>();

    @Value("${mcp.postgres.connection-string}")
    private String postgresConnectionString;

    @Value("${mcp.filesystem.directory}")
    private String rawFilesystemPath;

    @Bean(name = "postgresMcpClient")
    public McpSyncClient postgresMcpClient() {
        log.info("Khởi tạo Postgres MCP Client...");
        ServerParameters params = ServerParameters.builder("cmd.exe")
                .args("/c", "npx", "-y", "@modelcontextprotocol/server-postgres", postgresConnectionString)
                .build();

        StdioClientTransport transport = new StdioClientTransport(params);
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(15))
                .build();

        client.initialize();
        log.info("Kết nối Postgres MCP Client thành công.");
        return client;
    }

    @Bean(name = "filesystemMcpClient")
    public McpSyncClient filesystemMcpClient() {
        log.info("Khởi tạo FileSystem MCP Client...");
        
        // Chuẩn hóa đường dẫn Windows Path chống lỗi thoát ký tự backslash (\\)
        String sanitizedPath = new File(rawFilesystemPath).getAbsolutePath().replace("\\", "/");
        
        ServerParameters params = ServerParameters.builder("cmd.exe")
                .args("/c", "npx", "-y", "@modelcontextprotocol/server-filesystem", sanitizedPath)
                .build();

        StdioClientTransport transport = new StdioClientTransport(params);
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(15))
                .build();

        client.initialize();
        log.info("Kết nối FileSystem MCP Client thành công với đường dẫn: {}", sanitizedPath);
        return client;
    }

    @PreDestroy
    public void cleanupOrphanedProcessesOnWindows() {
        log.info("Đang tiến hành dọn dẹp tiến trình con MCP Server (Orphaned Process Cleanup)...process termination starting.");
        try {
            ProcessHandle.allProcesses()
                    .filter(ph -> ph.info().command().orElse("").toLowerCase().contains("node.exe")
                               || ph.info().command().orElse("").toLowerCase().contains("cmd.exe"))
                    .filter(ph -> {
                        String cmdLine = ph.info().commandLine().orElse("");
                        return cmdLine.contains("server-postgres") || cmdLine.contains("server-filesystem");
                    })
                    .forEach(ph -> {
                        log.info("Thực hiện ngắt tiến trình con PID: {}", ph.pid());
                        ph.destroyForcibly();
                    });
        } catch (Exception e) {
            log.error("Lỗi trong quá trình dọn dẹp tiến trình con: {}", e.getMessage());
        }
    }
}
