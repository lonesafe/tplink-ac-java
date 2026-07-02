package com.tplink.ac.service;

import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.CapwapPacketFactory;
import com.tplink.ac.capwap.codec.Bytes;
import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.capwap.model.CapwapMessageType;
import com.tplink.ac.capwap.model.CapwapTlv;
import com.tplink.ac.capwap.netty.CapwapTransport;
import com.tplink.ac.capwap.session.ApSession;
import com.tplink.ac.capwap.session.SessionRegistry;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.domain.AccessPoint;
import com.tplink.ac.domain.ApState;
import com.tplink.ac.domain.WirelessNetwork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.security.MessageDigest;

/**
 * AP完整生命周期状态机。
 * <p>
 * 本类只处理业务状态，不直接操作Netty或SSLEngine，因而可以独立测试。
 */
@Service
public class ApLifecycleManager {
    private static final Logger log = LoggerFactory.getLogger(ApLifecycleManager.class);
    private final CapwapPacketFactory packets;
    private final CapwapTransport transport;
    private final SessionRegistry sessions;
    private final AccessPointService accessPoints;
    private final WirelessNetworkService wirelessNetworks;
    private final ApEventService events;
    private final CapwapProperties properties;
    private final NativeConfigService nativeConfigs;
    private final WlanSyncService wlanSync;
    private final FirmwareService firmwareService;
    private final ClientStationService clients;
    private final ApCapabilityService capabilities;
    private final java.util.Map<String, com.tplink.ac.domain.FirmwareImage> upgrades = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public ApLifecycleManager(CapwapPacketFactory packets, CapwapTransport transport, SessionRegistry sessions,
                              AccessPointService accessPoints, WirelessNetworkService wirelessNetworks,
                              ApEventService events, CapwapProperties properties, NativeConfigService nativeConfigs,
                              WlanSyncService wlanSync, FirmwareService firmwareService, ClientStationService clients,
                              ApCapabilityService capabilities) {
        this.packets = packets;
        this.transport = transport;
        this.sessions = sessions;
        this.accessPoints = accessPoints;
        this.wirelessNetworks = wirelessNetworks;
        this.events = events;
        this.properties = properties;
        this.nativeConfigs = nativeConfigs;
        this.wlanSync = wlanSync;
        this.firmwareService = firmwareService;
        this.clients = clients;
        this.capabilities = capabilities;
    }

