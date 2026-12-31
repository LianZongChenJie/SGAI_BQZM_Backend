package org.jeecg.modules.bems.lighting.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.modules.bems.constant.BusinessConfigConstant;
import org.jeecg.modules.bems.lighting.entity.LightingArea;
import org.jeecg.modules.bems.lighting.entity.LightingCircuit;
import org.jeecg.modules.bems.lighting.entity.LightingDistrict;
import org.jeecg.modules.bems.lighting.entity.LightingOperationLog;
import org.jeecg.modules.bems.lighting.service.*;
import org.jeecg.modules.bems.permission.entity.RoleDataPermission;
import org.jeecg.modules.bems.permission.service.RoleDataPermissionService;
import org.jeecg.modules.bems.permission.vo.UserDataScope;
import org.jeecg.modules.bems.lighting.vo.AreaStatisticsVo;
import org.jeecg.modules.bems.lighting.vo.EnergyStatisticsVo;
import org.jeecg.modules.bems.lighting.vo.OnlineStatisticsVo;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 首页概览服务实现
 */
@Service
@AllArgsConstructor
@Slf4j
public class LightingHomeServiceImpl implements ILightingHomeService {

    private final ILightingAreaService areaService;
    private final ILightingCircuitService circuitService;
    private final LightingService lightingService;
    private final ILightingOperationLogService lightingOperationLogService;
    private final IBusinessConfigService businessConfigService;
    private final ILightingDistrictService districtService;
    private final RoleDataPermissionService roleDataPermissionService;

    @Override
    public AreaStatisticsVo getAreaStatistics() {
        AreaStatisticsVo vo = new AreaStatisticsVo();

        // 照明地块：按当前用户数据权限（片区）实时统计
        // 分母 = 权限范围内片区数量（type=1，排除 type=2 区域型记录）
        // 分子 = 其中"下有回路"的片区数（片区 -> 区域 district_id -> 回路 area_id）
        // 覆盖率 = 分子 / 分母 * 100，四舍五入取整；未配置片区权限 = 看全部片区
        Set<Long> allowedDistrictIds = null;
        UserDataScope dataScope = roleDataPermissionService.getCurrentUserDataScope();
        Set<Long> scopeIds = dataScope == null ? null : dataScope.getPermissionIds(RoleDataPermission.TYPE_DISTRICT);
        if (scopeIds != null && !scopeIds.isEmpty()) {
            allowedDistrictIds = scopeIds;
        }
        List<LightingDistrict> districts = districtService.list(
                new LambdaQueryWrapper<LightingDistrict>().eq(LightingDistrict::getType, "1"));
        if (allowedDistrictIds != null) {
            Set<Long> allowed = allowedDistrictIds;
            districts = districts.stream()
                    .filter(d -> allowed.contains(d.getId()))
                    .collect(Collectors.toList());
        }
        long totalDistrict = districts.size();
        Set<Long> districtIds = districts.stream().map(LightingDistrict::getId).collect(Collectors.toSet());
        Set<Long> coveredDistrict = new HashSet<>();
        if (!districtIds.isEmpty()) {
            List<LightingArea> areas = areaService.list(
                    new LambdaQueryWrapper<LightingArea>().in(LightingArea::getDistrictId, districtIds));
            if (!areas.isEmpty()) {
                Map<Long, Long> areaToDistrict = areas.stream()
                        .filter(a -> a.getDistrictId() != null)
                        .collect(Collectors.toMap(LightingArea::getId, LightingArea::getDistrictId, (a, b) -> a));
                Set<Long> areaIds = areaToDistrict.keySet();
                List<LightingCircuit> circuits = circuitService.list(
                        new LambdaQueryWrapper<LightingCircuit>().in(LightingCircuit::getAreaId, areaIds));
                for (LightingCircuit circuit : circuits) {
                    Long districtId = areaToDistrict.get(circuit.getAreaId());
                    if (districtId != null) {
                        coveredDistrict.add(districtId);
                    }
                }
            }
        }
        long coveredDistrictCount = coveredDistrict.size();
        vo.setTotalCount(coveredDistrictCount + "/" + totalDistrict);
        vo.setCoveredCount(coveredDistrictCount);
        vo.setCoverageRate(calcIntegerPercentage(coveredDistrictCount, totalDistrict));

        // 待处理报警：按片区配置求和（当前用户数据权限范围内片区；未配置权限=全部片区）
        // 缺配置/空值/非数字按 0 处理
        long pendingAlarmSum = 0L;
        for (LightingDistrict district : districts) {
            String alarmKey = BusinessConfigConstant.PREVIEW_STATISTICS_PENDING_ALARM_DISTRICT_PREFIX + district.getId();
            String alarmValue = businessConfigService.getValueByKey(alarmKey);
            if (StringUtils.isBlank(alarmValue)) {
                continue;
            }
            try {
                pendingAlarmSum += Long.parseLong(alarmValue.trim());
            } catch (NumberFormatException e) {
                log.warn("【综合预览】待处理报警配置非数字，按 0 处理: key={}, value={}", alarmKey, alarmValue);
            }
        }
        vo.setPendingAlarm(String.valueOf(pendingAlarmSum));
        return vo;
    }

