package org.jeecg.modules.bems.lighting.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.bems.lighting.dto.LightingCircuitQueryDto;
import org.jeecg.modules.bems.lighting.entity.LightingCircuit;

import javax.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;

public interface ILightingCircuitService extends IService<LightingCircuit> {

    IPage<LightingCircuit> listPage(LightingCircuitQueryDto params);

    /**
     * 导出回路列表 Excel（查询条件与 listPage 一致，不分页；2026-11-16 新增）
     */
    void exportExcel(LightingCircuitQueryDto params, HttpServletResponse response);

    void open(Long id);

    void open(Long id, Long parentId);

    void close(Long id);

    void close(Long id, Long parentId);

    void mqControl(String space,String areaCode,String circuitCode, String status);

    /**
     * 更新回路状态并维护开启/关闭时间、开启总时长（幂等：重复关闭不重复累计时长）
     */
    void applyStatus(LightingCircuit circuit, String status);

    /**
     * 更新通讯状态
     */
    void updateComstat(String space,String areaCode,String circuitCode,String comstat);

    /**
     * 只更新回路实时电流（DataType=1 电流消息专用，避免整实体回写覆盖并发写入的状态/开关时间）
     */
    void updateElectricCurrent(Long id, Double electricCurrent);

    /**
     * 记录一次控制指令的待确认操作人/操作时间（存 Redis，带过期时间）。
     * 不会立即更新回路；只有设备回传状态真正变化时才回填到回路，控制失败/无回传不更新。
     *
     * @param circuit     目标回路（读取 id 与当前状态）
     * @param targetStatus 指令目标状态：开启/关闭
     * @param operatorBy  操作人
     * @param operatorTime 操作时间（下发指令时间）
     */
    void recordPendingControl(LightingCircuit circuit, String targetStatus, String operatorBy, LocalDateTime operatorTime);
}
