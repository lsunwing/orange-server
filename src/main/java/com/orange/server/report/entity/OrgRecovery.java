package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 各供电所电费回收成效分析（Excel 2.2.3）
 */
@Data
@TableName("ads_mkt_electricity_fee_recovery_org")
public class OrgRecovery {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 月份，格式：YYYYMM */
    private String month;

    private String cityName;

    private String districtName;

    private String orgName;

    private BigDecimal receivableAmount;

    private BigDecimal receivedAmount;

    private BigDecimal arrearsAmount;

    private BigDecimal recoveryRate;

    private Integer ranking;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
