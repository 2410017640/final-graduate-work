package com.smartrent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.smartrent.common.BusinessException;
import com.smartrent.common.LoginUserContext;
import com.smartrent.dto.FilterCondition;
import com.smartrent.dto.HouseAuditDTO;
import com.smartrent.dto.HousePublishDTO;
import com.smartrent.entity.House;
import com.smartrent.entity.Tag;
import com.smartrent.entity.User;
import com.smartrent.mapper.HouseMapper;
import com.smartrent.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 房源业务：发布、修改、删除、上下架、查询、审核
 */
@Service
public class HouseService {

    private static final int MAX_LIST_SIZE = 100;

    private final HouseMapper houseMapper;
    private final TagService tagService;
    private final NlParser nlParser;
    private final UserMapper userMapper;

    public HouseService(HouseMapper houseMapper, TagService tagService, NlParser nlParser, UserMapper userMapper) {
        this.houseMapper = houseMapper;
        this.tagService = tagService;
        this.nlParser = nlParser;
        this.userMapper = userMapper;
    }

    /**
     * 房东发布房源：初始状态为“待审核”
     */
    @Transactional
    public Long publish(HousePublishDTO dto) {
        Long landlordId = LoginUserContext.getUserId();
        validatePublishDTO(dto);
        House house = new House();
        house.setLandlordId(landlordId);
        house.setTitle(dto.getTitle());
        house.setDescription(dto.getDescription());
        house.setAddress(dto.getAddress());
        house.setArea(dto.getArea());
        house.setRoomCount(dto.getRoomCount());
        house.setHallCount(dto.getHallCount());
        house.setRent(dto.getRent());
        house.setRentType(dto.getRentType() == null ? 1 : dto.getRentType());
        house.setOrientation(dto.getOrientation());
        house.setFloor(dto.getFloor());
        house.setTotalFloor(dto.getTotalFloor());
        house.setImages(dto.getImages());
        house.setStatus(House.STATUS_PENDING);
        house.setCreateTime(LocalDateTime.now());
        house.setUpdateTime(LocalDateTime.now());
        houseMapper.insert(house);
        // 维护房源-标签关系
        tagService.setHouseTags(house.getId(), dto.getTagIds());
        return house.getId();
    }

    /**
     * 房东修改自己的房源
     */
    @Transactional
    public void update(Long id, HousePublishDTO dto) {
        validatePublishDTO(dto);
        House house = getOwnedHouse(id);
        house.setTitle(dto.getTitle());
        house.setDescription(dto.getDescription());
        house.setAddress(dto.getAddress());
        house.setArea(dto.getArea());
        house.setRoomCount(dto.getRoomCount());
        house.setHallCount(dto.getHallCount());
        house.setRent(dto.getRent());
        if (dto.getRentType() != null) {
            house.setRentType(dto.getRentType());
        }
        house.setOrientation(dto.getOrientation());
        house.setFloor(dto.getFloor());
        house.setTotalFloor(dto.getTotalFloor());
        house.setImages(dto.getImages());
        // 修改后需重新审核：状态重置为待审核，同时清除上次的拒绝原因
        house.setStatus(House.STATUS_PENDING);
        house.setRejectReason("");
        house.setUpdateTime(LocalDateTime.now());
        houseMapper.updateById(house);
        // 重新设置房源-标签关系
        tagService.setHouseTags(id, dto.getTagIds());
    }

    /**
     * 房东删除自己的房源（同时解除标签关联）
     */
    @Transactional
    public void remove(Long id) {
        getOwnedHouse(id);
        houseMapper.deleteById(id);
        tagService.setHouseTags(id, null);
    }

    /**
     * 房东下架
     */
    public void offline(Long id) {
        House house = getOwnedHouse(id);
        house.setStatus(House.STATUS_OFFLINE);
        house.setUpdateTime(LocalDateTime.now());
        houseMapper.updateById(house);
    }

    /**
     * 房东重新上架：重新进入“待审核”
     */
    public void online(Long id) {
        House house = getOwnedHouse(id);
        house.setStatus(House.STATUS_PENDING);
        house.setUpdateTime(LocalDateTime.now());
        houseMapper.updateById(house);
    }

    /**
     * 我的房源（房东视角，按创建时间倒序）
     */
    public List<House> myHouses() {
        Long landlordId = LoginUserContext.getUserId();
        List<House> houses = houseMapper.selectList(new LambdaQueryWrapper<House>()
                .eq(House::getLandlordId, landlordId)
                .orderByDesc(House::getCreateTime)
                .last("LIMIT " + MAX_LIST_SIZE));
        fillTags(houses);
        fillLandlordNames(houses);
        return houses;
    }

