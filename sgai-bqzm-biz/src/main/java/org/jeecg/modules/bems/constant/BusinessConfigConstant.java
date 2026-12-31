package org.jeecg.modules.bems.constant;

public class BusinessConfigConstant {

    /**
     * 综合预览-统计-待处理报警（按片区配置，后缀拼片区 id）
     * 例：preview:statistics:pendingAlarm:district:8
     * 取当前用户数据权限范围内（未配置=全部片区）各片区配置值之和；缺配置或非数字按 0 处理
     */
    public static final String PREVIEW_STATISTICS_PENDING_ALARM_DISTRICT_PREFIX = "preview:statistics:pendingAlarm:district:";

    /**
     * 计划"持续验证"全局开关（原为计划级字段 verify_after_execute，2026-09-21 改为全局）。
     * 取值："开启" / "关闭"；**只认"开启"两字**，其它（含"关闭"、空、填错、读取异常）一律按关闭处理。
     */
    public static final String PLAN_VERIFY_ENABLED = "plan:verify:enabled";

    /**
     * 计划"持续验证"延迟分钟数：计划定时执行成功后，延迟 N 分钟复查灯状态并对未达成的补下发（所有计划共用）。
     * 多次验证时，该值同时作为**每轮之间的间隔**。
     * 直接填写数值，格式：3
     */
    public static final String PLAN_VERIFY_DELAY_MINUTES = "plan:verify:delay:minutes";

    /**
     * 计划"持续验证"总轮次（含首次）：直接填写数值，格式：3。
     * 1 = 只验一次（与改造前一致）；>1 时每轮复查并补发，任一轮全部到位则提前结束。
     * 缺省/填错/小于 1 一律按 1 处理。
     */
    public static final String PLAN_VERIFY_TIMES = "plan:verify:times";


}
