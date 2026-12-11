package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 各区县陈欠电费回收推进分析（Excel 2.2.4）
 */
@Data
@TableName("ads_mkt_overdue_fee_recovery_district")
public class OverdueRecovery {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 月份，格式：YYYYMM */
    private String month;

    private String cityName;

    private String districtName;

    private BigDecimal overdueAmount;

    private BigDecimal overdueRatio;

    private Integer ranking;

    private BigDecimal monthReductionAmount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
