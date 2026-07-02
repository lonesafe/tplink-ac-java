package com.tplink.ac.capwap.netty;

import com.tplink.ac.capwap.codec.CapwapCodec;
import com.tplink.ac.capwap.codec.CapwapFragmentReassembler;
import com.tplink.ac.capwap.model.CapwapMessage;
import com.tplink.ac.capwap.session.ApSession;
import com.tplink.ac.capwap.session.SessionRegistry;
import com.tplink.ac.config.CapwapProperties;
import com.tplink.ac.security.DtlsEngineFactory;
import com.tplink.ac.security.DtlsSession;
import com.tplink.ac.service.ApLifecycleManager;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.InetSocketAddress;

/** Netty UDP入口：区分明文发现报文与DTLS报文。 */
@Component
@ChannelHandler.Sharable
public class CapwapDatagramHandler extends SimpleChannelInboundHandler<DatagramPacket> {
    private static final Logger log = LoggerFactory.getLogger(CapwapDatagramHandler.class);
    private final SessionRegistry sessions;
    private final DtlsEngineFactory dtlsFactory;
    private final ApLifecycleManager lifecycle;
    private final CapwapTransport transport;
    private final CapwapFragmentReassembler fragments;
    private final CapwapProperties properties;

    public CapwapDatagramHandler(SessionRegistry sessions, DtlsEngineFactory dtlsFactory,
                                 ApLifecycleManager lifecycle, CapwapTransport transport,
                                 CapwapFragmentReassembler fragments, CapwapProperties properties) {
        this.sessions = sessions;
        this.dtlsFactory = dtlsFactory;
        this.lifecycle = lifecycle;
        this.transport = transport;
        this.fragments = fragments;
        this.properties = properties;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, DatagramPacket datagram) {
        ByteBuf content = datagram.content();
        byte[] bytes = new byte[content.readableBytes()];
        content.getBytes(content.readerIndex(), bytes);
        if (bytes.length < 4) return;
        refreshPublicAddress(datagram);
        /*
         * Discovery表示AP已经放弃上一条CAPWAP/DTLS连接。
         * 必须先建立全新上下文；随后从报文解析出MAC时，注册表会按MAC关闭旧连接。
         */
        ApSession currentSession = isDiscoveryRequest(bytes)
                ? sessions.beginDiscovery(datagram.sender())
                : claimSession(datagram.sender(), bytes);
        ApSession session = sessions.rebindRemote(currentSession, datagram.sender());
        session.touch();
        try {
            int preambleType = bytes[0] & 0x0f;
            if (preambleType == 0) {
                fragments.accept(session.getKey(), bytes)
                        .ifPresent(packet -> lifecycle.onMessage(session, CapwapCodec.decode(packet)));
                return;
            }
            if (preambleType != 1) {
                log.warn("忽略未知CAPWAP Preamble Type: {}, remote={}", preambleType, datagram.sender());
                return;
            }
            if (session.getDtls() == null) {
                session.setDtls(new DtlsSession(
                        session.getKey(),
                        remoteIdentity(datagram.sender()),
                        properties.isDtlsVerifyRequests(),
                        dtlsFactory.getCrypto(),
                        dtlsFactory.create()));
            }
            lifecycle.onDtlsStarted(session);
            DtlsSession.Result result = session.getDtls().accept(bytes);
            if (result.handshakeComplete()) {
                log.info("DTLS握手已建立: mac={}, remote={}", session.getMac(), session.getRemote());
            }
            for (byte[] response : result.outboundDatagrams()) transport.sendPlain(session.getRemote(), response);
            for (byte[] plain : result.applicationData()) {
                fragments.accept(session.getKey(), plain)
                        .ifPresent(packet -> {
                            CapwapMessage message = CapwapCodec.decode(packet);
                            log.info("DTLS解密CAPWAP: mac={}, remote={}, type={}, seq={}, bytes={}",
                                    session.getMac(), session.getRemote(),
                                    message.messageType(), message.sequence(), packet.length);
                            lifecycle.onMessage(session, message);
                        });
            }
        } catch (Exception e) {
            if (session.getDtls() != null && session.getDtls().getFailure() != null) session.setDtls(null);
            log.warn("CAPWAP报文处理失败, remote={}: {}", datagram.sender(), e.getMessage(), e);
        }
    }

