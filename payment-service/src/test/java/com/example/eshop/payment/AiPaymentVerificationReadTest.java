package com.example.eshop.payment;

import com.example.eshop.payment.controller.AiPaymentController;
import com.example.eshop.payment.model.*;
import com.example.eshop.payment.repository.*;
import com.example.eshop.payment.enumeration.TransactionStatus;
import com.example.eshop.common.security.LivePermissionService;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import java.math.BigDecimal;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiPaymentVerificationReadTest {
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void completedHistoryAloneDoesNotEstablishProviderVerification(){
        var actor=new UsernamePasswordAuthenticationToken("owner","",List.of());actor.setDetails(Map.of("userId",17L));SecurityContextHolder.getContext().setAuthentication(actor);
        var payments=mock(PaymentRepository.class);var transactions=mock(PaymentTransactionRepository.class);
        var payment=new Payment();payment.setId(1L);payment.setUserId(17L);payment.setOrderId(10L);payment.setStatus("COMPLETED");payment.setAmount(new BigDecimal("12.00"));payment.setCurrency("USD");
        when(payments.findByIdAndUserId(1L,17L)).thenReturn(Optional.of(payment));
        var controller=new AiPaymentController(payments,mock(LivePermissionService.class),transactions);
        when(transactions.findByOrder(10L)).thenReturn(List.of());
        assertThat(controller.mine(1L).verified()).isFalse();
        var tx=new PaymentTransaction();tx.setCustomer(17L);tx.setStatus(TransactionStatus.SUCCESS);tx.setAmount(new BigDecimal("12.00"));tx.setCurrency("USD");
        when(transactions.findByOrder(10L)).thenReturn(List.of(tx));
        assertThat(controller.mine(1L).verified()).isFalse();
        tx.setVerifiedAt(Instant.now());tx.setProviderHash("a".repeat(64));
        assertThat(controller.mine(1L).verified()).isTrue();
        tx.setCustomer(99L);assertThat(controller.mine(1L).verified()).isFalse();
    }
}
