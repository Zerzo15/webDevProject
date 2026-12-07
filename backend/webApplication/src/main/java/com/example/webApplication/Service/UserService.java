package com.example.webApplication.Service;

import java.time.Instant;
import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.webApplication.Dto.ChangePasswordRequest;
import com.example.webApplication.Dto.LoginRequest;
import com.example.webApplication.Dto.ProfileResponse;
import com.example.webApplication.Dto.RegisterRequest;
import com.example.webApplication.Dto.TokenRespond;
import com.example.webApplication.Dto.UpdateProfileRequest;
import com.example.webApplication.Dto.UserDto;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Exception.EmailNotVerifyException;
import com.example.webApplication.Exception.InvalidPasswordChangeException;
import com.example.webApplication.Exception.InvalidProfileException;
import com.example.webApplication.Exception.InvalidRegistrationException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.UserAlreadyExistsException;
import com.example.webApplication.Repository.UserRepo;

@Service 
public class UserService {
    private final UserRepo userRepo;
    private final AuthenticationManager authenticationManager;
    private final JWTService jwtService;
    private final RefreshTokenService refreshService;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    
    public UserService(
            UserRepo userRepo, 
            JWTService jwtService, 
            AuthenticationManager authenticationManager, 
            RefreshTokenService refreshService,
            PasswordEncoder passwordEncoder,
            OtpService otpService) {
        this.userRepo = userRepo;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.refreshService = refreshService;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
    }

    public UserDto registerUser(RegisterRequest request) {
        User user = new User();

        String email = request.email();
        String phone = request.phone();
        String password = request.password();

        if (email == null || email.trim().isEmpty()) {
            throw new InvalidRegistrationException("Provide an email");
        }

        email = email.trim().toLowerCase(Locale.ROOT);
        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new InvalidRegistrationException("Invalid email format");
        }

        if (userRepo.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email is already in use");
        }

        user.setEmail(email);

        if (phone == null || phone.trim().isEmpty()) {
            throw new InvalidRegistrationException("Provide a phone number");
        }
        String cleanPhone = phone.replaceAll("[\\s\\-]", "");

        if (!cleanPhone.matches("^\\+?[0-9]{9,15}$")) {
            throw new InvalidRegistrationException("Invalid phone number format");
        }

        if (userRepo.existsByPhone(cleanPhone)) {
            throw new UserAlreadyExistsException("Phone number is already in use");
        }

        user.setPhone(cleanPhone);

        if (password == null || password.trim().isEmpty() || password.length() <= 8) {
            throw new InvalidRegistrationException("Password must be longer than 8 characters");
        }

        user.setPasswordHash(passwordEncoder.encode(password));

        //just to make sure newly created account
        //go and verify their account
        //newly created User entity already configure this false by default
        user.setEmailVerified(false);
        user.setCreatedAt(Instant.now());

        User savedUser = userRepo.save(user);

        //send the verification otp, if email delivery fails the user can request a new one
        otpService.issueAndSendOtp(savedUser);

        return new UserDto(
            savedUser.getId(),
            savedUser.getEmail(),
            savedUser.getPhone(),
            savedUser.getRole(),
            savedUser.getAccountStatus(),
            savedUser.getCreatedAt()
        ); 
    }

    public TokenRespond loginUser(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.loginId(), request.password())
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        //the username is actually user's email 
        String username = userDetails.getUsername();

        User user = findByEmail(username);

        if (!user.isEmailVerified()) {
            throw new EmailNotVerifyException("Verify your email");
        }

        String role = userDetails.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");

        String acessToken = jwtService.generateToken(username, role);

        //the user is verified, create a refresh and save it to the database for them before returning 
        String refreshToken = refreshService.createToken(username);
        
        return new TokenRespond(acessToken, refreshToken);
    }

    public ProfileResponse getCurrentProfile(String email) {
        User user = findByEmail(email);
            
        return toProfileResponse(user);
    }

    public ProfileResponse updateCurrentProfile(String email, UpdateProfileRequest request) {
        if (request == null) {
            throw new InvalidProfileException("Profile request is required");
        }

        User user = findByEmail(email);
        String phone = normalizePhone(request.phone());

        if (phone == null) {
            throw new InvalidProfileException("Provide a valid phone number");
        }

        if (userRepo.existsByPhoneAndIdNot(phone, user.getId())) {
            throw new UserAlreadyExistsException("Phone number is already in use");
        }

        String fullName = request.fullName() == null
            ? null
            : request.fullName().trim();
        if (fullName != null && fullName.length() > 100) {
            throw new InvalidProfileException("Full name must be at most 100 characters");
        }

        user.setPhone(phone);
        user.setFullName(fullName == null || fullName.isBlank() ? null : fullName);
        return toProfileResponse(userRepo.save(user));
    }

    public void changePassword(String email, ChangePasswordRequest request) {
        if (request == null
                || isBlank(request.currentPassword())
                || isBlank(request.newPassword())
                || isBlank(request.confirmNewPassword())) {
            throw new InvalidPasswordChangeException("All password fields are required");
        }

        if (!request.newPassword().equals(request.confirmNewPassword())) {
            throw new InvalidPasswordChangeException("New passwords do not match");
        }

        if (request.newPassword().length() <= 8) {
            throw new InvalidPasswordChangeException(
                "Password must be longer than 8 characters"
            );
        }

        User user = findByEmail(email);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidPasswordChangeException("Current password is incorrect");
        }

        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new InvalidPasswordChangeException(
                "New password must be different from the current password"
            );
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepo.save(user);

        // Force all previously issued refresh-token sessions to authenticate again.
        refreshService.revokeAllByUser(user.getId());
    }

    /** Lay nguoi dung theo email trong token; cac service khac goi ham nay. */
    public User getByEmail(String email) {
        return findByEmail(email);
    }

    //create a user checking template
    //just use this, doesnt need to call findByEmail
    //by userRepo and check exception again
    private User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResourceNotFoundException("Authenticated user");
        }
        return userRepo.findByEmail(email.trim().toLowerCase(Locale.ROOT))
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user"));
    }

    private ProfileResponse toProfileResponse(User user) {
        return new ProfileResponse(
            user.getId(),
            user.getEmail(),
            user.getPhone(),
            user.getFullName(),
            user.getRole(),
            user.getAccountStatus(),
            user.isEmailVerified(),
            user.getCreatedAt()
        );
    }

    private String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String cleanPhone = phone.replaceAll("[\\s\\-]", "");
        return cleanPhone.matches("^\\+?[0-9]{9,15}$") ? cleanPhone : null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