    /**
     * 公开列表：只显示已通过(上架)的房源，支持标题/地址关键词模糊搜索
     */
    public List<House> listApproved(String keyword) {
        LambdaQueryWrapper<House> q = new LambdaQueryWrapper<House>()
                .eq(House::getStatus, House.STATUS_APPROVED);
        if (StringUtils.isNotBlank(keyword)) {
            q.and(w -> w.like(House::getTitle, keyword).or().like(House::getAddress, keyword));
        }
        q.orderByDesc(House::getCreateTime).last("LIMIT " + MAX_LIST_SIZE);
        List<House> houses = houseMapper.selectList(q);
        fillTags(houses);
        fillLandlordNames(houses);
        return houses;
    }

    /**
     * 自然语言筛选：把"近地铁的两居室4000以内"解析成结构化条件，再查已通过房源
     */
    public List<House> searchByQuery(String query) {
        return search(nlParser.parse(query));
    }

    /**
     * AI 解析找房：返回解析出的结构化条件、命中的预设标签和筛选结果，
     * 供前端把"解析出的条件"直观标出来
     */
    public Map<String, Object> aiSearch(String query) {
        FilterCondition fc = nlParser.parse(query);
        List<House> houses = search(fc);
        List<Tag> matchedTags = new ArrayList<>();
        if (fc.getTagIds() != null && !fc.getTagIds().isEmpty()) {
            Set<Long> ids = new java.util.HashSet<>(fc.getTagIds());
            matchedTags = tagService.listAll().stream()
                    .filter(t -> ids.contains(t.getId()))
                    .collect(Collectors.toList());
        }
        Map<String, Object> result = new HashMap<>();
        result.put("condition", fc);
        result.put("tags", matchedTags);
        result.put("houses", houses);
        return result;
    }

    /**
     * 按结构化条件筛选已通过房源（手动筛选与自然语言筛选共用同一套过滤逻辑）
     * 支持：标签(AND)、租金区间、室数、面积下限、关键词
     */
    public List<House> search(FilterCondition fc) {
        LambdaQueryWrapper<House> q = new LambdaQueryWrapper<House>()
                .eq(House::getStatus, House.STATUS_APPROVED);
        if (fc.getRoomCount() != null) {
            q.eq(House::getRoomCount, fc.getRoomCount());
        }
        if (fc.getMinRent() != null) {
            q.ge(House::getRent, fc.getMinRent());
        }
        if (fc.getMaxRent() != null) {
            q.le(House::getRent, fc.getMaxRent());
        }
        if (fc.getMinArea() != null) {
            q.ge(House::getArea, fc.getMinArea());
        }
        if (StringUtils.isNotBlank(fc.getKeyword())) {
            q.and(w -> w.like(House::getTitle, fc.getKeyword())
                    .or().like(House::getAddress, fc.getKeyword())
                    .or().like(House::getDescription, fc.getKeyword()));
        }
        if (fc.getTagIds() != null && !fc.getTagIds().isEmpty()) {
            List<Long> houseIds = tagService.listHouseIdsByTags(fc.getTagIds());
            if (houseIds.isEmpty()) {
                return new ArrayList<>();
            }
            q.in(House::getId, houseIds);
        }
        q.orderByDesc(House::getCreateTime).last("LIMIT " + MAX_LIST_SIZE);
        List<House> houses = houseMapper.selectList(q);
        fillTags(houses);
        fillLandlordNames(houses);
        return houses;
    }

    /**
     * 详情：仅已通过的房源可公开查看
     */
    public House detail(Long id) {
        House house = houseMapper.selectById(id);
        if (house == null || house.getStatus() != House.STATUS_APPROVED) {
            throw new BusinessException("房源不存在或未通过审核");
        }
        fillTags(List.of(house));
        fillLandlordNames(List.of(house));
        return house;
    }

    /**
     * 管理员：待审核列表（按提交时间正序）
     */
    public List<House> pendingList() {
        return houseMapper.selectList(new LambdaQueryWrapper<House>()
                .eq(House::getStatus, House.STATUS_PENDING)
                .orderByAsc(House::getCreateTime)
                .last("LIMIT " + MAX_LIST_SIZE));
    }

    /**
     * 管理员审核：通过或拒绝
     */
    public void audit(Long id, HouseAuditDTO dto) {
        House house = houseMapper.selectById(id);
        if (house == null) {
            throw new BusinessException("房源不存在");
        }
        if (house.getStatus() != House.STATUS_PENDING) {
            throw new BusinessException("该房源已审核，不能重复审核");
        }
        if (dto.getPass() != null && dto.getPass() == 1) {
            house.setStatus(House.STATUS_APPROVED);
            // 用空串清除旧拒绝原因：updateById 会跳过 null 字段
            house.setRejectReason("");
        } else {
            if (StringUtils.isBlank(dto.getRejectReason())) {
                throw new BusinessException("拒绝时必须填写原因");
            }
            house.setStatus(House.STATUS_REJECTED);
            house.setRejectReason(dto.getRejectReason());
        }
        house.setUpdateTime(LocalDateTime.now());
        houseMapper.updateById(house);
    }

