package org.jeecg.modules.bems.alarm.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.modules.bems.alarm.entity.AlarmRecord;
import org.jeecg.modules.bems.alarm.entity.AlarmRulePoint;
import org.jeecg.modules.bems.alarm.entity.AlarmRules;
import org.jeecg.modules.bems.alarm.mapper.AlarmRecordMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmRulePointMapper;
import org.jeecg.modules.bems.alarm.mapper.AlarmRulesMapper;
import org.jeecg.modules.bems.lighting.entity.LightingArea;
import org.jeecg.modules.bems.lighting.entity.LightingBoxTelemetry;
import org.jeecg.modules.bems.lighting.entity.LightingCircuit;
import org.jeecg.modules.bems.lighting.service.ILightingAreaService;
import org.jeecg.modules.bems.lighting.service.ILightingBoxTelemetryService;
import org.jeecg.modules.bems.lighting.service.ILightingCircuitService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 报警判定定时任务（表驱动）。
 * <p>数据来源：{@code alarm_rules} + {@code alarm_rule_point}（规则与阈值都在表里）；
 * 取值来源：{@code lighting_circuit} 与 {@code lighting_box_telemetry}。</p>
 * <p>口径：point_id 指明要判的指标，op_operator + condition_value 指明比较方式。
 * 指标值为空或为 0 时不参与判定（视为无数据，避免离线被误判成越限）。</p>
 */
@Slf4j
@Component
@AllArgsConstructor
public class AlarmDetectionJob {

    /** 扫描空间：北区公区 */
    private static final String SPACE_BQ = "903";

    private final AlarmRulesMapper rulesMapper;
    private final AlarmRulePointMapper rulePointMapper;
    private final AlarmRecordMapper recordMapper;
    private final ILightingCircuitService circuitService;
    private final ILightingAreaService areaService;
    private final ILightingBoxTelemetryService boxTelemetryService;

    @Scheduled(cron = "0 * * * * ?")
    public void runDetection() {
        try {
            detect();
        } catch (Exception e) {
            log.error("【报警判定】定时任务异常", e);
        }
    }

