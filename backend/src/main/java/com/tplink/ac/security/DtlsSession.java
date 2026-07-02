package com.tplink.ac.security;

import org.bouncycastle.tls.DTLSRequest;
import org.bouncycastle.tls.DTLSServerProtocol;
import org.bouncycastle.tls.DTLSTransport;
import org.bouncycastle.tls.DatagramTransport;
import org.bouncycastle.tls.DTLSVerifier;
import org.bouncycastle.tls.TlsServer;
import org.bouncycastle.tls.crypto.TlsCrypto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 单个AP的DTLS会话。
 *
 * Bouncy Castle的DTLS协议是阻塞模型，本类使用一个守护线程和两个队列把它桥接到Netty UDP。
 * Cookie、握手Flight重传、乱序和重复DTLS记录由Bouncy Castle内部处理。
 */
public class DtlsSession {
    private static final Logger log = LoggerFactory.getLogger(DtlsSession.class);
    private static final byte[] CAPWAP_DTLS_PREFIX = {1, 0, 0, 0};
    private static final int CONTENT_TYPE_HANDSHAKE = 22;
    private static final int CONTENT_TYPE_ALERT = 21;
    private static final int CONTENT_TYPE_CHANGE_CIPHER_SPEC = 20;
    private static final int HANDSHAKE_TYPE_CLIENT_KEY_EXCHANGE = 16;
    private final QueueDatagramTransport datagrams = new QueueDatagramTransport();
    private final BlockingQueue<byte[]> applicationData = new LinkedBlockingQueue<>();
    private final String sessionKey;
    private final byte[] remoteIdentity;
    private final boolean verifyRequests;
    private final DTLSVerifier verifier;
    private final TlsServer server;
    private volatile DTLSTransport transport;
    private volatile boolean handshakeComplete;
    private volatile boolean workerStarted;
    private volatile Throwable failure;

    public DtlsSession(String sessionKey, byte[] remoteIdentity, boolean verifyRequests,
                       TlsCrypto crypto, TlsServer server) {
        this.sessionKey = sessionKey;
        this.remoteIdentity = Arrays.copyOf(
                remoteIdentity != null ? remoteIdentity : sessionKey.getBytes(StandardCharsets.US_ASCII),
                remoteIdentity != null ? remoteIdentity.length : sessionKey.getBytes(StandardCharsets.US_ASCII).length);
        this.verifyRequests = verifyRequests;
        this.verifier = new DTLSVerifier(crypto);
        this.server = server;
    }

    public synchronized Result accept(byte[] udpPayload) {
        if (udpPayload.length <= 4) return new Result(List.of(), List.of(), handshakeComplete);
        if (failure != null) throw new IllegalStateException("DTLS处理失败", failure);
        byte[] dtlsRecord = Arrays.copyOfRange(udpPayload, 4, udpPayload.length);
        if (log.isDebugEnabled()) log.debug("DTLS入站: session={}, {}", sessionKey, describeRecord(dtlsRecord));

        if (!workerStarted && verifyRequests) {
            DTLSRequest request = verifier.verifyRequest(
                    remoteIdentity, dtlsRecord, 0, dtlsRecord.length, datagrams);
            List<byte[]> outbound = datagrams.drainOutboundBatch(80, 30, 180);
            if (request == null) {
                if (log.isDebugEnabled()) {
                    for (byte[] record : outbound) log.debug("DTLS出站: session={}, {}", sessionKey, describeRecord(record));
                }
                return new Result(addPrefixes(outbound), List.of(), false);
            }
            startWorker(request);
        } else {
            startWorker(null);
            datagrams.offerInbound(dtlsRecord);
        }

        // 握手响应通常立即产生，短暂等待可避免必须收到下一包才发送上一Flight。
        DrainPlan drainPlan = planForInbound(dtlsRecord);
        List<byte[]> outbound = datagrams.drainOutboundBatch(
                drainPlan.firstWaitMillis(), drainPlan.quietWaitMillis(), drainPlan.maxTotalWaitMillis());
        List<byte[]> plain = new ArrayList<>();
        applicationData.drainTo(plain);
        if (log.isDebugEnabled()) {
            for (byte[] record : outbound) log.debug("DTLS出站: session={}, {}", sessionKey, describeRecord(record));
            for (byte[] packet : plain) log.debug("DTLS解密CAPWAP: session={}, bytes={}", sessionKey, packet.length);
        }
        if (failure != null) throw new IllegalStateException("DTLS处理失败", failure);
        return new Result(addPrefixes(outbound), plain, handshakeComplete);
    }

