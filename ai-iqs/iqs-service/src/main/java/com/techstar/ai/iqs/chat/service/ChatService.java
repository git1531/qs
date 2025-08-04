package com.techstar.ai.iqs.chat.service;

import com.techstar.ai.iqs.agent.MsgConsumer;
import com.techstar.ai.iqs.query.bean.QueryObject;
import com.techstar.itmg.dtk.dxp.context.UserContext;

public interface ChatService {

    MsgConsumer query(QueryObject queryObject, MsgConsumer msgConsumer);

    MsgConsumer newquery(QueryObject queryObject, MsgConsumer msgConsumer, UserContext userContext, String token);

    void asnycQuery(QueryObject queryObject, MsgConsumer msgConsumer, UserContext userContext, String token);

    void stop(String agentId);

    void aggregateData(String id, MsgConsumer msgConsumer);
}
