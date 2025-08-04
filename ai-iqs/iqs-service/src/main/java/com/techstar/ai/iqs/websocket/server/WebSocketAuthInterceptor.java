package com.techstar.ai.iqs.websocket.server;

import com.techstar.itmg.dtk.core.utils.Asserts;
import com.techstar.itmg.dtk.extend.comm.base.container.CommContextContainer;
import com.techstar.itmg.dtk.extend.comm.base.entity.CommContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.Objects;

/**
 * 默认token：IzWknm76hHrS6u3MPDnOPXkNed3xN1piOywwzdx-Nn4PWtE4C1fyiEB1GJQzONsBLQpGbK0udUpR2jo0mSV8s0jgyKpjvOwx-E11Yi2mTl3KTQAx_zx01ao_JA8T4GR8
 * INSERT INTO `znyy`.`itmg_umm_oauth_authorization` (`id`, `registered_client_id`, `principal_name`, `authorization_grant_type`, `authorized_scopes`, `attributes`, `state`, `authorization_code_value`, `authorization_code_issued_at`, `authorization_code_expires_at`, `authorization_code_metadata`, `access_token_value`, `access_token_issued_at`, `access_token_expires_at`, `access_token_metadata`, `access_token_type`, `access_token_scopes`, `oidc_id_token_value`, `oidc_id_token_issued_at`, `oidc_id_token_expires_at`, `oidc_id_token_metadata`, `refresh_token_value`, `refresh_token_issued_at`, `refresh_token_expires_at`, `refresh_token_metadata`, `user_code_value`, `user_code_issued_at`, `user_code_expires_at`, `user_code_metadata`, `device_code_value`, `device_code_issued_at`, `device_code_expires_at`, `device_code_metadata`)
 * VALUES ('e7f7b9b5-2b0b-4d15-b79a-5670b23bce5b', '65e46674-27f0-4034-8308-fd0848840d3b', '{\"id\":\"848868089754910720\",\"account\":\"dcgly\",\"name\":\"顶层管理员\",\"password\":\"fdfc6b260e136117b03a98a91337b64f2bd38bdc90e6b2609c5ba97e4852e6ff\",\"salt\":\"0bdb4ea4d4ce47b5b7deee445a699c95\",\"mainOrgId\":\"0\",\"mainOrgName\":\"根组织\",\"mainOrgPath\":\"/0\",\"mainOrgCode\":\"root-org\",\"mobile\":\"13311111111\",\"email\":\"te********@techstar.com.cn\",\"gender\":\"female\",\"userType\":\"rootUser\",\"userStatus\":\"enabled\",\"tenantId\":\"0\",\"organizations\":[{\"orgId\":\"0\",\"orgName\":\"根组织\",\"orgPath\":\"/0\",\"orgCode\":\"root-org\"}],\"sessionId\":\"3c2e15193528fb468804fbc2778adc53b9227ec6f34e5d56691bfdeaf0026078\"}', 'principal_credentials', 'scope_all', 0x7B2240636C617373223A226A6176612E7574696C2E436F6C6C656374696F6E7324556E6D6F6469666961626C654D6170222C226A6176612E73656375726974792E5072696E636970616C223A7B2240636C617373223A22636F6D2E74656368737461722E69746D672E64746B2E61757468656E7469636174696F6E2E6265616E2E5072696E636970616C43726564656E7469616C7341757468656E7469636174696F6E546F6B656E222C22617574686F726974696573223A5B226A6176612E7574696C2E436F6C6C656374696F6E7324456D7074794C697374222C5B5D5D2C2264657461696C73223A7B2240636C617373223A226A6176612E7574696C2E4C696E6B6564486173684D6170222C226970223A223137322E31362E3230352E39222C22736964223A2233633265313531393335323866623436383830346662633237373861646335336239323237656336663334653564353636393162666465616630303236303738222C2274656E616E746964223A2230222C2269636F64656964223A226266656230666262363364323430373238386661306135316464306161323363222C2269636F6465223A2232736475227D2C2261757468656E74696361746564223A747275652C227072696E636970616C223A226463676C79222C2263726564656E7469616C73223A224463676C7940546563687374617232303232227D7D, NULL, NULL, NULL, NULL, NULL, 0x497A576B6E6D3736684872533675334D50446E4F50586B4E656433784E3170694F7977777A64782D4E6E3450577445344331667969454231474A517A4F4E73424C517047624B307564557052326A6F306D53563873306A67794B706A764F77782D4531315969326D546C334B545141785F7A783031616F5F4A41385434475238, '2025-04-22 14:04:40', '2037-12-31 22:59:59', 0x7B2240636C617373223A226A6176612E7574696C2E436F6C6C656374696F6E7324556E6D6F6469666961626C654D6170222C226D657461646174612E746F6B656E2E636C61696D73223A7B2240636C617373223A226A6176612E7574696C2E436F6C6C656374696F6E7324556E6D6F6469666961626C654D6170222C22737562223A226463676C79222C22617564223A5B226A6176612E7574696C2E436F6C6C656374696F6E732453696E676C65746F6E4C697374222C5B22617070225D5D2C226E6266223A5B226A6176612E74696D652E496E7374616E74222C313734353330313838302E3133323934383630305D2C2273636F7065223A5B226A6176612E7574696C2E436F6C6C656374696F6E7324556E6D6F6469666961626C65536574222C5B2273636F70655F616C6C225D5D2C22657870223A5B226A6176612E74696D652E496E7374616E74222C313734353437343638302E3133323934383630305D2C22696174223A5B226A6176612E74696D652E496E7374616E74222C313734353330313838302E3133323934383630305D2C226A7469223A2263333437633235372D373566352D346131622D383530622D613965333864613234323664227D2C226D657461646174612E746F6B656E2E696E76616C696461746564223A66616C73657D, 'Bearer', 'scope_all', NULL, NULL, NULL, NULL, 'y0HFuIzuvW9MEd45xecRvMWGc47PnRdbl0mJnXdJZ-p5cbIxRzsU-aoqouz1i5piyZmLbSxM2ybLXGhgZn7u8GVl6hjEMxKizfy18VNqP_BqEAGblJ1qph4-7olB0quL', '2025-04-22 14:04:40', '2037-12-31 23:59:59', 0x7B2240636C617373223A226A6176612E7574696C2E436F6C6C656374696F6E7324556E6D6F6469666961626C654D6170222C226D657461646174612E746F6B656E2E696E76616C696461746564223A66616C73657D, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL);
 * 过期时间为2037-12-31 22:59:59
 * UPDATE itmg_umm_oauth_authorization SET access_token_expires_at = '2037-12-31 22:59:59',refresh_token_expires_at = '2037-12-31 23:59:59' WHERE id = 'e7f7b9b5-2b0b-4d15-b79a-5670b23bce5b';
 */

