package com.pawcare.service;

import com.pawcare.domain.Appointment;
import com.pawcare.domain.MedicalRecord;
import com.pawcare.domain.Pet;
import com.pawcare.domain.User;
import com.pawcare.domain.Vet;
import com.pawcare.repository.AppointmentRepository;
import com.pawcare.repository.MedicalRecordRepository;
import com.pawcare.repository.MessageRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 门诊定时任务：
 * 1. 就诊日已过仍未签到的预约自动标记爽约并释放号源；
 * 2. 为即将就诊（默认提前 1 天）的预约发送提醒；
 * 3. 为临近复诊日期（默认提前 3 天）的病历发送复诊提醒。
 *
 * 提醒通过站内信下发并走 WebSocket 实时推送；用 (user, bizType, bizId) 去重，
 * 每天重复跑也不会刷屏。管理端可以手动触发，便于答辩演示。
 */
@Service
public class ClinicTaskService {
    private static final Logger log = LoggerFactory.getLogger(ClinicTaskService.class);

    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository recordRepository;
    private final MessageRepository messageRepository;
    private final MessageService messageService;
    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final VetRepository vetRepository;

    @Value("${app.reminder.visit-days:1}")
    private int visitDays;

    @Value("${app.reminder.follow-up-days:3}")
    private int followUpDays;

    public ClinicTaskService(AppointmentService appointmentService, AppointmentRepository appointmentRepository,
                             MedicalRecordRepository recordRepository, MessageRepository messageRepository,
                             MessageService messageService, PetRepository petRepository,
                             UserRepository userRepository, VetRepository vetRepository) {
        this.appointmentService = appointmentService;
        this.appointmentRepository = appointmentRepository;
        this.recordRepository = recordRepository;
        this.messageRepository = messageRepository;
        this.messageService = messageService;
        this.petRepository = petRepository;
        this.userRepository = userRepository;
        this.vetRepository = vetRepository;
    }

    /** 每天 00:05 执行。 */
    @Scheduled(cron = "0 5 0 * * *")
    public void scheduledDaily() {
        try {
            Map<String, Integer> result = runDailyTasks();
            log.info("每日门诊任务完成：{}", result);
        } catch (Exception ex) {
            log.error("每日门诊任务执行失败", ex);
        }
    }

    @Transactional
    public Map<String, Integer> runDailyTasks() {
        int noShow = appointmentService.markNoShowBefore(LocalDate.now());
        int visitReminders = remindUpcomingVisits();
        int followUpReminders = remindFollowUps();
        Map<String, Integer> result = new LinkedHashMap<>();
        result.put("noShow", noShow);
        result.put("visitReminders", visitReminders);
        result.put("followUpReminders", followUpReminders);
        return result;
    }

    private int remindUpcomingVisits() {
        int days = Math.max(0, visitDays);
        LocalDate target = LocalDate.now().plusDays(days);
        List<Appointment> list = appointmentRepository
                .findByWorkDateAndStatus(target, "BOOKED");
        int sent = 0;
        for (Appointment appt : list) {
            if (messageRepository.existsByUserIdAndBizTypeAndBizId(appt.getOwnerId(),
                    "VISIT_REMINDER", appt.getId())) {
                continue;
            }
            String petName = petRepository.findById(appt.getPetId()).map(Pet::getName).orElse("您的宠物");
            String vetName = vetRepository.findById(appt.getVetId())
                    .flatMap(vet -> userRepository.findById(vet.getUserId()))
                    .map(User::getNickname).orElse("医生");
            String dayText = days == 0 ? "今天" : (days == 1 ? "明天" : days + " 天后");
            messageService.send(appt.getOwnerId(), "APPOINTMENT", "就诊提醒",
                    petName + dayText + " " + ("AM".equals(appt.getPeriod()) ? "上午" : "下午")
                            + " 在 " + vetName + " 医生处有预约，取号 " + appt.getQueueNo()
                            + " 号，请提前 10 分钟到院签到。",
                    "VISIT_REMINDER", appt.getId());
            sent++;
        }
        return sent;
    }

    private int remindFollowUps() {
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(Math.max(0, followUpDays));
        List<MedicalRecord> records = recordRepository.findByFollowUpDateBetween(today, limit);
        int sent = 0;
        for (MedicalRecord record : records) {
            if (messageRepository.existsByUserIdAndBizTypeAndBizId(record.getOwnerId(),
                    "FOLLOW_UP", record.getId())) {
                continue;
            }
            String petName = petRepository.findById(record.getPetId()).map(Pet::getName).orElse("您的宠物");
            String vetName = vetRepository.findById(record.getVetId())
                    .flatMap(vet -> userRepository.findById(vet.getUserId()))
                    .map(User::getNickname).orElse("主治医生");
            String advice = record.getAdvice() == null || record.getAdvice().isBlank() ? ""
                    : "，医嘱：" + truncate(record.getAdvice(), 80);
            messageService.send(record.getOwnerId(), "SYSTEM", "复诊提醒",
                    petName + " 的复诊日期为 " + record.getFollowUpDate() + "（" + vetName + " 医生）"
                            + advice + "。可以在预约挂号中选择该医生。",
                    "FOLLOW_UP", record.getId());
            sent++;
        }
        return sent;
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
