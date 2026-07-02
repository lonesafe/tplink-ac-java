package com.tplink.ac.capwap.session;

import com.tplink.ac.domain.ApState;
import com.tplink.ac.security.DtlsSession;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** 内存中的AP会话，数据库保存的是可查询的稳定状态。 */
public class ApSession {
    private volatile String key;
    private volatile String mac;
    private volatile InetSocketAddress remote;
    private volatile ApState state = ApState.DISCOVERED;
    private volatile Instant lastSeen = Instant.now();
    private volatile DtlsSession dtls;
    private volatile java.util.List<ReportedWlan> reportedWlans = java.util.List.of();
    // 原厂AC进入RUN态后的第一条Configuration Update使用序号1。
    // nextSequence()采用“先递增后返回”，因此初始值必须是0。
    private final AtomicInteger sequence = new AtomicInteger(0);
    private final Map<Integer, PendingRequest> pending = new ConcurrentHashMap<>();
    private final Queue<byte[]> configQueue = new ConcurrentLinkedQueue<>();

    public ApSession(String key, InetSocketAddress remote) { this.key = key; this.remote = remote; }
    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getMac() { return mac; }
    public void setMac(String mac) { this.mac = mac; }
    public InetSocketAddress getRemote() { return remote; }
    public void setRemote(InetSocketAddress remote) { this.remote = remote; }
    public ApState getState() { return state; }
    public void setState(ApState state) { this.state = state; }
    public Instant getLastSeen() { return lastSeen; }
    public void touch() { this.lastSeen = Instant.now(); }
    public DtlsSession getDtls() { return dtls; }
    public void setDtls(DtlsSession dtls) { this.dtls = dtls; }
    public java.util.List<ReportedWlan> getReportedWlans() { return reportedWlans; }
    public void setReportedWlans(java.util.List<ReportedWlan> reportedWlans) {
        this.reportedWlans = reportedWlans == null ? java.util.List.of() : java.util.List.copyOf(reportedWlans);
    }
    public int nextSequence() { return sequence.updateAndGet(v -> v == 255 ? 1 : v + 1); }
    public Map<Integer, PendingRequest> getPending() { return pending; }
    public Queue<byte[]> getConfigQueue() { return configQueue; }

    /** 清除一次连接的全部瞬时状态；数据库中的AP身份信息不受影响。 */
    public void closeConnection() {
        DtlsSession currentDtls = dtls;
        dtls = null;
        if (currentDtls != null) currentDtls.close();
        pending.clear();
        configQueue.clear();
        reportedWlans = java.util.List.of();
    }

    public record PendingRequest(int sequence, byte[] plainPacket, int retries, long nextRetryAt) {}
    public record ReportedWlan(int wlanId, String ssid) {}
}
