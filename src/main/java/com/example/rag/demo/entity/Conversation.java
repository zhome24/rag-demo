package com.example.rag.demo.entity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 对应数据库conversation表
 * @TableName告诉MyBatis-Plus这个类操作哪张表
 */
@TableName("conversation")
public class Conversation {
    /** @TableId(type=AUTO):主键由数据库自增生成，插入时不用赋值*/
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    /**字段名createdAt对应列名created_at（靠map-underscore-to-camel-case配置)*/
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    // ↓↓↓ IDE 可以一键生成：右键 → Generate → Getter and Setter ↓↓↓

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
