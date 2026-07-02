package com.tplink.ac.mapper;
import com.tplink.ac.domain.FirmwareImage;import org.apache.ibatis.annotations.Param;import java.util.List;
public interface FirmwareImageMapper {List<FirmwareImage> findAll();FirmwareImage findById(@Param("id")Long id);int insert(FirmwareImage v);int delete(@Param("id")Long id);}
