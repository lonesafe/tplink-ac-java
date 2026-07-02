package com.tplink.ac.mapper;

import com.tplink.ac.domain.ClientStation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ClientStationMapper {
    List<ClientStation> findAll(@Param("apMac") String apMac);
    int upsert(ClientStation station);
    int delete(@Param("mac") String mac, @Param("apMac") String apMac);
    int deleteByAp(@Param("apMac") String apMac);
    int deleteExpired(@Param("seconds") int seconds);
}
