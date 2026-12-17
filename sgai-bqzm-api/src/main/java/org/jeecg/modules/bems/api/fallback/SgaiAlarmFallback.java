package org.jeecg.modules.bems.api.fallback;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.modules.bems.api.SgaiAlarmApi;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * sgai-alarm 报警服务调用降级工厂。
 * <p>降级时统一返回失败的 Result JSON，由调用方解析后识别为调用失败。</p>
 */
@Slf4j
@Component
public class SgaiAlarmFallback implements FallbackFactory<SgaiAlarmApi> {

    private static final String FALLBACK_JSON = "{\"success\":false,\"code\":500,\"message\":\"sgai-alarm服务调用失败\",\"result\":null}";

    @Override
    public SgaiAlarmApi create(Throwable cause) {
        log.error("sgai-alarm微服务接口调用失败", cause);
        return new SgaiAlarmApi() {

            @Override
            public String categoryAdd(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryEdit(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryDelete(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryStart(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryStop(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryListPage(String alarmCategoryName, String alarmCategoryCode, Integer pageNo, Integer pageSize) {
                return FALLBACK_JSON;
            }

            @Override
            public String categoryList() {
                return FALLBACK_JSON;
            }

            @Override
            public String levelAdd(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelEdit(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelDelete(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelStart(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelStop(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelListPage(String alarmLevelName, String alarmLevelCode, String status, Long id, Integer pageNo, Integer pageSize) {
                return FALLBACK_JSON;
            }

            @Override
            public String levelList() {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleAdd(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleEdit(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleDelete(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleStart(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleStop(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleGetDetailById(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String ruleListPage(String ruleName, String ruleCode, Long alarmCategoryId, Long alarmLevelId, String enabledStatus, Integer pageNo, Integer pageSize) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordListPage(Long spaceId, Long alarmLevelId, Long alarmCategoryId, String alarmStatus, String deviceIds,
                                         Long alarmRulePointId, String startDateTime, String endDateTime, Integer pageNo, Integer pageSize) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordAddDevice(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordAddMeteringPoint(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordEdit(Map<String, Object> body) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordElimination(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordEliminations(List<Long> ids) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordConfirm(Long id) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordConfirms(List<Long> ids) {
                return FALLBACK_JSON;
            }

            @Override
            public String recordTransferEvent(Map<String, Object> body) {
                return FALLBACK_JSON;
            }
        };
    }
}
