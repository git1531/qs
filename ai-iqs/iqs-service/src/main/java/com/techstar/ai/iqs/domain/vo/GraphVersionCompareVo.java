package com.techstar.ai.iqs.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
public class GraphVersionCompareVo {

    private IqsDbInfoVO newGraphInfo;

    private IqsDbInfoVO oldGraphInfo;

    private List<GraphVersionCompareDetailVo> changeInfoList;

}
