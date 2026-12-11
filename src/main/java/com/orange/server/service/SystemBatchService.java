package com.orange.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.orange.server.common.BusinessException;
import com.orange.server.dto.BatchDeptAdjustDTO;
import com.orange.server.dto.BatchRolePermissionDTO;
import com.orange.server.dto.DataScopeResult;
import com.orange.server.dto.RoleCopyDTO;
import com.orange.server.dto.RoleDataScopeDTO;
import com.orange.server.dto.RoleDataScopeVO;
import com.orange.server.dto.UserFormDTO;
import com.orange.server.dto.UserImportResultDTO;
import com.orange.server.entity.Department;
import com.orange.server.entity.Role;
import com.orange.server.mapper.DepartmentMapper;
import com.orange.server.mapper.RoleMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 第五阶段：系统完善 —— 权限批量配置、角色复制、用户批量导入、部门批量调整。
 *
 * 复用第一阶段至第四阶段的校验、数据权限、缓存失效机制，不绕过任何安全约束：
 * - 批量操作逐个目标调用既有校验，单条失败不影响整体（导入场景）或整事务回滚（配置场景）；
 * - 所有批量写操作都在调用方 @PreAuthorize 保护下执行；
 * - 数据权限通过 UserService / DataScopeService 既有逻辑强制校验。
 */
@Service
public class SystemBatchService {

    private static final Logger log = LoggerFactory.getLogger(SystemBatchService.class);

    @Autowired
    private RoleMapper roleMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private RoleService roleService;

    @Autowired
    private RolePermissionService rolePermissionService;

    @Autowired
    private RoleDataScopeService roleDataScopeService;

    @Autowired
    private UserService userService;

