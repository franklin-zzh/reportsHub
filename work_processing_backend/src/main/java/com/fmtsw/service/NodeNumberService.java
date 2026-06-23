package com.fmtsw.service;

import com.fmtsw.entity.NodeNumber;
import java.util.List;

/**
 * 节点编码服务接口
 */
public interface NodeNumberService {
    
    /**
     * 获取所有节点编码列表
     * @return 节点编码列表
     */
    List<NodeNumber> getAllNodeNumbers();
}

