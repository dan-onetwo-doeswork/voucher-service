package com.prizm.campaign.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;

@Entity
@DynamicInsert
@Table(name = "campaign")
public class Campaign {

    @Id
    private Long id;

    private String name;

    @Column(name = "client_code")
    private String clientCode;

    @Column(name = "total_stock")
    private int totalStock;

    @Column(name = "remaining_stock")
    private int remainingStock;

    private boolean active;

    // Left null when not set: @DynamicInsert then omits the column on insert so the
    // schema's DEFAULT applies. The default lives only in schema.sql.
    @Column(name = "max_redemptions_per_user")
    private Integer maxRedemptionsPerUser;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getClientCode() { return clientCode; }
    public void setClientCode(String clientCode) { this.clientCode = clientCode; }
    public int getTotalStock() { return totalStock; }
    public void setTotalStock(int totalStock) { this.totalStock = totalStock; }
    public int getRemainingStock() { return remainingStock; }
    public void setRemainingStock(int remainingStock) { this.remainingStock = remainingStock; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Integer getMaxRedemptionsPerUser() { return maxRedemptionsPerUser; }
    public void setMaxRedemptionsPerUser(Integer maxRedemptionsPerUser) { this.maxRedemptionsPerUser = maxRedemptionsPerUser; }
}
