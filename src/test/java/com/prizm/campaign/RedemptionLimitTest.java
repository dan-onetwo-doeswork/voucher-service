package com.prizm.campaign;

import com.prizm.campaign.dto.RedeemFailureReason;
import com.prizm.campaign.dto.RedeemResponse;
import com.prizm.campaign.model.Campaign;
import com.prizm.campaign.repository.CampaignRepository;
import com.prizm.campaign.repository.RedemptionRepository;
import com.prizm.campaign.repository.VoucherRepository;
import com.prizm.campaign.service.VoucherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class RedemptionLimitTest {

    @Autowired private VoucherService voucherService;
    @Autowired private CampaignRepository campaignRepository;
    @Autowired private VoucherRepository voucherRepository;
    @Autowired private RedemptionRepository redemptionRepository;

    @Test
    void userCanRedeemUpToLimitThenIsRejected() {
        assertEquals("OK", voucherService.redeem("RAYA-0001", "limit-user").getResult());
        assertEquals("OK", voucherService.redeem("RAYA-0002", "limit-user").getResult());

        int stockBefore = campaignRepository.findById(1L).orElseThrow().getRemainingStock();
        RedeemResponse third = voucherService.redeem("RAYA-0003", "limit-user");

        assertEquals("FAILED", third.getResult());
        assertEquals(RedeemFailureReason.USER_LIMIT_REACHED, third.getReason());
        assertTrue(third.getMessage().startsWith("Redemption limit reached"), third.getMessage());
        // A rejected attempt changes nothing.
        assertEquals("ACTIVE", voucherRepository.findByCode("RAYA-0003").getStatus());
        assertEquals(stockBefore, campaignRepository.findById(1L).orElseThrow().getRemainingStock());
        assertEquals(2, redemptionRepository.countByCampaignIdAndUserId(1L, "limit-user"));
    }

    @Test
    void voidedRedemptionsStillCount() {
        // user-99 has one REDEEMED and one VOID redemption on campaign 1.
        RedeemResponse res = voucherService.redeem("RAYA-0001", "user-99");
        assertEquals("FAILED", res.getResult());
        assertEquals(RedeemFailureReason.USER_LIMIT_REACHED, res.getReason());
    }

    @Test
    void limitIsPerCampaign() {
        // user-99 is at the limit on campaign 1 but has nothing on campaign 2.
        assertEquals("OK", voucherService.redeem("MRDK-0001", "user-99").getResult());
    }

    @Test
    void campaignSpecificLimitIsUsed() {
        Campaign campaign = campaignRepository.findById(1L).orElseThrow();
        campaign.setMaxRedemptionsPerUser(3);
        campaignRepository.save(campaign);

        // user-99 has 2 redemptions; with a limit of 3 one more is allowed, then rejected.
        assertEquals("OK", voucherService.redeem("RAYA-0001", "user-99").getResult());
        assertEquals(RedeemFailureReason.USER_LIMIT_REACHED,
                voucherService.redeem("RAYA-0002", "user-99").getReason());
    }
}
