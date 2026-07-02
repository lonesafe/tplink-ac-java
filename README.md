# tplink-ac

基于 Spring Boot、MyBatis、Netty、H2、Vue 3 和 Element Plus 实现的 TP-LINK CAPWAP AC。

## 目录

- `backend`：AC 服务端，监听 UDP 5246。
- `frontend`：AP 生命周期管理界面。

## 启动

后端要求 JDK 17：

```bash
cd backend
mvn spring-boot:run
```

前端要求 Node.js 20 或更高版本：

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。开发服务器会把 `/api` 代理到 `http://localhost:8080`。

## CAPWAP状态机

```text
DISCOVERED -> DTLS_HANDSHAKING -> JOINING -> CONFIGURING -> RUN
                         \-> FAILED
RUN -> OFFLINE -> DISCOVERED
```

项目按实际 TL-R5005PE-AC 抓包实现 TP-LINK Vendor-Specific Payload：外层 TLV 类型为 37，厂商号通常为 `0x12345678`，内部使用私有类型和长度字段。

原生 TP-LINK AC 各阶段的实机报文结构见：[docs/tplink-native-ac-capwap-protocol.md](docs/tplink-native-ac-capwap-protocol.md)。该文档依据原生 `uac`、符号表和抓包整理，不是 Java 版本协议说明。

> 当前固件证书为设备出厂证书且已经过期，仅应用于兼容性研究和受控网络。生产环境应替换证书并限制 UDP 5246 的访问范围。
