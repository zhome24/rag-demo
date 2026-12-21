package com.example.rag.demo.service;

import com.example.rag.demo.common.BizException;
import com.example.rag.demo.dto.ChatAnswer;
import com.example.rag.demo.dto.ChatRequest;
import com.example.rag.demo.entity.Conversation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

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
    public final ConversationService conversationService;

    public ChatService(ChatClient chatClient,ConversationService
            conversationService) {
        this.chatClient = chatClient;
        this.conversationService=conversationService;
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