    public void onMessage(ApSession session, CapwapMessage message) {
        session.touch();
        AccessPoint ap = accessPoints.touchFromPacket(session.getMac(), message, session.getRemote(), session.getState());
        if (ap != null && session.getMac() == null) sessions.bindMac(session, ap.getMac());
        String mac = session.getMac();
        capabilities.observe(mac, message);
        log.debug("收到CAPWAP: mac={}, type={}, seq={}", mac, message.messageType(), message.sequence());

        switch (message.messageType()) {
            case CapwapMessageType.DISCOVERY_REQUEST -> {
                session.setState(ApState.DISCOVERED);
                transport.sendPlain(session.getRemote(), packets.discoveryResponse(message,
                        (int) sessions.all().stream().filter(s -> s.getState() == ApState.RUN).count()));
                events.record(mac, "DISCOVERY", "响应AP发现请求");
            }
            case CapwapMessageType.JOIN_REQUEST -> {
                session.setState(ApState.JOINING);
                accessPoints.state(mac, ApState.JOINING, "收到Join Request");
                byte[] sessionId = new byte[16];
                random.nextBytes(sessionId);
                send(session, packets.joinResponse(message, sessionId), false);
            }
            case CapwapMessageType.CONFIG_STATUS_REQUEST -> {
                session.setState(ApState.CONFIGURING);
                accessPoints.state(mac, ApState.CONFIGURING, "开始同步AC配置");
                recordReportedWlanList(session, message);
                send(session, packets.configurationStatusResponse(message,
                        properties.getDeviceUsername(), properties.getDevicePassword()), false);
            }
            case CapwapMessageType.CHANGE_STATE_REQUEST -> {
                send(session, packets.simpleResponse(message, CapwapMessageType.CHANGE_STATE_RESPONSE), false);
                session.setState(ApState.RUN);
                accessPoints.state(mac, ApState.RUN, "AP进入RUN状态");
                pushFullConfiguration(session);
            }
            case CapwapMessageType.ECHO_REQUEST ->
                    send(session, packets.simpleResponse(message, CapwapMessageType.ECHO_RESPONSE), false);
            case CapwapMessageType.WTP_EVENT_REQUEST -> {
                /*
                 * WTP Event只能在已建立DTLS并进入业务通道后收到。
                 * 因此它是“AP已经接受AC且当前在线”的强证据。配置同步是否成功是
                 * 另一维状态，不能让之前某条配置失败把在线AP长期保留在FAILED。
                 */
                if (session.getState() != ApState.RUN) {
                    session.setState(ApState.RUN);
                    accessPoints.state(mac, ApState.RUN, "收到WTP Event，确认AP在线");
                    events.record(mac, "ONLINE_CONFIRMED", "收到WTP Event，DTLS业务通道工作正常");
                }
                clients.accept(session.getMac(), message);
                recordWtpEvent(session, message);
                send(session, packets.simpleResponse(message, CapwapMessageType.WTP_EVENT_RESPONSE), false);
            }
            case CapwapMessageType.CONFIG_UPDATE_RESPONSE, CapwapMessageType.WLAN_CONFIG_RESPONSE,
                 CapwapMessageType.IMAGE_DATA_RESPONSE -> {
                int resultCode = resultCode(message);
                ApSession.PendingRequest pendingRequest = session.getPending().remove(message.sequence());
                boolean ignorableDeleteMiss = isIgnorableDeleteMiss(resultCode,
                        pendingRequest == null ? null : pendingRequest.plainPacket());
                if (resultCode == 0 || ignorableDeleteMiss) {
                    events.record(mac, "CONFIG_ACK", "配置序号" + message.sequence() + "执行成功");
                    if (ignorableDeleteMiss) {
                        events.record(mac, "CONFIG_IGNORED",
                                "配置序号" + message.sequence() + "删除不存在的WLAN，AP返回Result Code="
                                        + resultCode + "，按幂等清理继续执行");
                    }
                } else {
                    events.record(mac, "CONFIG_REJECTED", "配置序号" + message.sequence()
                            + "被AP拒绝，Result Code=" + resultCode + "；跳过该条并继续后续配置");
                    // 单条配置失败不影响DTLS在线状态，也不能阻断后续独立配置项。
                }
                dispatchNext(session);
            }
            case CapwapMessageType.IMAGE_DATA_REQUEST -> beginImageTransfer(session, message);
            case CapwapMessageType.RESET_RESPONSE -> {
                session.setState(ApState.OFFLINE);
                accessPoints.state(mac, ApState.OFFLINE, "AP确认重启");
            }
            default -> log.debug("暂不需要响应的CAPWAP类型: {}", message.messageType());
        }
    }

    public void onDtlsStarted(ApSession session) {
        // 只允许发现/离线会话进入握手，RUN态的普通DTLS业务包不能回退状态。
        if (session.getState() == ApState.DISCOVERED || session.getState() == ApState.OFFLINE) {
            session.setState(ApState.DTLS_HANDSHAKING);
            accessPoints.state(session.getMac(), ApState.DTLS_HANDSHAKING, "开始DTLS握手");
        }
    }

    public void pushFullConfiguration(ApSession session) {
        if (session == null || session.getState() != ApState.RUN) return;
        if (!session.getPending().isEmpty() || !session.getConfigQueue().isEmpty()) {
            events.record(session.getMac(), "CONFIG_BUSY", "已有配置任务正在执行，忽略重复的全量同步请求");
            return;
        }
        /*
         * 全量同步必须遵守两个约束：
         *
         * 1. 先离线生成“完整的待下发计划”，确认不会在中途抛异常；
         * 2. 再一次性把计划写入发送队列，由串行 ACK 机制逐条发出。
         *
         * 这样可以避免旧实现那种“前半段配置已经发出，后半段在规划 WLAN 时异常中断”的半配置状态。
         * 对真实 AP 来说，半配置状态最危险：它会保留一部分老配置、一部分新配置，排障非常困难。
         */
        List<byte[]> trackedCommands;
        try {
            trackedCommands = buildFullConfigurationPlan(session);
        } catch (Exception e) {
            session.getConfigQueue().clear();
            session.getPending().clear();
            wlanSync.forget(session.getMac());
            events.record(session.getMac(), "CONFIG_PLAN_FAILED",
                    "全量配置在入队前失败: " + e.getClass().getSimpleName() + " - " + e.getMessage());
            throw e;
        }

        for (byte[] trackedCommand : trackedCommands) {
            session.getConfigQueue().offer(trackedCommand);
        }
        dispatchNext(session);
        events.record(session.getMac(), "CONFIG_PUSH", "已生成并开始下发完整配置，共" + trackedCommands.size() + "条需ACK命令");

    }

