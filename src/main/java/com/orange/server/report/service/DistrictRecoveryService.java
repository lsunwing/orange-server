package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.DistrictRecovery;
import com.orange.server.report.mapper.DistrictRecoveryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DistrictRecoveryService {
    @Autowired
    private DistrictRecoveryMapper districtRecoveryMapper;

    public List<DistrictRecovery> findAll() {
        return districtRecoveryMapper.selectList(null);
    }

    public List<DistrictRecovery> findByCityName(String cityName) {
        return districtRecoveryMapper.selectList(
                new QueryWrapper<DistrictRecovery>().eq("city_name", cityName)
                        .orderByAsc("month").orderByAsc("ranking"));
    }

    public List<DistrictRecovery> findByCityNameAndMonth(String cityName, String month) {
        return districtRecoveryMapper.selectList(
                new QueryWrapper<DistrictRecovery>()
                        .eq("city_name", cityName)
                        .eq("month", month)
                        .orderByAsc("ranking"));
    }

    public DistrictRecovery save(DistrictRecovery record) {
        DistrictRecovery existing = districtRecoveryMapper.selectOne(
                new QueryWrapper<DistrictRecovery>()
                        .eq("month", record.getMonth())
                        .eq("city_name", record.getCityName())
                        .eq("district_name", record.getDistrictName()));
        if (existing != null) {
            existing.setReceivableAmount(record.getReceivableAmount());
            existing.setCityReceivableRatio(record.getCityReceivableRatio());
            existing.setRecoveryRate(record.getRecoveryRate());
            existing.setRanking(record.getRanking());
            existing.setUpdateTime(LocalDateTime.now());
            districtRecoveryMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        districtRecoveryMapper.insert(record);
        return record;
    }

    public int saveBatch(List<DistrictRecovery> records) {
        int count = 0;
        for (DistrictRecovery record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        districtRecoveryMapper.deleteById(id);
    }
}
