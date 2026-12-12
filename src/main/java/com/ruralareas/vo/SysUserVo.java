package com.ruralareas.vo;

/**
 * /api/user/getPages 的行数据：用户 + 角色名 + 项目区名 + 标段名（LEFT JOIN 取得），
 * 字段与契约 2.1 的用户列表行完全一致，不含 password 与时间列。
 *
 * <p>pc 的标段列名为 tendersName（拼写遗留），本系统统一为 tenderName。
 */
public class SysUserVo {

  private Long id;

  /** 姓名。 */
  private String username;

  /** 登录账号，支持手机号或自定义账号。 */
  private String mobile;

  private Long roleId;

  private String roleName;

  private Long projectId;

  private String projectName;

  private Long tenderId;

  private String tenderName;

  public SysUserVo() {
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public String getMobile() {
    return mobile;
  }

  public void setMobile(String mobile) {
    this.mobile = mobile;
  }

  public Long getRoleId() {
    return roleId;
  }

  public void setRoleId(Long roleId) {
    this.roleId = roleId;
  }

  public String getRoleName() {
    return roleName;
  }

  public void setRoleName(String roleName) {
    this.roleName = roleName;
  }

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public String getProjectName() {
    return projectName;
  }

  public void setProjectName(String projectName) {
    this.projectName = projectName;
  }

  public Long getTenderId() {
    return tenderId;
  }

  public void setTenderId(Long tenderId) {
    this.tenderId = tenderId;
  }

  public String getTenderName() {
    return tenderName;
  }

  public void setTenderName(String tenderName) {
    this.tenderName = tenderName;
  }
}
