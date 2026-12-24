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

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 网关 Redis 熔断器配置属性
 */
@Data
@ConfigurationProperties(prefix = "gateway.redis.circuit-breaker")
public class RedisCircuitBreakerProperties {

    /**
     * Redis 查询超时时间
     */
    private Duration queryTimeout;

    /**
     * 滑动窗口类型
     */
    private CircuitBreakerConfig.SlidingWindowType slidingWindowType;

    /**
     * 滑动窗口大小
     */
    private int slidingWindowSize;

    /**
     * 最小统计调用次数
     */
    private int minimumNumberOfCalls;

    /**
     * 失败率阈值
     */
    private float failureRateThreshold;

    /**
     * 熔断开启后的等待时间
     */
    private Duration waitDurationInOpenState;

    /**
     * 半开状态允许的探测调用次数
     */
    private int permittedNumberOfCallsInHalfOpenState;

    /**
     * 是否自动从开启状态转换为半开状态
     */
    private boolean automaticTransitionFromOpenToHalfOpenEnabled;
}