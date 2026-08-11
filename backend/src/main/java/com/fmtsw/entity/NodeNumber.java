package com.fmtsw.entity;

import lombok.Data;

/**
 * 节点编码表，存储节点编码和描述信息
 */
@Data
public class NodeNumber {
    
    /**
     * 主键ID
     */
    private Integer id;
    
    /**
     * 节点编码
     */
    private String nodeNumber;
    
    /**
     * 节点描述
     */
    private String description;
}

