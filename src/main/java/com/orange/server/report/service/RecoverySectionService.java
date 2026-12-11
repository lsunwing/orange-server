package com.orange.server.report.service;

import com.orange.server.report.dto.ReportData;
import com.orange.server.report.entity.ArrearsReduction;
import com.orange.server.report.entity.DistrictRecovery;
import com.orange.server.report.entity.LateFeeRecovery;
import com.orange.server.report.entity.MonthlyRecovery;
import com.orange.server.report.entity.OrgRecovery;
import com.orange.server.report.entity.OverdueRecovery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 2.2 电费回收达标管控指标分析：从库里取数并装配成模板数据。
 * <p>对应 2.2.1 ~ 2.2.6 六张表。</p>
 */
@Service
public class RecoverySectionService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int ORG_TOP_N = 5;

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

    /**
     * 解析要出报告的月份：优先用请求参数，否则取库里最新月份。
     */
    public String resolveMonth(String cityName, String monthParam) {
        if (monthParam != null && !monthParam.trim().isEmpty()) {
            String digits = monthParam.replaceAll("[^0-9]", "");
            if (digits.length() != 6) {
                throw new IllegalArgumentException("月份格式不正确，应为 YYYYMM（如 202606），实际传入: " + monthParam);
            }
            return digits;
        }
        List<MonthlyRecovery> monthly = monthlyRecoveryService.findByCityName(cityName);
        if (monthly.isEmpty()) {
            throw new IllegalStateException(cityName + " 暂无电费回收数据，请先导入 2.2.1 后再生成报告");
        }
        return monthly.get(monthly.size() - 1).getMonth();
    }

    /**
     * 装配 2.2 章节（2.2.1 ~ 2.2.6）的模板数据。
     */
    public ReportData buildRecoverySection(String cityName, String month) {
        List<MonthlyRecovery> monthly = monthlyRecoveryService.findByCityName(cityName);
        List<DistrictRecovery> districts = districtRecoveryService.findByCityNameAndMonth(cityName, month);
        if (districts.isEmpty()) {
            throw new IllegalStateException(cityName + " " + month + " 暂无已入库的回收数据，请先导入 2.2.2 ~ 2.2.6");
        }
        List<OrgRecovery> orgs = orgRecoveryService.findByCityNameAndMonth(cityName, month);
        List<OverdueRecovery> overdue = overdueRecoveryService.findByCityNameAndMonth(cityName, month);
        List<ArrearsReduction> arrears = arrearsReductionService.findByCityNameAndMonth(cityName, month);
        List<LateFeeRecovery> lateFees = lateFeeRecoveryService.findByCityNameAndMonth(cityName, month);

        ReportData data = new ReportData();
        fillMonthly(data, monthly);
        fillDistrict(data, monthly, districts, arrears, month);
        fillOrg(data, orgs);
        fillOverdue(data, overdue);
        fillArrears(data, arrears, districts);
        fillLateFee(data, lateFees);
        return data;
    }

    // ------------------------------------------------------------- 2.2.1

    private void fillMonthly(ReportData data, List<MonthlyRecovery> monthly) {
        if (monthly.isEmpty()) {
            return;
        }
        String firstMonth = monthly.get(0).getMonth();
        String lastMonth = monthly.get(monthly.size() - 1).getMonth();
        data.text("recov_month_period", monthLabel(firstMonth) + "至" + monthLabel(lastMonth));

        String startYear = firstMonth.substring(0, 4);
        List<MonthlyRecovery> firstHalf = monthly.stream()
                .filter(m -> m.getMonth() != null
                        && m.getMonth().startsWith(startYear)
                        && m.getMonth().substring(4).compareTo("06") <= 0)
                .collect(Collectors.toList());
        BigDecimal min = minOf(firstHalf, MonthlyRecovery::getRecoveryRate);
        BigDecimal max = maxOf(firstHalf, MonthlyRecovery::getRecoveryRate);
        if (min != null) {
            data.text("recov_month_h1_min_pct", percent(min));
        }
        if (max != null) {
            data.text("recov_month_h1_max_pct", percent(max));
        }

        MonthlyRecovery july = findByMonth(monthly, startYear + "07");
        if (july != null && july.getRanking() != null) {
            data.text("recov_month_jul_rank", july.getRanking());
        }

        // 8-12 月：取出现次数最多的名次及其月数（模板句中的“连续”为固定表述）
        List<MonthlyRecovery> augDec = monthly.stream()
                .filter(m -> m.getMonth() != null
                        && m.getMonth().startsWith(startYear)
                        && m.getMonth().substring(4).compareTo("08") >= 0)
                .collect(Collectors.toList());
        Map<Integer, Integer> rankCount = new LinkedHashMap<>();
        for (MonthlyRecovery m : augDec) {
            if (m.getRanking() != null) {
                rankCount.merge(m.getRanking(), 1, Integer::sum);
            }
        }
        int bestRank = 0;
        int bestCount = 0;
        for (Map.Entry<Integer, Integer> entry : rankCount.entrySet()) {
            if (entry.getValue() >= bestCount) {
                bestCount = entry.getValue();
                bestRank = entry.getKey();
            }
        }
        if (bestCount > 0) {
            data.text("recov_month_aug_dec_months", bestCount);
            data.text("recov_month_aug_dec_rank", bestRank);
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (MonthlyRecovery m : monthly) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_month_tbl_month", nullToEmpty(m.getMonth()));
            row.put("recov_month_tbl_receivable", money(m.getReceivableAmount()));
            row.put("recov_month_tbl_received", money(m.getReceivedAmount()));
            row.put("recov_month_tbl_rate", percent(m.getRecoveryRate()));
            row.put("recov_month_tbl_rank", m.getRanking() == null ? "" : String.valueOf(m.getRanking()));
            rows.add(row);
        }
        data.table("recov_month_rows", rows);
    }

    // ------------------------------------------------------------- 2.2.2

    private void fillDistrict(ReportData data, List<MonthlyRecovery> monthly,
                              List<DistrictRecovery> districts, List<ArrearsReduction> arrears, String month) {
        BigDecimal totalReceivable = sumOf(districts, DistrictRecovery::getReceivableAmount);

        BigDecimal totalDebt = sumOf(arrears, ArrearsReduction::getArrearsAmount);
        if (arrears.isEmpty()) {
            // 2.2.5 未导入时按回收率倒推欠费，避免整段缺数
            totalDebt = districts.stream()
                    .map(d -> nz(d.getReceivableAmount())
                            .multiply(BigDecimal.ONE.subtract(
                                    nz(d.getRecoveryRate()).divide(HUNDRED, 6, RoundingMode.HALF_UP))))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        data.text("recov_district_num", districts.size());
        data.text("recov_district_total_receivable", money(totalReceivable));
        data.text("recov_district_total_debt", money(totalDebt));
        if (totalReceivable.signum() != 0) {
            data.text("recov_district_rate", percent(
                    totalReceivable.subtract(totalDebt).divide(totalReceivable, 6, RoundingMode.HALF_UP)
                            .multiply(HUNDRED)));
        }

        // 欠费环比：用 2.2.1 的本月/上月 应收-实收 计算，模板句是“较上月XX%”，这里带上方向
        MonthlyRecovery cur = findByMonth(monthly, month);
        MonthlyRecovery prev = findByMonth(monthly, previousMonth(month));
        if (cur != null && prev != null) {
            BigDecimal debtCur = nz(cur.getReceivableAmount()).subtract(nz(cur.getReceivedAmount()));
            BigDecimal debtPrev = nz(prev.getReceivableAmount()).subtract(nz(prev.getReceivedAmount()));
            if (debtPrev.signum() != 0) {
                BigDecimal change = debtPrev.subtract(debtCur)
                        .divide(debtPrev, 6, RoundingMode.HALF_UP).multiply(HUNDRED);
                String direction = change.signum() >= 0 ? "减少" : "增加";
                data.text("recov_district_drop_pct", direction + percent(change.abs()));
            }
        }

        DistrictRecovery bestRate = maxBy(districts, DistrictRecovery::getRecoveryRate);
        if (bestRate != null) {
            data.text("recov_district_best_rate_name", bestRate.getDistrictName());
            data.text("recov_district_best_rate_pct", percent(bestRate.getRecoveryRate()));
            data.text("recov_district_best_share_pct", percent(bestRate.getCityReceivableRatio()));
        }

        DistrictRecovery maxShare = maxBy(districts, DistrictRecovery::getCityReceivableRatio);
        if (maxShare != null) {
            data.text("recov_district_max_share_name", maxShare.getDistrictName());
            data.text("recov_district_max_share_pct", percent(maxShare.getCityReceivableRatio()));
            data.text("recov_district_max_share_rate_pct", percent(maxShare.getRecoveryRate()));
            data.text("recov_district_max_share_rank",
                    maxShare.getRanking() == null ? "" : String.valueOf(maxShare.getRanking()));
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (DistrictRecovery d : sortedBy(districts, DistrictRecovery::getRanking)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_district_tbl_region", nullToEmpty(d.getDistrictName()));
            row.put("recov_district_tbl_receivable", money(d.getReceivableAmount()));
            row.put("recov_district_tbl_share", percent(d.getCityReceivableRatio()));
            row.put("recov_district_tbl_rate", percent(d.getRecoveryRate()));
            row.put("recov_district_tbl_rank", d.getRanking() == null ? "" : String.valueOf(d.getRanking()));
            rows.add(row);
        }
        data.table("recov_district_rows", rows);
    }

    // ------------------------------------------------------------- 2.2.3

    private void fillOrg(ReportData data, List<OrgRecovery> orgs) {
        if (orgs.isEmpty()) {
            return;
        }
        OrgRecovery best = maxBy(orgs, OrgRecovery::getRecoveryRate);
        if (best != null) {
            data.text("recov_station_best_name", best.getOrgName());
            data.text("recov_station_best_rate", percent(best.getRecoveryRate()));
        }

        List<OrgRecovery> top = orgs.stream()
                .sorted(Comparator.comparing((OrgRecovery o) -> nz(o.getReceivableAmount())).reversed())
                .limit(ORG_TOP_N)
                .collect(Collectors.toList());
        if (!top.isEmpty()) {
            BigDecimal threshold = nz(top.get(top.size() - 1).getReceivableAmount());
            BigDecimal receivableSum = sumOf(top, OrgRecovery::getReceivableAmount);
            BigDecimal receivedSum = sumOf(top, OrgRecovery::getReceivedAmount);
            data.text("recov_station_big_names",
                    top.stream().map(OrgRecovery::getOrgName).collect(Collectors.joining("、")));
            data.text("recov_station_big_receivable", money(threshold));
            if (receivableSum.signum() != 0) {
                data.text("recov_station_big_rate", percent(
                        receivedSum.divide(receivableSum, 6, RoundingMode.HALF_UP).multiply(HUNDRED)));
            }
        }

        List<Map<String, String>> rows = new ArrayList<>();
        int seq = 1;
        for (OrgRecovery o : sortedBy(orgs, OrgRecovery::getRanking)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_station_tbl_no", String.valueOf(seq++));
            row.put("recov_station_tbl_region", nullToEmpty(o.getDistrictName()));
            row.put("recov_station_tbl_station", nullToEmpty(o.getOrgName()));
            row.put("recov_station_tbl_receivable", money(o.getReceivableAmount()));
            row.put("recov_station_tbl_received", money(o.getReceivedAmount()));
            row.put("recov_station_tbl_debt", money(o.getArrearsAmount()));
            row.put("recov_station_tbl_rate", percent(o.getRecoveryRate()));
            row.put("recov_station_tbl_rank", o.getRanking() == null ? "" : String.valueOf(o.getRanking()));
            rows.add(row);
        }
        data.table("recov_station_rows", rows);
    }

    // ------------------------------------------------------------- 2.2.4

    private void fillOverdue(ReportData data, List<OverdueRecovery> overdue) {
        if (overdue.isEmpty()) {
            return;
        }
        data.text("recov_arrears_total_amount", money(sumOf(overdue, OverdueRecovery::getOverdueAmount)));
        data.text("recov_arrears_drop_amount", money(sumOf(overdue, OverdueRecovery::getMonthReductionAmount)));

        OverdueRecovery top = maxBy(overdue, OverdueRecovery::getOverdueAmount);
        if (top != null) {
            data.text("recov_arrears_top_name", top.getDistrictName());
            data.text("recov_arrears_top_amount", money(top.getOverdueAmount()));
            data.text("recov_arrears_top_pct", percent(top.getOverdueRatio()));
        }
        String zeroNames = overdue.stream()
                .filter(o -> nz(o.getOverdueAmount()).signum() == 0)
                .map(OverdueRecovery::getDistrictName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("、"));
        data.text("recov_arrears_zero_names", zeroNames);

        List<Map<String, String>> rows = new ArrayList<>();
        for (OverdueRecovery o : sortedBy(overdue, OverdueRecovery::getRanking)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_arrears_tbl_region", nullToEmpty(o.getDistrictName()));
            row.put("recov_arrears_tbl_amount", money(o.getOverdueAmount()));
            row.put("recov_arrears_tbl_pct", percent(o.getOverdueRatio()));
            row.put("recov_arrears_tbl_rank", o.getRanking() == null ? "" : String.valueOf(o.getRanking()));
            rows.add(row);
        }
        data.table("recov_arrears_rows", rows);
    }

    // ------------------------------------------------------------- 2.2.5

    private void fillArrears(ReportData data, List<ArrearsReduction> arrears, List<DistrictRecovery> districts) {
        if (arrears.isEmpty()) {
            return;
        }
        ArrearsReduction bestRate = maxBy(arrears, ArrearsReduction::getRecoveryRate);
        if (bestRate != null) {
            data.text("recov_debt_rate_top_name", bestRate.getDistrictName());
            data.text("recov_debt_rate_top_receivable", money(bestRate.getReceivableAmount()));
            data.text("recov_debt_rate_top_pct", percent(bestRate.getRecoveryRate()));
            DistrictRecovery matched = findDistrict(districts, bestRate.getDistrictName());
            if (matched != null) {
                data.text("recov_debt_rate_top_share", percent(matched.getCityReceivableRatio()));
            }
            int shareRank = shareRank(districts, bestRate.getDistrictName());
            if (shareRank > 0) {
                data.text("recov_debt_rate_top_share_rank", shareRank);
            }
        }

        DistrictRecovery maxShare = maxBy(districts, DistrictRecovery::getCityReceivableRatio);
        if (maxShare != null) {
            data.text("recov_debt_share_top_name", maxShare.getDistrictName());
            data.text("recov_debt_share_top_receivable", money(maxShare.getReceivableAmount()));
            data.text("recov_debt_share_top_pct", percent(maxShare.getCityReceivableRatio()));
            data.text("recov_debt_share_top_rate_pct", percent(maxShare.getRecoveryRate()));
            data.text("recov_debt_share_top_rate_rank",
                    maxShare.getRanking() == null ? "" : String.valueOf(maxShare.getRanking()));
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (ArrearsReduction a : sortedBy(arrears, ArrearsReduction::getRanking)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_debt_tbl_region", nullToEmpty(a.getDistrictName()));
            row.put("recov_debt_tbl_receivable", money(a.getReceivableAmount()));
            row.put("recov_debt_tbl_debt", money(a.getArrearsAmount()));
            row.put("recov_debt_tbl_pct", percent(a.getArrearsRatio()));
            row.put("recov_debt_tbl_rank", a.getRanking() == null ? "" : String.valueOf(a.getRanking()));
            rows.add(row);
        }
        data.table("recov_debt_rows", rows);
    }

    // ------------------------------------------------------------- 2.2.6

    private void fillLateFee(ReportData data, List<LateFeeRecovery> lateFees) {
        if (lateFees.isEmpty()) {
            return;
        }
        BigDecimal totalReceivable = sumOf(lateFees, LateFeeRecovery::getReceivableLateFee);
        BigDecimal totalReceived = sumOf(lateFees, LateFeeRecovery::getReceivedLateFee);
        data.text("recov_penalty_receivable_total", money(totalReceivable));
        data.text("recov_penalty_received_total", money(totalReceived));
        if (totalReceivable.signum() != 0) {
            data.text("recov_penalty_rate", percent(
                    totalReceived.divide(totalReceivable, 6, RoundingMode.HALF_UP).multiply(HUNDRED)));
        }

        LateFeeRecovery best = maxBy(lateFees, LateFeeRecovery::getLateFeeRecoveryRate);
        if (best != null) {
            data.text("recov_penalty_best_name", best.getDistrictName());
            data.text("recov_penalty_best_rate", percent(best.getLateFeeRecoveryRate()));
        }

        LateFeeRecovery shareTop = maxBy(lateFees, LateFeeRecovery::getReceivableLateFee);
        if (shareTop != null) {
            data.text("recov_penalty_share_top_name", shareTop.getDistrictName());
            data.text("recov_penalty_share_top_amount", money(shareTop.getReceivableLateFee()));
            if (totalReceivable.signum() != 0) {
                data.text("recov_penalty_share_top_pct", percent(
                        nz(shareTop.getReceivableLateFee())
                                .divide(totalReceivable, 6, RoundingMode.HALF_UP).multiply(HUNDRED)));
            }
            data.text("recov_penalty_share_top_rate", percent(shareTop.getLateFeeRecoveryRate()));
            data.text("recov_penalty_share_top_rank",
                    shareTop.getRecoveryRanking() == null ? "" : String.valueOf(shareTop.getRecoveryRanking()));
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (LateFeeRecovery l : sortedBy(lateFees, LateFeeRecovery::getReceivableRanking)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("recov_penalty_tbl_region", nullToEmpty(l.getDistrictName()));
            row.put("recov_penalty_tbl_receivable", money(l.getReceivableLateFee()));
            row.put("recov_penalty_tbl_received", money(l.getReceivedLateFee()));
            row.put("recov_penalty_tbl_rate", percent(l.getLateFeeRecoveryRate()));
            row.put("recov_penalty_tbl_rate_rank",
                    l.getRecoveryRanking() == null ? "" : String.valueOf(l.getRecoveryRanking()));
            row.put("recov_penalty_tbl_receivable_rank",
                    l.getReceivableRanking() == null ? "" : String.valueOf(l.getReceivableRanking()));
            rows.add(row);
        }
        data.table("recov_penalty_rows", rows);
    }

    // ------------------------------------------------------------- 工具方法

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String money(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String percent(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static <T> BigDecimal sumOf(List<T> list, Function<T, BigDecimal> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static <T> BigDecimal minOf(List<T> list, Function<T, BigDecimal> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null);
    }

    private static <T> BigDecimal maxOf(List<T> list, Function<T, BigDecimal> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
    }

    private static <T> T maxBy(List<T> list, Function<T, BigDecimal> getter) {
        T best = null;
        BigDecimal bestValue = null;
        for (T item : list) {
            BigDecimal value = getter.apply(item);
            if (value == null) {
                continue;
            }
            if (bestValue == null || value.compareTo(bestValue) > 0) {
                best = item;
                bestValue = value;
            }
        }
        return best;
    }

    private static <T> List<T> sortedBy(List<T> list, Function<T, Integer> getter) {
        return list.stream()
                .sorted(Comparator.comparing(item -> {
                    Integer key = getter.apply(item);
                    return key == null ? Integer.MAX_VALUE : key;
                }))
                .collect(Collectors.toList());
    }

    private static MonthlyRecovery findByMonth(List<MonthlyRecovery> monthly, String month) {
        if (month == null) {
            return null;
        }
        for (MonthlyRecovery m : monthly) {
            if (month.equals(m.getMonth())) {
                return m;
            }
        }
        return null;
    }

    private static DistrictRecovery findDistrict(List<DistrictRecovery> districts, String districtName) {
        if (districtName == null) {
            return null;
        }
        for (DistrictRecovery d : districts) {
            if (districtName.equals(d.getDistrictName())) {
                return d;
            }
        }
        return null;
    }

    /** 按应收占比倒序算名次，用于“占全市 X% 排名第 N”。 */
    private static int shareRank(List<DistrictRecovery> districts, String districtName) {
        if (districtName == null) {
            return 0;
        }
        List<DistrictRecovery> sorted = districts.stream()
                .sorted(Comparator.comparing((DistrictRecovery d) -> nz(d.getCityReceivableRatio())).reversed())
                .collect(Collectors.toList());
        for (int i = 0; i < sorted.size(); i++) {
            if (districtName.equals(sorted.get(i).getDistrictName())) {
                return i + 1;
            }
        }
        return 0;
    }

    private static String previousMonth(String month) {
        if (month == null || month.length() != 6) {
            return null;
        }
        try {
            int year = Integer.parseInt(month.substring(0, 4));
            int mon = Integer.parseInt(month.substring(4, 6));
            if (mon == 1) {
                year--;
                mon = 12;
            } else {
                mon--;
            }
            return String.format("%04d%02d", year, mon);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 202501 -> 2025年1月 */
    private static String monthLabel(String month) {
        if (month == null || month.length() != 6) {
            return "";
        }
        try {
            return Integer.parseInt(month.substring(0, 4)) + "年"
                    + Integer.parseInt(month.substring(4, 6)) + "月";
        } catch (NumberFormatException e) {
            return month;
        }
    }
}