    /**
     * 计算百分比，四舍五入取整（分母为 0 返回 0）
     */
    private BigDecimal calcIntegerPercentage(long part, long total) {
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(part)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP);
    }

    @Override
    public OnlineStatisticsVo getOnlineStatistics() {
        OnlineStatisticsVo vo = new OnlineStatisticsVo();
        List<LightingCircuit> list = circuitService.list();
        long total = list.size();
        long online = list.stream()
                .filter(circuit -> LightingCircuit.COMSTAT_ONLINE.equals(circuit.getComstat()))
                .count();
        long offline = total - online;

        vo.setTotalCount(total);
        vo.setOnlineCount(online);
        vo.setOfflineCount(offline);
        vo.setOnlineRate(calcPercentage(online, total));
        return vo;
    }

    @Override
    public EnergyStatisticsVo getEnergyStatistics() {
        EnergyStatisticsVo vo = new EnergyStatisticsVo();
        List<LightingArea> list = areaService.list();

        // 今日用电：所有地块 todayEnergy 求和
        BigDecimal todayEnergy = list.stream()
                .map(area -> area.getTodayEnergy() != null
                        ? BigDecimal.valueOf(area.getTodayEnergy())
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 昨日用电：暂时用今日的 90% 模拟（实际项目中应从历史能耗表取）
        BigDecimal yesterdayEnergy = todayEnergy.multiply(BigDecimal.valueOf(0.9));

        // 计算环比
        BigDecimal changeRate = BigDecimal.ZERO;
        String trend = "equal";
        if (yesterdayEnergy.compareTo(BigDecimal.ZERO) > 0) {
            changeRate = todayEnergy.subtract(yesterdayEnergy)
                    .divide(yesterdayEnergy, 2, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            if (changeRate.compareTo(BigDecimal.ZERO) > 0) {
                trend = "up";
            } else if (changeRate.compareTo(BigDecimal.ZERO) < 0) {
                trend = "down";
            }
        }

        vo.setTodayEnergy(todayEnergy.setScale(2, RoundingMode.HALF_UP));
        vo.setYesterdayEnergy(yesterdayEnergy.setScale(2, RoundingMode.HALF_UP));
        vo.setChangeRate(changeRate.setScale(1, RoundingMode.HALF_UP));
        vo.setTrend(trend);
        return vo;
    }


    @Override
    public List<LightingArea> getAreaRunStatus(String space) {
        LambdaQueryWrapper<LightingArea> queryWrapper = new LambdaQueryWrapper<LightingArea>()
                .orderByAsc(LightingArea::getSort);
        if (space != null && !space.isEmpty()) {
            queryWrapper.eq(LightingArea::getSpace, space);
        }
        return areaService.list(queryWrapper);
    }

    @Override
    public void openAll() {
        List<LightingArea> list = areaService.list();
        if (list.isEmpty()) {
            return;
        }
        // 记录一键全开主日志
        LightingOperationLog mainLog = new LightingOperationLog();
        mainLog.setLogType(LightingOperationLog.LOG_TYPE_ONE_KEY);
        mainLog.setParentId(null);
        mainLog.setRelType("一键控制");
        mainLog.setRelId(0L);
        mainLog.setName("一键全开");
        mainLog.setOperationTime(LocalDateTime.now());
        mainLog.setOperationType("一键全开");
        mainLog.setOperatorType(LightingOperationLog.OPERATOR_TYPE_MANUAL);
        // 设置操作人
        String operationBy = "照明计划";
        try {
            org.jeecg.common.system.vo.LoginUser sysUser = (org.jeecg.common.system.vo.LoginUser) org.apache.shiro.SecurityUtils.getSubject().getPrincipal();
            if (sysUser != null) {
                operationBy = sysUser.getUsername();
            }
        } catch (Exception e) {
            // 异步场景中SecurityManager不可用，使用默认用户
        }
        mainLog.setOperationBy(operationBy);
        lightingOperationLogService.save(mainLog);

        // 逐个开启区域，挂在主日志下
        for (LightingArea area : list) {
            try {
                areaService.open(area.getId(), mainLog.getId());
            } catch (Exception e) {
                log.error("一键全开-区域[{}]开启失败", area.getAreaName(), e);
            }
        }
    }

    @Override
    public void closeAll() {
        List<LightingArea> list = areaService.list();
        if (list.isEmpty()) {
            return;
        }
        // 记录一键全关主日志
        LightingOperationLog mainLog = new LightingOperationLog();
        mainLog.setLogType(LightingOperationLog.LOG_TYPE_ONE_KEY);
        mainLog.setParentId(null);
        mainLog.setRelType("一键控制");
        mainLog.setRelId(0L);
        mainLog.setName("一键全关");
        mainLog.setOperationTime(LocalDateTime.now());
        mainLog.setOperationType("一键全关");
        mainLog.setOperatorType(LightingOperationLog.OPERATOR_TYPE_MANUAL);
        // 设置操作人
        String operationBy = "照明计划";
        try {
            org.jeecg.common.system.vo.LoginUser sysUser = (org.jeecg.common.system.vo.LoginUser) org.apache.shiro.SecurityUtils.getSubject().getPrincipal();
            if (sysUser != null) {
                operationBy = sysUser.getUsername();
            }
        } catch (Exception e) {
            // 异步场景中SecurityManager不可用，使用默认用户
        }
        mainLog.setOperationBy(operationBy);
        lightingOperationLogService.save(mainLog);

        // 逐个关闭区域，挂在主日志下
        for (LightingArea area : list) {
            try {
                areaService.close(area.getId(), mainLog.getId());
            } catch (Exception e) {
                log.error("一键全关-区域[{}]关闭失败", area.getAreaName(), e);
            }
        }
    }

    private BigDecimal calcPercentage(long part, long total) {
        if (total == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(part)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }
}
