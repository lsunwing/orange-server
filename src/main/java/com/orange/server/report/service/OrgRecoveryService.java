package com.orange.server.report.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.orange.server.report.entity.OrgRecovery;
import com.orange.server.report.mapper.OrgRecoveryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrgRecoveryService {
    @Autowired
    private OrgRecoveryMapper orgRecoveryMapper;

    public List<OrgRecovery> findAll() {
        return orgRecoveryMapper.selectList(null);
    }

    public List<OrgRecovery> findByCityName(String cityName) {
        return orgRecoveryMapper.selectList(
                new QueryWrapper<OrgRecovery>().eq("city_name", cityName).orderByAsc("month"));
    }

    public List<OrgRecovery> findByCityNameAndMonth(String cityName, String month) {
        return orgRecoveryMapper.selectList(
                new QueryWrapper<OrgRecovery>()
                        .eq("city_name", cityName)
                        .eq("month", month)
                        .orderByAsc("ranking"));
    }

    public List<OrgRecovery> findByCityAndDistrict(String cityName, String districtName) {
        return orgRecoveryMapper.selectList(
                new QueryWrapper<OrgRecovery>()
                        .eq("city_name", cityName)
                        .eq("district_name", districtName));
    }

    public OrgRecovery save(OrgRecovery record) {
        OrgRecovery existing = orgRecoveryMapper.selectOne(
                new QueryWrapper<OrgRecovery>()
                        .eq("month", record.getMonth())
                        .eq("city_name", record.getCityName())
                        .eq("district_name", record.getDistrictName())
                        .eq("org_name", record.getOrgName()));
        if (existing != null) {
            existing.setReceivableAmount(record.getReceivableAmount());
            existing.setReceivedAmount(record.getReceivedAmount());
            existing.setArrearsAmount(record.getArrearsAmount());
            existing.setRecoveryRate(record.getRecoveryRate());
            existing.setRanking(record.getRanking());
            existing.setUpdateTime(LocalDateTime.now());
            orgRecoveryMapper.updateById(existing);
            return existing;
        }
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        orgRecoveryMapper.insert(record);
        return record;
    }

    public int saveBatch(List<OrgRecovery> records) {
        int count = 0;
        for (OrgRecovery record : records) {
            save(record);
            count++;
        }
        return count;
    }

    public void deleteById(Long id) {
        orgRecoveryMapper.deleteById(id);
    }
}
