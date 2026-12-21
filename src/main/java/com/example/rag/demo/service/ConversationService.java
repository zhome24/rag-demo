package com.example.rag.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.rag.demo.common.BizException;
import com.example.rag.demo.entity.Conversation;
import com.example.rag.demo.entity.Message;
import com.example.rag.demo.mapper.ConversationMapper;
import com.example.rag.demo.mapper.MessageMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话与消息的读写都集中在这里
 * 没有加@Transactional:每次只写一行，MyBatis-Plus默认自动提交就够了
 * （一旦方法上挂了@Transactional,调模型那几十秒会一直占着数据库链接，非常危险
 */
@Service
public class ConversationService {
    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;

    public ConversationService(ConversationMapper conversationMapper, MessageMapper messageMapper) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
    }

    /**新建会话，insert之后MyBatis-Plus会把自增id回写到对象里*/
    public Conversation create(String title){
        Conversation c=new Conversation();
        c.setTitle(title==null||title.isBlank()?"新会话":title);
        conversationMapper.insert(c);
        return c;
    }

    /**会话列表：按最后活跃时间倒叙（最近聊的在前）*/
    public List<Conversation> list(){
        return conversationMapper.selectList(
                new LambdaQueryWrapper<Conversation>()
                        .orderByDesc(Conversation::getUpdatedAt)
                        .orderByDesc(Conversation::getId)
        );
    }

    /**按id查会话，不存在直接抛业务异常（全局异常处理会转成400/404）*/
    public Conversation mustGet(Long id){
        Conversation c= conversationMapper.selectById(id);
        if(c==null){
            throw new BizException(404, "会话不存在:" + id);
        }
        return c;
    }

    /**追加一条消息，并把会话的“最后活跃时间”刷新*/
    public void append(Long conversationId,String role,String content){
        Message m=new Message();
        m.setConversationId(conversationId);
        m.setRole(role);
        m.setContent(content);
        messageMapper.insert(m);
        touch(conversationId);
    }

    /**某会话的全部消息，按id升序=按时间先后*/
    public List<Message> history(Long conversationId){
        mustGet(conversationId);//先校验存在，避免查了个空数组还以为是没数据
        return messageMapper.selectList(
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getConversationId, conversationId)
                        .orderByAsc(Message::getId)
        );
    }

    /**只更新updated_at:new一个对象只设id和时间，其他字段不会被清空*/
    public void touch(Long conversationId){
        Conversation c=new Conversation();
        c.setId(conversationId);
        c.setUpdatedAt(LocalDateTime.now());
        conversationMapper.updateById(c);
    }

    /**
     * 删除会话及其所有消息
     *
     * @Transactional:消息删除和会话删除妖要么都成功、要么都回滚，否则会留下“孤儿消息”
     */
    @Transactional
    public void delete(Long conversationId) {
        mustGet(conversationId);
        messageMapper.delete(
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getConversationId, conversationId)
        );
        conversationMapper.deleteById(conversationId);
    }

    /**
     * 该会话已有多少条消息，用来判断“是不是第一次提问”
     */
    public long countMessages(Long conversationId) {
        return messageMapper.selectCount(
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getConversationId, conversationId)
        );
    }

    /**
     * 只更新标题（updateById只改非null字段，不会动别的列）
     */
    public void updateTitle(Long conversationId, String title) {
        Conversation c = new Conversation();
        c.setId(conversationId);
        c.setTitle(title);
        conversationMapper.updateById(c);
    }

}
