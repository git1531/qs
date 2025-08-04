package com.techstar.ai.iqs.agent;

import lombok.Getter;

@Getter
public class MsgVo {
    private String event;
    private String data;

    public static MsgVo of(String event, String data) {
        MsgVo msgVo = new MsgVo();
        msgVo.event = event;
        msgVo.data = data;
        return msgVo;
    }

    public static MsgVo ofMsg(String data) {
        MsgVo msgVo = new MsgVo();
        msgVo.event = "message";
        msgVo.data = data;
        return msgVo;
    }
}
