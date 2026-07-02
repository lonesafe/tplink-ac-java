package com.tplink.ac.mapper;

import com.tplink.ac.domain.AccessPoint;
import com.tplink.ac.domain.ApState;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AccessPointMapper {
    List<AccessPoint> findAll();
    AccessPoint findByMac(@Param("mac") String mac);
    int insert(AccessPoint ap);
    int updateIdentity(AccessPoint ap);
    int updateState(@Param("mac") String mac, @Param("state") ApState state,
                    @Param("lastSeen") LocalDateTime lastSeen, @Param("reason") String reason);
    int updateConfigVersion(@Param("mac") String mac, @Param("version") long version);
    int deleteByMac(@Param("mac") String mac);
}
