package com.example.rag.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.rag.demo.entity.Conversation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 继承BaseMapper就自动拥有insert/selectById/selectList/updateById/deleteById等方法
 * 一行SQL都不用写
 * @Mapper让MyBatis扫描到它并生成代理实现
 */
@Mapper
public interface ConversationMapper extends BaseMapper<Conversation>{
}

