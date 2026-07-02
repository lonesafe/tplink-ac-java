package com.tplink.ac.capwap.netty;

import com.tplink.ac.config.CapwapProperties;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;

/**
 * 随Spring启动和停止的Netty UDP/5246服务。
 */
@Component
public class CapwapServer implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(CapwapServer.class);
    private final CapwapProperties properties;
    private final CapwapDatagramHandler handler;
    private final CapwapTransport transport;
    private EventLoopGroup group;
    private Channel channel;
    private volatile boolean running;

    public CapwapServer(CapwapProperties properties, CapwapDatagramHandler handler, CapwapTransport transport) {
        this.properties = properties;
        this.handler = handler;
        this.transport = transport;
    }

    @Override
    public void start() {
        if (running) return;
        group = new NioEventLoopGroup(1, runnable -> {
            Thread thread = new Thread(runnable, "capwap-udp");
            thread.setDaemon(true);
            return thread;
        });
        try {
            Bootstrap bootstrap = new Bootstrap()
                    .group(group)
                    .channel(NioDatagramChannel.class)
                    .option(ChannelOption.SO_BROADCAST, true)
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .option(ChannelOption.SO_RCVBUF, 2 * 1024 * 1024)
                    .handler(handler);
            channel = bootstrap.bind(new InetSocketAddress(properties.getBindAddress(), properties.getPort())).sync().channel();
            transport.bind(channel);
            running = true;
            log.info("CAPWAP服务已监听 {}:{}", properties.getBindAddress(), properties.getPort());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stop();
            throw new IllegalStateException("CAPWAP服务启动被中断", e);
        }
    }

    @Override
    public void stop() {
        running = false;
        if (channel != null) channel.close().syncUninterruptibly();
        if (group != null) group.shutdownGracefully().syncUninterruptibly();
    }

    @PreDestroy
    public void destroy() {
        stop();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 100;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }
}
