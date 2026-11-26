package com.prizm.campaign.service;

import com.prizm.campaign.dto.RedeemResponse;
import com.prizm.campaign.model.Campaign;
import com.prizm.campaign.model.Redemption;
import com.prizm.campaign.model.Voucher;
import com.prizm.campaign.repository.CampaignRepository;
import com.prizm.campaign.repository.RedemptionRepository;
import com.prizm.campaign.repository.VoucherRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

import static com.prizm.campaign.dto.RedeemFailureReason.*;

@Service
public class VoucherService {

    @Autowired
    private VoucherRepository voucherRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private RedemptionRepository redemptionRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    /**
     * Locks the voucher's campaign row first, then reads and checks everything else.
     * Concurrent redemptions in the same campaign therefore run one at a time, so the
     * voucher-status, stock and per-user-limit checks can't be passed twice by racing requests.
     */
    @Transactional
    public RedeemResponse redeem(String code, String userId) {

        Long campaignId = voucherRepository.findCampaignIdByCode(code);
        if (campaignId == null) {
            return RedeemResponse.fail(VOUCHER_NOT_FOUND, "Voucher not found");
        }

        Campaign campaign = campaignRepository.findByIdForUpdate(campaignId).get();

        // Read after the lock, so this sees any redemption committed by a request that held it before us.
        Voucher voucher = voucherRepository.findByCode(code);

        if ("REDEEMED".equals(voucher.getStatus())) {
            return RedeemResponse.fail(VOUCHER_ALREADY_REDEEMED, "Voucher already redeemed");
        }

        if ("VOID".equals(voucher.getStatus())) {
            return RedeemResponse.fail(VOUCHER_VOID, "Voucher is void");
        }

        if (!campaign.isActive()) {
            return RedeemResponse.fail(CAMPAIGN_INACTIVE, "Campaign is not active");
        }

        if (campaign.getRemainingStock() <= 0) {
            return RedeemResponse.fail(CAMPAIGN_OUT_OF_STOCK, "Campaign out of stock");
        }

        // Counts every past redemption, including vouchers that were later voided.
        int limit = campaign.getMaxRedemptionsPerUser();
        long used = redemptionRepository.countByCampaignIdAndUserId(campaign.getId(), userId);
        if (used >= limit) {
            return RedeemResponse.fail(USER_LIMIT_REACHED, "Redemption limit reached: a user may redeem at most "
                    + limit + " voucher(s) in this campaign");
        }

        voucher.setStatus("REDEEMED");
        voucher.setRedeemedBy(userId);
        voucher.setRedeemedAt(new Date());
        voucherRepository.save(voucher);

        campaign.setRemainingStock(campaign.getRemainingStock() - 1);
        campaignRepository.save(campaign);

        Redemption redemption = new Redemption(
                voucher.getId(), campaign.getId(), userId, new Date());
        redemptionRepository.save(redemption);

        // Audited by RedemptionAuditListener after commit, outside the campaign lock.
        eventPublisher.publishEvent(
                new RedemptionCompletedEvent(campaign.getClientCode(), voucher.getCode(), userId));

        return RedeemResponse.ok(voucher.getCode(), campaign.getRemainingStock());
    }

    public RedeemResponse voidVoucher(String code) {
        Voucher voucher = voucherRepository.findByCode(code);
        if (voucher == null) {
            return RedeemResponse.fail(VOUCHER_NOT_FOUND, "Voucher not found");
        }
        voucher.setStatus("VOID");
        voucherRepository.save(voucher);
        return RedeemResponse.ok(voucher.getCode(), null);
    }
}
