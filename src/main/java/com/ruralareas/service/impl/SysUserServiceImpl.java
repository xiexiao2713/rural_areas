package com.ruralareas.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruralareas.common.BizException;
import com.ruralareas.common.PageResult;
import com.ruralareas.dto.ApiDtos.LoginRequest;
import com.ruralareas.dto.ApiDtos.PasswordResetRequest;
import com.ruralareas.dto.ApiDtos.UserCreateRequest;
import com.ruralareas.dto.ApiDtos.UserUpdateRequest;
import com.ruralareas.entity.Project;
import com.ruralareas.entity.SysRole;
import com.ruralareas.entity.SysUser;
import com.ruralareas.entity.Tender;
import com.ruralareas.mapper.ProjectMapper;
import com.ruralareas.mapper.SysRoleMapper;
import com.ruralareas.mapper.SysUserMapper;
import com.ruralareas.mapper.TenderMapper;
import com.ruralareas.security.CurrentUser;
import com.ruralareas.security.JwtService;
import com.ruralareas.service.SysUserService;
import com.ruralareas.support.ScopeFilter;
import com.ruralareas.vo.LoginVo;
import com.ruralareas.vo.SysUserVo;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SysUserServiceImpl implements SysUserService {

  private final SysUserMapper userMapper;
  private final SysRoleMapper roleMapper;
  private final ProjectMapper projectMapper;
  private final TenderMapper tenderMapper;
  private final JwtService jwtService;
  private final BCryptPasswordEncoder passwordEncoder;

  public SysUserServiceImpl(SysUserMapper userMapper, SysRoleMapper roleMapper,
      ProjectMapper projectMapper, TenderMapper tenderMapper, JwtService jwtService) {
    this.userMapper = userMapper;
    this.roleMapper = roleMapper;
    this.projectMapper = projectMapper;
    this.tenderMapper = tenderMapper;
    this.jwtService = jwtService;
    this.passwordEncoder = new BCryptPasswordEncoder();
  }

  @Override
  public LoginVo login(LoginRequest request) {
    SysUser user = userMapper.selectOne(new QueryWrapper<SysUser>().eq("mobile", request.mobile()));
    if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
      throw new BizException("账号或密码错误");
    }
    if (user.getStatus() == null || user.getStatus() != 1) {
      throw new BizException("账号已停用");
    }
    LoginVo vo = new LoginVo();
    vo.setToken(jwtService.issue(user.getId(), user.getUsername(), user.getRoleId()));
    vo.setId(user.getId());
    vo.setUsername(user.getUsername());
    vo.setMobile(user.getMobile());
    vo.setRoleId(user.getRoleId());
    SysRole role = roleMapper.selectById(user.getRoleId());
    vo.setRoleName(role == null ? null : role.getRoleName());
    vo.setProjectId(user.getProjectId());
    vo.setTenderId(user.getTenderId());
    return vo;
  }

  @Override
  public SysUser getById(Long id) {
    return userMapper.selectById(id);
  }

  @Override
  public PageResult<SysUserVo> page(String keyword, long pageNum, long pageSize) {
    ScopeFilter.Scope scope = ScopeFilter.resolve(null, null);
    IPage<SysUserVo> page = userMapper.selectUserPage(
        new Page<>(pageNum, pageSize), keyword, scope.projectId(), scope.tenderId());
    return new PageResult<>(page.getRecords(), page.getTotal());
  }

  @Override
  @Transactional
  public void create(UserCreateRequest request) {
    requireSuperAdmin();
    validateBinding(request.roleId(), request.projectId(), request.tenderId());
    SysUser user = new SysUser();
    user.setUsername(request.username());
    user.setMobile(request.mobile());
    user.setPassword(passwordEncoder.encode(request.password()));
    user.setRoleId(request.roleId());
    user.setProjectId(request.projectId());
    user.setTenderId(request.tenderId());
    user.setStatus(1);
    save(user);
  }

  @Override
  @Transactional
  public void update(UserUpdateRequest request) {
    requireSuperAdmin();
    SysUser user = require(request.id());
    validateBinding(request.roleId(), request.projectId(), request.tenderId());
    user.setUsername(request.username());
    user.setMobile(request.mobile());
    user.setRoleId(request.roleId());
    user.setProjectId(request.projectId());
    user.setTenderId(request.tenderId());
    save(user);
  }

  @Override
  @Transactional
  public void resetPassword(PasswordResetRequest request) {
    requireSuperAdmin();
    SysUser user = require(request.id());
    user.setPassword(passwordEncoder.encode(request.password()));
    save(user);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    requireSuperAdmin();
    require(id);
    userMapper.deleteById(id);
  }

  @Override
  public Map<Long, String> roles() {
    Map<Long, String> result = new LinkedHashMap<>();
    roleMapper.selectList(new QueryWrapper<SysRole>().orderByAsc("id"))
        .forEach(role -> result.put(role.getId(), role.getRoleName()));
    return result;
  }

  private void requireSuperAdmin() {
    CurrentUser.Principal principal = CurrentUser.get();
    if (principal == null || !principal.canManageUsers()) {
      throw new BizException("仅超级管理员或业主可管理用户");
    }
  }

  private boolean isSuperAdmin() {
    CurrentUser.Principal principal = CurrentUser.get();
    return principal != null && principal.isSuperAdmin();
  }

  private SysUser require(Long id) {
    SysUser user = userMapper.selectById(id);
    if (user == null) {
      throw new BizException("用户不存在");
    }
    return user;
  }

  private void validateBinding(Long roleId, Long projectId, Long tenderId) {
    // 仅超管可创建/修改超管账号，防止业主提权。
    if (roleId != null && roleId == 1L && !isSuperAdmin()) {
      throw new BizException("仅超级管理员可设置超级管理员角色");
    }
    if (roleMapper.selectById(roleId) == null) {
      throw new BizException("角色不存在");
    }
    // 超管(1)/业主(2)/监理(4)可见全部，无需绑定；施工单位(3)必须绑定标段。
    if (roleId == 1L || roleId == 2L || roleId == 4L) {
      return;
    }
    if (roleId == 3L && tenderId == null) {
      throw new BizException("施工单位必须绑定标段");
    }
    if (projectId == null) {
      throw new BizException("施工单位必须绑定项目区");
    }
    Project project = projectMapper.selectById(projectId);
    if (project == null) {
      throw new BizException("项目区不存在");
    }
    if (tenderId != null) {
      Tender tender = tenderMapper.selectById(tenderId);
      if (tender == null || !projectId.equals(tender.getProjectId())) {
        throw new BizException("标段不属于所选项目区");
      }
    }
  }

  private void save(SysUser user) {
    try {
      if (user.getId() == null) {
        userMapper.insert(user);
      } else {
        userMapper.updateById(user);
      }
    } catch (DuplicateKeyException ex) {
      throw new BizException("账号已存在");
    }
  }
}
