package com.example.rag.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.rag.demo.entity.Message;
import org.apache.ibatis.annotations.Mapper;
@Mapper
public interface MessageMapper extends BaseMapper<Message>{
}
