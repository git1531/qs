package com.techstar.ai.iqs.websocket.beans;

import lombok.Data;

@Data
public class ReqMessage {
    private String question;    //问题
    /**
     * 是否总结
     */
    private Boolean summary = Boolean.TRUE;
}
