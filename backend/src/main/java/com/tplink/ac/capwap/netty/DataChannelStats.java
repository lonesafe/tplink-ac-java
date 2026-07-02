package com.tplink.ac.capwap.netty;
import org.springframework.stereotype.Component;import java.util.concurrent.atomic.LongAdder;
/** CAPWAP 5247数据通道统计。 */
@Component public class DataChannelStats {private final LongAdder packets=new LongAdder(),bytes=new LongAdder();public void record(int n){packets.increment();bytes.add(n);}public long packets(){return packets.sum();}public long bytes(){return bytes.sum();}}
