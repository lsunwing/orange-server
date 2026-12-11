package com.orange.server.controller;

import com.deepoove.poi.XWPFTemplate;
import com.deepoove.poi.config.Configure;
import com.orange.server.report.dto.ReportData;
import com.orange.server.report.entity.ArrearsReduction;
import com.orange.server.report.entity.DistrictRecovery;
import com.orange.server.report.entity.LateFeeRecovery;
import com.orange.server.report.entity.MonthlyRecovery;
import com.orange.server.report.entity.OrgRecovery;
import com.orange.server.report.entity.OverdueRecovery;
import com.orange.server.report.service.ArrearsReductionService;
import com.orange.server.report.service.DistrictRecoveryService;
import com.orange.server.report.service.LateFeeRecoveryService;
import com.orange.server.report.service.MonthlyRecoveryService;
import com.orange.server.report.service.OrgRecoveryService;
import com.orange.server.report.service.OverdueRecoveryService;
import com.orange.server.report.service.RecoverySectionService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/report/efficiency")
@CrossOrigin
public class ReportEfficiencyController {

    @Autowired
    private MonthlyRecoveryService monthlyRecoveryService;

    @Autowired
    private DistrictRecoveryService districtRecoveryService;

    @Autowired
    private OrgRecoveryService orgRecoveryService;

    @Autowired
    private OverdueRecoveryService overdueRecoveryService;

    @Autowired
    private ArrearsReductionService arrearsReductionService;

    @Autowired
    private LateFeeRecoveryService lateFeeRecoveryService;

    @Autowired
    private RecoverySectionService recoverySectionService;

    /** 电费管理能力提升月度服务报告模板（classpath:report/ 下） */
    private static final String TEMPLATE = "report/report_monthly_template.docx";

    /** 未提供数据的标签保留原样（不填空），便于看出哪些章节还没接入 */
    private static final Configure REPORT_CONFIG = Configure.builder()
            .setValidErrorHandler(new Configure.DiscardHandler())
            .build();

    private static final Map<String, String> ANALYSIS_TYPE = new HashMap<>();
    static {
        ANALYSIS_TYPE.put("accounting_distribution_efficiency", "电费核算发行效率分析");
        ANALYSIS_TYPE.put("recovery_compliance_control", "电费回收达标管控指标分析");
        ANALYSIS_TYPE.put("power_settlement_payment_compliance", "电源结算支付达标管控分析");
        ANALYSIS_TYPE.put("charge_accounting_efficiency", "电费收费账务处理效率分析");
        ANALYSIS_TYPE.put("temporary_estimate_data_control", "电费暂估数据管控分析");
    }

    /** 地市标识 -> 地市名称（统一不带“市”字，与库中 city_name 保持一致） */
    private static final Map<String, String> CITY_MAP = new HashMap<>();
    static {
        CITY_MAP.put("nanjing", "南京");
        CITY_MAP.put("wuxi", "无锡");
        CITY_MAP.put("xuzhou", "徐州");
        CITY_MAP.put("changzhou", "常州");
        CITY_MAP.put("suzhou", "苏州");
        CITY_MAP.put("nantong", "南通");
        CITY_MAP.put("lianyungang", "连云港");
        CITY_MAP.put("huaian", "淮安");
        CITY_MAP.put("yancheng", "盐城");
        CITY_MAP.put("yangzhou", "扬州");
        CITY_MAP.put("zhenjiang", "镇江");
        CITY_MAP.put("taizhou", "泰州");
        CITY_MAP.put("suqian", "宿迁");
    }

