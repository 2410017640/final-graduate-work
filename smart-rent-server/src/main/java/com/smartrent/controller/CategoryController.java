package com.smartrent.controller;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.smartrent.common.RequireRole;
import com.smartrent.common.Result;
import com.smartrent.common.Role;
import com.smartrent.entity.Category;
import com.smartrent.entity.Knowledge;
import com.smartrent.entity.Tag;
import com.smartrent.mapper.CategoryMapper;
import com.smartrent.mapper.KnowledgeMapper;
import com.smartrent.mapper.TagMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 自定义分组接口（标签分组 / 知识分类）
 *
 * 权限：查看登录即可（找房筛选、编辑页都要用）；增删改仅 ADMIN。
 * 重命名分组会同步更新条目上的旧分类名；删除分组会把组内条目归入"未分类"（category 置空）。
 */
@RestController
@RequestMapping("/category")
public class CategoryController {

    private final CategoryMapper categoryMapper;
    private final TagMapper tagMapper;
    private final KnowledgeMapper knowledgeMapper;

    public CategoryController(CategoryMapper categoryMapper, TagMapper tagMapper, KnowledgeMapper knowledgeMapper) {
        this.categoryMapper = categoryMapper;
        this.tagMapper = tagMapper;
        this.knowledgeMapper = knowledgeMapper;
    }

    /** 分组列表（type=TAG|KNOWLEDGE） */
    @GetMapping("/list")
    public Result<List<Category>> list(@RequestParam String type) {
        List<Category> list = categoryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getType, type)
                        .orderByAsc(Category::getId));
        return Result.success(list);
    }

    /** 新建分组 */
    @PostMapping
    @RequireRole(Role.ADMIN)
    public Result<Long> create(@RequestBody Category dto) {
        String name = dto.getName() == null ? "" : dto.getName().trim();
        if (name.isEmpty()) {
            throw new com.smartrent.common.BusinessException("分组名不能为空");
        }
        if (name.equals("未分类")) {
            throw new com.smartrent.common.BusinessException("“未分类”是系统保留分组，无需新建");
        }
        Long exists = categoryMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getType, dto.getType())
                        .eq(Category::getName, name));
        if (exists != null && exists > 0) {
            throw new com.smartrent.common.BusinessException("同名分组已存在");
        }
        Category c = new Category();
        c.setName(name);
        c.setType(dto.getType());
        c.setCreateTime(LocalDateTime.now());
        categoryMapper.insert(c);
        return Result.success(c.getId());
    }

    /** 重命名分组（同步条目上的旧分类名） */
    @PutMapping("/{id}")
    @RequireRole(Role.ADMIN)
    @Transactional
    public Result<Void> rename(@PathVariable Long id, @RequestBody Category dto) {
        Category c = categoryMapper.selectById(id);
        if (c == null) {
            throw new com.smartrent.common.BusinessException("分组不存在");
        }
        String name = dto.getName() == null ? "" : dto.getName().trim();
        if (name.isEmpty()) {
            throw new com.smartrent.common.BusinessException("分组名不能为空");
        }
        String old = c.getName();
        if (name.equals(old)) {
            return Result.success();
        }
        c.setName(name);
        categoryMapper.updateById(c);
        if (Category.TYPE_TAG.equals(c.getType())) {
            tagMapper.update(null, new LambdaUpdateWrapper<Tag>()
                    .eq(Tag::getCategory, old).set(Tag::getCategory, name));
        } else {
            knowledgeMapper.update(null, new LambdaUpdateWrapper<Knowledge>()
                    .eq(Knowledge::getCategory, old).set(Knowledge::getCategory, name));
        }
        return Result.success();
    }

    /** 删除分组（组内条目归入"未分类"，即 category 置空；分组本身删除） */
    @DeleteMapping("/{id}")
    @RequireRole(Role.ADMIN)
    @Transactional
    public Result<Void> remove(@PathVariable Long id) {
        Category c = categoryMapper.selectById(id);
        if (c == null) {
            return Result.success();
        }
        if (Category.TYPE_TAG.equals(c.getType())) {
            tagMapper.update(null, new LambdaUpdateWrapper<Tag>()
                    .eq(Tag::getCategory, c.getName()).set(Tag::getCategory, ""));
        } else {
            knowledgeMapper.update(null, new LambdaUpdateWrapper<Knowledge>()
                    .eq(Knowledge::getCategory, c.getName()).set(Knowledge::getCategory, ""));
        }
        categoryMapper.deleteById(id);
        return Result.success();
    }

    /** 供 AI 提示词等场景使用的简单 map 视图（未使用可忽略） */
    Map<String, Object> toMap(Category c) {
        return Map.of("id", c.getId(), "name", c.getName(), "type", c.getType());
    }
}
