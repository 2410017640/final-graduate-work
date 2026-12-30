package com.smartrent.service;

import com.smartrent.entity.Tag;
import com.smartrent.dto.FilterCondition;
import com.smartrent.mapper.TagMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RuleNlParserTest {

    @Test
    void parsesRentRoomAreaAndTags() {
        Tag tag = new Tag();
        tag.setId(7L);
        tag.setName("近地铁");
        TagMapper tagMapper = mock(TagMapper.class);
        when(tagMapper.selectList(any())).thenReturn(List.of(tag));

        FilterCondition result = new RuleNlParser(tagMapper).parse("近地铁的两居室 4000以内 60平米");

        assertEquals(List.of(7L), result.getTagIds());
        assertEquals(2, result.getRoomCount());
        assertEquals(new BigDecimal("4000"), result.getMaxRent());
        assertEquals(new BigDecimal("60"), result.getMinArea());
    }
}
