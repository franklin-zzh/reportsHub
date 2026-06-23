package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.entity.NodeNumber;
import com.fmtsw.service.NodeNumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 节点编码控制器
 */
@RestController
@RequestMapping("/api/node")
public class NodeNumberController {

    @Autowired
    private NodeNumberService nodeNumberService;

    /**
     * 获取所有节点编码列表
     * @return 节点编码列表
     */
    @PreAuthorize("hasAuthority('node:list')")
    @GetMapping("/list")
    public ApiResponse<List<NodeNumber>> getAllNodeNumbers() {
        try {
            List<NodeNumber> nodeNumbers = nodeNumberService.getAllNodeNumbers();
            return ApiResponse.success(nodeNumbers);
        } catch (Exception e) {
            return ApiResponse.error("获取节点编码列表失败: " + e.getMessage());
        }
    }
}

