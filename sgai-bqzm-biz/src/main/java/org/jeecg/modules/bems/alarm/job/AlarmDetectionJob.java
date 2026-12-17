package org.jeecg.modules.bems.alarm.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.modules.bems.alarm.constant.AlarmPointCode;
import org.jeecg.modules.bems.alarm.entity.AlarmRulePoint;
import org.jeecg.modules.bems.alarm.entity.AlarmRules;
import org.jeecg.modules.bems.alarm.service.AlarmRemoteService;
import org.jeecg.modules.bems.lighting.entity.LightingArea;
import org.jeecg.modules.bems.lighting.entity.LightingBoxTelemetry;
import org.jeecg.modules.bems.lighting.entity.LightingCircuit;
import org.jeecg.modules.bems.lighting.service.ILightingAreaService;
import org.jeecg.modules.bems.lighting.service.ILightingBoxTelemetryService;
import org.jeecg.modules.bems.lighting.service.ILightingCircuitService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 报警判定定时任务（表驱动）。
 * <p>规则与点位通过 sgai-alarm 服务（Feign）读取，命中后调 sgai-alarm 的 record/addDevice 生成记录
 * （频率窗口由 sgai-alarm 在生成记录时判断，本任务不再重复判定）。</p>
 * <p>取值来源：{@code lighting_circuit} 与 {@code lighting_box_telemetry}（照明业务表，仍在本地）。</p>
 * <p>口径：point_id 是指标编码（见 {@link AlarmPointCode}），op_operator + condition_value 指明比较方式。
 * 指标值为空或为 0 时不参与判定（视为无数据，避免离线被误判成越限）。</p>
 */
@Slf4j
@Component
@AllArgsConstructor
public class AlarmDetectionJob {

    /** 扫描空间：北区公区 */
    private static final String SPACE_BQ = "903";

    /** 电流/电压的合理量程。生产历史里出现过 131351.3、-131351.3 这类脏值，
     * 不过滤会把"电流很小"误判成开路、把"关闭时有电流"误判成粘连。 */
    private static final double CURRENT_MIN = 0d;
    private static final double CURRENT_MAX = 500d;
    private static final double VOLTAGE_MIN = 0d;
    private static final double VOLTAGE_MAX = 300d;

    /** "=" / "!=" 判等容差：采集值常带浮点量化噪声，容差远小于状态量整数间隔，不影响区分 */
    private static final double EQUALS_TOLERANCE = 0.0001d;

    private final AlarmRemoteService alarmRemoteService;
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
        // 启用规则 + 点位（走 sgai-alarm）
        List<AlarmRules> rules = alarmRemoteService.listEnabledRulesWithPoints();
        if (rules == null || rules.isEmpty()) {
            return;
        }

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
        for (AlarmRules rule : rules) {
            List<AlarmRulePoint> points = rule.getPoints();
            if (points == null || points.isEmpty()) {
                continue;
            }
            for (AlarmRulePoint point : points) {
                if (point.getDeviceId() == null || point.getPointId() == null) {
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
                createRecord(rule, point, circuit, area, value, targetName);
                hitCount++;
            }
        }
        if (hitCount > 0) {
            log.info("【报警判定】本轮命中 {} 条（启用规则 {} 条），已提交 sgai-alarm 生成记录",
                    hitCount, rules.size());
        }
    }

    /**
     * 量程外返回 null（等同"本点位无有效数据"，判定时跳过）。
     */
    private Double sanitize(Double v, double min, double max) {
        if (v == null || v <= min || v > max) {
            return null;
        }
        return v;
    }

