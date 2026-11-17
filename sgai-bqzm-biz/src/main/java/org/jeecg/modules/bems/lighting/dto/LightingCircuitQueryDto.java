package org.jeecg.modules.bems.lighting.dto;

import lombok.Data;

@Data
public class LightingCircuitQueryDto {
    /**
     * 区域id
     */
    private Long areaId;

    /**
     * 所属片区ID
     */
    private Long districtId;

    /**
     * 关键字：回路名称 / 回路编号，模糊匹配（2026-11-16 新增）
     */
    private String keyword;

    /**
     * 状态：开启 / 关闭（2026-11-16 新增，取值与 LightingCircuit.STATUS_ON/OFF 一致）
     */
    private String status;

    private Integer pageNo = 1;

    private Integer pageSize = 10;
}
