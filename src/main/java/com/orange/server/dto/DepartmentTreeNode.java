package com.orange.server.dto;

import com.orange.server.entity.Department;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门树节点
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepartmentTreeNode extends Department {

    private List<DepartmentTreeNode> children = new ArrayList<>();
}
