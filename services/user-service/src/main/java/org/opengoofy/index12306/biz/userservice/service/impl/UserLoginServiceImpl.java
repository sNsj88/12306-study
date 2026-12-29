/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.opengoofy.index12306.biz.userservice.service.impl;

import org.opengoofy.index12306.framework.starter.bases.SessionRedisKeys;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opengoofy.index12306.biz.userservice.common.enums.UserChainMarkEnum;
import org.opengoofy.index12306.biz.userservice.dao.entity.*;
import org.opengoofy.index12306.biz.userservice.dao.mapper.*;
import org.opengoofy.index12306.biz.userservice.dto.req.UserLoginReqDTO;
import org.opengoofy.index12306.biz.userservice.dto.req.UserRegisterReqDTO;
import org.opengoofy.index12306.biz.userservice.dto.resp.UserLoginRespDTO;
import org.opengoofy.index12306.biz.userservice.dto.resp.UserQueryRespDTO;
import org.opengoofy.index12306.biz.userservice.dto.resp.UserRegisterRespDTO;
import org.opengoofy.index12306.biz.userservice.service.UserLoginService;
import org.opengoofy.index12306.biz.userservice.service.UserService;
import org.opengoofy.index12306.framework.starter.cache.DistributedCache;
import org.opengoofy.index12306.framework.starter.common.toolkit.BeanUtil;
import org.opengoofy.index12306.framework.starter.convention.exception.ClientException;
import org.opengoofy.index12306.framework.starter.convention.exception.ServiceException;
import org.opengoofy.index12306.framework.starter.designpattern.chain.AbstractChainContext;
import org.opengoofy.index12306.frameworks.starter.user.core.UserContext;
import org.opengoofy.index12306.frameworks.starter.user.core.UserInfoDTO;
import org.opengoofy.index12306.frameworks.starter.user.toolkit.JWTUtil;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.opengoofy.index12306.biz.userservice.common.constant.RedisKeyConstant.*;
import static org.opengoofy.index12306.biz.userservice.common.enums.UserRegisterErrorCodeEnum.*;
import static org.opengoofy.index12306.biz.userservice.toolkit.UserReuseUtil.hashShardingIdx;

