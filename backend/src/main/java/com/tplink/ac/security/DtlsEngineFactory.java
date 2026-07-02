package com.tplink.ac.security;

import com.tplink.ac.config.CapwapProperties;
import org.bouncycastle.crypto.params.AsymmetricKeyParameter;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.tls.Certificate;
import org.bouncycastle.tls.CipherSuite;
import org.bouncycastle.tls.DefaultTlsServer;
import org.bouncycastle.tls.ProtocolVersion;
import org.bouncycastle.tls.TlsCredentialedDecryptor;
import org.bouncycastle.tls.crypto.TlsCrypto;
import org.bouncycastle.tls.TlsServer;
import org.bouncycastle.tls.crypto.TlsCertificate;
import org.bouncycastle.tls.crypto.impl.bc.BcDefaultTlsCredentialedDecryptor;
import org.bouncycastle.tls.crypto.impl.bc.BcTlsCrypto;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

/**
 * 创建与原生TP-LINK AP兼容的Bouncy Castle DTLS 1.0服务端。
 * 这里不使用JDK SSLEngine，因为新JDK会强制禁用目标AP使用的旧套件。
 */
@Component
public class DtlsEngineFactory {
    private final BcTlsCrypto crypto = new BcTlsCrypto(new SecureRandom());
    private final Certificate chain;
    private final AsymmetricKeyParameter privateKey;

    public DtlsEngineFactory(CapwapProperties properties, ResourceLoader loader) {
        try {
            Security.addProvider(new BouncyCastleProvider());
            X509Certificate x509;
            try (var input = loader.getResource(properties.getCertificate()).getInputStream()) {
                x509 = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(input);
            }
            KeyPair keyPair;
            try (var reader = new PEMParser(new InputStreamReader(
                    loader.getResource(properties.getPrivateKey()).getInputStream(), StandardCharsets.US_ASCII))) {
                Object object = reader.readObject();
                if (!(object instanceof PEMKeyPair pemKeyPair)) {
                    throw new IllegalStateException("私钥必须是PKCS#1 PEM RSA PRIVATE KEY");
                }
                keyPair = new JcaPEMKeyConverter().setProvider("BC").getKeyPair(pemKeyPair);
            }
            TlsCertificate tlsCertificate = crypto.createCertificate(x509.getEncoded());
            chain = new Certificate(new TlsCertificate[]{tlsCertificate});
            privateKey = PrivateKeyFactory.createKey(keyPair.getPrivate().getEncoded());
        } catch (Exception e) {
            throw new IllegalStateException("加载CAPWAP DTLS证书失败", e);
        }
    }

    /** 每个AP会话必须使用独立的TlsServer实例。 */
    public TlsServer create() {
        return new DefaultTlsServer(crypto) {
            @Override public ProtocolVersion[] getProtocolVersions() {
                return new ProtocolVersion[]{ProtocolVersion.DTLSv10};
            }

            @Override protected int[] getSupportedCipherSuites() {
                return new int[]{CipherSuite.TLS_RSA_WITH_AES_256_CBC_SHA};
            }

            @Override protected TlsCredentialedDecryptor getRSAEncryptionCredentials() {
                return new BcDefaultTlsCredentialedDecryptor(crypto, chain, privateKey);
            }

            /** 原生AP的ClientHello不携带RFC 5746安全重协商扩展。 */
            @Override public void notifySecureRenegotiation(boolean secureRenegotiation) {
                // 兼容目标固件；协议仅允许首次握手，不在会话内发起重协商。
            }

            @Override public boolean requiresExtendedMasterSecret() { return false; }
            @Override public boolean shouldUseExtendedMasterSecret() { return false; }
        };
    }

    /** DTLS Cookie 校验与握手服务端需要复用同一套 BC Crypto 实现。 */
    public TlsCrypto getCrypto() {
        return crypto;
    }
}
