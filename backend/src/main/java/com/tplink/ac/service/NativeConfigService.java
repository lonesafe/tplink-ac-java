package com.tplink.ac.service;
import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.model.CapwapTlv;
import com.tplink.ac.domain.NativeConfigTemplate;
import com.tplink.ac.mapper.NativeConfigMapper;
import org.springframework.stereotype.Service;
import java.util.*;

/** 对私有原始配置进行校验、分组，并转换为CAPWAP元素。 */
@Service
public class NativeConfigService {
    private final NativeConfigMapper mapper;
    public NativeConfigService(NativeConfigMapper mapper){this.mapper=mapper;}
    public List<NativeConfigTemplate> findAll(){return mapper.findAll();}
    public NativeConfigTemplate save(NativeConfigTemplate v){validate(v); if(v.getId()==null)mapper.insert(v);else mapper.update(v);return v;}
    public void delete(Long id){mapper.delete(id);}
    public Map<Integer,List<CapwapTlv>> enabledGroups(){
        Map<Integer,List<CapwapTlv>> groups=new LinkedHashMap<>();
        for(var v:mapper.findEnabled()) groups.computeIfAbsent(v.getRequestGroup(),k->new ArrayList<>()).add(toTlv(v));
        return groups;
    }
    private CapwapTlv toTlv(NativeConfigTemplate v){
        byte[] value=HexFormat.of().parseHex(v.getValueHex().replaceAll("\\s+",""));
        if(v.getElementType()==37){
            if(v.getPrivateType()==null)throw new IllegalArgumentException("私有元素必须指定privateType");
            return TplinkVendorCodec.encode(v.getVendorId()==null?0:v.getVendorId(),v.getVendorElementId()==null?0:v.getVendorElementId(),v.getPrivateType(),value);
        }
        return CapwapCodec.tlv(v.getElementType(),value);
    }
    private void validate(NativeConfigTemplate v){
        if(v.getName()==null||v.getName().isBlank())throw new IllegalArgumentException("模板名称不能为空");
        if(v.getRequestGroup()==null||v.getElementType()==null)throw new IllegalArgumentException("分组和元素类型不能为空");
        try{HexFormat.of().parseHex(v.getValueHex().replaceAll("\\s+",""));}catch(Exception e){throw new IllegalArgumentException("valueHex不是有效偶数字节十六进制");}
    }
}
