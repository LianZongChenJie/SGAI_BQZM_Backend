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
import java.util.List;

/**
 * 报警规则
 */
@Data
@TableName("alarm_rules")
public class AlarmRules {

    /** 点位类型：瞬时值 */
    public static final String POINT_TYPE_INSTANT = "instant";
    /** 点位类型：累计值 */
    public static final String POINT_TYPE_ACCUMULATE = "accumulate";
    /** 点位类型：计量点位 */
    public static final String POINT_TYPE_VIRTUAL = "virtual";

    public static final String ENABLED_STATUS_ENABLE = "1";
    public static final String ENABLED_STATUS_DISABLE = "0";

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String ruleCode;

    private String ruleName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmCategoryId;

    private String alarmCategoryName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long alarmLevelId;

    private String alarmLevelName;

    /** 报警频率，配合 frequencyUnit 使用，为空表示不限制 */
    private Integer frequency;

    /** 频率单位：s/m/h/d */
    private String frequencyUnit;

    private String pointType;

    /** 通知用户 */
    private String noticeUser;


    private String enabledStatus;

    private String alarmLevelColor;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 规则绑定的点位（非表字段） */
    @TableField(exist = false)
    private List<AlarmRulePoint> points;
}
