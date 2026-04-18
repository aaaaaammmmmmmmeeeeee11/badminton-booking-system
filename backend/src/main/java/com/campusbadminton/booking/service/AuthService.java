package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.mapper.UserMapper;
import com.campusbadminton.booking.model.dto.request.CodeLoginRequest;
import com.campusbadminton.booking.model.dto.request.LoginRequest;
import com.campusbadminton.booking.model.dto.request.RegisterRequest;
import com.campusbadminton.booking.model.dto.request.SendVerificationCodeRequest;
import com.campusbadminton.booking.model.dto.response.LoginResponse;
import com.campusbadminton.booking.model.dto.response.UserProfileResponse;
import com.campusbadminton.booking.model.entity.SysUser;
import com.campusbadminton.booking.model.enums.UserRole;
import com.campusbadminton.booking.model.enums.VerificationChannel;
import com.campusbadminton.booking.model.enums.VerificationScene;
import com.campusbadminton.booking.security.AuthContext;
import com.campusbadminton.booking.security.AuthUser;
import com.campusbadminton.booking.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final UserMapper userMapper;
    private final JwtTokenProvider jwtTokenProvider;
    private final VerificationCodeService verificationCodeService;
    private final TransactionTemplate transactionTemplate;

    public void sendVerificationCode(SendVerificationCodeRequest request) {
        String normalizedTarget = VerificationTargetHelper.normalizeTarget(request.channel(), request.target());
        if (request.scene() == VerificationScene.REGISTER) {
            ensureRegisterTargetAvailable(request.channel(), normalizedTarget);
        } else {
            SysUser user = findStudentByChannelTarget(request.channel(), normalizedTarget);
            if (user == null) {
                throw new BusinessException("ACCOUNT_NOT_FOUND", "该手机号或邮箱未注册");
            }
            ensureActive(user);
        }
        verificationCodeService.sendCode(request.scene(), request.channel(), normalizedTarget);
    }

    public UserProfileResponse register(RegisterRequest request) {
        String username = VerificationTargetHelper.normalizeIdentifier(request.username());
        String studentNo = VerificationTargetHelper.trimToNull(request.studentNo());
        String phone = request.registerChannel() == VerificationChannel.PHONE
                ? VerificationTargetHelper.normalizeTarget(VerificationChannel.PHONE, request.phone())
                : null;
        String email = request.registerChannel() == VerificationChannel.EMAIL
                ? VerificationTargetHelper.normalizeTarget(VerificationChannel.EMAIL, request.email())
                : null;

        ensureRegisterIdentityAvailable(username, studentNo, phone, email);
        String verificationTarget = request.registerChannel() == VerificationChannel.PHONE ? phone : email;
        verificationCodeService.validateAndConsume(
                VerificationScene.REGISTER,
                request.registerChannel(),
                verificationTarget,
                request.verificationCode()
        );

        try {
            UserProfileResponse result = transactionTemplate.execute(status -> {
                SysUser user = new SysUser();
                user.setUsername(username);
                user.setPassword(PASSWORD_ENCODER.encode(request.password()));
                user.setRealName(VerificationTargetHelper.trimToNull(request.realName()));
                user.setRole(UserRole.STUDENT.name());
                user.setStudentNo(studentNo);
                user.setPhone(phone);
                user.setEmail(email);
                user.setStatus(1);
                userMapper.insert(user);
                return toProfile(user);
            });
            if (result == null) {
                throw new BusinessException("REGISTER_FAILED", "注册失败，请稍后重试");
            }
            return result;
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("REGISTER_CONFLICT", "注册信息已存在，请检查登录账号、手机号、邮箱或学号");
        }
    }

    public LoginResponse login(LoginRequest request) {
        String identifier = VerificationTargetHelper.normalizeIdentifier(request.identifier());
        SysUser user = findUserForPasswordLogin(identifier);
        if (user == null || !passwordMatches(request.password(), user.getPassword())) {
            throw new BusinessException("LOGIN_FAILED", "登录标识或密码错误");
        }
        ensureActive(user);
        return buildLoginResponse(user);
    }

    public LoginResponse loginByCode(CodeLoginRequest request) {
        String normalizedTarget = VerificationTargetHelper.normalizeTarget(request.channel(), request.target());
        SysUser user = findStudentByChannelTarget(request.channel(), normalizedTarget);
        if (user == null) {
            throw new BusinessException("LOGIN_FAILED", "该手机号或邮箱未注册");
        }
        ensureActive(user);
        verificationCodeService.validateAndConsume(
                VerificationScene.LOGIN,
                request.channel(),
                normalizedTarget,
                request.verificationCode()
        );
        return buildLoginResponse(user);
    }

    public UserProfileResponse currentUser() {
        AuthUser authUser = AuthContext.getRequiredUser();
        SysUser user = userMapper.selectById(authUser.id());
        if (user == null) {
            throw new BusinessException("USER_NOT_FOUND", "用户不存在");
        }
        return toProfile(user);
    }

    private LoginResponse buildLoginResponse(SysUser user) {
        AuthUser authUser = new AuthUser(user.getId(), user.getUsername(), user.getRealName(), UserRole.valueOf(user.getRole()));
        return new LoginResponse(jwtTokenProvider.generateToken(authUser), "Bearer", toProfile(user));
    }

    private SysUser findUserForPasswordLogin(String identifier) {
        SysUser userByUsername = findOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, identifier)
                .last("LIMIT 1"));
        if (userByUsername != null) {
            return userByUsername;
        }
        return findOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, UserRole.STUDENT.name())
                .and(wrapper -> wrapper.eq(SysUser::getPhone, identifier).or().eq(SysUser::getEmail, identifier))
                .last("LIMIT 1"));
    }

    private SysUser findStudentByChannelTarget(VerificationChannel channel, String target) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, UserRole.STUDENT.name())
                .last("LIMIT 1");
        if (channel == VerificationChannel.PHONE) {
            wrapper.eq(SysUser::getPhone, target);
        } else {
            wrapper.eq(SysUser::getEmail, target);
        }
        return findOne(wrapper);
    }

    private void ensureRegisterTargetAvailable(VerificationChannel channel, String target) {
        if (findStudentByChannelTarget(channel, target) != null || findAdminByChannelTarget(channel, target) != null) {
            throw new BusinessException("TARGET_REGISTERED", channel == VerificationChannel.PHONE ? "该手机号已被注册" : "该邮箱已被注册");
        }
        if (findOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, target).last("LIMIT 1")) != null) {
            throw new BusinessException("IDENTIFIER_CONFLICT", "该联系方式不能与已有登录账号重复");
        }
    }

    private SysUser findAdminByChannelTarget(VerificationChannel channel, String target) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, UserRole.ADMIN.name())
                .last("LIMIT 1");
        if (channel == VerificationChannel.PHONE) {
            wrapper.eq(SysUser::getPhone, target);
        } else {
            wrapper.eq(SysUser::getEmail, target);
        }
        return findOne(wrapper);
    }

    private void ensureRegisterIdentityAvailable(String username, String studentNo, String phone, String email) {
        if (findOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username).last("LIMIT 1")) != null) {
            throw new BusinessException("USERNAME_EXISTS", "登录账号已存在");
        }
        if (studentNo != null && findOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getStudentNo, studentNo).last("LIMIT 1")) != null) {
            throw new BusinessException("STUDENT_NO_EXISTS", "学号已被注册");
        }
        if (phone != null) {
            ensureRegisterTargetAvailable(VerificationChannel.PHONE, phone);
        }
        if (email != null) {
            ensureRegisterTargetAvailable(VerificationChannel.EMAIL, email);
        }
    }

    private void ensureActive(SysUser user) {
        if (user.getStatus() == null || user.getStatus() == 0) {
            throw new BusinessException("ACCOUNT_DISABLED", "当前账号已被禁用");
        }
    }

    private boolean passwordMatches(String rawPassword, String storedPassword) {
        if (storedPassword == null) {
            return false;
        }
        if (storedPassword.startsWith("$2a$") || storedPassword.startsWith("$2b$") || storedPassword.startsWith("$2y$")) {
            return PASSWORD_ENCODER.matches(rawPassword, storedPassword);
        }
        return rawPassword.equals(storedPassword);
    }

    private UserProfileResponse toProfile(SysUser user) {
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getRole(),
                user.getStudentNo(),
                user.getPhone(),
                user.getEmail(),
                user.getStatus()
        );
    }

    private SysUser findOne(LambdaQueryWrapper<SysUser> wrapper) {
        return userMapper.selectOne(wrapper);
    }
}
