package com.fmtsw.service.impl;

import com.fmtsw.entity.NodeNumber;
import com.fmtsw.mapper.NodeNumberMapper;
import com.fmtsw.service.NodeNumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 节点编码服务实现类
 */
@Service
public class NodeNumberServiceImpl implements NodeNumberService {
    
    @Autowired
    private NodeNumberMapper nodeNumberMapper;
    
    @Override
    public List<NodeNumber> getAllNodeNumbers() {
        return nodeNumberMapper.selectAll();
    }
}

