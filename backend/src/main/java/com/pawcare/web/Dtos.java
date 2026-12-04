package com.pawcare.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 前后端共用的数据传输对象。所有接口只返回这里的视图对象，不直接暴露 JPA 实体。
 * 入参上的注解由 Bean Validation 统一校验，避免脏数据进入数据库。
 */
public final class Dtos {
    private Dtos() {
    }

    /* ---------------- 认证与用户 ---------------- */

    public record LoginRequest(@NotBlank(message = "请输入用户名") @Size(max = 40, message = "用户名过长") String username,
                               @NotBlank(message = "请输入密码") @Size(max = 64, message = "密码过长") String password) {
    }

    public record RegisterRequest(@NotBlank(message = "请输入用户名") @Size(min = 3, max = 20, message = "长度需在 3-20 位")
                                  String username,
                                  @NotBlank(message = "请输入密码") @Size(min = 6, max = 32, message = "密码至少 6 位")
                                  @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
                                  String password,
                                  @NotBlank(message = "请输入昵称") @Size(max = 40, message = "昵称最多 40 个字符")
                                  String nickname,
                                  @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
                                  @Size(max = 20, message = "手机号最多 20 个字符") String phone) {
    }

    public record UserView(Long id, String username, String nickname, String phone, String role, Integer status,
                           String createdAt) {
    }

    public record AuthView(String token, UserView user) {
    }

    public record AdminUserView(Long id, String username, String nickname, String phone, String role, Integer status,
                                String createdAt, long petCount, String deptName) {
    }

    public record UpdateProfileRequest(@NotBlank(message = "请输入昵称") @Size(max = 40, message = "昵称最多 40 个字符")
                                       String nickname,
                                       @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
                                       @Size(max = 20, message = "手机号最多 20 个字符") String phone) {
    }

    public record ChangePasswordRequest(@NotBlank String oldPassword,
                                        @NotBlank @Size(min = 6, max = 32, message = "新密码至少 6 位")
                                        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
                                        String newPassword) {
    }

    public record ResetPasswordRequest(@NotBlank @Size(min = 6, max = 32, message = "新密码至少 6 位")
                                       @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
                                       String password) {
    }

    /* ---------------- 宠物档案 ---------------- */

    public record PetRequest(@NotBlank(message = "请输入宠物名字") @Size(max = 40, message = "名字最多 40 个字符")
                             String name,
                             @NotBlank(message = "请选择宠物种类") String species,
                             @Size(max = 40, message = "品种最多 40 个字符") String breed,
                             String gender,
                             LocalDate birthday,
                             @DecimalMin(value = "0.0", message = "体重不能为负数")
                             @DecimalMax(value = "500.0", message = "体重数值不合理") BigDecimal weightKg,
                             Boolean sterilized,
                             @Size(max = 200, message = "过敏史最多 200 个字符") String allergy,
                             @Size(max = 300, message = "备注最多 300 个字符") String note) {
    }

    public record PetView(Long id, Long ownerId, String ownerName, String name, String species, String breed,
                          String gender, LocalDate birthday, Integer ageMonths, BigDecimal weightKg,
                          Boolean sterilized, String allergy, String note, String createdAt) {
    }

    /* ---------------- 科室与医生 ---------------- */

    public record DepartmentRequest(@NotBlank(message = "请输入科室名称") @Size(max = 40, message = "名称最多 40 个字符")
                                    String name,
                                    @NotBlank(message = "请输入科室编码") @Size(max = 20, message = "编码最多 20 个字符")
                                    String code,
                                    @Size(max = 200, message = "简介最多 200 个字符") String description,
                                    @Size(max = 40, message = "图标最多 40 个字符") String icon,
                                    @Min(value = 0, message = "排序不能为负数") Integer sortNo,
                                    @Min(value = 0, message = "状态不合法") @Max(value = 1, message = "状态不合法")
                                    Integer status) {
    }

