package com.tplink.ac.capwap;

import com.tplink.ac.capwap.session.ApSession;
import com.tplink.ac.capwap.session.SessionRegistry;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证AP源端口变化后会话不会丢失。 */
class SessionRegistryTest {
    @Test
    void shouldReuseSessionWhenPortChangesOnSameIp() {
        SessionRegistry registry = new SessionRegistry();
        InetSocketAddress first = new InetSocketAddress("10.0.0.8", 40000);
        ApSession original = registry.getOrCreate(first);
        registry.bindMac(original, "aa:bb:cc:dd:ee:ff");

        InetSocketAddress second = new InetSocketAddress("10.0.0.8", 40001);
        ApSession rebound = registry.getOrCreate(second);

        assertThat(rebound).isSameAs(original);
        assertThat(rebound.getRemote()).isEqualTo(second);
        assertThat(rebound.getKey()).isEqualTo("10.0.0.8:40001");
        assertThat(registry.findByMac("aa:bb:cc:dd:ee:ff")).isSameAs(original);
        assertThat(registry.all()).containsExactly(original);
    }

    @Test
    void discoveryMustReplacePreviousConnectionForSameMac() {
        SessionRegistry registry = new SessionRegistry();
        ApSession old = registry.getOrCreate(new InetSocketAddress("10.0.0.8", 40000));
        registry.bindMac(old, "aa:bb:cc:dd:ee:ff");
        old.getPending().put(7, new ApSession.PendingRequest(7, new byte[]{1}, 0, 1));
        old.getConfigQueue().offer(new byte[]{2});

        ApSession fresh = registry.beginDiscovery(new InetSocketAddress("10.0.0.8", 40001));
        registry.bindMac(fresh, "aa:bb:cc:dd:ee:ff");

        assertThat(fresh).isNotSameAs(old);
        assertThat(registry.findByMac("aa:bb:cc:dd:ee:ff")).isSameAs(fresh);
        assertThat(registry.all()).containsExactly(fresh);
        assertThat(old.getPending()).isEmpty();
        assertThat(old.getConfigQueue()).isEmpty();
    }
}
