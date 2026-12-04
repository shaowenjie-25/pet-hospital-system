package com.pawcare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "sys_user", uniqueConstraints = @UniqueConstraint(name = "uk_user_username", columnNames = "username"))
public class User extends BaseEntity {
    @Column(nullable = false, length = 40)
    private String username;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 40)
    private String nickname;

    @Column(length = 20)
    private String phone;

    @Column(nullable = false, length = 16)
    private String role;

    /** 1 正常，0 禁用。 */
    @Column(nullable = false)
    private Integer status = 1;

    /** 令牌版本：改密、重置密码、禁用账号时自增，使旧 JWT 立即失效。 */
    @Column(name = "token_version")
    private Integer tokenVersion = 0;

    @Column(length = 200)
    private String avatar;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public Integer getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(Integer tokenVersion) {
        this.tokenVersion = tokenVersion;
    }

    /** 让该账号已签发的 JWT 全部失效。 */
    public void bumpTokenVersion() {
        this.tokenVersion = (tokenVersion == null ? 0 : tokenVersion) + 1;
    }
}
