package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 各区县欠费压降回收分析（Excel 2.2.5）
 */
@Data
@TableName("ads_mkt_arrears_reduction_district")
public class ArrearsReduction {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 月份，格式：YYYYMM */
    private String month;

    private String cityName;

    private String districtName;

    private BigDecimal receivableAmount;

    private BigDecimal arrearsAmount;

    private BigDecimal arrearsRatio;

    private Integer ranking;

    private BigDecimal recoveryRate;

    private Integer recoveryRanking;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
