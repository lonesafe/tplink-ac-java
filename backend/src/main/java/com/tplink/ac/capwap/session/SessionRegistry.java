package com.tplink.ac.capwap.session;

import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** AP会话注册表。 */
@Component
public class SessionRegistry {
    private final Map<String, ApSession> byRemote = new ConcurrentHashMap<>();
    private final Map<String, ApSession> byMac = new ConcurrentHashMap<>();

    public ApSession getOrCreate(InetSocketAddress remote) {
        String key = remote.getAddress().getHostAddress() + ':' + remote.getPort();
        ApSession existing = byRemote.get(key);
        if (existing != null) return existing;
        String host = remote.getAddress().getHostAddress();
        for (ApSession session : byRemote.values()) {
            InetSocketAddress current = session.getRemote();
            if (current != null && current.getAddress() != null
                    && host.equals(current.getAddress().getHostAddress())
                    && session.getMac() != null) {
                return rebindRemote(session, remote);
            }
        }
        return byRemote.computeIfAbsent(key, ignored -> new ApSession(key, remote));
    }
    public ApSession findByMac(String mac) { return byMac.get(mac.toLowerCase()); }
    public synchronized void bindMac(ApSession session, String mac) {
        String normalizedMac = mac.toLowerCase();
        session.setMac(normalizedMac);
        ApSession old = byMac.put(normalizedMac, session);
        if (old != null && old != session) discard(old);
    }

    /**
     * Discovery是新连接的明确边界，因此始终创建全新上下文。
     * Discovery解析出MAC后，bindMac还会按MAC淘汰其他IP/端口上的旧会话。
     */
    public synchronized ApSession beginDiscovery(InetSocketAddress remote) {
        String key = remoteKey(remote);
        ApSession sameRemote = byRemote.remove(key);
        if (sameRemote != null) discard(sameRemote);
        ApSession fresh = new ApSession(key, remote);
        byRemote.put(key, fresh);
        return fresh;
    }
    public ApSession rebindRemote(ApSession session, InetSocketAddress remote) {
        String newKey = remote.getAddress().getHostAddress() + ':' + remote.getPort();
        String oldKey = session.getKey();
        if (newKey.equals(oldKey)) {
            session.setRemote(remote);
            return session;
        }
        byRemote.remove(oldKey, session);
        session.setKey(newKey);
        session.setRemote(remote);
        byRemote.put(newKey, session);
        return session;
    }
    public Collection<ApSession> all() { return byRemote.values(); }
    public synchronized void remove(ApSession session) {
        discard(session);
    }

    private void discard(ApSession session) {
        byRemote.entrySet().removeIf(entry -> entry.getValue() == session);
        if (session.getMac() != null) byMac.remove(session.getMac(), session);
        session.closeConnection();
    }

    private String remoteKey(InetSocketAddress remote) {
        return remote.getAddress().getHostAddress() + ':' + remote.getPort();
    }
}
