package com.prizm.campaign.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the audit event only after the redemption transaction commits. This keeps the
 * slow HTTP call outside the campaign row lock, and nothing is audited for a rolled-back redemption.
 */
@Component
public class RedemptionAuditListener {

    private static final Logger log = LoggerFactory.getLogger(RedemptionAuditListener.class);

    private final AuditClient auditClient;

    public RedemptionAuditListener(AuditClient auditClient) {
        this.auditClient = auditClient;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRedemptionCompleted(RedemptionCompletedEvent event) {
        try {
            auditClient.recordRedemption(event.clientCode(), event.voucherCode(), event.userId());
        } catch (Exception e) {
            // The redemption is already committed; an audit failure must not fail the request.
            log.error("audit call failed for voucher {}", event.voucherCode(), e);
        }
    }
}
