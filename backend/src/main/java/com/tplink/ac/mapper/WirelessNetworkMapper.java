package com.tplink.ac.mapper;

import com.tplink.ac.domain.WirelessNetwork;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface WirelessNetworkMapper {
    List<WirelessNetwork> findAll();
    WirelessNetwork findById(@Param("id") Long id);
    int insert(WirelessNetwork network);
    int update(WirelessNetwork network);
    int delete(@Param("id") Long id);
}