    @PostMapping("/analyze")
    public ResponseEntity<Map<String, Object>> analyze(
            @RequestParam("city") String city,
            @RequestParam("analysisType") String analysisType,
            @RequestParam(value = "month", required = false) String month,
            @RequestParam("file") MultipartFile file) {

        Map<String, Object> response = new HashMap<>();

        if (file == null || file.isEmpty()) {
            response.put("code", 400);
            response.put("message", "Excel文件不能为空");
            return ResponseEntity.badRequest().body(response);
        }

        String cityName = normalizeCity(city);

        try {
            int count;
            Map<String, Integer> detail = new LinkedHashMap<>();
            String resolvedMonth = null;
            switch (analysisType) {
                case "accounting_distribution_efficiency":
                    count = parseAccountingDistributionEfficiency(file, cityName);
                    break;
                case "recovery_compliance_control":
                    ImportResult result = parseRecoveryComplianceControl(file, cityName, month);
                    detail = result.getDetail();
                    resolvedMonth = result.getMonth();
                    count = detail.values().stream().mapToInt(Integer::intValue).sum();
                    break;
                default:
                    response.put("code", 400);
                    response.put("message", "暂不支持的分析类型: " + analysisType);
                    return ResponseEntity.badRequest().body(response);
            }

            Map<String, Object> data = new HashMap<>();
            data.put("importedCount", count);
            data.put("analysisType", analysisType);
            data.put("city", cityName);
            if (!detail.isEmpty()) {
                data.put("detail", detail);
            }
            if (resolvedMonth != null) {
                data.put("month", resolvedMonth);
            }

            response.put("code", 200);
            response.put("message", "数据导入成功");
            response.put("data", data);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("code", 500);
            response.put("message", "解析Excel失败: " + e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }

    /**
     * 生成月度服务报告：查询已入库数据并填充模板。
     * <p>当前只填充 2.2 电费回收达标管控指标分析（2.2.1 ~ 2.2.6），其余章节的占位符原样保留。</p>
     *
     * @param city  地市标识（如 yangzhou）或中文名
     * @param month 月份 YYYYMM，不传则取库里最新月份
     */
    @PostMapping("/generate")
    public ResponseEntity<byte[]> generate(
            @RequestParam("city") String city,
            @RequestParam(value = "month", required = false) String month) {

        String cityName = normalizeCity(city);
        try {
            String targetMonth = recoverySectionService.resolveMonth(cityName, month);
            ReportData data = recoverySectionService.buildRecoverySection(cityName, targetMonth);
            // 模板封面是“国网{{city_name}}供电公司”，这里去掉“市”
            data.text("city_name", cityName);
            data.text("report_year", targetMonth.substring(0, 4));

            byte[] bytes;
            try (InputStream in = new ClassPathResource(TEMPLATE).getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                XWPFTemplate template = XWPFTemplate.compile(in, REPORT_CONFIG);
                template.render(data.toMap());
                template.write(out);
                template.close();
                bytes = out.toByteArray();
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.set(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename*=UTF-8''" + URLEncoder.encode(
                            cityName + targetMonth + "电费管理能力提升月度服务报告.docx", "UTF-8"));
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "生成报告失败: " + e.getMessage());
        }
    }

    /**
     * 统一地市名称：映射英文标识，并去掉结尾的“市”字（库中 city_name 不带“市”）。
     */
    private static String normalizeCity(String city) {
        String name = CITY_MAP.getOrDefault(city, city);
        if (name == null) {
            return "";
        }
        name = name.trim();
        return name.endsWith("市") ? name.substring(0, name.length() - 1) : name;
    }

    /**
     * 电费回收达标管控指标分析：解析 2.2.1 ~ 2.2.6 共 6 个 sheet 页。
     * <p>2.2.2 ~ 2.2.6 是当月快照，统一写入 month 字段；2.2.1 本身按月一行，月份取自 A 列。</p>
     *
     * @return sheet 名称 → 导入条数，以及本次写入的月份
     */
    private ImportResult parseRecoveryComplianceControl(MultipartFile file, String cityName, String monthParam)
            throws Exception {
        Map<String, Integer> detail = new LinkedHashMap<>();
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            String month = resolveMonth(monthParam, workbook);
            detail.put("2.2.1", parseRecoveryMonthly(workbook, cityName));
            detail.put("2.2.2", parseDistrictRecovery(workbook, cityName, month));
            detail.put("2.2.3", parseOrgRecovery(workbook, cityName, month));
            detail.put("2.2.4", parseOverdueRecovery(workbook, cityName, month));
            detail.put("2.2.5", parseArrearsReduction(workbook, cityName, month));
            detail.put("2.2.6", parseLateFeeRecovery(workbook, cityName, month));
            return new ImportResult(month, detail);
        }
    }

