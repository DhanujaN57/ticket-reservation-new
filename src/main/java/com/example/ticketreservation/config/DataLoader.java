
package com.example.ticketreservation.config;

import com.example.ticketreservation.model.AppUser;
import com.example.ticketreservation.model.Role;
import com.example.ticketreservation.repository.UserRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataLoader {

    @Bean
    public CommandLineRunner loadData(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            // Create Admin account
            if (!userRepository.existsByUsername("admin")) {

                AppUser admin = new AppUser();
                admin.setUsername("admin");
                admin.setPassword(
                        passwordEncoder.encode("admin123"));
                admin.setFullName("System Administrator");
                admin.setRole(Role.ADMIN);

                userRepository.save(admin);
            }

            // Create Organizer account
            if (!userRepository.existsByUsername("organizer")) {

                AppUser organizer = new AppUser();
                organizer.setUsername("organizer");
                organizer.setPassword(
                        passwordEncoder.encode("organizer123"));
                organizer.setFullName("Event Organizer");
                organizer.setRole(Role.ORGANIZER);

                userRepository.save(organizer);
            }

            // Create Customer account
            if (!userRepository.existsByUsername("customer")) {

                AppUser customer = new AppUser();
                customer.setUsername("customer");
                customer.setPassword(
                        passwordEncoder.encode("customer123"));
                customer.setFullName("Ticket Customer");
                customer.setRole(Role.CUSTOMER);

                userRepository.save(customer);
            }

        };
    }
}
