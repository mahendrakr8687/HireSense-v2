package in.hiresense.auth.service;

import in.hiresense.auth.dto.AuthResponse;
import in.hiresense.auth.dto.LoginRequest;
import in.hiresense.auth.dto.OtpVerifyRequest;
import in.hiresense.auth.dto.RegisterRequest;
import in.hiresense.auth.dto.UserDTO;
import in.hiresense.auth.entity.User;
import in.hiresense.auth.exception.EmailAlreadyExistsException;
import in.hiresense.auth.exception.InvalidCredentialsException;
import in.hiresense.auth.exception.InvalidOtpException;
import in.hiresense.auth.repository.UserRepository;
import in.hiresense.auth.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Authentication service handling registration (with OTP) and login.
 *
 * Replaces legacy LoginServlet, SendRegisterOTPServlet, and VerifyRegisterOTPServlet.
 *
 * OTP is stored in a ConcurrentHashMap with a 5-minute TTL.
 * In production, this should be replaced with Redis.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final long OTP_EXPIRY_MINUTES = 5;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailService emailService;

    /**
     * In-memory OTP store. Key = email, Value = OTP data.
     * Acceptable for development; should be replaced with Redis in production.
     */
    private final Map<String, OtpEntry> otpStore = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.emailService = emailService;
    }

    /**
     * Step 1 of registration: validate input, generate OTP, send email.
     * Mirrors legacy SendRegisterOTPServlet.
     */
    public void sendRegistrationOtp(RegisterRequest request) {
        // Check if email already registered
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new EmailAlreadyExistsException(request.getEmail());
        }

        // Generate 6-digit OTP
        String otp = String.valueOf(ThreadLocalRandom.current().nextInt(100000, 999999));

        // Store OTP with registration data and expiry
        OtpEntry entry = new OtpEntry(
                request.getName(),
                request.getEmail(),
                request.getPassword(),
                request.getRole(),
                otp,
                LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES)
        );
        otpStore.put(request.getEmail(), entry);

        // Send OTP email
        emailService.sendRegistrationOtp(request.getName(), request.getEmail(), otp);

        log.info("OTP sent for registration: {}", request.getEmail());
    }

    /**
     * Step 2 of registration: verify OTP and create user.
     * Mirrors legacy VerifyRegisterOTPServlet.
     */
    public void verifyOtpAndRegister(OtpVerifyRequest request) {
        OtpEntry entry = otpStore.get(request.getEmail());

        if (entry == null) {
            throw new InvalidOtpException();
        }

        // Check expiry
        if (LocalDateTime.now().isAfter(entry.expiry)) {
            otpStore.remove(request.getEmail());
            throw new InvalidOtpException();
        }

        // Check OTP value
        if (!entry.otp.equals(request.getOtp())) {
            throw new InvalidOtpException();
        }

        // Double-check email uniqueness (race condition guard)
        if (userRepository.existsByEmail(entry.email)) {
            otpStore.remove(request.getEmail());
            throw new EmailAlreadyExistsException(entry.email);
        }

        // Create user with BCrypt-hashed password
        User user = User.builder()
                .name(entry.name)
                .email(entry.email)
                .password(passwordEncoder.encode(entry.password))
                .role(entry.role)
                .status("active")
                .createdAt(LocalDateTime.now())
                .build();

        userRepository.save(user);
        otpStore.remove(request.getEmail());

        log.info("User registered successfully: {}", entry.email);
    }

    /**
     * Authenticate user and return JWT.
     * Mirrors legacy LoginServlet.
     *
     * Verifies: user exists, password matches (BCrypt), account is active.
     */
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        if (!"active".equals(user.getStatus())) {
            throw new InvalidCredentialsException("Account is blocked. Please contact support.");
        }

        String token = jwtTokenProvider.generateToken(
                user.getId(), user.getEmail(), user.getName(), user.getRole());

        UserDTO userDto = UserDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .build();

        return AuthResponse.builder()
                .accessToken(token)
                .user(userDto)
                .build();
    }

    /**
     * Internal record for OTP storage.
     */
    private record OtpEntry(
            String name,
            String email,
            String password,
            String role,
            String otp,
            LocalDateTime expiry
    ) {}
}
