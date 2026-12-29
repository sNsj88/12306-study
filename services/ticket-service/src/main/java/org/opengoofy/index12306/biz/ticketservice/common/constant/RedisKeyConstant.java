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

package org.opengoofy.index12306.biz.ticketservice.common.constant;

/**
 * Redis Key 定义常量类
 * 公众号：马丁玩编程，回复：加群，添加马哥微信（备注：12306）获取项目资料
 */
public final class RedisKeyConstant {

    /** String，列车 ID → 列车班次基础信息 JSON */
    public static final String TRAIN_INFO_BY_ID = "index12306-ticket-service:train:info:";

    /** Hash，车站编码 → 所属城市名称，如 NKH → 南京 */
    public static final String STATION_CODE_TO_CITY_NAME = "index12306-ticket-service:station:code-to-city-name";

    /** 重建车站编码与所属城市映射的锁 */
    public static final String LOCK_LOAD_STATION_CITY_MAP = "index12306-ticket-service:lock:load-station-city-map";

    /** Hash，按出发城市和到达城市查询。Field 为 列车ID_出发站_到达站，值为车次摘要 JSON */
    public static final String TRAIN_LIST_BY_CITY_PAIR = "index12306-ticket-service:train:list-by-city-pair:%s:%s";

    /** 重建城市间车次列表的按出发城市和到达城市重建车次列表的分布式锁 */
    public static final String LOCK_LOAD_TRAINS_BY_CITY_PAIR = "index12306-ticket-service:lock:load-trains-by-city-pair:%s:%s";

    /** String，列车 ID、出发站、到达站 → 各席别票价 JSON 数组（分） */
    public static final String TRAIN_ROUTE_SEAT_PRICES = "index12306-ticket-service:train:route:seat-prices:%s:%s:%s";

    /** String，按名称或地区分组类型查询的候选地点 JSON */
    public static final String LOCATION_SEARCH_RESULTS = "index12306-ticket-service:location:search-results:";

    /** Hash，按列车 ID、出发站、到达站查询。席别编码 → 剩余票数 */
    public static final String TRAIN_ROUTE_REMAINING_TICKETS = "index12306-ticket-service:train:route:remaining-tickets:";

    /** Hash，按列车 ID 查询。车厢类型 → 车厢编号列表 */
    public static final String CARRIAGES_BY_TRAIN_AND_TYPE = "index12306-ticket-service:train:carriages-by-type:";

    /** Hash，按列车 ID、出发站、到达站查询。车厢号 → 剩余座位数 */
    public static final String ROUTE_REMAINING_SEATS_BY_CARRIAGE = "index12306-ticket-service:train:route:remaining-seats-by-carriage:";

    /** Hash，列车 ID、出发站、到达站 → 区间运行详情 */
    public static final String TRAIN_ROUTE_DETAILS = "index12306-ticket-service:train:route:details:";

    /** 列车 ID → 经停站点信息 */
    public static final String TRAIN_STOPS_BY_TRAIN_ID = "index12306-ticket-service:train:stops:";

    /** 全部车站列表，Redis 和本地缓存共用 */
    public static final String ALL_STATIONS = "index12306-ticket-service:station:all";

    /** 列车区间内的车厢座位状态 */
    public static final String SEAT_STATUS_BY_TRAIN_CARRIAGE = "index12306-ticket-service:train:carriage:seat-status:";

    /** 按列车 ID 串行购票（V1） */
    public static final String LOCK_PURCHASE_BY_TRAIN = "${unique-name:}index12306-ticket-service:lock:purchase-by-train:%s";

    /** 按列车 ID 和席别串行购票（V2） */
    public static final String LOCK_PURCHASE_BY_TRAIN_AND_SEAT_TYPE = "${unique-name:}index12306-ticket-service:lock:purchase-by-train-and-seat-type:%s:%d";

    /** Hash，地区或车站编码 → 名称，用于校验地点是否存在 */
    public static final String LOCATION_CODE_TO_NAME = "index12306-ticket-service:location:code-to-name";

    /** Hash，按列车 ID 分桶。出发站_到达站_席别 → 可用购票令牌数 */
    public static final String PURCHASE_TOKENS_BY_TRAIN = "index12306-ticket-service:train:purchase-token-bucket:";

    /** 加载地点编码表的锁 */
    public static final String LOCK_LOAD_LOCATION_NAMES = "index12306-ticket-service:lock:load-location-names";

    /** 按列车 ID 加载车厢编号的锁 */
    public static final String LOCK_LOAD_TRAIN_CARRIAGES = "index12306-ticket-service:lock:load-train-carriages:%s";

    /** 按查询条件加载地点搜索结果的锁 */
    public static final String LOCK_LOAD_LOCATION_SEARCH = "index12306-ticket-service:lock:load-location-search:%s";

    /** 按列车 ID 重建整趟列车的区间余票缓存 */
    public static final String LOCK_LOAD_REMAINING_TICKETS_BY_TRAIN =
            "index12306-ticket-service:lock:load-remaining-tickets-by-train:%s";

    /** 按列车 ID 初始化购票令牌桶的锁 */
    public static final String LOCK_INIT_PURCHASE_TOKEN_BUCKET = "index12306-ticket-service:lock:init-purchase-token-bucket:%s";

    /** 按列车 ID 复核令牌不足的锁 */
    public static final String LOCK_RECHECK_EMPTY_TOKEN_BUCKET = "index12306-ticket-service:lock:recheck-empty-token-bucket:%s";

    /** ZSet，定时任务按城市对和日期写入的车次索引，与在线查询的 Hash 隔离 */
    public static final String TRAIN_SCHEDULE_BY_CITY_PAIR_AND_DATE = "index12306-ticket-service:train:schedule-by-city-pair-and-date:%s:%s:%s";

    public static String routeKeySuffix(Object trainId, String departure, String arrival) {
        return trainId + ":" + departure + ":" + arrival;
    }
}
