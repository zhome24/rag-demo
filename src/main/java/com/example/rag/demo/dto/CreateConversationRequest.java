package com.example.rag.demo.dto;

/**新建会话的请求体：标题可选，不传就用默认值*/
public record CreateConversationRequest(String title) {
}
