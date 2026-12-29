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

package org.opengoofy.index12306.biz.gatewayservice.filter;

import org.opengoofy.index12306.framework.starter.bases.SessionRedisKeys;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import org.opengoofy.index12306.biz.gatewayservice.config.Config;
import org.opengoofy.index12306.biz.gatewayservice.config.RedisCircuitBreakerProperties;
import org.opengoofy.index12306.biz.gatewayservice.enums.SessionStatus;
import org.opengoofy.index12306.biz.gatewayservice.toolkit.JWTUtil;
import org.opengoofy.index12306.biz.gatewayservice.toolkit.UserInfoDTO;
import org.opengoofy.index12306.framework.starter.bases.constant.UserConstant;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;
import java.util.concurrent.TimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.dao.QueryTimeoutException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SpringCloud Gateway Token 拦截器
 * 公众号：马丁玩编程，回复：加群，添加马哥微信（备注：12306）获取项目资料
 */
@Component
public class TokenValidateGatewayFilterFactory extends AbstractGatewayFilterFactory<Config> {

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;
    private final RedisCircuitBreakerProperties properties;
    private final CircuitBreaker circuitBreaker;
    public TokenValidateGatewayFilterFactory(ReactiveStringRedisTemplate reactiveStringRedisTemplate,
                                             RedisCircuitBreakerProperties properties, CircuitBreaker circuitBreaker) {
        super(Config.class);
        this.reactiveStringRedisTemplate = reactiveStringRedisTemplate;
        this.properties = properties;
        this.circuitBreaker = circuitBreaker;
    }
    // 原先业务冗余，token已经在Authorization传递了,且不只是注销用户才需要传递token，
//    /**
//     * 注销用户时需要传递 Token
//     */
//    public static final String DELETION_PATH = "/api/user-service/deletion";

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            String requestPath = request.getPath().toString();
            if (isPathInBlackPreList(requestPath, config.getBlackPathPre())) {
                String token = request.getHeaders().getFirst("Authorization");
                // 需要验证 Token 是否有效，有可能用户注销了账户，但是 Token 有效期还未过
                if (!StringUtils.hasText(token)){
                    ServerHttpResponse response = exchange.getResponse();
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return response.setComplete();
                }
                UserInfoDTO userInfo = JWTUtil.parseJwtToken(token);
                if (userInfo == null){
                    ServerHttpResponse response = exchange.getResponse();
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return response.setComplete();
                }
                DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                script.setLocation(new ClassPathResource("lua/auth_check.lua"));
                script.setResultType(Long.class);
                String deletedUserKey = SessionRedisKeys.DELETED_USER_BY_ID + userInfo.getUserId();
                // 校验 Redis 登录记录是否存在，防止已退出或会话过期的 JWT 继续通过认证
                return reactiveStringRedisTemplate.execute(script, List.of(SessionRedisKeys.SESSION_BY_TOKEN + token, deletedUserKey))
                        .next()
                        .defaultIfEmpty(0L)
                        .timeout(properties.getQueryTimeout())
                        .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                        .map(status ->{
                            if (status == 1){
                                return SessionStatus.VALID;
                            }else {
                                return SessionStatus.INVALID;
                            }
                        })
                        .onErrorResume(ex -> {
                            // 如果属于 Redis 超时或连接故障
                            if (isRedisUnavailable(ex)) {
                                return Mono.just(SessionStatus.UNAVAILABLE);
                            }
                            // 其他未知异常继续向上传递
                            return Mono.error(ex);
                        })
                        .flatMap(status -> {
                    if (status == SessionStatus.INVALID) {
                        ServerHttpResponse response = exchange.getResponse();
                        response.setStatusCode(HttpStatus.UNAUTHORIZED);
                        return response.setComplete();
                    }
                    if (status == SessionStatus.UNAVAILABLE){
                        ServerHttpResponse response = exchange.getResponse();
                        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                        return response.setComplete();
                    }
                    ServerHttpRequest.Builder builder = exchange.getRequest().mutate().headers(httpHeaders -> {
                        httpHeaders.set(UserConstant.USER_ID_KEY, userInfo.getUserId());
                        httpHeaders.set(UserConstant.USER_NAME_KEY, userInfo.getUsername());
                        httpHeaders.set(UserConstant.REAL_NAME_KEY, URLEncoder.encode(userInfo.getRealName(), StandardCharsets.UTF_8));
                    });
                    return chain.filter(exchange.mutate().request(builder.build()).build());
                });
            }
            return chain.filter(exchange);
        };
    }

    private boolean isPathInBlackPreList(String requestPath, List<String> blackPathPre) {
        if (CollectionUtils.isEmpty(blackPathPre)) {
            return false;
        }
        return blackPathPre.stream().anyMatch(requestPath::startsWith);
    }

    private boolean isRedisUnavailable(Throwable ex) {
        Throwable current = ex;

        while (current != null) {
            if (current instanceof TimeoutException
                    || current instanceof RedisConnectionFailureException
                    || current instanceof QueryTimeoutException
                    || current instanceof CallNotPermittedException) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }

}