    /**
     * 生成一次完整的、可回放的全量配置计划。
     * <p>
     * 顺序固定为：
     * <ol>
     *     <li>AP 登录账户</li>
     *     <li>原生私有配置组（射频、VLAN、LED、统计等）</li>
     *     <li>WLAN 收敛计划（先删残留，再加目标 SSID）</li>
     * </ol>
     * 该方法只负责“生成命令”，不直接发送网络报文。
     * 这样做的目的是把“规划错误”和“传输错误”严格分开：
     * <ul>
     *     <li>若这里失败，说明本地组包/规划逻辑有问题，AP 尚未收到半截配置；</li>
     *     <li>若发送阶段失败，说明计划本身完整，只是 AP 拒绝或链路异常。</li>
     * </ul>
     */
    private List<byte[]> buildFullConfigurationPlan(ApSession session) {
        List<byte[]> commands = new ArrayList<>();
        commands.add(packets.nativeControllerIdentity(session.nextSequence()));
        commands.addAll(packets.nativePreRadioConfiguration(session::nextSequence));

        /*
         * 不在这里插入DeleteWlan。
         * 实机抓包证明AP上报的WLAN条目并不等于“当前确实存在的VAP”：对这些条目执行
         * DeleteWlan时AP返回Result Code=3。更重要的是，删除请求会打断原厂严格的
         * Radio1 disable/full -> Radio2 disable/full状态链，导致两条full请求均被静默丢弃。
         * 原厂采用同WLAN ID覆盖写入来收敛配置，因此这里逐条复刻原厂顺序。
         */
        var radios = capabilities.findByAp(session.getMac());
        if (radios.isEmpty()) {
            commands.add(packets.radioAdministrativeState(session.nextSequence(), 1, false));
            commands.addAll(packets.radioConfigurationSteps(session::nextSequence, 1));
            commands.add(packets.radioAdministrativeState(session.nextSequence(), 2, false));
            commands.addAll(packets.radioConfigurationSteps(session::nextSequence, 2));
        } else {
            for (var radio : radios) {
                commands.add(packets.radioAdministrativeState(session.nextSequence(), radio.getRadioId(), false));
                commands.addAll(packets.radioConfigurationSteps(session::nextSequence, radio));
            }
        }

        commands.addAll(packets.nativePreWlanConfiguration(session::nextSequence));
        commands.addAll(wlanSync.creationPlan(session));
        commands.addAll(packets.nativePostWlanConfiguration(session::nextSequence));
        return commands;
    }

    public void pushAll() {
        sessions.all().forEach(this::pushFullConfiguration);
    }

    public ApSession findSession(String mac) {
        return requireRunning(mac);
    }

    public void reboot(String mac) {
        ApSession session = requireRunning(mac);
        var upgrade = upgrades.get(mac);
        sendTracked(session, packets.resetRequest(session.nextSequence(),
                upgrade == null ? "current" : upgrade.getVersion()));
        events.record(mac, "RESET", "管理员请求重启AP");
    }

    public void upgrade(String mac, Long firmwareId) {
        ApSession session = requireRunning(mac);
        var image = firmwareService.get(firmwareId);
        var ap = accessPoints.findByMac(mac);
        if (image.getModel() != null && !image.getModel().isBlank() && ap != null
                && ap.getModel() != null && !ap.getModel().contains(image.getModel()))
            throw new IllegalArgumentException("固件型号与AP不匹配");
        upgrades.put(mac, image);
        sendTracked(session, packets.requestFirmwareUpgrade(session.nextSequence(), image.getVersion()));
        events.record(mac, "UPGRADE_REQUEST", "请求升级到" + image.getVersion());
    }

