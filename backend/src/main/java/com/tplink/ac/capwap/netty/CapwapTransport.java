package com.tplink.ac.capwap.netty;

import com.tplink.ac.capwap.session.ApSession;
import com.tplink.ac.capwap.codec.CapwapFragmenter;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.socket.DatagramPacket;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;

/** 对业务层屏蔽Netty Channel和DTLS分片细节。 */
@Component
public class CapwapTransport {
    private volatile Channel channel;
    private final CapwapFragmenter fragmenter;

    public CapwapTransport(CapwapFragmenter fragmenter) { this.fragmenter = fragmenter; }

    public void bind(Channel channel) { this.channel = channel; }

    public void sendPlain(InetSocketAddress remote, byte[] packet) {
        Channel current = requireChannel();
        current.writeAndFlush(new DatagramPacket(Unpooled.wrappedBuffer(packet), remote));
    }

    public void sendEncrypted(ApSession session, byte[] plainPacket) {
        if (session.getDtls() == null) throw new IllegalStateException("AP尚未建立DTLS会话");
        for (byte[] fragment : fragmenter.fragment(plainPacket)) {
            for (byte[] datagram : session.getDtls().encrypt(fragment)) {
                sendPlain(session.getRemote(), datagram);
            }
        }
    }

    private Channel requireChannel() {
        Channel value = channel;
        if (value == null || !value.isActive()) throw new IllegalStateException("CAPWAP UDP服务尚未启动");
        return value;
    }
}
