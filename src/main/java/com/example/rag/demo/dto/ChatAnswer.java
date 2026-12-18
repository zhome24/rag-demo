package com.example.rag.demo.dto;

/**
 * 回答不再只有文本：告诉前端“这句话属于哪个会话”，前端才能继续追问
 * record会被Jackson自动序列化成{"conversationId":1,"answer":"..."}
 */
public record ChatAnswer(Long conversationId,String answer) {
}
