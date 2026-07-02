package com.tplink.ac.mapper;

import com.tplink.ac.domain.ApRadioCapability;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface ApRadioCapabilityMapper {
    List<ApRadioCapability> findByApMac(@Param("apMac") String apMac);
    List<ApRadioCapability> findByModel(@Param("model") String model);
    List<ApRadioCapability> findAll();
    int upsert(ApRadioCapability capability);
    int deleteByApMac(@Param("apMac") String apMac);
}
