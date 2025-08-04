package com.techstar.ai.iqs.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.techstar.ai.iqs.domain.entity.DataHistory;
import com.techstar.ai.iqs.dto.GenerateDataDTO;
import com.techstar.ai.iqs.dto.QueryDataHistoryDTO;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.mvc.domain.page.PageResponse;
import org.springframework.stereotype.Service;

@Service
public interface IDataHistoryService  extends IService<DataHistory> {
    String generateDataFile(GenerateDataDTO dto);

    PageResponse<DataHistory> getDataHistoryList(PageRequest<QueryDataHistoryDTO> request);
}
