package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "message", indexes = @Index(name = "idx_msg_user", columnList = "user_id"))
public class Message extends BaseEntity {
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** APPOINTMENT / BILL / SYSTEM */
    @Column(nullable = false, length = 16)
    private String type;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(name = "biz_type", length = 16)
    private String bizType;

    @Column(name = "biz_id")
    private Long bizId;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public Long getBizId() {
        return bizId;
    }

    public void setBizId(Long bizId) {
        this.bizId = bizId;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }
}
