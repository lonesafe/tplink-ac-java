package com.tplink.ac.service;
import com.tplink.ac.domain.FirmwareImage;import com.tplink.ac.mapper.FirmwareImageMapper;import org.springframework.stereotype.Service;
import java.security.MessageDigest;import java.util.HexFormat;import java.util.List;
@Service public class FirmwareService {
 private final FirmwareImageMapper mapper;public FirmwareService(FirmwareImageMapper mapper){this.mapper=mapper;}
 public List<FirmwareImage> list(){return mapper.findAll();}public FirmwareImage get(Long id){var v=mapper.findById(id);if(v==null)throw new IllegalArgumentException("固件不存在");return v;}
 public FirmwareImage save(String name,String model,String version,byte[] content){try{var v=new FirmwareImage();v.setName(name);v.setModel(model);v.setVersion(version);v.setContent(content);v.setSha256(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content)));mapper.insert(v);return v;}catch(Exception e){throw new IllegalStateException("保存固件失败",e);}}
 public void delete(Long id){mapper.delete(id);}
}
