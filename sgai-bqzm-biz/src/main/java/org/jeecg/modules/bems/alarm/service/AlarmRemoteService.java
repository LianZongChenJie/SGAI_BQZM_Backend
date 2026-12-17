package org.jeecg.modules.bems.alarm.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.bems.alarm.entity.AlarmCategory;
import org.jeecg.modules.bems.alarm.entity.AlarmLevel;
import org.jeecg.modules.bems.alarm.entity.AlarmRecord;
import org.jeecg.modules.bems.alarm.entity.AlarmRules;
import org.jeecg.modules.bems.alarm.util.AlarmApiResultUtils;
import org.jeecg.modules.bems.api.SgaiAlarmApi;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 报警数据远程访问服务：全部通过 sgai-alarm 微服务 Feign 接口完成，不再直接操作本地 alarm_* 表。
 * <p>照明原有 Controller 契约保持不变，由本层转换成 sgai-alarm 的请求。</p>
 */
@Slf4j
@Service
@AllArgsConstructor
public class AlarmRemoteService {

    /** 不分页场景一次拉取的上限（sgai-alarm 无“全量列表”接口，用分页顶） */
    public static final int MAX_PAGE_SIZE = 10000;

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SgaiAlarmApi sgaiAlarmApi;

    /* ==================== 通用 ==================== */

    /**
     * 校验 sgai-alarm 返回的 Result 是否成功，失败抛出业务异常（由全局异常处理转成 Result.error）
     */
    private static void checkOk(String json) {
        if (StringUtils.isBlank(json)) {
            throw new JeecgBootException("sgai-alarm 报警服务无响应");
        }
        boolean success = false;
        String message = null;
        try {
            JSONObject obj = JSONObject.parseObject(json);
            if (obj != null) {
                success = Boolean.TRUE.equals(obj.getBoolean("success"));
                message = obj.getString("message");
            }
        } catch (Exception e) {
            log.error("解析sgai-alarm返回失败: {}", json, e);
        }
        if (!success) {
            throw new JeecgBootException(StringUtils.isBlank(message) ? "sgai-alarm 报警服务调用失败" : message);
        }
    }

    private static Map<String, Object> toMap(Object obj) {
        return AlarmApiResultUtils.toMap(obj);
    }

    /* ==================== 告警类别 ==================== */

    public List<AlarmCategory> categoryList() {
        String json = sgaiAlarmApi.categoryList();
        checkOk(json);
        return AlarmApiResultUtils.toList(json, AlarmCategory.class);
    }

    public IPage<AlarmCategory> categoryListPage(String alarmCategoryName, long pageNo, long pageSize) {
        String json = sgaiAlarmApi.categoryListPage(alarmCategoryName, null, (int) pageNo, (int) pageSize);
        checkOk(json);
        return AlarmApiResultUtils.toPage(json, AlarmCategory.class, pageNo, pageSize);
    }

    public void categoryAdd(AlarmCategory category) {
        checkOk(sgaiAlarmApi.categoryAdd(toMap(category)));
    }

    public void categoryEdit(AlarmCategory category) {
        checkOk(sgaiAlarmApi.categoryEdit(toMap(category)));
    }

    public void categoryDelete(Long id) {
        checkOk(sgaiAlarmApi.categoryDelete(id));
    }

    public void categoryStart(Long id) {
        checkOk(sgaiAlarmApi.categoryStart(id));
    }

    public void categoryStop(Long id) {
        checkOk(sgaiAlarmApi.categoryStop(id));
    }

    /* ==================== 告警等级 ==================== */

    public List<AlarmLevel> levelList() {
        String json = sgaiAlarmApi.levelList();
        checkOk(json);
        return AlarmApiResultUtils.toList(json, AlarmLevel.class);
    }

    public IPage<AlarmLevel> levelListPage(String alarmLevelName, long pageNo, long pageSize) {
        String json = sgaiAlarmApi.levelListPage(alarmLevelName, null, null, null, (int) pageNo, (int) pageSize);
        checkOk(json);
        return AlarmApiResultUtils.toPage(json, AlarmLevel.class, pageNo, pageSize);
    }

    /**
     * 按 id 查询告警等级（sgai-alarm 无单独 getById 接口，用 listPage 的 id 条件）
     */
    public AlarmLevel levelById(Long id) {
        if (id == null) {
            return null;
        }
        String json = sgaiAlarmApi.levelListPage(null, null, null, id, 1, 1);
        checkOk(json);
        IPage<AlarmLevel> page = AlarmApiResultUtils.toPage(json, AlarmLevel.class, 1, 1);
        List<AlarmLevel> records = page.getRecords();
        return records == null || records.isEmpty() ? null : records.get(0);
    }

    public void levelAdd(AlarmLevel level) {
        checkOk(sgaiAlarmApi.levelAdd(toMap(level)));
    }

    public void levelEdit(AlarmLevel level) {
        checkOk(sgaiAlarmApi.levelEdit(toMap(level)));
    }

    public void levelDelete(Long id) {
        checkOk(sgaiAlarmApi.levelDelete(id));
    }

    public void levelStart(Long id) {
        checkOk(sgaiAlarmApi.levelStart(id));
    }

    public void levelStop(Long id) {
        checkOk(sgaiAlarmApi.levelStop(id));
    }