    private Double metric(LightingCircuit circuit, LightingBoxTelemetry box, Long pointId) {
        if (pointId == null) {
            return null;
        }
        switch (pointId.intValue()) {
            case AlarmPointCode.CURRENT:
                return sanitize(circuit.getElectricCurrent(), CURRENT_MIN, CURRENT_MAX);
            case AlarmPointCode.VOLTAGE:
                return circuit.getVoltage();
            case AlarmPointCode.VOLTAGE_A:
                return box == null ? null : sanitize(box.getVoltageA(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.VOLTAGE_B:
                return box == null ? null : sanitize(box.getVoltageB(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.VOLTAGE_C:
                return box == null ? null : sanitize(box.getVoltageC(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.RATED_CURRENT:
                return circuit.getRatedElectricCurrent();
            case AlarmPointCode.CURRENT_RATIO: {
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
    private Double boxMetric(LightingBoxTelemetry box, Long pointId) {
        if (box == null || pointId == null) {
            return null;
        }
        switch (pointId.intValue()) {
            case AlarmPointCode.VOLTAGE_A:
                return sanitize(box.getVoltageA(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.VOLTAGE_B:
                return sanitize(box.getVoltageB(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.VOLTAGE_C:
                return sanitize(box.getVoltageC(), VOLTAGE_MIN, VOLTAGE_MAX);
            case AlarmPointCode.ACTIVE_POWER:
                return box.getActivePower();
            case AlarmPointCode.POWER_FACTOR:
                return box.getPowerFactor();
            case AlarmPointCode.TOTAL_ENERGY:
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
        String op = normalizeOperator(operator);
        switch (op) {
            case ">":
                return value > condition;
            case ">=":
                return value >= condition;
            case "<":
                return value < condition;
            case "<=":
                return value <= condition;
            case "=":
                // 浮点采集值精确相等几乎不命中，按容差比较（对齐会展 sgai-alarm 改造后的判定口径）
                return Math.abs(value - condition) <= EQUALS_TOLERANCE;
            case "!=":
                return Math.abs(value - condition) > EQUALS_TOLERANCE;
            default:
                log.warn("【报警判定】未知运算符，跳过判定：{}", operator);
                return false;
        }
    }

    /**
     * 归一化比较运算符：去首尾空格、全角转半角、==/=== 归一为 =（兼容不同来源录入的写法）
     */
    private String normalizeOperator(String operator) {
        if (operator == null) {
            return "";
        }
        return operator.trim()
                .replace('＝', '=')
                .replace('＞', '>')
                .replace('＜', '<')
                .replace("≥", ">=")
                .replace("≤", "<=")
                .replace("≠", "!=")
                .replace("===", "=")
                .replace("==", "=");
    }

    /**
     * 生成报警记录：device/rule/point/value 交给 sgai-alarm 组装并落库（内容格式与原先一致）。
     */
    private void createRecord(AlarmRules rule, AlarmRulePoint point,
                              LightingCircuit circuit, LightingArea area, Double value, String targetName) {
        try {
            String deviceName = circuit != null ? circuit.getCircuitName()
                    : (StringUtils.isBlank(targetName) ? String.valueOf(point.getDeviceId()) : targetName);
            Long deviceId = circuit != null ? circuit.getId() : point.getDeviceId();
            Long spaceId = area == null ? null : area.getId();
            String spaceName = area == null ? null : area.getAreaName();

            Map<String, Object> device = new HashMap<>();
            device.put("id", deviceId);
            device.put("deviceName", deviceName);
            device.put("spaceId", spaceId);
            device.put("spaceName", spaceName);

            Map<String, Object> ruleMap = new HashMap<>();
            ruleMap.put("id", rule.getId());
            ruleMap.put("ruleCode", rule.getRuleCode());
            ruleMap.put("ruleName", rule.getRuleName());
            ruleMap.put("alarmCategoryId", rule.getAlarmCategoryId());
            ruleMap.put("alarmCategoryName", rule.getAlarmCategoryName());
            ruleMap.put("alarmLevelId", rule.getAlarmLevelId());
            ruleMap.put("alarmLevelName", rule.getAlarmLevelName());
            ruleMap.put("alarmLevelColor", rule.getAlarmLevelColor());
            ruleMap.put("frequency", rule.getFrequency());
            ruleMap.put("frequencyUnit", rule.getFrequencyUnit());
            ruleMap.put("pointType", rule.getPointType());

            String pointName = point.getPointName();
            if (StringUtils.isBlank(pointName)) {
                pointName = AlarmPointCode.nameOf(point.getPointId());
            }
            if (StringUtils.isBlank(pointName)) {
                pointName = String.valueOf(point.getPointId());
            }
            Map<String, Object> pointMap = new HashMap<>();
            pointMap.put("id", point.getId());
            pointMap.put("alarmRuleId", point.getAlarmRuleId());
            pointMap.put("deviceId", point.getDeviceId());
            pointMap.put("deviceName", point.getDeviceName());
            pointMap.put("pointId", point.getPointId());
            pointMap.put("pointName", pointName);
            pointMap.put("timeGranularity", point.getTimeGranularity());
            pointMap.put("operator", point.getOperator());
            pointMap.put("conditionValue", point.getConditionValue());
            pointMap.put("targetType", point.getTargetType());
            pointMap.put("requireStatus", point.getRequireStatus());

            Map<String, Object> body = new HashMap<>();
            body.put("device", device);
            body.put("rule", ruleMap);
            body.put("point", pointMap);
            body.put("value", String.valueOf(value));

            alarmRemoteService.recordAddDevice(body);
        } catch (Exception e) {
            log.error("【报警判定】生成报警记录失败，规则id：{}，点位id：{}，值：{}", rule.getId(), point.getId(), value, e);
        }
    }
}
