package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.Department;
import com.pawcare.domain.Schedule;
import com.pawcare.domain.Vet;
import com.pawcare.repository.AppointmentRepository;
import com.pawcare.repository.DepartmentRepository;
import com.pawcare.repository.NoticeRepository;
import com.pawcare.repository.ScheduleRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import com.pawcare.web.Dtos;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class CatalogService {
    private final DepartmentRepository departmentRepository;
    private final VetRepository vetRepository;
    private final ScheduleRepository scheduleRepository;
    private final UserRepository userRepository;
    private final NoticeRepository noticeRepository;
    private final AppointmentRepository appointmentRepository;

    public CatalogService(DepartmentRepository departmentRepository, VetRepository vetRepository,
                          ScheduleRepository scheduleRepository, UserRepository userRepository,
                          NoticeRepository noticeRepository, AppointmentRepository appointmentRepository) {
        this.departmentRepository = departmentRepository;
        this.vetRepository = vetRepository;
        this.scheduleRepository = scheduleRepository;
        this.userRepository = userRepository;
        this.noticeRepository = noticeRepository;
        this.appointmentRepository = appointmentRepository;
    }

    public List<Dtos.DepartmentView> departments() {
        return departmentRepository.findByStatusOrderBySortNoAscIdAsc(1).stream()
                .map(d -> new Dtos.DepartmentView(d.getId(), d.getName(), d.getCode(), d.getDescription(),
                        d.getIcon(), d.getSortNo(), d.getStatus(),
                        vetRepository.findByDeptIdAndStatusOrderByIdAsc(d.getId(), 1).size()))
                .toList();
    }

    public List<Dtos.VetView> vets(Long deptId) {
        List<Vet> vets = deptId == null
                ? vetRepository.findByStatusOrderByIdAsc(1)
                : vetRepository.findByDeptIdAndStatusOrderByIdAsc(deptId, 1);
        return vets.stream().map(this::toVetView).toList();
    }

    public Dtos.VetView vet(Long id) {
        return toVetView(requireVet(id));
    }

    public List<Dtos.ScheduleView> schedules(Long vetId, LocalDate from, int days) {
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = start.plusDays(Math.max(1, Math.min(days, 14)) - 1);
        return scheduleRepository.findByVetIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(vetId, start, end)
                .stream().map(this::toScheduleView).toList();
    }

    public List<Dtos.ScheduleView> upcomingForVet(Long vetUserId) {
        Vet vet = vetRepository.findByUserId(vetUserId)
                .orElseThrow(() -> BizException.forbidden("当前账号未绑定医生档案"));
        return scheduleRepository
                .findByVetIdAndWorkDateGreaterThanEqualOrderByWorkDateAscPeriodAsc(vet.getId(), LocalDate.now())
                .stream().limit(8).map(this::toScheduleView).toList();
    }

    public List<Dtos.NoticeView> notices() {
        return noticeRepository.findByStatusOrderByCreatedAtDesc(1).stream()
                .map(n -> new Dtos.NoticeView(n.getId(), n.getTitle(), n.getContent(), n.getType(), n.getStatus(),
                        n.getCreatedAt()))
                .toList();
    }

    public Vet requireVet(Long id) {
        return vetRepository.findById(id).orElseThrow(() -> BizException.notFound("医生不存在"));
    }

    public Dtos.VetView toVetView(Vet vet) {
        String name = userRepository.findById(vet.getUserId()).map(u -> u.getNickname()).orElse("医生");
        String phone = userRepository.findById(vet.getUserId()).map(u -> u.getPhone()).orElse(null);
        String deptName = departmentRepository.findById(vet.getDeptId()).map(Department::getName).orElse("—");
        long today = appointmentRepository.countByVetIdAndWorkDate(vet.getId(), LocalDate.now());
        return new Dtos.VetView(vet.getId(), vet.getUserId(), name, phone, vet.getDeptId(), deptName, vet.getTitle(),
                vet.getSpecialty(), vet.getIntro(), vet.getConsultFee(), vet.getDailyQuota(), vet.getStatus(), today);
    }

    public Dtos.ScheduleView toScheduleView(Schedule s) {
        String vetName = "医生";
        String vetTitle = null;
        Vet vet = vetRepository.findById(s.getVetId()).orElse(null);
        if (vet != null) {
            vetName = userRepository.findById(vet.getUserId()).map(u -> u.getNickname()).orElse("医生");
            vetTitle = vet.getTitle();
        }
        String deptName = vet == null ? "—"
                : departmentRepository.findById(vet.getDeptId()).map(Department::getName).orElse("—");
        int remaining = Math.max(0, s.getCapacity() - s.getBooked());
        return new Dtos.ScheduleView(s.getId(), s.getVetId(), vetName, vetTitle, deptName, s.getWorkDate(),
                s.getPeriod(), com.pawcare.domain.DomainConstants.Period.text(s.getPeriod()),
                s.getCapacity(), s.getBooked(), remaining, s.getStatus());
    }
}