    private void beginImageTransfer(ApSession session, CapwapMessage request) {
        var image = upgrades.get(session.getMac());
        if (image == null) {
            events.record(session.getMac(), "UPGRADE_REJECTED", "AP请求固件，但没有待执行升级任务");
            return;
        }
        try {
            byte[] md5 = MessageDigest.getInstance("MD5").digest(image.getContent());
            send(session, packets.imageDataResponse(request.sequence(), image.getContent().length, md5), false);
            for (int offset = 0; offset < image.getContent().length; offset += 1024) {
                int length = Math.min(1024, image.getContent().length - offset);
                byte[] block = Arrays.copyOfRange(image.getContent(), offset, offset + length);
                sendTracked(session, packets.imageDataBlock(session.nextSequence(), block,
                        offset + length == image.getContent().length));
            }
            events.record(session.getMac(), "UPGRADE_TRANSFER", "固件已进入传输队列，共" + image.getContent().length + "字节");
        } catch (Exception e) {
            throw new IllegalStateException("生成固件传输数据失败", e);
        }
    }

    private ApSession requireRunning(String mac) {
        ApSession session = sessions.findByMac(mac);
        if (session == null || session.getState() != ApState.RUN) throw new IllegalStateException("AP当前不在线");
        return session;
    }

    private void sendTracked(ApSession session, byte[] packet) {
        session.getConfigQueue().offer(packet);
        dispatchNext(session);
    }

    /**
     * TP-LINK AP按请求/响应串行处理配置，收到上一条ACK后再发送下一条。
     */
    private synchronized void dispatchNext(ApSession session) {
        if (!session.getPending().isEmpty()) return;
        byte[] packet = session.getConfigQueue().poll();
        if (packet == null) return;
        CapwapMessage message = CapwapCodec.decode(packet);
        String detail = describePacket(message);
        log.info("下发配置详情: mac={}, seq={}, detail={}",
                session.getMac(), message.sequence(), detail);
        events.record(session.getMac(), "CONFIG_SEND", "序号" + message.sequence() + " -> " + detail);
        long next = System.currentTimeMillis() + properties.getRetransmitIntervalMillis();
        session.getPending().put(message.sequence(), new ApSession.PendingRequest(message.sequence(), packet, 0, next));
        send(session, packet, true);
    }

    /**
     * 这台 TP-LINK AP 对“删除一个当前并不存在的 WLAN 槽位”不会像很多设备那样返回成功，
     * 而是直接给 Result Code=3。
     * 但从业务语义看，这类删除是幂等清理：目标槽位本来就不存在时，最终状态已经满足“已删除”。
     * 因此这里把“DeleteWlan + Result Code=3”视为可忽略结果，继续后续建网流程。
     */
    private boolean isIgnorableDeleteMiss(int resultCode, byte[] pendingCommand) {
        if (resultCode != 3 || pendingCommand == null) {
            return false;
        }
        try {
            CapwapMessage pending = CapwapCodec.decode(pendingCommand);
            if (pending.messageType() != CapwapMessageType.WLAN_CONFIG_REQUEST) {
                return false;
            }
            return pending.elements().stream().anyMatch(element -> element.type() == 1027);
        } catch (Exception e) {
            log.debug("判断DeleteWlan拒绝是否可忽略时解包失败", e);
            return false;
        }
    }

    private void send(ApSession session, byte[] packet, boolean logged) {
        if (session.getDtls() == null) transport.sendPlain(session.getRemote(), packet);
        else transport.sendEncrypted(session, packet);
        if (logged) log.debug("下发配置: mac={}, bytes={}", session.getMac(), packet.length);
    }

