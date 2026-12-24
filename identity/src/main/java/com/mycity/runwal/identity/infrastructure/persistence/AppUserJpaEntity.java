package com.mycity.runwal.identity.infrastructure.persistence;

import com.mycity.runwal.identity.domain.model.user.Trade;
import com.mycity.runwal.identity.domain.model.user.CommitteeTitle;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(schema = "identity", name = "app_user")
class AppUserJpaEntity {

    /** Assigned from app_user_id_seq by {@link AppUserRepositoryAdapter#nextId()}. */
    @Id
    Long id;

    @Column(nullable = false, length = 13)
    String phone;

    @Column(length = 100)
    String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    UserStatus status;

    @Column(name = "claim_society_id")
    Long claimSocietyId;

    @Column(name = "claim_flat_id")
    Long claimFlatId;

    /** OWNER or TENANT with a flat, or STAFF without one. */
    @Column(name = "claim_occupancy", length = 10)
    String claimOccupancy;

    @Column(name = "rejection_reason", length = 500)
    String rejectionReason;

    /** Set in the database only (see AppUser); the app never writes it. */
    @Column(name = "platform_owner", nullable = false, updatable = false)
    boolean platformOwner;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "whatsapp_updates_at")
    Instant whatsappUpdatesAt;

    @Column(name = "whatsapp_stopped_at")
    Instant whatsappStoppedAt;

    @Column(nullable = false, length = 2)
    String language = "en";

    @Column(name = "committee_society_id")
    Long committeeSocietyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "committee_title", length = 20)
    CommitteeTitle committeeTitle;

    @Column(name = "trade_society_id")
    Long tradeSocietyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade", length = 20)
    Trade trade;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "user_id", nullable = false)
    @OrderBy("id")
    @BatchSize(size = 50)
    List<UserRoleJpaEntity> roles = new ArrayList<>();

    protected AppUserJpaEntity() {
    }
}
