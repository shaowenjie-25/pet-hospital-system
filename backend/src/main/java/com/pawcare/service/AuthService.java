package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.User;
import com.pawcare.repository.UserRepository;
import com.pawcare.security.JwtService;
import com.pawcare.web.Dtos;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

@Service
public class AuthService {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public Dtos.AuthView register(Dtos.RegisterRequest request) {
        if (userRepository.existsByUsername(request.username().trim())) {
            throw BizException.conflict(40903, "用户名已被占用");
        }
        User user = new User();
        user.setUsername(request.username().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(request.nickname().trim());
        user.setPhone(request.phone());
        user.setRole(DomainConstants.Role.OWNER);
        user.setStatus(1);
        user.setTokenVersion(0);
        User saved = userRepository.save(user);
        return new Dtos.AuthView(jwtService.generate(saved), toView(saved));
    }

    public Dtos.AuthView login(Dtos.LoginRequest request) {
        User user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> BizException.unauthorized("用户名或密码错误"));
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw BizException.unauthorized("账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw BizException.unauthorized("用户名或密码错误");
        }
        return new Dtos.AuthView(jwtService.generate(user), toView(user));
    }

    public User requireUser(Long userId) {
        return userRepository.findById(userId)
                .filter(u -> u.getStatus() != null && u.getStatus() == 1)
                .orElseThrow(() -> BizException.unauthorized("账号状态异常，请重新登录"));
    }

    @Transactional
    public Dtos.UserView updateProfile(Long userId, Dtos.UpdateProfileRequest request) {
        User user = requireUser(userId);
        user.setNickname(request.nickname().trim());
        user.setPhone(request.phone());
        return toView(userRepository.save(user));
    }

    @Transactional
    public void changePassword(Long userId, Dtos.ChangePasswordRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw BizException.badRequest("原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.bumpTokenVersion();
        userRepository.save(user);
    }

    public Dtos.UserView toView(User user) {
        return new Dtos.UserView(user.getId(), user.getUsername(), user.getNickname(), user.getPhone(),
                user.getRole(), user.getStatus(),
                user.getCreatedAt() == null ? null : user.getCreatedAt().format(TS));
    }
}