    public record DepartmentView(Long id, String name, String code, String description, String icon, Integer sortNo,
                                 Integer status, long vetCount) {
    }

    public record VetCreateRequest(@NotBlank(message = "请输入登录账号")
                                   @Size(min = 3, max = 20, message = "账号长度需在 3-20 位") String username,
                                   @NotBlank @Size(min = 6, max = 32, message = "密码至少 6 位")
                                   @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
                                   String password,
                                   @NotBlank(message = "请输入医生姓名") @Size(max = 40, message = "姓名最多 40 个字符")
                                   String name,
                                   @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
                                   @Size(max = 20, message = "手机号最多 20 个字符") String phone,
                                   @NotNull(message = "请选择科室") Long deptId,
                                   @Size(max = 40, message = "职称最多 40 个字符") String title,
                                   @Size(max = 200, message = "擅长方向最多 200 个字符") String specialty,
                                   @Size(max = 1000, message = "简介最多 1000 个字符") String intro,
                                   @DecimalMin(value = "0.0", message = "诊费不能为负数") BigDecimal consultFee,
                                   @Min(value = 1, message = "每日号源至少为 1") @Max(value = 100, message = "每日号源最多 100")
                                   Integer dailyQuota) {
    }

    public record VetUpdateRequest(@NotNull(message = "请选择科室") Long deptId,
                                   @NotBlank(message = "请输入医生姓名") @Size(max = 40, message = "姓名最多 40 个字符")
                                   String name,
                                   @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
                                   @Size(max = 20, message = "手机号最多 20 个字符") String phone,
                                   @Size(max = 40, message = "职称最多 40 个字符") String title,
                                   @Size(max = 200, message = "擅长方向最多 200 个字符") String specialty,
                                   @Size(max = 1000, message = "简介最多 1000 个字符") String intro,
                                   @DecimalMin(value = "0.0", message = "诊费不能为负数") BigDecimal consultFee,
                                   @Min(value = 1, message = "每日号源至少为 1") @Max(value = 100, message = "每日号源最多 100")
                                   Integer dailyQuota,
                                   @Min(value = 0, message = "状态不合法") @Max(value = 1, message = "状态不合法")
                                   Integer status) {
    }

    public record VetView(Long id, Long userId, String name, String phone, Long deptId, String deptName, String title,
                          String specialty, String intro, BigDecimal consultFee, Integer dailyQuota, Integer status,
                          long todayAppointments) {
    }

    /* ---------------- 排班 ---------------- */

    public record ScheduleView(Long id, Long vetId, String vetName, String vetTitle, String deptName,
                               LocalDate workDate, String period, String periodText, Integer capacity,
                               Integer booked, Integer remaining, Integer status) {
    }

    public record ScheduleGenerateRequest(@NotNull(message = "请选择医生") Long vetId,
                                          @NotNull(message = "请选择起始日期") LocalDate startDate,
                                          @Min(value = 1, message = "生成天数至少为 1")
                                          @Max(value = 14, message = "最多生成 14 天") Integer days,
                                          @Min(value = 1, message = "每个时段号源至少为 1")
                                          @Max(value = 60, message = "每个时段号源最多为 60") Integer capacity) {
    }

    public record ScheduleUpdateRequest(@Min(value = 1, message = "号源总量至少为 1")
                                        @Max(value = 60, message = "号源总量最多为 60") Integer capacity,
                                        @Min(value = 0, message = "状态不合法")
                                        @Max(value = 1, message = "状态不合法") Integer status) {
    }

    /* ---------------- 预约与就诊 ---------------- */

    public record CreateAppointmentRequest(@NotNull(message = "请选择宠物") Long petId,
                                           @NotNull(message = "请选择排班") Long scheduleId,
                                           @Size(max = 500, message = "症状描述过长") String symptom) {
    }