@Slf4j
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    private final static String SEC_WEBSOCKET_PROTOCOL = "Sec-WebSocket-Protocol";

    private CommContextContainer container;

    public WebSocketAuthInterceptor(CommContextContainer container) {
        this.container = container;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
        log.debug("websocket before handshake {} ", request.getRemoteAddress());
        ServletServerHttpRequest httpRequest = (ServletServerHttpRequest) request;
        ServletServerHttpResponse httpResponse = (ServletServerHttpResponse) response;
        httpRequest.getServletRequest().setCharacterEncoding("UTF-8");
        httpResponse.getServletResponse().setContentType("text/html;charset=UTF-8");
        String token = request.getHeaders().getFirst(SEC_WEBSOCKET_PROTOCOL);
        if (Objects.isNull(token)) {
            token = httpRequest.getServletRequest().getParameter("token");
        }
        Asserts.notNull(token, "websocket连接未获取到请求token!");
        CommContext context = container.queryContext(token);
        Asserts.notNull(context, "websocket连接未获取到token[{}]登录信息", token);
        attributes.put("context", context);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        HttpServletRequest httpRequest = ((ServletServerHttpRequest) request).getServletRequest();
        HttpServletResponse httpResponse = ((ServletServerHttpResponse) response).getServletResponse();
        if (StringUtils.isNotEmpty(httpRequest.getHeader(SEC_WEBSOCKET_PROTOCOL))) {
            httpResponse.addHeader(SEC_WEBSOCKET_PROTOCOL, httpRequest.getHeader(SEC_WEBSOCKET_PROTOCOL));
        }
    }

}
