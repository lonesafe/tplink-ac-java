package com.tplink.ac.capwap;

import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.CapwapFragmentReassembler;
import com.tplink.ac.capwap.codec.CapwapFragmenter;
import com.tplink.ac.capwap.model.CapwapTlv;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证CAPWAP分片能够乱序、重复到达并正确重组。 */
class CapwapFragmentTest {
    @Test
    void shouldReassembleOutOfOrderFragments() {
        byte[] value = new byte[5000];
        new SecureRandom().nextBytes(value);
        byte[] original = CapwapCodec.encode(0, 1, 7, 9, List.of(new CapwapTlv(37, value)));
        List<byte[]> fragments = new ArrayList<>(new CapwapFragmenter().fragment(original));
        assertThat(fragments).hasSizeGreaterThan(1);
        Collections.reverse(fragments);

        CapwapFragmentReassembler reassembler = new CapwapFragmentReassembler();
        byte[] complete = null;
        for (byte[] fragment : fragments) complete = reassembler.accept("ap", fragment).orElse(complete);
        assertThat(complete).isEqualTo(original);
    }

    @Test
    void smallPacketShouldNotBeFragmented() {
        byte[] packet = CapwapCodec.encode(0, 1, 13, 1, List.of());
        assertThat(new CapwapFragmenter().fragment(packet)).containsExactly(packet);
    }

    @Test
    void duplicateFragmentsShouldStillProduceSingleCompletePacket() {
        byte[] value = new byte[4096];
        new SecureRandom().nextBytes(value);
        byte[] original = CapwapCodec.encode(0, 1, 7, 10, List.of(new CapwapTlv(37, value)));
        List<byte[]> fragments = new ArrayList<>(new CapwapFragmenter().fragment(original));
        assertThat(fragments).hasSizeGreaterThan(2);

        CapwapFragmentReassembler reassembler = new CapwapFragmentReassembler();
        byte[] complete = null;
        reassembler.accept("ap", fragments.get(0));
        reassembler.accept("ap", fragments.get(0));
        for (int i = 1; i < fragments.size(); i++) complete = reassembler.accept("ap", fragments.get(i)).orElse(complete);
        assertThat(complete).isEqualTo(original);
    }
}
