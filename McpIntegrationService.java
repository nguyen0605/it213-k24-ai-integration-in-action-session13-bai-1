package com.rikkei.express.mcp.service;

import io.modelcontextprotocol.client.McpSyncClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class McpIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(McpIntegrationService.class);

    private final McpSyncClient postgresMcpClient;
    private final McpSyncClient filesystemMcpClient;

    public McpIntegrationService(
            @Qualifier("postgresMcpClient") McpSyncClient postgresMcpClient,
            @Qualifier("filesystemMcpClient") McpSyncClient filesystemMcpClient) {
        this.postgresMcpClient = postgresMcpClient;
        this.filesystemMcpClient = filesystemMcpClient;
    }

    public void testConnections() {
        log.info("Đang kiểm tra kết nối tới Postgres MCP Server...");
        var pgTools = postgresMcpClient.listTools();
        log.info("Postgres MCP Client Tools sẵn sàng: {}", pgTools.tools().size());

        log.info("Đang kiểm tra kết nối tới FileSystem MCP Server...");
        var fsTools = filesystemMcpClient.listTools();
        log.info("FileSystem MCP Client Tools sẵn sàng: {}", fsTools.tools().size());
    }
}
