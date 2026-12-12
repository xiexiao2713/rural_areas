package com.ruralareas.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public final class ApiDtos {

  private ApiDtos() {
  }

  public record LoginRequest(
      @NotBlank @Size(max = 64) String mobile,
      @NotBlank String password) {
  }

  public record UserPageRequest(String keyword, Integer pageNum, Integer pageSize) {
  }

  public record UserCreateRequest(
      @NotBlank String username,
      @NotBlank @Size(max = 64) String mobile,
      @NotBlank @Size(min = 6, max = 72) String password,
      @NotNull Long roleId,
      Long projectId,
      Long tenderId) {
  }

  public record UserUpdateRequest(
      @NotNull Long id,
      @NotBlank String username,
      @NotBlank @Size(max = 64) String mobile,
      @NotNull Long roleId,
      Long projectId,
      Long tenderId) {
  }

  public record PasswordResetRequest(
      @NotNull Long id,
      @NotBlank @Size(min = 6, max = 72) String password) {
  }

  public record IdRequest(@NotNull Long id) {
  }

  public record ProjectRequest(
      @NotBlank @Size(max = 128) String projectName) {
  }

  public record ProjectUpdateRequest(
      @NotNull Long id,
      @NotBlank @Size(max = 128) String projectName) {
  }

  public record TenderRequest(
      @NotBlank @Size(max = 128) String tenderName,
      Long projectId,
      String company,
      String leader,
      String phone,
      @Size(max = 1024) String description) {
  }

  public record TenderUpdateRequest(
      @NotNull Long id,
      @NotBlank @Size(max = 128) String tenderName,
      Long projectId,
      String company,
      String leader,
      String phone,
      @Size(max = 1024) String description) {
  }

  public record ProjectTypeRequest(
      @NotBlank String type,
      @NotBlank @Size(max = 128) String name,
      String standards,
      String quantity,
      BigDecimal contractPrice,
      String description,
      @Size(max = 32) String dimension,
      @Size(max = 32) String longitude,
      @NotNull Long tenderId,
      @NotNull Long projectId) {
  }

  public record ProjectTypeUpdateRequest(
      @NotNull Long id,
      @NotBlank String type,
      @NotBlank @Size(max = 128) String name,
      String standards,
      String quantity,
      BigDecimal contractPrice,
      String description,
      @Size(max = 32) String dimension,
      @Size(max = 32) String longitude,
      @NotNull Long tenderId,
      @NotNull Long projectId) {
  }

  public record ProjectTypeImageDeleteRequest(
      @NotNull Long proTypeId,
      @NotBlank String category,
      @NotBlank String fileName) {
  }

  public record ProgressValueRequest(
      @NotBlank String key,
      BigDecimal dayNum,
      BigDecimal totalNum) {
  }

  public record ProgressUpdateRequest(
      @NotNull Long proTypeId,
      @NotNull @Valid List<ProgressValueRequest> items) {
  }

  public record VideoAddRequest(
      @NotBlank String title,
      String type,
      String remark) {
  }

  public record PolicyDocumentAddRequest(
      @NotBlank @Size(max = 255) String fileName,
      @NotBlank String type) {
  }

  public record TenderDataAddRequest(
      @NotBlank String title,
      @NotNull Long projectId,
      @NotNull Long tenderId,
      String type,
      String remark) {
  }
}
