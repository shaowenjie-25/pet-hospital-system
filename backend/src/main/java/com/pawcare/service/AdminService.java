package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.Appointment;
import com.pawcare.domain.Department;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.Medicine;
import com.pawcare.domain.Notice;
import com.pawcare.domain.Schedule;
import com.pawcare.domain.User;
import com.pawcare.domain.Vet;
import com.pawcare.repository.AppointmentRepository;
import com.pawcare.repository.BillRepository;
import com.pawcare.repository.DepartmentRepository;
import com.pawcare.repository.MedicineRepository;
import com.pawcare.repository.NoticeRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.ScheduleRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import com.pawcare.web.Dtos;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final VetRepository vetRepository;
    private final DepartmentRepository departmentRepository;
    private final ScheduleRepository scheduleRepository;
    private final AppointmentRepository appointmentRepository;
    private final BillRepository billRepository;
    private final MedicineRepository medicineRepository;
    private final NoticeRepository noticeRepository;
    private final AppointmentService appointmentService;
    private final CatalogService catalogService;
    private final PasswordEncoder passwordEncoder;

    public AdminService(UserRepository userRepository, PetRepository petRepository, VetRepository vetRepository,
                        DepartmentRepository departmentRepository, ScheduleRepository scheduleRepository,
                        AppointmentRepository appointmentRepository, BillRepository billRepository,
                        MedicineRepository medicineRepository, NoticeRepository noticeRepository,
                        AppointmentService appointmentService, CatalogService catalogService,
                        PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.petRepository = petRepository;
        this.vetRepository = vetRepository;
        this.departmentRepository = departmentRepository;
        this.scheduleRepository = scheduleRepository;
        this.appointmentRepository = appointmentRepository;
        this.billRepository = billRepository;
        this.medicineRepository = medicineRepository;
        this.noticeRepository = noticeRepository;
        this.appointmentService = appointmentService;
        this.catalogService = catalogService;
        this.passwordEncoder = passwordEncoder;
    }

    /* ------------------------- 数据看板 ------------------------- */

    public Dtos.DashboardView dashboard() {
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();
        LocalDateTime monthStart = YearMonth.from(today).atDay(1).atStartOfDay();

        Dtos.OverviewView overview = new Dtos.OverviewView(
                userRepository.countByRole(DomainConstants.Role.OWNER),
                petRepository.countByStatus(1),
                vetRepository.findByStatusOrderByIdAsc(1).size(),
                appointmentRepository.countByWorkDate(today),
                appointmentRepository.countByWorkDateAndStatus(today, DomainConstants.ApptStatus.FINISHED),
                appointmentRepository.countByWorkDateAndStatusIn(today, DomainConstants.ApptStatus.ACTIVE),
                medicineRepository.countLowStock(),
                billRepository.countByStatus(DomainConstants.BillStatus.UNPAID),
                billRepository.sumPaidBetween(dayStart, dayEnd),
                billRepository.sumPaidBetween(monthStart, dayEnd),
                appointmentRepository.count());

        List<Dtos.TrendPoint> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            long appts = appointmentRepository.countByWorkDate(d);
            long finished = appointmentRepository.countByWorkDateAndStatus(d, DomainConstants.ApptStatus.FINISHED);
            BigDecimal revenue = billRepository.sumPaidBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
            trend.add(new Dtos.TrendPoint(d.toString(), appts, finished, revenue));
        }

        Map<Long, String> deptNames = new HashMap<>();
        Map<Long, Long> deptCounts = new HashMap<>();
        departmentRepository.findAll().forEach(d -> deptNames.put(d.getId(), d.getName()));
        appointmentRepository.countGroupByDept(today.minusDays(6), today)
                .forEach(row -> deptCounts.put((Long) row[0], ((Number) row[1]).longValue()));
        List<Dtos.DeptStatView> deptStats = deptNames.entrySet().stream()
                .map(e -> new Dtos.DeptStatView(e.getKey(), e.getValue(), deptCounts.getOrDefault(e.getKey(), 0L)))
                .sorted(Comparator.comparingLong(Dtos.DeptStatView::count).reversed())
                .toList();

        List<Dtos.AppointmentView> recent = appointmentRepository.findTop8ByOrderByCreatedAtDesc().stream()
                .map(a -> appointmentService.toView(a, false)).toList();
        List<Dtos.MedicineView> lowStock = medicineRepository.findLowStock().stream().limit(6)
                .map(this::toMedicineView).toList();
        return new Dtos.DashboardView(overview, trend, deptStats, recent, lowStock);
    }

    /* ------------------------- 账号管理 ------------------------- */

    public List<Dtos.AdminUserView> users() {
        List<User> users = userRepository.findAll();
        users.sort(Comparator.comparing(User::getId));
        return users.stream().map(u -> {
            long pets = DomainConstants.Role.OWNER.equals(u.getRole())
                    ? petRepository.countByOwnerIdAndStatus(u.getId(), 1) : 0;
            String dept = vetRepository.findByUserId(u.getId())
                    .flatMap(v -> departmentRepository.findById(v.getDeptId()))
                    .map(Department::getName).orElse(null);
            return new Dtos.AdminUserView(u.getId(), u.getUsername(), u.getNickname(), u.getPhone(), u.getRole(),
                    u.getStatus(), u.getCreatedAt() == null ? null
                    : u.getCreatedAt().toLocalDate().toString(), pets, dept);
        }).toList();
    }

    @Transactional
    public Dtos.AdminUserView toggleUser(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> BizException.notFound("用户不存在"));
        if (DomainConstants.Role.ADMIN.equals(user.getRole())) {
            throw BizException.forbidden("不能禁用管理员账号");
        }
        user.setStatus(user.getStatus() != null && user.getStatus() == 1 ? 0 : 1);
        // 禁用或重新启用都让旧令牌失效，避免被禁用账号凭旧 token 继续访问。
        user.bumpTokenVersion();
        userRepository.save(user);
        return users().stream().filter(v -> v.id().equals(userId)).findFirst()
                .orElseThrow(() -> BizException.notFound("用户不存在"));
    }

    @Transactional
    public void resetPassword(Long userId, String password) {
        User user = userRepository.findById(userId).orElseThrow(() -> BizException.notFound("用户不存在"));
        user.setPassword(passwordEncoder.encode(password));
        user.bumpTokenVersion();
        userRepository.save(user);
    }

    /* ------------------------- 科室 ------------------------- */

    public List<Dtos.DepartmentView> departments() {
        return departmentRepository.findAllByOrderBySortNoAscIdAsc().stream()
                .map(d -> new Dtos.DepartmentView(d.getId(), d.getName(), d.getCode(), d.getDescription(),
                        d.getIcon(), d.getSortNo(), d.getStatus(),
                        vetRepository.findByDeptIdAndStatusOrderByIdAsc(d.getId(), 1).size()))
                .toList();
    }

    @Transactional
    public Dtos.DepartmentView createDepartment(Dtos.DepartmentRequest req) {
        if (departmentRepository.existsByCode(req.code().trim())) {
            throw BizException.conflict(40910, "科室编码已存在");
        }
        Department d = new Department();
        applyDepartment(d, req);
        Department saved = departmentRepository.save(d);
        return departments().stream().filter(v -> v.id().equals(saved.getId())).findFirst().orElseThrow();
    }

    @Transactional
    public Dtos.DepartmentView updateDepartment(Long id, Dtos.DepartmentRequest req) {
        Department d = departmentRepository.findById(id).orElseThrow(() -> BizException.notFound("科室不存在"));
        departmentRepository.findByCode(req.code().trim())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw BizException.conflict(40910, "科室编码已存在");
                });
        applyDepartment(d, req);
        departmentRepository.save(d);
        return departments().stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void deleteDepartment(Long id) {
        Department d = departmentRepository.findById(id).orElseThrow(() -> BizException.notFound("科室不存在"));
        // 停诊医生同样引用科室，若直接删除会成为孤儿数据。
        if (vetRepository.countByDeptId(id) > 0) {
            throw BizException.conflict(40911, "科室下仍有医生（含停诊），不能删除");
        }
        departmentRepository.delete(d);
    }

    private void applyDepartment(Department d, Dtos.DepartmentRequest req) {
        d.setName(req.name().trim());
        d.setCode(req.code().trim());
        d.setDescription(req.description());
        d.setIcon(req.icon());
        d.setSortNo(req.sortNo() == null ? 0 : req.sortNo());
        d.setStatus(req.status() == null ? 1 : req.status());
    }

    /* ------------------------- 医生 ------------------------- */

    public List<Dtos.VetView> vets() {
        return vetRepository.findAllByOrderByIdAsc().stream().map(catalogService::toVetView).toList();
    }

    @Transactional
    public Dtos.VetView createVet(Dtos.VetCreateRequest req) {
        if (userRepository.existsByUsername(req.username().trim())) {
            throw BizException.conflict(40903, "登录账号已被占用");
        }
        Department dept = departmentRepository.findById(req.deptId())
                .orElseThrow(() -> BizException.notFound("科室不存在"));
        User user = new User();
        user.setUsername(req.username().trim());
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setNickname(req.name().trim());
        user.setPhone(req.phone());
        user.setRole(DomainConstants.Role.VET);
        user.setStatus(1);
        User savedUser = userRepository.save(user);

        Vet vet = new Vet();
        vet.setUserId(savedUser.getId());
        vet.setDeptId(dept.getId());
        vet.setTitle(req.title() == null || req.title().isBlank() ? "住院医师" : req.title());
        vet.setSpecialty(req.specialty());
        vet.setIntro(req.intro());
        vet.setConsultFee(req.consultFee() == null ? new BigDecimal("30.00") : req.consultFee());
        vet.setDailyQuota(req.dailyQuota() == null ? 16 : req.dailyQuota());
        vet.setStatus(1);
        return catalogService.toVetView(vetRepository.save(vet));
    }

    @Transactional
    public Dtos.VetView updateVet(Long id, Dtos.VetUpdateRequest req) {
        Vet vet = vetRepository.findById(id).orElseThrow(() -> BizException.notFound("医生不存在"));
        Department dept = departmentRepository.findById(req.deptId())
                .orElseThrow(() -> BizException.notFound("科室不存在"));
        User user = userRepository.findById(vet.getUserId())
                .orElseThrow(() -> BizException.notFound("医生账号不存在"));
        user.setNickname(req.name().trim());
        user.setPhone(req.phone());
        userRepository.save(user);
        vet.setDeptId(dept.getId());
        vet.setTitle(req.title());
        vet.setSpecialty(req.specialty());
        vet.setIntro(req.intro());
        vet.setConsultFee(req.consultFee() == null ? vet.getConsultFee() : req.consultFee());
        vet.setDailyQuota(req.dailyQuota() == null ? vet.getDailyQuota() : req.dailyQuota());
        vet.setStatus(req.status() == null ? vet.getStatus() : req.status());
        return catalogService.toVetView(vetRepository.save(vet));
    }

    /* ------------------------- 排班 ------------------------- */

    public List<Dtos.ScheduleView> schedules(Long vetId, LocalDate from, LocalDate to) {
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(6) : to;
        List<Schedule> list = vetId == null
                ? scheduleRepository.findByWorkDateBetweenOrderByWorkDateAscPeriodAsc(start, end)
                : scheduleRepository.findByVetIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(vetId, start, end);
        return list.stream().map(catalogService::toScheduleView).toList();
    }

    @Transactional
    public int generateSchedules(Dtos.ScheduleGenerateRequest req) {
        Vet vet = vetRepository.findById(req.vetId()).orElseThrow(() -> BizException.notFound("医生不存在"));
        int days = req.days() == null ? 7 : Math.max(1, Math.min(req.days(), 14));
        int capacity = req.capacity() == null ? Math.max(4, vet.getDailyQuota() / 2) : req.capacity();
        if (capacity < 1 || capacity > 60) {
            throw BizException.badRequest("每个时段号源需在 1-60 之间");
        }
        LocalDate start = req.startDate() == null ? LocalDate.now() : req.startDate();
        if (start.isBefore(LocalDate.now())) {
            throw BizException.badRequest("起始日期不能早于今天");
        }
        LocalDate end = start.plusDays(days - 1L);
        // 一次查出已有排班，避免逐条 exists 的 check-then-act 与并发重复插入。
        java.util.Set<String> existing = scheduleRepository
                .findByVetIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(vet.getId(), start, end)
                .stream().map(s -> s.getWorkDate() + "#" + s.getPeriod())
                .collect(java.util.stream.Collectors.toSet());
        int created = 0;
        for (int i = 0; i < days; i++) {
            LocalDate date = start.plusDays(i);
            for (String period : DomainConstants.Period.ALL) {
                if (!existing.add(date + "#" + period)) {
                    continue;
                }
                Schedule s = new Schedule();
                s.setVetId(vet.getId());
                s.setWorkDate(date);
                s.setPeriod(period);
                s.setCapacity(capacity);
                s.setBooked(0);
                s.setStatus(1);
                scheduleRepository.save(s);
                created++;
            }
        }
        return created;
    }

    @Transactional
    public Dtos.ScheduleView updateSchedule(Long id, Dtos.ScheduleUpdateRequest req) {
        Schedule s = scheduleRepository.findById(id).orElseThrow(() -> BizException.notFound("排班不存在"));
        int capacity = req.capacity() == null ? s.getCapacity() : req.capacity();
        int status = req.status() == null ? s.getStatus() : req.status();
        int booked = s.getBooked() == null ? 0 : s.getBooked();
        if (capacity < booked) {
            throw BizException.badRequest("号源总量不能小于已预约数量 " + booked);
        }
        int updated = scheduleRepository.updateSlot(id, capacity, status, booked);
        if (updated == 0) {
            throw BizException.conflict(40916, "该时段已被新的预约占用，请刷新后重试");
        }
        return catalogService.toScheduleView(scheduleRepository.findById(id).orElseThrow());
    }

    @Transactional
    public void deleteSchedule(Long id) {
        Schedule s = scheduleRepository.findById(id).orElseThrow(() -> BizException.notFound("排班不存在"));
        if (s.getBooked() != null && s.getBooked() > 0) {
            throw BizException.conflict(40912, "该排班已有预约，不能删除，可改为停诊");
        }
        scheduleRepository.delete(s);
    }

    /* ------------------------- 药品 ------------------------- */

    public List<Dtos.MedicineView> medicines(String keyword) {
        List<Medicine> list = (keyword == null || keyword.isBlank())
                ? medicineRepository.findAllByOrderByNameAsc()
                : medicineRepository.findByNameContainingOrCodeContainingOrderByNameAsc(keyword.trim(), keyword.trim());
        return list.stream().map(this::toMedicineView).toList();
    }

    @Transactional
    public Dtos.MedicineView createMedicine(Dtos.MedicineRequest req) {
        String code = req.code() == null || req.code().isBlank()
                ? "M" + System.currentTimeMillis() : req.code().trim();
        if (medicineRepository.existsByCode(code)) {
            throw BizException.conflict(40913, "药品编码已存在");
        }
        Medicine m = new Medicine();
        m.setCode(code);
        applyMedicine(m, req);
        return toMedicineView(medicineRepository.save(m));
    }

    @Transactional
    public Dtos.MedicineView updateMedicine(Long id, Dtos.MedicineRequest req) {
        Medicine m = medicineRepository.findById(id).orElseThrow(() -> BizException.notFound("药品不存在"));
        String code = req.code() == null || req.code().isBlank() ? m.getCode() : req.code().trim();
        if (!code.equals(m.getCode()) && medicineRepository.existsByCode(code)) {
            throw BizException.conflict(40913, "药品编码已存在");
        }
        int expectedStock = m.getStock() == null ? 0 : m.getStock();
        int updated = medicineRepository.updateDetails(id, req.name().trim(), code, req.category(), req.spec(),
                req.unit() == null || req.unit().isBlank() ? "盒" : req.unit(), req.price(), req.stock(),
                req.warnStock() == null ? 10 : req.warnStock(), req.manufacturer(),
                req.status() == null ? 1 : req.status(), LocalDateTime.now(), expectedStock);
        if (updated == 0) {
            throw BizException.conflict(40915, "库存已被其他操作修改，请刷新后重试");
        }
        return toMedicineView(medicineRepository.findById(id).orElseThrow());
    }

    @Transactional
    public Dtos.MedicineView restock(Long id, int qty) {
        if (qty <= 0) {
            throw BizException.badRequest("入库数量必须大于 0");
        }
        medicineRepository.findById(id).orElseThrow(() -> BizException.notFound("药品不存在"));
        // 原子入库，避免和医生开方扣库存并发时互相覆盖。
        int updated = medicineRepository.increaseStock(id, qty);
        if (updated == 0) {
            throw BizException.notFound("药品不存在");
        }
        return toMedicineView(medicineRepository.findById(id).orElseThrow());
    }

    @Transactional
    public void deleteMedicine(Long id) {
        Medicine m = medicineRepository.findById(id).orElseThrow(() -> BizException.notFound("药品不存在"));
        m.setStatus(0);
        medicineRepository.save(m);
    }

    private void applyMedicine(Medicine m, Dtos.MedicineRequest req) {
        m.setName(req.name().trim());
        m.setCategory(req.category());
        m.setSpec(req.spec());
        m.setUnit(req.unit() == null || req.unit().isBlank() ? "盒" : req.unit());
        m.setPrice(req.price());
        m.setStock(req.stock());
        m.setWarnStock(req.warnStock() == null ? 10 : req.warnStock());
        m.setManufacturer(req.manufacturer());
        m.setStatus(req.status() == null ? 1 : req.status());
    }

    public Dtos.MedicineView toMedicineView(Medicine m) {
        boolean low = m.getStock() != null && m.getWarnStock() != null && m.getStock() <= m.getWarnStock();
        return new Dtos.MedicineView(m.getId(), m.getName(), m.getCode(), m.getCategory(), m.getSpec(), m.getUnit(),
                m.getPrice(), m.getStock(), m.getWarnStock(), m.getManufacturer(), m.getStatus(), low,
                m.getUpdatedAt());
    }

    /* ------------------------- 经营报表 ------------------------- */

    /**
     * 经营报表：区间汇总 + 每日趋势 + 科室分布 + 医生业绩。
     * 用于管理端“经营报表”页与 CSV 导出。
     */
    public Dtos.ReportView report(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(6) : from;
        if (start.isAfter(end)) {
            throw BizException.badRequest("开始日期不能晚于结束日期");
        }
        if (start.plusDays(92L).isBefore(end)) {
            throw BizException.badRequest("报表区间最多 92 天");
        }
        LocalDateTime fromTs = start.atStartOfDay();
        LocalDateTime toTs = end.plusDays(1).atStartOfDay();
        List<Appointment> appts = appointmentRepository.findByWorkDateBetween(start, end);

        long finished = appts.stream()
                .filter(a -> DomainConstants.ApptStatus.FINISHED.equals(a.getStatus())).count();
        long cancelled = appts.stream()
                .filter(a -> DomainConstants.ApptStatus.CANCELLED.equals(a.getStatus())).count();
        long noShow = appts.stream()
                .filter(a -> DomainConstants.ApptStatus.NO_SHOW.equals(a.getStatus())).count();
        BigDecimal revenue = billRepository.sumPaidBetween(fromTs, toTs);
        BigDecimal unpaid = billRepository.sumUnpaidBetween(fromTs, toTs);
        // 只统计宠物主人，避免把区间内新增的医生/管理员也算进“新增主人”。
        long newOwners = userRepository.countByRoleAndCreatedAtBetween(
                DomainConstants.Role.OWNER, fromTs, toTs);
        long newPets = petRepository.countByCreatedAtBetween(fromTs, toTs);
        Dtos.ReportSummary summary = new Dtos.ReportSummary(start.toString(), end.toString(), appts.size(), finished,
                cancelled, noShow, newOwners, newPets, revenue, unpaid);

        Map<String, BigDecimal> revenueByDay = new HashMap<>();
        billRepository.revenueByDay(fromTs, toTs).forEach(row ->
                revenueByDay.put(String.valueOf(row[0]), (BigDecimal) row[1]));
        Map<LocalDate, long[]> dailyCounts = new HashMap<>();
        for (Appointment a : appts) {
            long[] counts = dailyCounts.computeIfAbsent(a.getWorkDate(), k -> new long[2]);
            counts[0]++;
            if (DomainConstants.ApptStatus.FINISHED.equals(a.getStatus())) {
                counts[1]++;
            }
        }
        List<Dtos.TrendPoint> daily = new ArrayList<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            long[] counts = dailyCounts.getOrDefault(day, new long[2]);
            daily.add(new Dtos.TrendPoint(day.toString(), counts[0], counts[1],
                    revenueByDay.getOrDefault(day.toString(), BigDecimal.ZERO)));
        }

        Map<Long, String> deptNames = new HashMap<>();
        departmentRepository.findAll().forEach(d -> deptNames.put(d.getId(), d.getName()));
        Map<Long, Long> deptCounts = new HashMap<>();
        appts.forEach(a -> deptCounts.merge(a.getDeptId(), 1L, Long::sum));
        List<Dtos.DeptStatView> byDept = deptNames.entrySet().stream()
                .map(e -> new Dtos.DeptStatView(e.getKey(), e.getValue(), deptCounts.getOrDefault(e.getKey(), 0L)))
                .sorted(Comparator.comparingLong(Dtos.DeptStatView::count).reversed())
                .toList();

        Map<Long, Long> vetCounts = new HashMap<>();
        Map<Long, Long> vetFinished = new HashMap<>();
        for (Appointment a : appts) {
            vetCounts.merge(a.getVetId(), 1L, Long::sum);
            if (DomainConstants.ApptStatus.FINISHED.equals(a.getStatus())) {
                vetFinished.merge(a.getVetId(), 1L, Long::sum);
            }
        }
        Map<Long, BigDecimal> vetRevenue = new HashMap<>();
        billRepository.revenueByVet(fromTs, toTs).forEach(row -> {
            if (row[0] != null) {
                vetRevenue.put(((Number) row[0]).longValue(), (BigDecimal) row[1]);
            }
        });
        List<Dtos.VetStatRow> byVet = vetRepository.findAllByOrderByIdAsc().stream()
                .map(vet -> {
                    Dtos.VetView view = catalogService.toVetView(vet);
                    return new Dtos.VetStatRow(vet.getId(), view.name(), view.deptName(),
                            vetCounts.getOrDefault(vet.getId(), 0L),
                            vetFinished.getOrDefault(vet.getId(), 0L),
                            vetRevenue.getOrDefault(vet.getId(), BigDecimal.ZERO));
                }).toList();
        return new Dtos.ReportView(summary, daily, byDept, byVet);
    }

    /** 把报表转成 CSV 文本，由控制层补 BOM 后下载，Excel 可直接打开。 */
    public String reportCsv(Dtos.ReportView report) {
        StringBuilder sb = new StringBuilder();
        Dtos.ReportSummary s = report.summary();
        sb.append("宠康 PawCare 经营报表\r\n");
        sb.append("统计区间,").append(s.from()).append(',').append(s.to()).append("\r\n\r\n");

        sb.append("汇总指标,数值\r\n");
        sb.append("预约总量,").append(s.appointments()).append("\r\n");
        sb.append("完成就诊,").append(s.finished()).append("\r\n");
        sb.append("已取消,").append(s.cancelled()).append("\r\n");
        sb.append("爽约,").append(s.noShow()).append("\r\n");
        sb.append("新增主人,").append(s.newOwners()).append("\r\n");
        sb.append("新增宠物,").append(s.newPets()).append("\r\n");
        sb.append("实收金额,").append(s.revenue()).append("\r\n");
        sb.append("待收金额,").append(s.unpaid()).append("\r\n\r\n");

        sb.append("日期,预约数,完成数,实收金额\r\n");
        report.daily().forEach(p -> sb.append(p.date()).append(',').append(p.appointments()).append(',')
                .append(p.finished()).append(',').append(p.revenue()).append("\r\n"));
        sb.append("\r\n科室,预约数\r\n");
        report.byDept().forEach(d -> sb.append(csvCell(d.deptName())).append(',').append(d.count()).append("\r\n"));
        sb.append("\r\n医生,科室,预约数,完成数,实收金额\r\n");
        report.byVet().forEach(v -> sb.append(csvCell(v.vetName())).append(',').append(csvCell(v.deptName()))
                .append(',').append(v.appointments()).append(',').append(v.finished())
                .append(',').append(v.revenue()).append("\r\n"));
        return sb.toString();
    }

    private static String csvCell(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    /* ------------------------- 公告 ------------------------- */

    public List<Dtos.NoticeView> notices() {
        return noticeRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toNoticeView).toList();
    }

    @Transactional
    public Dtos.NoticeView createNotice(Dtos.NoticeRequest req) {
        Notice n = new Notice();
        applyNotice(n, req);
        return toNoticeView(noticeRepository.save(n));
    }

    @Transactional
    public Dtos.NoticeView updateNotice(Long id, Dtos.NoticeRequest req) {
        Notice n = noticeRepository.findById(id).orElseThrow(() -> BizException.notFound("公告不存在"));
        applyNotice(n, req);
        return toNoticeView(noticeRepository.save(n));
    }

    @Transactional
    public void deleteNotice(Long id) {
        Notice n = noticeRepository.findById(id).orElseThrow(() -> BizException.notFound("公告不存在"));
        noticeRepository.delete(n);
    }

    private void applyNotice(Notice n, Dtos.NoticeRequest req) {
        n.setTitle(req.title().trim());
        n.setContent(req.content().trim());
        n.setType(req.type() == null || req.type().isBlank() ? "SYSTEM" : req.type());
        n.setStatus(req.status() == null ? 1 : req.status());
    }

    private Dtos.NoticeView toNoticeView(Notice n) {
        return new Dtos.NoticeView(n.getId(), n.getTitle(), n.getContent(), n.getType(), n.getStatus(),
                n.getCreatedAt());
    }
}
