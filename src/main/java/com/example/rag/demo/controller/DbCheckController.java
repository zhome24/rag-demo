package com.example.rag.demo.controller;

import com.example.rag.demo.common.Result;
import com.example.rag.demo.mapper.ConversationMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 临时接口：只为验证"Spring能连上MySQL"
 * 验证通过后就可以删掉，或者留着当健康检查
 */
@RestController
public class DbCheckController {
    private final ConversationMapper conversationMapper;

    public DbCheckController(ConversationMapper conversationMapper) {
        this.conversationMapper = conversationMapper;
    }
    /**返回会话表当前行数：差得到说明数据源配置正确*/
    @GetMapping("api/db/ping")
    public Result<Long> ping(){
        //selectCount(null)=SELECT COUNT(*) FROM conversation
        return Result.ok(conversationMapper.selectCount(null));
    }

}
