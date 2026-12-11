package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 各区县电费违约金收缴回收分析（Excel 2.2.6）
 */
@Data
@TableName("ads_mkt_late_fee_recovery_district")
public class LateFeeRecovery {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 月份，格式：YYYYMM */
    private String month;

    private String cityName;

    private String districtName;

    private BigDecimal receivableLateFee;

    private BigDecimal receivedLateFee;

    private BigDecimal lateFeeRecoveryRate;

    private Integer recoveryRanking;

    private Integer receivableRanking;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
