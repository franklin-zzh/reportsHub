package com.fmtsw.service;


import com.fmtsw.dto.ExperimentResultRequest;


import java.util.List;

/**
 * 实验结果服务
 * 负责调用LIMS API保存实验结果
 */

public interface ExperimentResultService {


    Object saveExperimentResult(ExperimentResultRequest request);



}
