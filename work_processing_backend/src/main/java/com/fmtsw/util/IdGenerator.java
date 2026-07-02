package com.fmtsw.util;

/**
 * 简易 ID 生成器（类 Snowflake 算法）
 * <p>
 * 用于在第三方下单推送时生成 service_bill_id。
 * 64位long：1位符号位 + 41位毫秒时间戳 + 10位序列号 + 12位随机掩码
 * </p>
 */
public class IdGenerator {

    private static long lastTimestamp = -1L;
    private static long sequence = 0L;

    private static final long SEQUENCE_MASK = 0x3FF; // 10位序列号掩码

    /**
     * 生成全局唯一 long ID
     */
    public static synchronized long nextId() {
        long timestamp = System.currentTimeMillis();

        if (timestamp < lastTimestamp) {
            // 时钟回拨，等待
            timestamp = lastTimestamp;
        }

        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                // 当前毫秒用完序列号，等待下一毫秒
                while (System.currentTimeMillis() <= timestamp) {
                    // busy wait
                }
                timestamp = System.currentTimeMillis();
            }
        } else {
            sequence = 0L;
        }

        lastTimestamp = timestamp;

        // 41位时间戳 + 10位序列号 + 12位随机（用当前纳秒低12位填充避免连续）
        long nanos = (long) (Math.random() * 0xFFF);
        return (timestamp << 22) | (sequence << 12) | nanos;
    }
}
