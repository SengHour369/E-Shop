package com.example.eshop.order.controller;

import com.example.eshop.common.security.*;
import com.example.eshop.order.repository.RefundRepository;
import com.example.eshop.order.model.Refund;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/internal/ai/refunds")
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class AiRefundController {
    private final RefundRepository refunds;
    private final LivePermissionService permissions;
    @GetMapping
    public List<RefundCard> mine() {
        permissions.current();
        return refunds.findByCustomerId(CurrentActor.userId(),page()).stream().map(RefundCard::from).toList();
    }
    @GetMapping("/admin")
    public List<RefundCard> admin() {
        permissions.require("RETURN_VIEW_ALL");
        return refunds.findAll(page()).stream().map(RefundCard::from).toList();
    }
    private static PageRequest page() { return PageRequest.of(0,20,Sort.by(Sort.Order.desc("requestedAt"),Sort.Order.desc("id"))); }
    public record RefundCard(String refundId,Long orderId,String returnId,String status,BigDecimal amount,LocalDateTime requestedAt,LocalDateTime processedAt) {
        static RefundCard from(Refund r) { return new RefundCard(r.getRefundId(),r.getOrderId(),r.getReturnId(),r.getStatus(),r.getAmount(),r.getRequestedAt(),r.getProcessedAt()); }
    }
}
