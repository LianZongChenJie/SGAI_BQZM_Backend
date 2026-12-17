package org.jeecg.modules.bems.api;

import org.jeecg.modules.bems.api.config.SgaiAlarmFeignConfig;
import org.jeecg.modules.bems.api.fallback.SgaiAlarmFallback;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * sgai-alarm 报警服务 Feign 接口。
 * <p>统一返回原始 JSON 字符串（结构为 Result），由调用方反序列化为具体对象，避免 api 模块反向依赖 biz 实体。</p>
 * <p>多租户靠请求头 sys_code 区分（见 {@link SgaiAlarmFeignConfig}），照明侧传 bqzm。</p>
 */
@FeignClient(value = "sgai-alarm", fallbackFactory = SgaiAlarmFallback.class, configuration = SgaiAlarmFeignConfig.class)
public interface SgaiAlarmApi {

    /* ==================== 告警类别 AlarmCategory ==================== */

    @PostMapping(value = "/alarm/alarm/category/add", consumes = MediaType.APPLICATION_JSON_VALUE)
    String categoryAdd(@RequestBody Map<String, Object> body);

    @PostMapping(value = "/alarm/alarm/category/edit", consumes = MediaType.APPLICATION_JSON_VALUE)
    String categoryEdit(@RequestBody Map<String, Object> body);

    @DeleteMapping("/alarm/alarm/category/delete")
    String categoryDelete(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/category/startCategory")
    String categoryStart(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/category/stopCategory")
    String categoryStop(@RequestParam("id") Long id);

    @GetMapping("/alarm/alarm/category/listPage")
    String categoryListPage(
            @RequestParam(value = "alarmCategoryName", required = false) String alarmCategoryName,
            @RequestParam(value = "alarmCategoryCode", required = false) String alarmCategoryCode,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", required = false) Integer pageSize);

    @GetMapping("/alarm/alarm/category/list")
    String categoryList();

    /* ==================== 告警等级 AlarmLevel ==================== */

    @PostMapping(value = "/alarm/alarm/level/add", consumes = MediaType.APPLICATION_JSON_VALUE)
    String levelAdd(@RequestBody Map<String, Object> body);

    @PostMapping(value = "/alarm/alarm/level/edit", consumes = MediaType.APPLICATION_JSON_VALUE)
    String levelEdit(@RequestBody Map<String, Object> body);

    @DeleteMapping("/alarm/alarm/level/delete")
    String levelDelete(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/level/startLevel")
    String levelStart(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/level/stopLevel")
    String levelStop(@RequestParam("id") Long id);

    @GetMapping("/alarm/alarm/level/listPage")
    String levelListPage(
            @RequestParam(value = "alarmLevelName", required = false) String alarmLevelName,
            @RequestParam(value = "alarmLevelCode", required = false) String alarmLevelCode,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "id", required = false) Long id,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", required = false) Integer pageSize);

    @GetMapping("/alarm/alarm/level/list")
    String levelList();

    /* ==================== 告警规则 AlarmRules ==================== */

    @PostMapping(value = "/alarm/alarm/rule/add", consumes = MediaType.APPLICATION_JSON_VALUE)
    String ruleAdd(@RequestBody Map<String, Object> body);

    @PostMapping(value = "/alarm/alarm/rule/edit", consumes = MediaType.APPLICATION_JSON_VALUE)
    String ruleEdit(@RequestBody Map<String, Object> body);

    @DeleteMapping("/alarm/alarm/rule/delete")
    String ruleDelete(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/rule/startRule")
    String ruleStart(@RequestParam("id") Long id);

    @PostMapping("/alarm/alarm/rule/stopRule")
    String ruleStop(@RequestParam("id") Long id);

    @GetMapping("/alarm/alarm/rule/getDetailById")
    String ruleGetDetailById(@RequestParam("id") Long id);

    @GetMapping("/alarm/alarm/rule/listPage")
    String ruleListPage(
            @RequestParam(value = "ruleName", required = false) String ruleName,
            @RequestParam(value = "ruleCode", required = false) String ruleCode,
            @RequestParam(value = "alarmCategoryId", required = false) Long alarmCategoryId,
            @RequestParam(value = "alarmLevelId", required = false) Long alarmLevelId,
            @RequestParam(value = "enabledStatus", required = false) String enabledStatus,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", required = false) Integer pageSize);

    /* ==================== 告警记录 AlarmRecord ==================== */

    @GetMapping("/alarm/alarm/record/listPage")
    String recordListPage(
            @RequestParam(value = "spaceId", required = false) Long spaceId,
            @RequestParam(value = "alarmLevelId", required = false) Long alarmLevelId,
            @RequestParam(value = "alarmCategoryId", required = false) Long alarmCategoryId,
            @RequestParam(value = "alarmStatus", required = false) String alarmStatus,
            @RequestParam(value = "deviceIds", required = false) String deviceIds,
            @RequestParam(value = "alarmRulePointId", required = false) Long alarmRulePointId,
            @RequestParam(value = "startDateTime", required = false) String startDateTime,
            @RequestParam(value = "endDateTime", required = false) String endDateTime,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", required = false) Integer pageSize);

    /**
     * 新增设备报警记录，device/rule/point/value 由 sgai-alarm 负责组装并落库。
     */
    @PostMapping(value = "/alarm/alarm/record/addDevice", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordAddDevice(@RequestBody Map<String, Object> body);

    /**
     * 新增计量点位报警记录（照明暂未使用）。
     */
    @PostMapping(value = "/alarm/alarm/record/addMeteringPoint", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordAddMeteringPoint(@RequestBody Map<String, Object> body);

    @PostMapping(value = "/alarm/alarm/record/edit", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordEdit(@RequestBody Map<String, Object> body);

    @PostMapping("/alarm/alarm/record/elimination")
    String recordElimination(@RequestParam("id") Long id);

    @PostMapping(value = "/alarm/alarm/record/eliminations", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordEliminations(@RequestBody List<Long> ids);

    @PostMapping("/alarm/alarm/record/confirm")
    String recordConfirm(@RequestParam("id") Long id);

    @PostMapping(value = "/alarm/alarm/record/confirms", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordConfirms(@RequestBody List<Long> ids);

    @PostMapping(value = "/alarm/alarm/record/transferEvent", consumes = MediaType.APPLICATION_JSON_VALUE)
    String recordTransferEvent(@RequestBody Map<String, Object> body);
}
