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

package org.opengoofy.index12306.biz.gatewayservice.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 网关 Redis 熔断器配置类
 */
@Configuration
@EnableConfigurationProperties(RedisCircuitBreakerProperties.class)
public class RedisCircuitBreakerConfiguration {

    /**
     * 创建 Redis 登录状态查询熔断器
     */
    @Bean
    public CircuitBreaker redisSessionCircuitBreaker(
            RedisCircuitBreakerProperties properties) {

        // 构建熔断器配置
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                // 滑动窗口类型
                .slidingWindowType(properties.getSlidingWindowType())
                // 滑动窗口大小
                .slidingWindowSize(properties.getSlidingWindowSize())
                // 最小统计调用次数
                .minimumNumberOfCalls(properties.getMinimumNumberOfCalls())
                // 失败率阈值
                .failureRateThreshold(properties.getFailureRateThreshold())
                // 熔断开启后的等待时间
                .waitDurationInOpenState(properties.getWaitDurationInOpenState())
                // 半开状态允许的探测调用次数
                .permittedNumberOfCallsInHalfOpenState(
                        properties.getPermittedNumberOfCallsInHalfOpenState())
                // 是否自动转换为半开状态
                .automaticTransitionFromOpenToHalfOpenEnabled(
                        properties.isAutomaticTransitionFromOpenToHalfOpenEnabled())
                .build();

        // 创建熔断器实例，交由 Spring 容器管理
        return CircuitBreaker.of("redisSession", config);
    }
}