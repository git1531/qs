package com.techstar.ai.iqs.controller;

import com.techstar.ai.iqs.domain.entity.DataHistory;
import com.techstar.ai.iqs.dto.GenerateDataDTO;
import com.techstar.ai.iqs.dto.QueryDataHistoryDTO;
import com.techstar.ai.iqs.service.IDataHistoryService;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.mvc.domain.page.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.net.URLEncoder;

/**
 * @author zhh
 * @create 2en25-06-19
 */
@Slf4j
@RequestMapping("/build/data")
@RestController
@Tag(name = "数据生成下载管理")
public class BuildDataController {
    @Autowired
    private IDataHistoryService dataHistoryService;

    @PostMapping("/generate")
    @Operation(summary = "生成数据", description = "生成数据")
    public String generateDataFile(@RequestBody GenerateDataDTO dto) {
        return dataHistoryService.generateDataFile(dto);
    }

    @GetMapping("/download")
    @Operation(summary = "下载数据", description = "下载数据")
    public void downloadDataFile(@RequestParam("id") Long id, HttpServletResponse response) {
        DataHistory dataHistory = dataHistoryService.getById(id);
        File file = new File(dataHistory.getStorePath());
        if (!file.exists()) {
            log.error("数据历史id:{}, 存储路径:{}, 下载失败!", id, dataHistory.getStorePath());
            return;
        }
        try (InputStream inputStream = new FileInputStream(file);
             OutputStream outputStream = response.getOutputStream()) {
            // 设置响应头
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment; filename=" + URLEncoder.encode(file.getName(), "UTF-8"));
            response.setContentLength((int) file.length());

            // 复制文件内容到响应输出流
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            outputStream.flush();
        } catch (IOException e) {
            log.error("文件下载失败: {}", e.getMessage());
        }
    }

    @PostMapping("/list")
    @Operation(summary = "显示历史下载数据列表", description = "显示历史下载数据列表")
    public PageResponse<DataHistory> getDataHistoryList(@RequestBody PageRequest<QueryDataHistoryDTO> request) {
        return dataHistoryService.getDataHistoryList(request);
    }

    @GetMapping("/delete")
    @Operation(summary = "删除数据", description = "删除数据")
    public String deleteDataHistory(@RequestParam("id") Long id) {
        dataHistoryService.removeById(id);
        return "删除成功!";
    }
}
