-- KEYS[1]：Token 对应的登录会话 Key
-- KEYS[2]：userId 对应的注销黑名单 Key
-- 返回：1=有效，0=会话不存在，-1=账号已注销

if redis.call('exists', KEYS[1]) == 0 then
    return 0
end

if redis.call('exists', KEYS[2]) == 1 then
    return -1
end

return 1
