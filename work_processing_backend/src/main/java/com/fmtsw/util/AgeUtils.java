package com.fmtsw.util;

import java.time.LocalDateTime;
import java.time.Period;

/**
 * 年龄计算工具类
 * 年龄显示规则：
 * 1. 大于1天小于1个月的，显示X天：例如23天
 * 2. 大于1个月小于12个月的，展示X月X天，例如 2月24天
 * 3. 大于12个月小于14岁的，展示X岁X月：例如：11岁10月 如果0月x天，展示X岁x天
 * 4. 14岁以上，展示N岁。例如：40岁
 */
public class AgeUtils {
    
    private AgeUtils() {}
    
    /**
     * 根据出生日期计算年龄
     * @param birthday 出生日期
     * @return 格式化的年龄字符串，如果无法计算返回null
     */
    public static String calculateAge(LocalDateTime birthday) {
        if (birthday == null) {
            return null;
        }
        
        LocalDateTime now = LocalDateTime.now();
        Period period = Period.between(birthday.toLocalDate(), now.toLocalDate());
        int years = period.getYears();
        int months = period.getMonths();
        int days = period.getDays();
        
        return formatAge(years, months, days);
    }
    
    /**
     * 根据出生日期计算年龄，如果无法计算返回空字符串
     * @param birthday 出生日期
     * @return 格式化的年龄字符串
     */
    public static String calculateAgeOrEmpty(LocalDateTime birthday) {
        String age = calculateAge(birthday);
        return age != null ? age : "";
    }
    
    /**
     * 根据年、月、天格式化年龄显示
     */
    public static String formatAge(int years, int months, int days) {
        // 4. 14岁以上，展示N岁
        if (years >= 14) {
            return years + "岁";
        }

        // 3. 大于12个月小于14岁的，展示X岁X月：例如：11岁10月 如果0月x天，展示X岁x天
        if (years >= 1) {
            if (months > 0) {
                return years + "岁" + months + "月";
            } else if (days > 0) {
                return years + "岁" + days + "天";
            } else {
                return years + "岁";
            }
        }

        // 2. 大于1个月小于12个月的，展示X月X天，例如 2月24天
        if (months >= 1) {
            if (days > 0) {
                return months + "月" + days + "天";
            } else {
                return months + "月";
            }
        }

        // 1. 大于1天小于1个月的，显示X天：例如23天
        if (days >= 1) {
            return days + "天";
        }

        // 不到1天的情况
        return "0天";
    }
}
