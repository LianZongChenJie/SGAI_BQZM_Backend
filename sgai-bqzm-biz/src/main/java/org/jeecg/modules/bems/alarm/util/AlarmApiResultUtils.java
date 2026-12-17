package org.jeecg.modules.bems.alarm.util;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * sgai-alarm 返回结果解析工具。
 * <p>sgai-alarm 统一返回 Result 结构（success/code/message/result），此处负责提取 result 部分并反序列化为实体。</p>
 */
@Slf4j
public final class AlarmApiResultUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
            .setSerializationInclusion(JsonInclude.Include.ALWAYS);

    private AlarmApiResultUtils() {
    }

    /**
     * 将实体/对象转换为 Map，用于作为 Feign 请求体（避免 api 模块依赖 biz 实体）。
     */
    public static Map<String, Object> toMap(Object obj) {
        if (obj == null) {
            return Collections.emptyMap();
        }
        return MAPPER.convertValue(obj, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 解析结果中的单个对象。
     */
    public static <T> T toObject(String json, Class<T> clazz) {
        JsonNode result = resultNode(json);
        if (result == null || result.isNull()) {
            return null;
        }
        return MAPPER.convertValue(result, clazz);
    }

    /**
     * 解析结果中的列表（针对 result 直接为数组的接口，如 list）。
     */
    public static <T> List<T> toList(String json, Class<T> clazz) {
        JsonNode result = resultNode(json);
        return readList(result, clazz);
    }

    /**
     * 解析结果中的分页数据，兼容远端 IPage JSON 结构（records/total/...）。
     */
    public static <T> IPage<T> toPage(String json, Class<T> clazz, long current, long size) {
        Page<T> page = new Page<>(current, size);
        JsonNode result = resultNode(json);
        if (result == null || result.isNull()) {
            page.setRecords(Collections.emptyList());
            page.setTotal(0L);
            return page;
        }
        long total = result.path("total").asLong(0L);
        page.setRecords(readList(result.get("records"), clazz));
        page.setTotal(total);
        return page;
    }

    private static <T> List<T> readList(JsonNode node, Class<T> clazz) {
        if (node == null || node.isNull() || !node.isArray()) {
            return Collections.emptyList();
        }
        return MAPPER.convertValue(node, MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
    }

    private static JsonNode resultNode(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(json).get("result");
        } catch (Exception e) {
            log.error("解析sgai-alarm返回数据失败: {}", json, e);
            return null;
        }
    }
}
