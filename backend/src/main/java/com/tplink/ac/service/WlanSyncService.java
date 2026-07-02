package com.tplink.ac.service;
import com.tplink.ac.capwap.codec.CapwapPacketFactory;
import com.tplink.ac.capwap.session.ApSession;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.domain.ApWlanState;
import com.tplink.ac.domain.WirelessNetwork;
import com.tplink.ac.mapper.ApWlanStateMapper;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 以 AC 为准收敛每台 AP 的 WLAN。
 *
 * 注意：
 * 1. 早期实现采用“受管槽位 1..N 先全部 DeleteWlan，再统一重建”的激进策略；
 * 2. 现场验证发现，这台 TP-LINK AP 对不存在的槽位删除会返回 Result Code=3，
 *    即便我们后续已经把该结果按幂等忽略，这种“盲删”仍然不是原生 AC 抓包里确认过的行为；
 * 3. 原生 AC 抓包在 Radio 配置之后，直接进入 WLAN 创建，没有看到批量扫槽位删除。
 *
 * 因此这里改为更保守、也更接近原生 AC 的策略：
 * - 只有当 AP 明确上报了当前已有 WLAN 时，才删除这些“确实存在”的项；
 * - 如果 AP 没有给出可用的 WLAN 列表，就不再进行 1..N 的盲删，而是直接下发目标 SSID。
 */
@Service
public class WlanSyncService {
    private final ApWlanStateMapper mapper;
    private final WirelessNetworkService networks;
    private final CapwapPacketFactory packets;
    private final CapwapProperties properties;
    private final ApCapabilityService capabilities;

    public WlanSyncService(ApWlanStateMapper mapper, WirelessNetworkService networks,
                           CapwapPacketFactory packets, CapwapProperties properties,
                           ApCapabilityService capabilities) {
        this.mapper = mapper;
        this.networks = networks;
        this.packets = packets;
        this.properties = properties;
        this.capabilities = capabilities;
    }

    /** 仅生成残留WLAN清理命令；不存在残留时返回空列表。 */
    public List<byte[]> cleanupPlan(ApSession session) {
        List<byte[]> commands = new ArrayList<>();
        if (session.getReportedWlans().isEmpty()) return commands;
        commands.add(packets.radioAdministrativeState(session.nextSequence(), 1, false));
        commands.add(packets.radioAdministrativeState(session.nextSequence(), 2, false));
        for (var reported : session.getReportedWlans()) {
            for (int radio = 1; radio <= 2; radio++) {
                commands.add(packets.deleteWlan(session.nextSequence(), radio, reported.wlanId()));
                mapper.deleteOne(session.getMac(), radio, reported.wlanId());
            }
        }
        return commands;
    }

    /** 生成目标WLAN创建链：Add WLAN -> private 0x45 -> private 0xC0。 */
    public List<byte[]> creationPlan(ApSession session){
        List<WirelessNetwork> enabled = networks.findAll().stream()
                .filter(n -> Boolean.TRUE.equals(n.getEnabled()))
                .toList();
        List<byte[]> commands = new ArrayList<>();
        int maxSlots = Math.max(1, properties.getManagedWlanSlotsPerRadio());
        var negotiatedRadios = capabilities.findByAp(session.getMac());

        /*
         * 按“全局 WLAN ID”重建目标网络。
         *
         * 现场证据：
         * 1. AP 自报 WLAN 列表时，格式更像是“wlanId1 / wlanId2 …”的全局业务编号，
         *    而不是“radio1-wlan1 / radio2-wlan1”这种按射频拆开的局部编号；
         * 2. 原先的“每个 Radio 自己从 1 开始编号”会让：
         *      - radio1/wlan1 = lonesafe_2.4g
         *      - radio2/wlan1 = lonesafe_5G
         *    两个业务共用同一个 WLAN ID=1，只靠 radioId 区分；
         * 3. 如果这台 AP 内部把 WLAN ID 视为全局服务号，那么这种映射就可能导致
         *    “配置被接受，但业务实例绑定错位”，最终表现为 ACK 成功但不广播。
         *
         * 因此这里改回更保守的全局编号策略：
         * - 第 1 个目标网络使用 wlanId=1；
         * - 第 2 个目标网络使用 wlanId=2；
         * - 若同一网络覆盖多个 Radio，则在所有目标 Radio 上复用同一个 wlanId。
         */
        int nextGlobalWlanId = 1;
        for (var network : enabled) {
            int wlanId = nextGlobalWlanId++;
            if (wlanId > maxSlots) {
                throw new IllegalStateException("启用的无线网络数量超过受管WLAN槽位上限: " + maxSlots);
            }
            /*
             * 原厂抓包不是按radioMask只创建单频VAP，而是把每个启用的无线服务依次
             * 写入Radio 1和Radio 2，并在两张Radio上复用同一个WLAN ID。SSID名称中的
             * “2.4G/5G”只是名称，不参与原厂的射频选择逻辑。
             */
            var targetRadios = negotiatedRadios.isEmpty()
                    ? java.util.List.of(1, 2)
                    : negotiatedRadios.stream()
                    .filter(r -> matchesRadioMask(network.getRadioMask(), r.getFrequency()))
                    .map(com.tplink.ac.domain.ApRadioCapability::getRadioId).toList();
            for (int radioId : targetRadios) {
                int radioLimit = negotiatedRadios.stream()
                        .filter(r -> r.getRadioId() == radioId).map(r -> r.getMaxSsid() == null ? maxSlots : r.getMaxSsid())
                        .findFirst().orElse(maxSlots);
                if (wlanId > radioLimit) throw new IllegalStateException("Radio " + radioId
                        + " 的SSID数量超过协商上限: " + radioLimit);
                commands.add(packets.wlanConfiguration(session.nextSequence(), radioId, wlanId, network));
                commands.add(packets.wlanBandwidthControl(session.nextSequence(), radioId, wlanId));
                commands.add(packets.wlanConfigurationExtension(session.nextSequence(), radioId, wlanId));
                upsertState(session.getMac(), radioId, wlanId, network);
            }
        }

        return commands;
    }

    private boolean matchesRadioMask(Integer radioMask, String frequency) {
        int mask = radioMask == null ? 3 : radioMask;
        if ("2.4G".equalsIgnoreCase(frequency)) return (mask & 1) != 0;
        if (frequency != null && frequency.toUpperCase(java.util.Locale.ROOT).startsWith("5")) return (mask & 2) != 0;
        return true;
    }

    /** 保留给其他调用方的完整WLAN计划；生命周期管理器使用分阶段方法插入原厂前置项。 */
    public List<byte[]> plan(ApSession session) {
        List<byte[]> commands = new ArrayList<>(cleanupPlan(session));
        commands.add(packets.radioAdministrativeState(session.nextSequence(), 1, false));
        commands.add(packets.radioConfiguration(session.nextSequence(), 1));
        commands.add(packets.radioAdministrativeState(session.nextSequence(), 2, false));
        commands.add(packets.radioConfiguration(session.nextSequence(), 2));
        commands.addAll(creationPlan(session));
        return commands;
    }

    private void upsertState(String apMac, int radioId, int wlanId, WirelessNetwork network) {
        ApWlanState state = new ApWlanState();
        state.setApMac(apMac);
        state.setRadioId(radioId);
        state.setWlanId(wlanId);
        state.setNetworkId(network.getId());
        state.setNetworkVersion(network.getVersion());
        mapper.upsert(state);
    }
    public void forget(String mac){mapper.deleteByAp(mac);}

}
