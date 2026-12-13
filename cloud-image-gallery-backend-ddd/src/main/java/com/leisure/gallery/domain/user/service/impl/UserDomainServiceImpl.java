package com.leisure.gallery.domain.user.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.leisure.gallery.domain.user.constant.UserConstant;
import com.leisure.gallery.domain.user.entity.User;
import com.leisure.gallery.domain.user.repository.UserRepository;
import com.leisure.gallery.domain.user.service.UserDomainService;
import com.leisure.gallery.domain.user.valueobject.UserQuery;
import com.leisure.gallery.domain.user.valueobject.UserRoleEnum;
import com.leisure.gallery.domain.user.valueobject.VipCode;
import com.leisure.gallery.infrastructure.exception.BusinessException;
import com.leisure.gallery.infrastructure.exception.ErrorCode;
import com.leisure.gallery.shared.auth.StpKit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 用户领域服务实现
 */
@Service
@Slf4j
public class UserDomainServiceImpl implements UserDomainService {

    /**
     * BCrypt 密码编码器（自动生成随机盐，抗彩虹表与暴力破解）
     */
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    /**
     * VIP 角色常量
     */
    private static final String VIP_ROLE = "vip";

    /**
     * 兑换码文件读写锁（确保并发安全）
     */
    private final ReentrantLock fileLock = new ReentrantLock();

    @Resource
    private UserRepository userRepository;

    @Resource
    private ResourceLoader resourceLoader;

