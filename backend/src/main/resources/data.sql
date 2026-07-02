INSERT INTO wireless_network (name, ssid, password, vlan_id, radio_mask, enabled, hidden, security_mode, version)
SELECT '默认无线网络', 'lonesafe_5G', 'shuijing', 1, 3, TRUE, FALSE, 'WPA2_PSK', 1
WHERE NOT EXISTS (SELECT 1 FROM wireless_network);

INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'IPTV交换参数',10,37,0,0,80,'000000010000000000010000',TRUE,10
WHERE NOT EXISTS(SELECT 1 FROM native_config_template);
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'AP基础参数',20,37,0,0,5,'0000012c00000006',TRUE,20
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='AP基础参数');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'AP有线VLAN',20,37,0,0,48,'00000000',TRUE,21
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='AP有线VLAN');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'LED模式',20,37,0,0,111,'00000001',TRUE,22
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='LED模式');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'Mesh密码跟随',20,37,0,0,173,'00',TRUE,23
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='Mesh密码跟随');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT 'Telnet关闭',30,37,0,0,159,'000017',TRUE,30
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='Telnet关闭');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT '频谱参数',40,37,0,0,58,'0114040a',TRUE,40
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='频谱参数');
INSERT INTO native_config_template(name,request_group,element_type,vendor_id,vendor_element_id,private_type,value_hex,enabled,sort_order)
SELECT '统计周期',50,37,0,0,85,'010001007800780078',TRUE,50
WHERE NOT EXISTS(SELECT 1 FROM native_config_template WHERE name='统计周期');
