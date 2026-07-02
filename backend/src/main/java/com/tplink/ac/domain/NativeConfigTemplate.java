package com.tplink.ac.domain;

/** 原生TP-LINK配置元素模板；用于承载已逆向但尚未结构化的私有参数。 */
public class NativeConfigTemplate {
    private Long id; private String name; private Integer requestGroup; private Integer elementType;
    private Long vendorId; private Integer vendorElementId; private Integer privateType;
    private String valueHex; private Boolean enabled; private Integer sortOrder;
    public Long getId(){return id;} public void setId(Long v){id=v;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public Integer getRequestGroup(){return requestGroup;} public void setRequestGroup(Integer v){requestGroup=v;}
    public Integer getElementType(){return elementType;} public void setElementType(Integer v){elementType=v;}
    public Long getVendorId(){return vendorId;} public void setVendorId(Long v){vendorId=v;}
    public Integer getVendorElementId(){return vendorElementId;} public void setVendorElementId(Integer v){vendorElementId=v;}
    public Integer getPrivateType(){return privateType;} public void setPrivateType(Integer v){privateType=v;}
    public String getValueHex(){return valueHex;} public void setValueHex(String v){valueHex=v;}
    public Boolean getEnabled(){return enabled;} public void setEnabled(Boolean v){enabled=v;}
    public Integer getSortOrder(){return sortOrder;} public void setSortOrder(Integer v){sortOrder=v;}
}
