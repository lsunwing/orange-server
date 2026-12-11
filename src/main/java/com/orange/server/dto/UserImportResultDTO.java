package com.orange.server.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户批量导入结果（第五阶段）
 */
@Data
public class UserImportResultDTO {

    /** 数据总行数 */
    private int total;

    /** 成功数 */
    private int success;

    /** 失败数 */
    private int fail;

    /** 错误明细：第N行 + 原因 */
    private List<String> errors = new ArrayList<>();
}
