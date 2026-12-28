package com.example.rag.demo.controller;

import com.example.rag.demo.common.Result;
import com.example.rag.demo.dto.ChatAnswer;
import com.example.rag.demo.dto.ChatRequest;
import com.example.rag.demo.service.ChatService;
import com.example.rag.demo.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import java.awt.*;

/**
 * 聊天接口。
 * &#064;RestController  = @Controller + @ResponseBody：方法返回值直接序列化成 JSON。
 */
@RestController
public class ChatController {
    private final ChatService chatService;
    private final RateLimitService rateLimitService;
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    /**
     * 构造器注入：只依赖Service,不依赖任何AI细节
     */
    public ChatController(ChatService chatService, RateLimitService rateLimitService) {
        this.chatService = chatService;
        this.rateLimitService = rateLimitService;
    }

    /**
     * 新接口：POST /api/chat,请求体{"message":"..."}
     *
     * @RequestBody:从 HTTP body里读JSON（而不是URL参数）
     * @Valid：触发ChatRequest里的@NotBlank/@Size校验，失败会抛给全局处理器 用POST的原因：长文本不受URL长度限制，也不会出现访问日志/浏览器历史里
     */
    @PostMapping("/api/chat")
    public Result<ChatAnswer> chat(@Valid @RequestBody ChatRequest request
    , HttpServletRequest httpRequest) {
        //按客户端ip限流：先拦一道，再谈业务
        rateLimitService.checkChat(clientIP(httpRequest));
        return Result.ok(chatService.ask(request));
    }

    /**
     * 取真实客户端IP
     * 直接remoteAddr在生产环境拿到的是Nginx的IP，所以要看X-Forwarded-For;
     * 它可能是一个逗号分隔的链（client,proxy1,proxy2），取第一个
     */
    private String clientIP(HttpServletRequest request){
        String xff= request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @PostMapping(value = "/api/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request,
                             HttpServletRequest httpRequest) {
        //限流和普通接口一致，防止刷额度
        rateLimitService.checkChat(clientIP(httpRequest));
        //0l=不设超时（模型偶尔很慢）；也可以写120_000L表示120秒
        SseEmitter emitter = new SseEmitter(0L);
        //客户端断开时释放资源（不写也能跑，但生产环境建议加）
        emitter.onCompletion(()->log.debug("SSE完成"));
        emitter.onTimeout(emitter::complete);
        chatService.streamAsk(request,emitter);
        return emitter;
    }
}
