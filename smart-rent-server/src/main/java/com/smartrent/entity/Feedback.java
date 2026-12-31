package com.smartrent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户反馈实体，对应 feedback 表：用户给管理员留言，管理员回复
 */
@Data
@TableName("feedback")
public class Feedback {

    public static final Integer STATUS_PENDING = 0;
    public static final Integer STATUS_REPLIED = 1;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 反馈发起用户ID */
    private Long userId;

    /** 反馈内容 */
    private String content;

    /** 管理员回复内容；为空表示待回复 */
    private String reply;

    /** 回复的管理员ID */
    private Long adminId;

    /** 状态：0待回复 1已回复 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime replyTime;
}
