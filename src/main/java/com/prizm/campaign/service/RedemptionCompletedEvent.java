package com.prizm.campaign.service;

/** Published by {@link VoucherService#redeem} once a redemption has been written. */
public record RedemptionCompletedEvent(String clientCode, String voucherCode, String userId) {
}
