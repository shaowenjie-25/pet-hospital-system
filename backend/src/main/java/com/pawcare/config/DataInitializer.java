package com.pawcare.config;

import com.pawcare.domain.Appointment;
import com.pawcare.domain.AppointmentLog;
import com.pawcare.domain.Bill;
import com.pawcare.domain.Department;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.MedicalRecord;
import com.pawcare.domain.Medicine;
import com.pawcare.domain.Message;
import com.pawcare.domain.Notice;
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
import com.pawcare.repository.MessageRepository;
import com.pawcare.repository.NoticeRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.PrescriptionItemRepository;
import com.pawcare.repository.PrescriptionRepository;
import com.pawcare.repository.ScheduleRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 首次启动写入演示数据：5 个科室、5 位医生、3 位主人、3 只宠物、12 种药品、
 * 一周排班以及覆盖"待就诊/已签到/已完成/待支付"的示例预约与账单。
 */
@Component
public class DataInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final DepartmentRepository departmentRepository;
    private final VetRepository vetRepository;
    private final ScheduleRepository scheduleRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentLogRepository logRepository;
    private final MedicalRecordRepository recordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionItemRepository prescriptionItemRepository;
    private final MedicineRepository medicineRepository;
    private final BillRepository billRepository;
    private final MessageRepository messageRepository;
    private final NoticeRepository noticeRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PetRepository petRepository,
                           DepartmentRepository departmentRepository, VetRepository vetRepository,
                           ScheduleRepository scheduleRepository, AppointmentRepository appointmentRepository,
                           AppointmentLogRepository logRepository, MedicalRecordRepository recordRepository,
                           PrescriptionRepository prescriptionRepository,
                           PrescriptionItemRepository prescriptionItemRepository,
                           MedicineRepository medicineRepository, BillRepository billRepository,
                           MessageRepository messageRepository, NoticeRepository noticeRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.petRepository = petRepository;
        this.departmentRepository = departmentRepository;
        this.vetRepository = vetRepository;
        this.scheduleRepository = scheduleRepository;
        this.appointmentRepository = appointmentRepository;
        this.logRepository = logRepository;
        this.recordRepository = recordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.prescriptionItemRepository = prescriptionItemRepository;
        this.medicineRepository = medicineRepository;
        this.billRepository = billRepository;
        this.messageRepository = messageRepository;
        this.noticeRepository = noticeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("数据库已有数据，跳过演示数据初始化");
            ensureRollingSchedules();
            return;
        }
        LocalDate today = LocalDate.now();

        User admin = user("admin", "admin123", "张院长", "13900000001", DomainConstants.Role.ADMIN);
        User owner1 = user("user", "user123", "林小满", "13800001111", DomainConstants.Role.OWNER);
        User owner2 = user("user2", "user123", "陈嘉树", "13800002222", DomainConstants.Role.OWNER);
        User vetU1 = user("vet1", "vet123", "苏晓禾", "13700003333", DomainConstants.Role.VET);
        User vetU2 = user("vet2", "vet123", "周砚清", "13700004444", DomainConstants.Role.VET);
        User vetU3 = user("vet3", "vet123", "何知夏", "13700005555", DomainConstants.Role.VET);
        User vetU4 = user("vet4", "vet123", "顾南亭", "13700006666", DomainConstants.Role.VET);
        User vetU5 = user("vet5", "vet123", "沈知遥", "13700007777", DomainConstants.Role.VET);

        Department nei = dept("内科", "NEIKE", "犬猫消化、呼吸、泌尿等内科疾病诊治", "🩺", 1);
        Department wai = dept("外科", "WAIKE", "绝育、创伤、骨科与软组织手术", "🔪", 2);
        Department pi = dept("皮肤科", "PIFU", "皮肤病、过敏、寄生虫与耳道疾病", "🧴", 3);
        Department ying = dept("影像科", "YINGXIANG", "DR、B 超、内窥镜等影像检查", "📷", 4);
        Department ti = dept("疫苗体检", "YIMIAO", "幼宠疫苗、年度体检、驱虫与健康咨询", "💉", 5);

        Vet v1 = vet(vetU1, nei, "主任医师", "消化系统与呼吸道疾病", "从业 12 年，擅长犬猫慢性呕吐、胰腺炎与呼吸道感染。", "60.00", 16);
        Vet v2 = vet(vetU2, wai, "副主任医师", "骨科与软组织外科", "从业 9 年，主刀绝育与骨折修复手术 2000 余例。", "80.00", 14);
        Vet v3 = vet(vetU3, pi, "主治医师", "过敏性皮炎与真菌感染", "从业 7 年，专注犬猫皮肤病长期管理。", "50.00", 18);
        Vet v4 = vet(vetU4, ying, "主治医师", "腹部超声与心脏彩超", "从业 6 年，负责影像判读与体检报告解读。", "70.00", 12);
        Vet v5 = vet(vetU5, ti, "主治医师", "幼宠疫苗与健康管理", "从业 5 年，负责幼宠免疫程序、年度体检与驱虫方案。", "40.00", 20);

        Pet p1 = pet(owner1, "团子", "CAT", "英国短毛猫", "F", LocalDate.of(2022, 3, 12), "4.60", true,
                "无", "性格怕生，就诊时需要安抚");
        Pet p2 = pet(owner1, "布丁", "DOG", "柯基", "M", LocalDate.of(2021, 8, 5), "11.20", true,
                "青霉素过敏", "活泼好动，牵引绳需系紧");
        Pet p3 = pet(owner2, "奶昔", "DOG", "比熊", "F", LocalDate.of(2023, 1, 20), "5.80", false,
                "无", "容易紧张，建议主人陪同");

        for (Vet v : List.of(v1, v2, v3, v4, v5)) {
            for (int d = -7; d <= 6; d++) {
                for (String period : DomainConstants.Period.ALL) {
                    scheduleRepository.save(schedule(v, today.plusDays(d), period, 8));
                }
            }
        }

        Medicine m1 = medicine("阿莫西林克拉维酸钾片", "M001", "抗生素", "0.25g×10片", "盒", "38.00", 60, 15, "瑞普生物");
        Medicine m2 = medicine("头孢噻呋钠注射液", "M002", "抗生素", "1g/瓶", "瓶", "45.00", 8, 10, "中牧股份");
        Medicine m3 = medicine("美洛昔康片", "M003", "解热镇痛", "1mg×10片", "盒", "52.00", 25, 8, "勃林格");
        Medicine m4 = medicine("复合益生菌粉", "M004", "消化系统", "2g×10袋", "盒", "45.00", 40, 12, "麦德氏");
        Medicine m5 = medicine("蒙脱石散", "M005", "消化系统", "3g×10袋", "盒", "28.00", 5, 10, "先灵葆雅");
        Medicine m6 = medicine("氯雷他定片", "M006", "抗过敏", "10mg×6片", "盒", "26.00", 30, 10, "晖致");
        Medicine m7 = medicine("伊曲康唑胶囊", "M007", "抗真菌", "0.1g×6粒", "盒", "68.00", 18, 8, "西安杨森");
        Medicine m8 = medicine("体外驱虫滴剂", "M008", "驱虫", "0.5ml×3支", "盒", "88.00", 22, 8, "勃林格");
        Medicine m9 = medicine("体内驱虫片", "M009", "驱虫", "0.5g×4片", "盒", "56.00", 15, 8, "拜耳");
        Medicine m10 = medicine("生理盐水", "M010", "输液", "500ml", "瓶", "8.00", 120, 30, "科伦");
        Medicine m11 = medicine("5% 葡萄糖注射液", "M011", "输液", "250ml", "瓶", "12.00", 90, 30, "科伦");
        Medicine m12 = medicine("皮肤抑菌喷剂", "M012", "皮肤用药", "100ml", "瓶", "62.00", 12, 15, "维克");

        /* ---------- 今日门诊：签到、候诊、待就诊 ---------- */
        Appointment a1 = appt(today, 1, owner1, p1, v1, nei, "连续两天呕吐，精神一般，食欲下降", 1,
                DomainConstants.ApptStatus.IN_CONSULT, v1.getConsultFee());
        a1.setCheckedInAt(today.atTime(8, 40));
        a1.setStartedAt(today.atTime(9, 5));
        appointmentRepository.save(a1);
        addLog(a1, null, DomainConstants.ApptStatus.BOOKED, DomainConstants.Role.OWNER, "主人提交预约挂号");
        addLog(a1, DomainConstants.ApptStatus.BOOKED, DomainConstants.ApptStatus.CHECKED_IN,
                DomainConstants.Role.VET, "到院签到，候诊 1 号");
        addLog(a1, DomainConstants.ApptStatus.CHECKED_IN, DomainConstants.ApptStatus.IN_CONSULT,
                DomainConstants.Role.VET, "医生开始接诊");

        appt(today, 1, owner1, p2, v1, nei, "后腿走路有点跛，今早开始", 2,
                DomainConstants.ApptStatus.BOOKED, v1.getConsultFee());
        appt(today, 1, owner2, p3, v1, nei, "打喷嚏、流清鼻涕三天", 3,
                DomainConstants.ApptStatus.BOOKED, v1.getConsultFee());
        appt(today, 3, owner2, p3, v3, pi, "腹部皮肤发红、瘙痒，夜间抓挠明显", 1,
                DomainConstants.ApptStatus.BOOKED, v3.getConsultFee());
        appt(today.plusDays(1), 2, owner1, p2, v2, wai, "绝育术后第 7 天，预约拆线", 1,
                DomainConstants.ApptStatus.BOOKED, v2.getConsultFee());

        /* ---------- 今日已完成：一条已支付、一条待支付 ---------- */
        Appointment d1 = appt(today, 1, owner2, p3, v2, wai, "右前肢趾间红肿，预约清创换药", 1,
                DomainConstants.ApptStatus.FINISHED, v2.getConsultFee());
        finishSeed(d1, "右前肢趾间红肿三天，行走时舔舐明显", "38.7", "5.80", "趾间炎",
                "清创消毒，口服抗生素，佩戴伊丽莎白圈", "保持足部干燥，一周后复查", today.plusDays(7),
                List.<Object[]>of(new Object[]{m1, 1, "每次半片，每日 2 次", 7}),
                false, null, null);

        Appointment d2 = appt(today, 1, owner1, p1, v4, ying, "年度体检，复查腹部超声", 1,
                DomainConstants.ApptStatus.FINISHED, v4.getConsultFee());
        finishSeed(d2, "年度体检，复查腹部超声", "38.4", "4.62", "体检未见明显异常",
                "腹部超声未见异常，建议每年复查", "保持体重，按时接种疫苗", today.plusDays(30),
                List.of(),
                true, today.atTime(9, 50), "WECHAT");

        /* ---------- 历史就诊：病历 / 处方 / 账单 ---------- */
        Appointment h1 = appt(today.minusDays(1), 1, owner1, p1, v1, nei, "呕吐三天，今晨加重", 1,
                DomainConstants.ApptStatus.FINISHED, v1.getConsultFee());
        finishSeed(h1, "反复呕吐三天，食欲废绝", "38.6", "4.60", "急性胃肠炎",
                "止吐、补液，口服益生菌与蒙脱石散", "少量多餐，48 小时后复诊", today.plusDays(2),
                List.<Object[]>of(new Object[]{m4, 1, "每次 1 袋，每日 2 次", 5},
                        new Object[]{m5, 1, "每次 1 袋，每日 2 次", 3}),
                true, today.minusDays(1).atTime(20, 15), "WECHAT");

        Appointment h2 = appt(today.minusDays(2), 3, owner2, p3, v3, pi, "腹部皮肤发红、掉毛一周", 1,
                DomainConstants.ApptStatus.FINISHED, v3.getConsultFee());
        finishSeed(h2, "腹部及腋下皮肤红斑、脱毛伴瘙痒一周", "38.3", "5.80", "过敏性皮炎",
                "口服抗过敏药，外用抑菌喷剂，避免频繁洗澡", "两周后复查，必要时做过敏原检测", today.plusDays(12),
                List.<Object[]>of(new Object[]{m6, 1, "每次半片，每日 1 次", 7},
                        new Object[]{m12, 1, "患处喷涂，每日 2 次", 7}),
                false, null, null);

        Appointment h3 = appt(today.minusDays(4), 2, owner1, p2, v2, wai, "从沙发跳下后右后腿不敢着地", 1,
                DomainConstants.ApptStatus.FINISHED, v2.getConsultFee());
        finishSeed(h3, "右后肢跛行，触诊膝关节疼痛", "38.8", "11.20", "膝关节软组织挫伤",
                "限制运动两周，口服美洛昔康镇痛", "两周内避免上下楼梯与剧烈奔跑", today.plusDays(10),
                List.<Object[]>of(new Object[]{m3, 1, "每次半片，每日 1 次，饭后服用", 7}),
                true, today.minusDays(4).atTime(16, 40), "ALIPAY");

        Appointment h4 = appt(today.minusDays(5), 1, owner1, p1, v1, nei, "打喷嚏、眼部分泌物增多", 1,
                DomainConstants.ApptStatus.FINISHED, v1.getConsultFee());
        finishSeed(h4, "打喷嚏伴浆液性眼分泌物四天", "39.0", "4.50", "上呼吸道感染",
                "口服抗生素，生理盐水冲洗鼻腔", "注意保暖，一周内避免外出", today.plusDays(7),
                List.<Object[]>of(new Object[]{m1, 1, "每次半片，每日 2 次", 5}),
                true, today.minusDays(5).atTime(19, 5), "CASH");

        Appointment h5 = appt(today.minusDays(6), 4, owner2, p3, v4, ying, "年度体检，腹部超声", 1,
                DomainConstants.ApptStatus.FINISHED, v4.getConsultFee());
        finishSeed(h5, "年度体检，未见明显异常", "38.2", "5.85", "体检未见明显异常",
                "腹部超声未见异常，建议每年复查一次", "保持体重，按时驱虫与接种", today.plusDays(28),
                List.of(),
                true, today.minusDays(6).atTime(15, 30), "WECHAT");

        notice("秋季犬猫呼吸道疾病高发提醒",
                "昼夜温差加大，犬猫上呼吸道感染进入高发期。如出现持续打喷嚏、流鼻涕、精神沉郁，请尽早就诊。到院请全程牵引或使用航空箱。",
                "HEALTH", 1);
        notice("夜间急诊时间调整",
                "自本月起，我院夜间急诊时间调整为 18:00–22:00，急诊电话 400-800-1120。22:00 以后请提前电话联系值班医生。",
                "SYSTEM", 1);
        notice("新客首诊免挂号费活动",
                "首次到院的新客户，凭本公告可免一次普通门诊挂号费（不含检查、药品与治疗费用），活动截止到本月底。",
                "ACTIVITY", 1);

        message(owner1.getId(), "SYSTEM", "欢迎来到宠康宠物医院",
                "您好，" + owner1.getNickname() + "！在这里可以为爱宠建立档案、预约挂号、查看病历与账单。祝团子和布丁健康。",
                "SYSTEM", null);
        message(owner1.getId(), "APPOINTMENT", "预约成功",
                "已为团子预约苏晓禾医生，时间 " + today + " 上午，取号 1 号，请提前 10 分钟到院签到。",
                "APPOINTMENT", a1.getId());
        message(vetU1.getId(), "APPOINTMENT", "今日门诊提醒",
                "今日上午共有 3 位患者候诊，其中 1 位已签到，请提前查看病历。",
                "APPOINTMENT", null);
        message(owner2.getId(), "BILL", "有待支付账单",
                "奶昔 " + today.minusDays(2) + " 的就诊账单尚未支付，可在「我的账单」中查看并支付。",
                "BILL", null);
        message(admin.getId(), "SYSTEM", "系统初始化完成",
                "演示数据已写入：5 个科室、5 位医生、3 位主人、3 只宠物、12 种药品。",
                "SYSTEM", null);

        log.info("演示数据初始化完成：{} 位用户 / {} 只宠物 / {} 个科室 / {} 位医生 / {} 条排班 / {} 个预约 / {} 种药品",
                userRepository.count(), petRepository.count(), departmentRepository.count(),
                vetRepository.count(), scheduleRepository.count(), appointmentRepository.count(),
                medicineRepository.count());
    }

    /* --------------------------- 构造辅助 --------------------------- */

    /**
     * 每次启动补齐未来 7 天的排班（幂等）。
     * 演示数据只在首次启动写入，隔一周再答辩时“今日/未来”号源已经用完，
     * 这里自动滚动补齐，保证选医生预约的演示链路始终可用。
     */
    private void ensureRollingSchedules() {
        LocalDate today = LocalDate.now();
        int created = 0;
        for (Vet vet : vetRepository.findByStatusOrderByIdAsc(1)) {
            for (int d = 0; d <= 6; d++) {
                for (String period : DomainConstants.Period.ALL) {
                    if (scheduleRepository.existsByVetIdAndWorkDateAndPeriod(vet.getId(), today.plusDays(d), period)) {
                        continue;
                    }
                    scheduleRepository.save(schedule(vet, today.plusDays(d), period, 8));
                    created++;
                }
            }
        }
        if (created > 0) {
            log.info("已滚动补齐未来 7 天排班 {} 条，保证演示可预约", created);
        }
    }

    private User user(String username, String password, String nickname, String phone, String role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(password));
        u.setNickname(nickname);
        u.setPhone(phone);
        u.setRole(role);
        u.setStatus(1);
        return userRepository.save(u);
    }

    private Department dept(String name, String code, String description, String icon, int sort) {
        Department d = new Department();
        d.setName(name);
        d.setCode(code);
        d.setDescription(description);
        d.setIcon(icon);
        d.setSortNo(sort);
        d.setStatus(1);
        return departmentRepository.save(d);
    }

    private Vet vet(User user, Department dept, String title, String specialty, String intro,
                    String fee, int quota) {
        Vet v = new Vet();
        v.setUserId(user.getId());
        v.setDeptId(dept.getId());
        v.setTitle(title);
        v.setSpecialty(specialty);
        v.setIntro(intro);
        v.setConsultFee(new BigDecimal(fee));
        v.setDailyQuota(quota);
        v.setStatus(1);
        return vetRepository.save(v);
    }

    private Pet pet(User owner, String name, String species, String breed, String gender, LocalDate birthday,
                    String weight, boolean sterilized, String allergy, String note) {
        Pet p = new Pet();
        p.setOwnerId(owner.getId());
        p.setName(name);
        p.setSpecies(species);
        p.setBreed(breed);
        p.setGender(gender);
        p.setBirthday(birthday);
        p.setWeightKg(new BigDecimal(weight));
        p.setSterilized(sterilized);
        p.setAllergy(allergy);
        p.setNote(note);
        p.setStatus(1);
        return petRepository.save(p);
    }

    private Schedule schedule(Vet vet, LocalDate date, String period, int capacity) {
        Schedule s = new Schedule();
        s.setVetId(vet.getId());
        s.setWorkDate(date);
        s.setPeriod(period);
        s.setCapacity(capacity);
        s.setBooked(0);
        s.setStatus(1);
        return scheduleRepository.save(s);
    }

    private Medicine medicine(String name, String code, String category, String spec, String unit, String price,
                              int stock, int warn, String manufacturer) {
        Medicine m = new Medicine();
        m.setName(name);
        m.setCode(code);
        m.setCategory(category);
        m.setSpec(spec);
        m.setUnit(unit);
        m.setPrice(new BigDecimal(price));
        m.setStock(stock);
        m.setWarnStock(warn);
        m.setManufacturer(manufacturer);
        m.setStatus(1);
        return medicineRepository.save(m);
    }

    private Appointment appt(LocalDate date, int periodIndex, User owner, Pet pet, Vet vet, Department dept,
                             String symptom, int queueNo, String status, BigDecimal fee) {
        String period = periodIndex == 1 ? DomainConstants.Period.AM : DomainConstants.Period.PM;
        Schedule schedule = scheduleRepository.findByVetIdAndWorkDateAndPeriod(vet.getId(), date, period)
                .orElseThrow(() -> new IllegalStateException("缺少排班：" + date + " " + period));
        Appointment a = new Appointment();
        a.setApptNo("A" + date.format(DAY) + String.format("%02d%03d", vet.getId(), queueNo));
        a.setOwnerId(owner.getId());
        a.setPetId(pet.getId());
        a.setVetId(vet.getId());
        a.setDeptId(dept.getId());
        a.setScheduleId(schedule.getId());
        a.setWorkDate(date);
        a.setPeriod(period);
        a.setQueueNo(queueNo);
        a.setSymptom(symptom);
        a.setStatus(status);
        a.setFee(fee);
        a.setSource("H5");
        if (DomainConstants.ApptStatus.FINISHED.equals(status)) {
            int hour = DomainConstants.Period.AM.equals(period) ? 9 : 15;
            a.setCheckedInAt(date.atTime(hour, 0));
            a.setStartedAt(date.atTime(hour, 10));
            a.setFinishedAt(date.atTime(hour, 35));
        }
        if (!date.isAfter(LocalDate.now())) {
            a.setCreatedAt(date.atTime(8, 20));
        }
        schedule.setBooked(schedule.getBooked() + 1);
        scheduleRepository.save(schedule);
        return appointmentRepository.save(a);
    }

    private void finishSeed(Appointment appt, String complaint, String temperature, String weight, String diagnosis,
                            String treatment, String advice, LocalDate followUp, List<Object[]> items,
                            boolean paid, LocalDateTime paidAt, String payMethod) {
        MedicalRecord r = new MedicalRecord();
        r.setAppointmentId(appt.getId());
        r.setPetId(appt.getPetId());
        r.setVetId(appt.getVetId());
        r.setOwnerId(appt.getOwnerId());
        r.setChiefComplaint(complaint);
        r.setTemperature(new BigDecimal(temperature));
        r.setWeightKg(new BigDecimal(weight));
        r.setDiagnosis(diagnosis);
        r.setTreatment(treatment);
        r.setAdvice(advice);
        r.setFollowUpDate(followUp);
        if (appt.getFinishedAt() != null) {
            r.setCreatedAt(appt.getFinishedAt());
        }
        recordRepository.save(r);

        BigDecimal medicineFee = BigDecimal.ZERO;
        if (!items.isEmpty()) {
            Prescription rx = new Prescription();
            rx.setRecordId(r.getId());
            rx.setAppointmentId(appt.getId());
            rx.setPetId(appt.getPetId());
            rx.setVetId(appt.getVetId());
            rx.setStatus("DISPENSED");
            rx.setTotalAmount(BigDecimal.ZERO);
            rx = prescriptionRepository.save(rx);
            for (Object[] row : items) {
                Medicine medicine = (Medicine) row[0];
                int qty = (Integer) row[1];
                BigDecimal amount = medicine.getPrice().multiply(BigDecimal.valueOf(qty));
                PrescriptionItem item = new PrescriptionItem();
                item.setPrescriptionId(rx.getId());
                item.setMedicineId(medicine.getId());
                item.setMedicineName(medicine.getName());
                item.setSpec(medicine.getSpec());
                item.setUnit(medicine.getUnit());
                item.setQty(qty);
                item.setUnitPrice(medicine.getPrice());
                item.setAmount(amount);
                item.setDosage((String) row[2]);
                item.setDays((Integer) row[3]);
                prescriptionItemRepository.save(item);
                medicineFee = medicineFee.add(amount);
            }
            rx.setTotalAmount(medicineFee);
            prescriptionRepository.save(rx);
        }

        Bill bill = new Bill();
        bill.setBillNo("B" + appt.getWorkDate().format(DAY) + String.format("%04d", appt.getId()));
        bill.setAppointmentId(appt.getId());
        bill.setOwnerId(appt.getOwnerId());
        bill.setPetId(appt.getPetId());
        bill.setVetId(appt.getVetId());
        bill.setConsultFee(appt.getFee());
        bill.setMedicineFee(medicineFee);
        bill.setOtherFee(BigDecimal.ZERO);
        bill.setTotalAmount(appt.getFee().add(medicineFee));
        bill.setStatus(paid ? DomainConstants.BillStatus.PAID : DomainConstants.BillStatus.UNPAID);
        bill.setPayMethod(paid ? payMethod : null);
        bill.setPaidAt(paid ? paidAt : null);
        bill.setRemark("门诊结束后自动生成");
        if (appt.getFinishedAt() != null) {
            bill.setCreatedAt(appt.getFinishedAt());
        }
        billRepository.save(bill);

        addLog(appt, null, DomainConstants.ApptStatus.BOOKED, DomainConstants.Role.OWNER, "主人提交预约挂号");
        addLog(appt, DomainConstants.ApptStatus.CHECKED_IN, DomainConstants.ApptStatus.IN_CONSULT,
                DomainConstants.Role.VET, "医生开始接诊");
        addLog(appt, DomainConstants.ApptStatus.IN_CONSULT, DomainConstants.ApptStatus.FINISHED,
                DomainConstants.Role.VET, "完成接诊，诊断：" + diagnosis);
    }

    private void addLog(Appointment appt, String from, String to, String role, String remark) {
        AppointmentLog l = new AppointmentLog();
        l.setAppointmentId(appt.getId());
        l.setFromStatus(from);
        l.setToStatus(to);
        l.setOperatorRole(role);
        l.setRemark(remark);
        LocalDateTime at = switch (to) {
            case DomainConstants.ApptStatus.BOOKED -> appt.getCreatedAt();
            case DomainConstants.ApptStatus.CHECKED_IN -> appt.getCheckedInAt();
            case DomainConstants.ApptStatus.IN_CONSULT -> appt.getStartedAt();
            case DomainConstants.ApptStatus.FINISHED -> appt.getFinishedAt();
            default -> null;
        };
        if (at != null) {
            l.setCreatedAt(at);
        }
        logRepository.save(l);
    }

    private void notice(String title, String content, String type, int status) {
        Notice n = new Notice();
        n.setTitle(title);
        n.setContent(content);
        n.setType(type);
        n.setStatus(status);
        noticeRepository.save(n);
    }

    private void message(Long userId, String type, String title, String content, String bizType, Long bizId) {
        Message m = new Message();
        m.setUserId(userId);
        m.setType(type);
        m.setTitle(title);
        m.setContent(content);
        m.setBizType(bizType);
        m.setBizId(bizId);
        m.setIsRead(false);
        messageRepository.save(m);
    }
}
