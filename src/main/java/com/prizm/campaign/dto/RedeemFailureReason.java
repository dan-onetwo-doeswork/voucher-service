package com.prizm.campaign.dto;

/**
 * Machine-readable reason a redeem or void request failed. Clients should branch on this,
 * not on {@link RedeemResponse#getMessage()}, whose wording may change.
 */
public enum RedeemFailureReason {
    VOUCHER_NOT_FOUND,
    VOUCHER_ALREADY_REDEEMED,
    VOUCHER_VOID,
    CAMPAIGN_INACTIVE,
    CAMPAIGN_OUT_OF_STOCK,
    USER_LIMIT_REACHED
}
