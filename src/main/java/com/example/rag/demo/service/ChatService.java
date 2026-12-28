package com.example.rag.demo.service;

import com.example.rag.demo.common.BizException;
import com.example.rag.demo.dto.ChatAnswer;
import com.example.rag.demo.dto.ChatRequest;
import com.example.rag.demo.entity.Conversation;
import org.apache.tomcat.websocket.WsRemoteEndpointAsync;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 聊天服务：只负责"把问题发给模型、拿回答案、处理 AI 层的失败"。
 * <p>
 * 为什么不写在 Controller 里：
 * 1) 以后要加"多轮记忆""流式输出"，都改这里，Controller 不用动
 * 2) 可以被其他地方复用（比如定时任务、另一个接口）
 * 3) 单元测试时可以单独测这个类
 */
@Service
public class ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private final ChatClient chatClient;
    private final ConversationService conversationService;
    private final ObjectMapper objectMapper;

    public ChatService(ChatClient chatClient, ConversationService conversationService, ObjectMapper objectMapper) {
        this.chatClient = chatClient;
        this.conversationService = conversationService;
        this.objectMapper = objectMapper;
    }

    /**
     * 流式回答
     * 和ask()的区别只在“模型那段”：原来call()等完整结果
     * 现在stream()拿到的是一串片段（Flux<String<），来一个推一个
     * 落库策略：
     * 用户问题先落库（模型失败也不会丢）
     * 回答边收变拼接，结束时一次性落库（避免每个判断写一次数据库）
     */
    public void streamAsk(ChatRequest request, SseEmitter emitter) {
        //1.建/去会话
        Conversation conversation=request.conversationId()==null
                ? conversationService.create(titleFrom(request.message()))
                : conversationService.mustGet(request.conversationId());
        //2.用户问题落库
        conversationService.append(conversation.getId(), "user", request.message());
        //3.先把会话id告诉前端（前端要靠它继续追问）
        sendEvent(emitter, "meta", java.util.Map.of("conversationId", conversation.getId()));
        StringBuilder collected = new StringBuilder();
        //4.订阅流：onNext推片段/onError推错误/onComplete收尾
        chatClient.prompt()
                .user(request.message())
                .stream() //<-关键：stream()返回Flux<String>
                .content() //只要文本增量
                .subscribe(
                        chunk -> {
                            collected.append(chunk);
                            sendEvent(emitter, "delta", java.util.Map.of("text", chunk));
                        },
                        error -> {
                            log.error("流式调用失败", error);
                            sendEvent(emitter, "error",
                                    java.util.Map.of("message", "模型调用失败，请稍后重试"));
                        },
                        () -> {
                            saveAnswer(conversation.getId(), collected);
                            sendEvent(emitter, "done", java.util.Map.of());
                            emitter.complete();
                        }
                );
    }

    /**把事件写成SSE帧；客户端断开时别抛异常炸线程*/
    private void sendEvent(SseEmitter emitter,String event,Object payload){
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().name(event).data(json));
        } catch (Exception e) {
            //用户关页面/网络断了会走到这里，属于正常情况
            log.debug("SSE 推送失败（客户端可能已断开:{}",e.getMessage());
        }
    }

    /**
     * 非空才落库，避免存一条空回答
     */
    private void saveAnswer(Long conversationId, StringBuilder answer) {
        if (answer.length() > 0) {
            conversationService.append(conversationId, "ai", answer.toString());
        }
    }

    /**一次回答：建/取会话->存问题->调模型->存回答*/
    public ChatAnswer ask(ChatRequest request){
        //1.拿到或新建会话
        Conversation conversation=request.conversationId()==null
                ? conversationService.create(titleFrom(request.message())) :
                conversationService.mustGet(request.conversationId());
        if (conversation.getId() != null && conversationService.countMessages(conversation.getId())== 0) {
            conversationService.updateTitle(conversation.getId(),titleFrom(request.message()));
        }
        //2.先把问题回答落库（即使后面模型失败，问题也不会丢）
        conversationService.append(conversation.getId(),"user", request.message());
        //3.调模型（网络+几十秒，绝不能放在事务里）
        String answer = callModel(request.message());
        //4.回答落库
        conversationService.append(conversation.getId(),"ai",answer);
        return new ChatAnswer(conversation.getId(), answer);
    }

    /**调模型并把各种异常翻译成业务异常*/
    private String callModel(String userMessage){
        try{
            String answer=
                    chatClient.prompt().user(userMessage).call().content();
            if (answer==null||answer.isBlank()){
                throw new BizException(502, "模型没有返回内容，请换个问法再试");
            }
            return answer;
        }catch (BizException e){
            throw e;
        }catch (Exception e){
            //只记录长度，不记录原文（避免日志泄露业务内容）
            log.error("调用大模型失败，questionLength={}",userMessage.length(),e);
            throw new BizException(502, "调用大模型失败，请稍后重试");
        }
    }

    /**会话标题：取问题前20个字，超长加省略号*/
    private String titleFrom(String message){
        String t=message.strip();
        return t.length() <= 20 ? t : t.substring(0, 20) + "...";
    }



}