    private void detect() {
        List<AlarmRules> rules = rulesMapper.selectList(new LambdaQueryWrapper<AlarmRules>()
                .eq(AlarmRules::getEnabledStatus, AlarmRules.ENABLED_STATUS_ENABLE));
        if (rules == null || rules.isEmpty()) {
            return;
        }
        List<AlarmRulePoint> points = rulePointMapper.selectList(new LambdaQueryWrapper<AlarmRulePoint>()
                .in(AlarmRulePoint::getAlarmRuleId,
                        rules.stream().map(AlarmRules::getId).collect(Collectors.toList())));
        if (points == null || points.isEmpty()) {
            return;
        }
        Map<Long, AlarmRules> ruleMap = rules.stream()
                .collect(Collectors.toMap(AlarmRules::getId, Function.identity(), (a, b) -> a));
        Map<Long, List<AlarmRulePoint>> pointMap = points.stream()
                .filter(p -> p.getAlarmRuleId() != null)
                .collect(Collectors.groupingBy(AlarmRulePoint::getAlarmRuleId));

        List<LightingArea> areas = areaService.list(new LambdaQueryWrapper<LightingArea>()
                .eq(LightingArea::getSpace, SPACE_BQ));
        if (areas == null || areas.isEmpty()) {
            return;
        }
        Map<Long, LightingArea> areaMap = areas.stream()
                .collect(Collectors.toMap(LightingArea::getId, Function.identity(), (a, b) -> a));
        List<LightingCircuit> circuits = circuitService.list(new LambdaQueryWrapper<LightingCircuit>()
                .in(LightingCircuit::getAreaId, areaMap.keySet()));
        if (circuits == null || circuits.isEmpty()) {
            return;
        }
        Map<Long, LightingCircuit> circuitMap = circuits.stream()
                .collect(Collectors.toMap(LightingCircuit::getId, Function.identity(), (a, b) -> a));
        Map<Long, LightingBoxTelemetry> boxMap = new HashMap<>();
        List<LightingBoxTelemetry> boxes = boxTelemetryService.list(new LambdaQueryWrapper<LightingBoxTelemetry>()
                .in(LightingBoxTelemetry::getAreaId, areaMap.keySet()));
        if (boxes != null) {
            boxMap = boxes.stream()
                    .collect(Collectors.toMap(LightingBoxTelemetry::getAreaId, Function.identity(), (a, b) -> a));
        }
        // 按主键索引，供 target_type=box 的点位取值（一个箱一条记录，避免同一箱被多条回路重复报警）
        Map<Long, LightingBoxTelemetry> boxByIdMap = new HashMap<>();
        if (boxes != null) {
            boxByIdMap = boxes.stream()
                    .collect(Collectors.toMap(LightingBoxTelemetry::getId, Function.identity(), (a, b) -> a));
        }

        int hitCount = 0;
        for (Map.Entry<Long, List<AlarmRulePoint>> entry : pointMap.entrySet()) {
            AlarmRules rule = ruleMap.get(entry.getKey());
            if (rule == null) {
                continue;
            }
            for (AlarmRulePoint point : entry.getValue()) {
                if (point.getDeviceId() == null || StringUtils.isBlank(point.getPointId())) {
                    continue;
                }
                String targetType = StringUtils.isBlank(point.getTargetType()) ? "circuit" : point.getTargetType();
                Double value;
                LightingCircuit circuit = null;
                LightingArea area;
                String targetName = point.getDeviceName();
                if ("box".equals(targetType)) {
                    LightingBoxTelemetry box = boxByIdMap.get(point.getDeviceId());
                    if (box == null) {
                        continue;
                    }
                    value = boxMetric(box, point.getPointId());
                    area = areaMap.get(box.getAreaId());
                    if (StringUtils.isBlank(targetName)) {
                        targetName = box.getAreaName();
                    }
                } else {
                    circuit = circuitMap.get(point.getDeviceId());
                    if (circuit == null) {
                        continue;
                    }
                    // 状态前提：配置了就必须匹配。用于避免"关灯=电流为0"被判成开路这类误报
                    String requireStatus = point.getRequireStatus();
                    if (StringUtils.isNotBlank(requireStatus)) {
                        boolean isOn = LightingCircuit.STATUS_ON.equals(circuit.getStatus());
                        if ("ON".equals(requireStatus) && !isOn) {
                            continue;
                        }
                        if ("OFF".equals(requireStatus) && isOn) {
                            continue;
                        }
                    }
                    value = metric(circuit, boxMap.get(circuit.getAreaId()), point.getPointId());
                    area = areaMap.get(circuit.getAreaId());
                }
                if (value == null || value == 0d) {
                    continue;
                }
                if (!compare(value, point.getOperator(), point.getConditionValue())) {
                    continue;
                }
                if (existsInFrequencyWindow(rule, point)) {
                    continue;
                }
                createRecord(rule, point, circuit, area, value, targetName);
                hitCount++;
            }
        }
        if (hitCount > 0) {
            log.info("【报警判定】本轮新增报警 {} 条（启用规则 {} 条，点位 {} 条）",
                    hitCount, rules.size(), points.size());
        }
    }

    /**
     * 读取指标值。指标名为空或无数据时返回 null。
     */
    /**
     * 电流/电压的合理量程。生产历史里出现过 131351.3、-131351.3 这类脏值，
     * 不过滤会把"电流很小"误判成开路、把"关闭时有电流"误判成粘连。
     */
    private static final double CURRENT_MIN = 0d;
    private static final double CURRENT_MAX = 500d;
    private static final double VOLTAGE_MIN = 0d;
    private static final double VOLTAGE_MAX = 300d;

    /**
     * 量程外返回 null（等同"本点位无有效数据"，判定时跳过）。
     */
    private Double sanitize(Double v, double min, double max) {
        if (v == null || v <= min || v > max) {
            return null;
        }
        return v;
    }

