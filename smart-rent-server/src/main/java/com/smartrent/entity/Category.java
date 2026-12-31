package com.smartrent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 自定义分组（标签分组 / 知识分类共用一张表，用 type 区分）
 */
@Data
@TableName("category")
public class Category {

    public static final String TYPE_TAG = "TAG";
    public static final String TYPE_KNOWLEDGE = "KNOWLEDGE";

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** TAG / KNOWLEDGE */
    private String type;

    private LocalDateTime createTime;
}
