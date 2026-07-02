package com.tplink.ac.mapper;
import com.tplink.ac.domain.ApWlanState;
import org.apache.ibatis.annotations.Param;
import java.util.List;
public interface ApWlanStateMapper {
 List<ApWlanState> findByAp(@Param("mac")String mac);
 int upsert(ApWlanState value);
 int deleteOne(@Param("mac")String mac,@Param("radioId")int radioId,@Param("wlanId")int wlanId);
 int deleteByAp(@Param("mac")String mac);
}