    /**
     * 权限批量配置：一次为多个角色配置同一批权限。
     * mode=replace 全量覆盖 / add 追加 / remove 移除。
     *
     * @return 实际发生变更的角色ID（供调用方失效权限缓存）
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> batchAssignPermissions(BatchRolePermissionDTO dto) {
        List<Long> roleIds = dto.getRoleIds();
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException("请至少选择一个角色");
        }
        if (dto.getPermissionIds() == null) {
            throw new BusinessException("权限列表不能为空");
        }
        String mode = dto.getMode() == null ? "replace" : dto.getMode().trim().toLowerCase();
        if (!"replace".equals(mode) && !"add".equals(mode) && !"remove".equals(mode)) {
            throw new BusinessException("批量配置模式只能是 replace / add / remove");
        }

        Set<Long> targets = new LinkedHashSet<>(roleIds);
        List<Long> changed = new ArrayList<>();
        for (Long roleId : targets) {
            if (roleMapper.selectById(roleId) == null) {
                throw new BusinessException("角色不存在：" + roleId);
            }
            List<Long> current = new ArrayList<>(rolePermissionService.getPermissionIds(roleId));
            Set<Long> next = new LinkedHashSet<>(current);
            if ("replace".equals(mode)) {
                next = new LinkedHashSet<>(dto.getPermissionIds());
            } else if ("add".equals(mode)) {
                next.addAll(dto.getPermissionIds());
            } else {
                next.removeAll(dto.getPermissionIds());
            }
            rolePermissionService.assign(roleId, new ArrayList<>(next));
            changed.add(roleId);
        }
        return changed;
    }

    /**
     * 角色复制：创建同名新角色，并按选项复制功能权限与数据范围。
     * 整个复制过程在一个事务内完成。
     *
     * @return 新角色ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long copyRole(Long sourceId, RoleCopyDTO dto) {
        Role source = roleMapper.selectById(sourceId);
        if (source == null) {
            throw new BusinessException("源角色不存在");
        }
        if (dto.getRoleCode() == null || dto.getRoleCode().trim().isEmpty()) {
            throw new BusinessException("新角色编码不能为空");
        }
        if (dto.getRoleName() == null || dto.getRoleName().trim().isEmpty()) {
            throw new BusinessException("新角色名称不能为空");
        }

        Role form = new Role();
        form.setRoleCode(dto.getRoleCode().trim());
        form.setRoleName(dto.getRoleName().trim());
        form.setDescription(dto.getDescription());
        form.setRoleType(source.getRoleType() == null ? 2 : source.getRoleType());
        form.setSort(source.getSort() == null ? 0 : source.getSort());
        form.setStatus(source.getStatus() == null ? 1 : source.getStatus());
        Role created = roleService.create(form);

        if (Boolean.TRUE.equals(dto.getCopyPermissions())) {
            List<Long> permissionIds = rolePermissionService.getPermissionIds(sourceId);
            if (!permissionIds.isEmpty()) {
                rolePermissionService.assign(created.getId(), permissionIds);
            }
        }
        if (Boolean.TRUE.equals(dto.getCopyDataScope())) {
            RoleDataScopeVO scope = roleDataScopeService.get(sourceId);
            if (scope.getScopeType() != null && scope.getScopeType() > 0) {
                RoleDataScopeDTO scopeDto = new RoleDataScopeDTO();
                scopeDto.setScopeType(scope.getScopeType());
                scopeDto.setDeptIds(scope.getDeptIds());
                roleDataScopeService.save(created.getId(), scopeDto);
            }
        }
        return created.getId();
    }

    /**
     * 部门批量调整：批量修改多个用户的所属部门。
     * 逐个用户走与单用户相同的数据权限校验，越权用户整批失败（事务回滚）。
     *
     * @return 实际变更的用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> batchAdjustDepartments(BatchDeptAdjustDTO dto, DataScopeResult scope) {
        List<Long> userIds = dto.getUserIds();
        if (userIds == null || userIds.isEmpty()) {
            throw new BusinessException("请至少选择一个用户");
        }
        if (dto.getDeptIds() == null || dto.getDeptIds().isEmpty()) {
            throw new BusinessException("请选择目标部门");
        }
        String mode = dto.getMode() == null ? "replace" : dto.getMode().trim().toLowerCase();
        if (!"replace".equals(mode) && !"add".equals(mode)) {
            throw new BusinessException("部门调整模式只能是 replace / add");
        }

        Set<Long> targets = new LinkedHashSet<>(userIds);
        List<Long> changed = new ArrayList<>();
        for (Long userId : targets) {
            List<Long> deptIds;
            Long primaryDeptId = dto.getPrimaryDeptId();
            if ("add".equals(mode)) {
                deptIds = new ArrayList<>(userService.getDeptIds(userId));
                deptIds.addAll(dto.getDeptIds());
                if (primaryDeptId == null) {
                    primaryDeptId = deptIds.isEmpty() ? null : deptIds.get(0);
                }
            } else {
                deptIds = new ArrayList<>(dto.getDeptIds());
            }
            // assignDepartments 内部包含 assertInScope + assertCanWriteDepts + syncDepartments
            com.orange.server.dto.AssignDeptDTO assignDto = new com.orange.server.dto.AssignDeptDTO();
            assignDto.setDeptIds(deptIds);
            assignDto.setPrimaryDeptId(primaryDeptId);
            userService.assignDepartments(userId, assignDto, scope);
            changed.add(userId);
        }
        return changed;
    }

    /**
     * 用户批量导入：解析 Excel（.xlsx/.xls），逐行调用用户创建逻辑。
     * 单行失败仅记录错误并继续，保证其余数据导入成功。
     *
     * Excel 列：账号* | 姓名* | 密码 | 手机号 | 邮箱 | 部门编码(多个用 / 或 , 分隔)* | 状态(1正常2禁用)
     */
    public UserImportResultDTO importUsers(MultipartFile file, String defaultPassword, DataScopeResult scope) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要导入的 Excel 文件");
        }
        String password = defaultPassword == null || defaultPassword.trim().isEmpty()
                ? "123456" : defaultPassword.trim();
        if (password.length() < 6) {
            throw new BusinessException("默认密码长度不能少于 6 位");
        }

        UserImportResultDTO result = new UserImportResultDTO();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int dataRows = 0;
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }
                dataRows++;
                try {
                    UserFormDTO dto = parseRow(row, formatter, password);
                    userService.create(dto, scope);
                    result.setSuccess(result.getSuccess() + 1);
                } catch (Exception ex) {
                    String reason = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                    result.getErrors().add("第 " + (i + 1) + " 行：" + reason);
                    log.warn("用户导入第 {} 行失败: {}", i + 1, reason);
                }
            }
            result.setTotal(dataRows);
            result.setFail(result.getErrors().size());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("Excel 解析失败，请检查文件格式：" + e.getMessage());
        }
        return result;
    }

    private UserFormDTO parseRow(Row row, DataFormatter formatter, String defaultPassword) {
        String username = cell(row, formatter, 0);
        String realName = cell(row, formatter, 1);
        String rowPassword = cell(row, formatter, 2);
        String phone = cell(row, formatter, 3);
        String email = cell(row, formatter, 4);
        String deptCodes = cell(row, formatter, 5);
        String statusText = cell(row, formatter, 6);

        if (username.isEmpty()) {
            throw new BusinessException("登录账号不能为空");
        }
        if (realName.isEmpty()) {
            throw new BusinessException("真实姓名不能为空");
        }
        if (deptCodes.isEmpty()) {
            throw new BusinessException("部门编码不能为空");
        }

        List<Long> deptIds = new ArrayList<>();
        Set<String> codes = new LinkedHashSet<>();
        for (String part : deptCodes.split("[/,，、]")) {
            String code = part.trim();
            if (!code.isEmpty()) {
                codes.add(code);
            }
        }
        if (codes.isEmpty()) {
            throw new BusinessException("部门编码不能为空");
        }
        for (String code : codes) {
            Department dept = departmentMapper.selectOne(
                    new LambdaQueryWrapper<Department>().eq(Department::getDeptCode, code));
            if (dept == null) {
                throw new BusinessException("部门编码不存在：" + code);
            }
            deptIds.add(dept.getId());
        }

        Integer status = 1;
        if (!statusText.isEmpty()) {
            try {
                status = Integer.parseInt(statusText);
            } catch (NumberFormatException e) {
                throw new BusinessException("状态只能是 1正常 / 2禁用");
            }
        }

        UserFormDTO dto = new UserFormDTO();
        dto.setUsername(username);
        dto.setRealName(realName);
        dto.setPassword(rowPassword.isEmpty() ? defaultPassword : rowPassword);
        dto.setPhone(phone.isEmpty() ? null : phone);
        dto.setEmail(email.isEmpty() ? null : email);
        dto.setStatus(status);
        dto.setDeptIds(deptIds);
        dto.setPrimaryDeptId(deptIds.get(0));
        return dto;
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int c = 0; c <= 6; c++) {
            if (!cell(row, formatter, c).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String cell(Row row, DataFormatter formatter, int index) {
        Cell cell = row.getCell(index);
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            try {
                return formatter.formatCellValue(cell);
            } catch (Exception e) {
                return "";
            }
        }
        return formatter.formatCellValue(cell).trim();
    }
}
