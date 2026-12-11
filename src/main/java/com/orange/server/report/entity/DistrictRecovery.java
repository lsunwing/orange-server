package com.orange.server.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ads_mkt_electricity_fee_recovery_district")
public class DistrictRecovery {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 月份，格式：YYYYMM */
    private String month;

    private String cityName;

    private String districtName;

    private BigDecimal receivableAmount;

    private BigDecimal cityReceivableRatio;

    private BigDecimal recoveryRate;

    private Integer ranking;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