    public record RxItem(@NotNull(message = "请选择药品") Long medicineId,
                         @NotNull(message = "请填写数量") @Min(value = 1, message = "数量至少为 1")
                         @Max(value = 999, message = "单次开药数量过大") Integer qty,
                         @Size(max = 100, message = "用法用量最多 100 个字符") String dosage,
                         @Min(value = 1, message = "用药天数至少为 1")
                         @Max(value = 365, message = "用药天数过大") Integer days) {
    }

    public record FinishAppointmentRequest(@NotBlank(message = "请填写主诉")
                                           @Size(max = 500, message = "主诉最多 500 个字符") String chiefComplaint,
                                           @DecimalMin(value = "30.0", message = "体温数值不合理")
                                           @DecimalMax(value = "45.0", message = "体温数值不合理") BigDecimal temperature,
                                           @DecimalMin(value = "0.0", message = "体重不能为负数")
                                           @DecimalMax(value = "500.0", message = "体重数值不合理") BigDecimal weightKg,
                                           @NotBlank(message = "请填写诊断结论")
                                           @Size(max = 500, message = "诊断最多 500 个字符") String diagnosis,
                                           @Size(max = 500, message = "治疗方案最多 500 个字符") String treatment,
                                           @Size(max = 500, message = "医嘱最多 500 个字符") String advice,
                                           LocalDate followUpDate,
                                           List<@Valid RxItem> items) {
    }

    public record AppointmentLogView(Long id, String fromStatus, String toStatus, String operatorRole, String remark,
                                     LocalDateTime createdAt) {
    }

    public record MedicalRecordView(Long id, String chiefComplaint, BigDecimal temperature, BigDecimal weightKg,
                                    String diagnosis, String treatment, String advice, LocalDate followUpDate,
                                    LocalDateTime createdAt) {
    }

    public record PrescriptionItemView(Long id, Long medicineId, String medicineName, String spec, String unit,
                                       Integer qty, BigDecimal unitPrice, BigDecimal amount, String dosage,
                                       Integer days) {
    }

    public record PrescriptionView(Long id, BigDecimal totalAmount, String status, List<PrescriptionItemView> items) {
    }

    public record BillView(Long id, String billNo, Long appointmentId, Long ownerId, String ownerName, String petName,
                           BigDecimal consultFee, BigDecimal medicineFee, BigDecimal otherFee, BigDecimal totalAmount,
                           String status, String payMethod, LocalDateTime paidAt, LocalDateTime createdAt) {
    }

    public record AppointmentView(Long id, String apptNo, Long ownerId, String ownerName, String ownerPhone,
                                  Long petId, String petName, String petSpecies, String petBreed,
                                  Long vetId, String vetName, String vetTitle,
                                  Long deptId, String deptName, LocalDate workDate, String period, Integer queueNo,
                                  String symptom, String status, BigDecimal fee,
                                  LocalDateTime createdAt, LocalDateTime checkedInAt, LocalDateTime startedAt,
                                  LocalDateTime finishedAt, LocalDateTime cancelledAt, String cancelReason,
                                  MedicalRecordView record, PrescriptionView prescription, BillView bill,
                                  List<AppointmentLogView> logs) {
    }

    public record CancelRequest(@Size(max = 200, message = "取消原因最多 200 个字符") String reason) {
    }

    public record RescheduleRequest(@NotNull(message = "请选择新的排班") Long scheduleId) {
    }

    public record VetStatsView(long todayTotal, long waiting, long inConsult, long finished, long finishedTotal,
                               BigDecimal todayRevenue, long patients) {
    }

    public record VetConsoleView(VetView vet, List<AppointmentView> queue, VetStatsView stats,
                                 List<ScheduleView> upcoming) {
    }

    /* ---------------- 账单 ---------------- */

    public record PayRequest(@NotBlank(message = "请选择支付方式")
                             @Pattern(regexp = "WECHAT|ALIPAY|CASH|CARD", message = "不支持的支付方式")
                             String payMethod) {
    }

