package com.gym.service.auth.impl;

import com.gym.dto.request.LoginRequest;
import com.gym.dto.request.RefreshTokenRequest;
import com.gym.dto.response.CurrentUserResponse;
import com.gym.dto.response.LoginResponse;
import com.gym.dto.response.UserResponse;
import com.gym.domain.public_.entity.RefreshToken;
import com.gym.domain.public_.entity.User;
import com.gym.exception.ResourceNotFoundException;
import com.gym.exception.UnauthorizedException;
import com.gym.mapper.UserMapper;
import com.gym.repository.public_.RefreshTokenRepository;
import com.gym.repository.public_.UserRepository;
import com.gym.security.JwtUtil;
import com.gym.security.UserPrincipal;
import com.gym.service.auth.IAuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
public class AuthServiceImpl implements IAuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthServiceImpl(UserRepository userRepository,
                           RefreshTokenRepository refreshTokenRepository,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!user.getEnabled()) {
            throw new UnauthorizedException("Account is disabled");
        }

        String accessToken = jwtUtil.generateAccessToken(user.getEmail(), user.getRole().name(), user.getTenant());
        String refreshTokenString = jwtUtil.generateRefreshToken(user.getEmail());

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken(refreshTokenString);
        refreshToken.setUser(user);
        refreshToken.setExpiryDate(LocalDateTime.now().plusDays(7));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        CurrentUserResponse userResponse = UserMapper.userToCurrentUserResponse(user);

        return new LoginResponse(accessToken, refreshTokenString, userResponse);
    }
    @Override
    public LoginResponse refreshToken(RefreshTokenRequest request) {

        // Signature, JWT expiry and typ=refresh
        if (!jwtUtil.isRefreshTokenValid(request.getRefreshToken())) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        RefreshToken oldToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (oldToken.getRevoked()) {
            throw new UnauthorizedException("Refresh token revoked");
        }

        if (oldToken.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("Refresh token expired");
        }

        User user = oldToken.getUser();

        if (!user.getEnabled()) {
            throw new UnauthorizedException("Account is disabled");
        }

        oldToken.setRevoked(true);
        refreshTokenRepository.save(oldToken);

        String newAccessToken = jwtUtil.generateAccessToken(
                user.getEmail(),
                user.getRole().name(),
                user.getTenant()
        );

        String newRefreshTokenString = jwtUtil.generateRefreshToken(user.getEmail());

        RefreshToken newRefreshToken = new RefreshToken();
        newRefreshToken.setToken(newRefreshTokenString);
        newRefreshToken.setUser(user);
        newRefreshToken.setExpiryDate(LocalDateTime.now().plusDays(7));
        newRefreshToken.setRevoked(false);

        refreshTokenRepository.save(newRefreshToken);

        CurrentUserResponse userResponse =
                UserMapper.userToCurrentUserResponse(user);

        return new LoginResponse(newAccessToken, newRefreshTokenString, userResponse);
    }

    @Override
    public void logout(String refreshTokenString) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(refreshTokenString)
                .orElseThrow(() -> new ResourceNotFoundException("Refresh token not found"));

        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);
    }
    public CurrentUserResponse getCurrentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("User is not authenticated");
        }

        var principal = (UserPrincipal) authentication.getPrincipal();

        return new CurrentUserResponse(
                principal.getId(),
                principal.getEmail(),
                principal.getRole()
        );
    }

}