    @Override
    public long userRegister(String userAccount, String userPassword, String checkPassword) {
        // 1. 检查用户账号是否和数据库中已有的重复
        long count = userRepository.countByAccount(userAccount);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号重复");
        }
        // 2. 密码一定要加密
        String encryptPassword = getEncryptPassword(userPassword);
        // 3. 插入数据到数据库中
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        user.setUserName("无名");
        user.setUserRole(UserRoleEnum.USER.getValue());
        boolean saveResult = userRepository.save(user);
        if (!saveResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败，数据库错误");
        }
        return user.getId();
    }

    @Override
    public User userLogin(String userAccount, String userPassword, HttpServletRequest request) {
        // 1. 按账号查询数据库中的用户，密码在内存中校验
        User user = userRepository.getByAccount(userAccount);
        // 不存在或密码不匹配，抛异常
        if (user == null || !matchesAndUpgradePassword(user, userPassword)) {
            log.info("user login failed, userAccount cannot match userPassword");
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户不存在或者密码错误");
        }
        // 2. 保存用户的登录态
        request.getSession().setAttribute(UserConstant.USER_LOGIN_STATE, user);
        // 记录用户登录态到 Sa-token，便于空间鉴权时使用，注意保证该用户信息与 SpringSession 中的信息过期时间一致
        StpKit.SPACE.login(user.getId());
        StpKit.SPACE.getSession().set(UserConstant.USER_LOGIN_STATE, user);
        return user;
    }

    /**
     * 获取加密后的密码（BCrypt，每次生成随机盐）
     */
    @Override
    public String getEncryptPassword(String userPassword) {
        return PASSWORD_ENCODER.encode(userPassword);
    }

    /**
     * 校验密码，并兼容存量 MD5 密码：
     * 存量用户（MD5 + 固定盐）登录成功后，透明升级为 BCrypt 存储
     */
    private boolean matchesAndUpgradePassword(User user, String rawPassword) {
        String storedPassword = user.getUserPassword();
        if (StrUtil.isBlank(storedPassword)) {
            return false;
        }
        if (storedPassword.startsWith("$2")) {
            // BCrypt 格式
            return PASSWORD_ENCODER.matches(rawPassword, storedPassword);
        }
        // 存量 MD5 密码，校验通过后透明升级
        if (getLegacyMd5Password(rawPassword).equals(storedPassword)) {
            User updateUser = new User();
            updateUser.setId(user.getId());
            updateUser.setUserPassword(PASSWORD_ENCODER.encode(rawPassword));
            userRepository.updateById(updateUser);
            log.info("user password upgraded from legacy MD5 to BCrypt, userId = {}", user.getId());
            return true;
        }
        return false;
    }

    /**
     * 旧版本加密算法（MD5 + 固定盐），仅用于存量用户登录时的兼容校验
     */
    private String getLegacyMd5Password(String userPassword) {
        final String SALT = "gallery";
        return DigestUtils.md5DigestAsHex((SALT + userPassword).getBytes());
    }

    @Override
    public boolean exchangeVip(User user, String vipCode) {
        // 1. 参数校验
        if (user == null || StrUtil.isBlank(vipCode)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 2. 读取并校验兑换码
        VipCode targetCode = validateAndMarkVipCode(vipCode);
        // 3. 更新用户会员信息
        updateUserVipInfo(user, targetCode.getCode());
        return true;
    }

    /**
     * 校验兑换码并标记为已使用
     */
    private VipCode validateAndMarkVipCode(String vipCode) {
        fileLock.lock();
        try {
            JSONArray jsonArray = readVipCodeFile();
            List<VipCode> codes = JSONUtil.toList(jsonArray, VipCode.class);
            VipCode target = codes.stream()
                    .filter(code -> code.getCode().equals(vipCode) && !code.isHasUsed())
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(ErrorCode.PARAMS_ERROR, "无效的兑换码"));
            target.setHasUsed(true);
            writeVipCodeFile(JSONUtil.parseArray(codes));
            return target;
        } finally {
            fileLock.unlock();
        }
    }

    /**
     * 读取兑换码文件
     */
    private JSONArray readVipCodeFile() {
        try {
            org.springframework.core.io.Resource resource = resourceLoader.getResource("classpath:biz/vipCode.json");
            String content = FileUtil.readString(resource.getFile(), StandardCharsets.UTF_8);
            return JSONUtil.parseArray(content);
        } catch (IOException e) {
            log.error("读取兑换码文件失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "系统繁忙");
        }
    }

    /**
     * 写入兑换码文件
     */
    private void writeVipCodeFile(JSONArray jsonArray) {
        try {
            org.springframework.core.io.Resource resource = resourceLoader.getResource("classpath:biz/vipCode.json");
            FileUtil.writeString(jsonArray.toStringPretty(), resource.getFile(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("更新兑换码文件失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "系统繁忙");
        }
    }

    /**
     * 更新用户会员信息
     */
    private void updateUserVipInfo(User user, String usedVipCode) {
        // 计算过期时间（当前时间 + 1 年）
        Date expireTime = DateUtil.offsetMonth(new Date(), 12);
        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setVipExpireTime(expireTime);
        updateUser.setVipCode(usedVipCode);
        updateUser.setUserRole(VIP_ROLE);
        boolean updated = userRepository.updateById(updateUser);
        if (!updated) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "开通会员失败，操作数据库失败");
        }
    }

    @Override
    public User getLoginUser(HttpServletRequest request) {
        Object userObj = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        User currentUser = (User) userObj;
        if (currentUser == null || currentUser.getId() == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        // 从数据库中查询，保证信息最新
        Long userId = currentUser.getId();
        currentUser = userRepository.getById(userId);
        if (currentUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        return currentUser;
    }

    @Override
    public boolean userLogout(HttpServletRequest request) {
        Object userObj = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        if (userObj == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "未登录");
        }
        // 移除登录态
        request.getSession().removeAttribute(UserConstant.USER_LOGIN_STATE);
        // 同步注销 Sa-Token 空间会话，避免空间权限残留
        User user = (User) userObj;
        if (user != null && user.getId() != null) {
            StpKit.SPACE.logout(user.getId());
        }
        return true;
    }

    @Override
    public Page<User> page(Page<User> userPage, UserQuery query) {
        return userRepository.page(userPage, query);
    }

    @Override
    public User getById(long id) {
        return userRepository.getById(id);
    }

    @Override
    public List<User> listByIds(Collection<Long> ids) {
        return userRepository.listByIds(ids);
    }

    @Override
    public boolean saveUser(User user) {
        return userRepository.save(user);
    }

    @Override
    public boolean removeById(Long id) {
        return userRepository.removeById(id);
    }

    @Override
    public boolean updateById(User user) {
        return userRepository.updateById(user);
    }
}
