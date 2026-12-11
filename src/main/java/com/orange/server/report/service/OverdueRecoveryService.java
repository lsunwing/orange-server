package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.OverdueRecovery;
import com.orange.server.report.mapper.OverdueRecoveryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OverdueRecoveryService {
    @Autowired
    private OverdueRecoveryMapper overdueRecoveryMapper;

    public List<OverdueRecovery> findAll() {
        return overdueRecoveryMapper.selectList(null);
    }

    public List<OverdueRecovery> findByCityName(String cityName) {
        return overdueRecoveryMapper.selectList(
                new QueryWrapper<OverdueRecovery>().eq("city_name", cityName).orderByAsc("month"));
    }

    public List<OverdueRecovery> findByCityNameAndMonth(String cityName, String month) {
        return overdueRecoveryMapper.selectList(
                new QueryWrapper<OverdueRecovery>()
                        .eq("city_name", cityName)
                        .eq("month", month)
                        .orderByAsc("ranking"));
    }

    public OverdueRecovery save(OverdueRecovery record) {
        OverdueRecovery existing = overdueRecoveryMapper.selectOne(
                new QueryWrapper<OverdueRecovery>()
                        .eq("month", record.getMonth())
                        .eq("city_name", record.getCityName())
                        .eq("district_name", record.getDistrictName()));
        if (existing != null) {
            existing.setOverdueAmount(record.getOverdueAmount());
            existing.setOverdueRatio(record.getOverdueRatio());
            existing.setRanking(record.getRanking());
            existing.setMonthReductionAmount(record.getMonthReductionAmount());
            existing.setUpdateTime(LocalDateTime.now());
            overdueRecoveryMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        overdueRecoveryMapper.insert(record);
        return record;
    }

    public int saveBatch(List<OverdueRecovery> records) {
        int count = 0;
        for (OverdueRecovery record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        overdueRecoveryMapper.deleteById(id);
    }
}
