package com.tplink.ac.mapper;
import com.tplink.ac.domain.NativeConfigTemplate;
import org.apache.ibatis.annotations.Param;
import java.util.List;
public interface NativeConfigMapper {
    List<NativeConfigTemplate> findAll();
    List<NativeConfigTemplate> findEnabled();
    int insert(NativeConfigTemplate value); int update(NativeConfigTemplate value); int delete(@Param("id") Long id);
}
