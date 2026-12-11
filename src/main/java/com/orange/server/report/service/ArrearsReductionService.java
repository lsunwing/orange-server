package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.ArrearsReduction;
import com.orange.server.report.mapper.ArrearsReductionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ArrearsReductionService {
    @Autowired
    private ArrearsReductionMapper arrearsReductionMapper;

    public List<ArrearsReduction> findAll() {
        return arrearsReductionMapper.selectList(null);
    }

    public List<ArrearsReduction> findByCityName(String cityName) {
        return arrearsReductionMapper.selectList(
                new QueryWrapper<ArrearsReduction>().eq("city_name", cityName)
                        .orderByAsc("month").orderByAsc("ranking"));
    }

    public List<ArrearsReduction> findByCityNameAndMonth(String cityName, String month) {
        return arrearsReductionMapper.selectList(
                new QueryWrapper<ArrearsReduction>()
                        .eq("city_name", cityName)
                        .eq("month", month)
                        .orderByAsc("ranking"));
    }

    public ArrearsReduction save(ArrearsReduction record) {
        ArrearsReduction existing = arrearsReductionMapper.selectOne(
                new QueryWrapper<ArrearsReduction>()
                        .eq("month", record.getMonth())
                        .eq("city_name", record.getCityName())
                        .eq("district_name", record.getDistrictName()));
        if (existing != null) {
            existing.setReceivableAmount(record.getReceivableAmount());
            existing.setArrearsAmount(record.getArrearsAmount());
            existing.setArrearsRatio(record.getArrearsRatio());
            existing.setRanking(record.getRanking());
            existing.setRecoveryRate(record.getRecoveryRate());
            existing.setRecoveryRanking(record.getRecoveryRanking());
            existing.setUpdateTime(LocalDateTime.now());
            arrearsReductionMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        arrearsReductionMapper.insert(record);
        return record;
    }

    public int saveBatch(List<ArrearsReduction> records) {
        int count = 0;
        for (ArrearsReduction record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        arrearsReductionMapper.deleteById(id);
    }
}
