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
 * 报警记录
 */
@Data
@TableName("alarm_record")
public class AlarmRecord {

    /** 未处理 */
    public static final String ALARM_STATUS_UNTREATED = "1";
    /** 已处理 */
    public static final String ALARM_STATUS_TREATED = "2";
    /** 转工单 */
    public static final String ALARM_STATUS_EVENT = "3";
    /** 已完成 */
    public static final String ALARM_STATUS_COMPLETED = "4";

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmRuleId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmRulePointId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deviceId;

    private String deviceName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long spaceId;

    private String spaceName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deviceCategoryId;

    private String alarmContent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime alarmTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime transferEventTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime eventCompletionTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmCategoryId;

    private String alarmCategoryName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmLevelId;

    private String alarmLevelName;

    private Long pointId;

    private String pointName;

    private String timeGranularity;

    /** 异常值（字段名与 sgai-alarm 的 AlarmRecord.value 对齐） */
    private String value;

    private String conditionValue;

    @TableField("op_operator")
    private String operator;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long chargePerson;

    private String chargePersonName;

    private String alarmStatus;

    private String alarmLevelColor;

    private String eventId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
