package com.smartrent.controller;

import com.smartrent.common.LoginUserContext;
import com.smartrent.common.RequireRole;
import com.smartrent.common.Result;
import com.smartrent.common.Role;
import com.smartrent.dto.KnowledgeDTO;
import com.smartrent.entity.Knowledge;
import com.smartrent.service.KnowledgeService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库接口
 *
 * 权限说明：
 * - 列表/搜索：按角色返回公共知识和可访问的房源知识
 * - 公共知识：仅 ADMIN 维护；房源知识：房源所属 LANDLORD 或 ADMIN 维护
 */
@RestController
@RequestMapping("/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    /** 知识列表（可按分类过滤） */
    @GetMapping("/list")
    public Result<List<Knowledge>> list(@RequestParam(required = false) String category,
                                        @RequestParam(required = false) Long houseId) {
        return Result.success(knowledgeService.list(category, houseId,
                LoginUserContext.getUserId(), LoginUserContext.getRole()));
    }

    /** 关键词搜索（供 AI 问答检索） */
    @GetMapping("/search")
    public Result<List<Knowledge>> search(@RequestParam("q") String q,
                                          @RequestParam(required = false) Long houseId) {
        return Result.success(knowledgeService.search(q, houseId,
                LoginUserContext.getUserId(), LoginUserContext.getRole()));
    }

    /** 管理员新增知识 */
    @PostMapping
    public Result<Long> create(@RequestBody KnowledgeDTO dto) {
        return Result.success(knowledgeService.create(dto, LoginUserContext.getUserId(), LoginUserContext.getRole()));
    }

    /** 管理员修改知识 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody KnowledgeDTO dto) {
        knowledgeService.update(id, dto, LoginUserContext.getUserId(), LoginUserContext.getRole());
        return Result.success();
    }

    /** 管理员删除知识 */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        knowledgeService.remove(id, LoginUserContext.getUserId(), LoginUserContext.getRole());
        return Result.success();
    }
}
