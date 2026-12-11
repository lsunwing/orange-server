package com.orange.server.dto;

import com.orange.server.entity.Permission;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限树节点
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PermissionTreeNode extends Permission {

    private List<PermissionTreeNode> children = new ArrayList<>();
}
