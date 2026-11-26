package com.prizm.campaign;

import com.prizm.campaign.dto.RedeemResponse;
import com.prizm.campaign.model.Campaign;
import com.prizm.campaign.repository.CampaignRepository;
import com.prizm.campaign.service.VoucherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static com.prizm.campaign.dto.RedeemFailureReason.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
@Transactional
class VoucherServiceTest {

    @Autowired
    private VoucherService voucherService;

    @Autowired
    private CampaignRepository campaignRepository;

    @Test
    void redeemActiveVoucherSucceeds() {
        RedeemResponse res = voucherService.redeem("RAYA-0001", "user-1");
        assertEquals("OK", res.getResult());
        assertNull(res.getReason());
    }

    @Test
    void redeemAlreadyRedeemedVoucherFails() {
        RedeemResponse res = voucherService.redeem("RAYA-0004", "user-2");
        assertEquals("FAILED", res.getResult());
        assertEquals(VOUCHER_ALREADY_REDEEMED, res.getReason());
    }

    @Test
    void redeemUnknownCodeFails() {
        RedeemResponse res = voucherService.redeem("NOPE-9999", "user-3");
        assertEquals("FAILED", res.getResult());
        assertEquals(VOUCHER_NOT_FOUND, res.getReason());
    }

    @Test
    void redeemVoidVoucherFails() {
        RedeemResponse res = voucherService.redeem("RAYA-0005", "user-4");
        assertEquals("FAILED", res.getResult());
        assertEquals(VOUCHER_VOID, res.getReason());
    }

    @Test
    void redeemInInactiveCampaignFails() {
        RedeemResponse res = voucherService.redeem("EXPD-0001", "user-5");
        assertEquals("FAILED", res.getResult());
        assertEquals(CAMPAIGN_INACTIVE, res.getReason());
    }

    @Test
    void redeemInOutOfStockCampaignFails() {
        Campaign campaign = campaignRepository.findById(2L).orElseThrow();
        campaign.setRemainingStock(0);
        campaignRepository.save(campaign);

        RedeemResponse res = voucherService.redeem("MRDK-0001", "user-6");
        assertEquals("FAILED", res.getResult());
        assertEquals(CAMPAIGN_OUT_OF_STOCK, res.getReason());
    }

    @Test
    void voidUnknownCodeFails() {
        RedeemResponse res = voucherService.voidVoucher("NOPE-9999");
        assertEquals("FAILED", res.getResult());
        assertEquals(VOUCHER_NOT_FOUND, res.getReason());
    }
}
