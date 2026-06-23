package com.fmtsw.mapper;

import com.fmtsw.entity.NodeNumber;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

/**
 * 节点编码表Mapper
 */
@Mapper
public interface NodeNumberMapper {
    
    /**
     * 查询所有节点编码列表
     */
    List<NodeNumber> selectAll();
}

