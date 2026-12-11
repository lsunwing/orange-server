package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.LateFeeRecovery;
import com.orange.server.report.mapper.LateFeeRecoveryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class LateFeeRecoveryService {
    @Autowired
    private LateFeeRecoveryMapper lateFeeRecoveryMapper;

    public List<LateFeeRecovery> findAll() {
        return lateFeeRecoveryMapper.selectList(null);
    }

    public List<LateFeeRecovery> findByCityName(String cityName) {
        return lateFeeRecoveryMapper.selectList(
                new QueryWrapper<LateFeeRecovery>().eq("city_name", cityName)
                        .orderByAsc("month").orderByAsc("receivable_ranking"));
    }

    public List<LateFeeRecovery> findByCityNameAndMonth(String cityName, String month) {
        return lateFeeRecoveryMapper.selectList(
                new QueryWrapper<LateFeeRecovery>()
                        .eq("city_name", cityName)
                        .eq("month", month)
                        .orderByAsc("receivable_ranking"));
    }

    public LateFeeRecovery save(LateFeeRecovery record) {
        LateFeeRecovery existing = lateFeeRecoveryMapper.selectOne(
                new QueryWrapper<LateFeeRecovery>()
                        .eq("month", record.getMonth())
                        .eq("city_name", record.getCityName())
                        .eq("district_name", record.getDistrictName()));
        if (existing != null) {
            existing.setReceivableLateFee(record.getReceivableLateFee());
            existing.setReceivedLateFee(record.getReceivedLateFee());
            existing.setLateFeeRecoveryRate(record.getLateFeeRecoveryRate());
            existing.setRecoveryRanking(record.getRecoveryRanking());
            existing.setReceivableRanking(record.getReceivableRanking());
            existing.setUpdateTime(LocalDateTime.now());
            lateFeeRecoveryMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        lateFeeRecoveryMapper.insert(record);
        return record;
    }

    public int saveBatch(List<LateFeeRecovery> records) {
        int count = 0;
        for (LateFeeRecovery record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        lateFeeRecoveryMapper.deleteById(id);
    }
}
