package com.example.rag.demo.controller;

import com.example.rag.demo.common.Result;
import com.example.rag.demo.dto.CreateConversationRequest;
import com.example.rag.demo.entity.Conversation;
import com.example.rag.demo.entity.Message;
import com.example.rag.demo.service.ConversationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {
    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /**
     * 新建会话（前端“新对话”按钮用）
     */
    @PostMapping
    public Result<Conversation> create(@RequestBody(required =
            false) CreateConversationRequest request) {
        String title = request == null ? null : request.title();
        return Result.ok(conversationService.create(title));
    }

    /**
     * 会话列表（侧边栏用）
     */
    @GetMapping
    public Result<List<Conversation>> list() {
        return Result.ok(conversationService.list());
    }

    /**某个会话的历史消息*/
    @GetMapping("/{id}/messages")
    public Result<List<Message>> message(@PathVariable Long id){
        return Result.ok(conversationService.history(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        conversationService.delete(id);
        return Result.ok(null);
    }
}
