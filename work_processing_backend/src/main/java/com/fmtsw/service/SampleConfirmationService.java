package com.fmtsw.service;

import com.fmtsw.dto.SampleConfirmationRequest;
import com.fmtsw.dto.SampleConfirmationResponse;


/**
 * 样品确认收到服务
 */

public interface SampleConfirmationService {
    SampleConfirmationResponse confirmSampleReceived(SampleConfirmationRequest request);

}
