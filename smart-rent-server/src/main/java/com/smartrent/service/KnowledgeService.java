package com.smartrent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.smartrent.common.BusinessException;
import com.smartrent.common.Role;
import com.smartrent.dto.KnowledgeDTO;
import com.smartrent.entity.House;
import com.smartrent.entity.Knowledge;
import com.smartrent.mapper.HouseMapper;
import com.smartrent.mapper.KnowledgeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识库业务：公共知识与房源知识的权限控制、检索和维护
 */
@Service
public class KnowledgeService {

    private static final int MAX_LIST_SIZE = 100;

    private final KnowledgeMapper knowledgeMapper;
    private final HouseMapper houseMapper;

    public KnowledgeService(KnowledgeMapper knowledgeMapper, HouseMapper houseMapper) {
        this.knowledgeMapper = knowledgeMapper;
        this.houseMapper = houseMapper;
    }

    /** 按当前用户权限列出知识；房东只能看到自己的房源知识和公共知识。 */
    public List<Knowledge> list(String category, Long houseId, Long userId, String role) {
        LambdaQueryWrapper<Knowledge> q = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(category)) {
            q.eq(Knowledge::getCategory, category);
        }
        if (Role.ADMIN.equals(role)) {
            if (houseId != null) {
                q.eq(Knowledge::getHouseId, houseId);
            }
        } else if (Role.LANDLORD.equals(role)) {
            List<Long> ownedHouseIds = ownedHouseIds(userId);
            if (houseId != null) {
                if (!ownedHouseIds.contains(houseId)) {
                    throw new BusinessException("只能查看自己房源的知识");
                }
                q.and(w -> w.eq(Knowledge::getHouseId, houseId).or().isNull(Knowledge::getHouseId));
            } else if (ownedHouseIds.isEmpty()) {
                q.isNull(Knowledge::getHouseId);
            } else {
                q.and(w -> w.isNull(Knowledge::getHouseId).or().in(Knowledge::getHouseId, ownedHouseIds));
            }
        } else {
            if (houseId != null) {
                ensureApprovedHouse(houseId);
                q.and(w -> w.eq(Knowledge::getHouseId, houseId).or().isNull(Knowledge::getHouseId));
            } else {
                q.isNull(Knowledge::getHouseId);
            }
        }
        q.orderByAsc(Knowledge::getId).last("LIMIT " + MAX_LIST_SIZE);
        return knowledgeMapper.selectList(q);
    }

    /** 问答检索：公共知识 + 指定已上架房源的私有知识。 */
    public List<Knowledge> listForHouse(Long houseId) {
        LambdaQueryWrapper<Knowledge> q = new LambdaQueryWrapper<>();
        if (houseId == null) {
            q.isNull(Knowledge::getHouseId);
        } else {
            q.and(w -> w.eq(Knowledge::getHouseId, houseId).or().isNull(Knowledge::getHouseId));
        }
        return knowledgeMapper.selectList(q.orderByAsc(Knowledge::getId).last("LIMIT " + MAX_LIST_SIZE));
    }

    /**
     * 关键词搜索（问题/答案模糊匹配），供 AI 问答(P8) 与 RAG(P9) 检索复用
     */
    public List<Knowledge> search(String keyword, Long houseId, Long userId, String role) {
        List<Knowledge> candidates = list(null, houseId, userId, role);
        if (StringUtils.isBlank(keyword)) {
            return candidates;
        }
        String normalized = keyword.trim();
        return candidates.stream()
                .filter(k -> (k.getQuestion() != null && k.getQuestion().contains(normalized))
                        || (k.getAnswer() != null && k.getAnswer().contains(normalized)))
                .toList();
    }

    /** 新增公共知识或房源知识。房源知识只能由管理员或房源所属房东维护。 */
    @Transactional
    public Long create(KnowledgeDTO dto, Long userId, String role) {
        validate(dto);
        validateHousePermission(dto.getHouseId(), userId, role);
        Knowledge k = new Knowledge();
        k.setHouseId(dto.getHouseId());
        k.setQuestion(dto.getQuestion().trim());
        k.setAnswer(dto.getAnswer().trim());
        k.setCategory(StringUtils.isBlank(dto.getCategory()) ? "" : dto.getCategory().trim());
        k.setCreateTime(LocalDateTime.now());
        k.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.insert(k);
        return k.getId();
    }

    /** 修改知识，房东不能把知识移动到其他房源。 */
    @Transactional
    public void update(Long id, KnowledgeDTO dto, Long userId, String role) {
        validate(dto);
        Knowledge k = knowledgeMapper.selectById(id);
        if (k == null) {
            throw new BusinessException("知识不存在");
        }
        validateHousePermission(k.getHouseId(), userId, role);
        k.setQuestion(dto.getQuestion().trim());
        k.setAnswer(dto.getAnswer().trim());
        if (dto.getCategory() != null) {
            k.setCategory(dto.getCategory().trim());
        }
        if (Role.ADMIN.equals(role) && dto.getHouseId() != null && !dto.getHouseId().equals(k.getHouseId())) {
            validateHousePermission(dto.getHouseId(), userId, role);
            k.setHouseId(dto.getHouseId());
        }
        k.setUpdateTime(LocalDateTime.now());
        knowledgeMapper.updateById(k);
    }

    /** 删除知识，房东只能删除自己房源的知识。 */
    @Transactional
    public void remove(Long id, Long userId, String role) {
        Knowledge k = knowledgeMapper.selectById(id);
        if (k == null) {
            throw new BusinessException("知识不存在");
        }
        validateHousePermission(k.getHouseId(), userId, role);
        knowledgeMapper.deleteById(id);
    }

    /** 将房东或管理员的人工回答沉淀为房源知识，避免同一问题反复转人工。 */
    @Transactional
    public void upsertFromAnswer(Long houseId, String question, String answer) {
        if (houseId == null) {
            return;
        }
        Knowledge existing = knowledgeMapper.selectOne(new LambdaQueryWrapper<Knowledge>()
                .eq(Knowledge::getHouseId, houseId)
                .eq(Knowledge::getQuestion, question.trim())
                .last("LIMIT 1"));
        if (existing == null) {
            Knowledge knowledge = new Knowledge();
            knowledge.setHouseId(houseId);
            knowledge.setQuestion(question.trim());
            knowledge.setAnswer(answer.trim());
            knowledge.setCategory("房源补充");
            knowledge.setCreateTime(LocalDateTime.now());
            knowledge.setUpdateTime(LocalDateTime.now());
            knowledgeMapper.insert(knowledge);
        } else {
            existing.setAnswer(answer.trim());
            existing.setUpdateTime(LocalDateTime.now());
            knowledgeMapper.updateById(existing);
        }
    }

    private void validate(KnowledgeDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getQuestion()) || StringUtils.isBlank(dto.getAnswer())) {
            throw new BusinessException("问题和答案不能为空");
        }
    }

    private void validateHousePermission(Long houseId, Long userId, String role) {
        if (houseId == null) {
            if (!Role.ADMIN.equals(role)) {
                throw new BusinessException("房东知识必须关联具体房源");
            }
            return;
        }
        House house = houseMapper.selectById(houseId);
        if (house == null) {
            throw new BusinessException("关联房源不存在");
        }
        if (!Role.ADMIN.equals(role) && (!Role.LANDLORD.equals(role) || !house.getLandlordId().equals(userId))) {
            throw new BusinessException("只能维护自己房源的知识");
        }
    }

    private List<Long> ownedHouseIds(Long userId) {
        return houseMapper.selectList(new LambdaQueryWrapper<House>()
                        .eq(House::getLandlordId, userId))
                .stream().map(House::getId).toList();
    }

    private void ensureApprovedHouse(Long houseId) {
        House house = houseMapper.selectById(houseId);
        if (house == null || house.getStatus() != House.STATUS_APPROVED) {
            throw new BusinessException("房源不存在或未上架");
        }
    }
}