    /* ==================== 告警规则 ==================== */

    public List<AlarmRules> ruleList() {
        String json = sgaiAlarmApi.ruleListPage(null, null, null, null, null, 1, MAX_PAGE_SIZE);
        checkOk(json);
        return AlarmApiResultUtils.toPage(json, AlarmRules.class, 1, MAX_PAGE_SIZE).getRecords();
    }

    public IPage<AlarmRules> ruleListPage(String ruleName, String ruleCode, Long alarmLevelId, long pageNo, long pageSize) {
        String json = sgaiAlarmApi.ruleListPage(ruleName, ruleCode, null, alarmLevelId, null, (int) pageNo, (int) pageSize);
        checkOk(json);
        return AlarmApiResultUtils.toPage(json, AlarmRules.class, pageNo, pageSize);
    }

    public AlarmRules ruleDetail(Long id) {
        String json = sgaiAlarmApi.ruleGetDetailById(id);
        checkOk(json);
        return AlarmApiResultUtils.toObject(json, AlarmRules.class);
    }

    public void ruleAdd(AlarmRules rule) {
        checkOk(sgaiAlarmApi.ruleAdd(toMap(rule)));
    }

    public void ruleEdit(AlarmRules rule) {
        checkOk(sgaiAlarmApi.ruleEdit(toMap(rule)));
    }

    public void ruleDelete(Long id) {
        checkOk(sgaiAlarmApi.ruleDelete(id));
    }

    public void ruleStart(Long id) {
        checkOk(sgaiAlarmApi.ruleStart(id));
    }

    public void ruleStop(Long id) {
        checkOk(sgaiAlarmApi.ruleStop(id));
    }

    /**
     * 取所有启用规则及其点位（判定任务用）。
     * <p>sgai-alarm 的分页列表不返回 points，需要按规则逐个取详情。</p>
     */
    public List<AlarmRules> listEnabledRulesWithPoints() {
        String json = sgaiAlarmApi.ruleListPage(null, null, null, null, "1", 1, MAX_PAGE_SIZE);
        checkOk(json);
        List<AlarmRules> rules = AlarmApiResultUtils.toPage(json, AlarmRules.class, 1, MAX_PAGE_SIZE).getRecords();
        if (rules == null || rules.isEmpty()) {
            return Collections.emptyList();
        }
        List<AlarmRules> result = new ArrayList<>();
        for (AlarmRules rule : rules) {
            if (rule.getId() == null) {
                continue;
            }
            try {
                AlarmRules detail = ruleDetail(rule.getId());
                if (detail != null && detail.getPoints() != null && !detail.getPoints().isEmpty()) {
                    result.add(detail);
                }
            } catch (Exception e) {
                log.error("【报警判定】获取规则详情失败，规则id：{}", rule.getId(), e);
            }
        }
        return result;
    }

    /* ==================== 告警记录 ==================== */

    public IPage<AlarmRecord> recordListPage(Long spaceId, Long alarmLevelId, Long alarmCategoryId, String alarmStatus,
                                             String deviceIds, Long alarmRulePointId,
                                             String startDateTime, String endDateTime,
                                             long pageNo, long pageSize) {
        String[] range = normalizeRange(startDateTime, endDateTime);
        String json = sgaiAlarmApi.recordListPage(spaceId, alarmLevelId, alarmCategoryId, alarmStatus, deviceIds,
                alarmRulePointId, range[0], range[1], (int) pageNo, (int) pageSize);
        checkOk(json);
        return AlarmApiResultUtils.toPage(json, AlarmRecord.class, pageNo, pageSize);
    }

    public void recordElimination(Long id) {
        checkOk(sgaiAlarmApi.recordElimination(id));
    }

    public void recordEliminations(List<Long> ids) {
        checkOk(sgaiAlarmApi.recordEliminations(ids));
    }

    /**
     * 把报警记录重置为“未处理”（对应原 record/test 重试接口，sgai-alarm 无此端点，用 record/edit 改状态）
     */
    public void recordResetUntreated(Long id) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("id", id);
        body.put("alarmStatus", AlarmRecord.ALARM_STATUS_UNTREATED);
        checkOk(sgaiAlarmApi.recordEdit(body));
    }

    /**
     * 转事件工单（sgai-alarm 内部调事件工单系统并更新记录状态）
     */
    public void recordTransferEvent(Map<String, Object> body) {
        checkOk(sgaiAlarmApi.recordTransferEvent(body));
    }

    /**
     * 新增设备报警记录（判定任务用）：device/rule/point/value 交由 sgai-alarm 组装并落库
     */
    public void recordAddDevice(Map<String, Object> body) {
        checkOk(sgaiAlarmApi.recordAddDevice(body));
    }

    /** 时间范围规范化：sgai-alarm 的 between 要求起止都传，单边时补默认值 */
    private static String[] normalizeRange(String start, String end) {
        String s = normalizeTime(start);
        String e = normalizeTime(end);
        if (s != null && e == null) {
            e = LocalDateTime.now().plusDays(1).format(DTF);
        } else if (s == null && e != null) {
            s = "1970-01-01 00:00:00";
        }
        return new String[]{s, e};
    }

    private static String normalizeTime(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), DTF).format(DTF);
        } catch (Exception e) {
            log.warn("时间解析失败：{}", text);
            return null;
        }
    }
}
