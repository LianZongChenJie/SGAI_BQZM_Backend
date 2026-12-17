package org.jeecg.modules.bems.lighting.util;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 日志限流器：同一 key 在窗口内只放行一次，并累计这期间被抑制的条数。
 * <p>
 * 用于 MQ 状态消息里高频重复的「数据异常 / 未找到回路」类 WARN，避免刷屏：
 * <ul>
 *     <li>首次命中 {@code tryAcquire} 返回 0 —— 立即打印首条；</li>
 *     <li>窗口内同类再次命中返回 -1 —— 只累加计数，不写日志；</li>
 *     <li>窗口到期后首次命中返回此前被抑制的条数 —— 打印一条带累计数的汇总（兼作新窗口首条）。</li>
 * </ul>
 * 纯内存实现（无外部依赖），仅在本实例内计数；key 按「类型 + 网关」区分，数量有限，不需要清理线程。
 */
public final class LightingLogLimiter {

    /** 默认窗口：5 分钟 */
    public static final long DEFAULT_WINDOW_MS = 5 * 60_000L;

    /** key 数量保护上限：正常 key 只有「类型 × 网关」几十个，超过说明 key 设计泄漏，直接清空防内存膨胀 */
    private static final int MAX_KEYS = 4096;

    private static final ConcurrentHashMap<String, State> MAP = new ConcurrentHashMap<>();

    private LightingLogLimiter() {
    }

    private static final class State {
        boolean started;
        long nextNanos;
        long suppressed;
    }

    /**
     * 尝试获取一次打印许可（默认 5 分钟窗口）。
     *
     * @param key 限流键，如 {@code "905-param:154.100"}
     * @return &ge;0：允许打印，值为本窗口内此前被抑制的条数；-1：本次应跳过不打印
     */
    public static long tryAcquire(String key) {
        return tryAcquire(key, DEFAULT_WINDOW_MS);
    }

    /**
     * 尝试获取一次打印许可。
     *
     * @param key      限流键
     * @param windowMs 窗口毫秒数
     * @return &ge;0：允许打印，值为本窗口内此前被抑制的条数；-1：本次应跳过不打印
     */
    public static long tryAcquire(String key, long windowMs) {
        if (MAP.size() >= MAX_KEYS && !MAP.containsKey(key)) {
            MAP.clear();
        }
        State state = MAP.computeIfAbsent(key, k -> new State());
        long now = System.nanoTime();
        synchronized (state) {
            if (state.started && now - state.nextNanos < 0) {
                state.suppressed++;
                return -1;
            }
            long suppressed = state.suppressed;
            state.suppressed = 0;
            state.started = true;
            state.nextNanos = now + windowMs * 1_000_000L;
            return suppressed;
        }
    }
}
