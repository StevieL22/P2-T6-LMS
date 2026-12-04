package com.revature.lms.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

// Maps monolith.admin_audit for schema checks
@Entity
@Table(name = "admin_audit", schema = "monolith")
public class AdminAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long auditId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "admin_id", nullable = false)
    private Long adminId;

    @Column(name = "action", nullable = false, length = 40)
    private String action;

    @Column(name = "detail", nullable = false, length = 500)
    private String detail;

    protected AdminAudit() {
    }
}
