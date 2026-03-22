package com.vbs.demo.models;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
public class FixedDeposit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false)
    private int userId;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private int durationMonths;

    @Column(nullable = false)
    private double interestRate;

    @Column(nullable = false)
    private double maturityAmount;

    @Column(nullable = false)
    private String status;

    private String rejectionReason;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime maturityDate;

    @PrePersist
    public void prePersist() {
        this.interestRate   = 7.5;
        this.createdAt      = LocalDateTime.now();
        this.maturityDate   = LocalDateTime.now().plusMonths(durationMonths);
        this.maturityAmount = this.amount
                + (this.amount * (7.5 / 100.0) * (this.durationMonths / 12.0));
        if (this.status == null) this.status = "PENDING";
    }
}