    /**
     * 校验房源存在且属于当前登录房东（写操作共用）
     */
    private House getOwnedHouse(Long id) {
        House house = houseMapper.selectById(id);
        if (house == null) {
            throw new BusinessException("房源不存在");
        }
        Long current = LoginUserContext.getUserId();
        if (!current.equals(house.getLandlordId())) {
            throw new BusinessException("只能操作自己发布的房源");
        }
        return house;
    }

    /** 朝向只允许标准方位词，防止乱填数字或符号 */
    private static final Set<String> ORIENTATIONS = Set.of(
            "东", "南", "西", "北", "东南", "西南", "东北", "西北", "南北", "东西");

    private void validatePublishDTO(HousePublishDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getTitle())) {
            throw new BusinessException("房源标题不能为空");
        }
        if (dto.getTitle().length() > 100) {
            throw new BusinessException("房源标题不能超过 100 字");
        }
        if (dto.getRentType() != null && dto.getRentType() != 1 && dto.getRentType() != 2) {
            throw new BusinessException("租赁方式只能是整租或合租");
        }
        if (dto.getRent() == null || dto.getRent().signum() <= 0) {
            throw new BusinessException("月租必须大于 0");
        }
        if (dto.getRent().compareTo(new java.math.BigDecimal("100")) < 0
                || dto.getRent().compareTo(new java.math.BigDecimal("100000")) > 0) {
            throw new BusinessException("月租应在 100 ~ 100000 元之间");
        }
        if (dto.getArea() == null || dto.getArea().signum() <= 0) {
            throw new BusinessException("面积必须大于 0");
        }
        if (dto.getArea().compareTo(new java.math.BigDecimal("5")) < 0
                || dto.getArea().compareTo(new java.math.BigDecimal("2000")) > 0) {
            throw new BusinessException("面积应在 5 ~ 2000 平米之间");
        }
        if (dto.getRoomCount() == null || dto.getRoomCount() < 1 || dto.getRoomCount() > 10) {
            throw new BusinessException("室数应为 1 ~ 10 之间的整数");
        }
        if (dto.getHallCount() == null || dto.getHallCount() < 0 || dto.getHallCount() > 10) {
            throw new BusinessException("厅数应为 0 ~ 10 之间的整数");
        }
        if (dto.getFloor() != null && dto.getFloor() < 1) {
            throw new BusinessException("楼层不能小于 1");
        }
        if (dto.getTotalFloor() != null && dto.getTotalFloor() < 1) {
            throw new BusinessException("总楼层不能小于 1");
        }
        if (dto.getFloor() != null && dto.getTotalFloor() != null
                && dto.getFloor() > dto.getTotalFloor()) {
            throw new BusinessException("楼层不能高于总楼层");
        }
        if (StringUtils.isNotBlank(dto.getOrientation()) && !ORIENTATIONS.contains(dto.getOrientation().trim())) {
            throw new BusinessException("朝向只能是：东/南/西/北/东南/西南/东北/西北/南北/东西");
        }
        if (dto.getAddress() != null && dto.getAddress().length() > 200) {
            throw new BusinessException("地址不能超过 200 字");
        }
    }

    /**
     * 给房源列表批量回填标签（一次性查询，避免循环查库）
     */
    private void fillTags(List<House> houses) {
        if (houses == null || houses.isEmpty()) {
            return;
        }
        List<Long> houseIds = houses.stream()
                .map(House::getId)
                .collect(Collectors.toList());
        Map<Long, List<com.smartrent.entity.Tag>> tagMap = tagService.listTagsByHouseIds(houseIds);
        for (House house : houses) {
            house.setTags(tagMap.getOrDefault(house.getId(), List.of()));
        }
    }

    /**
     * 给房源列表批量回填房东昵称（一次性查用户，避免循环查库）
     */
    private void fillLandlordNames(List<House> houses) {
        if (houses == null || houses.isEmpty()) {
            return;
        }
        Set<Long> ids = houses.stream()
                .map(House::getLandlordId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return;
        }
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, ids));
        Map<Long, String> nameMap = new HashMap<>();
        for (User u : users) {
            String name = (u.getNickname() != null && !u.getNickname().isBlank())
                    ? u.getNickname() : u.getUsername();
            nameMap.put(u.getId(), name);
        }
        for (House h : houses) {
            h.setLandlordName(nameMap.get(h.getLandlordId()));
        }
    }
}
