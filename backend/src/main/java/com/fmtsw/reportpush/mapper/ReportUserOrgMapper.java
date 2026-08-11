package com.fmtsw.reportpush.mapper;

import com.fmtsw.reportpush.dto.UserOrgDto;
import com.fmtsw.reportpush.entity.ReportUserOrg;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 销售用户-机构绑定 Mapper（db_report_bridge.report_user_org）
 */
@Mapper
public interface ReportUserOrgMapper {

    /**
     * 查询某用户绑定的机构
     */
    List<ReportUserOrg> findByUserId(@Param("userId") Long userId);

    /**
     * 新增绑定
     */
    int insert(ReportUserOrg binding);

    /**
     * 删除绑定
     */
    int delete(@Param("userId") Long userId, @Param("agentName") String agentName);

    /**
     * 列表（联 sys_user 展示用户名/姓名）
     */
    List<UserOrgDto> listWithUser();
}