    private String describePacket(CapwapMessage message) {
        if (message.messageType() == CapwapMessageType.CONFIG_UPDATE_REQUEST) {
            return "CONFIG_UPDATE " + describeElements(message);
        }
        if (message.messageType() == CapwapMessageType.WLAN_CONFIG_REQUEST) {
            return "WLAN_CONFIG " + describeElements(message);
        }
        if (message.messageType() == CapwapMessageType.RESET_REQUEST) {
            return "RESET_REQUEST " + describeElements(message);
        }
        if (message.messageType() == CapwapMessageType.IMAGE_DATA_REQUEST) {
            return "IMAGE_DATA " + describeElements(message);
        }
        return "type=" + message.messageType() + ", " + describeElements(message);
    }

    private String describeElements(CapwapMessage message) {
        java.util.List<String> parts = new java.util.ArrayList<>();
        for (CapwapTlv element : message.elements()) {
            parts.add(describeElement(element));
        }
        return String.join("; ", parts);
    }

    private String describeElement(CapwapTlv element) {
        if (element.type() == 1027 && element.value().length >= 2) {
            int radioId = Byte.toUnsignedInt(element.value()[0]);
            int wlanId = Byte.toUnsignedInt(element.value()[1]);
            return "DeleteWlan{radioId=" + radioId + ", wlanId=" + wlanId + "}";
        }
        if (element.type() == 1024 && element.value().length >= 19) {
            int radioId = Byte.toUnsignedInt(element.value()[0]);
            int wlanId = Byte.toUnsignedInt(element.value()[1]);
            int capability = java.nio.ByteBuffer.wrap(element.value(), 2, 2).getShort() & 0xffff;
            int hidden = Byte.toUnsignedInt(element.value()[18]);
            String ssid = new String(element.value(), 19, element.value().length - 19, StandardCharsets.UTF_8);
            return "AddWlan{radioId=" + radioId + ", wlanId=" + wlanId
                    + ", capability=0x" + Integer.toHexString(capability)
                    + ", hidden=" + hidden + ", ssid=" + ssid + "}";
        }
        if (element.type() == 37) {
            try {
                var vendor = TplinkVendorCodec.decode(element);
                if (vendor.type() == 0x63 && vendor.value().length >= 17) {
                    java.nio.ByteBuffer in = java.nio.ByteBuffer.wrap(vendor.value());
                    int radioId = Byte.toUnsignedInt(in.get());
                    int wlanId = Byte.toUnsignedInt(in.get());
                    long vlanId = Integer.toUnsignedLong(in.getInt());
                    int auth = Byte.toUnsignedInt(in.get());
                    int keyMgmt = Short.toUnsignedInt(in.getShort());
                    int cipher = Byte.toUnsignedInt(in.get());
                    long cipherMask = Integer.toUnsignedLong(in.getInt());
                    int flags = Short.toUnsignedInt(in.getShort());
                    int passwordLength = Byte.toUnsignedInt(in.get());
                    int safeLength = Math.min(passwordLength, in.remaining());
                    byte[] passwordBytes = new byte[safeLength];
                    in.get(passwordBytes);
                    String password = new String(passwordBytes, StandardCharsets.UTF_8);
                    return "Security{radioId=" + radioId + ", wlanId=" + wlanId
                            + ", vlanId=" + vlanId + ", auth=" + auth
                            + ", keyMgmt=" + keyMgmt + ", cipher=" + cipher
                            + ", cipherMask=0x" + Long.toHexString(cipherMask)
                            + ", flags=0x" + Integer.toHexString(flags)
                            + ", password=" + password + "}";
                }
                if (vendor.type() == 0x54 && vendor.value().length >= 15) {
                    java.nio.ByteBuffer in = java.nio.ByteBuffer.wrap(vendor.value());
                    long vlanId = Integer.toUnsignedLong(in.getInt());
                    long maxUsers = Integer.toUnsignedLong(in.getInt());
                    int networkType = Byte.toUnsignedInt(in.get());
                    int isolation = Byte.toUnsignedInt(in.get());
                    int serviceIdLength = Byte.toUnsignedInt(in.get());
                    int safeServiceIdLength = Math.min(serviceIdLength, in.remaining());
                    byte[] serviceIdBytes = new byte[safeServiceIdLength];
                    in.get(serviceIdBytes);
                    String serviceId = new String(serviceIdBytes, StandardCharsets.UTF_8);
                    int enable = in.hasRemaining() ? Byte.toUnsignedInt(in.get()) : -1;
                    int securityOption = in.hasRemaining() ? Byte.toUnsignedInt(in.get()) : -1;
                    int pskAuth = in.hasRemaining() ? Byte.toUnsignedInt(in.get()) : -1;
                    int pskCipher = in.hasRemaining() ? Byte.toUnsignedInt(in.get()) : -1;
                    long rekeyPeriod = in.remaining() >= 4 ? Integer.toUnsignedLong(in.getInt()) : -1;
                    int passwordLength = in.hasRemaining() ? Byte.toUnsignedInt(in.get()) : 0;
                    int safePasswordLength = Math.min(passwordLength, in.remaining());
                    byte[] passwordBytes = new byte[safePasswordLength];
                    in.get(passwordBytes);
                    String password = new String(passwordBytes, StandardCharsets.UTF_8);
                    return "WsrvEnable{vlanId=" + vlanId + ", maxUsers=" + maxUsers
                            + ", networkType=" + networkType + ", isolation=" + isolation
                            + ", serviceId=" + serviceId + ", enable=" + enable
                            + ", securityOption=" + securityOption + ", pskAuth=" + pskAuth
                            + ", pskCipher=" + pskCipher + ", rekeyPeriod=" + rekeyPeriod
                            + ", password=" + password + "}";
                }
                if (vendor.type() == 0x3d) {
                    return "AccountUpdate{len=" + vendor.value().length + "}";
                }
                if (vendor.type() == 0x83) {
                    return "TimeSyncRaw{len=" + vendor.value().length + "}";
                }
                return "Vendor{type=0x" + Integer.toHexString(vendor.type())
                        + ", len=" + vendor.value().length + "}";
            } catch (Exception e) {
                return "Vendor{decodeError=" + e.getClass().getSimpleName() + "}";
            }
        }
        return "Tlv{type=" + element.type() + ", len=" + element.value().length + "}";
    }

