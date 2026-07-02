package com.tplink.ac.mapper;

import com.tplink.ac.domain.ApEvent;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ApEventMapper {
    int insert(ApEvent event);
    List<ApEvent> findRecent(@Param("mac") String mac, @Param("limit") int limit);
}
