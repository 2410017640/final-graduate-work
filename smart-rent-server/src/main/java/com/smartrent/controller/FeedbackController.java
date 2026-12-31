package com.smartrent.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartrent.common.BusinessException;
import com.smartrent.common.LoginUserContext;
import com.smartrent.common.RequireRole;
import com.smartrent.common.Result;
import com.smartrent.common.Role;
import com.smartrent.entity.Feedback;
import com.smartrent.mapper.FeedbackMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用户反馈接口：用户给管理员留言，管理员在"个人消息 -> 收到的反馈"中查看并回应
 *
 * 权限说明：
 * - 提交反馈 / 我的反馈：登录即可
 * - 全部反馈 / 回复：仅 ADMIN
 */
@RestController
@RequestMapping("/feedback")
public class FeedbackController {

    private static final int MAX_LIST_SIZE = 100;

    private final FeedbackMapper feedbackMapper;

    public FeedbackController(FeedbackMapper feedbackMapper) {
        this.feedbackMapper = feedbackMapper;
    }

    /** 提交反馈 */
    @PostMapping
    public Result<Long> create(@RequestBody Map<String, String> body) {
        String content = body == null ? null : body.get("content");
        if (content == null || content.trim().isEmpty()) {
            throw new BusinessException("反馈内容不能为空");
        }
        if (content.trim().length() > 500) {
            throw new BusinessException("反馈内容不能超过 500 字");
        }
        Feedback f = new Feedback();
        f.setUserId(LoginUserContext.getUserId());
        f.setContent(content.trim());
        f.setStatus(Feedback.STATUS_PENDING);
        f.setCreateTime(LocalDateTime.now());
        feedbackMapper.insert(f);
        return Result.success(f.getId());
    }

    /** 我的反馈（含管理员的回复） */
    @GetMapping("/my")
    public Result<List<Feedback>> my() {
        return Result.success(feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
                .eq(Feedback::getUserId, LoginUserContext.getUserId())
                .orderByDesc(Feedback::getCreateTime)
                .last("LIMIT " + MAX_LIST_SIZE)));
    }

    /** 全部反馈（管理员） */
    @GetMapping("/list")
    @RequireRole(Role.ADMIN)
    public Result<List<Feedback>> list() {
        return Result.success(feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
                .orderByDesc(Feedback::getCreateTime)
                .last("LIMIT " + MAX_LIST_SIZE)));
    }

    /** 管理员回复反馈 */
    @PutMapping("/{id}/reply")
    @RequireRole(Role.ADMIN)
    public Result<Void> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String reply = body == null ? null : body.get("reply");
        if (reply == null || reply.trim().isEmpty()) {
            throw new BusinessException("回复内容不能为空");
        }
        Feedback f = feedbackMapper.selectById(id);
        if (f == null) {
            throw new BusinessException("反馈不存在");
        }
        f.setReply(reply.trim());
        f.setAdminId(LoginUserContext.getUserId());
        f.setStatus(Feedback.STATUS_REPLIED);
        f.setReplyTime(LocalDateTime.now());
        feedbackMapper.updateById(f);
        return Result.success();
    }
}
