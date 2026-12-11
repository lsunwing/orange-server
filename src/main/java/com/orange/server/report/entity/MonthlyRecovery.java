package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ads_mkt_electricity_fee_recovery_monthly")
public class MonthlyRecovery {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String cityName;

    private String month;

    private BigDecimal receivableAmount;

    private BigDecimal receivedAmount;

    private BigDecimal recoveryRate;

    private Integer ranking;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
