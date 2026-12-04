package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.Bill;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.Pet;
import com.pawcare.domain.User;
import com.pawcare.domain.Vet;
import com.pawcare.repository.BillRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import com.pawcare.security.LoginUser;
import com.pawcare.web.Dtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BillService {
    private static final Logger log = LoggerFactory.getLogger(BillService.class);
    private final BillRepository billRepository;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final VetRepository vetRepository;
    private final MessageService messageService;

    public BillService(BillRepository billRepository, UserRepository userRepository,
                       PetRepository petRepository, VetRepository vetRepository,
                       MessageService messageService) {
        this.billRepository = billRepository;
        this.userRepository = userRepository;
        this.petRepository = petRepository;
        this.vetRepository = vetRepository;
        this.messageService = messageService;
    }

    public List<Dtos.BillView> list(LoginUser user, String status) {
        List<Bill> bills;
        switch (user.role()) {
            case DomainConstants.Role.ADMIN -> bills = (status == null || status.isBlank())
                    ? billRepository.findAllByOrderByCreatedAtDesc()
                    : billRepository.findByStatusOrderByCreatedAtDesc(status);
            case DomainConstants.Role.VET -> {
                // 医生看自己接诊产生的账单，而不是“自己作为主人的账单”
                Vet vet = vetRepository.findByUserId(user.id())
                        .orElseThrow(() -> BizException.forbidden("当前账号未绑定医生档案"));
                bills = (status == null || status.isBlank())
                        ? billRepository.findByVetIdOrderByCreatedAtDesc(vet.getId())
                        : billRepository.findByVetIdAndStatusOrderByCreatedAtDesc(vet.getId(), status);
            }
            default -> bills = (status == null || status.isBlank())
                    ? billRepository.findByOwnerIdOrderByCreatedAtDesc(user.id())
                    : billRepository.findByOwnerIdAndStatusOrderByCreatedAtDesc(user.id(), status);
        }
        return bills.stream().map(this::toView).toList();
    }

    public Dtos.BillView detail(LoginUser user, Long id) {
        Bill bill = requireBill(id);
        assertViewable(user, bill);
        return toView(bill);
    }

    @Transactional
    public Dtos.BillView pay(LoginUser user, Long id, Dtos.PayRequest request) {
        Bill bill = requireBill(id);
        if (!bill.getOwnerId().equals(user.id()) && !DomainConstants.Role.ADMIN.equals(user.role())) {
            throw BizException.forbidden("只能支付自己的账单");
        }
        String method = request.payMethod() == null || request.payMethod().isBlank() ? "WECHAT" : request.payMethod();
        if (!List.of("WECHAT", "ALIPAY", "CASH", "CARD").contains(method)) {
            throw BizException.badRequest("不支持的支付方式");
        }
        int updated = billRepository.pay(bill.getId(), method, LocalDateTime.now());
        if (updated == 0) {
            throw BizException.conflict(40906, "该账单已支付，请勿重复操作");
        }
        Bill paid = requireBill(id);
        log.info("账单支付：单号={} 金额={} 方式={} 操作人={}", paid.getBillNo(), paid.getTotalAmount(), method, user.id());
        messageService.send(paid.getOwnerId(), "BILL", "账单支付成功",
                "账单 " + paid.getBillNo() + " 已支付 ¥" + paid.getTotalAmount() + "，感谢您的信任。",
                "BILL", paid.getId());
        return toView(paid);
    }

    /**
     * 管理端退费：已支付账单 → 已退款。条件更新保证并发下只成功一次。
     */
    @Transactional
    public Dtos.BillView refund(LoginUser user, Long id, Dtos.RefundRequest request) {
        if (!DomainConstants.Role.ADMIN.equals(user.role())) {
            throw BizException.forbidden("只有管理员可以办理退费");
        }
        Bill bill = requireBill(id);
        if (!DomainConstants.BillStatus.PAID.equals(bill.getStatus())) {
            throw BizException.conflict(40914, "只有已支付的账单才能退费");
        }
        String reason = request == null || request.reason() == null || request.reason().isBlank()
                ? "管理员办理退费" : request.reason().trim();
        int updated = billRepository.refund(bill.getId(), "已退费：" + reason);
        if (updated == 0) {
            throw BizException.conflict(40914, "账单状态已变化，请刷新后重试");
        }
        Bill refunded = requireBill(id);
        log.info("账单退费：单号={} 金额={} 原因={} 操作人={}", refunded.getBillNo(), refunded.getTotalAmount(), reason, user.id());
        messageService.send(refunded.getOwnerId(), "BILL", "账单已退费",
                "账单 " + refunded.getBillNo() + "（¥" + refunded.getTotalAmount() + "）已办理退费：" + reason,
                "BILL", refunded.getId());
        return toView(refunded);
    }

    private void assertViewable(LoginUser user, Bill bill) {
        switch (user.role()) {
            case DomainConstants.Role.ADMIN -> {
            }
            case DomainConstants.Role.VET -> {
                Vet vet = vetRepository.findByUserId(user.id())
                        .orElseThrow(() -> BizException.notFound("账单不存在"));
                if (bill.getVetId() == null || !bill.getVetId().equals(vet.getId())) {
                    throw BizException.notFound("账单不存在");
                }
            }
            default -> {
                if (!bill.getOwnerId().equals(user.id())) {
                    throw BizException.notFound("账单不存在");
                }
            }
        }
    }

    public Bill requireBill(Long id) {
        return billRepository.findById(id).orElseThrow(() -> BizException.notFound("账单不存在"));
    }

    public Dtos.BillView toView(Bill bill) {
        String ownerName = userRepository.findById(bill.getOwnerId()).map(User::getNickname).orElse("—");
        String petName = petRepository.findById(bill.getPetId()).map(Pet::getName).orElse("—");
        return new Dtos.BillView(bill.getId(), bill.getBillNo(), bill.getAppointmentId(), bill.getOwnerId(),
                ownerName, petName, bill.getConsultFee(), bill.getMedicineFee(), bill.getOtherFee(),
                bill.getTotalAmount(), bill.getStatus(), bill.getPayMethod(), bill.getPaidAt(), bill.getCreatedAt());
    }
}
