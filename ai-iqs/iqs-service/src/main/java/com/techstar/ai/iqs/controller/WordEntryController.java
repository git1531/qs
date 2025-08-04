package com.techstar.ai.iqs.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.techstar.ai.iqs.dto.WordEntryQuery;
import com.techstar.ai.iqs.entity.WordEntry;
import com.techstar.ai.iqs.service.WordEntryService;
import com.techstar.itmg.dtk.common.response.ResponseMessage;
import com.techstar.itmg.dtk.common.utils.MessageUtils;
import com.techstar.itmg.dtk.core.exception.ItmgException;
import com.techstar.itmg.dtk.dxp.context.UserContext;
import com.techstar.itmg.dtk.mvc.domain.page.PageRequest;
import com.techstar.itmg.dtk.runtime.context.ContextUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 词条接口
 */
@Slf4j
@RequestMapping("/wordEntry")
@RestController
public class WordEntryController {

    @Autowired
    private WordEntryService wordEntryService;

    /**
     * 新增词条
     *
     * @param wordEntry
     * @return
     */
    @PostMapping("/add")
    public ResponseMessage<Long> add(@RequestBody WordEntry wordEntry) {
        UserContext user = ContextUtils.getUserContext();
        wordEntry.setUserId(user.getId());
        try {
            this.wordEntryService.add(wordEntry);
        } catch (ItmgException e) {
            log.error("新增词条失败: {}", e.getMessage());
            return MessageUtils.error(e.getMessage(), null);
        }
        return MessageUtils.success(wordEntry.getId());
    }

    /**
     * 修改词条
     *
     * @param wordEntry
     * @return
     */
    @PostMapping("/update")
    public ResponseMessage<Void> update(@RequestBody WordEntry wordEntry) {
        try {
            this.wordEntryService.updateEntry(wordEntry);
        } catch (Exception e) {
            log.error("修改词条失败: {}", e.getMessage());
            return MessageUtils.error(e.getMessage(), null);
        }
        return MessageUtils.success(null);
    }

    /**
     * 删除词条
     *
     * @param wordEntry
     * @return
     */
    @PostMapping("/remove")
    public ResponseMessage<Void> remove(@RequestBody WordEntry wordEntry) {
        this.wordEntryService.removeWordEntry(wordEntry);
        return MessageUtils.success(null);
    }

    /**
     * 修改状态
     *
     * @param wordEntry
     * @return
     */
    @PostMapping("/changeStatus")
    public ResponseMessage<Void> changeStatus(@RequestBody WordEntry wordEntry) {
        this.wordEntryService.changeStatus(wordEntry.getId(), wordEntry.getStatus());
        return MessageUtils.success(null);
    }

    /**
     * 分页查询词条
     *
     * @param query
     * @return
     */
    @PostMapping("/query")
    public ResponseMessage<IPage<WordEntry>> query(@RequestBody PageRequest<WordEntryQuery> query) {
        IPage<WordEntry> pageResult = this.wordEntryService.queryPage(query);
        return MessageUtils.success(pageResult);
    }

    @GetMapping("/test")
    public ResponseMessage<List<WordEntry>> test() {
        List<WordEntry> wordEntries = this.wordEntryService.queryByUser(null);
        return MessageUtils.success(wordEntries);
    }

    /**
     * 详情
     *
     * @param wordEntry
     * @return
     */
    @PostMapping("/detail")
    public ResponseMessage<WordEntry> detail(@RequestBody WordEntry wordEntry) {
        WordEntry result = this.wordEntryService.detail(wordEntry.getId());
        return MessageUtils.success(result);
    }
}