    /**
     * 解析本次导入的月份：优先取请求参数，其次取 2.2.1 中的最新月份，最后退回当前月份。
     *
     * @param monthParam 形如 202606 或 2026-06
     */
    private String resolveMonth(String monthParam, Workbook workbook) {
        if (monthParam != null && !monthParam.trim().isEmpty()) {
            String digits = monthParam.replaceAll("[^0-9]", "");
            if (digits.length() != 6) {
                throw new IllegalArgumentException(
                        "月份格式不正确，应为 YYYYMM（如 202606），实际传入: " + monthParam);
            }
            return digits;
        }
        Sheet sheet = workbook.getSheet("2.2.1");
        String latest = null;
        if (sheet != null) {
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String value = getStringCellValue(row.getCell(0));
                if (value.matches("\\d{6}") && (latest == null || value.compareTo(latest) > 0)) {
                    latest = value;
                }
            }
        }
        if (latest != null) {
            return latest;
        }
        return LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
    }

    /** 导入结果：写入的月份 + 各 sheet 导入条数 */
    private static class ImportResult {
        private final String month;
        private final Map<String, Integer> detail;

        ImportResult(String month, Map<String, Integer> detail) {
            this.month = month;
            this.detail = detail;
        }

        String getMonth() {
            return month;
        }

        Map<String, Integer> getDetail() {
            return detail;
        }
    }

    /**
     * 2.2.1 全市月度电费回收整体完成分析。
     * TODO 本方法原用于“电费核算发行效率分析”，实际解析的是 2.2.1（回收）数据，
     *      待 2.1 电费核算发行效率分析的 Excel 口径确定后应重新对接。
     */
    private int parseAccountingDistributionEfficiency(MultipartFile file, String cityName) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            return parseRecoveryMonthly(workbook, cityName);
        }
    }

    /**
     * 2.2.1 月份 | 应收金额 | 实收金额 | 回收率 | 排名
     */
    private int parseRecoveryMonthly(Workbook workbook, String cityName) {
        Sheet sheet = requireSheet(workbook, "2.2.1");
        List<MonthlyRecovery> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String monthVal = getStringCellValue(row.getCell(0));
            if (monthVal.isEmpty() || "月份".equals(monthVal)) continue;

            MonthlyRecovery record = new MonthlyRecovery();
            record.setCityName(cityName);
            record.setMonth(monthVal);
            record.setReceivableAmount(getBigDecimalCellValue(row.getCell(1)));
            record.setReceivedAmount(getBigDecimalCellValue(row.getCell(2)));
            record.setRecoveryRate(getBigDecimalCellValue(row.getCell(3)));
            record.setRanking(getIntegerCellValue(row.getCell(4)));
            records.add(record);
        }
        return monthlyRecoveryService.saveBatch(records);
    }

    /**
     * 2.2.2 区县 | 应收金额 | 应收占全市比例 | 回收率 | 排名
     * 表尾另有一段“地市”汇总，遇到后即停止，避免把汇总行当区县入库。
     */
    private int parseDistrictRecovery(Workbook workbook, String cityName, String month) {
        Sheet sheet = requireSheet(workbook, "2.2.2");
        List<DistrictRecovery> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String districtName = getStringCellValue(row.getCell(0));
            if ("地市".equals(districtName)) break;
            if (districtName.isEmpty() || "区县".equals(districtName)) continue;

            DistrictRecovery record = new DistrictRecovery();
            record.setMonth(month);
            record.setCityName(cityName);
            record.setDistrictName(districtName);
            record.setReceivableAmount(getBigDecimalCellValue(row.getCell(1)));
            record.setCityReceivableRatio(getBigDecimalCellValue(row.getCell(2)));
            record.setRecoveryRate(getBigDecimalCellValue(row.getCell(3)));
            record.setRanking(getIntegerCellValue(row.getCell(4)));
            records.add(record);
        }
        return districtRecoveryService.saveBatch(records);
    }

    /**
     * 2.2.3 序号 | 区县 | 供电所 | 应收金额 | 实收金额 | 欠费金额 | 回收率 | 排名
     */
    private int parseOrgRecovery(Workbook workbook, String cityName, String month) {
        Sheet sheet = requireSheet(workbook, "2.2.3");
        List<OrgRecovery> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String orgName = getStringCellValue(row.getCell(2));
            if (orgName.isEmpty() || "供电所".equals(orgName)) continue;

            OrgRecovery record = new OrgRecovery();
            record.setMonth(month);
            record.setCityName(cityName);
            record.setDistrictName(getStringCellValue(row.getCell(1)));
            record.setOrgName(orgName);
            record.setReceivableAmount(getBigDecimalCellValue(row.getCell(3)));
            record.setReceivedAmount(getBigDecimalCellValue(row.getCell(4)));
            record.setArrearsAmount(getBigDecimalCellValue(row.getCell(5)));
            record.setRecoveryRate(getBigDecimalCellValue(row.getCell(6)));
            record.setRanking(getIntegerCellValue(row.getCell(7)));
            records.add(record);
        }
        return orgRecoveryService.saveBatch(records);
    }

    /**
     * 2.2.4 区县 | 陈欠金额 | 陈欠占比 | 排名 | 较上月减少金额
     */
    private int parseOverdueRecovery(Workbook workbook, String cityName, String month) {
        Sheet sheet = requireSheet(workbook, "2.2.4");
        List<OverdueRecovery> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String districtName = getStringCellValue(row.getCell(0));
            if (districtName.isEmpty() || "区县".equals(districtName)) continue;

            OverdueRecovery record = new OverdueRecovery();
            record.setMonth(month);
            record.setCityName(cityName);
            record.setDistrictName(districtName);
            record.setOverdueAmount(getBigDecimalCellValue(row.getCell(1)));
            record.setOverdueRatio(getBigDecimalCellValue(row.getCell(2)));
            record.setRanking(getIntegerCellValue(row.getCell(3)));
            record.setMonthReductionAmount(getBigDecimalCellValue(row.getCell(4)));
            records.add(record);
        }
        return overdueRecoveryService.saveBatch(records);
    }

    /**
     * 2.2.5 区县 | 应收金额 | 欠费金额 | 欠费占比 | 排名 | 回收率 | 回收率排名
     */
    private int parseArrearsReduction(Workbook workbook, String cityName, String month) {
        Sheet sheet = requireSheet(workbook, "2.2.5");
        List<ArrearsReduction> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String districtName = getStringCellValue(row.getCell(0));
            if (districtName.isEmpty() || "区县".equals(districtName)) continue;

            ArrearsReduction record = new ArrearsReduction();
            record.setMonth(month);
            record.setCityName(cityName);
            record.setDistrictName(districtName);
            record.setReceivableAmount(getBigDecimalCellValue(row.getCell(1)));
            record.setArrearsAmount(getBigDecimalCellValue(row.getCell(2)));
            record.setArrearsRatio(getBigDecimalCellValue(row.getCell(3)));
            record.setRanking(getIntegerCellValue(row.getCell(4)));
            record.setRecoveryRate(getBigDecimalCellValue(row.getCell(5)));
            record.setRecoveryRanking(getIntegerCellValue(row.getCell(6)));
            records.add(record);
        }
        return arrearsReductionService.saveBatch(records);
    }

    /**
     * 2.2.6 区县 | 应收违约金 | 实收违约金 | 违约金回收率 | 回收率排名 | 应收排名
     */
    private int parseLateFeeRecovery(Workbook workbook, String cityName, String month) {
        Sheet sheet = requireSheet(workbook, "2.2.6");
        List<LateFeeRecovery> records = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String districtName = getStringCellValue(row.getCell(0));
            if (districtName.isEmpty() || "区县".equals(districtName)) continue;

            LateFeeRecovery record = new LateFeeRecovery();
            record.setMonth(month);
            record.setCityName(cityName);
            record.setDistrictName(districtName);
            record.setReceivableLateFee(getBigDecimalCellValue(row.getCell(1)));
            record.setReceivedLateFee(getBigDecimalCellValue(row.getCell(2)));
            record.setLateFeeRecoveryRate(getBigDecimalCellValue(row.getCell(3)));
            record.setRecoveryRanking(getIntegerCellValue(row.getCell(4)));
            record.setReceivableRanking(getIntegerCellValue(row.getCell(5)));
            records.add(record);
        }
        return lateFeeRecoveryService.saveBatch(records);
    }

    private Sheet requireSheet(Workbook workbook, String sheetName) {
        Sheet sheet = workbook.getSheet(sheetName);
        if (sheet == null) {
            throw new RuntimeException("未找到sheet页: " + sheetName);
        }
        return sheet;
    }

    private String getStringCellValue(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                double num = cell.getNumericCellValue();
                if (num == Math.floor(num) && !Double.isInfinite(num)) {
                    return String.valueOf((long) num);
                }
                return String.valueOf(num);
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            default:
                return "";
        }
    }

    private BigDecimal getBigDecimalCellValue(Cell cell) {
        if (cell == null) return null;
        switch (cell.getCellType()) {
            case NUMERIC:
                return BigDecimal.valueOf(cell.getNumericCellValue());
            case STRING:
                String str = cell.getStringCellValue().trim().replace(",", "");
                if (str.isEmpty()) return null;
                try {
                    return new BigDecimal(str);
                } catch (NumberFormatException e) {
                    return null;
                }
            default:
                return null;
        }
    }

    private Integer getIntegerCellValue(Cell cell) {
        if (cell == null) return null;
        switch (cell.getCellType()) {
            case NUMERIC:
                return (int) cell.getNumericCellValue();
            case STRING:
                String str = cell.getStringCellValue().trim();
                if (str.isEmpty()) return null;
                try {
                    return Integer.parseInt(str);
                } catch (NumberFormatException e) {
                    return null;
                }
            default:
                return null;
        }
    }
}
