package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.MonthlyRecovery;
import com.orange.server.report.mapper.MonthlyRecoveryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class MonthlyRecoveryService {
    @Autowired
    private MonthlyRecoveryMapper monthlyRecoveryMapper;

    public List<MonthlyRecovery> findAll() {
        return monthlyRecoveryMapper.selectList(null);
    }

    public List<MonthlyRecovery> findByCityName(String cityName) {
        return monthlyRecoveryMapper.selectList(
                new QueryWrapper<MonthlyRecovery>().eq("city_name", cityName).orderByAsc("month"));
    }

    public MonthlyRecovery save(MonthlyRecovery record) {
        MonthlyRecovery existing = monthlyRecoveryMapper.selectOne(
                new QueryWrapper<MonthlyRecovery>()
                        .eq("city_name", record.getCityName())
                        .eq("month", record.getMonth()));
        if (existing != null) {
            existing.setReceivableAmount(record.getReceivableAmount());
            existing.setReceivedAmount(record.getReceivedAmount());
            existing.setRecoveryRate(record.getRecoveryRate());
            existing.setRanking(record.getRanking());
            existing.setUpdateTime(LocalDateTime.now());
            monthlyRecoveryMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        monthlyRecoveryMapper.insert(record);
        return record;
    }

    public int saveBatch(List<MonthlyRecovery> records) {
        int count = 0;
        for (MonthlyRecovery record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        monthlyRecoveryMapper.deleteById(id);
    }
}
