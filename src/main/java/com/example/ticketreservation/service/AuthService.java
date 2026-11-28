
package com.example.ticketreservation.service;

import com.example.ticketreservation.dto.AuthResponse;
import com.example.ticketreservation.dto.RegisterRequest;
import com.example.ticketreservation.dto.UserResponse;
import com.example.ticketreservation.dto.LoginRequest;

import com.example.ticketreservation.model.AppUser;
import com.example.ticketreservation.model.Role;
import com.example.ticketreservation.model.ReservationStatus;

import com.example.ticketreservation.repository.UserRepository;
import com.example.ticketreservation.repository.ReservationRepository;

import com.example.ticketreservation.security.JwtService;
import com.example.ticketreservation.exception.ApiException;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager) {

        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
    }

    public AuthResponse register(RegisterRequest request) {

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Username already exists"
            );
        }

        AppUser user = new AppUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());

        // Public registration is restricted to CUSTOMER
        user.setRole(Role.CUSTOMER);

        userRepository.save(user);

        UserDetails userDetails =
                org.springframework.security.core.userdetails.User
                        .withUsername(user.getUsername())
                        .password(user.getPassword())
                        .roles(user.getRole().name())
                        .build();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
                token,
                user.getUsername(),
                user.getRole().name()
        );
    }

    public AuthResponse login(LoginRequest request) {

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.getUsername(),
                                request.getPassword()
                        )
                );

        UserDetails userDetails =
                (UserDetails) authentication.getPrincipal();

        String token = jwtService.generateToken(userDetails);

        AppUser user = userRepository.findByUsername(
                request.getUsername()
        ).orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
        ));

        return new AuthResponse(
                token,
                user.getUsername(),
                user.getRole().name()
        );
    }

    public UserResponse getCurrentUser(String username) {

        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole().name()
        );
    }

    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getFullName(),
                        user.getRole().name()
                ))
                .toList();
    }

    // Update user full name
    public UserResponse updateUser(String userId, String fullName) {

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        if (fullName == null || fullName.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Full name cannot be empty"
            );
        }

        user.setFullName(fullName.trim());

        userRepository.save(user);

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole().name()
        );
    }

    // Delete user
    public void deleteUser(String userId, String adminUsername) {

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        // Prevent admin from deleting their own account
        if (user.getUsername().equals(adminUsername)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot delete your own account"
            );
        }

        // Prevent deleting users with confirmed reservations
        boolean hasConfirmedReservations =
                reservationRepository.existsByCustomerAndStatus(
                        user.getUsername(),
                        ReservationStatus.CONFIRMED
                );

        if (hasConfirmedReservations) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cannot delete user with confirmed reservations"
            );
        }

        userRepository.delete(user);
    }
}
