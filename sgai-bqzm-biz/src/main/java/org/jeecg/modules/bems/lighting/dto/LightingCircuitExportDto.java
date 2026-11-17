package org.jeecg.modules.bems.lighting.dto;

import lombok.Data;
import org.jeecgframework.poi.excel.annotation.Excel;

/**
 * 回路列表 Excel 导出 DTO（查询条件与 listPage 一致，2026-11-16 新增）
 */
@Data
public class LightingCircuitExportDto {

    @Excel(name = "回路名称", width = 25, orderNum = "1")
    private String circuitName;

    @Excel(name = "回路编号", width = 16, orderNum = "2")
    private String circuitCode;

    @Excel(name = "片区", width = 16, orderNum = "3")
    private String districtName;

    @Excel(name = "区域", width = 20, orderNum = "4")
    private String areaName;

    @Excel(name = "区域编码", width = 16, orderNum = "5")
    private String areaCode;

    @Excel(name = "状态", width = 10, orderNum = "6")
    private String status;

    @Excel(name = "实时电流(A)", width = 14, orderNum = "7")
    private Double electricCurrent;

    @Excel(name = "额定电流(A)", width = 14, orderNum = "8")
    private Double ratedElectricCurrent;

    @Excel(name = "开启总时长(秒)", width = 16, orderNum = "9")
    private Long allDuration;

    @Excel(name = "开灯时间", width = 20, orderNum = "10")
    private String startTime;

    @Excel(name = "关灯时间", width = 20, orderNum = "11")
    private String closingTime;
}
