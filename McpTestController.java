package com.rikkei.express.mcp.controller;

import com.rikkei.express.mcp.service.McpIntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/mcp")
public class McpTestController {

    private final McpIntegrationService mcpService;

    public McpTestController(McpIntegrationService mcpService) {
        this.mcpService = mcpService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, String>> getStatus() {
        mcpService.testConnections();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Đã kết nối thành công tới Postgres và FileSystem MCP Servers."));
    }
}
