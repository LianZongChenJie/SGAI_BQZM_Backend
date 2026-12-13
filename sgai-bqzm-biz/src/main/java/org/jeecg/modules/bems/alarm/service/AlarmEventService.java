package org.jeecg.modules.bems.alarm.service;

import cn.hutool.http.ContentType;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 事件工单对接（外部系统，HTTP 调用）。
 * <p>移植自已交付的事件工单集成方式：先用手机号换取 token，再提交业务数据换取事件id。</p>
 * <p>配置项：{@code event.path}（工单系统地址）、{@code event.phone}（登录手机号）、
 * {@code event.spaceName}（固定空间名）。未配置时调用会抛出明确异常，不影响应用启动。</p>
 */
@Slf4j
@Service
public class AlarmEventService {

    @Value("${event.path:}")
    private String path;

    @Value("${event.phone:}")
    private String phone;

    @Value("${event.spaceName:}")
    private String spaceName;

    private static final String LOGIN_URL = "/sys/phone/login";
    private static final String CREATE_EVENT_URL = "/jeecg-demo/event/event/transferData";

    /**
     * 创建事件工单。
     *
     * @param businessData 联系人、联系电话、空间id、地址、描述
     * @return 事件id；未配置或调用失败时返回 null
     */
    public String createEvent(Map<String, Object> businessData) {
        if (StringUtils.isBlank(path)) {
            log.warn("事件工单未配置（event.path 为空），跳过转工单");
            return null;
        }
        try {
            String token = getToken();
            if (StringUtils.isBlank(token)) {
                return null;
            }
            Map<String, Object> body = new HashMap<>();
            Map<String, Object> data = new HashMap<>(businessData);
            if (StringUtils.isNotBlank(spaceName)) {
                data.put("spaceName", spaceName);
            }
            body.put("businessData", data);
            String result = HttpUtil.createPost(path + CREATE_EVENT_URL)
                    .header("x-access-token", token)
                    .body(JSONObject.toJSONString(body), ContentType.JSON.toString())
                    .timeout(10000)
                    .execute()
                    .body();
            log.info("事件工单返回：{}", result);
            JSONObject json = JSONObject.parseObject(result);
            return json == null ? null : json.getString("result");
        } catch (Exception e) {
            log.error("创建事件工单失败", e);
            return null;
        }
    }

    private String getToken() {
        try {
            String body = HttpUtil.createPost(path + LOGIN_URL)
                    .form("phone", phone)
                    .timeout(10000)
                    .execute()
                    .body();
            JSONObject json = JSONObject.parseObject(body);
            if (json == null) {
                return null;
            }
            JSONObject result = json.getJSONObject("result");
            return result == null ? null : result.getString("token");
        } catch (Exception e) {
            log.error("获取事件工单 token 失败", e);
            return null;
        }
    }
}
