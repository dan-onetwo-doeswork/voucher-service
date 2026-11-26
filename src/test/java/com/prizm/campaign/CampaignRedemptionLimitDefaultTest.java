package com.prizm.campaign;

import com.prizm.campaign.model.Campaign;
import com.prizm.campaign.repository.CampaignRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class CampaignRedemptionLimitDefaultTest {

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void seededCampaignsGetDefaultLimit() {
        assertEquals(2, campaignRepository.findById(1L).orElseThrow().getMaxRedemptionsPerUser());
    }

    @Test
    void campaignSavedWithoutLimitGetsSchemaDefault() {
        campaignRepository.save(newCampaign(901L, null));
        assertEquals(2, reload(901L).getMaxRedemptionsPerUser());
    }

    @Test
    void campaignSavedWithHigherLimitKeepsIt() {
        campaignRepository.save(newCampaign(902L, 5));
        assertEquals(5, reload(902L).getMaxRedemptionsPerUser());
    }

    private Campaign reload(Long id) {
        entityManager.flush();
        entityManager.clear();
        return campaignRepository.findById(id).orElseThrow();
    }

    private static Campaign newCampaign(Long id, Integer limit) {
        Campaign c = new Campaign();
        c.setId(id);
        c.setName("Limit test " + id);
        c.setClientCode("TEST");
        c.setTotalStock(10);
        c.setRemainingStock(10);
        c.setActive(true);
        c.setMaxRedemptionsPerUser(limit);
        return c;
    }
}
