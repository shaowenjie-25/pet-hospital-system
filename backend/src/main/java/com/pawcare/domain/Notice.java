package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "notice")
public class Notice extends BaseEntity {
    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, length = 1000)
    private String content;

    /** HEALTH / ACTIVITY / SYSTEM */
    @Column(length = 16)
    private String type;

    @Column(nullable = false)
    private Integer status = 1;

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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
