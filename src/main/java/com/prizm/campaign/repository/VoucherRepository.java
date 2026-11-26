package com.prizm.campaign.repository;

import com.prizm.campaign.model.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    Voucher findByCode(String code);

    // Returns only the campaign id, so no Voucher is loaded before the campaign lock is taken.
    @Query("select v.campaignId from Voucher v where v.code = :code")
    Long findCampaignIdByCode(@Param("code") String code);

    List<Voucher> findByCampaignId(Long campaignId);
}
