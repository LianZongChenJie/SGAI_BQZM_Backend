package org.jeecg.modules.bems.alarm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.api.vo.Result;
import org.jeecg.modules.bems.alarm.entity.AlarmCategory;
import org.jeecg.modules.bems.alarm.entity.AlarmLevel;
import org.jeecg.modules.bems.alarm.entity.AlarmRecord;
import org.jeecg.modules.bems.alarm.entity.AlarmRulePoint;
import org.jeecg.modules.bems.alarm.entity.AlarmRules;
import org.jeecg.modules.bems.alarm.service.AlarmRemoteService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 报警管理（记录 / 规则 / 类别 / 等级）。
 * <p>接口契约与北区照明前端 alarmManagement.api.ts 对齐，前端无需改动。</p>
 * <p>数据访问全部通过 sgai-alarm 微服务 Feign 接口完成（见 {@link AlarmRemoteService}），本服务不再直连 alarm_* 表。</p>
 */
@Api(tags = "报警管理")
@Slf4j
@RestController
@RequestMapping("/bems/alarm")
@AllArgsConstructor
public class AlarmController {

    private final AlarmRemoteService alarmRemoteService;

    /* ==================== 报警记录 ==================== */

    @ApiOperation("报警记录分页")
    @GetMapping("/record/listPage")
    public Result<IPage<AlarmRecord>> recordListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) Long spaceId,
            @RequestParam(required = false) Long alarmLevelId,
            @RequestParam(required = false) Long alarmCategoryId,
            @RequestParam(required = false) String alarmStatus,
            @RequestParam(required = false) String deviceIds,
            @RequestParam(required = false) Long alarmRulePointId,
            @RequestParam(required = false) String startDateTime,
            @RequestParam(required = false) String endDateTime) {
        return Result.ok(alarmRemoteService.recordListPage(spaceId, alarmLevelId, alarmCategoryId, alarmStatus,
                parseDeviceIds(deviceIds), alarmRulePointId, startDateTime, endDateTime, pageNo, pageSize));
    }

    @ApiOperation("关闭报警")
    @PostMapping("/record/elimination")
    public Result<?> elimination(@RequestParam Long id) {
        alarmRemoteService.recordElimination(id);
        return Result.ok("已关闭");
    }

    @ApiOperation("批量关闭报警")
    @PostMapping("/record/eliminations")
    public Result<?> eliminations(@RequestBody List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.ok("无需处理");
        }
        alarmRemoteService.recordEliminations(ids);
        return Result.ok("已关闭 " + ids.size() + " 条");
    }

    @ApiOperation("转事件工单")
    @PostMapping("/record/transferEvent")
    public Result<?> transferEvent(@RequestBody Map<String, Object> body) {
        Object recordIdValue = body == null ? null : body.get("recordId");
        if (recordIdValue == null) {
            return Result.error("缺少报警记录id");
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("recordId", recordIdValue);
        payload.put("contractPeople", body.get("contractPeople"));
        payload.put("contractPhone", body.get("contractPhone"));
        payload.put("spaceId", body.get("spaceId"));
        payload.put("address", body.get("address"));
        payload.put("spaceName", body.get("spaceName"));
        payload.put("description", body.get("description"));
        alarmRemoteService.recordTransferEvent(payload);
        return Result.ok("已转工单");
    }

    @ApiOperation("重试（把报警重置为未处理）")
    @GetMapping("/record/test")
    public Result<?> retry(@RequestParam Long id) {
        alarmRemoteService.recordResetUntreated(id);
        return Result.ok("已重置");
    }

    /* ==================== 报警规则 ==================== */

    @ApiOperation("新增报警规则（含点位）")
    @PostMapping("/rule/add")
    public Result<?> ruleAdd(@RequestBody AlarmRules rule) {
        if (rule == null || StringUtils.isBlank(rule.getRuleName())) {
            return Result.error("规则名称不能为空");
        }
        List<AlarmRulePoint> points = rule.getPoints();
        if (points == null || points.isEmpty()) {
            return Result.error("请至少配置一个报警条件");
        }
        rule.setId(null);
        fillLevelInfo(rule);
        if (StringUtils.isBlank(rule.getRuleCode())) {
            rule.setRuleCode("RA" + System.currentTimeMillis());
        }
        alarmRemoteService.ruleAdd(rule);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警规则（含点位）")
    @PostMapping("/rule/edit")
    public Result<?> ruleEdit(@RequestBody AlarmRules rule) {
        if (rule == null || rule.getId() == null) {
            return Result.error("缺少规则id");
        }
        if (rule.getPoints() == null || rule.getPoints().isEmpty()) {
            return Result.error("请至少配置一个报警条件");
        }
        fillLevelInfo(rule);
        alarmRemoteService.ruleEdit(rule);
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警规则")
    @DeleteMapping("/rule/delete")
    public Result<?> ruleDelete(@RequestParam Long id) {
        alarmRemoteService.ruleDelete(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警规则")
    @PostMapping("/rule/startRule")
    public Result<?> startRule(@RequestParam Long id) {
        alarmRemoteService.ruleStart(id);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警规则")
    @PostMapping("/rule/stopRule")
    public Result<?> stopRule(@RequestParam Long id) {
        alarmRemoteService.ruleStop(id);
        return Result.ok("已停用");
    }

    @ApiOperation("规则列表")
    @GetMapping({"/rules/list", "/rule/list"})
    public Result<List<AlarmRules>> rulesList() {
        return Result.ok(alarmRemoteService.ruleList());
    }

    /* ==================== 类别 / 等级 ==================== */

    @ApiOperation("报警类别列表")
    @GetMapping("/category/list")
    public Result<List<AlarmCategory>> categoryList() {
        return Result.ok(alarmRemoteService.categoryList());
    }

    @ApiOperation("报警等级列表")
    @GetMapping("/level/list")
    public Result<List<AlarmLevel>> levelList() {
        return Result.ok(alarmRemoteService.levelList());
    }

    /* ==================== 报警级别（对齐包头契约） ==================== */

    @ApiOperation("报警级别分页")
    @GetMapping("/level/listPage")
    public Result<IPage<AlarmLevel>> levelListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String alarmLevelName) {
        return Result.ok(alarmRemoteService.levelListPage(alarmLevelName, pageNo, pageSize));
    }

    @ApiOperation("新增报警级别")
    @PostMapping("/level/add")
    public Result<?> levelAdd(@RequestBody AlarmLevel level) {
        if (level == null) {
            return Result.error("参数不能为空");
        }
        level.setId(null);
        alarmRemoteService.levelAdd(level);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警级别")
    @PostMapping("/level/edit")
    public Result<?> levelEdit(@ModelAttribute AlarmLevel level) {
        if (level.getId() == null) {
            return Result.error("缺少id");
        }
        alarmRemoteService.levelEdit(level);
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警级别")
    @DeleteMapping("/level/delete")
    public Result<?> levelDelete(@RequestParam Long id) {
        alarmRemoteService.levelDelete(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警级别")
    @PostMapping("/level/startLevel")
    public Result<?> levelStart(@RequestParam Long id) {
        alarmRemoteService.levelStart(id);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警级别")
    @PostMapping("/level/stopLevel")
    public Result<?> levelStop(@RequestParam Long id) {
        alarmRemoteService.levelStop(id);
        return Result.ok("已停用");
    }

    /* ==================== 报警类别（对齐包头契约） ==================== */

    @ApiOperation("报警类别分页")
    @GetMapping("/category/listPage")
    public Result<IPage<AlarmCategory>> categoryListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String alarmCategoryName) {
        return Result.ok(alarmRemoteService.categoryListPage(alarmCategoryName, pageNo, pageSize));
    }

    @ApiOperation("新增报警类别")
    @PostMapping("/category/add")
    public Result<?> categoryAdd(@RequestBody AlarmCategory category) {
        if (category == null) {
            return Result.error("参数不能为空");
        }
        category.setId(null);
        alarmRemoteService.categoryAdd(category);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警类别")
    @PostMapping("/category/edit")
    public Result<?> categoryEdit(@ModelAttribute AlarmCategory category) {
        if (category.getId() == null) {
            return Result.error("缺少id");
        }
        alarmRemoteService.categoryEdit(category);
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警类别")
    @DeleteMapping("/category/delete")
    public Result<?> categoryDelete(@RequestParam Long id) {
        alarmRemoteService.categoryDelete(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警类别")
    @PostMapping("/category/startCategory")
    public Result<?> categoryStart(@RequestParam Long id) {
        alarmRemoteService.categoryStart(id);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警类别")
    @PostMapping("/category/stopCategory")
    public Result<?> categoryStop(@RequestParam Long id) {
        alarmRemoteService.categoryStop(id);
        return Result.ok("已停用");
    }

    /* ==================== 规则补充（包头契约） ==================== */

    @ApiOperation("规则分页")
    @GetMapping("/rule/listPage")
    public Result<IPage<AlarmRules>> ruleListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String ruleName,
            @RequestParam(required = false) Long alarmLevelId,
            @RequestParam(required = false) String ruleCode) {
        return Result.ok(alarmRemoteService.ruleListPage(ruleName, ruleCode, alarmLevelId, pageNo, pageSize));
    }

    @ApiOperation("规则详情（含点位）")
    @GetMapping("/rule/getDetailById")
    public Result<AlarmRules> ruleDetail(@RequestParam Long id) {
        AlarmRules rule = alarmRemoteService.ruleDetail(id);
        if (rule == null) {
            return Result.error("规则不存在");
        }
        return Result.ok(rule);
    }

    /* ==================== 记录统计（包头契约） ==================== */

    @ApiOperation("按等级统计报警数")
    @GetMapping("/record/levelStatistics")
    public Result<List<Map<String, Object>>> levelStatistics(
            @RequestParam(required = false) Long spaceId,
            @RequestParam(required = false) Long alarmLevelId,
            @RequestParam(required = false) Long alarmCategoryId,
            @RequestParam(required = false) String deviceIds,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        IPage<AlarmRecord> page = alarmRemoteService.recordListPage(spaceId, alarmLevelId, alarmCategoryId, null,
                parseDeviceIds(deviceIds), null, startDate, endDate, 1, AlarmRemoteService.MAX_PAGE_SIZE);
        Map<String, Long> stat = new HashMap<>();
        if (page != null && page.getRecords() != null) {
            for (AlarmRecord r : page.getRecords()) {
                String key = StringUtils.isBlank(r.getAlarmLevelName()) ? "未分级" : r.getAlarmLevelName();
                stat.merge(key, 1L, Long::sum);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, Long> e : stat.entrySet()) {
            Map<String, Object> m = new HashMap<>();
            m.put("alarmLevelName", e.getKey());
            m.put("quantity", e.getValue());
            out.add(m);
        }
        return Result.ok(out);
    }

    /* ==================== 内部方法 ==================== */

    /**
     * 报警级别名称/颜色兜底填充（sgai-alarm 规则新增时也会按 alarmLevelId 覆盖颜色）
     */
    private void fillLevelInfo(AlarmRules rule) {
        if (rule.getAlarmLevelId() == null) {
            return;
        }
        if (StringUtils.isNotBlank(rule.getAlarmLevelName()) && StringUtils.isNotBlank(rule.getAlarmLevelColor())) {
            return;
        }
        AlarmLevel level = alarmRemoteService.levelById(rule.getAlarmLevelId());
        if (level != null) {
            if (StringUtils.isBlank(rule.getAlarmLevelName())) {
                rule.setAlarmLevelName(level.getAlarmLevelName());
            }
            if (StringUtils.isBlank(rule.getAlarmLevelColor())) {
                rule.setAlarmLevelColor(level.getAlarmLevelColor());
            }
        }
    }

    /**
     * deviceIds 可能是逗号分隔的多个 id，这里做格式校验（非法的直接丢弃）
     */
    private String parseDeviceIds(String deviceIds) {
        if (StringUtils.isBlank(deviceIds)) {
            return null;
        }
        List<String> valid = new ArrayList<>();
        for (String s : Arrays.asList(deviceIds.split(","))) {
            if (StringUtils.isNotBlank(s) && StringUtils.isNumeric(s.trim())) {
                valid.add(s.trim());
            }
        }
        return valid.isEmpty() ? null : String.join(",", valid);
    }
}
