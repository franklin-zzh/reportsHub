package com.fmtsw.constant;

/**
 * 订单通知类型常量
 */
public class NotificationType {
    
    /**
     * 新增订单
     */
    public static final Integer ADD = 1;
    
    /**
     * 修改订单
     */
    public static final Integer UPDATE = 2;
    
    /**
     * 获取通知类型描述
     * @param type 通知类型
     * @return 类型描述
     */
    public static String getTypeDescription(Integer type) {
        if (ADD.equals(type)) {
            return "新增";
        } else if (UPDATE.equals(type)) {
            return "修改";
        } else {
            return "未知类型";
        }
    }
    
    /**
     * 验证通知类型是否有效
     * @param type 通知类型
     * @return 是否有效
     */
    public static boolean isValidType(Integer type) {
        return ADD.equals(type) || UPDATE.equals(type);
    }
}
