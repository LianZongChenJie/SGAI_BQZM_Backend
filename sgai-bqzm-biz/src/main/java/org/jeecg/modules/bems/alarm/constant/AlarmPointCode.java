package org.jeecg.modules.bems.alarm.constant;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 照明报警指标编码。
 * <p>alarm_rule_point.point_id 为 BIGINT（兼容 sgai-alarm 的 Long 类型），
 * 用下列编码表示照明要判定的指标；中文名称仍存 point_name 用于展示。</p>
 */
public final class AlarmPointCode {

    /** 电流（回路 electric_current） */
    public static final int CURRENT = 1;
    /** 负载率（current / rated_current * 100，%） */
    public static final int CURRENT_RATIO = 2;
    /** A 相电压 */
    public static final int VOLTAGE_A = 3;
    /** B 相电压 */
    public static final int VOLTAGE_B = 4;
    /** C 相电压 */
    public static final int VOLTAGE_C = 5;
    /** 有功功率 */
    public static final int ACTIVE_POWER = 6;
    /** 功率因数 */
    public static final int POWER_FACTOR = 7;
    /** 累计电量 */
    public static final int TOTAL_ENERGY = 8;
    /** 回路电压（界面未开放） */
    public static final int VOLTAGE = 9;
    /** 额定电流（界面未开放） */
    public static final int RATED_CURRENT = 10;

    private static final Map<Long, String> NAMES;

    static {
        Map<Long, String> names = new HashMap<>();
        names.put((long) CURRENT, "电流");
        names.put((long) CURRENT_RATIO, "负载率");
        names.put((long) VOLTAGE_A, "A 相电压");
        names.put((long) VOLTAGE_B, "B 相电压");
        names.put((long) VOLTAGE_C, "C 相电压");
        names.put((long) ACTIVE_POWER, "有功功率");
        names.put((long) POWER_FACTOR, "功率因数");
        names.put((long) TOTAL_ENERGY, "累计电量");
        names.put((long) VOLTAGE, "回路电压");
        names.put((long) RATED_CURRENT, "额定电流");
        NAMES = Collections.unmodifiableMap(names);
    }

    private AlarmPointCode() {
    }

    /**
     * 指标编码对应的中文名称，未知编码返回 null
     */
    public static String nameOf(Long code) {
        return code == null ? null : NAMES.get(code);
    }
}
