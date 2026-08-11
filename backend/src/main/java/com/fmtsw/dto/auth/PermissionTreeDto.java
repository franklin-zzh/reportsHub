package com.fmtsw.dto.auth;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单/权限树节点
 */
@Data
public class PermissionTreeDto {

    private Long id;

    private Long parentId;

    private String name;

    private String code;

    private String type;

    private String routePath;

    private String component;

    private String icon;

    private Boolean hidden;

    private Integer sort;

    private List<PermissionTreeDto> children = new ArrayList<>();
}