    @Scheduled(fixedDelay = 1000)
    public void maintainSessions() {
        long now = System.currentTimeMillis();
        for (ApSession session : sessions.all()) {
            if (session.getState() == ApState.DTLS_HANDSHAKING && session.getDtls() != null) {
                for (byte[] datagram : session.getDtls().retransmitHandshake(
                        properties.getRetransmitIntervalMillis(), properties.getRetransmitCount())) {
                    transport.sendPlain(session.getRemote(), datagram);
                }
                if (session.getDtls().getHandshakeRetransmissions() >= properties.getRetransmitCount()
                        && !session.getDtls().isHandshakeComplete()) {
                    accessPoints.state(session.getMac(), ApState.FAILED, "DTLS握手重传超限");
                    sessions.remove(session);
                    continue;
                }
            }
            if (Duration.between(session.getLastSeen(), Instant.now()).toSeconds() > properties.getEchoTimeoutSeconds()) {
                if (session.getState() != ApState.OFFLINE) {
                    session.setState(ApState.OFFLINE);
                    accessPoints.state(session.getMac(), ApState.OFFLINE, "心跳超时");
                }
                continue;
            }
            session.getPending().replaceAll((sequence, pending) -> {
                if (pending.nextRetryAt() > now) return pending;
                if (pending.retries() >= properties.getRetransmitCount()) {
                    events.record(session.getMac(), "CONFIG_TIMEOUT",
                            "配置序号" + sequence + "重传超限；AP连接保持在线，跳过该条并继续后续配置");
                    return pending;
                }
                send(session, Arrays.copyOf(pending.plainPacket(), pending.plainPacket().length), true);
                return new ApSession.PendingRequest(sequence, pending.plainPacket(), pending.retries() + 1,
                        now + properties.getRetransmitIntervalMillis());
            });
            session.getPending().entrySet().removeIf(e -> e.getValue().retries() >= properties.getRetransmitCount()
                    && e.getValue().nextRetryAt() <= now);
            // 超时请求移除后继续处理后续配置，避免一个不回ACK的可选项阻断WLAN创建。
            dispatchNext(session);
        }
    }