    public record RefundRequest(@Size(max = 200, message = "退款原因最多 200 个字符") String reason) {
    }

    /* ---------------- 药品 ---------------- */

    public record MedicineRequest(@NotBlank(message = "请输入药品名称") @Size(max = 60, message = "名称最多 60 个字符")
                                  String name,
                                  @Size(max = 30, message = "编码最多 30 个字符") String code,
                                  @Size(max = 30, message = "分类最多 30 个字符") String category,
                                  @Size(max = 60, message = "规格最多 60 个字符") String spec,
                                  @Size(max = 10, message = "单位最多 10 个字符") String unit,
                                  @NotNull(message = "请输入价格")
                                  @DecimalMin(value = "0.0", message = "价格不能为负数") BigDecimal price,
                                  @NotNull(message = "请输入库存")
                                  @Min(value = 0, message = "库存不能为负数")
                                  @Max(value = 1000000, message = "库存数值过大") Integer stock,
                                  @Min(value = 0, message = "预警线不能为负数")
                                  @Max(value = 1000000, message = "预警线数值过大") Integer warnStock,
                                  @Size(max = 60, message = "厂商最多 60 个字符") String manufacturer,
                                  @Min(value = 0, message = "状态不合法")
                                  @Max(value = 1, message = "状态不合法") Integer status) {
    }

    public record MedicineView(Long id, String name, String code, String category, String spec, String unit,
                               BigDecimal price, Integer stock, Integer warnStock, String manufacturer,
                               Integer status, boolean lowStock, LocalDateTime updatedAt) {
    }

    public record RestockRequest(@NotNull(message = "请输入入库数量")
                                 @Min(value = 1, message = "至少 1 件")
                                 @Max(value = 100000, message = "单次入库数量过大") Integer qty) {
    }

    /* ---------------- 消息与公告 ---------------- */

    public record MessageView(Long id, String type, String title, String content, String bizType, Long bizId,
                              Boolean isRead, LocalDateTime createdAt) {
    }

    public record NoticeRequest(@NotBlank(message = "请输入标题") @Size(max = 80, message = "标题最多 80 个字符")
                                String title,
                                @NotBlank(message = "请输入内容") @Size(max = 1000, message = "内容最多 1000 个字符")
                                String content,
                                @Size(max = 16, message = "类型不合法") String type,
                                @Min(value = 0, message = "状态不合法")
                                @Max(value = 1, message = "状态不合法") Integer status) {
    }

    public record NoticeView(Long id, String title, String content, String type, Integer status,
                             LocalDateTime createdAt) {
    }

    /* ---------------- 统计看板与报表 ---------------- */

    public record OverviewView(long ownerCount, long petCount, long vetCount, long todayAppointments,
                               long todayFinished, long waitingCount, long lowStockCount, long unpaidBills,
                               BigDecimal todayRevenue, BigDecimal monthRevenue, long totalAppointments) {
    }

    public record TrendPoint(String date, long appointments, long finished, BigDecimal revenue) {
    }

    public record DeptStatView(Long deptId, String deptName, long count) {
    }

    public record DashboardView(OverviewView overview, List<TrendPoint> trend, List<DeptStatView> deptStats,
                                List<AppointmentView> recent, List<MedicineView> lowStockList) {
    }

    /** 经营报表：日期维度趋势 + 科室 + 医生三张切片，字段与前端表格一一对应。 */
    public record ReportSummary(String from, String to, long appointments, long finished, long cancelled, long noShow,
                                long newOwners, long newPets, BigDecimal revenue, BigDecimal unpaid) {
    }

    public record VetStatRow(Long vetId, String vetName, String deptName, long appointments, long finished,
                             BigDecimal revenue) {
    }

    public record ReportView(ReportSummary summary, List<TrendPoint> daily, List<DeptStatView> byDept,
                             List<VetStatRow> byVet) {
    }
}
