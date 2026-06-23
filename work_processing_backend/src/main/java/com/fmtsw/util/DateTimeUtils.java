package com.fmtsw.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日期时间工具类
 */
public class DateTimeUtils {
    
    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter COMPACT_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    public static final DateTimeFormatter COMPACT_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    
    private DateTimeUtils() {}
    
    /**
     * 格式化日期时间为标准格式 (yyyy-MM-dd HH:mm:ss)
     */
    public static String format(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DATE_TIME_FORMATTER);
    }
    
    /**
     * 格式化日期时间，如果为空返回空字符串
     */
    public static String formatOrEmpty(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(DATE_TIME_FORMATTER);
    }
    
    /**
     * 格式化日期时间为紧凑格式 (yyyyMMddHHmmss)
     */
    public static String formatCompact(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(COMPACT_DATE_TIME_FORMATTER);
    }
    
    /**
     * 格式化日期为紧凑格式 (yyyyMMdd)
     */
    public static String formatDateCompact(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(COMPACT_DATE_FORMATTER);
    }
}