    /**
     * 同一台 AP 重新发起 DTLS 握手时，源端口经常变化。
     * 如果继续复用旧 DTLS 会话，旧 epoch/flight 会干扰新握手，导致 AP 反复 Discovery。
     * 因此，只要检测到“同一 IP 的全新 ClientHello”，就主动抢占旧会话并清空旧 DTLS 状态。
     */
    private ApSession claimSession(InetSocketAddress remote, byte[] bytes) {
        ApSession session = sessions.getOrCreate(remote);
        if (!isFreshClientHello(bytes)) return session;
        if (session.getRemote() != null && !remote.equals(session.getRemote())) {
            log.info("检测到AP重新发起DTLS握手，切换会话: mac={}, oldRemote={}, newRemote={}",
                    session.getMac(), session.getRemote(), remote);
            session.setDtls(null);
            session.getPending().clear();
            session.getConfigQueue().clear();
        }
        return session;
    }

    private void refreshPublicAddress(DatagramPacket datagram) {
        if (!shouldAutoDetectPublicAddress()) return;
        InetAddress localAddress = datagram.recipient().getAddress();
        if (localAddress == null || localAddress.isAnyLocalAddress() || localAddress.isLoopbackAddress()) {
            /*
             * Netty绑定0.0.0.0时，DatagramPacket.recipient有时仍是0.0.0.0，不能把它
             * 写入AC地址元素。临时连接一个UDP socket只触发操作系统路由选择，不会发送
             * 数据；getLocalAddress由此得到通往该AP的真实本地网卡地址。
             */
            try (java.net.DatagramSocket routeProbe = new java.net.DatagramSocket()) {
                routeProbe.connect(datagram.sender());
                localAddress = routeProbe.getLocalAddress();
            } catch (java.net.SocketException e) {
                log.warn("无法自动探测通往AP的本地地址: remote={}", datagram.sender(), e);
                return;
            }
        }
        if (localAddress.isAnyLocalAddress() || localAddress.isLoopbackAddress()) return;
        String detected = localAddress.getHostAddress();
        if (!detected.equals(properties.getPublicAddress())) {
            properties.setPublicAddress(detected);
            log.info("CAPWAP public-address自动更新为 {}", detected);
        }
    }

    private boolean shouldAutoDetectPublicAddress() {
        String configured = properties.getPublicAddress();
        return configured == null
                || configured.isBlank()
                || "0.0.0.0".equals(configured)
                || "127.0.0.1".equals(configured);
    }

    /**
     * HelloVerifyRequest 的 Cookie 只绑定 AP 源 IP。
     * 这样 AP 在 discovery / DTLS 切换期间端口变化时，第二次 ClientHello 仍然可通过校验。
     */
    private byte[] remoteIdentity(InetSocketAddress remote) {
        InetAddress address = remote.getAddress();
        if (address != null) return address.getAddress();
        return remote.getHostString().getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }

    private boolean isFreshClientHello(byte[] bytes) {
        if ((bytes[0] & 0x0f) != 1) return false;
        if (bytes.length < 18) return false;
        int contentType = Byte.toUnsignedInt(bytes[4]);
        int epoch = ((bytes[7] & 0xff) << 8) | (bytes[8] & 0xff);
        int handshakeType = Byte.toUnsignedInt(bytes[17]);
        return contentType == 22 && epoch == 0 && handshakeType == 1;
    }

    private boolean isDiscoveryRequest(byte[] bytes) {
        if ((bytes[0] & 0x0f) != 0) return false;
        try {
            return CapwapCodec.decode(bytes).messageType() == 1;
        } catch (IllegalArgumentException e) {
            // 分片或损坏报文交给正常重组流程，不能在这里误删活动会话。
            return false;
        }
    }
}
