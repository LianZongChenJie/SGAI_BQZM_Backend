package org.jeecg.modules.bems.alarm.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import org.jeecg.modules.bems.alarm.mapper.AlarmCategoryMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmLevelMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmRecordMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmRulePointMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmRulesMapper;
import org.jeecg.modules.bems.alarm.service.AlarmEventService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 报警管理（记录 / 规则 / 类别 / 等级）。
 * <p>接口契约与北区照明前端 alarmManagement.api.ts 对齐，前端无需改动。</p>
 */
@Api(tags = "报警管理")
@Slf4j
@RestController
@RequestMapping("/bems/alarm")
@AllArgsConstructor
public class AlarmController {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AlarmRecordMapper recordMapper;
    private final AlarmRulesMapper rulesMapper;
    private final AlarmRulePointMapper rulePointMapper;
    private final AlarmLevelMapper levelMapper;
    private final AlarmCategoryMapper categoryMapper;
    private final AlarmEventService eventService;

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
        LambdaQueryWrapper<AlarmRecord> wrapper = new LambdaQueryWrapper<AlarmRecord>()
                .eq(spaceId != null, AlarmRecord::getSpaceId, spaceId)
                .eq(alarmLevelId != null, AlarmRecord::getAlarmLevelId, alarmLevelId)
                .eq(alarmCategoryId != null, AlarmRecord::getAlarmCategoryId, alarmCategoryId)
                .eq(StringUtils.isNotBlank(alarmStatus), AlarmRecord::getAlarmStatus, alarmStatus)
                .eq(alarmRulePointId != null, AlarmRecord::getAlarmRulePointId, alarmRulePointId)
                .ge(StringUtils.isNotBlank(startDateTime), AlarmRecord::getAlarmTime, parse(startDateTime))
                .le(StringUtils.isNotBlank(endDateTime), AlarmRecord::getAlarmTime, parse(endDateTime))
                .orderByDesc(AlarmRecord::getAlarmTime);
        if (StringUtils.isNotBlank(deviceIds)) {
            List<Long> ids = new ArrayList<>();
            for (String s : Arrays.asList(deviceIds.split(","))) {
                if (StringUtils.isNotBlank(s)) {
                    try {
                        ids.add(Long.parseLong(s.trim()));
                    } catch (NumberFormatException ignore) {
                        // 忽略非法 id
                    }
                }
            }
            if (!ids.isEmpty()) {
                wrapper.in(AlarmRecord::getDeviceId, ids);
            }
        }
        return Result.ok(recordMapper.selectPage(new Page<>(pageNo, pageSize), wrapper));
    }

    @ApiOperation("关闭报警")
    @PostMapping("/record/elimination")
    public Result<?> elimination(@RequestParam Long id) {
        AlarmRecord update = new AlarmRecord();
        update.setId(id);
        update.setAlarmStatus(AlarmRecord.ALARM_STATUS_TREATED);
        recordMapper.updateById(update);
        return Result.ok("已关闭");
    }

    @ApiOperation("批量关闭报警")
    @PostMapping("/record/eliminations")
    public Result<?> eliminations(@RequestBody List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.ok("无需处理");
        }
        for (Long id : ids) {
            AlarmRecord update = new AlarmRecord();
            update.setId(id);
            update.setAlarmStatus(AlarmRecord.ALARM_STATUS_TREATED);
            recordMapper.updateById(update);
        }
        return Result.ok("已关闭 " + ids.size() + " 条");
    }

    @ApiOperation("转事件工单")
    @PostMapping("/record/transferEvent")
    public Result<?> transferEvent(@RequestBody Map<String, Object> body) {
        Object recordIdValue = body.get("recordId");
        if (recordIdValue == null) {
            return Result.error("缺少报警记录id");
        }
        Long recordId = Long.valueOf(String.valueOf(recordIdValue));
        AlarmRecord record = recordMapper.selectById(recordId);
        if (record == null) {
            return Result.error("告警记录不存在");
        }
        Map<String, Object> businessData = new HashMap<>();
        businessData.put("contractPeople", body.get("contractPeople"));
        businessData.put("contractPhone", body.get("contractPhone"));
        businessData.put("spaceId", body.get("spaceId"));
        businessData.put("address", body.get("address"));
        businessData.put("spaceName", body.get("spaceName"));
        businessData.put("description", body.get("description") != null ? body.get("description") : record.getAlarmContent());
        String eventId = eventService.createEvent(businessData);
        if (StringUtils.isBlank(eventId)) {
            return Result.error("工单系统未配置或调用失败");
        }
        AlarmRecord update = new AlarmRecord();
        update.setId(recordId);
        update.setEventId(eventId);
        update.setAlarmStatus(AlarmRecord.ALARM_STATUS_EVENT);
        update.setTransferEventTime(LocalDateTime.now());
        recordMapper.updateById(update);
        return Result.ok(eventId);
    }

    @ApiOperation("重试（把报警重置为未处理）")
    @GetMapping("/record/test")
    public Result<?> retry(@RequestParam Long id) {
        AlarmRecord update = new AlarmRecord();
        update.setId(id);
        update.setAlarmStatus(AlarmRecord.ALARM_STATUS_UNTREATED);
        recordMapper.updateById(update);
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
        rule.setPoints(null);
        fillLevelInfo(rule);
        if (StringUtils.isBlank(rule.getEnabledStatus())) {
            rule.setEnabledStatus(AlarmRules.ENABLED_STATUS_ENABLE);
        }
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());
        rulesMapper.insert(rule);
        savePoints(rule.getId(), points);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警规则（含点位）")
    @PostMapping("/rule/edit")
    public Result<?> ruleEdit(@RequestBody AlarmRules rule) {
        if (rule == null || rule.getId() == null) {
            return Result.error("缺少规则id");
        }
        List<AlarmRulePoint> points = rule.getPoints();
        rule.setPoints(null);
        fillLevelInfo(rule);
        rule.setUpdateTime(LocalDateTime.now());
        rulesMapper.updateById(rule);
        if (points != null) {
            rulePointMapper.delete(new LambdaQueryWrapper<AlarmRulePoint>()
                    .eq(AlarmRulePoint::getAlarmRuleId, rule.getId()));
            savePoints(rule.getId(), points);
        }
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警规则")
    @DeleteMapping("/rule/delete")
    public Result<?> ruleDelete(@RequestParam Long id) {
        rulePointMapper.delete(new LambdaQueryWrapper<AlarmRulePoint>()
                .eq(AlarmRulePoint::getAlarmRuleId, id));
        rulesMapper.deleteById(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警规则")
    @PostMapping("/rule/startRule")
    public Result<?> startRule(@RequestParam Long id) {
        AlarmRules update = new AlarmRules();
        update.setId(id);
        update.setEnabledStatus(AlarmRules.ENABLED_STATUS_ENABLE);
        rulesMapper.updateById(update);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警规则")
    @PostMapping("/rule/stopRule")
    public Result<?> stopRule(@RequestParam Long id) {
        AlarmRules update = new AlarmRules();
        update.setId(id);
        update.setEnabledStatus(AlarmRules.ENABLED_STATUS_DISABLE);
        rulesMapper.updateById(update);
        return Result.ok("已停用");
    }

    @ApiOperation("规则列表")
    @GetMapping({"/rules/list", "/rule/list"})
    public Result<List<AlarmRules>> rulesList() {
        List<AlarmRules> list = rulesMapper.selectList(new LambdaQueryWrapper<AlarmRules>()
                .orderByDesc(AlarmRules::getCreateTime));
        return Result.ok(list == null ? new ArrayList<>() : list);
    }

    /* ==================== 类别 / 等级 ==================== */

    @ApiOperation("报警类别列表")
    @GetMapping("/category/list")
    public Result<List<AlarmCategory>> categoryList() {
        List<AlarmCategory> list = categoryMapper.selectList(new LambdaQueryWrapper<AlarmCategory>()
                .orderByAsc(AlarmCategory::getSortNo));
        return Result.ok(list == null ? new ArrayList<>() : list);
    }

    @ApiOperation("报警等级列表")
    @GetMapping("/level/list")
    public Result<List<AlarmLevel>> levelList() {
        List<AlarmLevel> list = levelMapper.selectList(new LambdaQueryWrapper<AlarmLevel>()
                .orderByAsc(AlarmLevel::getSortNo));
        return Result.ok(list == null ? new ArrayList<>() : list);
    }

    /* ==================== 报警级别（对齐包头契约） ==================== */

    @ApiOperation("报警级别分页")
    @GetMapping("/level/listPage")
    public Result<IPage<AlarmLevel>> levelListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String alarmLevelName) {
        return Result.ok(levelMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<AlarmLevel>()
                        .like(StringUtils.isNotBlank(alarmLevelName), AlarmLevel::getAlarmLevelName, alarmLevelName)
                        .orderByAsc(AlarmLevel::getSortNo)));
    }

    @ApiOperation("新增报警级别")
    @PostMapping("/level/add")
    public Result<?> levelAdd(@RequestBody AlarmLevel level) {
        level.setId(null);
        if (StringUtils.isBlank(level.getStatus())) {
            level.setStatus(AlarmLevel.STATUS_ENABLE);
        }
        level.setCreateTime(LocalDateTime.now());
        levelMapper.insert(level);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警级别")
    @PostMapping("/level/edit")
    public Result<?> levelEdit(@ModelAttribute AlarmLevel level) {
        if (level.getId() == null) {
            return Result.error("缺少id");
        }
        level.setUpdateTime(LocalDateTime.now());
        levelMapper.updateById(level);
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警级别")
    @DeleteMapping("/level/delete")
    public Result<?> levelDelete(@RequestParam Long id) {
        levelMapper.deleteById(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警级别")
    @PostMapping("/level/startLevel")
    public Result<?> levelStart(@RequestParam Long id) {
        AlarmLevel level = new AlarmLevel();
        level.setId(id);
        level.setStatus(AlarmLevel.STATUS_ENABLE);
        levelMapper.updateById(level);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警级别")
    @PostMapping("/level/stopLevel")
    public Result<?> levelStop(@RequestParam Long id) {
        AlarmLevel level = new AlarmLevel();
        level.setId(id);
        level.setStatus(AlarmLevel.STATUS_DISABLE);
        levelMapper.updateById(level);
        return Result.ok("已停用");
    }

    /* ==================== 报警类别（对齐包头契约） ==================== */

    @ApiOperation("报警类别分页")
    @GetMapping("/category/listPage")
    public Result<IPage<AlarmCategory>> categoryListPage(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String alarmCategoryName) {
        return Result.ok(categoryMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<AlarmCategory>()
                        .like(StringUtils.isNotBlank(alarmCategoryName), AlarmCategory::getAlarmCategoryName, alarmCategoryName)
                        .orderByAsc(AlarmCategory::getSortNo)));
    }

    @ApiOperation("新增报警类别")
    @PostMapping("/category/add")
    public Result<?> categoryAdd(@RequestBody AlarmCategory category) {
        category.setId(null);
        if (StringUtils.isBlank(category.getStatus())) {
            category.setStatus(AlarmCategory.STATUS_ENABLE);
        }
        category.setCreateTime(LocalDateTime.now());
        categoryMapper.insert(category);
        return Result.ok("保存成功");
    }

    @ApiOperation("编辑报警类别")
    @PostMapping("/category/edit")
    public Result<?> categoryEdit(@ModelAttribute AlarmCategory category) {
        if (category.getId() == null) {
            return Result.error("缺少id");
        }
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(category);
        return Result.ok("保存成功");
    }

    @ApiOperation("删除报警类别")
    @DeleteMapping("/category/delete")
    public Result<?> categoryDelete(@RequestParam Long id) {
        categoryMapper.deleteById(id);
        return Result.ok("删除成功");
    }

    @ApiOperation("启用报警类别")
    @PostMapping("/category/startCategory")
    public Result<?> categoryStart(@RequestParam Long id) {
        AlarmCategory category = new AlarmCategory();
        category.setId(id);
        category.setStatus(AlarmCategory.STATUS_ENABLE);
        categoryMapper.updateById(category);
        return Result.ok("已启用");
    }

    @ApiOperation("停用报警类别")
    @PostMapping("/category/stopCategory")
    public Result<?> categoryStop(@RequestParam Long id) {
        AlarmCategory category = new AlarmCategory();
        category.setId(id);
        category.setStatus(AlarmCategory.STATUS_DISABLE);
        categoryMapper.updateById(category);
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
        return Result.ok(rulesMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<AlarmRules>()
                        .like(StringUtils.isNotBlank(ruleName), AlarmRules::getRuleName, ruleName)
                        .eq(alarmLevelId != null, AlarmRules::getAlarmLevelId, alarmLevelId)
                        .like(StringUtils.isNotBlank(ruleCode), AlarmRules::getRuleCode, ruleCode)
                        .orderByDesc(AlarmRules::getCreateTime)));
    }

    @ApiOperation("规则详情（含点位）")
    @GetMapping("/rule/getDetailById")
    public Result<AlarmRules> ruleDetail(@RequestParam Long id) {
        AlarmRules rule = rulesMapper.selectById(id);
        if (rule == null) {
            return Result.error("规则不存在");
        }
        rule.setPoints(rulePointMapper.selectList(new LambdaQueryWrapper<AlarmRulePoint>()
                .eq(AlarmRulePoint::getAlarmRuleId, id)));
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
        LambdaQueryWrapper<AlarmRecord> wrapper = new LambdaQueryWrapper<AlarmRecord>()
                .select(AlarmRecord::getAlarmLevelName)
                .eq(spaceId != null, AlarmRecord::getSpaceId, spaceId)
                .eq(alarmLevelId != null, AlarmRecord::getAlarmLevelId, alarmLevelId)
                .eq(alarmCategoryId != null, AlarmRecord::getAlarmCategoryId, alarmCategoryId)
                .ge(StringUtils.isNotBlank(startDate), AlarmRecord::getAlarmTime, parse(startDate))
                .le(StringUtils.isNotBlank(endDate), AlarmRecord::getAlarmTime, parse(endDate));
        if (StringUtils.isNotBlank(deviceIds)) {
            List<Long> ids = new ArrayList<>();
            for (String s : Arrays.asList(deviceIds.split(","))) {
                if (StringUtils.isBlank(s)) {
                    continue;
                }
                try {
                    ids.add(Long.parseLong(s.trim()));
                } catch (NumberFormatException ignore) {
                    // 忽略非法 id
                }
            }
            if (!ids.isEmpty()) {
                wrapper.in(AlarmRecord::getDeviceId, ids);
            }
        }
        List<AlarmRecord> all = recordMapper.selectList(wrapper);
        Map<String, Long> stat = new HashMap<>();
        for (AlarmRecord r : all) {
            String key = StringUtils.isBlank(r.getAlarmLevelName()) ? "未分级" : r.getAlarmLevelName();
            stat.merge(key, 1L, Long::sum);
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

    private void savePoints(Long ruleId, List<AlarmRulePoint> points) {
        for (AlarmRulePoint point : points) {
            point.setId(null);
            point.setAlarmRuleId(ruleId);
            point.setCreateTime(LocalDateTime.now());
            rulePointMapper.insert(point);
        }
    }

    private void fillLevelInfo(AlarmRules rule) {
        if (rule.getAlarmLevelId() == null) {
            return;
        }
        AlarmLevel level = levelMapper.selectById(rule.getAlarmLevelId());
        if (level != null) {
            if (StringUtils.isBlank(rule.getAlarmLevelName())) {
                rule.setAlarmLevelName(level.getAlarmLevelName());
            }
            if (StringUtils.isBlank(rule.getAlarmLevelColor())) {
                rule.setAlarmLevelColor(level.getAlarmLevelColor());
            }
        }
    }

    private LocalDateTime parse(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), DTF);
        } catch (Exception e) {
            log.warn("时间解析失败：{}", text);
            return null;
        }
    }
}