    private Double metric(LightingCircuit circuit, LightingBoxTelemetry box, String pointId) {
        switch (pointId) {
            case "current":
                return sanitize(circuit.getElectricCurrent(), CURRENT_MIN, CURRENT_MAX);
            case "voltage":
                return circuit.getVoltage();
            case "voltage_a":
                return box == null ? null : sanitize(box.getVoltageA(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "voltage_b":
                return box == null ? null : sanitize(box.getVoltageB(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "voltage_c":
                return box == null ? null : sanitize(box.getVoltageC(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "rated_current":
                return circuit.getRatedElectricCurrent();
            case "current_ratio": {
                Double current = circuit.getElectricCurrent();
                Double rated = circuit.getRatedElectricCurrent();
                if (current == null || rated == null || rated == 0d) {
                    return null;
                }
                return current / rated * 100d;
            }
            default:
                return null;
        }
    }

    /**
     * 电箱级指标（target_type=box）：电压取箱遥测，不再依赖回路。
     */
    private Double boxMetric(LightingBoxTelemetry box, String pointId) {
        if (box == null) {
            return null;
        }
        switch (pointId) {
            case "voltage_a":
                return sanitize(box.getVoltageA(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "voltage_b":
                return sanitize(box.getVoltageB(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "voltage_c":
                return sanitize(box.getVoltageC(), VOLTAGE_MIN, VOLTAGE_MAX);
            case "active_power":
                return box.getActivePower();
            case "power_factor":
                return box.getPowerFactor();
            case "total_energy":
                return box.getTotalEnergy();
            default:
                return null;
        }
    }

    private boolean compare(double value, String operator, String conditionValue) {
        if (StringUtils.isBlank(operator) || StringUtils.isBlank(conditionValue)) {
            return false;
        }
        double condition;
        try {
            condition = Double.parseDouble(conditionValue.trim());
        } catch (NumberFormatException e) {
            log.warn("【报警判定】阈值非法：{}", conditionValue);
            return false;
        }
        switch (operator) {
            case ">":
                return value > condition;
            case ">=":
                return value >= condition;
            case "<":
                return value < condition;
            case "<=":
                return value <= condition;
            case "=":
                return value == condition;
            case "!=":
                return value != condition;
            default:
                return false;
        }
    }

    /**
     * 频率控制：同一规则点位在频率窗口内已存在记录则不再生成。
     */
    private boolean existsInFrequencyWindow(AlarmRules rule, AlarmRulePoint point) {
        Integer frequency = rule.getFrequency();
        String unit = rule.getFrequencyUnit();
        if (frequency == null || StringUtils.isBlank(unit)) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from;
        switch (unit) {
            case "s":
                from = now.minusSeconds(frequency);
                break;
            case "m":
                from = now.minusMinutes(frequency);
                break;
            case "h":
                from = now.minusHours(frequency);
                break;
            case "d":
                from = now.minusDays(frequency);
                break;
            default:
                return false;
        }
        Long count = recordMapper.selectCount(new LambdaQueryWrapper<AlarmRecord>()
                .eq(AlarmRecord::getAlarmRulePointId, point.getId())
                .gt(AlarmRecord::getAlarmTime, from));
        return count != null && count > 0;
    }

    private void createRecord(AlarmRules rule, AlarmRulePoint point,
                              LightingCircuit circuit, LightingArea area, Double value, String targetName) {
        String categoryName = rule.getAlarmCategoryName() == null ? "" : rule.getAlarmCategoryName();
        String deviceName = circuit != null ? circuit.getCircuitName()
                : (StringUtils.isBlank(targetName) ? String.valueOf(point.getDeviceId()) : targetName);
        Long deviceId = circuit != null ? circuit.getId() : point.getDeviceId();
        Long spaceId = circuit != null ? circuit.getAreaId() : (area == null ? null : area.getId());
        String content = String.format("%s,%s,%s,%s，条件：%s，阈值：%s，异常值：%s",
                deviceName,
                point.getPointName() == null ? point.getPointId() : point.getPointName(),
                area == null ? "" : area.getAreaName(),
                categoryName,
                point.getOperator(),
                point.getConditionValue(),
                value);
        AlarmRecord record = new AlarmRecord();
        record.setAlarmRuleId(rule.getId());
        record.setAlarmRulePointId(point.getId());
        record.setDeviceId(deviceId);
        record.setDeviceName(deviceName);
        record.setSpaceId(spaceId);
        record.setSpaceName(area == null ? null : area.getAreaName());
        record.setAlarmContent(content);
        record.setAlarmTime(LocalDateTime.now());
        record.setAlarmCategoryId(rule.getAlarmCategoryId());
        record.setAlarmCategoryName(rule.getAlarmCategoryName());
        record.setAlarmLevelId(rule.getAlarmLevelId());
        record.setAlarmLevelName(rule.getAlarmLevelName());
        record.setAlarmLevelColor(rule.getAlarmLevelColor());
        record.setPointId(point.getPointId());
        record.setPointName(point.getPointName());
        record.setTimeGranularity(point.getTimeGranularity());
        record.setAlarmValue(String.valueOf(value));
        record.setConditionValue(point.getConditionValue());
        record.setOperator(point.getOperator());
        record.setAlarmStatus(AlarmRecord.ALARM_STATUS_UNTREATED);
        record.setCreateTime(LocalDateTime.now());
        recordMapper.insert(record);
    }
}
