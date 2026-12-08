package com.example.webApplication.Entity;

import java.time.Instant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import jakarta.persistence.*;

/** Mot phieu trong vi cua khach. usedAt = null nghia la chua dung. */
@Entity
@Table(name = "user_vouchers", uniqueConstraints = {
    @UniqueConstraint(name = "uk_user_vouchers_user_voucher", columnNames = {"user_id", "voucher_id"})
})
public class UserVoucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voucher_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Voucher voucher;

    @Column(name = "claimed_at", nullable = false, updatable = false)
    private Instant claimedAt = Instant.now();

    @Column(name = "used_at")
    private Instant usedAt;

    protected UserVoucher() {}

    public UserVoucher(User user, Voucher voucher) {
        this.user = user;
        this.voucher = voucher;
    }

    public long getId() { return id; }
    public Instant getClaimedAt() { return claimedAt; }
    public Instant getUsedAt() { return usedAt; }
    public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }
}
