package com.tplink.ac.domain;
import java.time.LocalDateTime;
public class FirmwareImage {
 private Long id;private String name;private String model;private String version;private String sha256;private byte[] content;private LocalDateTime createdAt;
 public Long getId(){return id;}public void setId(Long v){id=v;}public String getName(){return name;}public void setName(String v){name=v;}
 public String getModel(){return model;}public void setModel(String v){model=v;}public String getVersion(){return version;}public void setVersion(String v){version=v;}
 public String getSha256(){return sha256;}public void setSha256(String v){sha256=v;}public byte[] getContent(){return content;}public void setContent(byte[] v){content=v;}
 public LocalDateTime getCreatedAt(){return createdAt;}public void setCreatedAt(LocalDateTime v){createdAt=v;}
}