    public synchronized List<byte[]> encrypt(byte[] plainText) {
        if (failure != null) throw new IllegalStateException("DTLS会话已失败", failure);
        if (!handshakeComplete || transport == null) throw new IllegalStateException("DTLS握手尚未完成");
        try {
            transport.send(plainText, 0, plainText.length);
            List<byte[]> outbound = datagrams.drainOutboundBatch(50, 20, 120);
            if (log.isDebugEnabled()) {
                log.debug("DTLS封装CAPWAP: session={}, bytes={}", sessionKey, plainText.length);
                for (byte[] record : outbound) log.debug("DTLS出站: session={}, {}", sessionKey, describeRecord(record));
            }
            return addPrefixes(outbound);
        } catch (IOException e) {
            throw new IllegalStateException("DTLS加密失败", e);
        }
    }

    /** BC内部负责握手重传，此方法只排出协议线程已经生成的重传Flight。 */
    public List<byte[]> retransmitHandshake(long timeoutMillis, int maxRetries) {
        return addPrefixes(datagrams.drainOutboundBatch(0, 10, 80));
    }

    public boolean isHandshakeComplete() { return handshakeComplete; }
    public int getHandshakeRetransmissions() { return 0; }
    public Throwable getFailure() { return failure; }

    /** AP重新Discovery时主动终止旧会话，旧epoch和队列不得继续复用。 */
    public synchronized void close() {
        datagrams.closeQuietly();
        if (transport != null) {
            try { transport.close(); }
            catch (IOException e) { log.debug("关闭DTLS传输时出现可忽略异常: session={}", sessionKey, e); }
        }
        applicationData.clear();
    }

    private synchronized void startWorker(DTLSRequest request) {
        if (workerStarted) return;
        workerStarted = true;
        Thread worker = new Thread(() -> run(request), "capwap-dtls-session");
        worker.setDaemon(true);
        worker.start();
    }

    private void run(DTLSRequest request) {
        try {
            DTLSServerProtocol protocol = new DTLSServerProtocol();
            transport = request != null
                    ? protocol.accept(server, datagrams, request)
                    : protocol.accept(server, datagrams);
            handshakeComplete = true;
            log.info("DTLS握手完成: session={}", sessionKey);
            byte[] buffer = new byte[65535];
            while (true) {
                int length = transport.receive(buffer, 0, buffer.length, 1000);
                if (length > 0) applicationData.offer(Arrays.copyOf(buffer, length));
            }
        } catch (Throwable e) {
            failure = e;
            log.warn("DTLS会话失败: session={}, reason={}", sessionKey, e.getMessage());
            datagrams.closeQuietly();
        }
    }

    private List<byte[]> addPrefixes(List<byte[]> records) {
        List<byte[]> result = new ArrayList<>(records.size());
        for (byte[] record : records) {
            byte[] packet = new byte[CAPWAP_DTLS_PREFIX.length + record.length];
            System.arraycopy(CAPWAP_DTLS_PREFIX, 0, packet, 0, CAPWAP_DTLS_PREFIX.length);
            System.arraycopy(record, 0, packet, CAPWAP_DTLS_PREFIX.length, record.length);
            result.add(packet);
        }
        return result;
    }

    public record Result(List<byte[]> outboundDatagrams, List<byte[]> applicationData, boolean handshakeComplete) {}

