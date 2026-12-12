package com.ruralareas.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruralareas.common.ApiResult;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import com.ruralareas.entity.SysUser;
import com.ruralareas.service.SysUserService;

@Component
public class AuthInterceptor implements HandlerInterceptor {

  public static final String TOKEN_HEADER = "token";

  /** 使用 POST 但语义为查询的接口：监理只读时仍需放行。 */
  private static final Set<String> READ_ONLY_POSTS = Set.of(
      "/api/user/getPages",
      "/api/user/getRole");

  /** 监理角色可执行的日志上报写操作。 */
  private static final Set<String> SUPERVISOR_WORKLOG_WRITES = Set.of(
      "/api/worklog/submit",
      "/api/worklog/resubmit");

  private final JwtService jwtService;
  private final SysUserService userService;
  private final ObjectMapper objectMapper;

  public AuthInterceptor(JwtService jwtService, SysUserService userService, ObjectMapper objectMapper) {
    this.jwtService = jwtService;
    this.userService = userService;
    this.objectMapper = objectMapper;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
      return true;
    }
    // 同时接受 pc 遗留的 token 头与标准 Bearer 头
    String token = request.getHeader(TOKEN_HEADER);
    if (token == null || token.isBlank()) {
      String auth = request.getHeader("Authorization");
      if (auth != null && auth.startsWith("Bearer ")) {
        token = auth.substring(7);
      }
    }
    Claims claims = jwtService.parse(token);
    if (claims == null) {
      writeUnauthorized(response);
      return false;
    }
    Long userId = Long.valueOf(claims.getSubject());
    SysUser user = userService.getById(userId);
    if (user == null || user.getStatus() == null || user.getStatus() != 1) {
      writeUnauthorized(response);
      return false;
    }
    CurrentUser.Principal principal = new CurrentUser.Principal(
        userId, user.getUsername(), user.getRoleId(), user.getProjectId(), user.getTenderId());
    CurrentUser.set(principal);

    // 监理角色仅可执行监理日志上报；其他写操作仍拦截。
    if (principal.isSupervisor() && !isSupervisorAllowedRequest(request)) {
      writeForbidden(response);
      return false;
    }
    return true;
  }

  /** GET/HEAD/OPTIONS 与查询类 POST 视为读，其余（POST/PUT/DELETE/PATCH）视为写。 */
  private boolean isWriteRequest(HttpServletRequest request) {
    String method = request.getMethod();
    if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
        || "OPTIONS".equalsIgnoreCase(method)) {
      return false;
    }
    return !READ_ONLY_POSTS.contains(request.getRequestURI());
  }

  private boolean isSupervisorAllowedRequest(HttpServletRequest request) {
    return !isWriteRequest(request)
        || SUPERVISOR_WORKLOG_WRITES.contains(request.getRequestURI());
  }

  @Override
  public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
    CurrentUser.clear();
  }

  private void writeUnauthorized(HttpServletResponse response) throws Exception {
    writeEnvelope(response, ApiResult.fail(ApiResult.UNAUTHORIZED, "登录状态已失效，请重新登录"));
  }

  private void writeForbidden(HttpServletResponse response) throws Exception {
    writeEnvelope(response, ApiResult.fail("403", "当前角色为只读，无法修改数据"));
  }

  private void writeEnvelope(HttpServletResponse response, ApiResult<?> result) throws Exception {
    response.setStatus(HttpServletResponse.SC_OK);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write(objectMapper.writeValueAsString(result));
  }
}
