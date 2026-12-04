package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.Appointment;
import com.pawcare.domain.AppointmentLog;
import com.pawcare.domain.Bill;
import com.pawcare.domain.Department;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.MedicalRecord;
import com.pawcare.domain.Medicine;
import com.pawcare.domain.Pet;
import com.pawcare.domain.Prescription;
import com.pawcare.domain.PrescriptionItem;
import com.pawcare.domain.Schedule;
import com.pawcare.domain.User;
import com.pawcare.domain.Vet;
import com.pawcare.repository.AppointmentLogRepository;
import com.pawcare.repository.AppointmentRepository;
import com.pawcare.repository.BillRepository;
import com.pawcare.repository.DepartmentRepository;
import com.pawcare.repository.MedicalRecordRepository;
import com.pawcare.repository.MedicineRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.PrescriptionItemRepository;
import com.pawcare.repository.PrescriptionRepository;
import com.pawcare.repository.ScheduleRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import com.pawcare.security.LoginUser;
import com.pawcare.web.Dtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AppointmentService {
    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);
    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyMMddHHmmssSSS");

    private final AppointmentRepository appointmentRepository;
    private final AppointmentLogRepository logRepository;
    private final ScheduleRepository scheduleRepository;
    private final VetRepository vetRepository;
    private final DepartmentRepository departmentRepository;
    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final MedicalRecordRepository recordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionItemRepository prescriptionItemRepository;
    private final MedicineRepository medicineRepository;
    private final BillRepository billRepository;
    private final MessageService messageService;
    private final PetService petService;
    private final BillService billService;
    private final CatalogService catalogService;

    public AppointmentService(AppointmentRepository appointmentRepository, AppointmentLogRepository logRepository,
                              ScheduleRepository scheduleRepository, VetRepository vetRepository,
                              DepartmentRepository departmentRepository, PetRepository petRepository,
                              UserRepository userRepository, MedicalRecordRepository recordRepository,
                              PrescriptionRepository prescriptionRepository,
                              PrescriptionItemRepository prescriptionItemRepository,
                              MedicineRepository medicineRepository, BillRepository billRepository,
                              MessageService messageService, PetService petService, BillService billService,
                              CatalogService catalogService) {
        this.appointmentRepository = appointmentRepository;
        this.logRepository = logRepository;
        this.scheduleRepository = scheduleRepository;
        this.vetRepository = vetRepository;
        this.departmentRepository = departmentRepository;
        this.petRepository = petRepository;
        this.userRepository = userRepository;
        this.recordRepository = recordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.prescriptionItemRepository = prescriptionItemRepository;
        this.medicineRepository = medicineRepository;
        this.billRepository = billRepository;
        this.messageService = messageService;
        this.petService = petService;
        this.billService = billService;
        this.catalogService = catalogService;
    }

    /* ------------------------- 预约 ------------------------- */

    @Transactional
    public Dtos.AppointmentView create(LoginUser user, Dtos.CreateAppointmentRequest request) {
        if (!DomainConstants.Role.OWNER.equals(user.role())) {
            throw BizException.forbidden("只有宠物主人可以预约挂号");
        }
        Pet pet = petService.requireOwned(user, request.petId());
        Schedule schedule = scheduleRepository.findById(request.scheduleId())
                .orElseThrow(() -> BizException.notFound("排班不存在或已下架"));
        validateBookable(schedule);
        Vet vet = vetRepository.findById(schedule.getVetId())
                .orElseThrow(() -> BizException.notFound("医生不存在"));
        if (vet.getStatus() == null || vet.getStatus() != 1) {
            throw BizException.badRequest("该医生暂停接诊");
        }
        // 先占号源：UPDATE 会对排班行加写锁，同一时段的并发预约在这里串行化，
        // 之后的重复预约判断与取号都不会互相踩踏。
        int reserved = scheduleRepository.reserve(schedule.getId());
        if (reserved == 0 && schedule.getBooked() > schedule.getCapacity()) {
            throw BizException.conflict(40901, "该时段号源已满，请选择其他时段");
        }
        boolean sameSlot = appointmentRepository
                .findByPetIdAndWorkDateAndPeriodAndStatusIn(pet.getId(), schedule.getWorkDate(),
                        schedule.getPeriod(), DomainConstants.ApptStatus.ACTIVE)
                .stream().anyMatch(a -> Objects.equals(a.getScheduleId(), schedule.getId()));
        if (sameSlot) {
            throw BizException.conflict(40902, "这只宠物在该时段已有预约，请勿重复提交");
        }
        int queueNo = appointmentRepository.maxQueueNo(schedule.getId()) + 1;
        Appointment appt = new Appointment();
        appt.setApptNo("A" + LocalDateTime.now().format(NO_FMT) + String.format("%03d",
                ThreadLocalRandom.current().nextInt(1000)));
        appt.setOwnerId(user.id());
        appt.setPetId(pet.getId());
        appt.setVetId(vet.getId());
        appt.setDeptId(vet.getDeptId());
        appt.setScheduleId(schedule.getId());
        appt.setWorkDate(schedule.getWorkDate());
        appt.setPeriod(schedule.getPeriod());
        appt.setQueueNo(queueNo);
        appt.setSymptom(request.symptom());
        appt.setStatus(DomainConstants.ApptStatus.BOOKED);
        appt.setFee(vet.getConsultFee());
        appt.setSource("H5");
        Appointment saved = appointmentRepository.save(appt);
        log.info("预约创建：单号={} 主人={} 宠物={} 医生={} 日期={} 时段={}",
                saved.getApptNo(), user.id(), pet.getName(), vetName(vet), schedule.getWorkDate(), schedule.getPeriod());
        addLog(saved.getId(), null, DomainConstants.ApptStatus.BOOKED, user, "主人提交预约挂号");

        String slot = schedule.getWorkDate() + " " + DomainConstants.Period.text(schedule.getPeriod());
        messageService.send(user.id(), "APPOINTMENT", "预约成功",
                "已为 " + pet.getName() + " 预约 " + vetName(vet) + "，时间 " + slot + "，取号 "
                        + queueNo + " 号，请提前 10 分钟到院签到。", "APPOINTMENT", saved.getId());
        messageService.send(vet.getUserId(), "APPOINTMENT", "新的预约",
                pet.getName() + "（" + pet.getSpecies() + "）预约了 " + slot + " 的门诊，主诉："
                        + (request.symptom() == null || request.symptom().isBlank() ? "未填写" : request.symptom()),
                "APPOINTMENT", saved.getId());
        return toView(saved, true);
    }

    /**
     * 预约改期：只能改到同一医生的其他时段；新时段原子占号、旧时段释放，
     * 全程在一笔事务里，任何一步失败都不会留下“占了两头”的脏数据。
     */
    @Transactional
    public Dtos.AppointmentView reschedule(LoginUser user, Long id, Dtos.RescheduleRequest request) {
        if (!DomainConstants.Role.OWNER.equals(user.role())) {
            throw BizException.forbidden("只有宠物主人可以改期");
        }
        Appointment appt = requireAppointmentForUpdate(id);
        if (!appt.getOwnerId().equals(user.id())) {
            throw BizException.notFound("预约不存在");
        }
        if (!DomainConstants.ApptStatus.BOOKED.equals(appt.getStatus())) {
            throw BizException.conflict(40917, "只有“已预约”状态的预约可以改期");
        }
        Long oldScheduleId = appt.getScheduleId();
        Long petId = appt.getPetId();
        Long vetId = appt.getVetId();
        Schedule target = scheduleRepository.findById(request.scheduleId())
                .orElseThrow(() -> BizException.notFound("排班不存在或已下架"));
        if (target.getId().equals(oldScheduleId)) {
            throw BizException.badRequest("当前已经是该时段，无需改期");
        }
        if (!target.getVetId().equals(vetId)) {
            throw BizException.badRequest("改期请选择同一位医生的号源，如需换医生请取消后重新预约");
        }
        validateBookable(target);
        int reserved = scheduleRepository.reserve(target.getId());
        if (reserved == 0) {
            throw BizException.conflict(40901, "该时段号源已满，请选择其他时段");
        }
        boolean duplicated = appointmentRepository
                .findByPetIdAndWorkDateAndPeriodAndStatusIn(petId, target.getWorkDate(),
                        target.getPeriod(), DomainConstants.ApptStatus.ACTIVE)
                .stream().anyMatch(a -> Objects.equals(a.getScheduleId(), target.getId()));
        if (duplicated) {
            throw BizException.conflict(40902, "这只宠物在该时段已有预约，请选择其他时段");
        }
        scheduleRepository.release(oldScheduleId);
        int queueNo = appointmentRepository.maxQueueNo(target.getId()) + 1;
        appt.setScheduleId(target.getId());
        appt.setWorkDate(target.getWorkDate());
        appt.setPeriod(target.getPeriod());
        appt.setQueueNo(queueNo);
        appointmentRepository.save(appt);
        addLog(appt.getId(), DomainConstants.ApptStatus.BOOKED, DomainConstants.ApptStatus.BOOKED, user,
                "主人改期至 " + target.getWorkDate() + " " + DomainConstants.Period.text(target.getPeriod()));
        String slot = target.getWorkDate() + " " + DomainConstants.Period.text(target.getPeriod());
        Pet pet = petRepository.findById(petId).orElse(null);
        messageService.send(user.id(), "APPOINTMENT", "改期成功",
                "预约 " + appt.getApptNo() + " 已改到 " + slot + "，取号 " + queueNo + " 号。",
                "APPOINTMENT", appt.getId());
        messageService.send(vetUserId(vetId), "APPOINTMENT", "预约改期",
                (pet == null ? "一位患者" : pet.getName()) + " 的预约 " + appt.getApptNo() + " 改到 " + slot + "。",
                "APPOINTMENT", appt.getId());
        return toView(appt, true);
    }

    public List<Dtos.AppointmentView> list(LoginUser user, String status) {        List<Appointment> list;
        if (DomainConstants.Role.ADMIN.equals(user.role())) {
            list = (status == null || status.isBlank())
                    ? appointmentRepository.findAllByOrderByCreatedAtDesc()
                    : appointmentRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (DomainConstants.Role.VET.equals(user.role())) {
            Vet vet = requireVetProfile(user);
            list = appointmentRepository.findByVetIdOrderByCreatedAtDesc(vet.getId());
            if (status != null && !status.isBlank()) {
                list = list.stream().filter(a -> status.equals(a.getStatus())).toList();
            }
        } else {
            list = (status == null || status.isBlank())
                    ? appointmentRepository.findByOwnerIdOrderByCreatedAtDesc(user.id())
                    : appointmentRepository.findByOwnerIdAndStatusOrderByCreatedAtDesc(user.id(), status);
        }
        return list.stream().map(a -> toView(a, false)).toList();
    }

    public Dtos.AppointmentView detail(LoginUser user, Long id) {
        Appointment appt = requireAppointment(id);
        assertViewable(user, appt);
        return toView(appt, true);
    }

    @Transactional
    public Dtos.AppointmentView cancel(LoginUser user, Long id, Dtos.CancelRequest request) {
        Appointment appt = requireAppointmentForUpdate(id);
        boolean owner = DomainConstants.Role.OWNER.equals(user.role()) && appt.getOwnerId().equals(user.id());
        boolean admin = DomainConstants.Role.ADMIN.equals(user.role());
        if (!owner && !admin) {
            throw BizException.forbidden("无权取消该预约");
        }
        boolean cancelable = DomainConstants.ApptStatus.BOOKED.equals(appt.getStatus())
                || (admin && DomainConstants.ApptStatus.CHECKED_IN.equals(appt.getStatus()));
        if (!cancelable) {
            throw BizException.conflict(40907, "当前状态不能取消预约");
        }
        String from = appt.getStatus();
        String reason = request == null || request.reason() == null || request.reason().isBlank()
                ? (owner ? "主人取消" : "管理员取消") : request.reason().trim();
        appt.setStatus(DomainConstants.ApptStatus.CANCELLED);
        appt.setCancelReason(reason);
        appt.setCancelledAt(LocalDateTime.now());
        appointmentRepository.save(appt);
        scheduleRepository.release(appt.getScheduleId());
        addLog(appt.getId(), from, appt.getStatus(), user, reason);
        log.info("预约取消：单号={} 操作人={} 原因={}", appt.getApptNo(), user.id(), reason);
        if (!owner) {
            messageService.send(appt.getOwnerId(), "APPOINTMENT", "预约已取消",
                    "预约 " + appt.getApptNo() + " 已被院方取消：" + reason, "APPOINTMENT", appt.getId());
        }
        messageService.send(vetUserId(appt.getVetId()), "APPOINTMENT", "预约已取消",
                "预约 " + appt.getApptNo() + " 已取消：" + reason, "APPOINTMENT", appt.getId());
        return toView(appt, true);
    }

    @Transactional
    public Dtos.AppointmentView checkIn(LoginUser user, Long id) {
        Appointment appt = requireAppointmentForUpdate(id);
        boolean admin = DomainConstants.Role.ADMIN.equals(user.role());
        if (!admin) {
            Vet vet = requireVetProfile(user);
            if (!appt.getVetId().equals(vet.getId())) {
                throw BizException.forbidden("只能操作分配给自己的预约");
            }
        }
        if (!DomainConstants.ApptStatus.BOOKED.equals(appt.getStatus())) {
            throw BizException.conflict(40908, "当前状态不能签到");
        }
        String from = appt.getStatus();
        appt.setStatus(DomainConstants.ApptStatus.CHECKED_IN);
        appt.setCheckedInAt(LocalDateTime.now());
        appointmentRepository.save(appt);
        addLog(appt.getId(), from, appt.getStatus(), user, admin ? "前台确认到院签到" : "医生确认到院签到");
        log.info("预约签到：单号={} 操作人={}", appt.getApptNo(), user.id());
        messageService.send(appt.getOwnerId(), "APPOINTMENT", "签到成功",
                "预约 " + appt.getApptNo() + " 已签到，候诊号 " + appt.getQueueNo() + "，请留意叫号。",
                "APPOINTMENT", appt.getId());
        return toView(appt, true);
    }

    @Transactional
    public Dtos.AppointmentView start(LoginUser user, Long id) {
        Vet vet = requireVetProfile(user);
        Appointment appt = requireAppointmentForUpdate(id);
        if (!appt.getVetId().equals(vet.getId())) {
            throw BizException.forbidden("只能操作分配给自己的预约");
        }
        if (!DomainConstants.ApptStatus.CHECKED_IN.equals(appt.getStatus())) {
            throw BizException.conflict(40908, "请先为宠物签到后再开始接诊");
        }
        String from = appt.getStatus();
        appt.setStatus(DomainConstants.ApptStatus.IN_CONSULT);
        appt.setStartedAt(LocalDateTime.now());
        appointmentRepository.save(appt);
        addLog(appt.getId(), from, appt.getStatus(), user, "医生开始接诊");
        messageService.send(appt.getOwnerId(), "APPOINTMENT", "医生开始接诊",
                "医生已开始为您的宠物看诊，请保持电话畅通。", "APPOINTMENT", appt.getId());
        return toView(appt, true);
    }

    /**
     * 完成就诊：写病历、开处方（扣库存）、生成账单，三步在同一事务里，任何一步失败整体回滚。
     */
    @Transactional
    public Dtos.AppointmentView finish(LoginUser user, Long id, Dtos.FinishAppointmentRequest request) {
        Vet vet = requireVetProfile(user);
        Appointment appt = requireAppointmentForUpdate(id);
        if (!appt.getVetId().equals(vet.getId())) {
            throw BizException.forbidden("只能操作分配给自己的预约");
        }
        if (!DomainConstants.ApptStatus.IN_CONSULT.equals(appt.getStatus())) {
            throw BizException.conflict(40908, "只有接诊中的预约才能完成");
        }
        if (recordRepository.findByAppointmentId(appt.getId()).isPresent()) {
            throw BizException.conflict(40909, "该预约已生成病历，请勿重复提交");
        }

        MedicalRecord record = new MedicalRecord();
        record.setAppointmentId(appt.getId());
        record.setPetId(appt.getPetId());
        record.setVetId(vet.getId());
        record.setOwnerId(appt.getOwnerId());
        record.setChiefComplaint(request.chiefComplaint());
        record.setTemperature(request.temperature());
        record.setWeightKg(request.weightKg());
        record.setDiagnosis(request.diagnosis());
        record.setTreatment(request.treatment());
        record.setAdvice(request.advice());
        record.setFollowUpDate(request.followUpDate());
        MedicalRecord savedRecord = recordRepository.save(record);

        BigDecimal medicineFee = BigDecimal.ZERO;
        Prescription prescription = null;
        if (request.items() != null && !request.items().isEmpty()) {
            prescription = new Prescription();
            prescription.setRecordId(savedRecord.getId());
            prescription.setAppointmentId(appt.getId());
            prescription.setPetId(appt.getPetId());
            prescription.setVetId(vet.getId());
            prescription.setStatus("DISPENSED");
            prescription.setTotalAmount(BigDecimal.ZERO);
            prescription = prescriptionRepository.save(prescription);
            for (Dtos.RxItem item : request.items()) {
                Medicine medicine = medicineRepository.findById(item.medicineId())
                        .filter(m -> m.getStatus() != null && m.getStatus() == 1)
                        .orElseThrow(() -> BizException.badRequest("药品不存在或已停用"));
                int qty = item.qty() == null ? 0 : item.qty();
                if (qty <= 0) {
                    throw BizException.badRequest("药品数量必须大于 0");
                }
                int deducted = medicineRepository.deductStock(medicine.getId(), qty);
                if (deducted == 0) {
                    throw BizException.conflict(40905, "药品「" + medicine.getName() + "」库存不足，请调整处方");
                }
                BigDecimal amount = medicine.getPrice().multiply(BigDecimal.valueOf(qty))
                        .setScale(2, RoundingMode.HALF_UP);
                PrescriptionItem pi = new PrescriptionItem();
                pi.setPrescriptionId(prescription.getId());
                pi.setMedicineId(medicine.getId());
                pi.setMedicineName(medicine.getName());
                pi.setSpec(medicine.getSpec());
                pi.setUnit(medicine.getUnit());
                pi.setQty(qty);
                pi.setUnitPrice(medicine.getPrice());
                pi.setAmount(amount);
                pi.setDosage(item.dosage());
                pi.setDays(item.days());
                prescriptionItemRepository.save(pi);
                medicineFee = medicineFee.add(amount);
            }
            prescription.setTotalAmount(medicineFee);
            prescriptionRepository.save(prescription);
        }

        String from = appt.getStatus();
        appt.setStatus(DomainConstants.ApptStatus.FINISHED);
        appt.setFinishedAt(LocalDateTime.now());
        appointmentRepository.save(appt);

        Bill bill = new Bill();
        bill.setBillNo("B" + LocalDateTime.now().format(NO_FMT) + String.format("%03d",
                ThreadLocalRandom.current().nextInt(1000)));
        bill.setAppointmentId(appt.getId());
        bill.setOwnerId(appt.getOwnerId());
        bill.setPetId(appt.getPetId());
        bill.setVetId(vet.getId());
        bill.setConsultFee(appt.getFee() == null ? BigDecimal.ZERO : appt.getFee());
        bill.setMedicineFee(medicineFee);
        bill.setOtherFee(BigDecimal.ZERO);
        bill.setTotalAmount(bill.getConsultFee().add(medicineFee));
        bill.setStatus(DomainConstants.BillStatus.UNPAID);
        bill.setRemark("门诊结束后自动生成");
        Bill savedBill = billRepository.save(bill);

        addLog(appt.getId(), from, appt.getStatus(), user,
                "完成接诊，诊断：" + request.diagnosis());
        log.info("接诊完成：单号={} 医生={} 账单={} 金额={}",
                appt.getApptNo(), user.id(), savedBill.getBillNo(), savedBill.getTotalAmount());
        Pet pet = petRepository.findById(appt.getPetId()).orElse(null);
        messageService.send(appt.getOwnerId(), "BILL", "就诊完成，请支付",
                (pet == null ? "您的宠物" : pet.getName()) + " 已完成就诊，本次费用 ¥"
                        + savedBill.getTotalAmount().stripTrailingZeros().toPlainString()
                        + "（诊费 ¥" + savedBill.getConsultFee().stripTrailingZeros().toPlainString()
                        + "，药费 ¥" + savedBill.getMedicineFee().stripTrailingZeros().toPlainString()
                        + "），请在我的账单中支付。", "BILL", savedBill.getId());
        return toView(appt, true);
    }

    /* ------------------------- 定时任务支撑 ------------------------- */

    /**
     * 把“已过就诊日期但仍未签到”的预约标记为爽约并释放号源。
     * 由 {@link ClinicTaskService} 每天定时调用，返回本次处理的条数。
     */
    @Transactional
    public int markNoShowBefore(LocalDate date) {
        List<Appointment> candidates = appointmentRepository
                .findByWorkDateBeforeAndStatusIn(date, List.of(DomainConstants.ApptStatus.BOOKED));
        int changed = 0;
        for (Appointment candidate : candidates) {
            Appointment appt = requireAppointmentForUpdate(candidate.getId());
            if (!DomainConstants.ApptStatus.BOOKED.equals(appt.getStatus())) {
                continue;
            }
            appt.setStatus(DomainConstants.ApptStatus.NO_SHOW);
            appt.setCancelReason("就诊日已过且未签到，系统自动标记爽约");
            appointmentRepository.save(appt);
            scheduleRepository.release(appt.getScheduleId());
            addSystemLog(appt.getId(), DomainConstants.ApptStatus.BOOKED, DomainConstants.ApptStatus.NO_SHOW,
                    "系统自动标记爽约并释放号源");
            messageService.send(appt.getOwnerId(), "APPOINTMENT", "预约已爽约",
                    "预约 " + appt.getApptNo() + " 已过就诊日期且未签到，系统已标记为爽约。如需就诊请重新预约。",
                    "APPOINTMENT", appt.getId());
            changed++;
        }
        return changed;
    }

    private void addSystemLog(Long apptId, String from, String to, String remark) {
        AppointmentLog log = new AppointmentLog();
        log.setAppointmentId(apptId);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorRole("SYSTEM");
        log.setRemark(remark);
        logRepository.save(log);
    }

    /* ------------------------- 患者档案 ------------------------- */

    /**
     * 某只宠物的历史就诊记录（含病历与处方）。主人看自己的宠物，医生看接诊过的患者。
     */
    public List<Dtos.AppointmentView> petHistory(LoginUser user, Long petId) {
        petService.requireVisible(user, petId);
        return appointmentRepository.findByPetIdOrderByWorkDateDescCreatedAtDesc(petId).stream()
                .map(a -> toView(a, true))
                .toList();
    }

    /* ------------------------- 医生工作台 ------------------------- */

    public Dtos.VetConsoleView console(LoginUser user) {
        Vet vet = requireVetProfile(user);
        LocalDate today = LocalDate.now();
        // 取消/爽约的预约不再占用门诊队列，也不计入医生当天的患者数与完成数。
        List<Appointment> todayList = appointmentRepository
                .findByVetIdAndWorkDateOrderByQueueNoAsc(vet.getId(), today).stream()
                .filter(a -> !DomainConstants.ApptStatus.CANCELLED.equals(a.getStatus())
                        && !DomainConstants.ApptStatus.NO_SHOW.equals(a.getStatus()))
                .toList();
        List<Dtos.AppointmentView> queue = todayList.stream().map(a -> toView(a, false)).toList();
        long waiting = todayList.stream()
                .filter(a -> DomainConstants.ApptStatus.BOOKED.equals(a.getStatus())
                        || DomainConstants.ApptStatus.CHECKED_IN.equals(a.getStatus())).count();
        long inConsult = todayList.stream()
                .filter(a -> DomainConstants.ApptStatus.IN_CONSULT.equals(a.getStatus())).count();
        long finished = todayList.stream()
                .filter(a -> DomainConstants.ApptStatus.FINISHED.equals(a.getStatus())).count();
        long patients = todayList.stream().map(Appointment::getPetId).distinct().count();
        BigDecimal revenue = billRepository.sumPaidByVetBetween(vet.getId(),
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        long finishedTotal = appointmentRepository.countByVetIdAndStatus(vet.getId(),
                DomainConstants.ApptStatus.FINISHED);
        Dtos.VetStatsView stats = new Dtos.VetStatsView(todayList.size(), waiting, inConsult, finished,
                finishedTotal, revenue, patients);
        return new Dtos.VetConsoleView(catalogService.toVetView(vet), queue, stats,
                catalogService.upcomingForVet(user.id()));
    }

    /* ------------------------- 视图与权限 ------------------------- */

    public Appointment requireAppointment(Long id) {
        return appointmentRepository.findById(id).orElseThrow(() -> BizException.notFound("预约不存在"));
    }

    /** 状态流转前对预约行加锁，避免并发重复签到/重复完成。 */
    public Appointment requireAppointmentForUpdate(Long id) {
        return appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> BizException.notFound("预约不存在"));
    }

    /** 校验排班是否可约：开放、未过期、在 7 天窗口内、未过当日截止时间。 */
    private void validateBookable(Schedule schedule) {
        if (schedule.getStatus() == null || schedule.getStatus() != 1) {
            throw BizException.badRequest("该时段医生已停诊，请选择其他时段");
        }
        LocalDate today = LocalDate.now();
        if (schedule.getWorkDate().isBefore(today)) {
            throw BizException.badRequest("不能预约已过去的日期");
        }
        if (schedule.getWorkDate().isAfter(today.plusDays(7))) {
            throw BizException.badRequest("最多只能预约未来 7 天");
        }
        LocalTime now = LocalTime.now();
        if (schedule.getWorkDate().equals(today) && DomainConstants.Period.AM.equals(schedule.getPeriod())
                && now.isAfter(LocalTime.of(11, 30))) {
            throw BizException.badRequest("今日上午号已截止，请预约下午或其他日期");
        }
        if (schedule.getWorkDate().equals(today) && DomainConstants.Period.PM.equals(schedule.getPeriod())
                && now.isAfter(LocalTime.of(16, 30))) {
            throw BizException.badRequest("今日下午号已截止，请预约明天");
        }
    }

    public Vet requireVetProfile(LoginUser user) {
        if (!DomainConstants.Role.VET.equals(user.role())) {
            throw BizException.forbidden("只有医生可以执行该操作");
        }
        return vetRepository.findByUserId(user.id())
                .orElseThrow(() -> BizException.forbidden("当前账号未绑定医生档案"));
    }

    private void assertViewable(LoginUser user, Appointment appt) {
        switch (user.role()) {
            case DomainConstants.Role.ADMIN -> {
            }
            case DomainConstants.Role.OWNER -> {
                if (!appt.getOwnerId().equals(user.id())) {
                    throw BizException.notFound("预约不存在");
                }
            }
            case DomainConstants.Role.VET -> {
                Vet vet = vetRepository.findByUserId(user.id()).orElse(null);
                if (vet == null || !appt.getVetId().equals(vet.getId())) {
                    throw BizException.notFound("预约不存在");
                }
            }
            default -> throw BizException.forbidden("无权访问该预约");
        }
    }

    private void addLog(Long apptId, String from, String to, LoginUser operator, String remark) {
        AppointmentLog log = new AppointmentLog();
        log.setAppointmentId(apptId);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorId(operator.id());
        log.setOperatorRole(operator.role());
        log.setRemark(remark);
        logRepository.save(log);
    }

    private String vetName(Vet vet) {
        return userRepository.findById(vet.getUserId()).map(User::getNickname).orElse("医生");
    }

    private Long vetUserId(Long vetId) {
        return vetRepository.findById(vetId).map(Vet::getUserId).orElse(null);
    }

    public Dtos.AppointmentView toView(Appointment appt, boolean detail) {
        User owner = userRepository.findById(appt.getOwnerId()).orElse(null);
        Pet pet = petRepository.findById(appt.getPetId()).orElse(null);
        Vet vet = vetRepository.findById(appt.getVetId()).orElse(null);
        User vetUser = vet == null ? null : userRepository.findById(vet.getUserId()).orElse(null);
        Department dept = departmentRepository.findById(appt.getDeptId()).orElse(null);

        Dtos.MedicalRecordView recordView = null;
        Dtos.PrescriptionView prescriptionView = null;
        Dtos.BillView billView = null;
        List<Dtos.AppointmentLogView> logs = List.of();
        if (detail) {
            recordView = recordRepository.findByAppointmentId(appt.getId()).map(r -> new Dtos.MedicalRecordView(
                    r.getId(), r.getChiefComplaint(), r.getTemperature(), r.getWeightKg(), r.getDiagnosis(),
                    r.getTreatment(), r.getAdvice(), r.getFollowUpDate(), r.getCreatedAt())).orElse(null);
            prescriptionView = prescriptionRepository.findByAppointmentId(appt.getId()).map(rx -> {
                List<Dtos.PrescriptionItemView> items = prescriptionItemRepository
                        .findByPrescriptionIdOrderByIdAsc(rx.getId()).stream()
                        .map(i -> new Dtos.PrescriptionItemView(i.getId(), i.getMedicineId(), i.getMedicineName(),
                                i.getSpec(), i.getUnit(), i.getQty(), i.getUnitPrice(), i.getAmount(),
                                i.getDosage(), i.getDays())).toList();
                return new Dtos.PrescriptionView(rx.getId(), rx.getTotalAmount(), rx.getStatus(), items);
            }).orElse(null);
            billView = billRepository.findByAppointmentId(appt.getId()).map(billService::toView).orElse(null);
            logs = logRepository.findByAppointmentIdOrderByCreatedAtAsc(appt.getId()).stream()
                    .map(l -> new Dtos.AppointmentLogView(l.getId(), l.getFromStatus(), l.getToStatus(),
                            l.getOperatorRole(), l.getRemark(), l.getCreatedAt())).toList();
        }
        return new Dtos.AppointmentView(appt.getId(), appt.getApptNo(), appt.getOwnerId(),
                owner == null ? "—" : owner.getNickname(), owner == null ? null : owner.getPhone(),
                appt.getPetId(), pet == null ? "—" : pet.getName(), pet == null ? null : pet.getSpecies(),
                pet == null ? null : pet.getBreed(),
                appt.getVetId(), vetUser == null ? "—" : vetUser.getNickname(), vet == null ? null : vet.getTitle(),
                appt.getDeptId(), dept == null ? "—" : dept.getName(), appt.getWorkDate(), appt.getPeriod(),
                appt.getQueueNo(), appt.getSymptom(), appt.getStatus(), appt.getFee(), appt.getCreatedAt(),
                appt.getCheckedInAt(), appt.getStartedAt(), appt.getFinishedAt(), appt.getCancelledAt(),
                appt.getCancelReason(), recordView, prescriptionView, billView, logs);
    }
}
