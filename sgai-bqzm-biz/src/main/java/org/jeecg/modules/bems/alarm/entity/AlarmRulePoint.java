package org.jeecg.modules.bems.alarm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 报警规则点位（报警条件）
 * <p>照明侧：device_id = 回路id 或 电箱遥测id，point_id = 指标编码（见 AlarmPointCode），point_name = 指标中文名</p>
 */
@Data
@TableName("alarm_rule_point")
public class AlarmRulePoint {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmRuleId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deviceId;

    private String deviceName;

    /** 指标编码（BIGINT，见 AlarmPointCode；与 sgai-alarm 的 point_id 类型保持一致） */
    private Long pointId;

    private String pointName;

    private String timeGranularity;

    /** 比较运算符：> = < >= <= != */
    @TableField("op_operator")
    private String operator;

    /** 阈值（字符串，判定时转数字） */
    private String conditionValue;

    /** 对象类型：circuit=回路，box=电箱，空视为 circuit */
    private String targetType;

    /** 状态前提：ON=仅开启回路参与判定，OFF=仅关闭回路参与判定，空=不限 */
    private String requireStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
