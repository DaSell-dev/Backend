package dev.dasell.offer.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** 결제 기한 = 수락 + 24시간과 거래일 끝(다음 날 00:00 KST) 중 빠른 쪽. */
class PaymentDueAtTest {
    @Test
    void 거래일이_멀면_수락_후_24시간() {
        Instant agreed = Instant.parse("2026-12-27T05:00:00Z"); // 14:00 KST
        assertThat(OfferService.paymentDueAt(agreed, LocalDate.parse("2026-12-31")))
                .isEqualTo(Instant.parse("2026-12-28T05:00:00Z"));
    }

    @Test
    void 거래일이_오늘이면_오늘_자정_KST까지() {
        Instant agreed = Instant.parse("2026-12-27T05:00:00Z"); // 12/27 14:00 KST
        assertThat(OfferService.paymentDueAt(agreed, LocalDate.parse("2026-12-27")))
                .isEqualTo(Instant.parse("2026-12-27T15:00:00Z")); // 12/28 00:00 KST
    }

    @Test
    void KST_자정_직전_수락도_한국_날짜로_계산() {
        Instant agreed = Instant.parse("2026-12-27T14:59:00Z"); // 12/27 23:59 KST
        assertThat(OfferService.paymentDueAt(agreed, LocalDate.parse("2026-12-28")))
                .isEqualTo(Instant.parse("2026-12-28T14:59:00Z"));
    }
}
