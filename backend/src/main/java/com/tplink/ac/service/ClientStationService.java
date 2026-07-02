package com.tplink.ac.service;

import com.tplink.ac.capwap.codec.TplinkVendorCodec;
import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.domain.ClientStation;
import com.tplink.ac.mapper.ClientStationMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/** 从TP-LINK WTP Event私有元素维护客户端在线表。 */
@Service
public class ClientStationService {
    private static final Set<Integer> STATION_EVENTS = Set.of(1, 2, 3, 4, 11, 19, 82, 86, 90);
    private static final Set<Integer> LEAVE_EVENTS = Set.of(3, 11, 90);
    private final ClientStationMapper mapper;

    public ClientStationService(ClientStationMapper mapper) { this.mapper = mapper; }
    public List<ClientStation> findAll(String apMac) { return mapper.findAll(apMac); }

    public void accept(String apMac, CapwapMessage message) {
        if (apMac == null) return;
        message.elements().stream().filter(element -> element.type() == 37).forEach(element -> {
            try {
                var vendor = TplinkVendorCodec.decode(element);
                if (!STATION_EVENTS.contains(vendor.type())) return;
                byte[] value = vendor.value();
                // 已逆向的客户端类私有元素统一以 radioId、wlanId、stationMac 开始。
                if (value.length < 8 || !validMac(value, 2)) return;
                String mac = mac(value, 2);
                if (LEAVE_EVENTS.contains(vendor.type())) {
                    mapper.delete(mac, apMac);
                    return;
                }
                ClientStation station = new ClientStation();
                station.setMac(mac);
                station.setApMac(apMac);
                station.setRadioId(Byte.toUnsignedInt(value[0]));
                station.setWlanId(Byte.toUnsignedInt(value[1]));
                if (value.length > 8) station.setRssi((int) value[8]);
                mapper.upsert(station);
            } catch (IllegalArgumentException ignored) {
                // 未识别的Vendor元素仍由原始事件日志保留。
            }
        });
    }

    @Scheduled(fixedDelay = 60000)
    public void removeExpired() { mapper.deleteExpired(300); }

    private boolean validMac(byte[] value, int offset) {
        boolean allZero = true, allFf = true;
        for (int i = 0; i < 6; i++) {
            allZero &= value[offset + i] == 0;
            allFf &= (value[offset + i] & 0xff) == 0xff;
        }
        return !allZero && !allFf && (value[offset] & 1) == 0;
    }
    private String mac(byte[] value, int offset) {
        return String.format("%02x:%02x:%02x:%02x:%02x:%02x",
                value[offset] & 0xff, value[offset + 1] & 0xff, value[offset + 2] & 0xff,
                value[offset + 3] & 0xff, value[offset + 4] & 0xff, value[offset + 5] & 0xff);
    }
}