    private DrainPlan planForInbound(byte[] record) {
        if (record.length < 14) return new DrainPlan(150, 40, 250);
        int contentType = Byte.toUnsignedInt(record[0]);
        if (contentType == CONTENT_TYPE_CHANGE_CIPHER_SPEC) return new DrainPlan(500, 80, 900);
        if (contentType == CONTENT_TYPE_HANDSHAKE && Byte.toUnsignedInt(record[13]) == HANDSHAKE_TYPE_CLIENT_KEY_EXCHANGE) {
            return new DrainPlan(400, 60, 700);
        }
        return new DrainPlan(150, 40, 250);
    }

    private String describeRecord(byte[] record) {
        if (record.length < 13) return "bytes=" + record.length + ", malformed";
        int contentType = Byte.toUnsignedInt(record[0]);
        int major = Byte.toUnsignedInt(record[1]);
        int minor = Byte.toUnsignedInt(record[2]);
        int epoch = ((record[3] & 0xff) << 8) | (record[4] & 0xff);
        long sequence = 0;
        for (int i = 5; i < 11; i++) sequence = (sequence << 8) | (record[i] & 0xffL);
        int length = ((record[11] & 0xff) << 8) | (record[12] & 0xff);
        String detail = "type=" + contentType + ", version=" + major + "." + minor
                + ", epoch=" + epoch + ", seq=" + sequence + ", length=" + length
                + ", bytes=" + record.length;
        if (contentType == CONTENT_TYPE_HANDSHAKE && record.length >= 14) {
            detail += ", handshake=" + Byte.toUnsignedInt(record[13]);
        } else if (contentType == CONTENT_TYPE_ALERT && record.length >= 15) {
            detail += ", alertLevel=" + Byte.toUnsignedInt(record[13])
                    + ", alertDescription=" + Byte.toUnsignedInt(record[14]);
        }
        return detail;
    }

    private record DrainPlan(long firstWaitMillis, long quietWaitMillis, long maxTotalWaitMillis) {}

    private static final class QueueDatagramTransport implements DatagramTransport {
        private final BlockingQueue<byte[]> inbound = new LinkedBlockingQueue<>();
        private final BlockingQueue<byte[]> outbound = new LinkedBlockingQueue<>();
        private volatile boolean closed;

        void offerInbound(byte[] packet) { if (!closed) inbound.offer(packet); }

        List<byte[]> drainOutboundBatch(long firstWaitMillis, long quietWaitMillis, long maxTotalWaitMillis) {
            List<byte[]> result = new ArrayList<>();
            try {
                long start = System.currentTimeMillis();
                byte[] first = firstWaitMillis > 0 ? outbound.poll(firstWaitMillis, TimeUnit.MILLISECONDS) : outbound.poll();
                if (first != null) result.add(first);
                if (first == null) return result;
                while (System.currentTimeMillis() - start < maxTotalWaitMillis) {
                    byte[] next = outbound.poll(quietWaitMillis, TimeUnit.MILLISECONDS);
                    if (next == null) break;
                    result.add(next);
                }
                outbound.drainTo(result);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return result;
        }

        @Override public int getReceiveLimit() { return 65535; }
        @Override public int getSendLimit() { return 65535; }

        @Override public int receive(byte[] buf, int off, int len, int waitMillis) throws IOException {
            if (closed) throw new IOException("DTLS UDP桥已关闭");
            try {
                byte[] packet = inbound.poll(Math.max(1, waitMillis), TimeUnit.MILLISECONDS);
                if (packet == null) return -1;
                if (packet.length > len) throw new IOException("DTLS数据报超过接收缓冲区");
                System.arraycopy(packet, 0, buf, off, packet.length);
                return packet.length;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("DTLS接收被中断", e);
            }
        }

        @Override public void send(byte[] buf, int off, int len) throws IOException {
            if (closed) throw new IOException("DTLS UDP桥已关闭");
            outbound.offer(Arrays.copyOfRange(buf, off, off + len));
        }

        @Override public void close() { closed = true; }
        void closeQuietly() { closed = true; }
    }
}