/**
 * 用户登录接口实现
 * 公众号：马丁玩编程，回复：加群，添加马哥微信（备注：12306）获取项目资料
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserLoginServiceImpl implements UserLoginService {

    private final UserService userService;
    private final UserMapper userMapper;
    private final UserReuseMapper userReuseMapper;
    private final UserDeletionMapper userDeletionMapper;
    private final UserPhoneMapper userPhoneMapper;
    private final UserMailMapper userMailMapper;
    private final PassengerMapper passengerMapper;
    private final RedissonClient redissonClient;
    private final DistributedCache distributedCache;
    private final AbstractChainContext<UserRegisterReqDTO> abstractChainContext;
    private final RBloomFilter<String> userRegisterCachePenetrationBloomFilter;
    private final TransactionTemplate transactionTemplate;
    @Value("${user.login.ttl-minutes}")
    private long loginTtlMinutes;
    @Value("${user.deleted.ttl-minutes}")
    private long deletedTtlMinutes;

    @Override
    public UserLoginRespDTO login(UserLoginReqDTO requestParam) {
        String usernameOrMailOrPhone = requestParam.getUsernameOrMailOrPhone();
        boolean mailFlag = false;
        // 时间复杂度最佳 O(1)。indexOf or contains 时间复杂度为 O(n)
        for (char c : usernameOrMailOrPhone.toCharArray()) {
            if (c == '@') {
                mailFlag = true;
                break;
            }
        }
        String username;
        if (mailFlag) {
            LambdaQueryWrapper<UserMailDO> queryWrapper = Wrappers.lambdaQuery(UserMailDO.class).eq(UserMailDO::getMail, usernameOrMailOrPhone);
            username = Optional.ofNullable(userMailMapper.selectOne(queryWrapper)).map(UserMailDO::getUsername).orElseThrow(() -> new ClientException("用户名/手机号/邮箱不存在"));
        } else {
            LambdaQueryWrapper<UserPhoneDO> queryWrapper = Wrappers.lambdaQuery(UserPhoneDO.class).eq(UserPhoneDO::getPhone, usernameOrMailOrPhone);
            username = Optional.ofNullable(userPhoneMapper.selectOne(queryWrapper)).map(UserPhoneDO::getUsername).orElse(null);
        }
        username = Optional.ofNullable(username).orElse(requestParam.getUsernameOrMailOrPhone());
        LambdaQueryWrapper<UserDO> queryWrapper = Wrappers.lambdaQuery(UserDO.class).eq(UserDO::getUsername, username).eq(UserDO::getPassword, requestParam.getPassword()).select(UserDO::getId, UserDO::getUsername, UserDO::getRealName);
        UserDO userDO = userMapper.selectOne(queryWrapper);
        if (userDO != null) {
            UserInfoDTO userInfo = UserInfoDTO.builder().userId(String.valueOf(userDO.getId())).username(userDO.getUsername()).realName(userDO.getRealName()).build();
            String accessToken = JWTUtil.generateAccessToken(userInfo);
            UserLoginRespDTO userLogin = UserLoginRespDTO.builder().userId(userInfo.getUserId()).username(userInfo.getUsername()).realName(userInfo.getRealName()).accessToken(accessToken).build();
            distributedCache.put(SessionRedisKeys.SESSION_BY_TOKEN + accessToken, "1", loginTtlMinutes, TimeUnit.MINUTES);
            return userLogin;
        }else {
            throw new ServiceException("账号不存在或密码错误");
        }

    }

    /*
    原项目业务冗余-根本没有使用
    @Override
    public UserLoginRespDTO checkLogin(String accessToken) {
        return distributedCache.get(SessionRedisKeys.SESSION_BY_TOKEN + accessToken, UserLoginRespDTO.class);
    }*/

    @Override
    public void logout(String accessToken) {
        if (StrUtil.isBlank(accessToken)) {
            throw new ClientException("退出登录缺少访问凭证");
        }
        distributedCache.delete(SessionRedisKeys.SESSION_BY_TOKEN + accessToken);
    }

    @Override
    public Boolean hasUsername(String username) {
        boolean hasUsername = userRegisterCachePenetrationBloomFilter.contains(username);
        if (hasUsername) {
            StringRedisTemplate instance = (StringRedisTemplate) distributedCache.getInstance();
            return instance.opsForSet().isMember(REUSABLE_USERNAMES_BY_SHARD + hashShardingIdx(username), username);
        }
        return true;
    }

    @Override
    public UserRegisterRespDTO register(UserRegisterReqDTO requestParam) {
        abstractChainContext.handler(UserChainMarkEnum.USER_REGISTER_FILTER.name(), requestParam);
        RLock lock = redissonClient.getLock(LOCK_REGISTER_BY_USERNAME + requestParam.getUsername());
        boolean tryLock = lock.tryLock();
        if (!tryLock) {
            throw new ServiceException(HAS_USERNAME_NOTNULL);
        }
        try {
            transactionTemplate.executeWithoutResult(status -> {
                try {
                    int inserted = userMapper.insert(BeanUtil.convert(requestParam, UserDO.class));
                    if (inserted < 1) {
                        throw new ServiceException(USER_REGISTER_FAIL);
                    }
                } catch (DuplicateKeyException dke) {
                    log.error("用户名 [{}] 重复注册", requestParam.getUsername());
                    throw new ServiceException(HAS_USERNAME_NOTNULL);
                }
                UserPhoneDO userPhoneDO = UserPhoneDO.builder().phone(requestParam.getPhone()).username(requestParam.getUsername()).build();
                try {
                    userPhoneMapper.insert(userPhoneDO);
                } catch (DuplicateKeyException dke) {
                    log.error("用户 [{}] 注册手机号 [{}] 重复", requestParam.getUsername(), requestParam.getPhone());
                    throw new ServiceException(PHONE_REGISTERED);
                }
                if (StrUtil.isNotBlank(requestParam.getMail())) {
                    UserMailDO userMailDO = UserMailDO.builder().mail(requestParam.getMail()).username(requestParam.getUsername()).build();
                    try {
                        userMailMapper.insert(userMailDO);
                    } catch (DuplicateKeyException dke) {
                        log.error("用户 [{}] 注册邮箱 [{}] 重复", requestParam.getUsername(), requestParam.getMail());
                        throw new ServiceException(MAIL_REGISTERED);
                    }
                }
                String username = requestParam.getUsername();
                userReuseMapper.delete(Wrappers.update(new UserReuseDO(username)));
            });
            // 事务提交成功后再清理 Redis 复用状态
            String username = requestParam.getUsername();
            StringRedisTemplate instance = (StringRedisTemplate) distributedCache.getInstance();
            instance.opsForSet().remove(REUSABLE_USERNAMES_BY_SHARD + hashShardingIdx(username), username);
            // 布隆过滤器设计问题：设置多大、碰撞率以及初始容量不够了怎么办？详情查看：https://nageoffer.com/12306/question
            userRegisterCachePenetrationBloomFilter.add(username);
        } finally {
            lock.unlock();
        }
        return BeanUtil.convert(requestParam, UserRegisterRespDTO.class);
    }

    @Override
    public void deletion() {
        String username = UserContext.getUsername();
        String userId = UserContext.getUserId();
        // 只使用token中解析出来的用户信息，不给用户自己提交删除某一用户的机会或不信任前端传递传递的参数
/*        if (!Objects.equals(username, requestParam.getUsername())) {
            // 此处严谨来说，需要上报风控中心进行异常检测
            throw new ClientException("注销账号与登录账号不一致");
        }*/
        RLock lock = redissonClient.getLock(LOCK_DELETE_BY_USERNAME + username);
        // 加锁为什么放在 try 语句外？https://www.yuque.com/magestack/12306/pu52u29i6eb1c5wh
        boolean tryLock = lock.tryLock();
        if (!tryLock) {
            throw new ClientException("账号注销处理中，请稍后重试");
        }
        try {
            Boolean deleted = transactionTemplate.execute(status -> {
                UserQueryRespDTO userQueryRespDTO;
                try {
                    userQueryRespDTO = userService.queryUserByUsername(username);
                } catch (ClientException e) {
                    // 有效账号已经不存在，按已注销幂等返回
                    return false;
                }

                long deletionTime = System.currentTimeMillis();
                UserDO userDO = new UserDO();
                userDO.setId(Long.valueOf(userId));
                userDO.setUsername(username);
                userDO.setDeletionTime(deletionTime);

                // 先按 username + 不可变 userId 条件更新
                int userAffected = userMapper.deletionUser(userDO);
                if (userAffected == 0) {
                    // userId 不匹配或账号已被删除：不插注销记录，不写 Redis
                    return false;
                }
                if (userAffected != 1) {
                    throw new ServiceException("注销用户失败，请稍后重试");
                }

                // 只有真正把当前账号改成了注销状态，才记录一次注销
                UserDeletionDO userDeletionDO = UserDeletionDO.builder().idType(userQueryRespDTO.getIdType()).idCard(userQueryRespDTO.getIdCard()).build();
                userDeletionMapper.insert(userDeletionDO);

                UserPhoneDO userPhoneDO = UserPhoneDO.builder().phone(userQueryRespDTO.getPhone()).username(username).deletionTime(deletionTime).build();
                if (userPhoneMapper.deletionUser(userPhoneDO) != 1) {
                    throw new ServiceException("注销用户手机号失败，请稍后重试");
                }

                if (StrUtil.isNotBlank(userQueryRespDTO.getMail())) {
                    UserMailDO userMailDO = UserMailDO.builder().mail(userQueryRespDTO.getMail()).username(username).deletionTime(deletionTime).build();
                    if (userMailMapper.deletionUser(userMailDO) != 1) {
                        throw new ServiceException("注销用户邮箱失败，请稍后重试");
                    }
                }

                // 逻辑删除当前用户名下的所有乘车人
                passengerMapper.delete(
                        Wrappers.lambdaQuery(PassengerDO.class)
                                .eq(PassengerDO::getUsername, username)
                );

                userReuseMapper.insert(new UserReuseDO(username));
                return true;
            });
            // 只有本次真的注销成功才写 Redis
            if (!Boolean.TRUE.equals(deleted)) {
                return;
            }
            distributedCache.put(SessionRedisKeys.DELETED_USER_BY_ID + userId, "1", deletedTtlMinutes, TimeUnit.MINUTES);
            distributedCache.delete(SessionRedisKeys.SESSION_BY_TOKEN + UserContext.getToken());
            distributedCache.delete(PASSENGER_LIST_BY_USERNAME + username);
            StringRedisTemplate instance = (StringRedisTemplate) distributedCache.getInstance();
            instance.opsForSet().add(REUSABLE_USERNAMES_BY_SHARD + hashShardingIdx(username), username);
        } finally {
            lock.unlock();
        }
    }
}