    /**
     * CAPWAP Result Code是type 33、4字节无符号整数；缺失按协议错误处理。
     */
    private int resultCode(CapwapMessage message) {
        return message.elements().stream()
                .filter(element -> element.type() == 33 && element.value().length == 4)
                .findFirst()
                .map(element -> java.nio.ByteBuffer.wrap(element.value()).getInt())
                .orElse(-1);
    }

    /**
     * 原生协议文档显示 AP 会在 Configuration Status Request 中通过私有 0x1E 上报当前 WLAN List。
     * 先把原始值和可稳定识别出的名称记下来，后续再据此做精确删除未知 WLAN。
     */
    private void recordReportedWlanList(ApSession session, CapwapMessage message) {
        for (CapwapTlv element : message.elements()) {
            if (element.type() != 37) continue;
            try {
                var vendor = TplinkVendorCodec.decode(element);
                if (vendor.type() != 0x1E) continue;
                String hex = Bytes.hex(vendor.value());
                events.record(session.getMac(), "WLAN_LIST_RAW", hex);
                var reported = parseReportedWlans(vendor.value());
                session.setReportedWlans(reported);
                String parsed = formatReportedWlans(reported);
                if (!parsed.isBlank()) {
                    events.record(session.getMac(), "WLAN_LIST_PARSED", parsed);
                }
            } catch (Exception ignored) {
                // 未知私有元素不影响主流程。
            }
        }
    }

    /**
     * 保守解析：提取 0x1E 私有值中的可打印 WLAN 名称，并按出现顺序编号输出。
     * 当前先用于确认 AP 实际自报了哪些 SSID，避免继续按槽位盲删。
     */
    /**
     * 结合当前样本与原生协议文档，0x1E 的值可稳定解析为：
     * 4字节保留 + 4字节条目数 + N个 33字节条目
     * 每个条目: 1字节 WLAN ID + 32字节零结尾 SSID。
     */
    private java.util.List<ApSession.ReportedWlan> parseReportedWlans(byte[] value) {
        if (value.length < 8) return java.util.List.of();
        java.nio.ByteBuffer in = java.nio.ByteBuffer.wrap(value);
        in.getInt(); // 保留/版本
        int count = in.getInt();
        java.util.List<ApSession.ReportedWlan> result = new java.util.ArrayList<>();
        for (int i = 0; i < count && in.remaining() >= 33; i++) {
            int wlanId = Byte.toUnsignedInt(in.get());
            byte[] nameBytes = new byte[32];
            in.get(nameBytes);
            int end = 0;
            while (end < nameBytes.length && nameBytes[end] != 0) end++;
            String ssid = new String(nameBytes, 0, end, StandardCharsets.UTF_8).trim();
            if (!looksLikeSsid(ssid)) continue;
            result.add(new ApSession.ReportedWlan(wlanId, ssid));
        }
        return result;
    }

    private String formatReportedWlans(java.util.List<ApSession.ReportedWlan> wlans) {
        if (wlans.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < wlans.size(); i++) {
            if (i > 0) out.append(" | ");
            var wlan = wlans.get(i);
            out.append("wlanId").append(wlan.wlanId())
                    .append('=').append(wlan.ssid());
        }
        return out.toString();
    }

    private boolean looksLikeSsid(String text) {
        if (text.isBlank() || text.length() > 32) return false;
        boolean hasLetterOrDigit = text.chars().anyMatch(Character::isLetterOrDigit);
        return hasLetterOrDigit && !text.startsWith("{") && !text.startsWith("TL-R5005PE-AC");
    }

    private void recordWtpEvent(ApSession session, CapwapMessage message) {
        String detail = message.elements().stream().map(element -> {
            String name = "standard";
            if (element.type() == 37) {
                try {
                    name = "private-0x" + Integer.toHexString(
                            com.tplink.ac.capwap.codec.TplinkVendorCodec.decode(element).type());
                } catch (Exception ignored) {
                    name = "vendor-unknown";
                }
            }
            String hex = com.tplink.ac.capwap.codec.Bytes.hex(element.value());
            if (hex.length() > 512) hex = hex.substring(0, 512) + "...";
            return "type=" + element.type() + ",name=" + name + ",value=" + hex;
        }).collect(java.util.stream.Collectors.joining(";"));
        events.record(session.getMac(), "WTP_EVENT", detail);
    }
}
