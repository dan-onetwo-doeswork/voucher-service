package com.prizm.campaign;

import com.prizm.campaign.dto.RedeemFailureReason;
import com.prizm.campaign.dto.RedeemResponse;
import com.prizm.campaign.service.AuditClient;
import com.prizm.campaign.service.VoucherService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Not @Transactional: each redeem() must commit in its own transaction for the race to be real.
 * Uses its own campaign (id 950) and removes it afterwards, so the shared seed data is untouched.
 */
@SpringBootTest
class ConcurrentRedemptionTest {

    private static final long CAMPAIGN_ID = 950L;
    private static final int VOUCHERS = 8;
    private static final int STOCK = 100;

    @Autowired private VoucherService voucherService;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private AuditClient auditClient;

    @BeforeEach
    void setUp() {
        cleanUp();
        jdbc.update("INSERT INTO campaign (id, name, client_code, total_stock, remaining_stock, active, max_redemptions_per_user) "
                + "VALUES (?, 'Concurrency test', 'CONC', ?, ?, TRUE, 2)", CAMPAIGN_ID, STOCK, STOCK);
        for (int i = 0; i < VOUCHERS; i++) {
            jdbc.update("INSERT INTO voucher (id, campaign_id, code, status) VALUES (?, ?, ?, 'ACTIVE')",
                    CAMPAIGN_ID * 100 + i, CAMPAIGN_ID, code(i));
        }
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM redemption WHERE campaign_id = ?", CAMPAIGN_ID);
        jdbc.update("DELETE FROM voucher WHERE campaign_id = ?", CAMPAIGN_ID);
        jdbc.update("DELETE FROM campaign WHERE id = ?", CAMPAIGN_ID);
    }

    @Test
    void sameUserRacingOnManyVouchersGetsExactlyTheLimit() throws Exception {
        List<RedeemResponse> results = redeemConcurrently(i -> code(i), i -> "racer");

        assertEquals(2, count(results, "OK"), "only the per-user limit may succeed");
        assertEquals(VOUCHERS - 2, countReason(results, RedeemFailureReason.USER_LIMIT_REACHED));
        assertEquals(2, (int) jdbc.queryForObject(
                "SELECT COUNT(*) FROM redemption WHERE campaign_id = ? AND user_id = 'racer'", Integer.class, CAMPAIGN_ID));
        assertEquals(STOCK - 2, (int) jdbc.queryForObject(
                "SELECT remaining_stock FROM campaign WHERE id = ?", Integer.class, CAMPAIGN_ID));
        verify(auditClient, times(2)).recordRedemption(eq("CONC"), any(), eq("racer"));
    }

    @Test
    void manyUsersRacingOnOneVoucherGetExactlyOneSuccess() throws Exception {
        List<RedeemResponse> results = redeemConcurrently(i -> code(0), i -> "user-" + i);

        assertEquals(1, count(results, "OK"), "a voucher may only be redeemed once");
        assertEquals(VOUCHERS - 1, countReason(results, RedeemFailureReason.VOUCHER_ALREADY_REDEEMED));
        assertEquals(STOCK - 1, (int) jdbc.queryForObject(
                "SELECT remaining_stock FROM campaign WHERE id = ?", Integer.class, CAMPAIGN_ID));
    }

    private List<RedeemResponse> redeemConcurrently(java.util.function.IntFunction<String> codeFor,
                                                    java.util.function.IntFunction<String> userFor) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(VOUCHERS);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<RedeemResponse>> futures = new ArrayList<>();
            for (int i = 0; i < VOUCHERS; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return voucherService.redeem(codeFor.apply(n), userFor.apply(n));
                }));
            }
            start.countDown();
            List<RedeemResponse> results = new ArrayList<>();
            for (Future<RedeemResponse> f : futures) {
                results.add(f.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static long count(List<RedeemResponse> results, String result) {
        return results.stream().filter(r -> result.equals(r.getResult())).count();
    }

    private static long countReason(List<RedeemResponse> results, RedeemFailureReason reason) {
        return results.stream().filter(r -> reason == r.getReason()).count();
    }

    private static String code(int i) {
        return "CONC-000" + i;
    }
}
