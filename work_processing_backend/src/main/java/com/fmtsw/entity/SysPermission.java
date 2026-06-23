package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 权限（菜单/按钮/API）
 */
@Data
public class SysPermission {

    private Long id;

    private Long parentId;

    private String name;

    private String code;

    /**
     * MENU/BUTTON/API
     */
    private String type;

    /**
     * 前端路由
     */
    private String routePath;

    /**
     * 前端组件路径
     */
    private String component;

    /**
     * 图标
     */
    private String icon;

    /**
     * HTTP方法，API类型使用
     */
    private String method;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 是否在菜单中隐藏
     */
    private Boolean hidden;

    /**
     * 1-启用 0-禁用
     */
    private Integer status;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

